package com.irispca.aop;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Geçici hatalarda metodun yeniden denenmesini ister (Spring Retry'daki
 * {@code @Retryable} karşılığı). {@code ErrorHandlingAspect} tarafından okunur.
 *
 * <pre>
 * &#64;Retry(maxAttempts = 3, delayMs = 50, on = UncheckedIOException.class)
 * IrisDataset load(String source);
 * </pre>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Retry {

    /** Toplam deneme sayısı (ilk deneme dahil). */
    int maxAttempts() default 3;

    /** İlk beklemenin süresi (ms). */
    long delayMs() default 50;

    /** Her denemede bekleme bu katsayıyla çarpılır (exponential backoff). */
    double backoff() default 2.0;

    /** Yalnızca bu hata tiplerinde yeniden denenir. */
    Class<? extends Throwable>[] on() default {Exception.class};
}
