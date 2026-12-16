package ferritealloy.impl;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class ReleasedSourceTreeTest {
    private static byte[] mixinClass() {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT, "test/FooMixin", null, "java/lang/Object",
                new String[]{"java/lang/Runnable"});
        MethodVisitor mv = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "count", "(I)I", null, null);
        Label loop = new Label();
        Label end = new Label();
        mv.visitCode();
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
        mv.visitMaxs(2, 2);
        mv.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static ClassNode read(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static byte[] write(ClassNode node) {
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }

    @Test
    public void releasedTreeKeepsOnlyTheHeader() {
        byte[] bytes = mixinClass();
        ClassNode source = read(bytes);
        ReleasedSourceTree released = new ReleasedSourceTree(source, 0);
        assertEquals(source.version, released.version);
        assertEquals(source.name, released.name);
        assertEquals(source.access, released.access);
        assertEquals(source.superName, released.superName);
        assertEquals(List.of("java/lang/Runnable"), released.interfaces);
        assertTrue(released.methods.isEmpty());
        assertTrue(released.fields.isEmpty());
    }

    @Test
    public void copyingAReleasedTreeGivesTheSameClassAsTheOriginal() {
        byte[] bytes = mixinClass();
        ClassNode source = read(bytes);
        ClassNode copyOfOriginal = new ClassNode();
        source.accept(copyOfOriginal);

        ReleasedSourceTree released = new ReleasedSourceTree(source, 0);
        long before = ReleasedSourceTree.reloads();
        ClassNode copyOfReleased = new ClassNode();
        released.accept(copyOfReleased);
        assertEquals(before + 1, ReleasedSourceTree.reloads());
        assertArrayEquals(write(copyOfOriginal), write(copyOfReleased));

        ClassNode second = new ClassNode();
        released.accept(second);
        assertArrayEquals(write(copyOfOriginal), write(second));
        assertEquals(before + 2, ReleasedSourceTree.reloads());
    }

    @Test
    public void changesMadeToTheTreeAfterLoadingSurviveTheRelease() {
        byte[] bytes = mixinClass();
        ClassNode source = read(bytes);
        source.methods.get(0).visibleAnnotations = new java.util.ArrayList<>();
        source.methods.get(0).visibleAnnotations.add(new org.objectweb.asm.tree.AnnotationNode("Lwrapper/Added;"));
        source.visibleAnnotations = new java.util.ArrayList<>();
        source.visibleAnnotations.add(new org.objectweb.asm.tree.AnnotationNode("Lwrapper/OnClass;"));
        byte[] modified = write(source);
        assertFalse(java.util.Arrays.equals(bytes, modified));

        ReleasedSourceTree released = new ReleasedSourceTree(source, 0);
        ClassNode copy = new ClassNode();
        released.accept(copy);
        assertArrayEquals(modified, write(copy));
        assertEquals("Lwrapper/Added;", copy.methods.get(0).visibleAnnotations.get(0).desc);
    }

    @Test
    public void expandedFramesRoundTrip() {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, "test/Frames", null, "java/lang/Object", null);
        MethodVisitor mv = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "f", "(I)I", null, null);
        Label other = new Label();
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ILOAD, 0);
        mv.visitJumpInsn(Opcodes.IFEQ, other);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitLabel(other);
        mv.visitInsn(Opcodes.ICONST_2);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(1, 1);
        mv.visitEnd();
        writer.visitEnd();
        ClassNode source = new ClassNode();
        new ClassReader(writer.toByteArray()).accept(source, ClassReader.EXPAND_FRAMES);
        ClassNode expectedCopy = new ClassNode();
        source.accept(expectedCopy);
        ReleasedSourceTree released = new ReleasedSourceTree(source, ClassReader.EXPAND_FRAMES);
        ClassNode copy = new ClassNode();
        released.accept(copy);
        assertArrayEquals(write(expectedCopy), write(copy));
    }

    @Test
    public void packedBytesAreCounted() {
        ClassNode source = read(mixinClass());
        long before = ReleasedSourceTree.packedBytes();
        new ReleasedSourceTree(source, 0);
        assertTrue(ReleasedSourceTree.packedBytes() > before);
    }

    @Test
    public void nothingOfTheOriginalTreeIsReachableFromTheReleasedOne() {
        byte[] bytes = mixinClass();
        ClassNode source = read(bytes);
        ReleasedSourceTree released = new ReleasedSourceTree(source, 0);
        assertNotSame(source.interfaces, released.interfaces);
        assertNotSame(source.methods, released.methods);
    }
}
