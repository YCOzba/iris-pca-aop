package com.irispca.pipeline;

import com.irispca.analysis.Analyzer;
import com.irispca.analysis.SeparabilityResult;
import com.irispca.analysis.VerificationResult;
import com.irispca.data.DataLoader;
import com.irispca.data.DatasetSummary;
import com.irispca.data.IrisDataset;
import com.irispca.data.PreparedData;
import com.irispca.pca.ComponentSelection;
import com.irispca.pca.PcaModel;
import com.irispca.visualization.Visualizer;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Adımları sırasıyla çalıştıran orkestra sınıfı.
 *
 * <p>Tüm iş bileşenleri kurucu üzerinden dışarıdan verilir (constructor
 * injection). AOP yapılandırması bu bileşenlerin örülmüş (proxy) hallerini
 * verdiği için her adım ayrı ayrı loglanır, ölçülür ve doğrulanır; bu sınıf
 * AOP'nin varlığından habersizdir.</p>
 */
public class IrisPcaPipeline implements Pipeline {

    private final String source;
    private final Path outputDir;
    private final ComponentSelection selection;
    private final DataLoader loader;
    private final Function<ComponentSelection, PcaModel> pcaFactory;
    private final Analyzer analyzer;
    private final Visualizer visualizer;
    private final ResultExporter exporter;

    public IrisPcaPipeline(String source, Path outputDir, ComponentSelection selection, DataLoader loader,
                           Function<ComponentSelection, PcaModel> pcaFactory, Analyzer analyzer,
                           Visualizer visualizer, ResultExporter exporter) {
        this.source = source;
        this.outputDir = outputDir;
        this.selection = selection;
        this.loader = loader;
        this.pcaFactory = pcaFactory;
        this.analyzer = analyzer;
        this.visualizer = visualizer;
        this.exporter = exporter;
    }

    @Override
    public PipelineResult run() {
        // 1) Veri setinin yüklenmesi ve tanıtılması
        IrisDataset dataset = loader.load(source);
        DatasetSummary summary = loader.describe(dataset);

        // 2) Ön işleme: temizleme + etiket kodlama + z-skor standartlaştırma
        PreparedData data = loader.preprocess(dataset);

        // 3) PCA
        PcaModel pca = pcaFactory.apply(selection).fit(data.x());
        double[][] z = pca.transform(data.x());

        // 4) Doğrulama ve yorumlama
        VerificationResult verification = analyzer.verify(data.x(), pca);
        Map<String, Integer> thresholds = analyzer.componentsForVariance(pca);
        Map<Integer, Double> reconstruction = analyzer.reconstructionErrors(data.x());
        SeparabilityResult separability = pca.getNComponents() >= 2
                ? analyzer.classSeparability(data.x(), z, data.y()) : null;

        // 5) Görselleştirme
        List<Path> figures = visualize(dataset, data, pca, z, reconstruction);

        // 6) Raporlama
        PipelineResult result = new PipelineResult(dataset, summary, data, pca, z, verification, thresholds,
                reconstruction, separability, figures);
        exporter.export(result, outputDir.resolve("reports"));
        return result;
    }

    private List<Path> visualize(IrisDataset dataset, PreparedData data, PcaModel pca, double[][] z,
                                 Map<Integer, Double> reconstruction) {
        List<Path> figures = new ArrayList<>();
        figures.add(visualizer.plotFeatureDistributions(dataset));
        figures.add(visualizer.plotCorrelationHeatmap(dataset));
        figures.add(visualizer.plotPairplot(dataset));
        figures.add(visualizer.plotScree(pca));
        int k = pca.getNComponents();
        if (k >= 2) {
            figures.add(visualizer.plotPca2d(z, data.y(), pca));
        }
        if (k >= 3) {
            figures.add(visualizer.plotPca3d(z, data.y(), pca));
        }
        if (k >= 2) {
            figures.add(visualizer.plotBiplot(z, data.y(), pca, data.featureNames()));
        }
        figures.add(visualizer.plotLoadingsHeatmap(pca, data.featureNames()));
        figures.add(visualizer.plotReconstructionError(reconstruction));
        return figures;
    }

    @Override
    public String toString() {
        return "IrisPcaPipeline(source=" + source + ", n_components=" + selection + ")";
    }
}
