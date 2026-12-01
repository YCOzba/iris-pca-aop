package com.irispca.exception;

/** Girdi (ön koşul) veya çıktı (son koşul) doğrulama kuralı ihlal edildiğinde fırlatılır. */
public class DataValidationException extends IrisPcaException {

    private static final long serialVersionUID = 1L;

    private final String parameter;
    private final String rule;

    public DataValidationException(String message, String method, String parameter, String rule,
                                   Throwable cause) {
        super(message, method, cause);
        this.parameter = parameter;
        this.rule = rule;
    }

    /** İhlalin olduğu parametre ("return" = dönüş değeri, "*" = çapraz kural). */
    public String getParameter() {
        return parameter;
    }

    /** İhlal edilen kuralın adı. */
    public String getRule() {
        return rule;
    }
}
