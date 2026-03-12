package tomas.gonzalez.ConversorPdfToEpub.infrastructure.importer;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Importador de ficheros Markdown (.md, .markdown).
 *
 * <p>Soporta un subconjunto de CommonMark suficiente para libros y apuntes:
 * <ul>
 *   <li><b>Encabezados ATX</b>: {@code # H1}, {@code ## H2}, {@code ### H3}.</li>
 *   <li><b>Encabezados Setext</b>: línea seguida de {@code ===} o {@code ---}.</li>
 *   <li><b>Citas</b>: líneas que empiezan con {@code > }.</li>
 *   <li><b>Listas</b>: ítems {@code - }, {@code * }, {@code + } o {@code 1. }.</li>
 *   <li><b>Separadores</b>: {@code ---}, {@code ***}, {@code ___} (≥3 caracteres)
 *       en línea sin otro contenido → PAGE_BREAK.</li>
 *   <li><b>YAML front matter</b>: bloque delimitado por {@code ---} al inicio del
 *       fichero; se extraen {@code title:} y {@code author:}.</li>
 *   <li><b>Párrafos</b>: bloques de texto separados por una o más líneas en blanco.</li>
 * </ul>
 * Los caracteres de formato en línea (negrita, cursiva, código) se eliminan del texto.
 * </p>
 */
public class MarkdownImporter implements DocumentImporter {

    private static final Set<String> SUPPORTED = Set.of("md", "markdown");

    @Override
    public boolean supports(String extension) {
        return SUPPORTED.contains(extension.toLowerCase());
    }

    @Override
    public BookProject importDocument(File file, Consumer<String> log) throws IOException {
        log(log, "Parseando Markdown: " + file.getName());
        String raw = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        String[] lines = raw.split("\\r?\\n", -1);

        BookProject project = new BookProject();
        ImporterUtils.applyFilenameMetadata(project, file);

        int startLine = parseFrontMatter(lines, project);
        List<Chapter> chapters = parseLines(lines, startLine);
        chapters = ImporterUtils.removeEmptyChapters(chapters);

        if (chapters.isEmpty()) {
            Chapter ch = new Chapter(ImporterUtils.chapterId(1),
                    project.getMetadata().getTitle(), 0);
            String text = inlineMarkdownToXhtml(raw).strip();
            if (!text.isBlank()) ch.addBlock(new ContentBlock(ContentBlockType.PARAGRAPH, text, 0, 0));
            chapters.add(ch);
        }

        project.setChapters(chapters);
        project.setTotalPages(chapters.size());
        log(log, "  Markdown importado: " + chapters.size() + " capítulo(s).");
        return project;
    }

    // ── YAML front matter ────────────────────────────────────────────────────

    /**
     * Parsea el bloque YAML al inicio del fichero (si existe) y rellena los metadatos.
     * Devuelve el índice de la primera línea de contenido (después del front matter).
     */
    private int parseFrontMatter(String[] lines, BookProject project) {
        if (lines.length == 0 || !"---".equals(lines[0].strip())) return 0;

        int end = -1;
        for (int i = 1; i < lines.length; i++) {
            if ("---".equals(lines[i].strip()) || "...".equals(lines[i].strip())) {
                end = i;
                break;
            }
        }
        if (end < 0) return 0; // no closing ---

        for (int i = 1; i < end; i++) {
            String line = lines[i];
            if (line.startsWith("title:")) {
                String val = line.substring(6).strip().replaceAll("^[\"']|[\"']$", "");
                if (!val.isBlank()) project.getMetadata().setTitle(val);
            } else if (line.startsWith("author:")) {
                String val = line.substring(7).strip().replaceAll("^[\"']|[\"']$", "");
                if (!val.isBlank()) project.getMetadata().setAuthor(val);
            } else if (line.startsWith("lang:") || line.startsWith("language:")) {
                int colon = line.indexOf(':');
                String val = line.substring(colon + 1).strip().replaceAll("^[\"']|[\"']$", "");
                if (!val.isBlank()) project.getMetadata().setLanguage(val.substring(0, Math.min(val.length(), 5)));
            }
        }
        return end + 1;
    }

    // ── Parseo línea a línea ─────────────────────────────────────────────────

    private List<Chapter> parseLines(String[] lines, int start) {
        List<Chapter> chapters = new ArrayList<>();
        // Determinar nivel de encabezado que abre capítulo
        int chapterLevel = detectChapterLevel(lines, start);

        List<String> paraAccumulator = new ArrayList<>();
        List<String> listAccumulator = new ArrayList<>();
        List<String> quoteAccumulator = new ArrayList<>();
        boolean inList = false;
        boolean inQuote = false;
        int blockOrder = 0;

        for (int i = start; i < lines.length; i++) {
            String line = stripUpTo3LeadingSpaces(lines[i]);

            // Setext heading (next line is === or ---) — peek ahead
            if (i + 1 < lines.length) {
                String next = stripUpTo3LeadingSpaces(lines[i + 1]);
                if (next.matches("=+\\s*") && !line.isBlank()) {
                    blockOrder = flushAll(paraAccumulator, listAccumulator, quoteAccumulator,
                            chapters, blockOrder, inList, inQuote);
                    inList = false; inQuote = false;
                    blockOrder = addHeading(chapters, 1, line.strip(), chapterLevel, blockOrder);
                    i++; // skip the === line
                    continue;
                }
                if (next.matches("-+\\s*") && !line.isBlank()
                        && !line.strip().matches("[-*_]{3,}")) {
                    blockOrder = flushAll(paraAccumulator, listAccumulator, quoteAccumulator,
                            chapters, blockOrder, inList, inQuote);
                    inList = false; inQuote = false;
                    blockOrder = addHeading(chapters, 2, line.strip(), chapterLevel, blockOrder);
                    i++;
                    continue;
                }
            }

            // ATX headings: # ## ###
            if (line.matches("#{1,6}\\s+.*")) {
                blockOrder = flushAll(paraAccumulator, listAccumulator, quoteAccumulator,
                        chapters, blockOrder, inList, inQuote);
                inList = false; inQuote = false;
                int level = 0;
                while (level < line.length() && line.charAt(level) == '#') level++;
                String text = line.substring(level).strip();
                // strip trailing hashes
                text = text.replaceAll("\\s+#+\\s*$", "").strip();
                blockOrder = addHeading(chapters, level, text, chapterLevel, blockOrder);
                continue;
            }

            // Horizontal rule (separator)
            if (line.strip().matches("[-*_]{3,}\\s*") && line.strip().replace("-", "")
                    .replace("*", "").replace("_", "").replace(" ", "").isEmpty()) {
                blockOrder = flushAll(paraAccumulator, listAccumulator, quoteAccumulator,
                        chapters, blockOrder, inList, inQuote);
                inList = false; inQuote = false;
                // Separator is a visual break; treat as a page break if not empty chapters
                if (!chapters.isEmpty()) {
                    ImporterUtils.addBlock(chapters, ContentBlockType.PAGE_BREAK, "---", blockOrder++);
                }
                continue;
            }

            // Blank line — flush accumulators
            if (line.strip().isEmpty()) {
                if (inList) {
                    String joined = String.join("\n", listAccumulator).strip();
                    if (!joined.isBlank()) ImporterUtils.addBlock(chapters, ContentBlockType.LIST, joined, blockOrder++);
                    listAccumulator.clear();
                    inList = false;
                }
                if (inQuote) {
                    String joined = String.join(" ", quoteAccumulator).strip();
                    if (!joined.isBlank()) ImporterUtils.addBlock(chapters, ContentBlockType.QUOTE, joined, blockOrder++);
                    quoteAccumulator.clear();
                    inQuote = false;
                }
                if (!paraAccumulator.isEmpty()) {
                    String joined = String.join(" ", paraAccumulator).strip();
                        if (!joined.isBlank()) ImporterUtils.addBlock(chapters, ContentBlockType.PARAGRAPH,
                            inlineMarkdownToXhtml(joined), blockOrder++);
                    paraAccumulator.clear();
                }
                continue;
            }

            // List item
            if (line.matches("\\s*[-*+]\\s+.*") || line.matches("\\s*\\d+\\.\\s+.*")) {
                if (!inList) {
                    if (!paraAccumulator.isEmpty()) {
                        String joined = String.join(" ", paraAccumulator).strip();
                        ImporterUtils.addBlock(chapters, ContentBlockType.PARAGRAPH,
                            inlineMarkdownToXhtml(joined), blockOrder++);
                        paraAccumulator.clear();
                    }
                    inList = true;
                }
                String item = line.replaceFirst("\\s*[-*+]\\s+|\\s*\\d+\\.\\s+", "").strip();
                listAccumulator.add(inlineMarkdownToXhtml(item));
                continue;
            }

            // Blockquote
            if (line.startsWith("> ") || line.startsWith(">")) {
                if (inList) {
                    String joined = String.join("\n", listAccumulator).strip();
                    ImporterUtils.addBlock(chapters, ContentBlockType.LIST, joined, blockOrder++);
                    listAccumulator.clear(); inList = false;
                }
                inQuote = true;
                String content = line.startsWith("> ") ? line.substring(2) : line.substring(1);
                quoteAccumulator.add(inlineMarkdownToXhtml(content.strip()));
                continue;
            }

            // Code fence (``` or ~~~) — skip block
            if (line.strip().matches("[`~]{3,}.*")) {
                String fence = line.strip().substring(0, 3);
                StringBuilder codeBlock = new StringBuilder();
                i++;
                while (i < lines.length && !lines[i].strip().startsWith(fence)) {
                    codeBlock.append(lines[i]).append("\n");
                    i++;
                }
                String code = codeBlock.toString().strip();
                if (!code.isBlank()) {
                    blockOrder = flushAll(paraAccumulator, listAccumulator, quoteAccumulator,
                            chapters, blockOrder, inList, inQuote);
                    inList = false; inQuote = false;
                    ImporterUtils.addBlock(chapters, ContentBlockType.PARAGRAPH, code, blockOrder++);
                }
                continue;
            }

            // Regular paragraph line
            if (inList) {
                String joined = String.join("\n", listAccumulator).strip();
                ImporterUtils.addBlock(chapters, ContentBlockType.LIST, joined, blockOrder++);
                listAccumulator.clear(); inList = false;
            }
            if (inQuote) {
                String joined = String.join(" ", quoteAccumulator).strip();
                ImporterUtils.addBlock(chapters, ContentBlockType.QUOTE, joined, blockOrder++);
                quoteAccumulator.clear(); inQuote = false;
            }
            paraAccumulator.add(line.strip());
        }

        // Flush remaining accumulators
        flushAll(paraAccumulator, listAccumulator, quoteAccumulator,
                chapters, blockOrder, inList, inQuote);
        return chapters;
    }

    /**
     * Determina qué nivel de encabezado (#, ##, ...) actúa como divisor de capítulo.
     */
    private int detectChapterLevel(String[] lines, int start) {
        for (int i = start; i < lines.length; i++) {
            String line = stripUpTo3LeadingSpaces(lines[i]);
            if (line.startsWith("# ")) return 1;
        }
        for (int i = start; i < lines.length; i++) {
            String line = stripUpTo3LeadingSpaces(lines[i]);
            if (line.startsWith("## ")) return 2;
        }
        return 1;
    }

    /**
     * Añade un encabezado. Si el nivel coincide con el niveau de capítulo, crea capítulo nuevo.
     * De lo contrario, añade un bloque de encabezado al capítulo activo.
     */
    private int addHeading(List<Chapter> chapters, int level, String text,
                           int chapterLevel, int blockOrder) {
        String headingInline = inlineMarkdownToXhtml(text);
        String headingPlain = inlineMarkdownToPlain(text);
        if (level == chapterLevel) {
            int newIdx = chapters.size() + 1;
            chapters.add(new Chapter(ImporterUtils.chapterId(newIdx), headingPlain, 0));
            return 0;
        }
        ImporterUtils.addBlock(chapters, ImporterUtils.headingType(level), headingInline, blockOrder);
        return blockOrder + 1;
    }

    private int flushAll(List<String> para, List<String> list, List<String> quote,
                         List<Chapter> chapters, int order,
                         boolean inList, boolean inQuote) {
        if (inList && !list.isEmpty()) {
            String joined = String.join("\n", list).strip();
            ImporterUtils.addBlock(chapters, ContentBlockType.LIST, joined, order++);
            list.clear();
        }
        if (inQuote && !quote.isEmpty()) {
            String joined = String.join(" ", quote).strip();
            ImporterUtils.addBlock(chapters, ContentBlockType.QUOTE, joined, order++);
            quote.clear();
        }
        if (!para.isEmpty()) {
            String joined = String.join(" ", para).strip();
            if (!joined.isBlank())
                ImporterUtils.addBlock(chapters, ContentBlockType.PARAGRAPH,
                    inlineMarkdownToXhtml(joined), order++);
            para.clear();
        }
        return order;
    }

    /** Convierte Markdown inline básico a XHTML seguro (negrita, cursiva, links, code). */
    static String inlineMarkdownToXhtml(String text) {
        if (text == null) return "";
        String s = escXml(text);
        return s
                // images before links
                .replaceAll("!\\[([^\\]]*)]\\([^)]*\\)", "$1")
                // links
                .replaceAll("\\[([^\\]]*)]\\(([^)]+)\\)", "<a href=\"$2\">$1</a>")
                // bold+italic
                .replaceAll("\\*{3}([^*]+)\\*{3}", "<strong><em>$1</em></strong>")
                .replaceAll("_{3}([^_]+)_{3}", "<strong><em>$1</em></strong>")
                // bold
                .replaceAll("\\*{2}([^*]+)\\*{2}", "<strong>$1</strong>")
                .replaceAll("_{2}([^_]+)_{2}", "<strong>$1</strong>")
                // italic
                .replaceAll("\\*([^*]+)\\*", "<em>$1</em>")
                .replaceAll("_([^_]+)_", "<em>$1</em>")
                // strikethrough
                .replaceAll("~~([^~]+)~~", "<span>$1</span>")
                // inline code
                .replaceAll("`([^`]+)`", "<code>$1</code>")
                .strip();
    }

    static String inlineMarkdownToPlain(String text) {
        if (text == null) return "";
        return text
                .replaceAll("!\\[([^\\]]*)]\\([^)]*\\)", "$1")
                .replaceAll("\\[([^\\]]*)]\\([^)]*\\)", "$1")
                .replaceAll("\\*{3}([^*]+)\\*{3}", "$1")
                .replaceAll("_{3}([^_]+)_{3}", "$1")
                .replaceAll("\\*{2}([^*]+)\\*{2}", "$1")
                .replaceAll("_{2}([^_]+)_{2}", "$1")
                .replaceAll("\\*([^*]+)\\*", "$1")
                .replaceAll("_([^_]+)_", "$1")
                .replaceAll("~~([^~]+)~~", "$1")
                .replaceAll("`([^`]+)`", "$1")
                .strip();
    }

    private static String stripUpTo3LeadingSpaces(String line) {
        if (line == null || line.isEmpty()) return "";
        int i = 0;
        while (i < line.length() && i < 3 && line.charAt(i) == ' ') i++;
        return line.substring(i);
    }

    private static String escXml(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private void log(Consumer<String> log, String msg) {
        if (log != null) log.accept(msg);
    }
}
