package com.irispca.analysis;

import com.irispca.pca.PcaModel;

import java.util.Map;

/** PCA sonuçlarını doğrulayan ve yorumlayan bileşenin arayüzü. */
public interface Analyzer {

    /** PCA sonuçlarını matematiksel özelliklere ve bağımsız ikinci bir yönteme göre doğrular. */
    VerificationResult verify(double[][] x, PcaModel pca);

    /** k = 1..d bileşen için yeniden kurma hatası (MSE). */
    Map<Integer, Double> reconstructionErrors(double[][] x);

    /** Her varyans eşiği (%80, %90, %95, %99) için gereken en az bileşen sayısı. */
    Map<String, Integer> componentsForVariance(PcaModel pca);

    /** Orijinal özellikler ile ilk 2 bileşende sınıf ayrımını karşılaştırır. */
    SeparabilityResult classSeparability(double[][] x, double[][] z, int[] y);
}
