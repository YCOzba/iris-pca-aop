package com.irispca.config;

import com.irispca.aop.JoinPoint;
import com.irispca.aop.validation.ValidationRule;
import com.irispca.aop.validation.Validator;
import com.irispca.data.IrisDataset;
import com.irispca.data.PreparedData;
import com.irispca.pca.ComponentSelection;
import com.irispca.pca.PcaModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.irispca.aop.validation.Validators.allFinite;
import static com.irispca.aop.validation.Validators.is2dNumeric;
import static com.irispca.aop.validation.Validators.isStandardized;
import static com.irispca.aop.validation.Validators.minColumns;
import static com.irispca.aop.validation.Validators.minSamples;
import static com.irispca.aop.validation.Validators.noMissingValues;
import static com.irispca.aop.validation.Validators.nonZeroVariance;
import static com.irispca.aop.validation.Validators.notNull;

/**
 * Projenin tüm doğrulama kuralları (bildirimsel).
 *
 * <p>Kurallar iş sınıflarının içinde değil, burada tek bir yerde tanımlanır.
 * Bir kural eklemek veya kaldırmak için yalnızca bu dosya düzenlenir.</p>
 */
public final class ValidationRules {

    private ValidationRules() {
    }

    public static List<ValidationRule> build() {
        List<ValidationRule> rules = new ArrayList<>();

        // --- veri yükleme ve ön işleme
        rules.add(ValidationRule.forMethod("IrisDataLoader.load*")
                .result(notNull(), datasetNotEmpty(), hasRequiredColumns()));
        rules.add(ValidationRule.forMethod("IrisDataLoader.describe")
                .param("dataset", notNull(), datasetNotEmpty(), hasRequiredColumns()));
        rules.add(ValidationRule.forMethod("IrisDataLoader.clean")
                .param("dataset", notNull(), datasetNotEmpty(), hasRequiredColumns()));
        rules.add(ValidationRule.forMethod("IrisDataLoader.preprocess")
                .param("dataset", notNull(), datasetNotEmpty(), hasRequiredColumns(), minRows(10))
                .result(preparedDataValid()));
        rules.add(ValidationRule.forMethod("IrisDataLoader.standardize")
                .param("x", notNull(), is2dNumeric(), noMissingValues(), allFinite(), nonZeroVariance()));

        // --- PCA
        rules.add(ValidationRule.forMethod("PCA.fit")
                .param("x", notNull(), is2dNumeric(), noMissingValues(), allFinite(), minSamples(2))
                .cross(validComponentSelection(), componentsNotMoreThanFeatures())
                .result(ratiosValid(), componentsOrthonormal()));
        rules.add(ValidationRule.forMethod("PCA.transform")
                .param("x", notNull(), is2dNumeric(), noMissingValues(), allFinite())
                .cross(isFitted(), sameFeatureCount("x")));
        rules.add(ValidationRule.forMethod("PCA.inverseTransform")
                .param("z", notNull(), is2dNumeric())
                .cross(isFitted()));
        rules.add(ValidationRule.forMethod("PCA.reconstructionError")
                .param("x", notNull(), is2dNumeric())
                .cross(isFitted(), sameFeatureCount("x")));

        // --- analiz ve görselleştirme
        rules.add(ValidationRule.forMethod("PcaAnalyzer.classSeparability")
                .param("z", minColumns(2))
                .cross(sameRowCount()));
        rules.add(ValidationRule.forMethod("ChartVisualizer.plotPca2d").param("z", minColumns(2)));
        rules.add(ValidationRule.forMethod("ChartVisualizer.plotPca3d").param("z", minColumns(3)));
        rules.add(ValidationRule.forMethod("ChartVisualizer.plotBiplot").param("z", minColumns(2)));
        return rules;
    }

    // ================================================================ veri seti kuralları
    static Validator datasetNotEmpty() {
        return Validator.of("not_empty", (value, jp) -> {
            if (value instanceof IrisDataset && ((IrisDataset) value).isEmpty()) {
                throw new IllegalArgumentException("veri seti boş");
            }
        });
    }

    static Validator hasRequiredColumns() {
        List<String> required = new ArrayList<>(IrisDataset.FEATURE_NAMES);
        required.add(IrisDataset.TARGET_COLUMN);
        return Validator.of("has_columns", (value, jp) -> {
            IrisDataset dataset = (IrisDataset) value;
            if (!dataset.hasColumns(required)) {
                List<String> missing = new ArrayList<>(required);
                missing.removeAll(dataset.getColumns());
                throw new IllegalArgumentException("eksik sütunlar: " + missing);
            }
        });
    }

    static Validator minRows(int n) {
        return Validator.of("min_rows(" + n + ")", (value, jp) -> {
            int size = ((IrisDataset) value).size();
            if (size < n) {
                throw new IllegalArgumentException("en az " + n + " satır gerekli, " + size + " var");
            }
        });
    }

