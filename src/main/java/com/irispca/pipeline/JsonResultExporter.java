package com.irispca.pipeline;

import com.irispca.math.Stats;
import com.irispca.pca.PcaModel;
import com.irispca.report.Json;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Sonuçları {@code pca_results.json} (tüm sayısal sonuçlar) ve
 * {@code pca_projection.csv} (bileşen uzayındaki 150 örnek) olarak yazar.
 */
public class JsonResultExporter implements ResultExporter {

    @Override
    public Path export(PipelineResult result, Path reportDir) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("dataset", result.summary());
        payload.put("preprocessing", result.data().report());
        payload.put("pca", pcaSummary(result.pca(), result.data().featureNames()));
        payload.put("verification", result.verification());
        payload.put("components_needed_for_variance", result.varianceThresholds());
        payload.put("reconstruction_mse_by_k", result.reconstruction());
        payload.put("class_separability", result.separability());
        try {
            Path json = Json.writeFile(reportDir.resolve("pca_results.json"), payload);
            writeProjection(result, reportDir.resolve("pca_projection.csv"));
            return json;
        } catch (IOException e) {
            throw new UncheckedIOException("rapor yazılamadı: " + reportDir, e);
        }
    }

    /** PCA modelinin JSON'a yazılacak özeti (6 basamağa yuvarlanmış). */
    static Map<String, Object> pcaSummary(PcaModel pca, List<String> featureNames) {
        int k = pca.getNComponents();
        double[] cumulative = pca.cumulativeVarianceRatio();
        double[][] components = pca.getComponents();
        double[][] loadings = pca.loadings();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("n_components", k);
        summary.put("eigenvalues_all", round(pca.getAllEigenvalues()));
        summary.put("explained_variance", round(pca.getExplainedVariance()));
        summary.put("explained_variance_ratio", round(pca.getExplainedVarianceRatio()));
        double[] firstK = new double[k];
        System.arraycopy(cumulative, 0, firstK, 0, k);
        summary.put("cumulative_variance_ratio", round(firstK));
        Map<String, Object> componentMap = new LinkedHashMap<>();
        for (int c = 0; c < k; c++) {
            Map<String, Double> weights = new LinkedHashMap<>();
            for (int f = 0; f < featureNames.size(); f++) {
                weights.put(featureNames.get(f), Stats.round(components[c][f], 6));
            }
            componentMap.put("PC" + (c + 1), weights);
        }
        summary.put("components", componentMap);
        Map<String, Object> loadingMap = new LinkedHashMap<>();
        for (int f = 0; f < featureNames.size(); f++) {
            Map<String, Double> row = new LinkedHashMap<>();
            for (int c = 0; c < k; c++) {
                row.put("PC" + (c + 1), Stats.round(loadings[f][c], 6));
            }
            loadingMap.put(featureNames.get(f), row);
        }
        summary.put("loadings", loadingMap);
        double[][] covariance = pca.getCovariance();
        double[][] rounded = new double[covariance.length][];
        for (int i = 0; i < covariance.length; i++) {
            rounded[i] = round(covariance[i]);
        }
        summary.put("covariance_matrix", rounded);
        return summary;
    }

    private static void writeProjection(PipelineResult result, Path path) throws IOException {
        StringBuilder csv = new StringBuilder();
        int k = result.z()[0].length;
        for (int c = 0; c < k; c++) {
            csv.append("PC").append(c + 1).append(',');
        }
        csv.append("species\n");
        List<String> names = result.data().targetNames();
        for (int i = 0; i < result.z().length; i++) {
            for (double v : result.z()[i]) {
                csv.append(String.format(Locale.ROOT, "%.10f,", v));
            }
            csv.append(names.get(result.data().y()[i])).append('\n');
        }
        Files.writeString(path, csv.toString(), StandardCharsets.UTF_8);
    }

    private static double[] round(double[] values) {
        double[] rounded = new double[values.length];
        for (int i = 0; i < values.length; i++) {
            rounded[i] = Stats.round(values[i], 6);
        }
        return rounded;
    }

    @Override
    public String toString() {
        return "JsonResultExporter";
    }
}
