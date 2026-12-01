package com.irispca.aop;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Metod tüm denemelere rağmen başarısız olursa çağrılacak yedek metodu belirtir.
 * Yedek metod aynı arayüzde ve parametresiz olmalıdır.
 *
 * <pre>
 * &#64;Fallback("loadBuiltin")
 * IrisDataset load(String source);
 * </pre>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Fallback {

    /** Yedek metodun adı. */
    String value();
}
