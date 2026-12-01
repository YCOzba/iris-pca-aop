package com.irispca.exception;

/** Sınıflandırılamayan beklenmedik hataların sarmalayıcısı (ör. NullPointerException). */
public class PipelineException extends IrisPcaException {

    private static final long serialVersionUID = 1L;

    public PipelineException(String message, String method, Throwable cause) {
        super(message, method, cause);
    }
}
