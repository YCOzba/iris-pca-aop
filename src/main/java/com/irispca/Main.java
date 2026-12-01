package com.irispca;

import com.irispca.analysis.SeparabilityResult;
import com.irispca.analysis.VerificationResult;
import com.irispca.config.AopConfig;
import com.irispca.config.AopContext;
import com.irispca.data.DataLoader;
import com.irispca.data.DatasetSummary;
import com.irispca.data.FeatureStats;
import com.irispca.data.IrisDataset;
import com.irispca.exception.IrisPcaException;
import com.irispca.logging.LogConfig;
import com.irispca.pca.ComponentSelection;
import com.irispca.pca.PcaModel;
import com.irispca.pipeline.PipelineResult;
import com.irispca.visualization.Visualizer;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.logging.Logger;

/**
 * Iris PCA + AOP projesinin komut satırı giriş noktası.
 *
 * <pre>
 * java -cp build/classes com.irispca.Main                     tam analiz
 * java -cp build/classes com.irispca.Main --components 2      2 bileşenle
 * java -cp build/classes com.irispca.Main --components 0.95   varyansın %95'ini açıklayan bileşen sayısı
 * java -cp build/classes com.irispca.Main --demo-errors       hata yakalama senaryolarını göster
 * java -cp build/classes com.irispca.Main --verbose           konsolda DEBUG seviyesinde log
 * </pre>
 */
public final class Main {

    private static final Logger LOG = Logger.getLogger("iris.main");
    private static final String LINE = "=".repeat(78);

    private Main() {
    }

    public static void main(String[] args) {
        System.exit(run(args));
    }

    public static int run(String[] args) {
        Map<String, String> options;
        try {
            options = parseArgs(args);
        } catch (IllegalArgumentException e) {
            System.err.println("Hatalı argüman: " + e.getMessage());
            printUsage();
            return 2;
        }
        if (options.containsKey("help")) {
            printUsage();
            return 0;
        }
        Path output = Path.of(options.getOrDefault("output", "outputs"));
        String source = options.getOrDefault("source", "data/iris.csv");
        ComponentSelection selection = ComponentSelection.parse(options.get("components"));
        double slowMs = Double.parseDouble(options.getOrDefault("slow-ms", "1500"));

        String runId;
        try {
            runId = LogConfig.setup(output.resolve("logs"), options.containsKey("verbose"));
        } catch (IOException e) {
            System.err.println("Log klasörü oluşturulamadı: " + e.getMessage());
            return 1;
        }
        AopContext ctx = AopConfig.configure(slowMs, !options.containsKey("no-memory"));
        int exitCode = 0;
        try {
            LOG.info("Analiz başlıyor (run_id=" + runId + ")");
            PipelineResult result = ctx.newPipeline(source, output, selection).run();
            printDatasetInfo(result.summary());
            printPcaResults(result);

            if (options.containsKey("demo-errors")) {
                runErrorDemo(ctx);
            }

            Visualizer visualizer = ctx.newVisualizer(output.resolve("figures"));
            visualizer.plotPerformance(ctx.getPerformance().metrics());
            ctx.export(output.resolve("reports"));

            System.out.printf("%n%s%n3) AOP PERFORMANS METRİKLERİ%n%s%n", LINE, LINE);
            System.out.print(ctx.getPerformance().summaryTable());
            Map<String, Object> validation = ctx.getValidation().report();
            System.out.printf("%nDoğrulama kontrolleri: %s kural, %s kontrol, %s başarılı, %s başarısız%n",
                    validation.get("rule_count"), validation.get("total_checks"), validation.get("passed"),
                    validation.get("failed"));
            Map<String, Object> errors = ctx.getErrors().report();
            System.out.printf("Yakalanan hatalar    : %s %s%n", errors.get("total_errors"), errors.get("by_type"));
            System.out.printf("%nGrafikler : %s (%d adet)%n", output.resolve("figures"), result.figures().size() + 1);
            System.out.printf("Raporlar  : %s%n", output.resolve("reports"));
            System.out.printf("Loglar    : %s%n", output.resolve("logs"));
            LOG.info("Analiz başarıyla tamamlandı");
        } catch (IrisPcaException e) {
            LOG.severe("Analiz durduruldu: " + e.getMessage());
            exitCode = 1;
        } catch (IOException e) {
            LOG.severe("Raporlar yazılamadı: " + e.getMessage());
            exitCode = 1;
        } finally {
            LogConfig.shutdown();
        }
        return exitCode;
    }

