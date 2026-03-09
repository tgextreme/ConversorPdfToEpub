package tomas.gonzalez.ConversorPdfToEpub.infrastructure.epub;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.BookProject;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.Chapter;

import java.io.File;
import java.util.List;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Orquesta la generación de todos los ficheros del EPUB y los empaqueta.
 */
public class EpubBuilder {

    private final XhtmlChapterGenerator xhtmlGen = new XhtmlChapterGenerator();
    private final NavigationDocumentGenerator navGen = new NavigationDocumentGenerator();
    private final PackageDocumentGenerator opfGen = new PackageDocumentGenerator();
    private final EpubZipPackager packer = new EpubZipPackager();

    /** Compatibilidad hacia atrás: incluye siempre imágenes de página. */
    public void build(BookProject project, File outputFile, Consumer<String> log) throws IOException {
        build(project, outputFile, true, log);
    }

    /**
     * Construye el EPUB.
     *
     * @param includeImages si es {@code false}, las imágenes de página extraídas del PDF se omiten del EPUB.
     */
    public void build(BookProject project, File outputFile, boolean includeImages, Consumer<String> log) throws IOException {
        log(log, "Construyendo EPUB para \"" + project.getMetadata().getTitle() + "\"...");

        // Usamos LinkedHashMap para mantener el orden (mimetype va aparte, siempre primero)
        Map<String, byte[]> entries = new LinkedHashMap<>();

        // mimetype (el empaquetador lo escribe primero y sin comprimir)
        entries.put("mimetype", new byte[0]); // placeholder — EpubZipPackager ignora este value

        // META-INF/container.xml
        entries.put("META-INF/container.xml", containerXml().getBytes(StandardCharsets.UTF_8));
        log(log, "  container.xml generado");

        // OEBPS/content.opf
        entries.put("OEBPS/content.opf", opfGen.generate(project, includeImages).getBytes(StandardCharsets.UTF_8));
        log(log, "  content.opf generado");

        // OEBPS/nav.xhtml
        entries.put("OEBPS/nav.xhtml", navGen.generate(project).getBytes(StandardCharsets.UTF_8));
        log(log, "  nav.xhtml generado");

        // OEBPS/styles/book.css
        entries.put("OEBPS/styles/book.css", css().getBytes(StandardCharsets.UTF_8));
        log(log, "  book.css generado");

        // OEBPS/text/<id>.xhtml por capítulo
        for (Chapter chapter : project.getChapters()) {
            String xhtml = xhtmlGen.generate(chapter, includeImages);
            entries.put("OEBPS/text/" + chapter.getId() + ".xhtml", xhtml.getBytes(StandardCharsets.UTF_8));
            log(log, "  " + chapter.getId() + ".xhtml (" + chapter.getBlocks().size() + " bloques)");
        }

        // OEBPS/images/ — portada e imágenes embebidas de páginas
        if (project.getCoverImageBytes() != null) {
            entries.put("OEBPS/images/cover.jpg", project.getCoverImageBytes());
            log(log, "  cover.jpg generada");
        }
        if (includeImages) {
            java.util.Map<Integer, List<byte[]>> pageImages = project.getPageImages();
            if (pageImages != null && !pageImages.isEmpty()) {
                int imgCount = 0;
                for (java.util.Map.Entry<Integer, List<byte[]>> e : pageImages.entrySet()) {
                    int page = e.getKey();
                    for (int i = 0; i < e.getValue().size(); i++) {
                        entries.put("OEBPS/images/p" + page + "_i" + i + ".jpg", e.getValue().get(i));
                        imgCount++;
                    }
                }
                if (imgCount > 0) log(log, "  " + imgCount + " imagen(es) de página incluida(s)");
            }
        }

        packer.pack(outputFile, entries);
        log(log, "EPUB empaquetado: " + outputFile.getName()
                + " (" + (outputFile.length() / 1024) + " KB)");
    }

    // ── Plantillas estáticas ─────────────────────────────────────────────────

    private String containerXml() {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                  <rootfiles>
                    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
                  </rootfiles>
                </container>
                """;
    }

    private String css() {
        return """
                body {
                    font-family: Georgia, 'Times New Roman', serif;
                    font-size: 1em;
                    line-height: 1.7;
                    margin: 2em auto;
                    max-width: 45em;
                    color: #1a1a1a;
                    background-color: #fefefe;
                }

                h1, h2, h3 {
                    font-family: 'Helvetica Neue', Arial, sans-serif;
                    color: #2c3e50;
                    margin-top: 1.8em;
                    margin-bottom: 0.5em;
                    page-break-after: avoid;
                }

                h1 { font-size: 1.8em; border-bottom: 2px solid #2c3e50; padding-bottom: 0.3em; }
                h2 { font-size: 1.35em; }
                h3 { font-size: 1.1em; }

                p {
                    margin: 0.9em 0;
                    text-indent: 1.5em;
                    text-align: justify;
                }

                p:first-of-type { text-indent: 0; }

                blockquote {
                    margin: 1.2em 2.5em;
                    padding: 0.5em 1em;
                    border-left: 3px solid #aaa;
                    font-style: italic;
                    color: #555;
                }

                ul, ol { margin: 0.8em 0 0.8em 2em; }
                li { margin: 0.4em 0; }

                aside[epub|type~='footnote'] {
                    font-size: 0.85em;
                    color: #666;
                    border-top: 1px solid #ccc;
                    margin-top: 1.5em;
                    padding-top: 0.5em;
                }

                table {
                    width: 100%;
                    border-collapse: collapse;
                    margin: 1em 0;
                    font-size: 0.9em;
                }

                td, th {
                    border: 1px solid #ccc;
                    padding: 0.4em 0.8em;
                    text-align: left;
                    vertical-align: top;
                }

                tr:nth-child(even) td { background-color: #f8f8f8; }

                figure {
                    margin: 1em 0;
                    text-align: center;
                }

                figure img {
                    max-width: 100%;
                    height: auto;
                }
                """;
    }

    private void log(Consumer<String> log, String message) {
        if (log != null) log.accept(message);
    }
}
