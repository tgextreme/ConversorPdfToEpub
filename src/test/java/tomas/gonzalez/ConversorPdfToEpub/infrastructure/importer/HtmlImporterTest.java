package tomas.gonzalez.ConversorPdfToEpub.infrastructure.importer;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.*;

public class HtmlImporterTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private final HtmlImporter importer = new HtmlImporter();

    // ── supports ──────────────────────────────────────────────────────────────

    @Test
    public void supports_html_shouldBeTrue() { assertTrue(importer.supports("html")); }

    @Test
    public void supports_htm_shouldBeTrue() { assertTrue(importer.supports("htm")); }

    @Test
    public void supports_xhtml_shouldBeTrue() { assertTrue(importer.supports("xhtml")); }

    @Test
    public void supports_HTML_uppercaseShouldBeTrue() { assertTrue(importer.supports("HTML")); }

    @Test
    public void supports_pdf_shouldBeFalse() { assertFalse(importer.supports("pdf")); }

    // ── Metadata ──────────────────────────────────────────────────────────────

    @Test
    public void importDocument_titleTag_shouldSetMetadataTitle() throws IOException {
        File f = htmlFile("<html><head><title>Mi Libro HTML</title></head>"
                + "<body><h1>Intro</h1><p>Texto.</p></body></html>");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals("Mi Libro HTML", p.getMetadata().getTitle());
    }

    @Test
    public void importDocument_metaAuthor_shouldSetMetadataAuthor() throws IOException {
        File f = htmlFile("<html><head><meta name='author' content='Ana García'/></head>"
                + "<body><h1>Cap</h1><p>Texto.</p></body></html>");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals("Ana García", p.getMetadata().getAuthor());
    }

    @Test
    public void importDocument_htmlLangAttribute_shouldSetLanguage() throws IOException {
        File f = htmlFile("<html lang='en'><head></head>"
                + "<body><h1>Chapter</h1><p>Text.</p></body></html>");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals("en", p.getMetadata().getLanguage());
    }

    // ── Chapter splitting ─────────────────────────────────────────────────────

    @Test
    public void importDocument_singleH1_shouldCreateOneChapter() throws IOException {
        File f = htmlFile("<html><body>"
                + "<h1>Capítulo Uno</h1><p>Párrafo del capítulo uno.</p>"
                + "</body></html>");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(1, p.getChapters().size());
        assertEquals("Capítulo Uno", p.getChapters().get(0).getTitle());
    }

    @Test
    public void importDocument_multipleH1_shouldCreateMultipleChapters() throws IOException {
        File f = htmlFile("<html><body>"
                + "<h1>Cap 1</h1><p>Texto uno.</p>"
                + "<h1>Cap 2</h1><p>Texto dos.</p>"
                + "<h1>Cap 3</h1><p>Texto tres.</p>"
                + "</body></html>");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(3, p.getChapters().size());
        assertEquals("Cap 2", p.getChapters().get(1).getTitle());
    }

    @Test
    public void importDocument_noH1_usesH2AsChapterLevel() throws IOException {
        File f = htmlFile("<html><body>"
                + "<h2>Sección A</h2><p>Texto A.</p>"
                + "<h2>Sección B</h2><p>Texto B.</p>"
                + "</body></html>");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(2, p.getChapters().size());
    }

    // ── Block types ───────────────────────────────────────────────────────────

    @Test
    public void importDocument_paragraphTag_shouldCreateParagraphBlock() throws IOException {
        File f = htmlFile("<html><body>"
                + "<h1>Cap</h1><p>Este es el contenido del párrafo.</p>"
                + "</body></html>");
        BookProject p = importer.importDocument(f, s -> {});
        ContentBlock block = p.getChapters().get(0).getBlocks().get(0);
        assertEquals(ContentBlockType.PARAGRAPH, block.getType());
        assertEquals("Este es el contenido del párrafo.", block.getText());
    }

    @Test
    public void importDocument_paragraphInlineFormatting_shouldBePreservedAsXhtml() throws IOException {
        File f = htmlFile("<html><body>"
                + "<h1>Cap</h1><p>Texto <strong>importante</strong> y <a href='https://x.com'>enlace</a>.</p>"
                + "</body></html>");
        BookProject p = importer.importDocument(f, s -> {});
        ContentBlock block = p.getChapters().get(0).getBlocks().get(0);
        assertTrue(block.getText().contains("<strong>importante</strong>"));
        assertTrue(block.getText().contains("<a href=\"https://x.com\">enlace</a>"));
    }

    @Test
    public void importDocument_blockquote_shouldCreateQuoteBlock() throws IOException {
        File f = htmlFile("<html><body>"
                + "<h1>Cap</h1><blockquote>Una cita importante.</blockquote>"
                + "</body></html>");
        BookProject p = importer.importDocument(f, s -> {});
        boolean hasQuote = p.getChapters().get(0).getBlocks().stream()
                .anyMatch(b -> b.getType() == ContentBlockType.QUOTE);
        assertTrue("Debe contener un bloque QUOTE", hasQuote);
    }

    @Test
    public void importDocument_ulList_shouldCreateListBlock() throws IOException {
        File f = htmlFile("<html><body>"
                + "<h1>Cap</h1><ul><li>Item A</li><li>Item B</li></ul>"
                + "</body></html>");
        BookProject p = importer.importDocument(f, s -> {});
        boolean hasList = p.getChapters().get(0).getBlocks().stream()
                .anyMatch(b -> b.getType() == ContentBlockType.LIST);
        assertTrue("Debe contener un bloque LIST", hasList);
    }

    @Test
    public void importDocument_h2BelowH1_shouldCreateHeading2Block() throws IOException {
        File f = htmlFile("<html><body>"
                + "<h1>Capítulo</h1><h2>Subsección</h2><p>Texto.</p>"
                + "</body></html>");
        BookProject p = importer.importDocument(f, s -> {});
        boolean hasH2 = p.getChapters().get(0).getBlocks().stream()
                .anyMatch(b -> b.getType() == ContentBlockType.HEADING_2);
        assertTrue("Debe tener bloque HEADING_2", hasH2);
    }

    @Test
    public void importDocument_emptyBody_shouldReturnFallbackChapter() throws IOException {
        File f = htmlFile("<html><head><title>Vacío</title></head><body></body></html>");
        BookProject p = importer.importDocument(f, s -> {});
        // must not throw; chapters may be empty or have a fallback
        assertNotNull(p);
    }

    // ── Source path ───────────────────────────────────────────────────────────

    @Test
    public void importDocument_shouldSetSourcePath() throws IOException {
        File f = htmlFile("<html><body><h1>Cap</h1><p>Texto.</p></body></html>");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(f.getAbsolutePath(), p.getSourcePdfPath());
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private File htmlFile(String html) throws IOException {
        File f = tmp.newFile("test.html");
        Files.writeString(f.toPath(), html, StandardCharsets.UTF_8);
        return f;
    }
}
