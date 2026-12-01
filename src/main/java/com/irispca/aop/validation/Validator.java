package com.irispca.aop.validation;

import com.irispca.aop.JoinPoint;

import java.util.function.BiConsumer;

/**
 * Tek bir doğrulama kuralı. Kural ihlal edildiğinde
 * {@link IllegalArgumentException} (veya {@link IllegalStateException}) fırlatır;
 * ValidationAspect bunu {@code DataValidationException}'a çevirir.
 */
public interface Validator {

    /** Raporlarda ve hata mesajlarında görünen kural adı. */
    String name();

    void validate(Object value, JoinPoint jp);

    /** Lambda ile isimli kural üretir: {@code Validator.of("not_null", (v, jp) -> ...)}. */
    static Validator of(String name, BiConsumer<Object, JoinPoint> check) {
        return new Validator() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public void validate(Object value, JoinPoint jp) {
                check.accept(value, jp);
            }

            @Override
            public String toString() {
                return name;
            }
        };
    }
}
