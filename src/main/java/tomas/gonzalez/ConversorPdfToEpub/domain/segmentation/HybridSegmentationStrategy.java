package tomas.gonzalez.ConversorPdfToEpub.domain.segmentation;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Estrategia híbrida: primero divide por capítulo y luego, si un capítulo supera
 * el límite de caracteres, lo subdivide respetando límites de oración/párrafo.
 * Fusiona los segmentos que queden por debajo del mínimo configurable.
 */
public class HybridSegmentationStrategy implements SegmentationStrategy {

    @Override
    public List<TextSegment> split(BookProject project, SegmentationProfile profile) {
        List<TextSegment> result = new ArrayList<>();
        int order = 0;

        for (Chapter chapter : project.getChapters()) {
            String text = SegmentationUtils.extractText(chapter);
            if (text.isBlank()) continue;

            if (text.length() <= profile.getMaxChars()) {
                TextSegment seg = new TextSegment(chapter.getId(), chapter.getTitle(),
                        text, order++, SegmentType.CHAPTER);
                result.add(seg);
            } else {
                // Subdividir el capítulo
                List<String> parts = SegmentationUtils.splitByChars(text, profile.getMaxChars());
                for (int i = 0; i < parts.size(); i++) {
                    String subTitle = parts.size() == 1
                            ? chapter.getTitle()
                            : chapter.getTitle() + " (" + (i + 1) + "/" + parts.size() + ")";
                    TextSegment seg = new TextSegment(chapter.getId(), subTitle,
                            parts.get(i), order++, SegmentType.CHAPTER);
                    result.add(seg);
                }
            }
        }

        return profile.isMergeShortSegments() ? mergeShort(result, profile) : result;
    }

    /** Fusiona segmentos contiguos del mismo capítulo que sean demasiado cortos. */
    private List<TextSegment> mergeShort(List<TextSegment> segments, SegmentationProfile profile) {
        if (segments.size() <= 1) return segments;
        List<TextSegment> merged = new ArrayList<>();
        TextSegment prev = segments.get(0);

        for (int i = 1; i < segments.size(); i++) {
            TextSegment cur = segments.get(i);
            boolean prevTooShort = prev.getCharCount() < profile.getMergeMinChars();
            boolean samePair = prev.getChapterId() != null
                    && prev.getChapterId().equals(cur.getChapterId());
            boolean mergeWouldFit = (prev.getCharCount() + cur.getCharCount()) <= profile.getMaxChars();

            if (prevTooShort && samePair && mergeWouldFit) {
                String mergedContent = prev.getContent() + "\n\n" + cur.getContent();
                prev = new TextSegment(prev.getChapterId(), prev.getTitle(),
                        mergedContent, prev.getOrderIndex(), prev.getType());
            } else {
                merged.add(prev);
                prev = cur;
            }
        }
        merged.add(prev);

        // Re-numerar
        for (int i = 0; i < merged.size(); i++) {
            merged.get(i).setOrderIndex(i);
        }
        return merged;
    }
}
