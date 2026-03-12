package tomas.gonzalez.ConversorPdfToEpub.domain.segmentation;

import org.junit.Test;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class SegmentationEngineTest {

    private final SegmentationEngine engine = new SegmentationEngine();

    // ── helpers ────────────────────────────────────────────────────────────────

    private BookProject makeProject(String title, String... chapterTitles) {
        BookProject project = new BookProject();
        BookMetadata meta = new BookMetadata();
        meta.setTitle(title);
        project.setMetadata(meta);

        List<Chapter> chapters = new ArrayList<>();
        int i = 1;
        for (String ct : chapterTitles) {
            Chapter ch = new Chapter("ch" + i++, ct, 0);
            // Give each chapter some readable text
            ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH,
                    "Contenido del capítulo: " + ct + ".", 0, 0));
            chapters.add(ch);
        }
        project.setChapters(chapters);
        return project;
    }

    private BookProject makeProjectWithLongChapter(String chapterTitle, int repetitions) {
        BookProject project = new BookProject();
        BookMetadata meta = new BookMetadata();
        meta.setTitle("Proyecto de prueba");
        project.setMetadata(meta);

        Chapter ch = new Chapter("ch1", chapterTitle, 0);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < repetitions; i++) {
            sb.append("Esta es una oración de prueba número ").append(i).append(". ");
        }
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, sb.toString(), 0, 0));

        List<Chapter> chapters = new ArrayList<>();
        chapters.add(ch);
        project.setChapters(chapters);
        return project;
    }

    // ── null / empty guards ────────────────────────────────────────────────────

    @Test
    public void segment_nullProject_shouldReturnEmptyList() {
        SegmentationProfile profile = SegmentationProfile.audiobook();
        List<TextSegment> result = engine.segment(null, profile);
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    public void segment_projectWithNoChapters_shouldReturnEmptyList() {
        BookProject project = new BookProject();
        project.setChapters(new ArrayList<>());
        List<TextSegment> result = engine.segment(project, SegmentationProfile.audiobook());
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    // ── BY_CHAPTER mode ────────────────────────────────────────────────────────

    @Test
    public void segment_byChapter_twoChapters_shouldReturnTwoSegments() {
        BookProject project = makeProject("Mi audiolibro", "Cap 1", "Cap 2");
        SegmentationProfile profile = new SegmentationProfile();
        profile.setSplitMode(SplitMode.BY_CHAPTER);

        List<TextSegment> segments = engine.segment(project, profile);

        assertEquals(2, segments.size());
    }

    @Test
    public void segment_byChapter_shouldSetProjectIdFromMetadata() {
        BookProject project = makeProject("Título del Proyecto", "Único capítulo");
        SegmentationProfile profile = new SegmentationProfile();
        profile.setSplitMode(SplitMode.BY_CHAPTER);

        List<TextSegment> segments = engine.segment(project, profile);

        assertFalse(segments.isEmpty());
        assertEquals("Título del Proyecto", segments.get(0).getProjectId());
    }

    @Test
    public void segment_byChapter_segmentTitleShouldMatchChapterTitle() {
        BookProject project = makeProject("Libro", "Introducción", "Desarrollo", "Conclusión");
        SegmentationProfile profile = new SegmentationProfile();
        profile.setSplitMode(SplitMode.BY_CHAPTER);

        List<TextSegment> segments = engine.segment(project, profile);

        assertEquals(3, segments.size());
        assertEquals("Introducción", segments.get(0).getTitle());
        assertEquals("Desarrollo", segments.get(1).getTitle());
        assertEquals("Conclusión", segments.get(2).getTitle());
    }

    // ── BY_CHAR_COUNT mode ─────────────────────────────────────────────────────

    @Test
    public void segment_byCharCount_longChapter_shouldProduceMultipleSegments() {
        BookProject project = makeProjectWithLongChapter("Capítulo largo", 100);
        SegmentationProfile profile = new SegmentationProfile();
        profile.setSplitMode(SplitMode.BY_CHAR_COUNT);
        profile.setMaxChars(200);

        List<TextSegment> segments = engine.segment(project, profile);

        assertTrue("Expected more than one segment for long text", segments.size() > 1);
        for (TextSegment seg : segments) {
            assertTrue("Segment charCount should be > 0", seg.getCharCount() > 0);
        }
    }

    // ── HYBRID mode ────────────────────────────────────────────────────────────

    @Test
    public void segment_hybrid_shortChapter_shouldProduceOneSegment() {
        BookProject project = makeProject("Libro", "Capítulo corto");
        SegmentationProfile profile = new SegmentationProfile();
        profile.setSplitMode(SplitMode.HYBRID);
        profile.setMaxChars(4000); // well above the short paragraph

        List<TextSegment> segments = engine.segment(project, profile);

        assertEquals(1, segments.size());
    }

    @Test
    public void segment_fullBook_shouldRespectMaxCharsAndSplitWhenNeeded() {
        BookProject project = makeProjectWithLongChapter("Capítulo largo", 120);
        SegmentationProfile profile = new SegmentationProfile();
        profile.setSplitMode(SplitMode.FULL_BOOK);
        profile.setMaxChars(200);

        List<TextSegment> segments = engine.segment(project, profile);

        assertTrue("Expected multiple segments in FULL_BOOK with low maxChars", segments.size() > 1);
        for (TextSegment seg : segments) {
            assertTrue(seg.getCharCount() <= 200);
        }
    }

    @Test
    public void segment_fullBook_withoutReadableText_shouldReturnEmpty() {
        BookProject project = new BookProject();
        BookMetadata meta = new BookMetadata();
        meta.setTitle("Sin texto");
        project.setMetadata(meta);

        Chapter chapter = new Chapter("ch1", "Capítulo", 0);
        chapter.addBlock(new ContentBlock(ContentBlockType.IMAGE, "img.png", 0, 0));
        project.setChapters(List.of(chapter));

        SegmentationProfile profile = new SegmentationProfile();
        profile.setSplitMode(SplitMode.FULL_BOOK);

        List<TextSegment> segments = engine.segment(project, profile);

        assertTrue(segments.isEmpty());
    }

    // ── static utility methods ─────────────────────────────────────────────────

    @Test
    public void totalChars_shouldSumAllCharCounts() {
        List<TextSegment> segments = new ArrayList<>();
        segments.add(new TextSegment("ch1", "a", "Texto de 10 chars!", 0, SegmentType.CHAPTER));
        segments.add(new TextSegment("ch2", "b", "Más texto.", 1, SegmentType.CHAPTER));

        int total = SegmentationEngine.totalChars(segments);

        assertEquals(segments.get(0).getCharCount() + segments.get(1).getCharCount(), total);
    }

    @Test
    public void totalEstimatedSeconds_shouldSumDurations() {
        List<TextSegment> segments = new ArrayList<>();
        segments.add(new TextSegment("ch1", "seg1", "Hola.", 0, SegmentType.CHAPTER));
        segments.add(new TextSegment("ch2", "seg2", "Mundo.", 1, SegmentType.CHAPTER));

        double total = SegmentationEngine.totalEstimatedSeconds(segments);

        double expected = segments.get(0).getEstimatedDuration()
                        + segments.get(1).getEstimatedDuration();
        assertEquals(expected, total, 0.001);
    }

    @Test
    public void formatTotalDuration_underOneHour_shouldReturnMinSecFormat() {
        // Build a segment with 300 chars → 60 s = 1 min
        List<TextSegment> segments = new ArrayList<>();
        String text = "a".repeat(300);
        segments.add(new TextSegment("ch1", "seg", text, 0, SegmentType.CHAPTER));

        String fmt = SegmentationEngine.formatTotalDuration(segments);

        assertNotNull(fmt);
        // Should be something like "1:00" – must not contain hours field
        assertTrue("Expected short format, got: " + fmt, fmt.matches("\\d+:\\d{2}"));
    }

    @Test
    public void formatTotalDuration_overOneHour_shouldIncludeHours() {
        // 3600 s needs 18000 chars (18000 / 5 = 3600 s)
        List<TextSegment> segments = new ArrayList<>();
        String text = "a".repeat(18000);
        segments.add(new TextSegment("ch1", "seg", text, 0, SegmentType.CHAPTER));

        String fmt = SegmentationEngine.formatTotalDuration(segments);

        assertNotNull(fmt);
        assertTrue("Expected h:mm:ss format, got: " + fmt, fmt.matches("\\d+:\\d{2}:\\d{2}"));
    }
}
