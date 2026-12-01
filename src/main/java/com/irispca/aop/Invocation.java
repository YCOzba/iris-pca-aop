package com.irispca.aop;

/**
 * Zincirdeki bir sonraki adımı (bir sonraki aspect veya asıl metod) temsil eder.
 * {@code around} advice'ı {@link #proceed()} çağırarak akışı devam ettirir.
 */
@FunctionalInterface
public interface Invocation {

    Object proceed() throws Throwable;
}
