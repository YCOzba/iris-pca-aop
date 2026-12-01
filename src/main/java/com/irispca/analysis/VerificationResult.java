package com.irispca.analysis;

/**
 * PCA sonuçlarının matematiksel doğrulaması.
 *
 * @param tolerance                 kabul edilen en büyük hata
 * @param eigenEquationResidual     max |C·v − λ·v| (özdeğer denklemi sağlanıyor mu?)
 * @param orthonormalityError       max |W·Wᵀ − I| (bileşenler birim ve birbirine dik mi?)
 * @param traceDifference           |Σλ − iz(C)| (toplam varyans korunuyor mu?)
 * @param powerIterationValueDiff   Jacobi ile kuvvet yinelemesi özdeğerleri arasındaki en büyük fark
 * @param powerIterationVectorDiff  iki yöntemin özvektörleri arasındaki en büyük fark (1 − |cos|)
 * @param fullReconstructionError   tüm bileşenlerle geri dönüşümde MSE (≈ 0 olmalı)
 * @param match                     tüm kontroller tolerans içinde mi?
 */
public record VerificationResult(double tolerance, double eigenEquationResidual, double orthonormalityError,
                                 double traceDifference, double powerIterationValueDiff,
                                 double powerIterationVectorDiff, double fullReconstructionError,
                                 boolean match) {

    /** En büyük hata değeri. */
    public double maxError() {
        return Math.max(Math.max(Math.max(eigenEquationResidual, orthonormalityError),
                Math.max(traceDifference, powerIterationValueDiff)),
                Math.max(powerIterationVectorDiff, fullReconstructionError));
    }
}
