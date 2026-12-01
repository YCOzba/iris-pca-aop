package com.irispca.data;

import com.irispca.exception.DataLoadException;
import com.irispca.math.Stats;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Iris veri setini yükleyen, özetleyen ve ön işleyen sınıf.
 *
 * <p>Bu sınıf yalnızca iş mantığını içerir: loglama, zamanlama, doğrulama ve
 * hata yönetimi kodu YOKTUR. Bunların hepsi aspect'ler tarafından dışarıdan
 * eklenir.</p>
 */
public class IrisDataLoader implements DataLoader {

    private final boolean dropDuplicates;

    public IrisDataLoader() {
        this(false);
    }

    public IrisDataLoader(boolean dropDuplicates) {
        this.dropDuplicates = dropDuplicates;
    }

    // ------------------------------------------------------------------ yükleme
    @Override
    public IrisDataset load(String source) {
        if (source == null) {
            return loadBuiltin();
        }
        Path path = Path.of(source);
        if (!Files.exists(path)) {
            throw new DataLoadException("veri dosyası bulunamadı: " + path);
        }
        try {
            return parseCsv(Files.readAllLines(path, StandardCharsets.UTF_8), path.toString());
        } catch (IOException e) {
            // Unchecked'e çevrilir; ErrorHandlingAspect bu tipte yeniden dener (@Retry).
            throw new UncheckedIOException("veri dosyası okunamadı: " + path, e);
        }
    }

    @Override
    public IrisDataset loadBuiltin() {
        return parseCsv(BuiltinIrisData.CSV.lines().toList(), "builtin");
    }

