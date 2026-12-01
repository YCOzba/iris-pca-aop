package com.irispca.data;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ham (ön işlenmemiş) Iris veri seti tablosu.
 *
 * <p>Her satır bir çiçek örneğidir: 4 sayısal ölçüm (cm) ve tür adı. Eksik
 * veya sayıya çevrilemeyen ölçümler {@link Double#NaN} olarak tutulur.
 * Sınıf değiştirilemezdir (immutable): getter'lar kopyaları döndürür.</p>
 */
public final class IrisDataset {

    public static final List<String> FEATURE_NAMES =
            List.of("sepal_length", "sepal_width", "petal_length", "petal_width");
    public static final String TARGET_COLUMN = "species";
    public static final List<String> TARGET_NAMES = List.of("setosa", "versicolor", "virginica");
    public static final Map<String, String> FEATURE_LABELS_TR;

    static {
        Map<String, String> labels = new LinkedHashMap<>();
        labels.put("sepal_length", "Çanak yaprak uzunluğu (cm)");
        labels.put("sepal_width", "Çanak yaprak genişliği (cm)");
        labels.put("petal_length", "Taç yaprak uzunluğu (cm)");
        labels.put("petal_width", "Taç yaprak genişliği (cm)");
        FEATURE_LABELS_TR = Collections.unmodifiableMap(labels);
    }

    private final List<String> columns;
    private final double[][] features;
    private final String[] species;
    private final String source;

    /**
     * @param columns  dosyada bulunan sütun adları (doğrulama için saklanır)
     * @param features n × 4 ölçüm matrisi ({@link #FEATURE_NAMES} sırasıyla)
     * @param species  her satırın tür adı
     * @param source   verinin kaynağı (dosya yolu veya "builtin")
     */
    public IrisDataset(List<String> columns, double[][] features, String[] species, String source) {
        this.columns = List.copyOf(columns);
        this.features = new double[features.length][];
        for (int i = 0; i < features.length; i++) {
            this.features[i] = features[i].clone();
        }
        this.species = species.clone();
        this.source = source;
    }

    public int size() {
        return features.length;
    }

    public boolean isEmpty() {
        return features.length == 0;
    }

    public List<String> getColumns() {
        return columns;
    }

    public boolean hasColumns(List<String> required) {
        return columns.containsAll(required);
    }

    public double[][] getFeatures() {
        double[][] copy = new double[features.length][];
        for (int i = 0; i < features.length; i++) {
            copy[i] = features[i].clone();
        }
        return copy;
    }

    public double getValue(int row, int feature) {
        return features[row][feature];
    }

    public double[] getRow(int row) {
        return features[row].clone();
    }

    public String[] getSpecies() {
        return species.clone();
    }

    public String getSpecies(int row) {
        return species[row];
    }

    public String getSource() {
        return source;
    }

    /** Satırları tür adına göre gruplar (satır indeksleri). */
    public Map<String, List<Integer>> indicesBySpecies() {
        Map<String, List<Integer>> groups = new LinkedHashMap<>();
        for (int i = 0; i < species.length; i++) {
            groups.computeIfAbsent(species[i], k -> new java.util.ArrayList<>()).add(i);
        }
        return groups;
    }

    /** Aynı ölçümlere ve aynı türe sahip satırlar eşit kabul edilir. */
    boolean sameRow(int a, int b) {
        return Arrays.equals(features[a], features[b]) && java.util.Objects.equals(species[a], species[b]);
    }

    @Override
    public String toString() {
        return "IrisDataset(" + size() + " satır, kaynak=" + source + ")";
    }
}
