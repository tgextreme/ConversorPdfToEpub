package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import org.junit.Test;

import static org.junit.Assert.*;

public class ChapterTest {

    @Test
    public void addBlock_shouldIncreaseBlockCount() {
        Chapter ch = new Chapter("ch1", "Capítulo 1", 1);
        assertTrue(ch.getBlocks().isEmpty());

        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Texto", 1, 0));
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Texto 2", 1, 1));

        assertEquals(2, ch.getBlocks().size());
    }

    @Test
    public void toString_shouldReturnTitle() {
        Chapter ch = new Chapter("id", "Mi título", 1);
        assertEquals("Mi título", ch.toString());
    }

    @Test
    public void getSourcePageStart_shouldMatchConstructorValue() {
        Chapter ch = new Chapter("ch1", "Título", 42);
        assertEquals(42, ch.getSourcePageStart());
    }

    @Test
    public void setters_shouldUpdateFields() {
        Chapter ch = new Chapter("ch1", "Original", 1);
        ch.setId("chX");
        ch.setTitle("Nuevo título");
        ch.setSourcePageStart(10);

        assertEquals("chX", ch.getId());
        assertEquals("Nuevo título", ch.getTitle());
        assertEquals(10, ch.getSourcePageStart());
    }
}
