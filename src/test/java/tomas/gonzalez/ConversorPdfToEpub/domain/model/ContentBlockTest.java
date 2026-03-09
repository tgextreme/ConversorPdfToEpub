package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import org.junit.Test;

import static org.junit.Assert.*;

public class ContentBlockTest {

    @Test
    public void constructor_shouldSetDefaultConfidenceToOne() {
        ContentBlock b = new ContentBlock(ContentBlockType.PARAGRAPH, "Texto", 1, 0);
        assertEquals(1.0, b.getConfidence(), 0.001);
    }

    @Test
    public void getters_shouldReturnConstructorValues() {
        ContentBlock b = new ContentBlock(ContentBlockType.HEADING_1, "Título", 5, 2);
        assertEquals(ContentBlockType.HEADING_1, b.getType());
        assertEquals("Título", b.getText(), "Título");
        assertEquals(5, b.getSourcePage());
        assertEquals(2, b.getOrder());
    }

    @Test
    public void toString_shouldNotTruncateShortText() {
        ContentBlock b = new ContentBlock(ContentBlockType.PARAGRAPH, "Texto corto", 1, 0);
        String s = b.toString();
        assertTrue(s.contains("Texto corto"));
        assertFalse(s.contains("…"));
    }

    @Test
    public void toString_shouldTruncateTextLongerThan80Chars() {
        String longText = "A".repeat(100);
        ContentBlock b = new ContentBlock(ContentBlockType.PARAGRAPH, longText, 1, 0);
        String s = b.toString();
        assertTrue(s.contains("…"));
    }

    @Test
    public void toString_shouldIncludeTypeLabel() {
        ContentBlock b = new ContentBlock(ContentBlockType.HEADING_2, "Mi H2", 1, 0);
        String s = b.toString();
        assertTrue(s.contains("H2"));
    }

    @Test
    public void setters_shouldUpdateFields() {
        ContentBlock b = new ContentBlock(ContentBlockType.PARAGRAPH, "original", 1, 0);
        b.setType(ContentBlockType.QUOTE);
        b.setText("nuevo texto");
        b.setSourcePage(7);
        b.setOrder(3);
        b.setConfidence(0.85);

        assertEquals(ContentBlockType.QUOTE, b.getType());
        assertEquals("nuevo texto", b.getText());
        assertEquals(7, b.getSourcePage());
        assertEquals(3, b.getOrder());
        assertEquals(0.85, b.getConfidence(), 0.001);
    }
}
