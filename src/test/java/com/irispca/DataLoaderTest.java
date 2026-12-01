package com.irispca;

import com.irispca.data.DatasetSummary;
import com.irispca.data.FeatureStats;
import com.irispca.data.IrisDataLoader;
import com.irispca.data.IrisDataset;
import com.irispca.data.Standardization;
import com.irispca.math.Stats;
import com.irispca.testing.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static com.irispca.testing.Assert.assertArrayEquals;
import static com.irispca.testing.Assert.assertEquals;
import static com.irispca.testing.Assert.assertTrue;

/** Veri yükleme, tanıtma ve ön işleme testleri. */
public class DataLoaderTest {

    private final IrisDataLoader loader = new IrisDataLoader();

    @Test
    public void loadsCsvFile() {
        IrisDataset dataset = loader.load("data/iris.csv");
        assertEquals(150, dataset.size());
        assertTrue(dataset.hasColumns(IrisDataset.FEATURE_NAMES), "4 özellik sütunu olmalı");
        assertEquals("setosa", dataset.getSpecies(0));
    }

    @Test
    public void builtinDatasetEqualsCsvFile() {
        IrisDataset csv = loader.load("data/iris.csv");
        IrisDataset builtin = loader.loadBuiltin();
        for (int i = 0; i < csv.size(); i++) {
            assertArrayEquals(csv.getRow(i), builtin.getRow(i), 0);
        }
    }

    @Test
    public void describeMatchesPandas() {
        DatasetSummary summary = loader.describe(loader.loadBuiltin());
        FeatureStats sepalLength = summary.statistics().get(0);
        assertEquals(5.8433, sepalLength.mean(), 1e-4);
        assertEquals(0.8281, sepalLength.std(), 1e-4);
        assertEquals(0.3149, sepalLength.skewness(), 1e-4);
        assertEquals(4.35, summary.statistics().get(2).median(), 1e-12);
        assertEquals(0.9629, summary.correlation()[2][3], 1e-4);
        assertEquals(1, summary.duplicateRows());
        assertEquals(50, summary.classDistribution().get("versicolor"));
    }

    @Test
    public void standardizeProducesZeroMeanUnitStd() {
        Standardization s = loader.standardize(loader.loadBuiltin().getFeatures());
        for (int f = 0; f < 4; f++) {
            double[] column = Stats.column(s.z(), f);
            assertEquals(0.0, Stats.mean(column), 1e-12);
            assertEquals(1.0, Stats.std(column, 0), 1e-12);
        }
    }

    @Test
    public void cleanFillsMissingValuesWithClassMedian() {
        IrisDataset dataset = new IrisDataset(List.of("sepal_length", "sepal_width", "petal_length", "petal_width",
                "species"), new double[][]{{1, 1, 1, 1}, {3, 3, 3, 3}, {Double.NaN, 5, 5, 5}, {100, 9, 9, 9}},
                new String[]{"setosa", "setosa", "setosa", "virginica"}, "test");
        IrisDataset cleaned = loader.clean(dataset);
        assertEquals(2.0, cleaned.getValue(2, 0), 1e-12); // setosa medyanı (1 ve 3)
    }

    @Test
    public void headerNamesAreNormalized() throws IOException {
        Path file = Files.createTempFile("iris", ".csv");
        try {
            Files.writeString(file, "Sepal Length (cm),Sepal Width (cm),Petal Length (cm),Petal Width (cm),Species\n"
                    + "5.1,3.5,1.4,0.2,setosa\n", StandardCharsets.UTF_8);
            IrisDataset dataset = loader.load(file.toString());
            assertTrue(dataset.hasColumns(IrisDataset.FEATURE_NAMES), "başlıklar normalize edilmeli: "
                    + dataset.getColumns());
            assertEquals(5.1, dataset.getValue(0, 0), 1e-12);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    public void preprocessEncodesLabels() {
        int[] y = loader.preprocess(loader.loadBuiltin()).y();
        assertEquals(0, y[0]);
        assertEquals(1, y[50]);
        assertEquals(2, y[149]);
    }
}
