package com.irispca.aop.aspects;

import com.irispca.aop.Aspect;
import com.irispca.aop.Invocation;
import com.irispca.aop.JoinPoint;
import com.irispca.aop.Pointcut;
import com.irispca.aop.Summaries;
import com.irispca.report.Json;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Performans metriklerini toplayan aspect.
 *
 * <p>Her metod için çağrı sayısı, hata sayısı, süre istatistikleri (ortalama,
 * medyan, standart sapma, min, maks, 95. yüzdelik), toplam CPU süresi ve
 * çağrı sırasında ayrılan bellek miktarı tutulur. Süreler TimingAspect'in
 * ölçümünden okunur; bellek ölçümü için JVM'in
 * {@code com.sun.management.ThreadMXBean#getThreadAllocatedBytes} sayacı
 * kullanılır (thread'in o ana kadar ayırdığı toplam bayt).</p>
 *
 * Sonuçlar tablo, JSON ve CSV olarak dışa aktarılabilir.
 */
public class PerformanceAspect extends Aspect {

    public static final int ORDER = 30;

    /** Bir metodun özet metrikleri (JSON/CSV'ye bu nesne yazılır). */
    public record MethodMetrics(String method, int calls, int errors, double meanMs, double medianMs,
                                double stdMs, double minMs, double maxMs, double p95Ms,
                                double totalMs, double cpuTotalMs, double allocMeanBytes,
                                double allocMaxBytes) {
    }

    /** Tek bir metodun ham ölçümleri. */
    private static final class MethodStats {
        final List<Double> wallMs = new ArrayList<>();
        double cpuMs;
        int errors;
        long allocTotal;
        long allocMax;
    }

    private final boolean trackMemory;
    private final com.sun.management.ThreadMXBean memoryBean;
    private final Map<String, MethodStats> stats = new LinkedHashMap<>();

    public PerformanceAspect(Pointcut pointcut, boolean trackMemory) {
        super(pointcut);
        Object bean = ManagementFactory.getThreadMXBean();
        this.memoryBean = bean instanceof com.sun.management.ThreadMXBean
                ? (com.sun.management.ThreadMXBean) bean : null;
        this.trackMemory = trackMemory && memoryBean != null && memoryBean.isThreadAllocatedMemorySupported();
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public Object around(JoinPoint jp, Invocation next) throws Throwable {
        long allocStart = allocatedBytes();
        long start = System.nanoTime();
        boolean success = false;
        try {
            Object result = next.proceed();
            success = true;
            return result;
        } finally {
            long allocated = trackMemory ? allocatedBytes() - allocStart : 0L;
            Double wall = jp.attribute(TimingAspect.WALL_MS);
            Double cpu = jp.attribute(TimingAspect.CPU_MS);
            record(jp.getQualifiedName(), wall != null ? wall : (System.nanoTime() - start) / 1e6,
                    cpu != null ? cpu : 0.0, allocated, success);
        }
    }

    private long allocatedBytes() {
        return trackMemory ? memoryBean.getThreadAllocatedBytes(Thread.currentThread().getId()) : 0L;
    }

    private synchronized void record(String method, double wallMs, double cpuMs, long allocated, boolean success) {
        MethodStats s = stats.computeIfAbsent(method, k -> new MethodStats());
        s.wallMs.add(wallMs);
        s.cpuMs += cpuMs;
        s.allocTotal += allocated;
        s.allocMax = Math.max(s.allocMax, allocated);
        if (!success) {
            s.errors++;
        }
    }

    // ------------------------------------------------------------ raporlama
    /** Metod başına özet metrikler, toplam süreye göre büyükten küçüğe. */
    public synchronized List<MethodMetrics> metrics() {
        List<MethodMetrics> list = new ArrayList<>();
        stats.forEach((method, s) -> {
            double[] values = s.wallMs.stream().mapToDouble(Double::doubleValue).sorted().toArray();
            int n = values.length;
            double total = Arrays.stream(values).sum();
            double mean = total / n;
            double variance = Arrays.stream(values).map(v -> (v - mean) * (v - mean)).sum() / n;
            list.add(new MethodMetrics(method, n, s.errors, mean, percentile(values, 50),
                    Math.sqrt(variance), values[0], values[n - 1], percentile(values, 95), total, s.cpuMs,
                    trackMemory ? (double) s.allocTotal / n : -1, trackMemory ? s.allocMax : -1));
        });
        list.sort(Comparator.comparingDouble(MethodMetrics::totalMs).reversed());
        return list;
    }

    /** Doğrusal enterpolasyonlu yüzdelik (NumPy'nin varsayılan yöntemiyle aynı). */
    static double percentile(double[] sorted, double p) {
        if (sorted.length == 1) {
            return sorted[0];
        }
        double rank = p / 100.0 * (sorted.length - 1);
        int low = (int) Math.floor(rank);
        int high = (int) Math.ceil(rank);
        return sorted[low] + (rank - low) * (sorted[high] - sorted[low]);
    }

    public Map<String, Object> report() {
        List<MethodMetrics> metrics = metrics();
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("memory_tracking", trackMemory);
        report.put("total_calls", metrics.stream().mapToInt(MethodMetrics::calls).sum());
        report.put("total_errors", metrics.stream().mapToInt(MethodMetrics::errors).sum());
        report.put("methods", metrics);
        return report;
    }

    /** Konsola yazdırılmak üzere hizalı metin tablosu. */
    public String summaryTable() {
        StringBuilder sb = new StringBuilder();
        String header = String.format(Locale.ROOT, "%-42s %6s %5s %10s %10s %10s %10s %11s",
                "Metod", "Çağrı", "Hata", "Ort (ms)", "Medyan", "p95", "Toplam", "Bellek/çağ.");
        sb.append(header).append('\n').append("-".repeat(header.length())).append('\n');
        for (MethodMetrics m : metrics()) {
            String memory = m.allocMeanBytes() < 0 ? "-" : Summaries.formatBytes(m.allocMeanBytes());
            sb.append(String.format(Locale.ROOT, "%-42s %6d %5d %10.3f %10.3f %10.3f %10.3f %11s%n",
                    m.method(), m.calls(), m.errors(), m.meanMs(), m.medianMs(), m.p95Ms(),
                    m.totalMs(), memory));
        }
        return sb.toString();
    }

    public Path exportJson(Path path) throws IOException {
        return Json.writeFile(path, report());
    }

    public Path exportCsv(Path path) throws IOException {
        StringBuilder csv = new StringBuilder(
                "method,calls,errors,mean_ms,median_ms,std_ms,min_ms,max_ms,p95_ms,total_ms,cpu_total_ms,"
                        + "alloc_mean_bytes,alloc_max_bytes\n");
        for (MethodMetrics m : metrics()) {
            csv.append(String.format(Locale.ROOT, "%s,%d,%d,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.0f,%.0f%n",
                    m.method(), m.calls(), m.errors(), m.meanMs(), m.medianMs(), m.stdMs(), m.minMs(),
                    m.maxMs(), m.p95Ms(), m.totalMs(), m.cpuTotalMs(), m.allocMeanBytes(), m.allocMaxBytes()));
        }
        Files.createDirectories(path.toAbsolutePath().getParent());
        Files.writeString(path, csv.toString(), StandardCharsets.UTF_8);
        return path;
    }

    public boolean isTrackingMemory() {
        return trackMemory;
    }

    public synchronized void reset() {
        stats.clear();
    }
}
