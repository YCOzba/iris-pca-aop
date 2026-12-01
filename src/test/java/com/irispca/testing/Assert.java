package com.irispca.testing;

import java.util.Arrays;
import java.util.Objects;

/** Test doğrulama metodları (JUnit'teki Assertions sınıfının küçük bir karşılığı). */
public final class Assert {

    private Assert() {
    }

    /** Hata fırlatabilen kod bloğu. */
    @FunctionalInterface
    public interface Executable {
        void run() throws Throwable;
    }

    public static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    public static void assertFalse(boolean condition, String message) {
        assertTrue(!condition, message);
    }

    public static void assertEquals(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError("beklenen <" + expected + "> ama gelen <" + actual + ">");
        }
    }

    public static void assertEquals(double expected, double actual, double tolerance) {
        if (Math.abs(expected - actual) > tolerance) {
            throw new AssertionError("beklenen <" + expected + "> ama gelen <" + actual
                    + "> (tolerans " + tolerance + ")");
        }
    }

    public static void assertArrayEquals(double[] expected, double[] actual, double tolerance) {
        if (expected.length != actual.length) {
            throw new AssertionError("dizi uzunlukları farklı: " + expected.length + " != " + actual.length);
        }
        for (int i = 0; i < expected.length; i++) {
            if (Math.abs(expected[i] - actual[i]) > tolerance) {
                throw new AssertionError("indeks " + i + ": beklenen " + Arrays.toString(expected)
                        + " ama gelen " + Arrays.toString(actual));
            }
        }
    }

    /** Kod bloğunun verilen tipte hata fırlatmasını bekler ve hatayı döndürür. */
    public static <T extends Throwable> T assertThrows(Class<T> type, Executable executable) {
        try {
            executable.run();
        } catch (Throwable error) {
            if (type.isInstance(error)) {
                return type.cast(error);
            }
            throw new AssertionError(type.getSimpleName() + " bekleniyordu, "
                    + error.getClass().getSimpleName() + " geldi: " + error.getMessage(), error);
        }
        throw new AssertionError(type.getSimpleName() + " bekleniyordu ama hata fırlatılmadı");
    }
}
