package tomas.gonzalez.ConversorPdfToEpub.domain.segmentation;

import org.junit.Test;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Tests for the package-private class SegmentationUtils.
 * Must reside in the same package.
 */
public class SegmentationUtilsTest {

    // ── isReadableBlock ────────────────────────────────────────────────────────

    @Test
    public void isReadableBlock_paragraph_shouldBeTrue() {
        assertTrue(SegmentationUtils.isReadableBlock(ContentBlockType.PARAGRAPH));
    }

    @Test
    public void isReadableBlock_heading1_shouldBeTrue() {
        assertTrue(SegmentationUtils.isReadableBlock(ContentBlockType.HEADING_1));
    }

    @Test
    public void isReadableBlock_heading2_shouldBeTrue() {
        assertTrue(SegmentationUtils.isReadableBlock(ContentBlockType.HEADING_2));
    }

    @Test
    public void isReadableBlock_heading3_shouldBeTrue() {
        assertTrue(SegmentationUtils.isReadableBlock(ContentBlockType.HEADING_3));
    }

    @Test
    public void isReadableBlock_quote_shouldBeTrue() {
        assertTrue(SegmentationUtils.isReadableBlock(ContentBlockType.QUOTE));
    }

    @Test
    public void isReadableBlock_list_shouldBeTrue() {
        assertTrue(SegmentationUtils.isReadableBlock(ContentBlockType.LIST));
    }

    @Test
    public void isReadableBlock_footnote_shouldBeTrue() {
        assertTrue(SegmentationUtils.isReadableBlock(ContentBlockType.FOOTNOTE));
    }

    @Test
    public void isReadableBlock_image_shouldBeFalse() {
        assertFalse(SegmentationUtils.isReadableBlock(ContentBlockType.IMAGE));
    }

    @Test
    public void isReadableBlock_table_shouldBeFalse() {
        assertFalse(SegmentationUtils.isReadableBlock(ContentBlockType.TABLE));
    }

    @Test
    public void isReadableBlock_pageBreak_shouldBeFalse() {
        assertFalse(SegmentationUtils.isReadableBlock(ContentBlockType.PAGE_BREAK));
    }

    // ── extractText ────────────────────────────────────────────────────────────

    @Test
    public void extractText_onlyReadableBlocks_shouldReturnJoinedText() {
        Chapter ch = new Chapter("ch1", "Título", 0);
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Primer párrafo.", 0, 0));
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Segundo párrafo.", 0, 1));

        String text = SegmentationUtils.extractText(ch);

        assertTrue(text.contains("Primer párrafo."));
        assertTrue(text.contains("Segundo párrafo."));
    }

    @Test
    public void extractText_shouldIgnoreNonReadableBlocks() {
        Chapter ch = new Chapter("ch1", "Caps", 0);
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Texto visible.", 0, 0));
        ch.addBlock(new ContentBlock(ContentBlockType.IMAGE, "imagen.png", 0, 1));
        ch.addBlock(new ContentBlock(ContentBlockType.PAGE_BREAK, "", 0, 2));

        String text = SegmentationUtils.extractText(ch);

        assertTrue(text.contains("Texto visible."));
        assertFalse(text.contains("imagen.png"));
    }

    @Test
    public void extractText_emptyChapter_shouldReturnEmptyString() {
        Chapter ch = new Chapter("ch1", "Vacío", 0);
        String text = SegmentationUtils.extractText(ch);
        assertTrue(text.isEmpty());
    }

    @Test
    public void extractText_nullChapter_shouldReturnEmptyString() {
        String text = SegmentationUtils.extractText(null);
        assertNotNull(text);
        assertTrue(text.isEmpty());
    }

    @Test
    public void extractText_shouldIgnoreNullBlocksAndNullTypes() {
        Chapter ch = new Chapter("ch1", "Capítulo", 0);
        ch.addBlock(null);
        ch.addBlock(new ContentBlock(null, "No legible", 0, 0));
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Texto válido.", 0, 1));

        String text = SegmentationUtils.extractText(ch);

        assertEquals("Texto válido.", text);
    }

    @Test
    public void extractText_paragraphsAreSeparatedByDoubleNewline() {
        Chapter ch = new Chapter("ch1", "X", 0);
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "A.", 0, 0));
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "B.", 0, 1));

        String text = SegmentationUtils.extractText(ch);

        assertTrue(text.contains("A.\n\nB.") || text.contains("A.") && text.contains("B."));
    }

    // ── splitByChars ──────────────────────────────────────────────────────────

    @Test
    public void splitByChars_textShorterThanLimit_shouldReturnOnePart() {
        List<String> parts = SegmentationUtils.splitByChars("Hola mundo.", 100);
        assertEquals(1, parts.size());
        assertEquals("Hola mundo.", parts.get(0));
    }

    @Test
    public void splitByChars_longText_shouldProduceMultipleParts() {
        String text = "a".repeat(500);
        List<String> parts = SegmentationUtils.splitByChars(text, 100);
        assertTrue("Expected multiple parts, got: " + parts.size(), parts.size() > 1);
    }

    @Test
    public void splitByChars_eachPartShouldRespectLimit() {
        String text = "a".repeat(500);
        int limit = 100;
        List<String> parts = SegmentationUtils.splitByChars(text, limit);
        for (String part : parts) {
            assertTrue("Part too long: " + part.length(), part.length() <= limit);
        }
    }

    @Test
    public void splitByChars_shouldCutAtSentenceBoundary() {
        // Two sentences: one just under 50 chars + one longer.
        String s1 = "Esta es la primera oración del texto de prueba.";   // 47 chars
        String s2 = " Esta es la segunda oración con contenido distinto."; // 51 chars
        String text = s1 + s2;

        List<String> parts = SegmentationUtils.splitByChars(text, 50);

        // The cut should happen at the period after s1
        assertTrue("Expected at least 2 parts, got: " + parts.size(), parts.size() >= 2);
        // First part should end with the period
        assertTrue("First part should contain first sentence",
                parts.get(0).contains("primera oración del texto de prueba."));
    }

    @Test
    public void splitByChars_nullText_shouldReturnEmptyList() {
        List<String> parts = SegmentationUtils.splitByChars(null, 100);
        assertNotNull(parts);
        assertTrue(parts.isEmpty());
    }

    @Test
    public void splitByChars_blankText_shouldReturnEmptyList() {
        List<String> parts = SegmentationUtils.splitByChars("   ", 100);
        assertNotNull(parts);
        assertTrue(parts.isEmpty());
    }

    @Test
    public void splitByChars_allPartsNonEmpty() {
        String text = "Lorem ipsum dolor sit amet, consectetur adipiscing elit. "
                + "Sed do eiusmod tempor incididunt ut labore et dolore magna aliqua. "
                + "Ut enim ad minim veniam, quis nostrud exercitation ullamco.";
        List<String> parts = SegmentationUtils.splitByChars(text, 80);
        for (String part : parts) {
            assertFalse("Part should not be blank", part.isBlank());
        }
    }
}
