package tomas.gonzalez.ConversorPdfToEpub.domain.segmentation;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.BookProject;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.SegmentationProfile;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.TextSegment;

import java.util.List;

/**
 * Estrategia de segmentación de texto.
 * Cada implementación decide cómo dividir el contenido de un BookProject en TextSegments.
 */
public interface SegmentationStrategy {

    /**
     * Divide el contenido del proyecto en segmentos según el perfil dado.
     *
     * @param project proyecto con capítulos y bloques ya analizados
     * @param profile parámetros de segmentación
     * @return lista ordenada de segmentos listos para síntesis TTS
     */
    List<TextSegment> split(BookProject project, SegmentationProfile profile);
}
