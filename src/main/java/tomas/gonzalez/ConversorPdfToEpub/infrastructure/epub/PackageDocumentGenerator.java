package tomas.gonzalez.ConversorPdfToEpub.infrastructure.epub;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.BookProject;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.Chapter;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Genera el fichero de paquete content.opf (OPF 3.0).
 */
public class PackageDocumentGenerator {

    /** Compatibilidad hacia atrás: incluye siempre imágenes de página. */
    public String generate(BookProject project) {
        return generate(project, true);
    }

    /**
     * Genera el content.opf del EPUB.
     *
     * @param includePageImages si es {@code false}, las imágenes de página se omiten del manifest.
     */
    public String generate(BookProject project, boolean includePageImages) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<package xmlns=\"http://www.idpf.org/2007/opf\"\n");
        sb.append("         version=\"3.0\"\n");
        sb.append("         unique-identifier=\"uid\"\n");
        sb.append("         xml:lang=\"").append(project.getMetadata().getLanguage()).append("\">\n\n");

        // ── Metadata ───────────────────────────────────────────────
        sb.append("  <metadata xmlns:dc=\"http://purl.org/dc/elements/1.1/\">\n");
        sb.append("    <dc:title>").append(escXml(project.getMetadata().getTitle())).append("</dc:title>\n");
        sb.append("    <dc:creator>").append(escXml(project.getMetadata().getAuthor())).append("</dc:creator>\n");
        sb.append("    <dc:language>").append(escXml(project.getMetadata().getLanguage())).append("</dc:language>\n");
        sb.append("    <dc:identifier id=\"uid\">").append(escXml(project.getMetadata().getIdentifier())).append("</dc:identifier>\n");

        if (!project.getMetadata().getPublisher().isBlank()) {
            sb.append("    <dc:publisher>").append(escXml(project.getMetadata().getPublisher())).append("</dc:publisher>\n");
        }
        if (!project.getMetadata().getSubject().isBlank()) {
            sb.append("    <dc:subject>").append(escXml(project.getMetadata().getSubject())).append("</dc:subject>\n");
        }
        if (!project.getMetadata().getDescription().isBlank()) {
            sb.append("    <dc:description>").append(escXml(project.getMetadata().getDescription())).append("</dc:description>\n");
        }
        sb.append("    <meta property=\"dcterms:modified\">").append(Instant.now().toString()).append("</meta>\n");
        if (project.getCoverImageBytes() != null) {
            sb.append("    <meta name=\"cover\" content=\"cover-image\"/>\n");
        }
        sb.append("  </metadata>\n\n");

        // ── Manifest ───────────────────────────────────────────────
        sb.append("  <manifest>\n");
        sb.append("    <item id=\"nav\" href=\"nav.xhtml\" media-type=\"application/xhtml+xml\" properties=\"nav\"/>\n");
        sb.append("    <item id=\"css\" href=\"styles/book.css\" media-type=\"text/css\"/>\n");

        for (Chapter chapter : project.getChapters()) {
            sb.append("    <item id=\"").append(chapter.getId())
              .append("\" href=\"text/").append(chapter.getId())
              .append(".xhtml\" media-type=\"application/xhtml+xml\"/>\n");
        }

        // Portada
        if (project.getCoverImageBytes() != null) {
            sb.append("    <item id=\"cover-image\" href=\"images/cover.jpg\"")
              .append(" media-type=\"image/jpeg\" properties=\"cover-image\"/>\n");
        }

        // Imágenes embebidas por página
        Map<Integer, List<byte[]>> pageImages = project.getPageImages();
        if (includePageImages && pageImages != null) {
            for (Map.Entry<Integer, List<byte[]>> e : pageImages.entrySet()) {
                int page = e.getKey();
                for (int i = 0; i < e.getValue().size(); i++) {
                    sb.append("    <item id=\"img-p").append(page).append("-i").append(i)
                      .append("\" href=\"images/p").append(page).append("_i").append(i)
                      .append(".jpg\" media-type=\"image/jpeg\"/>\n");
                }
            }
        }

        sb.append("  </manifest>\n\n");

        // ── Spine ──────────────────────────────────────────────────
        sb.append("  <spine>\n");
        for (Chapter chapter : project.getChapters()) {
            sb.append("    <itemref idref=\"").append(chapter.getId()).append("\"/>\n");
        }
        sb.append("  </spine>\n\n");

        sb.append("</package>\n");
        return sb.toString();
    }

    private String escXml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
