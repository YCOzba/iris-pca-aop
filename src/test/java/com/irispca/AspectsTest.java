package com.irispca;

import com.irispca.aop.aspects.ErrorHandlingAspect.ErrorRecord;
import com.irispca.aop.aspects.PerformanceAspect.MethodMetrics;
import com.irispca.aop.aspects.TimingAspect.TimingRecord;
import com.irispca.config.AopConfig;
import com.irispca.config.AopContext;
import com.irispca.data.DataLoader;
import com.irispca.data.DatasetSummary;
import com.irispca.data.IrisDataLoader;
import com.irispca.data.IrisDataset;
import com.irispca.exception.DataValidationException;
import com.irispca.exception.PipelineException;
import com.irispca.pca.ComponentSelection;
import com.irispca.pca.PcaModel;
import com.irispca.pipeline.PipelineResult;
import com.irispca.testing.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static com.irispca.testing.Assert.assertEquals;
import static com.irispca.testing.Assert.assertThrows;
import static com.irispca.testing.Assert.assertTrue;

/** Beş aspect'in gerçek yapılandırmayla (AopConfig) birlikte davranış testleri. */
public class AspectsTest {

    private final AopContext ctx = AopConfig.configure(1500, true);
    private final double[][] sample = {{1, 2, 3}, {2, 1, 0}, {4, 4, 1}, {0, 3, 2}, {5, 0, 1}};

    // ------------------------------------------------------------ doğrulama
    @Test
    public void validationRejectsMissingValues() {
        PcaModel pca = ctx.newPca(ComponentSelection.count(2));
        DataValidationException e = assertThrows(DataValidationException.class,
                () -> pca.fit(new double[][]{{1, 2}, {Double.NaN, 1}, {3, 4}}));
        assertEquals("x", e.getParameter());
        assertEquals("no_missing_values", e.getRule());
        assertEquals("PCA.fit", e.getMethod());
    }

    @Test
    public void crossRuleRejectsTooManyComponents() {
        DataValidationException e = assertThrows(DataValidationException.class,
                () -> ctx.newPca(ComponentSelection.count(10)).fit(sample));
        assertEquals("n_components<=n_features", e.getRule());
    }

    @Test
    public void preconditionRequiresFitBeforeTransform() {
        DataValidationException e = assertThrows(DataValidationException.class,
                () -> ctx.newPca(ComponentSelection.count(2)).transform(sample));
        assertEquals("is_fitted", e.getRule());
    }

    @Test
    public void standardizeRejectsConstantColumn() {
        DataValidationException e = assertThrows(DataValidationException.class,
                () -> ctx.newDataLoader().standardize(new double[][]{{1, 2}, {1, 3}, {1, 4}}));
        assertEquals("non_zero_variance", e.getRule());
    }

    @Test
    public void validationReportCountsChecks() {
        ctx.newPca(ComponentSelection.count(2)).fit(sample);
        Map<String, Object> report = ctx.getValidation().report();
        assertTrue((Long) report.get("passed") >= 9, "fit için en az 9 kontrol geçmeli: " + report);
        assertEquals(0L, report.get("failed"));
    }

    // ------------------------------------------------------------ hata yönetimi
    @Test
    public void fallbackLoadsBuiltinDatasetWhenFileIsMissing() {
        IrisDataset dataset = ctx.newDataLoader().load("olmayan_dosya.csv");
        assertEquals(150, dataset.size());
        ErrorRecord record = ctx.getErrors().getErrors().get(0);
        assertEquals("fallback:loadBuiltin", record.handling());
        assertEquals("DataLoadException", record.type());
    }

    /** İlk iki denemede IO hatası veren yükleyici. */
    static class FlakyLoader extends IrisDataLoader {
        int attempts;

        @Override
        public IrisDataset load(String source) {
            attempts++;
            if (attempts < 3) {
                throw new UncheckedIOException(new IOException("geçici disk hatası"));
            }
            return loadBuiltin();
        }
    }

