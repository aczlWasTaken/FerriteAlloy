package ferritealloy.impl;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.TlsfAllocator;
import ferritealloy.gui.OptionCatalog;
import ferritealloy.mixin.config.FerriteConfig;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.ConstantInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChunkMeshHeapsTest {
    private static final int MIB = 1024 * 1024;
    private static final String DISPATCHER = "net/minecraft/client/renderer/chunk/SectionRenderDispatcher";
    private static final String UBER_BUFFER = "com/mojang/blaze3d/vertex/UberGpuBuffer";

    private static TlsfAllocator allocatorFor(long heapSize) throws ReflectiveOperationException {
        Constructor<TlsfAllocator.Heap> heap = TlsfAllocator.Heap.class.getDeclaredConstructor(long.class);
        heap.setAccessible(true);
        return new TlsfAllocator(heap.newInstance(heapSize));
    }

    @Test
    void vanillaCreatesTheBuffersTheSizesWereWorkedOutFor() throws IOException {
        byte[] bytes;
        try (InputStream in = ClassLoader.getSystemResourceAsStream(DISPATCHER + ".class")) {
            assertNotNull(in, "SectionRenderDispatcher is not on the test classpath");
            bytes = in.readAllBytes();
        }
        ClassModel model = ClassFile.of().parse(bytes);
        MethodModel lambda = model.methods().stream()
                .filter(m -> m.methodName().equalsString("lambda$new$0"))
                .findFirst().orElseThrow(() -> new AssertionError("lambda$new$0 not found"));
        List<Object> constants = new ArrayList<>();
        int[] constructorCalls = {0};
        lambda.code().orElseThrow().forEach(element -> {
            if (element instanceof ConstantInstruction constant && constant.constantValue() instanceof Integer value) {
                constants.add(value);
            } else if (element instanceof InvokeInstruction invoke && invoke.opcode() == Opcode.INVOKESPECIAL
                    && invoke.owner().asInternalName().equals(UBER_BUFFER) && invoke.name().equalsString("<init>")) {
                assertEquals(
                        "(Ljava/lang/String;IIILcom/mojang/blaze3d/systems/GpuDevice;ILcom/mojang/blaze3d/GraphicsWorkarounds;)V",
                        invoke.type().stringValue()
                );
                constructorCalls[0]++;
            }
        });
        assertEquals(2, constructorCalls[0], "one vertex buffer per layer and one index buffer");
        assertEquals(List.<Object>of(
                GpuBuffer.USAGE_VERTEX, ChunkMeshHeaps.VANILLA_VERTEX_HEAP, ChunkMeshHeaps.VERTEX_STAGING,
                GpuBuffer.USAGE_INDEX, ChunkMeshHeaps.VANILLA_INDEX_HEAP, 8, ChunkMeshHeaps.INDEX_STAGING
        ), constants);
    }

    @Test
    void usageFlagsMatchTheGame() {
        assertEquals(GpuBuffer.USAGE_INDEX, ChunkMeshHeaps.USAGE_INDEX);
        assertEquals(0, GpuBuffer.USAGE_VERTEX & ChunkMeshHeaps.USAGE_INDEX);
    }

    @Test
    void chunkVerticesAre28Bytes() {
        assertEquals(28, DefaultVertexFormat.BLOCK.getVertexSize());
    }

    @Test
    void aFullStagingBufferFitsAnEmptyHeap() throws ReflectiveOperationException {
        for (int vertexSize : new int[]{12, 16, 20, 24, 28, 32, 36, 40, 48, 64, 256, 4096}) {
            assertNotNull(allocatorFor(ChunkMeshHeaps.VERTEX_HEAP).allocate(ChunkMeshHeaps.VERTEX_STAGING, vertexSize),
                    "vertex size " + vertexSize);
        }
        assertNotNull(allocatorFor(ChunkMeshHeaps.INDEX_HEAP).allocate(ChunkMeshHeaps.INDEX_STAGING, 8));
    }

    @Test
    void aHeapAsBigAsTheStagingBufferIsNotEnoughForVertices() throws ReflectiveOperationException {
        int largestMesh = ChunkMeshHeaps.VERTEX_STAGING / 112 * 112;
        assertNull(allocatorFor(ChunkMeshHeaps.VERTEX_STAGING).allocate(largestMesh, 28));
        assertNotNull(allocatorFor(ChunkMeshHeaps.VERTEX_HEAP).allocate(largestMesh, 28));
        assertNull(allocatorFor(ChunkMeshHeaps.VERTEX_HEAP - 32).allocate(largestMesh, 28));
    }

    @Test
    void smallMeshesStillPackIntoOneHeap() throws ReflectiveOperationException {
        TlsfAllocator allocator = allocatorFor(ChunkMeshHeaps.VERTEX_HEAP);
        long used = 0;
        int count = 0;
        while (true) {
            int size = 112 * (100 + (count * 37) % 900);
            if (allocator.allocate(size, 28) == null) break;
            used += size;
            count++;
        }
        assertTrue(count > 300, count + " meshes");
        assertTrue(used > ChunkMeshHeaps.VERTEX_HEAP * 0.75, used + " bytes used");
    }

    @Test
    void heapSizes() {
        assertEquals(36 * MIB,
                ChunkMeshHeaps.heapSize(GpuBuffer.USAGE_VERTEX, 128 * MIB, 32 * MIB));
        assertEquals(8 * MIB,
                ChunkMeshHeaps.heapSize(GpuBuffer.USAGE_INDEX, 32 * MIB, 2 * MIB));
        assertEquals(36 * MIB, ChunkMeshHeaps.heapSize(GpuBuffer.USAGE_VERTEX | 8 | 16, 128 * MIB, 32 * MIB));
        assertEquals(128 * MIB, ChunkMeshHeaps.heapSize(GpuBuffer.USAGE_VERTEX, 128 * MIB, 64 * MIB));
        assertEquals(32 * MIB, ChunkMeshHeaps.heapSize(GpuBuffer.USAGE_INDEX, 32 * MIB, 4 * MIB));
        assertEquals(36 * MIB, ChunkMeshHeaps.heapSize(GpuBuffer.USAGE_VERTEX, 128 * MIB, 16 * MIB));
        assertEquals(16 * MIB, ChunkMeshHeaps.heapSize(GpuBuffer.USAGE_VERTEX, 16 * MIB, 8 * MIB));
        assertEquals(4 * MIB, ChunkMeshHeaps.heapSize(GpuBuffer.USAGE_INDEX, 4 * MIB, 2 * MIB));
        assertTrue(ChunkMeshHeaps.VERTEX_HEAP >= ChunkMeshHeaps.VERTEX_STAGING);
        assertTrue(ChunkMeshHeaps.INDEX_HEAP >= ChunkMeshHeaps.INDEX_STAGING);
    }

    @Test
    void optionIsOnByDefaultAndSafe() {
        FerriteConfig.Option option = FerriteConfig.SMALL_CHUNK_MESH_HEAPS;
        assertEquals("smallChunkMeshHeaps", option.getName());
        assertTrue(option.getDefaultValue());
        assertTrue(option.getDependencies().isEmpty());
        OptionCatalog.Entry entry = OptionCatalog.get(option);
        assertEquals(OptionCatalog.Section.ALLOY, entry.section());
        assertEquals(OptionCatalog.Tier.SAFE, entry.tier());
    }
}
