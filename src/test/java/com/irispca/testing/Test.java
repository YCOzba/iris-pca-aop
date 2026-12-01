package com.irispca.testing;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Bir metodu test olarak işaretler (JUnit'teki {@code @Test} karşılığı).
 * {@link TestRunner} bu işarete sahip metodları reflection ile bulup çalıştırır.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Test {
}
