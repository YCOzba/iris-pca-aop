package com.irispca.data;

/**
 * Z-skor standartlaştırma sonucu.
 *
 * @param z     standartlaştırılmış matris: z = (x - μ) / σ
 * @param means sütun ortalamaları (μ)
 * @param stds  sütun standart sapmaları (σ)
 */
public record Standardization(double[][] z, double[] means, double[] stds) {

    @Override
    public String toString() {
        return "Standardization(" + z.length + "x" + (z.length == 0 ? 0 : z[0].length) + ")";
    }
}
