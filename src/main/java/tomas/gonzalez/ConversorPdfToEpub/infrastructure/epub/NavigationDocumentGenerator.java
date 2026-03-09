package tomas.gonzalez.ConversorPdfToEpub.infrastructure.epub;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.BookProject;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.Chapter;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.ContentBlock;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Genera el documento de navegación nav.xhtml (TOC del EPUB 3).
 * Incluye la TOC principal y, cuando hay información de página de origen,
 * un {@code <nav epub:type="page-list">} con los saltos de página del documento.
 */
public class NavigationDocumentGenerator {

    public String generate(BookProject project) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<!DOCTYPE html>\n");
        sb.append("<html xmlns=\"http://www.w3.org/1999/xhtml\"\n");
        sb.append("      xmlns:epub=\"http://www.idpf.org/2007/ops\"\n");
        sb.append("      xml:lang=\"").append(project.getMetadata().getLanguage()).append("\">\n");
        sb.append("<head>\n");
        sb.append("  <meta charset=\"UTF-8\"/>\n");
        sb.append("  <title>Tabla de contenidos</title>\n");
        sb.append("  <link rel=\"stylesheet\" type=\"text/css\" href=\"styles/book.css\"/>\n");
        sb.append("</head>\n");
        sb.append("<body>\n");

        // ── TOC principal ─────────────────────────────────────────────────────
        sb.append("  <nav epub:type=\"toc\" id=\"toc\">\n");
        sb.append("    <h1>Tabla de contenidos</h1>\n");
        sb.append("    <ol>\n");
        for (Chapter chapter : project.getChapters()) {
            sb.append("      <li>\n");
            sb.append("        <a href=\"text/").append(chapter.getId()).append(".xhtml\">")
              .append(escXml(chapter.getTitle())).append("</a>\n");
            sb.append("      </li>\n");
        }
        sb.append("    </ol>\n");
        sb.append("  </nav>\n");

        // ── Page list (solo si hay información de página de origen) ──────────
        // Recogemos (número de página → id del capítulo) en orden de primera aparición.
        Map<Integer, String> pageToChapter = new LinkedHashMap<>();
        for (Chapter chapter : project.getChapters()) {
            for (ContentBlock block : chapter.getBlocks()) {
                int page = block.getSourcePage();
                if (page > 0) pageToChapter.putIfAbsent(page, chapter.getId());
            }
        }

        if (!pageToChapter.isEmpty()) {
            sb.append("  <nav epub:type=\"page-list\" id=\"page-list\" hidden=\"\">\n");
            sb.append("    <h2>Lista de páginas</h2>\n");
            sb.append("    <ol>\n");
            for (Map.Entry<Integer, String> e : pageToChapter.entrySet()) {
                int page = e.getKey();
                String chId = e.getValue();
                sb.append("      <li><a href=\"text/").append(chId).append(".xhtml#page-")
                  .append(page).append("\">")
                  .append(page).append("</a></li>\n");
            }
            sb.append("    </ol>\n");
            sb.append("  </nav>\n");
        }

        sb.append("</body>\n");
        sb.append("</html>\n");
        return sb.toString();
    }

    private String escXml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
