package com.irispca.exception;

/** Görselleştirme (grafik üretimi/kaydı) sırasında oluşan hatalar. */
public class VisualizationException extends IrisPcaException {

    private static final long serialVersionUID = 1L;

    public VisualizationException(String message, Throwable cause) {
        super(message, cause);
    }
}
