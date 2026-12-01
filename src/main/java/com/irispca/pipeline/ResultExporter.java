package com.irispca.pipeline;

import java.nio.file.Path;

/** Analiz sonuçlarını dosyaya aktaran bileşenin arayüzü. */
public interface ResultExporter {

    /**
     * Sonuçları verilen klasöre yazar.
     *
     * @return ana rapor dosyasının yolu
     */
    Path export(PipelineResult result, Path reportDir);
}