    @Test
    public void retriesTransientIoErrors() {
        FlakyLoader flaky = new FlakyLoader();
        DataLoader loader = ctx.weave(flaky, DataLoader.class);
        assertEquals(150, loader.load("data/iris.csv").size());
        assertEquals(3, flaky.attempts);
        assertTrue(ctx.getErrors().getErrors().isEmpty(), "başarılı yeniden deneme hata olarak kaydedilmemeli");
    }

    /** Beklenmedik bir hata (NullPointerException) fırlatan yükleyici. */
    static class BrokenLoader extends IrisDataLoader {
        @Override
        public DatasetSummary describe(IrisDataset dataset) {
            throw new NullPointerException("beklenmedik");
        }
    }

    @Test
    public void unexpectedErrorsAreWrappedInPipelineException() {
        DataLoader loader = ctx.weave(new BrokenLoader(), DataLoader.class);
        PipelineException e = assertThrows(PipelineException.class, () -> loader.describe(loader.loadBuiltin()));
        assertTrue(e.getCause() instanceof NullPointerException, "asıl hata cause olarak saklanmalı");
        assertEquals("BrokenLoader.describe", e.getMethod());
    }

    @Test
    public void nestedErrorIsRecordedOnlyOnce() {
        // PcaAnalyzer.reconstructionErrors → (iç çağrı) PCA.fit → doğrulama hatası:
        // hata iki katmandan geçer ama yalnızca bir kez kaydedilmeli.
        double[][] withNaN = {{1, Double.NaN}, {2, 3}, {4, 5}};
        DataValidationException e = assertThrows(DataValidationException.class,
                () -> ctx.newAnalyzer().reconstructionErrors(withNaN));
        assertEquals("PCA.fit", e.getMethod());
        assertEquals(1, ctx.getErrors().getErrors().size());
    }

    // ------------------------------------------------------------ performans ve zamanlama
    @Test
    public void performanceAspectCountsCallsAndErrors() {
        PcaModel pca = ctx.newPca(ComponentSelection.count(2));
        pca.fit(sample);
        pca.fit(sample);
        assertThrows(DataValidationException.class, () -> pca.fit(null));
        MethodMetrics fit = metric("PCA.fit").orElseThrow();
        assertEquals(3, fit.calls());
        assertEquals(1, fit.errors());
        assertTrue(fit.allocMeanBytes() > 0, "bellek ölçülmeli");
    }

    @Test
    public void gettersAreNotIntercepted() {
        PcaModel pca = ctx.newPca(ComponentSelection.count(2)).fit(sample);
        pca.getMean();
        pca.getComponents();
        assertTrue(metric("PCA.getMean").isEmpty(), "getter ölçülmemeli");
    }

    @Test
    public void timingAspectRecordsDurations() {
        ctx.newPca(ComponentSelection.count(2)).fit(sample);
        List<TimingRecord> records = ctx.getTiming().getRecords();
        assertEquals(1, records.size());
        assertEquals("PCA.fit", records.get(0).method());
        assertTrue(records.get(0).wallMs() > 0 && records.get(0).success(), "süre pozitif olmalı");
    }

    // ------------------------------------------------------------ uçtan uca
    @Test
    public void pipelineRunsEndToEnd() throws IOException {
        Path dir = Files.createTempDirectory("iris-test");
        try {
            PipelineResult result = ctx.newPipeline(null, dir, ComponentSelection.all()).run();
            assertEquals(9, result.figures().size());
            assertEquals(0.729624, result.pca().getExplainedVarianceRatio()[0], 1e-6);
            assertTrue(result.verification().match(), "doğrulama başarılı olmalı");
            assertTrue(Files.exists(dir.resolve("reports/pca_results.json")), "rapor yazılmalı");
            assertTrue(metric("IrisPcaPipeline.run").isPresent(), "pipeline adımı ölçülmeli");
        } finally {
            try (Stream<Path> files = Files.walk(dir)) {
                files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
    }

    private Optional<MethodMetrics> metric(String method) {
        return ctx.getPerformance().metrics().stream().filter(m -> m.method().equals(method)).findFirst();
    }
}
