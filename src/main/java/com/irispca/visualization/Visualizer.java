package com.irispca.visualization;

import com.irispca.aop.aspects.PerformanceAspect.MethodMetrics;
import com.irispca.data.IrisDataset;
import com.irispca.pca.PcaModel;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Sonuçları grafiklere döken bileşenin arayüzü. Her metod oluşturduğu PNG'nin yolunu döndürür. */
public interface Visualizer {

    Path plotFeatureDistributions(IrisDataset dataset);

    Path plotCorrelationHeatmap(IrisDataset dataset);

    Path plotPairplot(IrisDataset dataset);

    Path plotScree(PcaModel pca);

    Path plotPca2d(double[][] z, int[] y, PcaModel pca);

    Path plotPca3d(double[][] z, int[] y, PcaModel pca);

    Path plotBiplot(double[][] z, int[] y, PcaModel pca, List<String> featureNames);

    Path plotLoadingsHeatmap(PcaModel pca, List<String> featureNames);

    Path plotReconstructionError(Map<Integer, Double> errors);

    Path plotPerformance(List<MethodMetrics> metrics);

    Path getOutputDir();
}
