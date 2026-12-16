package ferritealloy.impl;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class SourceTreeLabelsTest {
    private static ClassNode source() {
        ClassNode node = new ClassNode();
        node.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, "test/Source", null, "java/lang/Object", null);
        MethodVisitor mv = node.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "count", "(I)I", null, null);
        Label start = new Label();
        Label loop = new Label();
        Label end = new Label();
        mv.visitCode();
        mv.visitLabel(start);
        mv.visitLineNumber(10, start);
        mv.visitInsn(Opcodes.ICONST_0);
        mv.visitVarInsn(Opcodes.ISTORE, 1);
        mv.visitLabel(loop);
        mv.visitVarInsn(Opcodes.ILOAD, 1);
        mv.visitVarInsn(Opcodes.ILOAD, 0);
        mv.visitJumpInsn(Opcodes.IF_ICMPGE, end);
        mv.visitIincInsn(1, 1);
        mv.visitJumpInsn(Opcodes.GOTO, loop);
        mv.visitLabel(end);
        mv.visitVarInsn(Opcodes.ILOAD, 1);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitLocalVariable("i", "I", null, start, end, 1);
        mv.visitMaxs(2, 2);
        mv.visitEnd();
        node.visitEnd();
        return node;
    }

    private static List<LabelNode> labels(ClassNode node) {
        List<LabelNode> labels = new ArrayList<>();
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof LabelNode label) {
                    labels.add(label);
                }
            }
        }
        return labels;
    }

    private static String text(ClassNode node) {
        MethodNode method = node.methods.get(0);
        List<LabelNode> labels = labels(node);
        StringBuilder out = new StringBuilder();
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            out.append(insn.getOpcode());
            if (insn instanceof LabelNode label) out.append(" L").append(labels.indexOf(label));
            if (insn instanceof JumpInsnNode jump) out.append(" -> L").append(labels.indexOf(jump.label));
            if (insn instanceof LineNumberNode line) out.append(" line ").append(line.line).append(" L").append(labels.indexOf(line.start));
            if (insn instanceof VarInsnNode var) out.append(" var ").append(var.var);
            if (insn instanceof IincInsnNode iinc) out.append(" iinc ").append(iinc.var).append(' ').append(iinc.incr);
            out.append('\n');
        }
        for (LocalVariableNode local : method.localVariables) {
            out.append("local ").append(local.name).append(" L").append(labels.indexOf(local.start))
                    .append("-L").append(labels.indexOf(local.end)).append('\n');
        }
        return out.toString();
    }

    private static ClassNode copy(ClassNode source) {
        ClassNode copy = new ClassNode();
        source.accept(copy);
        return copy;
    }

    @Test
    public void copyingLinksTheSourceLabelsToTheCopy() {
        ClassNode source = source();
        ClassNode copy = copy(source);
        List<LabelNode> copyLabels = labels(copy);
        for (LabelNode label : labels(source)) {
            assertTrue(copyLabels.contains((LabelNode) label.getLabel().info));
        }
    }

    @Test
    public void resetDropsTheLinkAndLaterCopiesAreIdentical() {
        ClassNode source = source();
        String expected = text(copy(source));
        List<Label> before = labels(source).stream().map(LabelNode::getLabel).toList();

        assertEquals(3, SourceTreeLabels.reset(source));
        for (LabelNode label : labels(source)) {
            Label fresh = label.getLabel();
            assertFalse(before.contains(fresh));
            assertNull(fresh.info);
        }
        ClassNode again = copy(source);
        assertEquals(expected, text(again));
        List<LabelNode> againLabels = labels(again);
        for (LabelNode label : labels(source)) {
            assertTrue(againLabels.contains((LabelNode) label.getLabel().info));
        }
    }
}
