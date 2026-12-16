package ferritealloy.impl;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodNode;

public final class SourceTreeLabels {
    private SourceTreeLabels() {
    }

    public static int reset(ClassNode source) {
        int count = 0;
        for (MethodNode method : source.methods) {
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof LabelNode label) {
                    label.resetLabel();
                    count++;
                }
            }
        }
        return count;
    }
}
