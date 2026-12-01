package com.irispca;

import com.irispca.aop.AspectWeaver;
import com.irispca.aop.Pointcut;
import com.irispca.aop.aspects.TimingAspect;
import com.irispca.config.AopConfig;
import com.irispca.config.AopContext;
import com.irispca.data.IrisDataLoader;
import com.irispca.logging.LogConfig;
import com.irispca.math.Stats;
import com.irispca.pca.ComponentSelection;
import com.irispca.pca.PCA;
import com.irispca.pca.PcaModel;
import com.irispca.report.Json;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * AOP'nin getirdiği ek yükü (overhead) ölçer.
 *
 * <p>Aynı işlem ({@code PCA.fit}, 150×4 Iris verisi) dört farklı yapılandırmada
 * binlerce kez çalıştırılır ve çağrı başına süre (turların medyanı) karşılaştırılır.
 * Ölçümden önce JIT derleyicisinin ısınması için ayrıca çalıştırma yapılır.</p>
 *
 * <pre>java -cp build/classes com.irispca.Benchmark</pre>
 */
public final class Benchmark {

    private static final int WARMUP = 3_000;
    private static final int ITERATIONS = 2_000;
    private static final int ROUNDS = 7;

    private Benchmark() {
    }

    public static void main(String[] args) throws IOException {
        Path output = Path.of(args.length > 0 ? args[0] : "outputs");
        // Loglar ayrı klasöre ve yalnızca dosyaya yazılır (ana çalıştırmanın logları kirlenmesin).
        LogConfig.setup(output.resolve("logs/benchmark"), false, false);
        IrisDataLoader loader = new IrisDataLoader();
        double[][] x = loader.preprocess(loader.loadBuiltin()).x();

        Map<String, Supplier<PcaModel>> configurations = new LinkedHashMap<>();
        configurations.put("Aspect'siz (doğrudan PCA)", () -> new PCA(ComponentSelection.all()));
        AspectWeaver timingOnly = new AspectWeaver(List.of(new TimingAspect(Pointcut.all(), 1e9)));
        configurations.put("Yalnızca TimingAspect",
                () -> timingOnly.weave(new PCA(ComponentSelection.all()), PcaModel.class));
        AopContext noMemory = AopConfig.configure(1e9, false);
        configurations.put("5 aspect (bellek ölçümü kapalı)", () -> noMemory.newPca(ComponentSelection.all()));
        AopContext full = AopConfig.configure(1e9, true);
        configurations.put("5 aspect (bellek ölçümü açık)", () -> full.newPca(ComponentSelection.all()));

        // Isınma: JIT derleyicisi her yapılandırmanın kodunu derlesin.
        Map<String, PcaModel> models = new LinkedHashMap<>();
        configurations.forEach((name, factory) -> {
            PcaModel pca = factory.get();
            for (int i = 0; i < WARMUP; i++) {
                pca.fit(x);
            }
            models.put(name, pca);
        });
        // Ölçüm: yapılandırmalar dönüşümlü olarak ROUNDS tur çalıştırılır, turların medyanı alınır
        // (çöp toplayıcı, disk önbelleği gibi anlık etkileri azaltır).
        Map<String, double[]> rounds = new LinkedHashMap<>();
        models.keySet().forEach(name -> rounds.put(name, new double[ROUNDS]));
        for (int round = 0; round < ROUNDS; round++) {
            for (Map.Entry<String, PcaModel> entry : models.entrySet()) {
                long start = System.nanoTime();
                for (int i = 0; i < ITERATIONS; i++) {
                    entry.getValue().fit(x);
                }
                rounds.get(entry.getKey())[round] = (System.nanoTime() - start) / 1e6 / ITERATIONS;
            }
        }
        Map<String, Double> results = new LinkedHashMap<>();
        System.out.printf("%nPCA.fit çağrı başına süre (%d tur x %d tekrar, medyan)%n", ROUNDS, ITERATIONS);
        System.out.println("-".repeat(66));
        double baseline = Stats.median(rounds.values().iterator().next());
        for (Map.Entry<String, double[]> entry : rounds.entrySet()) {
            double median = Stats.median(entry.getValue());
            results.put(entry.getKey(), median);
            System.out.printf(Locale.ROOT, "%-34s %9.4f ms   (ek yük %+8.4f ms)%n", entry.getKey(), median,
                    median - baseline);
        }
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("operation", "PCA.fit (150x4)");
        report.put("iterations_per_round", ITERATIONS);
        report.put("rounds", ROUNDS);
        report.put("warmup", WARMUP);
        report.put("median_ms_per_call", results);
        Json.writeFile(output.resolve("reports/aop_overhead.json"), report);
        System.out.println("\nRapor: " + output.resolve("reports/aop_overhead.json"));
        LogConfig.shutdown();
    }
}
