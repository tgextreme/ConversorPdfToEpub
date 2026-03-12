package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import org.junit.Test;

import static org.junit.Assert.*;

public class TextSegmentTest {

    @Test
    public void constructor_shouldSetAllFields() {
        TextSegment seg = new TextSegment("ch1", "Capítulo Uno", "Texto de prueba.", 3, SegmentType.CHAPTER);
        assertEquals("ch1", seg.getChapterId());
        assertEquals("Capítulo Uno", seg.getTitle());
        assertEquals("Texto de prueba.", seg.getContent());
        assertEquals(3, seg.getOrderIndex());
        assertEquals(SegmentType.CHAPTER, seg.getType());
    }

    @Test
    public void constructor_shouldComputeCharCountFromContent() {
        String content = "1234567890"; // 10 chars
        TextSegment seg = new TextSegment("ch1", "T", content, 0, SegmentType.PARAGRAPH);
        assertEquals(10, seg.getCharCount());
    }

    @Test
    public void constructor_shouldComputeEstimatedDuration() {
        // estimatedDuration = charCount / 5.0
        String content = "12345"; // 5 chars
        TextSegment seg = new TextSegment("ch1", "T", content, 0, SegmentType.PARAGRAPH);
        assertEquals(1.0, seg.getEstimatedDuration(), 0.001);
    }

    @Test
    public void setContent_shouldUpdateCharCountAndDuration() {
        TextSegment seg = new TextSegment("ch1", "T", "corto", 0, SegmentType.PARAGRAPH);
        seg.setContent("12345678901234567890"); // 20 chars
        assertEquals(20, seg.getCharCount());
        assertEquals(4.0, seg.getEstimatedDuration(), 0.001);
    }

    @Test
    public void setContent_null_shouldSetCharCountToZero() {
        TextSegment seg = new TextSegment("ch1", "T", "texto", 0, SegmentType.PARAGRAPH);
        seg.setContent(null);
        assertEquals(0, seg.getCharCount());
    }

    @Test
    public void getFormattedDuration_lessThanOneMinute_shouldFormatCorrectly() {
        TextSegment seg = new TextSegment("ch1", "T", "x".repeat(150), 0, SegmentType.CHAPTER);
        // 150 chars / 5 = 30 secs → "0:30"
        assertEquals("0:30", seg.getFormattedDuration());
    }

    @Test
    public void getFormattedDuration_moreThanOneMinute_shouldFormatWithMinutes() {
        TextSegment seg = new TextSegment("ch1", "T", "x".repeat(600), 0, SegmentType.CHAPTER);
        // 600 chars / 5 = 120 secs = 2 min → "2:00"
        assertEquals("2:00", seg.getFormattedDuration());
    }

    @Test
    public void toString_shouldContainOrderAndTitle() {
        TextSegment seg = new TextSegment("ch1", "Mi Título", "texto", 7, SegmentType.CHAPTER);
        String s = seg.toString();
        assertTrue(s.contains("7"));
        assertTrue(s.contains("Mi Título"));
    }

    @Test
    public void setProjectId_shouldUpdateProjectId() {
        TextSegment seg = new TextSegment();
        seg.setProjectId("proyecto-123");
        assertEquals("proyecto-123", seg.getProjectId());
    }

    @Test
    public void defaultConstructor_shouldGenerateUniqueIds() {
        TextSegment a = new TextSegment();
        TextSegment b = new TextSegment();
        assertNotEquals(a.getId(), b.getId());
    }
}