    /** CSV satırlarını veri setine çevirir; başlıktaki sütun adları normalize edilir. */
    private IrisDataset parseCsv(List<String> lines, String source) {
        if (lines.isEmpty()) {
            return new IrisDataset(List.of(), new double[0][], new String[0], source);
        }
        List<String> columns = new ArrayList<>();
        for (String header : lines.get(0).split(",")) {
            columns.add(normalizeColumn(header));
        }
        int[] featureIndex = new int[IrisDataset.FEATURE_NAMES.size()];
        for (int f = 0; f < featureIndex.length; f++) {
            featureIndex[f] = columns.indexOf(IrisDataset.FEATURE_NAMES.get(f));
        }
        int targetIndex = columns.indexOf(IrisDataset.TARGET_COLUMN);

        List<double[]> rows = new ArrayList<>();
        List<String> species = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) {
            if (line.isBlank()) {
                continue;
            }
            String[] cells = line.split(",", -1);
            double[] row = new double[featureIndex.length];
            for (int f = 0; f < featureIndex.length; f++) {
                row[f] = featureIndex[f] < 0 ? Double.NaN : parseNumber(cell(cells, featureIndex[f]));
            }
            rows.add(row);
            species.add(targetIndex < 0 ? "" : cell(cells, targetIndex).trim());
        }
        return new IrisDataset(columns, rows.toArray(new double[0][]), species.toArray(new String[0]), source);
    }

    private static String normalizeColumn(String header) {
        String name = header.trim().toLowerCase(Locale.ROOT).replace("(cm)", "").trim().replace(' ', '_');
        while (name.startsWith("_")) {
            name = name.substring(1);
        }
        while (name.endsWith("_")) {
            name = name.substring(0, name.length() - 1);
        }
        return name;
    }

    private static String cell(String[] cells, int index) {
        return index < cells.length ? cells[index] : "";
    }

    private static double parseNumber(String text) {
        try {
            return Double.parseDouble(text.trim());
        } catch (NumberFormatException e) {
            return Double.NaN; // eksik veya bozuk değer → NaN (temizlemede doldurulur)
        }
    }

    // --------------------------------------------------------------- tanıtım
    @Override
    public DatasetSummary describe(IrisDataset dataset) {
        double[][] x = dataset.getFeatures();
        List<String> names = IrisDataset.FEATURE_NAMES;

        List<FeatureStats> statistics = new ArrayList<>();
        Map<String, Integer> missing = new LinkedHashMap<>();
        for (int f = 0; f < names.size(); f++) {
            double[] all = Stats.column(x, f);
            double[] values = Arrays.stream(all).filter(v -> !Double.isNaN(v)).toArray();
            missing.put(names.get(f), all.length - values.length);
            statistics.add(new FeatureStats(names.get(f), IrisDataset.FEATURE_LABELS_TR.get(names.get(f)),
                    values.length, Stats.mean(values), Stats.std(values, 1),
                    Arrays.stream(values).min().orElse(Double.NaN), Stats.quantile(values, 0.25),
                    Stats.median(values), Stats.quantile(values, 0.75),
                    Arrays.stream(values).max().orElse(Double.NaN), Stats.variance(values, 1),
                    Stats.skewness(values)));
        }
        int missingSpecies = 0;
        for (String s : dataset.getSpecies()) {
            if (s == null || s.isEmpty()) {
                missingSpecies++;
            }
        }
        missing.put(IrisDataset.TARGET_COLUMN, missingSpecies);

        Map<String, Integer> distribution = new TreeMap<>();
        Map<String, double[]> classMeans = new TreeMap<>();
        dataset.indicesBySpecies().forEach((name, indices) -> {
            distribution.put(name, indices.size());
            double[] means = new double[names.size()];
            for (int f = 0; f < names.size(); f++) {
                final int feature = f;
                means[f] = Stats.round(indices.stream().mapToDouble(i -> x[i][feature]).average().orElse(Double.NaN), 3);
            }
            classMeans.put(name, means);
        });

        return new DatasetSummary(dataset.size(), names.size(), distribution, missing,
                countDuplicates(dataset), statistics, classMeans, Stats.correlationMatrix(x));
    }

    private static int countDuplicates(IrisDataset dataset) {
        int duplicates = 0;
        for (int i = 0; i < dataset.size(); i++) {
            for (int j = 0; j < i; j++) {
                if (dataset.sameRow(i, j)) {
                    duplicates++;
                    break;
                }
            }
        }
        return duplicates;
    }

    // ------------------------------------------------------------- ön işleme
    @Override
    public IrisDataset clean(IrisDataset dataset) {
        List<double[]> rows = new ArrayList<>();
        List<String> species = new ArrayList<>();
        for (int i = 0; i < dataset.size(); i++) {
            String s = dataset.getSpecies(i);
            if (s == null || s.isEmpty()) {
                continue; // etiketi olmayan satır kullanılamaz
            }
            boolean duplicate = false;
            if (dropDuplicates) {
                for (int j = 0; j < i && !duplicate; j++) {
                    duplicate = dataset.sameRow(i, j);
                }
            }
            if (!duplicate) {
                rows.add(dataset.getRow(i));
                species.add(s);
            }
        }
        // Eksik ölçümleri aynı türün medyanıyla doldur.
        for (int f = 0; f < IrisDataset.FEATURE_NAMES.size(); f++) {
            Map<String, List<Double>> known = new LinkedHashMap<>();
            for (int i = 0; i < rows.size(); i++) {
                if (!Double.isNaN(rows.get(i)[f])) {
                    known.computeIfAbsent(species.get(i), k -> new ArrayList<>()).add(rows.get(i)[f]);
                }
            }
            for (int i = 0; i < rows.size(); i++) {
                if (Double.isNaN(rows.get(i)[f]) && known.containsKey(species.get(i))) {
                    double[] values = known.get(species.get(i)).stream().mapToDouble(Double::doubleValue).toArray();
                    rows.get(i)[f] = Stats.median(values);
                }
            }
        }
        return new IrisDataset(dataset.getColumns(), rows.toArray(new double[0][]),
                species.toArray(new String[0]), dataset.getSource());
    }

    /**
     * Z-skor standartlaştırma: z = (x - μ) / σ.
     *
     * <p>PCA varyansa duyarlı olduğu için, büyük ölçekli bir özelliğin
     * (ör. cm yerine mm) bileşenlere baskın çıkmasını önler.</p>
     */
    @Override
    public Standardization standardize(double[][] x) {
        int d = x[0].length;
        double[] means = new double[d];
        double[] stds = new double[d];
        for (int f = 0; f < d; f++) {
            double[] column = Stats.column(x, f);
            means[f] = Stats.mean(column);
            stds[f] = Stats.std(column, 0);
        }
        double[][] z = new double[x.length][d];
        for (int i = 0; i < x.length; i++) {
            for (int f = 0; f < d; f++) {
                z[i][f] = (x[i][f] - means[f]) / stds[f];
            }
        }
        return new Standardization(z, means, stds);
    }

    @Override
    public PreparedData preprocess(IrisDataset dataset) {
        int before = dataset.size();
        int missing = 0;
        for (double[] row : dataset.getFeatures()) {
            for (double v : row) {
                if (Double.isNaN(v)) {
                    missing++;
                }
            }
        }
        IrisDataset cleaned = clean(dataset);
        double[][] raw = cleaned.getFeatures();
        int[] y = new int[cleaned.size()];
        for (int i = 0; i < y.length; i++) {
            y[i] = IrisDataset.TARGET_NAMES.indexOf(cleaned.getSpecies(i));
            if (y[i] < 0) {
                throw new DataLoadException("bilinmeyen tür adı: '" + cleaned.getSpecies(i) + "'");
            }
        }
        Standardization scaled = standardize(raw);
        return new PreparedData(scaled.z(), raw, y, IrisDataset.FEATURE_NAMES, IrisDataset.TARGET_NAMES,
                scaled.means(), scaled.stds(),
                new PreparedData.PreprocessingReport(before, cleaned.size(), missing,
                        dropDuplicates ? before - cleaned.size() : 0, "z-skor (StandardScaler eşdeğeri)"));
    }

    @Override
    public String toString() {
        return "IrisDataLoader(dropDuplicates=" + dropDuplicates + ")";
    }
}
