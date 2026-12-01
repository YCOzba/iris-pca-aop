package com.irispca.pipeline;

/** Uçtan uca analiz akışı. */
public interface Pipeline {

    /** Yükle → tanı → ön işle → PCA → doğrula → görselleştir → raporla. */
    PipelineResult run();
}
