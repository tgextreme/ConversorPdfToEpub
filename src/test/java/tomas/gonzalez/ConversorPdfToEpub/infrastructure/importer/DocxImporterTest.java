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

public class DocxImporterTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private final DocxImporter importer = new DocxImporter();

    // ── supports ──────────────────────────────────────────────────────────────

    @Test
    public void supports_docx_shouldBeTrue() { assertTrue(importer.supports("docx")); }

    @Test
    public void supports_DOCX_uppercaseShouldBeTrue() { assertTrue(importer.supports("DOCX")); }

    @Test
    public void supports_html_shouldBeFalse() { assertFalse(importer.supports("html")); }

    @Test
    public void supports_odt_shouldBeFalse() { assertFalse(importer.supports("odt")); }

    // ── Heading → chapter ────────────────────────────────────────────────────

    @Test
    public void importDocument_heading1Style_shouldCreateChapter() throws IOException {
        String docXml = wmlDoc(
                wmlPara("Heading1", "Capítulo Uno")
                + wmlPara(null, "Contenido del primer capítulo.")
        );
        File f = makeDocx(docXml);
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(1, p.getChapters().size());
        assertEquals("Capítulo Uno", p.getChapters().get(0).getTitle());
    }

    @Test
    public void importDocument_multipleHeading1_shouldCreateMultipleChapters() throws IOException {
        String docXml = wmlDoc(
                wmlPara("Heading1", "Cap 1") + wmlPara(null, "Texto uno.")
                + wmlPara("Heading1", "Cap 2") + wmlPara(null, "Texto dos.")
        );
        File f = makeDocx(docXml);
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(2, p.getChapters().size());
        assertEquals("Cap 1", p.getChapters().get(0).getTitle());
        assertEquals("Cap 2", p.getChapters().get(1).getTitle());
    }

    @Test
    public void importDocument_heading2FallbackWhenNoH1_shouldSplitByH2() throws IOException {
        String docXml = wmlDoc(
                wmlPara("Heading2", "Sección A") + wmlPara(null, "Texto A.")
                + wmlPara("Heading2", "Sección B") + wmlPara(null, "Texto B.")
        );
        File f = makeDocx(docXml);
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(2, p.getChapters().size());
    }

    // ── Paragraph content ─────────────────────────────────────────────────────

    @Test
    public void importDocument_paragraph_shouldCreateParagraphBlock() throws IOException {
        String docXml = wmlDoc(
                wmlPara("Heading1", "Cap")
                + wmlPara(null, "Este es el texto del párrafo.")
        );
        File f = makeDocx(docXml);
        BookProject p = importer.importDocument(f, s -> {});
        ContentBlock b = p.getChapters().get(0).getBlocks().get(0);
        assertEquals(ContentBlockType.PARAGRAPH, b.getType());
        assertEquals("Este es el texto del párrafo.", b.getText());
    }

    @Test
    public void importDocument_inlineRunFormatting_shouldPreserveAsXhtml() throws IOException {
        String richPara = "<w:p>"
                + "<w:r><w:t>Texto </w:t></w:r>"
                + "<w:r><w:rPr><w:b/></w:rPr><w:t>negrita</w:t></w:r>"
                + "<w:r><w:t> y </w:t></w:r>"
                + "<w:r><w:rPr><w:i/></w:rPr><w:t>cursiva</w:t></w:r>"
                + "</w:p>";

        String docXml = wmlDoc(
                wmlPara("Heading1", "Cap")
                + richPara
        );

        File f = makeDocx(docXml);
        BookProject p = importer.importDocument(f, s -> {});
        ContentBlock b = p.getChapters().get(0).getBlocks().get(0);
        assertEquals(ContentBlockType.PARAGRAPH, b.getType());
        assertTrue(b.getText().contains("<strong>negrita</strong>"));
        assertTrue(b.getText().contains("<em>cursiva</em>"));
    }

    // ── Spanish heading style ─────────────────────────────────────────────────

    @Test
    public void importDocument_titulo1Style_shouldActAsHeading() throws IOException {
        String docXml = wmlDoc(
                wmlPara("Titulo1", "Título en Español")
                + wmlPara(null, "Contenido.")
        );
        File f = makeDocx(docXml);
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(1, p.getChapters().size());
        assertEquals("Título en Español", p.getChapters().get(0).getTitle());
    }

    // ── Core properties metadata ──────────────────────────────────────────────

    @Test
    public void importDocument_coreProperties_shouldSetTitleAndAuthor() throws IOException {
        String docXml = wmlDoc(wmlPara("Heading1", "Cap") + wmlPara(null, "Texto."));
        String coreXml = corePropsXml("El Gran Libro", "María López", "es");
        File f = makeDocxWithCore(docXml, coreXml);
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals("El Gran Libro", p.getMetadata().getTitle());
        assertEquals("María López", p.getMetadata().getAuthor());
    }

    // ── Missing word/document.xml ─────────────────────────────────────────────

    @Test(expected = IOException.class)
    public void importDocument_missingDocumentXml_shouldThrowIOException() throws IOException {
        File f = makeEmptyDocx();
        importer.importDocument(f, s -> {});
    }

    // ── No chapters → fallback ────────────────────────────────────────────────

    @Test
    public void importDocument_onlyParagraphsNoHeadings_shouldReturnOneChapter() throws IOException {
        String docXml = wmlDoc(
                wmlPara(null, "Primer párrafo.")
                + wmlPara(null, "Segundo párrafo.")
        );
        File f = makeDocx(docXml);
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(1, p.getChapters().size());
    }

    // ── Source path ──────────────────────────────────────────────────────────

    @Test
    public void importDocument_shouldSetSourcePath() throws IOException {
        File f = makeDocx(wmlDoc(wmlPara("Heading1", "Cap") + wmlPara(null, "Texto.")));
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(f.getAbsolutePath(), p.getSourcePdfPath());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /** Builds a full WML document wrapping body content. */
    private String wmlDoc(String body) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                + "<w:body>" + body + "</w:body></w:document>";
    }

    /** Builds a WML paragraph with optional style and text. */
    private String wmlPara(String styleId, String text) {
        String pPr = styleId != null
                ? "<w:pPr><w:pStyle w:val=\"" + styleId + "\"/></w:pPr>"
                : "";
        return "<w:p>" + pPr + "<w:r><w:t>" + escapeXml(text) + "</w:t></w:r></w:p>";
    }

    /** Core properties XML (docProps/core.xml). */
    private String corePropsXml(String title, String creator, String language) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<cp:coreProperties"
                + "  xmlns:cp=\"http://schemas.openxmlformats.org/package/2006/metadata/core-properties\""
                + "  xmlns:dc=\"http://purl.org/dc/elements/1.1/\">"
                + "<dc:title>" + escapeXml(title) + "</dc:title>"
                + "<dc:creator>" + escapeXml(creator) + "</dc:creator>"
                + "<dc:language>" + language + "</dc:language>"
                + "</cp:coreProperties>";
    }

    private String escapeXml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private File makeDocx(String documentXml) throws IOException {
        File f = tmp.newFile("test.docx");
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(f))) {
            addZipEntry(zip, "word/document.xml", documentXml);
        }
        return f;
    }

    private File makeDocxWithCore(String documentXml, String coreXml) throws IOException {
        File f = tmp.newFile("test-meta.docx");
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(f))) {
            addZipEntry(zip, "word/document.xml", documentXml);
            addZipEntry(zip, "docProps/core.xml", coreXml);
        }
        return f;
    }

    private File makeEmptyDocx() throws IOException {
        File f = tmp.newFile("empty.docx");
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(f))) {
            addZipEntry(zip, "word/styles.xml", "<w:styles/>");
        }
        return f;
    }

    private void addZipEntry(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