    /** Ön işleme çıktısı: standartlaştırılmış, eksiksiz ve X/y boyları uyumlu olmalı. */
    static Validator preparedDataValid() {
        Validator standardized = isStandardized(1e-6);
        Validator complete = noMissingValues();
        return Validator.of("prepared_output_valid", (value, jp) -> {
            PreparedData data = (PreparedData) value;
            standardized.validate(data.x(), jp);
            complete.validate(data.x(), jp);
            if (data.x().length != data.y().length) {
                throw new IllegalArgumentException("X ve y satır sayıları uyuşmuyor");
            }
        });
    }

    // ================================================================ PCA kuralları
    private static PcaModel pcaOf(JoinPoint jp) {
        return (PcaModel) jp.getTarget();
    }

    /** Bileşen sayısı ≥ 1 veya varyans oranı (0, 1) aralığında olmalı. */
    static Validator validComponentSelection() {
        return Validator.of("valid_n_components", (value, jp) -> {
            ComponentSelection selection = pcaOf(jp).getSelection();
            if (selection.getMode() == ComponentSelection.Mode.COUNT && selection.getCount() < 1) {
                throw new IllegalArgumentException("bileşen sayısı pozitif olmalı, " + selection.getCount() + " verildi");
            }
            double ratio = selection.getRatio();
            if (selection.getMode() == ComponentSelection.Mode.VARIANCE_RATIO && !(ratio > 0 && ratio < 1)) {
                throw new IllegalArgumentException("varyans oranı (0, 1) aralığında olmalı, " + ratio + " verildi");
            }
        });
    }

    static Validator componentsNotMoreThanFeatures() {
        return Validator.of("n_components<=n_features", (value, jp) -> {
            ComponentSelection selection = pcaOf(jp).getSelection();
            double[][] x = (double[][]) ((Map<?, ?>) value).get("x");
            if (selection.getMode() == ComponentSelection.Mode.COUNT && x != null && x.length > 0
                    && selection.getCount() > Math.min(x.length, x[0].length)) {
                throw new IllegalArgumentException("bileşen sayısı (" + selection.getCount()
                        + ") özellik sayısından (" + x[0].length + ") büyük olamaz");
            }
        });
    }

    static Validator isFitted() {
        return Validator.of("is_fitted", (value, jp) -> {
            if (!pcaOf(jp).isFitted()) {
                throw new IllegalStateException("model henüz fit edilmedi; önce fit() çağrılmalı");
            }
        });
    }

    static Validator sameFeatureCount(String param) {
        return Validator.of("same_n_features", (value, jp) -> {
            double[][] x = (double[][]) ((Map<?, ?>) value).get(param);
            int expected = pcaOf(jp).getNFeatures();
            if (x != null && x.length > 0 && x[0].length != expected) {
                throw new IllegalArgumentException("model " + expected + " özellikle eğitildi, "
                        + x[0].length + " özellikli veri geldi");
            }
        });
    }

    /** Son koşul: açıklanan varyans oranları [0, 1] aralığında, büyükten küçüğe ve toplamı ≤ 1. */
    static Validator ratiosValid() {
        return Validator.of("ratios_valid", (value, jp) -> {
            double[] ratios = ((PcaModel) value).getExplainedVarianceRatio();
            double sum = 0;
            for (int i = 0; i < ratios.length; i++) {
                if (ratios[i] < 0 || ratios[i] > 1) {
                    throw new IllegalArgumentException("oran [0,1] dışında: " + ratios[i]);
                }
                if (i > 0 && ratios[i] > ratios[i - 1] + 1e-12) {
                    throw new IllegalArgumentException("oranlar büyükten küçüğe sıralı değil");
                }
                sum += ratios[i];
            }
            if (sum > 1 + 1e-8) {
                throw new IllegalArgumentException("oranların toplamı 1'den büyük: " + sum);
            }
        });
    }

    /** Son koşul: bileşenler birim uzunlukta ve birbirine dik (W·Wᵀ = I). */
    static Validator componentsOrthonormal() {
        return Validator.of("components_orthonormal", (value, jp) -> {
            double[][] w = ((PcaModel) value).getComponents();
            for (int i = 0; i < w.length; i++) {
                for (int j = 0; j < w.length; j++) {
                    double dot = 0;
                    for (int f = 0; f < w[i].length; f++) {
                        dot += w[i][f] * w[j][f];
                    }
                    if (Math.abs(dot - (i == j ? 1 : 0)) > 1e-8) {
                        throw new IllegalArgumentException("bileşenler ortonormal değil (" + i + "," + j + ")");
                    }
                }
            }
        });
    }

    static Validator sameRowCount() {
        return Validator.of("same_row_count", (value, jp) -> {
            Map<?, ?> args = (Map<?, ?>) value;
            double[][] x = (double[][]) args.get("x");
            double[][] z = (double[][]) args.get("z");
            int[] y = (int[]) args.get("y");
            if (x.length != z.length || x.length != y.length) {
                throw new IllegalArgumentException("x, z ve y satır sayıları uyuşmuyor");
            }
        });
    }
}
