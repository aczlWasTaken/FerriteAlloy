package ferritealloy.impl;

import com.sun.management.HotSpotDiagnosticMXBean;
import ferritealloy.mixin.config.FerriteConfig;
import com.sun.management.VMOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class MemoryReclamation {
    private static final Logger LOG = LoggerFactory.getLogger("ferritealloy");
    static final long M = 1L << 20;
    private static final AtomicBoolean STARTED = new AtomicBoolean();
    private static final AtomicInteger NATIVE_EVENTS = new AtomicInteger();
    private static final AtomicInteger RELEASES = new AtomicInteger();
    private static volatile boolean onTitle;
    private static volatile long requests;
    private static volatile boolean active;
    private static boolean wasInWorld;

    private MemoryReclamation() {}

    public static void start() {
        if (!STARTED.compareAndSet(false, true)) return;
        try {
            Thread.ofPlatform().daemon().name("FerriteAlloy reclamation").start(() -> {
                try {
                    Worker.run();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (LinkageError | RuntimeException e) {
                    LOG.warn("Memory reclamation unavailable, leaving JVM policy alone", e);
                }
            });
        } catch (LinkageError | RuntimeException e) {
            LOG.warn("Could not start memory reclamation", e);
        }
    }

    public static void released() {
        if (active) RELEASES.incrementAndGet();
    }

    public static void reload() {
        if (!active) return;
        if (!FerriteConfig.PURGE_NATIVE_MEMORY_AFTER_LOAD.isEnabled()) NATIVE_EVENTS.incrementAndGet();
        released();
    }

    public static void screen(boolean title, boolean inWorld) {
        if (inWorld) wasInWorld = true;
        onTitle = title;
        if (title && wasInWorld) {
            wasInWorld = false;
            if (active) NATIVE_EVENTS.incrementAndGet();
            released();
        }
    }

    public static long requests() { return requests; }

    static long desired(long min, long max, long low, long rate) {
        long spare = Math.max(512 * M, Math.max(low / 2, 2 * Math.min(max, rate)));
        long rounded = ((low + spare + 64 * M - 1) / (64 * M)) * 64 * M;
        return Math.min(max, Math.max(Math.max(min, max / 2), rounded));
    }

    static long adjust(long current, long wanted, long secondsSinceChange) {
        if (wanted > current) return wanted;
        if (secondsSinceChange < 30 || current - wanted < 128 * M) return current;
        return wanted;
    }

    static boolean shouldCollect(boolean zgc, boolean title, long age, long sinceRequest, long sinceMajor,
                                 long rate, long committed, long used, long min) {
        return (zgc || title) && age >= 12 && age <= 60 && sinceRequest >= 180 && sinceMajor >= 12
                && rate >= 0 && rate < 96 * M && committed - min >= 256 * M
                && (used >= 512 * M || committed - used > 512 * M);
    }

    static boolean shouldPurge(long age, long sincePurge, long rate) {
        return age >= 12 && age <= 90 && sincePurge >= 120 && rate >= 0 && rate < 96 * M;
    }

    static boolean supports(String name, boolean writable, boolean custom, long min, long max) {
        return (name.equals("ZGC Major Cycles") || name.equals("G1 Old Generation"))
                && writable && !custom && min < max && max >= 1024 * M;
    }

    private static final class Worker {
        private static boolean custom(VMOption option) {
            return option.getOrigin() != VMOption.Origin.DEFAULT && option.getOrigin() != VMOption.Origin.ERGONOMIC;
        }

        private static void run() throws InterruptedException {
            var vm = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
            if (vm == null) return;
            List<GarbageCollectorMXBean> beans = ManagementFactory.getGarbageCollectorMXBeans();
            var major = beans.stream().filter(b -> b.getName().equals("ZGC Major Cycles")
                    || b.getName().equals("G1 Old Generation")).findFirst().orElse(null);
            if (major == null) return;
            boolean z = major.getName().startsWith("ZGC");
            String name = z ? "SoftMaxHeapSize" : "MaxHeapFreeRatio";
            VMOption original = vm.getVMOption(name);
            long min = Long.parseLong(vm.getVMOption("MinHeapSize").getValue());
            long max = Long.parseLong(vm.getVMOption("MaxHeapSize").getValue());
            if (!supports(major.getName(), original.isWriteable(), custom(original), min, max)) return;
            if (z) {
                if (!Boolean.parseBoolean(vm.getVMOption("ZUncommit").getValue())
                        || custom(vm.getVMOption("ZUncommitDelay"))) return;
            } else if (custom(vm.getVMOption("MinHeapFreeRatio"))
                    || custom(vm.getVMOption("G1PeriodicGCInterval"))
                    || Integer.parseInt(vm.getVMOption("MinHeapFreeRatio").getValue()) > 50) return;
            boolean explicit = !Boolean.parseBoolean(vm.getVMOption("DisableExplicitGC").getValue());
            var threads = ManagementFactory.getPlatformMXBean(com.sun.management.ThreadMXBean.class);
            if (threads == null || !threads.isThreadAllocatedMemoryEnabled()) return;
            var memory = ManagementFactory.getMemoryMXBean();
            long lastAllocated = threads.getTotalThreadAllocatedBytes();
            if (lastAllocated < 0) return;
            long current = z ? desired(min, max, 0, 0) : 50;
            long time = System.nanoTime(), lastChange = time, lastMajor = time, lastRequest = time - 180_000_000_000L;
            long count = major.getCollectionCount(), low = Long.MAX_VALUE, rate = 0;
            int releases = RELEASES.get();
            int nativeEvents = NATIVE_EVENTS.get();
            long nativePending = 0, lastPurge = time - 120_000_000_000L;
            boolean nativeEnabled = FerriteConfig.disabledByMod(FerriteConfig.PURGE_NATIVE_MEMORY_AFTER_LOAD) == null;
            long estimate = 0, cycles = 0;
            long pending = 0;
            boolean titlePending = false;
            int samples = 0;
            try {
                vm.setVMOption(name, Long.toString(current));
                active = true;
                LOG.info("Aggressive memory reclamation: {}={}, hard max {} bytes", name, current, max);
                while (true) {
                    Thread.sleep(2000);
                    VMOption actual = vm.getVMOption(name);
                    if (!owned(actual, current)) return;
                    long now = System.nanoTime();
                    long allocated = threads.getTotalThreadAllocatedBytes();
                    if (allocated < lastAllocated) return;
                    long instant = (long) ((allocated - lastAllocated) * 1e9 / (now - time));
                    rate = Math.max(instant, rate * 3 / 4);
                    lastAllocated = allocated;
                    time = now;
                    MemoryUsage heap = memory.getHeapMemoryUsage();
                    low = Math.min(low, heap.getUsed());
                    if (major.getCollectionCount() != count) {
                        count = major.getCollectionCount();
                        lastMajor = now;
                    }
                    if (nativeEvents != NATIVE_EVENTS.get()) {
                        nativeEvents = NATIVE_EVENTS.get();
                        nativePending = now;
                    }
                    if (nativeEnabled && nativePending != 0) {
                        long age = seconds(now, nativePending);
                        if (age > 90) nativePending = 0;
                        else if (shouldPurge(age, seconds(now, lastPurge), rate)) {
                            nativePending = 0;
                            lastPurge = now;
                            try {
                                nativeEnabled = NativeMemoryPurge.purge();
                            } catch (RuntimeException | LinkageError e) {
                                nativeEnabled = false;
                                LOG.warn("Native reclamation unavailable", e);
                            }
                        }
                    }
                    if (z && ++samples >= 5) {
                        long completed = 0;
                        for (var bean : beans) {
                            if (bean.getName().endsWith("Cycles")) completed += bean.getCollectionCount();
                        }
                        if (completed != cycles) {
                            estimate = low;
                            cycles = completed;
                        } else {
                            estimate = Math.min(estimate, low);
                        }
                        long wanted = desired(min, max, estimate, rate);
                        long next = adjust(current, wanted, seconds(now, lastChange));
                        if (next != current) {
                            if (!owned(vm.getVMOption(name), current)) return;
                            vm.setVMOption(name, Long.toString(next));
                            current = next;
                            lastChange = now;
                        }
                        samples = 0;
                        low = Long.MAX_VALUE;
                    }
                    int events = RELEASES.get();
                    if (events != releases) {
                        releases = events;
                        pending = now;
                        titlePending = onTitle;
                    }
                    if (pending == 0) continue;
                    long age = seconds(now, pending);
                    if (age > 60 || (titlePending && !onTitle) || lastMajor > pending) {
                        pending = 0;
                    } else if (explicit && shouldCollect(z, onTitle, age, seconds(now, lastRequest),
                            seconds(now, lastMajor), rate, heap.getCommitted(), heap.getUsed(), min)) {
                        pending = 0;
                        lastRequest = now;
                        requests++;
                        System.gc();
                    }
                }
            } finally {
                active = false;
                if (owned(vm.getVMOption(name), current)) vm.setVMOption(name, original.getValue());
            }
        }

        private static boolean owned(VMOption o, long current) {
            return o.getOrigin() == VMOption.Origin.MANAGEMENT && o.getValue().equals(Long.toString(current));
        }

        private static long seconds(long now, long before) {
            return (now - before) / 1_000_000_000L;
        }
    }
}
