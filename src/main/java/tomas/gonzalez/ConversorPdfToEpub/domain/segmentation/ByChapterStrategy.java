package tomas.gonzalez.ConversorPdfToEpub.domain.segmentation;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Estrategia que genera un segmento por capítulo del libro.
 */
public class ByChapterStrategy implements SegmentationStrategy {

    @Override
    public List<TextSegment> split(BookProject project, SegmentationProfile profile) {
        List<TextSegment> segments = new ArrayList<>();
        int order = 0;
        for (Chapter chapter : project.getChapters()) {
            String text = SegmentationUtils.extractText(chapter);
            if (text.isBlank()) continue;
            TextSegment seg = new TextSegment(
                    chapter.getId(),
                    chapter.getTitle(),
                    text,
                    order++,
                    SegmentType.CHAPTER
            );
            seg.setProjectId(project.getMetadata() != null ? project.getMetadata().getTitle() : "");
            segments.add(seg);
        }
        return segments;
    }
}
