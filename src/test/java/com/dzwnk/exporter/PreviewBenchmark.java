package com.dzwnk.exporter;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Synthetic client events. File scans are outside the timed sections. */
public final class PreviewBenchmark
{
    private static final ThreadMXBean CPU = ManagementFactory.getThreadMXBean();

    private static long cpu()
    {
        return CPU.isCurrentThreadCpuTimeSupported() && CPU.isThreadCpuTimeEnabled()
            ? CPU.getCurrentThreadCpuTime() : 0;
    }

    private static long collections()
    {
        return ManagementFactory.getGarbageCollectorMXBeans().stream()
            .mapToLong(bean -> Math.max(0, bean.getCollectionCount())).sum();
    }

    private static double p95(long[] samples)
    {
        Arrays.sort(samples);
        return samples[(int) Math.ceil(samples.length * 0.95) - 1] / 1e6;
    }

    private static void run(HoldingsIntegrationTest fixture, String mode, String action, int samples) throws Exception
    {
        Map<Path, String> revisions = new HashMap<>();
        long[] capture = new long[samples];
        long[] drain = new long[samples];
        long processor = 0;
        long bytes = 0;
        int writes = 0;
        long gc = 0;
        long peakHeap = 0;
        for (int i = -20; i < samples; i++)
        {
            if (i == 0) gc = collections();
            long cpuStart = cpu();
            long start = System.nanoTime();
            fixture.previewStep(action, i + 20);
            long captured = System.nanoTime();
            long cost = cpu() - cpuStart;
            fixture.drainPreview();
            long drained = System.nanoTime();
            if (i >= 0)
            {
                capture[i] = captured - start;
                drain[i] = drained - captured;
                processor += cost;
                peakHeap = Math.max(peakHeap, ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed());
            }
            try (var files = Files.newDirectoryStream(fixture.folder.getRoot().toPath(), "*.json"))
            {
                for (Path path : files)
                {
                    BasicFileAttributes meta = Files.readAttributes(path, BasicFileAttributes.class);
                    String revision = meta.lastModifiedTime() + "/" + meta.fileKey();
                    if (!revision.equals(revisions.put(path, revision)) && i >= 0)
                    {
                        writes++;
                        bytes += meta.size();
                    }
                }
            }
        }
        if (!action.endsWith("Export") && writes != 0) throw new AssertionError("Unexpected writes in " + action);
        if ("bankExport".equals(action) && writes < samples) throw new AssertionError("Missing bank writes");
        System.out.printf(Locale.ROOT, "%s %s %.3f %.3f %.3f %d %d %d %d%n",
            mode, action, p95(capture), p95(drain), processor / 1e6 / samples,
            writes, bytes, collections() - gc, peakHeap / 1048576);
    }

    public static void main(String[] args) throws Exception
    {
        System.out.println("mode action capture_p95_ms drain_p95_ms cpu_mean_ms writes bytes gc heap_MiB");
        for (String mode : new String[]{"legacy", "holdings", "combined"})
        {
            HoldingsIntegrationTest fixture = new HoldingsIntegrationTest();
            fixture.folder.create();
            try
            {
                fixture.setup();
                fixture.previewSettings(!"legacy".equals(mode), "combined".equals(mode));
                for (String action : new String[]{"idle", "reopen", "inventory", "bank", "signals", "repeatExport", "bankExport"})
                {
                    run(fixture, mode, action, 100);
                }
            }
            finally
            {
                fixture.stop();
                fixture.folder.delete();
            }
        }
    }
}
