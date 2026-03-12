package tomas.gonzalez.ConversorPdfToEpub.domain.segmentation;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Estrategia que divide todo el texto del libro en bloques de como máximo N caracteres,
 * cortando en límites de oración o párrafo.
 */
public class ByCharacterCountStrategy implements SegmentationStrategy {

    @Override
    public List<TextSegment> split(BookProject project, SegmentationProfile profile) {
        // Primero recoge todo el texto del libro en orden
        StringBuilder fullText = new StringBuilder();
        String firstChapterId = null;
        for (Chapter chapter : project.getChapters()) {
            if (firstChapterId == null) firstChapterId = chapter.getId();
            String text = SegmentationUtils.extractText(chapter);
            if (!text.isBlank()) {
                fullText.append(text).append("\n\n");
            }
        }

        List<String> parts = SegmentationUtils.splitByChars(fullText.toString(), profile.getMaxChars());
        List<TextSegment> segments = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            TextSegment seg = new TextSegment(
                    firstChapterId != null ? firstChapterId : "seg",
                    "Segmento " + (i + 1),
                    parts.get(i),
                    i,
                    SegmentType.PARAGRAPH
            );
            segments.add(seg);
        }
        return segments;
    }
}
