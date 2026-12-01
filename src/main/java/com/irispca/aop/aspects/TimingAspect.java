package com.irispca.aop.aspects;

import com.irispca.aop.Aspect;
import com.irispca.aop.Invocation;
import com.irispca.aop.JoinPoint;
import com.irispca.aop.Pointcut;
import com.irispca.logging.AopLog;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Metod çağrılarının süresini ölçen aspect ({@code around} advice).
 *
 * <ul>
 *   <li>{@link System#nanoTime()}          : yüksek çözünürlüklü duvar saati (gerçek geçen süre)</li>
 *   <li>{@link ThreadMXBean#getCurrentThreadCpuTime()} : yalnızca bu thread'in harcadığı CPU süresi</li>
 * </ul>
 *
 * Ölçüm JoinPoint'in ortak alanına ({@link #WALL_MS}, {@link #CPU_MS}) yazılır;
 * böylece LoggingAspect ve PerformanceAspect aynı değeri kullanır (tek ölçüm,
 * tutarlı sonuç). Süre {@code slowThresholdMs} değerini aşarsa WARNING loglanır.
 */
public class TimingAspect extends Aspect {

    public static final int ORDER = 40;
    public static final String WALL_MS = "timing.wallMs";
    public static final String CPU_MS = "timing.cpuMs";

    /** Tek bir çağrının zamanlama kaydı. */
    public record TimingRecord(long callId, String method, int depth, double wallMs, double cpuMs,
                               boolean success, long startedAtEpochMs) {
    }

    private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();

    private final double slowThresholdMs;
    private final Logger logger;
    private final List<TimingRecord> records = Collections.synchronizedList(new ArrayList<>());

    public TimingAspect(Pointcut pointcut, double slowThresholdMs) {
        super(pointcut);
        this.slowThresholdMs = slowThresholdMs;
        this.logger = Logger.getLogger("iris.timing");
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public Object around(JoinPoint jp, Invocation next) throws Throwable {
        long startedAt = System.currentTimeMillis();
        long wallStart = System.nanoTime();
        long cpuStart = cpuTimeNanos();
        boolean success = false;
        try {
            Object result = next.proceed();
            success = true;
            return result;
        } finally {
            double wallMs = (System.nanoTime() - wallStart) / 1e6;
            double cpuMs = (cpuTimeNanos() - cpuStart) / 1e6;
            jp.getAttributes().put(WALL_MS, wallMs);
            jp.getAttributes().put(CPU_MS, cpuMs);
            records.add(new TimingRecord(jp.getCallId(), jp.getQualifiedName(), jp.getDepth(),
                    wallMs, cpuMs, success, startedAt));
            AopLog.log(logger, Level.FINE, "timing", "%s süresi: %.3f ms (CPU %.3f ms)",
                    jp.getQualifiedName(), wallMs, cpuMs);
            if (wallMs > slowThresholdMs) {
                AopLog.log(logger, Level.WARNING, "slow_call", "YAVAŞ ÇAĞRI: %s %.1f ms sürdü (eşik %.0f ms)",
                        jp.getQualifiedName(), wallMs, slowThresholdMs);
            }
        }
    }

    private static long cpuTimeNanos() {
        return THREADS.isCurrentThreadCpuTimeSupported() ? THREADS.getCurrentThreadCpuTime() : 0L;
    }

    public List<TimingRecord> getRecords() {
        synchronized (records) {
            return List.copyOf(records);
        }
    }

    public double getSlowThresholdMs() {
        return slowThresholdMs;
    }

    public void reset() {
        records.clear();
    }
}
