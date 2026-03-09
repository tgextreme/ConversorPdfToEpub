package tomas.gonzalez.ConversorPdfToEpub.infrastructure.epub;

import org.junit.Test;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import static org.junit.Assert.*;

public class NavigationDocumentGeneratorTest {

    private final NavigationDocumentGenerator gen = new NavigationDocumentGenerator();

    @Test
    public void generate_shouldContainChapterLinksAndTitles() {
        BookProject p = new BookProject();
        p.getChapters().add(new Chapter("ch1", "Capítulo Uno", 1));
        p.getChapters().add(new Chapter("ch2", "Capítulo Dos", 2));
        String nav = gen.generate(p);
        assertTrue(nav.contains("href=\"text/ch1.xhtml\""));
        assertTrue(nav.contains("href=\"text/ch2.xhtml\""));
        assertTrue(nav.contains("Capítulo Uno"));
        assertTrue(nav.contains("Capítulo Dos"));
    }

    @Test
    public void generate_shouldEscapeXmlCharsInTitles() {
        BookProject p = new BookProject();
        p.getChapters().add(new Chapter("ch1", "Cap & <Intro>", 1));
        String nav = gen.generate(p);
        assertTrue(nav.contains("Cap &amp; &lt;Intro&gt;"));
        assertFalse(nav.contains("Cap & <Intro>"));
    }

    @Test
    public void generate_shouldHaveEpubTocType() {
        BookProject p = new BookProject();
        String nav = gen.generate(p);
        assertTrue(nav.contains("epub:type=\"toc\""));
    }

    @Test
    public void generate_shouldContainTableOfContentsHeading() {
        BookProject p = new BookProject();
        String nav = gen.generate(p);
        assertTrue(nav.contains("Tabla de contenidos"));
    }

    @Test
    public void generate_shouldContainDocumentLanguage() {
        BookProject p = new BookProject();
        p.getMetadata().setLanguage("en");
        String nav = gen.generate(p);
        assertTrue(nav.contains("xml:lang=\"en\""));
    }

    @Test
    public void generate_shouldHaveOrderedList() {
        BookProject p = new BookProject();
        p.getChapters().add(new Chapter("ch1", "Cap 1", 1));
        String nav = gen.generate(p);
        assertTrue(nav.contains("<ol>"));
        assertTrue(nav.contains("<li>"));
    }

    @Test
    public void generate_shouldContainPageListWhenBlocksHaveSourcePage() {
        BookProject p = new BookProject();
        Chapter ch = new Chapter("ch1", "Cap", 1);
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Texto", 7, 0));
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Más", 8, 1));
        p.getChapters().add(ch);
        String nav = gen.generate(p);
        assertTrue("Debe tener nav page-list", nav.contains("epub:type=\"page-list\""));
        assertTrue("Debe enlazar página 7", nav.contains("ch1.xhtml#page-7"));
        assertTrue("Debe enlazar página 8", nav.contains("ch1.xhtml#page-8"));
    }

    @Test
    public void generate_shouldNotContainPageListWhenNoSourcePage() {
        BookProject p = new BookProject();
        Chapter ch = new Chapter("ch1", "Cap", 1);
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Texto sin página", 0, 0));
        p.getChapters().add(ch);
        String nav = gen.generate(p);
        assertFalse("Sin sourcePage no debe aparecer page-list", nav.contains("page-list"));
    }

    @Test
    public void generate_pageListShouldUseFirstOccurrencePerPage() {
        BookProject p = new BookProject();
        Chapter ch1 = new Chapter("ch1", "Cap 1", 1);
        Chapter ch2 = new Chapter("ch2", "Cap 2", 2);
        ch1.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "A", 10, 0));
        ch2.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "B", 10, 1)); // misma página, segunda aparición
        p.getChapters().add(ch1);
        p.getChapters().add(ch2);
        String nav = gen.generate(p);
        // La página 10 debe apuntar a ch1 (primera ocurrencia)
        assertTrue(nav.contains("ch1.xhtml#page-10"));
        assertFalse(nav.contains("ch2.xhtml#page-10"));
    }
}