    // ================================================================ çıktı
    private static void printDatasetInfo(DatasetSummary summary) {
        System.out.printf("%n%s%n1) VERİ SETİ: IRIS (Fisher, 1936)%n%s%n", LINE, LINE);
        System.out.printf("Örnek sayısı      : %d%n", summary.nSamples());
        System.out.printf("Özellik sayısı    : %d%n", summary.nFeatures());
        for (FeatureStats s : summary.statistics()) {
            System.out.printf(Locale.ROOT, "  - %-13s %-28s ort=%.2f  std=%.2f  min=%.1f  max=%.1f%n",
                    s.name(), s.label(), s.mean(), s.std(), s.min(), s.max());
        }
        System.out.printf("Sınıflar          : %s%n", summary.classDistribution());
        System.out.printf("Eksik değer       : %d%n", summary.totalMissing());
        System.out.printf("Tekrarlı satır    : %d%n", summary.duplicateRows());
    }

    private static void printPcaResults(PipelineResult result) {
        PcaModel pca = result.pca();
        System.out.printf("%n%s%n2) PCA SONUÇLARI%n%s%n", LINE, LINE);
        System.out.println("Özdeğerler (λ)            : " + format(pca.getAllEigenvalues(), 1, "%.4f"));
        System.out.println("Açıklanan varyans oranı   : " + format(pca.getExplainedVarianceRatio(), 100, "%%%.2f"));
        System.out.println("Kümülatif varyans         : " + format(pca.cumulativeVarianceRatio(), 100, "%%%.2f"));
        System.out.println("Eşik için gereken bileşen : " + result.varianceThresholds());
        System.out.println("\nTemel bileşenler (özvektörler):");
        double[][] components = pca.getComponents();
        for (int i = 0; i < components.length; i++) {
            StringBuilder terms = new StringBuilder();
            for (int f = 0; f < components[i].length; f++) {
                terms.append(String.format(Locale.ROOT, "%s=%+.3f  ", result.data().featureNames().get(f),
                        components[i][f]));
            }
            System.out.printf("  PC%d: %s%n", i + 1, terms.toString().trim());
        }
        VerificationResult v = result.verification();
        System.out.printf(Locale.ROOT, "%nMatematiksel doğrulama: %s (en büyük hata %.2e, tolerans %.0e)%n",
                v.match() ? "BAŞARILI" : "BAŞARISIZ", v.maxError(), v.tolerance());
        SeparabilityResult s = result.separability();
        if (s != null) {
            System.out.printf(Locale.ROOT, "k-NN doğruluğu  : 4 özellik %%%.1f  |  2 bileşen %%%.1f%n",
                    s.knnAccuracy4Features() * 100, s.knnAccuracy2Components() * 100);
            System.out.printf(Locale.ROOT, "Silhouette skoru: 4 özellik %.3f  |  2 bileşen %.3f%n",
                    s.silhouette4Features(), s.silhouette2Components());
        }
    }

