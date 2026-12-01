package com.irispca.exception;

/** Veri seti yüklenemediğinde fırlatılır. */
public class DataLoadException extends IrisPcaException {

    private static final long serialVersionUID = 1L;

    public DataLoadException(String message) {
        super(message);
    }

    public DataLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
