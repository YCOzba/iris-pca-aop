package com.irispca.data;

/** Bir özelliğin tanımlayıcı istatistikleri (pandas {@code describe()} karşılığı). */
public record FeatureStats(String name, String label, int count, double mean, double std, double min,
                           double q1, double median, double q3, double max, double variance,
                           double skewness) {
}
