package tomas.gonzalez.ConversorPdfToEpub.domain.segmentation;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Orquestador del motor de segmentación.
 * Selecciona la estrategia adecuada según el perfil y devuelve la lista de segmentos.
 */
public class SegmentationEngine {

    /**
     * Segmenta el contenido del proyecto según el perfil indicado.
     *
     * @param project proyecto con capítulos analizados
     * @param profile perfil de segmentación
     * @return lista ordenada de TextSegment
     */
    public List<TextSegment> segment(BookProject project, SegmentationProfile profile) {
        if (project == null || project.getChapters() == null || project.getChapters().isEmpty()) {
            return new ArrayList<>();
        }

        SegmentationStrategy strategy = selectStrategy(profile);
        List<TextSegment> segments = strategy.split(project, profile);

        // Asignar projectId a todos
        String projectId = project.getMetadata() != null ? project.getMetadata().getTitle() : "";
        for (TextSegment seg : segments) {
            seg.setProjectId(projectId);
        }

        return segments;
    }

    private SegmentationStrategy selectStrategy(SegmentationProfile profile) {
        return switch (profile.getSplitMode()) {
            case BY_CHAPTER    -> new ByChapterStrategy();
            case BY_CHAR_COUNT -> new ByCharacterCountStrategy();
            case HYBRID        -> new HybridSegmentationStrategy();
            case FULL_BOOK     -> new ByCharacterCountStrategy(); // sin límite práctico
            default            -> new ByChapterStrategy();
        };
    }

    /** Cuenta el total de caracteres en una lista de segmentos. */
    public static int totalChars(List<TextSegment> segments) {
        return segments.stream().mapToInt(TextSegment::getCharCount).sum();
    }

    /** Duración total estimada en segundos. */
    public static double totalEstimatedSeconds(List<TextSegment> segments) {
        return segments.stream().mapToDouble(TextSegment::getEstimatedDuration).sum();
    }

    /** Formatea la duración total como hh:mm:ss. */
    public static String formatTotalDuration(List<TextSegment> segments) {
        int secs = (int) totalEstimatedSeconds(segments);
        int h = secs / 3600;
        int m = (secs % 3600) / 60;
        int s = secs % 60;
        if (h > 0) return String.format("%d:%02d:%02d", h, m, s);
        return String.format("%d:%02d", m, s);
    }
}
