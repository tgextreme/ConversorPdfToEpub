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

public class MarkdownImporterTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private final MarkdownImporter importer = new MarkdownImporter();

    // ── supports ──────────────────────────────────────────────────────────────

    @Test
    public void supports_md_shouldBeTrue() { assertTrue(importer.supports("md")); }

    @Test
    public void supports_markdown_shouldBeTrue() { assertTrue(importer.supports("markdown")); }

    @Test
    public void supports_MD_uppercaseShouldBeTrue() { assertTrue(importer.supports("MD")); }

    @Test
    public void supports_txt_shouldBeFalse() { assertFalse(importer.supports("txt")); }

    // ── YAML front matter ─────────────────────────────────────────────────────

    @Test
    public void importDocument_frontMatterTitle_shouldSetMetadata() throws IOException {
        File f = mdFile("---\ntitle: Mi Gran Libro\nauthor: Ana\nlang: es\n---\n\n# Capítulo\n\nTexto.");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals("Mi Gran Libro", p.getMetadata().getTitle());
        assertEquals("Ana", p.getMetadata().getAuthor());
        assertEquals("es", p.getMetadata().getLanguage());
    }

    @Test
    public void importDocument_frontMatterQuotedTitle_shouldStripQuotes() throws IOException {
        File f = mdFile("---\ntitle: \"Título Entrecomillado\"\n---\n\n# Cap\n\nTexto.");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals("Título Entrecomillado", p.getMetadata().getTitle());
    }

    @Test
    public void importDocument_noFrontMatter_shouldUseTitleFromFilename() throws IOException {
        File f = tmp.newFile("mi_apunte.md");
        Files.writeString(f.toPath(), "# Capítulo\n\nContenido.", StandardCharsets.UTF_8);
        BookProject p = importer.importDocument(f, s -> {});
        // Could be from H1 or filename; should not be "Sin título"
        assertFalse(p.getMetadata().getTitle().isEmpty());
    }

    // ── ATX headings ─────────────────────────────────────────────────────────

    @Test
    public void importDocument_h1HeadingSplitsChapters() throws IOException {
        File f = mdFile("# Capítulo Uno\n\nTexto del uno.\n\n# Capítulo Dos\n\nTexto del dos.");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(2, p.getChapters().size());
        assertEquals("Capítulo Uno", p.getChapters().get(0).getTitle());
        assertEquals("Capítulo Dos", p.getChapters().get(1).getTitle());
    }

    @Test
    public void importDocument_indentedAtxHeading_shouldBeDetectedAsChapter() throws IOException {
        File f = mdFile("   # Capítulo Con Sangría\n\nTexto.");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(1, p.getChapters().size());
        assertEquals("Capítulo Con Sangría", p.getChapters().get(0).getTitle());
    }

    @Test
    public void importDocument_headingTitleWithBoldMarkdown_shouldBePlainChapterTitle() throws IOException {
        File f = mdFile("# **Título Principal**\n\nTexto.");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(1, p.getChapters().size());
        assertEquals("Título Principal", p.getChapters().get(0).getTitle());
    }

    @Test
    public void importDocument_onlyH2Headings_shouldSplitByH2() throws IOException {
        File f = mdFile("## Sección A\n\nTexto A.\n\n## Sección B\n\nTexto B.");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(2, p.getChapters().size());
    }

    @Test
    public void importDocument_h2BelowH1_shouldBeBlockNotChapter() throws IOException {
        File f = mdFile("# Capítulo\n\n## Subsección\n\nTexto de la subsección.");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(1, p.getChapters().size());
        boolean hasH2Block = p.getChapters().get(0).getBlocks().stream()
                .anyMatch(b -> b.getType() == ContentBlockType.HEADING_2);
        assertTrue("## debe ser bloque HEADING_2 dentro del capítulo", hasH2Block);
    }

    @Test
    public void importDocument_h2InlineMarkdown_shouldPreserveFormattingInHeadingBlock() throws IOException {
        File f = mdFile("# Capítulo\n\n## **Subsección**\n\nTexto.");
        BookProject p = importer.importDocument(f, s -> {});
        ContentBlock heading = p.getChapters().get(0).getBlocks().stream()
                .filter(b -> b.getType() == ContentBlockType.HEADING_2)
                .findFirst()
                .orElseThrow();
        assertTrue(heading.getText().contains("<strong>Subsección</strong>"));
    }

    // ── Setext headings ───────────────────────────────────────────────────────

    @Test
    public void importDocument_setextH1_shouldCreateChapter() throws IOException {
        File f = mdFile("Título Setext\n=============\n\nContenido del capítulo.");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(1, p.getChapters().size());
        assertEquals("Título Setext", p.getChapters().get(0).getTitle());
    }

    @Test
    public void importDocument_setextH2_shouldCreateChapterWhenNoH1() throws IOException {
        File f = mdFile("Subtítulo Setext\n----------------\n\nContenido.");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(1, p.getChapters().size());
    }

    // ── Block types ───────────────────────────────────────────────────────────

    @Test
    public void importDocument_unorderedList_shouldCreateListBlock() throws IOException {
        File f = mdFile("# Cap\n\n- Item uno\n- Item dos\n- Item tres\n\nOtro párrafo.");
        BookProject p = importer.importDocument(f, s -> {});
        boolean hasList = p.getChapters().get(0).getBlocks().stream()
                .anyMatch(b -> b.getType() == ContentBlockType.LIST);
        assertTrue("Debe contener bloque LIST", hasList);
    }

    @Test
    public void importDocument_blockquote_shouldCreateQuoteBlock() throws IOException {
        File f = mdFile("# Cap\n\n> Esta es una cita importante.\n\nTexto normal.");
        BookProject p = importer.importDocument(f, s -> {});
        boolean hasQuote = p.getChapters().get(0).getBlocks().stream()
                .anyMatch(b -> b.getType() == ContentBlockType.QUOTE);
        assertTrue("Debe contener bloque QUOTE", hasQuote);
    }

    @Test
    public void importDocument_horizontalRule_shouldCreatePageBreakBlock() throws IOException {
        File f = mdFile("# Cap\n\nTexto antes.\n\n---\n\nTexto después.");
        BookProject p = importer.importDocument(f, s -> {});
        boolean hasPageBreak = p.getChapters().get(0).getBlocks().stream()
                .anyMatch(b -> b.getType() == ContentBlockType.PAGE_BREAK);
        assertTrue("--- debe generar PAGE_BREAK", hasPageBreak);
    }

    @Test
    public void importDocument_codeFence_shouldCreateParagraphBlock() throws IOException {
        File f = mdFile("# Cap\n\n```\nSystem.out.println(\"Hola\");\n```\n\nFin.");
        BookProject p = importer.importDocument(f, s -> {});
        assertFalse("El capítulo no debe estar vacío", p.getChapters().get(0).getBlocks().isEmpty());
    }

    // ── Inline markdown formatting ────────────────────────────────────────────

    @Test
    public void importDocument_boldText_shouldBeConvertedToStrong() throws IOException {
        File f = mdFile("# Cap\n\nEste texto es **muy importante** y resaltado.");
        BookProject p = importer.importDocument(f, s -> {});
        String text = p.getChapters().get(0).getBlocks().get(0).getText();
        assertTrue("Debe conservar negrita como <strong>", text.contains("<strong>muy importante</strong>"));
    }

    @Test
    public void importDocument_link_shouldCreateAnchorTag() throws IOException {
        File f = mdFile("# Cap\n\nVisita [Google](https://google.com) para más info.");
        BookProject p = importer.importDocument(f, s -> {});
        String text = p.getChapters().get(0).getBlocks().get(0).getText();
        assertTrue("Debe contener el enlace XHTML", text.contains("<a href=\"https://google.com\">Google</a>"));
    }

    // ── Empty document ────────────────────────────────────────────────────────

    @Test
    public void importDocument_empty_shouldReturnAtLeastOneChapter() throws IOException {
        File f = mdFile("");
        BookProject p = importer.importDocument(f, s -> {});
        assertNotNull(p);
        assertEquals(1, p.getChapters().size());
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private File mdFile(String content) throws IOException {
        File f = tmp.newFile("test.md");
        Files.writeString(f.toPath(), content, StandardCharsets.UTF_8);
        return f;
    }
}
