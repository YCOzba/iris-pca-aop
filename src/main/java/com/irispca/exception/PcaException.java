package com.irispca.exception;

/** PCA hesaplaması sırasında oluşan hatalar. */
public class PcaException extends IrisPcaException {

    private static final long serialVersionUID = 1L;

    public PcaException(String message) {
        super(message);
    }
}
