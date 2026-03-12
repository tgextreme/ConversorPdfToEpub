package tomas.gonzalez.ConversorPdfToEpub.infrastructure.epub;

import org.junit.Test;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import static org.junit.Assert.*;

public class XhtmlChapterGeneratorTest {

    private final XhtmlChapterGenerator gen = new XhtmlChapterGenerator();

    @Test
    public void generate_shouldContainChapterTitle() {
        Chapter ch = new Chapter("ch1", "Mi Capítulo", 1);
        String xhtml = gen.generate(ch);
        assertTrue(xhtml.contains("Mi Capítulo"));
        assertTrue(xhtml.startsWith("<?xml"));
    }

    @Test
    public void generate_shouldEscapeXmlSpecialCharsInTitle() {
        Chapter ch = new Chapter("ch1", "Tom & Jerry <Cool>", 1);
        String xhtml = gen.generate(ch);
        assertTrue(xhtml.contains("Tom &amp; Jerry &lt;Cool&gt;"));
        assertFalse(xhtml.contains("Tom & Jerry <Cool>"));
    }

    @Test
    public void generate_shouldRenderParagraphAsPTag() {
        Chapter ch = new Chapter("ch1", "Cap", 1);
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Texto del párrafo", 1, 0));
        String xhtml = gen.generate(ch);
        assertTrue(xhtml.contains("<p>Texto del párrafo</p>"));
    }

    @Test
    public void generate_shouldPreserveInlineFormattingInParagraph() {
        Chapter ch = new Chapter("ch1", "Cap", 1);
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH,
                "Texto <strong>importante</strong> y <a href=\"https://x.com\">enlace</a>", 1, 0));
        String xhtml = gen.generate(ch);
        assertTrue(xhtml.contains("<p>Texto <strong>importante</strong> y <a href=\"https://x.com\">enlace</a></p>"));
    }

    @Test
    public void generate_shouldRenderHeadings() {
        Chapter ch = new Chapter("ch1", "Cap", 1);
        ch.addBlock(new ContentBlock(ContentBlockType.HEADING_1, "H1 texto", 1, 0));
        ch.addBlock(new ContentBlock(ContentBlockType.HEADING_2, "H2 texto", 1, 1));
        ch.addBlock(new ContentBlock(ContentBlockType.HEADING_3, "H3 texto", 1, 2));
        String xhtml = gen.generate(ch);
        assertTrue(xhtml.contains("<h1>H1 texto</h1>"));
        assertTrue(xhtml.contains("<h2>H2 texto</h2>"));
        assertTrue(xhtml.contains("<h3>H3 texto</h3>"));
    }

    @Test
    public void generate_shouldRenderQuoteAsBlockquote() {
        Chapter ch = new Chapter("ch1", "Cap", 1);
        ch.addBlock(new ContentBlock(ContentBlockType.QUOTE, "Una cita importante", 1, 0));
        String xhtml = gen.generate(ch);
        assertTrue(xhtml.contains("<blockquote>"));
        assertTrue(xhtml.contains("Una cita importante"));
    }

    @Test
    public void generate_shouldRenderListAsUlWithItems() {
        Chapter ch = new Chapter("ch1", "Cap", 1);
        ch.addBlock(new ContentBlock(ContentBlockType.LIST, "Item A\nItem B", 1, 0));
        String xhtml = gen.generate(ch);
        assertTrue(xhtml.contains("<ul>"));
        assertTrue(xhtml.contains("<li>Item A</li>"));
        assertTrue(xhtml.contains("<li>Item B</li>"));
    }

    @Test
    public void generate_shouldRenderFootnoteAsAside() {
        Chapter ch = new Chapter("ch1", "Cap", 1);
        ch.addBlock(new ContentBlock(ContentBlockType.FOOTNOTE, "Nota al pie 1", 1, 0));
        String xhtml = gen.generate(ch);
        assertTrue(xhtml.contains("<aside"));
        assertTrue(xhtml.contains("Nota al pie 1"));
    }

    @Test
    public void generate_shouldEscapeXmlCharsInBlockText() {
        Chapter ch = new Chapter("ch1", "Cap", 1);
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "A & B < C > D \"E\"", 1, 0));
        String xhtml = gen.generate(ch);
        assertTrue(xhtml.contains("A &amp; B &lt; C &gt; D \"E\""));
    }

    @Test
    public void generate_shouldContainEpubSectionElement() {
        Chapter ch = new Chapter("ch1", "Cap", 1);
        String xhtml = gen.generate(ch);
        assertTrue(xhtml.contains("epub:type=\"chapter\""));
    }

    @Test
    public void generate_shouldInsertPagebreakSpanOnPageChange() {
        Chapter ch = new Chapter("ch1", "Cap", 1);
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Texto página 3", 3, 0));
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Texto página 4", 4, 1));
        String xhtml = gen.generate(ch);
        assertTrue("Debe contener pagebreak para página 3",
                xhtml.contains("epub:type=\"pagebreak\" id=\"page-3\" title=\"3\""));
        assertTrue("Debe contener pagebreak para página 4",
                xhtml.contains("epub:type=\"pagebreak\" id=\"page-4\" title=\"4\""));
    }

    @Test
    public void generate_shouldNotInsertDuplicatePagebreakForSamePage() {
        Chapter ch = new Chapter("ch1", "Cap", 1);
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Línea A", 5, 0));
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Línea B", 5, 1));
        String xhtml = gen.generate(ch);
        // Solo debe aparecer una vez el pagebreak para la página 5
        int count = 0;
        int idx = 0;
        while ((idx = xhtml.indexOf("id=\"page-5\"", idx)) != -1) { count++; idx++; }
        assertEquals(1, count);
    }

    @Test
    public void generate_shouldNotInsertPagebreakForSourcePageZero() {
        Chapter ch = new Chapter("ch1", "Cap", 1);
        ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, "Sin página", 0, 0));
        String xhtml = gen.generate(ch);
        assertFalse(xhtml.contains("pagebreak"));
    }
}
