package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public class BookProjectTest {

    @Test
    public void constructor_shouldInitializeWithDefaults() {
        BookProject p = new BookProject();
        assertNotNull(p.getMetadata());
        assertNotNull(p.getChapters());
        assertTrue(p.getChapters().isEmpty());
        assertNotNull(p.getRawPages());
        assertTrue(p.getRawPages().isEmpty());
        assertNotNull(p.getHeaderFooterPatterns());
        assertTrue(p.getHeaderFooterPatterns().isEmpty());
        assertFalse(p.isModified());
        assertEquals(0, p.getTotalPages());
    }

    @Test
    public void getTotalBlocks_shouldSumBlocksAcrossAllChapters() {
        BookProject p = new BookProject();

        Chapter c1 = new Chapter("ch1", "Capítulo 1", 1);
        c1.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Texto A", 1, 0));
        c1.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Texto B", 1, 1));

        Chapter c2 = new Chapter("ch2", "Capítulo 2", 2);
        c2.addBlock(new ContentBlock(ContentBlockType.HEADING_1, "Titulo", 2, 0));

        p.setChapters(Arrays.asList(c1, c2));
        assertEquals(3, p.getTotalBlocks());
    }

    @Test
    public void getTotalBlocks_shouldReturnZeroWhenNoChapters() {
        assertEquals(0, new BookProject().getTotalBlocks());
    }

    @Test
    public void setters_shouldUpdateFields() {
        BookProject p = new BookProject();
        p.setSourcePdfPath("/path/to/file.pdf");
        p.setTotalPages(99);
        p.setModified(true);

        assertEquals("/path/to/file.pdf", p.getSourcePdfPath());
        assertEquals(99, p.getTotalPages());
        assertTrue(p.isModified());
    }
}
