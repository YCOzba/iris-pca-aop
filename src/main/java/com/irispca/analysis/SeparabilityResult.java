package com.irispca.analysis;

/**
 * Boyut indirgemenin sınıf ayrımını ne kadar koruduğu.
 *
 * @param knnAccuracy4Features   4 orijinal özellikle 5-NN doğruluğu (5 katlı çapraz doğrulama)
 * @param knnAccuracy2Components ilk 2 bileşenle 5-NN doğruluğu
 * @param silhouette4Features    4 özellikte silhouette skoru
 * @param silhouette2Components  ilk 2 bileşende silhouette skoru
 */
public record SeparabilityResult(double knnAccuracy4Features, double knnAccuracy2Components,
                                 double silhouette4Features, double silhouette2Components) {
}
