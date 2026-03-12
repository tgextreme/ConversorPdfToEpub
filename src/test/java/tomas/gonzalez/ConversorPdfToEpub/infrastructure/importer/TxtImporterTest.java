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

public class TxtImporterTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private final TxtImporter importer = new TxtImporter();

    // ── supports ──────────────────────────────────────────────────────────────

    @Test
    public void supports_txt_shouldBeTrue() { assertTrue(importer.supports("txt")); }

    @Test
    public void supports_text_shouldBeTrue() { assertTrue(importer.supports("text")); }

    @Test
    public void supports_TXT_uppercaseShouldBeTrue() { assertTrue(importer.supports("TXT")); }

    @Test
    public void supports_md_shouldBeFalse() { assertFalse(importer.supports("md")); }

    // ── ALL-CAPS heading ──────────────────────────────────────────────────────

    @Test
    public void importDocument_allCapsLine_shouldStartNewChapter() throws IOException {
        File f = txtFile("INTRODUCCIÓN\n\nEste es el primer párrafo del libro.");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(1, p.getChapters().size());
        assertEquals("INTRODUCCIÓN", p.getChapters().get(0).getTitle());
    }

    @Test
    public void importDocument_multipleAllCapsHeadings_shouldCreateMultipleChapters() throws IOException {
        File f = txtFile("CAPÍTULO UNO\n\nTexto del capítulo uno.\n\nCAPÍTULO DOS\n\nTexto del capítulo dos.");
        BookProject p = importer.importDocument(f, s -> {});
        assertTrue("Debe haber al menos 2 capítulos", p.getChapters().size() >= 2);
    }

    // ── Chapter keyword ───────────────────────────────────────────────────────

    @Test
    public void importDocument_capitulo_keyword_shouldStartNewChapter() throws IOException {
        File f = txtFile("Capítulo 1 El Inicio\n\nTexto del inicio.\n\nCapítulo 2 El Clímax\n\nTexto del clímax.");
        BookProject p = importer.importDocument(f, s -> {});
        assertTrue("Debe haber capítulos del tipo capítulo", p.getChapters().size() >= 2);
    }

    @Test
    public void importDocument_chapterKeyword_english_shouldWork() throws IOException {
        File f = txtFile("Chapter One\n\nThe story begins here.\n\nChapter Two\n\nThe story continues.");
        BookProject p = importer.importDocument(f, s -> {});
        assertTrue(p.getChapters().size() >= 2);
    }

    // ── Numbered heading ──────────────────────────────────────────────────────

    @Test
    public void importDocument_numberedSection_shouldCreateHeading2Block() throws IOException {
        File f = txtFile("TITULO PRINCIPAL\n\nTexto previo.\n\n1.2 Subsección Importante\n\nTexto de la subsección.");
        BookProject p = importer.importDocument(f, s -> {});
        boolean hasH2 = p.getChapters().stream()
                .flatMap(ch -> ch.getBlocks().stream())
                .anyMatch(b -> b.getType() == ContentBlockType.HEADING_2
                        || b.getType() == ContentBlockType.HEADING_3);
        assertTrue("Los encabezados numerados deben generar HEADING_2/3", hasH2);
    }

    // ── List items ────────────────────────────────────────────────────────────

    @Test
    public void importDocument_listItems_shouldCreateListBlock() throws IOException {
        File f = txtFile("SECCIÓN\n\nTexto introductorio.\n\n- Primer elemento\n- Segundo elemento\n- Tercero");
        BookProject p = importer.importDocument(f, s -> {});
        boolean hasList = p.getChapters().stream()
                .flatMap(ch -> ch.getBlocks().stream())
                .anyMatch(b -> b.getType() == ContentBlockType.LIST);
        assertTrue("Los ítems de lista deben generar bloque LIST", hasList);
    }

    @Test
    public void importDocument_numberedList_shouldCreateListBlock() throws IOException {
        File f = txtFile("SECCIÓN\n\nTexto.\n\n1. Primer punto\n2. Segundo punto");
        BookProject p = importer.importDocument(f, s -> {});
        boolean hasList = p.getChapters().stream()
                .flatMap(ch -> ch.getBlocks().stream())
                .anyMatch(b -> b.getType() == ContentBlockType.LIST);
        assertTrue(hasList);
    }

    // ── Paragraph accumulation ────────────────────────────────────────────────

    @Test
    public void importDocument_blankLineSeparatedParagraphs_shouldCreateMultipleBlocks() throws IOException {
        File f = txtFile("SECCIÓN\n\nPrimer párrafo de texto.\n\nSegundo párrafo diferente.\n\nTercer párrafo.");
        BookProject p = importer.importDocument(f, s -> {});
        long paraCount = p.getChapters().stream()
                .flatMap(ch -> ch.getBlocks().stream())
                .filter(b -> b.getType() == ContentBlockType.PARAGRAPH)
                .count();
        assertTrue("Debe haber al menos 3 párrafos", paraCount >= 3);
    }

    // ── Hyphen continuation ───────────────────────────────────────────────────

    @Test
    public void importDocument_hyphenContinuation_shouldJoinWords() throws IOException {
        File f = txtFile("SECCIÓN\n\nUna pala-\nbra cortada debe unirse.\n");
        BookProject p = importer.importDocument(f, s -> {});
        String text = p.getChapters().stream()
                .flatMap(ch -> ch.getBlocks().stream())
                .filter(b -> b.getType() == ContentBlockType.PARAGRAPH)
                .map(ContentBlock::getText)
                .findFirst().orElse("");
        assertTrue("La palabra cortada debe unirse: 'palabra'", text.contains("palabra"));
    }

    // ── Separator lines ───────────────────────────────────────────────────────

    @Test
    public void importDocument_separatorLine_shouldBeIgnored() throws IOException {
        File f = txtFile("SECCIÓN\n\nTexto antes.\n\n----------\n\nTexto después.");
        BookProject p = importer.importDocument(f, s -> {});
        // Separator should not appear as text content
        boolean hasSep = p.getChapters().stream()
                .flatMap(ch -> ch.getBlocks().stream())
                .anyMatch(b -> b.getText().contains("----------"));
        assertFalse("El separador no debe estar en el contenido", hasSep);
    }

    // ── Empty file ────────────────────────────────────────────────────────────

    @Test
    public void importDocument_emptyFile_shouldReturnOneChapter() throws IOException {
        File f = txtFile("");
        BookProject p = importer.importDocument(f, s -> {});
        assertNotNull(p);
        assertEquals(1, p.getChapters().size());
    }

    // ── Source path ───────────────────────────────────────────────────────────

    @Test
    public void importDocument_shouldSetSourcePath() throws IOException {
        File f = txtFile("SECCIÓN\n\nTexto.");
        BookProject p = importer.importDocument(f, s -> {});
        assertEquals(f.getAbsolutePath(), p.getSourcePdfPath());
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private File txtFile(String content) throws IOException {
        File f = tmp.newFile("test.txt");
        Files.writeString(f.toPath(), content, StandardCharsets.UTF_8);
        return f;
    }
}
