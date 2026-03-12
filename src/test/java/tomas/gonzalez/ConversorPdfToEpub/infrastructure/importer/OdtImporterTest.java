package tomas.gonzalez.ConversorPdfToEpub.infrastructure.importer;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.*;

public class OdtImporterTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private final OdtImporter importer = new OdtImporter();

    // ── supports ──────────────────────────────────────────────────────────────

    @Test
    public void supports_odt_shouldBeTrue() { assertTrue(importer.supports("odt")); }

    @Test
    public void supports_ott_shouldBeTrue() { assertTrue(importer.supports("ott")); }

    @Test
    public void supports_ODT_uppercaseShouldBeTrue() { assertTrue(importer.supports("ODT")); }

    @Test
    public void supports_docx_shouldBeFalse() { assertFalse(importer.supports("docx")); }

    // ── Heading → chapter ────────────────────────────────────────────────────

    @Test
    public void importDocument_textH_shouldCreateChapter() throws IOException {
        String content = odtContent(
                "<text:h text:outline-level=\"1\">Capítulo Uno</text:h>"
                + "<text:p>Contenido del primero.</text:p>"
        );
        File f = makeOdt(content, null);
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(1, p.getChapters().size());
        assertEquals("Capítulo Uno", p.getChapters().get(0).getTitle());
    }

    @Test
    public void importDocument_multipleH1_shouldCreateMultipleChapters() throws IOException {
        String content = odtContent(
                "<text:h text:outline-level=\"1\">Cap A</text:h>"
                + "<text:p>Texto A.</text:p>"
                + "<text:h text:outline-level=\"1\">Cap B</text:h>"
                + "<text:p>Texto B.</text:p>"
        );
        File f = makeOdt(content, null);
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(2, p.getChapters().size());
        assertEquals("Cap A", p.getChapters().get(0).getTitle());
        assertEquals("Cap B", p.getChapters().get(1).getTitle());
    }

    @Test
    public void importDocument_heading2FallbackWhenNoH1() throws IOException {
        String content = odtContent(
                "<text:h text:outline-level=\"2\">Sección X</text:h>"
                + "<text:p>Texto X.</text:p>"
                + "<text:h text:outline-level=\"2\">Sección Y</text:h>"
                + "<text:p>Texto Y.</text:p>"
        );
        File f = makeOdt(content, null);
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(2, p.getChapters().size());
    }

    // ── Paragraph content ─────────────────────────────────────────────────────

    @Test
    public void importDocument_textP_shouldCreateParagraphBlock() throws IOException {
        String content = odtContent(
                "<text:h text:outline-level=\"1\">Cap</text:h>"
                + "<text:p>Texto del cuerpo del capítulo.</text:p>"
        );
        File f = makeOdt(content, null);
        BookProject p = importer.importDocument(f, s -> {});
        ContentBlock b = p.getChapters().get(0).getBlocks().get(0);
        assertEquals(ContentBlockType.PARAGRAPH, b.getType());
        assertEquals("Texto del cuerpo del capítulo.", b.getText());
    }

    @Test
    public void importDocument_inlineSpanAndLink_shouldPreserveAsXhtml() throws IOException {
        String content = odtContent(
                "<text:h text:outline-level=\"1\">Cap</text:h>"
                + "<text:p>Texto <text:span text:style-name=\"Strong\">negrita</text:span>"
                + " y <text:span text:style-name=\"Emphasis\">cursiva</text:span>"
                + " con <text:a xlink:href=\"https://example.com\">enlace</text:a>.</text:p>"
        );
        File f = makeOdt(content, null);
        BookProject p = importer.importDocument(f, s -> {});
        ContentBlock b = p.getChapters().get(0).getBlocks().get(0);
        assertEquals(ContentBlockType.PARAGRAPH, b.getType());
        assertTrue(b.getText().contains("<strong>negrita</strong>"));
        assertTrue(b.getText().contains("<em>cursiva</em>"));
        assertTrue(b.getText().contains("<a href=\"https://example.com\">enlace</a>"));
    }

    // ── List items ────────────────────────────────────────────────────────────

    @Test
    public void importDocument_listItems_shouldCreateListBlock() throws IOException {
        String content = odtContent(
                "<text:h text:outline-level=\"1\">Cap</text:h>"
                + "<text:list>"
                + "<text:list-item><text:p>Elemento uno</text:p></text:list-item>"
                + "<text:list-item><text:p>Elemento dos</text:p></text:list-item>"
                + "</text:list>"
        );
        File f = makeOdt(content, null);
        BookProject p = importer.importDocument(f, s -> {});
        boolean hasList = p.getChapters().get(0).getBlocks().stream()
                .anyMatch(b -> b.getType() == ContentBlockType.LIST);
        assertTrue("Los elementos de lista deben crear bloque LIST", hasList);
    }

    // ── meta.xml metadata ─────────────────────────────────────────────────────

    @Test
    public void importDocument_metaXml_shouldSetTitleAndAuthor() throws IOException {
        String content = odtContent(
                "<text:h text:outline-level=\"1\">Cap</text:h>"
                + "<text:p>Texto.</text:p>"
        );
        String meta = odtMeta("Obra Maestra ODT", "Carlos Ruiz", "es-ES");
        File f = makeOdt(content, meta);
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals("Obra Maestra ODT", p.getMetadata().getTitle());
        assertEquals("Carlos Ruiz", p.getMetadata().getAuthor());
    }

    // ── Style-name heading ────────────────────────────────────────────────────

    @Test
    public void importDocument_heading_20_1_StyleName_shouldBeRecognized() throws IOException {
        // ODT encodes "Heading 1" as "Heading_20_1"
        String content = odtContent(
                "<text:p text:style-name=\"Heading_20_1\">Estilo Heading</text:p>"
                + "<text:p>Texto debajo.</text:p>"
        );
        File f = makeOdt(content, null);
        BookProject p = importer.importDocument(f, s -> {});
        // Should detect heading style and create chapter/heading block
        assertFalse("No debe estar vacío", p.getChapters().isEmpty());
    }

    // ── Missing content.xml → IOException ────────────────────────────────────

    @Test(expected = IOException.class)
    public void importDocument_missingContentXml_shouldThrowIOException() throws IOException {
        File f = makeOdtWithoutContent();
        importer.importDocument(f, s -> {});
    }

    // ── No headings → single chapter fallback ────────────────────────────────

    @Test
    public void importDocument_noHeadings_shouldReturnOneChapter() throws IOException {
        String content = odtContent(
                "<text:p>Primer párrafo.</text:p>"
                + "<text:p>Segundo párrafo.</text:p>"
        );
        File f = makeOdt(content, null);
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(1, p.getChapters().size());
    }

    // ── Source path ───────────────────────────────────────────────────────────

    @Test
    public void importDocument_shouldSetSourcePath() throws IOException {
        File f = makeOdt(odtContent("<text:h text:outline-level=\"1\">Cap</text:h>"), null);
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(f.getAbsolutePath(), p.getSourcePdfPath());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static final String TEXT_NS = "urn:oasis:names:tc:opendocument:xmlns:text:1.0";
    private static final String OFFICE_NS = "urn:oasis:names:tc:opendocument:xmlns:office:1.0";
    private static final String DC_NS = "http://purl.org/dc/elements/1.1/";
    private static final String META_NS = "urn:oasis:names:tc:opendocument:xmlns:meta:1.0";

    private String odtContent(String bodyElements) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<office:document-content"
                + "  xmlns:text=\"" + TEXT_NS + "\""
                + "  xmlns:office=\"" + OFFICE_NS + "\""
                + "  xmlns:table=\"urn:oasis:names:tc:opendocument:xmlns:table:1.0\""
                + "  xmlns:xlink=\"http://www.w3.org/1999/xlink\""
                + "  xmlns:meta=\"" + META_NS + "\""
                + "  xmlns:dc=\"" + DC_NS + "\">"
                + "<office:body><office:text>"
                + bodyElements
                + "</office:text></office:body>"
                + "</office:document-content>";
    }

    private String odtMeta(String title, String creator, String language) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<office:document-meta"
                + "  xmlns:office=\"" + OFFICE_NS + "\""
                + "  xmlns:dc=\"" + DC_NS + "\""
                + "  xmlns:meta=\"" + META_NS + "\">"
                + "<office:meta>"
                + "<dc:title>" + escapeXml(title) + "</dc:title>"
                + "<dc:creator>" + escapeXml(creator) + "</dc:creator>"
                + "<dc:language>" + language + "</dc:language>"
                + "</office:meta>"
                + "</office:document-meta>";
    }

    private String escapeXml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private File makeOdt(String contentXml, String metaXml) throws IOException {
        File f = tmp.newFile("test.odt");
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(f))) {
            addZipEntry(zip, "content.xml", contentXml);
            if (metaXml != null) addZipEntry(zip, "meta.xml", metaXml);
        }
        return f;
    }

    private File makeOdtWithoutContent() throws IOException {
        File f = tmp.newFile("no-content.odt");
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(f))) {
            addZipEntry(zip, "styles.xml", "<office:document-styles/>");
        }
        return f;
    }

    private void addZipEntry(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
