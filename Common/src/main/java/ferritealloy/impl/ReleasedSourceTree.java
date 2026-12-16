package ferritealloy.impl;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.concurrent.atomic.LongAdder;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

public final class ReleasedSourceTree extends ClassNode {
    private static final LongAdder RELOADS = new LongAdder();
    private static final LongAdder PACKED_BYTES = new LongAdder();

    private final byte[] packed;
    private final int uncompressedLength;
    private final int readerFlags;

    public ReleasedSourceTree(ClassNode original, int readerFlags) {
        super(Opcodes.ASM9);
        this.readerFlags = readerFlags;
        this.version = original.version;
        this.access = original.access;
        this.name = original.name;
        this.signature = original.signature;
        this.superName = original.superName;
        this.interfaces = original.interfaces == null ? null : new ArrayList<>(original.interfaces);
        ClassWriter writer = new ClassWriter(0);
        original.accept(writer);
        byte[] bytes = writer.toByteArray();
        this.uncompressedLength = bytes.length;
        this.packed = deflate(bytes);
        PACKED_BYTES.add(this.packed.length);
    }

    @Override
    public void accept(ClassVisitor visitor) {
        RELOADS.increment();
        ClassNode full = new ClassNode();
        new ClassReader(inflate(packed, uncompressedLength)).accept(full, readerFlags);
        full.accept(visitor);
    }

    public static long reloads() {
        return RELOADS.sum();
    }

    public static long packedBytes() {
        return PACKED_BYTES.sum();
    }

    private static byte[] deflate(byte[] bytes) {
        Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
        try {
            deflater.setInput(bytes);
            deflater.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(64, bytes.length / 3));
            byte[] buffer = new byte[8192];
            while (!deflater.finished()) {
                out.write(buffer, 0, deflater.deflate(buffer));
            }
            return out.toByteArray();
        } finally {
            deflater.end();
        }
    }

    private static byte[] inflate(byte[] packed, int length) {
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(packed);
            byte[] result = new byte[length];
            int done = 0;
            while (done < length) {
                int n = inflater.inflate(result, done, length - done);
                if (n == 0 && (inflater.finished() || inflater.needsInput())) {
                    break;
                }
                done += n;
            }
            if (done != length) {
                throw new IllegalStateException("packed mixin tree is " + done + " bytes, expected " + length);
            }
            return result;
        } catch (DataFormatException e) {
            throw new IllegalStateException("packed mixin tree is corrupt", e);
        } finally {
            inflater.end();
        }
    }
}
