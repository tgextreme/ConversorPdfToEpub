package tomas.gonzalez.ConversorPdfToEpub.infrastructure.importer;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.jsoup.safety.Safelist;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Importador de ficheros HTML y HTM.
 *
 * <p>Estrategia de parseo:
 * <ul>
 *   <li>Cada elemento {@code <h1>} del cuerpo abre un nuevo capítulo.</li>
 *   <li>Si el documento no contiene {@code <h1>}, se usa {@code <h2>}; si tampoco
 *       hay {@code <h2>}, todo el contenido se agrupa en un único capítulo.</li>
 *   <li>{@code <h2>} y {@code <h3>} se tratan como bloques HEADING_2/3 dentro del
 *       capítulo activo, no como divisores de capítulo.</li>
 *   <li>Los elementos {@code <p>}, {@code <blockquote>}, {@code <ul>}, {@code <ol>},
 *       {@code <table>} y {@code <figure>} se mapean a sus tipos de bloque correspondientes.</li>
 * </ul>
 * </p>
 */
public class HtmlImporter implements DocumentImporter {

    private static final Set<String> SUPPORTED = Set.of("html", "htm", "xhtml");
    private static final Safelist INLINE_SAFE = Safelist.none()
            .addTags("strong", "em", "b", "i", "u", "code", "sub", "sup", "br", "a", "span")
            .addAttributes("a", "href", "title")
            .addProtocols("a", "href", "http", "https", "mailto", "#");

    @Override
    public boolean supports(String extension) {
        return SUPPORTED.contains(extension.toLowerCase());
    }