    private static String format(double[] values, double scale, String pattern) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            sb.append(i > 0 ? ", " : "").append(String.format(Locale.ROOT, pattern, values[i] * scale));
        }
        return sb.append(']').toString();
    }

    // ================================================================ hata demosu
    /** Hata yönetimi ve doğrulama aspect'lerinin davranışını gösterir. */
    private static void runErrorDemo(AopContext ctx) {
        System.out.printf("%n%s%nHATA YÖNETİMİ DEMOSU%n%s%n", LINE, LINE);
        DataLoader loader = ctx.newDataLoader();
        Random random = new Random(42);

        System.out.println("\n[1] Var olmayan CSV dosyası -> yedek plan (fallback) ile gömülü veri setinden yükleme");
        IrisDataset dataset = loader.load("olmayan_dosya.csv");
        System.out.printf("    Sonuç: %d satır yüklendi (program durmadı)%n", dataset.size());

        Map<String, Runnable> scenarios = new LinkedHashMap<>();
        scenarios.put("[2] NaN içeren veri ile PCA.fit -> ValidationAspect",
                () -> ctx.newPca(ComponentSelection.count(2)).fit(new double[][]{{1, 2}, {Double.NaN, 1}, {3, 4}}));
        scenarios.put("[3] n_components=10, ama 4 özellik var -> çapraz kural",
                () -> ctx.newPca(ComponentSelection.count(10)).fit(randomMatrix(random, 20, 4)));
        scenarios.put("[4] fit edilmeden transform -> ön koşul",
                () -> ctx.newPca(ComponentSelection.count(2)).transform(randomMatrix(random, 5, 4)));
        scenarios.put("[5] Yanlış özellik sayısıyla transform",
                () -> ctx.newPca(ComponentSelection.count(2)).fit(randomMatrix(random, 20, 4))
                        .transform(randomMatrix(random, 5, 3)));
        scenarios.put("[6] Satır uzunlukları farklı (dikdörtgen olmayan) matris ile fit",
                () -> ctx.newPca(ComponentSelection.count(1)).fit(new double[][]{{1, 2, 3}, {4, 5}}));
        scenarios.put("[7] Sabit sütunlu veri ile standartlaştırma",
                () -> loader.standardize(new double[][]{{1, 1, 1}, {1, 1, 1}, {1, 1, 1}}));
        scenarios.put("[8] Geçersiz bileşen oranı (1.5)",
                () -> ctx.newPca(ComponentSelection.varianceRatio(1.5)).fit(randomMatrix(random, 20, 4)));
        scenarios.put("[9] null veri ile fit",
                () -> ctx.newPca(ComponentSelection.all()).fit(null));

        scenarios.forEach((title, action) -> {
            System.out.println("\n" + title);
            try {
                action.run();
                System.out.println("    (beklenmedik şekilde başarılı)");
            } catch (IrisPcaException e) {
                System.out.printf("    Yakalandı -> %s: %s%n", e.getClass().getSimpleName(), e.getMessage());
            }
        });
        System.out.printf("%nToplam kaydedilen hata: %d%n", ctx.getErrors().getErrors().size());
    }

    private static double[][] randomMatrix(Random random, int rows, int cols) {
        double[][] m = new double[rows][cols];
        for (double[] row : m) {
            Arrays.setAll(row, i -> random.nextDouble());
        }
        return m;
    }

    // ================================================================ argümanlar
    private static Map<String, String> parseArgs(String[] args) {
        Map<String, String> options = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--demo-errors":
                case "--verbose":
                case "--no-memory":
                case "--help":
                    options.put(arg.substring(2), "true");
                    break;
                case "-h":
                    options.put("help", "true");
                    break;
                case "--source":
                case "--components":
                case "--output":
                case "--slow-ms":
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException(arg + " bir değer bekliyor");
                    }
                    options.put(arg.substring(2), args[++i]);
                    break;
                default:
                    throw new IllegalArgumentException("bilinmeyen seçenek: " + arg);
            }
        }
        return options;
    }

    private static void printUsage() {
        System.out.println(String.join(System.lineSeparator(),
                "Kullanım: run.bat [seçenekler]   (Linux/macOS: ./run.sh)",
                "  --source <dosya>      CSV dosyası (varsayılan data/iris.csv; yoksa gömülü veri seti)",
                "  --components <değer>  bileşen sayısı (2), varyans oranı (0.95) veya all",
                "  --output <klasör>     çıktı klasörü (varsayılan outputs)",
                "  --demo-errors         hata yakalama senaryolarını çalıştır",
                "  --verbose             konsolda DEBUG logları",
                "  --slow-ms <ms>        yavaş çağrı uyarı eşiği (varsayılan 1500)",
                "  --no-memory           bellek ölçümünü kapat"));
    }
}
