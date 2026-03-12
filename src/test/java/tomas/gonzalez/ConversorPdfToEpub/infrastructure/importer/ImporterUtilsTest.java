package tomas.gonzalez.ConversorPdfToEpub.infrastructure.importer;

import org.junit.Test;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class ImporterUtilsTest {

    // ── chapterId ─────────────────────────────────────────────────────────────

    @Test
    public void chapterId_singleDigit_shouldPadToThree() {
        assertEquals("chapter001", ImporterUtils.chapterId(1));
    }

    @Test
    public void chapterId_twoDigits_shouldPadToThree() {
        assertEquals("chapter042", ImporterUtils.chapterId(42));
    }

    @Test
    public void chapterId_threeDigits_shouldNotPad() {
        assertEquals("chapter123", ImporterUtils.chapterId(123));
    }

    // ── stripExtension ────────────────────────────────────────────────────────

    @Test
    public void stripExtension_withDot_shouldRemoveExtension() {
        assertEquals("miDocumento", ImporterUtils.stripExtension("miDocumento.docx"));
    }

    @Test
    public void stripExtension_withoutDot_shouldReturnOriginal() {
        assertEquals("readme", ImporterUtils.stripExtension("readme"));
    }

    @Test
    public void stripExtension_dotAtStart_shouldReturnOriginal() {
        assertEquals(".gitignore", ImporterUtils.stripExtension(".gitignore"));
    }

    // ── applyFilenameMetadata ─────────────────────────────────────────────────

    @Test
    public void applyFilenameMetadata_shouldSetSourcePath() {
        BookProject p = new BookProject();
        File f = new File("/some/path/libro.html");
        ImporterUtils.applyFilenameMetadata(p, f);
        assertEquals(f.getAbsolutePath(), p.getSourcePdfPath());
    }

    @Test
    public void applyFilenameMetadata_shouldSetTitleFromFilename() {
        BookProject p = new BookProject();
        File f = new File("mi_libro.md");
        ImporterUtils.applyFilenameMetadata(p, f);
        assertEquals("mi_libro", p.getMetadata().getTitle());
    }

    @Test
    public void applyFilenameMetadata_shouldNotOverrideExistingTitle() {
        BookProject p = new BookProject();
        p.getMetadata().setTitle("Título Manual");
        File f = new File("archivo.txt");
        ImporterUtils.applyFilenameMetadata(p, f);
        assertEquals("Título Manual", p.getMetadata().getTitle());
    }

    // ── addBlock ──────────────────────────────────────────────────────────────

    @Test
    public void addBlock_emptyChapterList_shouldCreateDefaultChapter() {
        List<Chapter> chapters = new java.util.ArrayList<>();
        ImporterUtils.addBlock(chapters, ContentBlockType.PARAGRAPH, "Hola mundo", 0);
        assertEquals(1, chapters.size());
        assertEquals("Documento", chapters.get(0).getTitle());
        assertEquals(1, chapters.get(0).getBlocks().size());
    }

    @Test
    public void addBlock_blankText_shouldNotAddBlock() {
        List<Chapter> chapters = new java.util.ArrayList<>();
        chapters.add(new Chapter("ch1", "Cap", 1));
        ImporterUtils.addBlock(chapters, ContentBlockType.PARAGRAPH, "   ", 0);
        assertEquals(0, chapters.get(0).getBlocks().size());
    }

    @Test
    public void addBlock_nullText_shouldNotAddBlock() {
        List<Chapter> chapters = new java.util.ArrayList<>();
        chapters.add(new Chapter("ch1", "Cap", 1));
        ImporterUtils.addBlock(chapters, ContentBlockType.PARAGRAPH, null, 0);
        assertEquals(0, chapters.get(0).getBlocks().size());
    }

    @Test
    public void addBlock_existingChapters_shouldAddToLast() {
        List<Chapter> chapters = new java.util.ArrayList<>();
        chapters.add(new Chapter("ch1", "Cap 1", 1));
        chapters.add(new Chapter("ch2", "Cap 2", 2));
        ImporterUtils.addBlock(chapters, ContentBlockType.PARAGRAPH, "Texto", 0);
        assertEquals(0, chapters.get(0).getBlocks().size());
        assertEquals(1, chapters.get(1).getBlocks().size());
    }

    // ── removeEmptyChapters ───────────────────────────────────────────────────

    @Test
    public void removeEmptyChapters_shouldRemoveChaptersWithoutBlocks() {
        Chapter withBlocks = new Chapter("ch1", "Con contenido", 1);
        withBlocks.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Texto", 1, 0));
        Chapter empty = new Chapter("ch2", "Sin contenido", 2);

        List<Chapter> result = ImporterUtils.removeEmptyChapters(
                Arrays.asList(withBlocks, empty));

        assertEquals(1, result.size());
        assertEquals("ch1", result.get(0).getId());
    }

    @Test
    public void removeEmptyChapters_allEmpty_shouldReturnEmptyList() {
        List<Chapter> result = ImporterUtils.removeEmptyChapters(
                Arrays.asList(new Chapter("ch1", "A", 1), new Chapter("ch2", "B", 2)));
        assertTrue(result.isEmpty());
    }

    // ── headingType ───────────────────────────────────────────────────────────

    @Test
    public void headingType_level1_shouldReturnHEADING_1() {
        assertEquals(ContentBlockType.HEADING_1, ImporterUtils.headingType(1));
    }

    @Test
    public void headingType_level2_shouldReturnHEADING_2() {
        assertEquals(ContentBlockType.HEADING_2, ImporterUtils.headingType(2));
    }

    @Test
    public void headingType_level3_shouldReturnHEADING_3() {
        assertEquals(ContentBlockType.HEADING_3, ImporterUtils.headingType(3));
    }

    @Test
    public void headingType_highLevel_shouldFallbackToHEADING_3() {
        assertEquals(ContentBlockType.HEADING_3, ImporterUtils.headingType(6));
    }
}
