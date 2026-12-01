package com.irispca.pca;

import java.util.Locale;

/**
 * Kaç temel bileşenin tutulacağını tanımlayan değiştirilemez değer nesnesi.
 *
 * <ul>
 *   <li>{@link #all()}               : tüm bileşenler</li>
 *   <li>{@link #count(int)}          : sabit sayıda bileşen (ör. 2)</li>
 *   <li>{@link #varianceRatio(double)} : bu oranda varyansı açıklayan en az bileşen (ör. 0.95)</li>
 * </ul>
 *
 * Kurucu gizlidir; nesneler yalnızca statik fabrika metodlarıyla üretilir.
 * Geçerlilik kontrolü burada değil, ValidationAspect'te yapılır.
 */
public final class ComponentSelection {

    public enum Mode { ALL, COUNT, VARIANCE_RATIO }

    private final Mode mode;
    private final int count;
    private final double ratio;

    private ComponentSelection(Mode mode, int count, double ratio) {
        this.mode = mode;
        this.count = count;
        this.ratio = ratio;
    }

    public static ComponentSelection all() {
        return new ComponentSelection(Mode.ALL, 0, 0);
    }

    public static ComponentSelection count(int count) {
        return new ComponentSelection(Mode.COUNT, count, 0);
    }

    public static ComponentSelection varianceRatio(double ratio) {
        return new ComponentSelection(Mode.VARIANCE_RATIO, 0, ratio);
    }

    /** Komut satırı değerini çözümler: "all", "2" veya "0.95". */
    public static ComponentSelection parse(String text) {
        if (text == null || text.isBlank() || text.equalsIgnoreCase("all") || text.equalsIgnoreCase("tum")) {
            return all();
        }
        double value = Double.parseDouble(text.trim());
        if (value >= 1 && value == Math.rint(value)) {
            return count((int) value);
        }
        return varianceRatio(value);
    }

    /**
     * Özdeğer oranlarına göre tutulacak bileşen sayısını hesaplar.
     *
     * @param ratios    açıklanan varyans oranları (büyükten küçüğe)
     */
    public int resolve(double[] ratios) {
        switch (mode) {
            case COUNT:
                return count;
            case VARIANCE_RATIO:
                double cumulative = 0;
                for (int i = 0; i < ratios.length; i++) {
                    cumulative += ratios[i];
                    if (cumulative >= ratio - 1e-12) {
                        return i + 1;
                    }
                }
                return ratios.length;
            default:
                return ratios.length;
        }
    }

    public Mode getMode() {
        return mode;
    }

    public int getCount() {
        return count;
    }

    public double getRatio() {
        return ratio;
    }

    @Override
    public String toString() {
        switch (mode) {
            case COUNT:
                return String.valueOf(count);
            case VARIANCE_RATIO:
                return String.format(Locale.ROOT, "%%%.0f varyans", ratio * 100);
            default:
                return "tümü";
        }
    }
}
