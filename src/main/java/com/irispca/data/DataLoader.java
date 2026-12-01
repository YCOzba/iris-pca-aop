package com.irispca.data;

import com.irispca.aop.Fallback;
import com.irispca.aop.Retry;

import java.io.UncheckedIOException;

/**
 * Veri setini yükleyen, tanıtan ve ön işleyen bileşenin arayüzü.
 *
 * <p>{@link Retry} ve {@link Fallback} işaretleri yalnızca bildirimdir (metadata);
 * yeniden deneme ve yedek plan davranışını ErrorHandlingAspect uygular.
 * Uygulama sınıfında bu konuda tek satır kod yoktur.</p>
 */
public interface DataLoader {

    /**
     * Veri setini CSV dosyasından okur. Kaynak null ise gömülü veri seti döner.
     * Okuma hatasında (IO) 3 kez denenir; yine olmazsa gömülü veri setine geçilir.
     */
    @Retry(maxAttempts = 3, delayMs = 50, backoff = 2.0, on = UncheckedIOException.class)
    @Fallback("loadBuiltin")
    IrisDataset load(String source);

    /** Programa gömülü Iris veri setini döndürür. */
    IrisDataset loadBuiltin();

    /** Veri setinin neleri kapsadığını özetler. */
    DatasetSummary describe(IrisDataset dataset);

    /** Eksik değerleri sınıf medyanıyla doldurur, istenirse tekrarlı satırları siler. */
    IrisDataset clean(IrisDataset dataset);

    /** Z-skor standartlaştırma. */
    Standardization standardize(double[][] x);

    /** Temizleme + etiket kodlama + standartlaştırma. */
    PreparedData preprocess(IrisDataset dataset);
}