    @Override
    public BookProject importDocument(File file, Consumer<String> log) throws IOException {
        log(log, "Parseando HTML: " + file.getName());
        Document doc = Jsoup.parse(file, StandardCharsets.UTF_8.name());

        BookProject project = new BookProject();
        ImporterUtils.applyFilenameMetadata(project, file);

        // Metadatos del <head>
        String docTitle = doc.title();
        if (docTitle != null && !docTitle.isBlank()) {
            project.getMetadata().setTitle(docTitle.strip());
        }
        Elements metaAuthor = doc.select("meta[name=author]");
        if (!metaAuthor.isEmpty()) {
            String author = metaAuthor.first().attr("content");
            if (!author.isBlank()) project.getMetadata().setAuthor(author.strip());
        }
        Elements metaLang = doc.select("html[lang]");
        if (!metaLang.isEmpty()) {
            String lang = metaLang.first().attr("lang");
            if (!lang.isBlank()) project.getMetadata().setLanguage(lang.substring(0, Math.min(lang.length(), 5)));
        }

        Element body = doc.body();
        if (body == null) {
            throw new IOException("El archivo HTML no tiene cuerpo (<body>): " + file.getName());
        }

        // Determinar nivel de encabezado que actúa como separador de capítulo
        int chapterHeadingLevel = detectChapterHeadingLevel(body);
        log(log, "  Nivel de cabecera de capítulo detectado: h" + chapterHeadingLevel);

        List<Chapter> chapters = parseBody(body, chapterHeadingLevel);
        chapters = ImporterUtils.removeEmptyChapters(chapters);

        if (chapters.isEmpty()) {
            // Fallback: todo el texto como bloque único
            String text = body.text().strip();
            if (!text.isBlank()) {
                Chapter ch = new Chapter(ImporterUtils.chapterId(1),
                        project.getMetadata().getTitle(), 0);
                ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, text, 0, 0));
                chapters.add(ch);
            }
        }

        project.setChapters(chapters);
        project.setTotalPages(chapters.size());
        log(log, "  HTML importado: " + chapters.size() + " capítulo(s).");
        return project;
    }

    // ── Parseo del cuerpo ────────────────────────────────────────────────────

    private int detectChapterHeadingLevel(Element body) {
        if (!body.select("h1").isEmpty()) return 1;
        if (!body.select("h2").isEmpty()) return 2;
        if (!body.select("h3").isEmpty()) return 3;
        return 1; // never splits even if no headings
    }

    private List<Chapter> parseBody(Element body, int chapterLevel) {
        List<Chapter> chapters = new ArrayList<>();
        int chapterIndex = 0;
        int blockOrder = 0;

        for (Element el : body.children()) {
            blockOrder = processElement(el, chapters, chapterLevel, chapterIndex, blockOrder);
            if (chapters.size() > chapterIndex) chapterIndex = chapters.size() - 1;
        }

        return chapters;
    }

    /**
     * Procesa un elemento del body y lo añade al capítulo actual o inicia uno nuevo.
     * Retorna el siguiente valor de blockOrder.
     */
    private int processElement(Element el, List<Chapter> chapters,
                               int chapterLevel, int chIdx, int blockOrder) {
        String tag = el.tagName().toLowerCase();

        // ── Encabezado que abre capítulo ──────────────────────────────────────
        int elLevel = headingLevel(tag);
        if (elLevel > 0 && elLevel == chapterLevel) {
            String title = el.text().strip();
            if (title.isBlank()) title = "Capítulo";
            int newIdx = chapters.size() + 1;
            chapters.add(new Chapter(ImporterUtils.chapterId(newIdx), title, 0));
            return 0; // reiniciar orden de bloque dentro del capítulo nuevo
        }

        // ── Encabezado no-capítulo (h2, h3, etc.) ────────────────────────────
        if (elLevel > 0) {
            String text = inline(el);
            ImporterUtils.addBlock(chapters, ImporterUtils.headingType(elLevel), text, blockOrder);
            return blockOrder + 1;
        }

        // ── Elementos estructurales ───────────────────────────────────────────
        switch (tag) {
            case "p" -> {
                String text = inline(el);
                if (!text.isBlank()) {
                    ImporterUtils.addBlock(chapters, ContentBlockType.PARAGRAPH, text, blockOrder);
                    return blockOrder + 1;
                }
            }
            case "blockquote" -> {
                String text = inline(el);
                if (!text.isBlank()) {
                    ImporterUtils.addBlock(chapters, ContentBlockType.QUOTE, text, blockOrder);
                    return blockOrder + 1;
                }
            }
            case "ul", "ol" -> {
                String items = extractListItems(el);
                if (!items.isBlank()) {
                    ImporterUtils.addBlock(chapters, ContentBlockType.LIST, items, blockOrder);
                    return blockOrder + 1;
                }
            }
            case "table" -> {
                String table = extractTableText(el);
                if (!table.isBlank()) {
                    ImporterUtils.addBlock(chapters, ContentBlockType.TABLE, table, blockOrder);
                    return blockOrder + 1;
                }
            }
            case "figure", "img" -> {
                String src = el.tagName().equals("img")
                        ? el.attr("src")
                        : el.select("img").attr("src");
                String alt = el.tagName().equals("img")
                        ? el.attr("alt")
                        : el.select("img").attr("alt");
                String ref = src.isBlank() ? alt : src;
                if (!ref.isBlank()) {
                    ImporterUtils.addBlock(chapters, ContentBlockType.IMAGE, ref, blockOrder);
                    return blockOrder + 1;
                }
            }
            case "pre", "code" -> {
                String text = inline(el);
                if (!text.isBlank()) {
                    ImporterUtils.addBlock(chapters, ContentBlockType.PARAGRAPH, text, blockOrder);
                    return blockOrder + 1;
                }
            }
            case "section", "article", "div", "main", "aside", "header", "footer", "nav" -> {
                // Recurse into container elements
                for (Element child : el.children()) {
                    blockOrder = processElement(child, chapters, chapterLevel, chapters.size() - 1, blockOrder);
                }
            }
            default -> {
                // Skip script, style, meta, head, etc.
                if (!isSkippable(tag)) {
                    String text = el.text().strip();
                    if (!text.isBlank()) {
                        ImporterUtils.addBlock(chapters, ContentBlockType.PARAGRAPH, text, blockOrder);
                        return blockOrder + 1;
                    }
                }
            }
        }
        return blockOrder;
    }

    private int headingLevel(String tag) {
        return switch (tag) {
            case "h1" -> 1;
            case "h2" -> 2;
            case "h3" -> 3;
            case "h4" -> 4;
            case "h5" -> 5;
            case "h6" -> 6;
            default -> 0;
        };
    }

    private boolean isSkippable(String tag) {
        return switch (tag) {
            case "script", "style", "meta", "link", "head", "noscript", "iframe" -> true;
            default -> false;
        };
    }

    private String extractListItems(Element list) {
        StringBuilder sb = new StringBuilder();
        for (Element li : list.select("li")) {
            String text = inline(li);
            if (!text.isBlank()) sb.append(text).append("\n");
        }
        return sb.toString().strip();
    }

    private String extractTableText(Element table) {
        StringBuilder sb = new StringBuilder();
        for (Element row : table.select("tr")) {
            StringBuilder rowSb = new StringBuilder();
            for (Element cell : row.select("td, th")) {
                String text = inline(cell);
                if (!text.isBlank()) {
                    if (rowSb.length() > 0) rowSb.append("   ");
                    rowSb.append(text);
                }
            }
            if (rowSb.length() > 0) sb.append(rowSb).append("\n");
        }
        return sb.toString().strip();
    }

    private String inline(Element el) {
        if (el == null) return "";
        return Jsoup.clean(el.html(), INLINE_SAFE).strip();
    }

    private void log(Consumer<String> log, String msg) {
        if (log != null) log.accept(msg);
    }
}
