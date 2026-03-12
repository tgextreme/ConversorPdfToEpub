package tomas.gonzalez.ConversorPdfToEpub.infrastructure.epub;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.Chapter;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.ContentBlock;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.ContentBlockType;

/**
 * Genera el documento XHTML para un capítulo del libro.
 */
public class XhtmlChapterGenerator {

    private static final Safelist INLINE_SAFE = Safelist.none()
            .addTags("strong", "em", "b", "i", "u", "code", "sub", "sup", "br", "a", "span")
            .addAttributes("a", "href", "title")
            .addProtocols("a", "href", "http", "https", "mailto", "#");

    /** Compatibilidad hacia atrás: incluye siempre imágenes. */
    public String generate(Chapter chapter) {
        return generate(chapter, true);
    }

    /**
     * Genera el XHTML del capítulo.
     *
     * @param includeImages si es {@code false}, los bloques de tipo {@code IMAGE} se omiten del XHTML.
     */
    public String generate(Chapter chapter, boolean includeImages) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<!DOCTYPE html>\n");
        sb.append("<html xmlns=\"http://www.w3.org/1999/xhtml\"\n");
        sb.append("      xmlns:epub=\"http://www.idpf.org/2007/ops\"\n");
        sb.append("      xml:lang=\"es\">\n");
        sb.append("<head>\n");
        sb.append("  <meta charset=\"UTF-8\"/>\n");
        sb.append("  <title>").append(escXml(chapter.getTitle())).append("</title>\n");
        sb.append("  <link rel=\"stylesheet\" type=\"text/css\" href=\"../styles/book.css\"/>\n");
        sb.append("</head>\n");
        sb.append("<body>\n");
        sb.append("<section epub:type=\"chapter\">\n");
        sb.append("  <h1>").append(escXml(chapter.getTitle())).append("</h1>\n");

        int currentPage = 0;
        for (ContentBlock block : chapter.getBlocks()) {
            int page = block.getSourcePage();
            if (page > 0 && page != currentPage) {
                sb.append("  <span epub:type=\"pagebreak\" id=\"page-").append(page)
                  .append("\" title=\"").append(page).append("\"/>\n");
                currentPage = page;
            }
            if (!includeImages && block.getType() == ContentBlockType.IMAGE) continue;
            appendBlock(sb, block);
        }

        sb.append("</section>\n");
        sb.append("</body>\n");
        sb.append("</html>\n");
        return sb.toString();
    }

    private void appendBlock(StringBuilder sb, ContentBlock block) {
        String raw = block.getText();
        String text = renderInline(raw);
        switch (block.getType()) {
            case HEADING_1 -> sb.append("  <h1>").append(text).append("</h1>\n");
            case HEADING_2 -> sb.append("  <h2>").append(text).append("</h2>\n");
            case HEADING_3 -> sb.append("  <h3>").append(text).append("</h3>\n");
            case PARAGRAPH -> sb.append("  <p>").append(text).append("</p>\n");
            case QUOTE -> sb.append("  <blockquote><p>").append(text).append("</p></blockquote>\n");
            case LIST -> {
                sb.append("  <ul>\n");
                for (String item : (raw == null ? "" : raw).split("[\\n;]")) {
                    String trimmed = item.trim();
                    if (!trimmed.isBlank()) {
                        sb.append("    <li>").append(renderInline(trimmed)).append("</li>\n");
                    }
                }
                sb.append("  </ul>\n");
            }
            case FOOTNOTE -> sb.append("  <aside epub:type=\"footnote\"><p>").append(text).append("</p></aside>\n");
            case TABLE -> {
                sb.append("  <table>\n");
                // block.getText() preserves newlines (stored raw); escXml doesn't modify \n or spaces
                for (String row : (raw == null ? "" : raw).split("\n")) {
                    if (row.trim().isBlank()) continue;
                    sb.append("    <tr>\n");
                    for (String cell : row.split("[ \\t]{3,}|\t")) {
                        String c = cell.trim();
                        if (!c.isBlank()) sb.append("      <td>").append(renderInline(c)).append("</td>\n");
                    }
                    sb.append("    </tr>\n");
                }
                sb.append("  </table>\n");
            }
            case IMAGE -> sb.append("  <figure><img src=\"../images/").append(escXml(raw))
                    .append("\" alt=\"Imagen\"/></figure>\n");
            default -> {
                if (!text.isBlank()) sb.append("  <p>").append(text).append("</p>\n");
            }
        }
    }

    private String renderInline(String text) {
        if (text == null || text.isBlank()) return "";
        Document.OutputSettings out = new Document.OutputSettings();
        out.prettyPrint(false);
        return Jsoup.clean(text, "", INLINE_SAFE, out).strip();
    }

    private String escXml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;");
    }
}
