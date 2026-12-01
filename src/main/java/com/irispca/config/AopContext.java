package com.irispca.config;

import com.irispca.analysis.Analyzer;
import com.irispca.analysis.PcaAnalyzer;
import com.irispca.aop.AspectWeaver;
import com.irispca.aop.aspects.ErrorHandlingAspect;
import com.irispca.aop.aspects.LoggingAspect;
import com.irispca.aop.aspects.PerformanceAspect;
import com.irispca.aop.aspects.TimingAspect;
import com.irispca.aop.aspects.ValidationAspect;
import com.irispca.data.DataLoader;
import com.irispca.data.IrisDataLoader;
import com.irispca.pca.ComponentSelection;
import com.irispca.pca.PCA;
import com.irispca.pca.PcaModel;
import com.irispca.pipeline.IrisPcaPipeline;
import com.irispca.pipeline.JsonResultExporter;
import com.irispca.pipeline.Pipeline;
import com.irispca.pipeline.ResultExporter;
import com.irispca.report.Json;
import com.irispca.visualization.ChartVisualizer;
import com.irispca.visualization.Visualizer;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Örücüyü (weaver), aspect örneklerini ve örülmüş nesneleri üreten
 * fabrika metodlarını bir arada tutar. Uygulamadaki tüm iş nesneleri buradan
 * alınır; böylece hepsi otomatik olarak aspect'lerle sarılmış olur.
 */
public final class AopContext {

    private final AspectWeaver weaver;
    private final ErrorHandlingAspect errors;
    private final LoggingAspect logging;
    private final PerformanceAspect performance;
    private final TimingAspect timing;
    private final ValidationAspect validation;

    AopContext(AspectWeaver weaver, ErrorHandlingAspect errors, LoggingAspect logging,
               PerformanceAspect performance, TimingAspect timing, ValidationAspect validation) {
        this.weaver = weaver;
        this.errors = errors;
        this.logging = logging;
        this.performance = performance;
        this.timing = timing;
        this.validation = validation;
    }

    // ------------------------------------------------------------ fabrikalar
    public <T> T weave(T target, Class<T> interfaceType) {
        return weaver.weave(target, interfaceType);
    }

    /** Örülmüş yeni bir PCA modeli. */
    public PcaModel newPca(ComponentSelection selection) {
        return weave(new PCA(selection), PcaModel.class);
    }

    public DataLoader newDataLoader() {
        return weave(new IrisDataLoader(), DataLoader.class);
    }

    public Analyzer newAnalyzer() {
        return weave(new PcaAnalyzer(this::newPca), Analyzer.class);
    }

    public Visualizer newVisualizer(Path figureDir) {
        return weave(new ChartVisualizer(figureDir), Visualizer.class);
    }

    /** Tüm bileşenleri örülmüş haliyle birbirine bağlayarak analiz akışını kurar. */
    public Pipeline newPipeline(String source, Path outputDir, ComponentSelection selection) {
        ResultExporter exporter = weave(new JsonResultExporter(), ResultExporter.class);
        IrisPcaPipeline pipeline = new IrisPcaPipeline(source, outputDir, selection, newDataLoader(),
                this::newPca, newAnalyzer(), newVisualizer(outputDir.resolve("figures")), exporter);
        return weave(pipeline, Pipeline.class);
    }

    // ------------------------------------------------------------ raporlar
    public Map<String, Object> reports() {
        Map<String, Object> reports = new LinkedHashMap<>();
        reports.put("performance", performance.report());
        reports.put("validation", validation.report());
        reports.put("errors", errors.report());
        reports.put("timing_records", timing.getRecords());
        return reports;
    }

    /** Tüm AOP raporlarını JSON/CSV olarak yazar. */
    public Map<String, Path> export(Path reportDir) throws IOException {
        Map<String, Path> paths = new LinkedHashMap<>();
        paths.put("performance_json", performance.exportJson(reportDir.resolve("performance_metrics.json")));
        paths.put("performance_csv", performance.exportCsv(reportDir.resolve("performance_metrics.csv")));
        paths.put("validation", Json.writeFile(reportDir.resolve("validation_report.json"), validation.report()));
        paths.put("errors", Json.writeFile(reportDir.resolve("errors_report.json"), errors.report()));
        paths.put("timing", Json.writeFile(reportDir.resolve("timing_records.json"), timing.getRecords()));
        return paths;
    }

    public AspectWeaver getWeaver() {
        return weaver;
    }

    public ErrorHandlingAspect getErrors() {
        return errors;
    }

    public LoggingAspect getLogging() {
        return logging;
    }

    public PerformanceAspect getPerformance() {
        return performance;
    }

    public TimingAspect getTiming() {
        return timing;
    }

    public ValidationAspect getValidation() {
        return validation;
    }
}
