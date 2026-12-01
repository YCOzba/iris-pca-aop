package com.irispca.pca;

/**
 * Temel Bileşenler Analizi (PCA) modelinin arayüzü.
 *
 * <p>Uygulama sınıfı ({@link PCA}) yalnızca matematiği içerir. Loglama,
 * zamanlama, doğrulama ve hata yönetimi bu arayüz üzerinden üretilen proxy'ye
 * aspect'ler tarafından eklenir. Getter'lar pointcut'tan hariç tutulur.</p>
 */
public interface PcaModel {

    /** Veriden temel bileşenleri öğrenir ve modelin kendisini döndürür. */
    PcaModel fit(double[][] x);

    /** Veriyi temel bileşen uzayına izdüşürür: Z = (X - μ)·Wᵀ. */
    double[][] transform(double[][] x);

    /** fit + transform. */
    double[][] fitTransform(double[][] x);

    /** Bileşen uzayından orijinal uzaya geri dönüş: X̂ = Z·W + μ. */
    double[][] inverseTransform(double[][] z);

    /** Ortalama kare yeniden kurma hatası (MSE). */
    double reconstructionError(double[][] x);

    /** Yük matrisi (özellik × bileşen): v_i · √λ_i. */
    double[][] loadings();

    /** Tüm bileşenler için kümülatif açıklanan varyans oranı. */
    double[] cumulativeVarianceRatio();

    // ------------------------------------------------------------ getter'lar
    ComponentSelection getSelection();

    boolean isFitted();

    int getNComponents();

    int getNFeatures();

    int getNSamples();

    double[] getMean();

    double[][] getCovariance();

    /** Seçilen bileşenler; her satır bir birim özvektör. */
    double[][] getComponents();

    double[] getExplainedVariance();

    double[] getExplainedVarianceRatio();

    double[] getAllEigenvalues();

    double[] getSingularValues();
}
