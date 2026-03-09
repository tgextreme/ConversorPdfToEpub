package tomas.gonzalez.ConversorPdfToEpub.infrastructure.epub;

import org.junit.Test;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import static org.junit.Assert.*;

public class PackageDocumentGeneratorTest {

    private final PackageDocumentGenerator gen = new PackageDocumentGenerator();

    private BookProject makeProject(String title, String author) {
        BookProject p = new BookProject();
        BookMetadata m = new BookMetadata();
        m.setTitle(title);
        m.setAuthor(author);
        p.setMetadata(m);
        return p;
    }

    @Test
    public void generate_shouldContainTitleAndAuthor() {
        BookProject p = makeProject("El Gran Libro", "Juan Pérez");
        String opf = gen.generate(p);
        assertTrue(opf.contains("<dc:title>El Gran Libro</dc:title>"));
        assertTrue(opf.contains("<dc:creator>Juan Pérez</dc:creator>"));
    }

    @Test
    public void generate_shouldContainChapterIdsInManifestAndSpine() {
        BookProject p = makeProject("Título", "Autor");
        p.getChapters().add(new Chapter("capitulo-1", "Cap 1", 1));
        p.getChapters().add(new Chapter("capitulo-2", "Cap 2", 2));
        String opf = gen.generate(p);
        assertTrue(opf.contains("id=\"capitulo-1\""));
        assertTrue(opf.contains("id=\"capitulo-2\""));
        assertTrue(opf.contains("idref=\"capitulo-1\""));
        assertTrue(opf.contains("idref=\"capitulo-2\""));
    }

    @Test
    public void generate_shouldEscapeXmlCharsInMetadata() {
        BookProject p = makeProject("Tom & Jerry", "A < B");
        String opf = gen.generate(p);
        assertTrue(opf.contains("Tom &amp; Jerry"));
        assertTrue(opf.contains("A &lt; B"));
    }

    @Test
    public void generate_shouldNotIncludePublisherWhenBlank() {
        BookProject p = makeProject("Título", "Autor");
        // publisher is "" by default
        String opf = gen.generate(p);
        assertFalse(opf.contains("<dc:publisher>"));
    }

    @Test
    public void generate_shouldIncludePublisherWhenSet() {
        BookProject p = makeProject("Título", "Autor");
        p.getMetadata().setPublisher("Editorial X");
        String opf = gen.generate(p);
        assertTrue(opf.contains("<dc:publisher>Editorial X</dc:publisher>"));
    }

    @Test
    public void generate_shouldContainLanguageFromMetadata() {
        BookProject p = makeProject("Title", "Author");
        p.getMetadata().setLanguage("en");
        String opf = gen.generate(p);
        assertTrue(opf.contains("<dc:language>en</dc:language>"));
    }

    @Test
    public void generate_shouldContainOPF3PackageDeclaration() {
        BookProject p = makeProject("Título", "Autor");
        String opf = gen.generate(p);
        assertTrue(opf.contains("version=\"3.0\""));
        assertTrue(opf.contains("http://www.idpf.org/2007/opf"));
    }
}
