package tomas.gonzalez.ConversorPdfToEpub.infrastructure.importer;

import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.io.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Importador de ficheros ODT (OpenDocument Text).
 *
 * <p>Parsea {@code content.xml} dentro del ZIP usando SAX con protección anti-XXE.
 * Los elementos reconocidos son:
 * <ul>
 *   <li>{@code <text:h text:outline-level="N">} → encabezado de nivel N.</li>
 *   <li>{@code <text:p>} con estilo {@code Heading_20_X} o {@code HeadingX} → encabezado.</li>
 *   <li>{@code <text:p>} con estilo {@code Quotations} / {@code Cita} → cita.</li>
 *   <li>{@code <text:list-item>} / {@code <text:list>} → lista.</li>
 *   <li>{@code <table:table>} → tabla.</li>
 *   <li>Resto de {@code <text:p>} → párrafo.</li>
 * </ul>
 * </p>
 */
public class OdtImporter implements DocumentImporter {

    private static final String TEXT_NS = "urn:oasis:names:tc:opendocument:xmlns:text:1.0";
    private static final String TABLE_NS = "urn:oasis:names:tc:opendocument:xmlns:table:1.0";
    private static final String OFFICE_NS = "urn:oasis:names:tc:opendocument:xmlns:office:1.0";
    private static final String META_NS = "urn:oasis:names:tc:opendocument:xmlns:meta:1.0";
    private static final String DC_NS = "http://purl.org/dc/elements/1.1/";
    private static final String XLINK_NS = "http://www.w3.org/1999/xlink";

    @Override
    public boolean supports(String extension) {
        return "odt".equalsIgnoreCase(extension) || "ott".equalsIgnoreCase(extension);
    }

    @Override
    public BookProject importDocument(File file, Consumer<String> log) throws IOException {
        log(log, "Parseando ODT: " + file.getName());

        BookProject project = new BookProject();
        ImporterUtils.applyFilenameMetadata(project, file);

        try (ZipFile zip = new ZipFile(file)) {

            // Extraer metadatos del archivo meta.xml
            readMeta(zip, project);

            // Leer contenido
            ZipEntry contentEntry = zip.getEntry("content.xml");
            if (contentEntry == null) {
                throw new IOException("No se encontró content.xml en el ODT: " + file.getName());
            }

            OdtContentHandler handler = new OdtContentHandler();
            try (InputStream in = zip.getInputStream(contentEntry)) {
                DocxImporter.buildSafeParser().parse(in, handler);
            } catch (SAXException e) {
                throw new IOException("Error al parsear el ODT: " + e.getMessage(), e);
            } catch (Exception e) {
                throw new IOException("Error inesperado al procesar el ODT: " + e.getMessage(), e);
            }

            List<Chapter> chapters = handler.buildChapters();
            chapters = ImporterUtils.removeEmptyChapters(chapters);

            if (chapters.isEmpty()) {
                Chapter ch = new Chapter(ImporterUtils.chapterId(1),
                        project.getMetadata().getTitle(), 0);
                chapters.add(ch);
            }

            project.setChapters(chapters);
            project.setTotalPages(chapters.size());
            log(log, "  ODT importado: " + chapters.size() + " capítulo(s).");
        }
        return project;
    }

    // ── meta.xml (Dublin Core + OpenDocument Meta) ───────────────────────────

    private void readMeta(ZipFile zip, BookProject project) {
        ZipEntry metaEntry = zip.getEntry("meta.xml");
        if (metaEntry == null) return;
        try (InputStream in = zip.getInputStream(metaEntry)) {
            OdtMetaHandler h = new OdtMetaHandler();
            DocxImporter.buildSafeParser().parse(in, h);
            if (h.title != null && !h.title.isBlank())
                project.getMetadata().setTitle(h.title.strip());
            if (h.creator != null && !h.creator.isBlank())
                project.getMetadata().setAuthor(h.creator.strip());
            if (h.language != null && !h.language.isBlank())
                project.getMetadata().setLanguage(h.language.strip().substring(
                        0, Math.min(h.language.strip().length(), 5)));
        } catch (Exception ignored) {}
    }

    // ── SAX handler: content.xml ─────────────────────────────────────────────

    private static class OdtContentHandler extends DefaultHandler {

        // Element stack to detect context
        private final Deque<String> elementStack = new ArrayDeque<>();

        // Paragraph / heading state
        private int currentHeadingLevel = 0;   // >0 if inside text:h
        private String currentStyleName = null; // attribute of text:p/text:h
        private boolean inListItem = false;
        private boolean inTable = false;
        private int tableDepth = 0;

        private final StringBuilder currentText = new StringBuilder();

        // List accumulation
        private final List<String> listBuffer = new ArrayList<>();
        private final StringBuilder tableRowBuf = new StringBuilder();
        private final List<String> tableRows = new ArrayList<>();
        private boolean inTableCell = false;
        private final Deque<String> inlineClosers = new ArrayDeque<>();

        // Output
        private final List<ContentBlock> pendingBlocks = new ArrayList<>();
        private int blockOrder = 0;

        @Override
        public void startElement(String uri, String local, String qName, Attributes attrs) {
            elementStack.push(local + "@" + uri);
            switch (local) {
                case "h" -> {
                    if (TEXT_NS.equals(uri)) {
                        String lvl = safeAttr(attrs, TEXT_NS, "outline-level");
                        currentHeadingLevel = lvl.isBlank() ? 1 : parseLevel(lvl);
                        currentStyleName = safeAttr(attrs, TEXT_NS, "style-name");
                        currentText.setLength(0);
                    }
                }
                case "p" -> {
                    if (TEXT_NS.equals(uri)) {
                        currentHeadingLevel = 0;
                        currentStyleName = safeAttr(attrs, TEXT_NS, "style-name");
                        currentText.setLength(0);
                        inlineClosers.clear();
                    }
                }
                case "list-item" -> {
                    if (TEXT_NS.equals(uri)) {
                        inListItem = true;
                        currentText.setLength(0);
                        inlineClosers.clear();
                    }
                }
                case "span" -> {
                    if (TEXT_NS.equals(uri)) {
                        String styleName = safeAttr(attrs, TEXT_NS, "style-name");
                        String closer = openInlineForStyle(styleName);
                        inlineClosers.push(closer);
                    }
                }
                case "a" -> {
                    if (TEXT_NS.equals(uri)) {
                        String href = safeAttr(attrs, XLINK_NS, "href");
                        if (!href.isBlank()) {
                            currentText.append("<a href=\"").append(escAttr(href)).append("\">");
                            inlineClosers.push("</a>");
                        } else {
                            inlineClosers.push("");
                        }
                    }
                }
                case "s" -> {
                    if (TEXT_NS.equals(uri)) {
                        String c = safeAttr(attrs, TEXT_NS, "c");
                        int spaces = 1;
                        try { if (!c.isBlank()) spaces = Math.max(1, Integer.parseInt(c.strip())); }
                        catch (NumberFormatException ignored) {}
                        currentText.append(" ".repeat(spaces));
                    }
                }
                case "table" -> {
                    if (TABLE_NS.equals(uri)) {
                        tableDepth++;
                        inTable = tableDepth > 0;
                        if (tableDepth == 1) {
                            tableRows.clear();
                            tableRowBuf.setLength(0);
                        }
                    }
                }
                case "table-row" -> {
                    if (TABLE_NS.equals(uri) && inTable) {
                        tableRowBuf.setLength(0);
                    }
                }
                case "table-cell", "covered-table-cell" -> {
                    if (TABLE_NS.equals(uri) && inTable) {
                        inTableCell = true;
                        currentText.setLength(0);
                    }
                }
            }
        }

        @Override
        public void characters(char[] ch, int start, int length) {
            String top = elementStack.isEmpty() ? "" : elementStack.peek();
            // Accumulate text inside text:p, text:h, text:list-item, or table-cell
            if (top.startsWith("p@") || top.startsWith("h@")
                    || top.startsWith("span@") || top.startsWith("s@")
                    || top.startsWith("a@")) {
                currentText.append(escXml(new String(ch, start, length)));
            }
        }

        @Override
        public void endElement(String uri, String local, String qName) {
            if (!elementStack.isEmpty()) elementStack.pop();

            switch (local) {
                case "h" -> {
                    if (TEXT_NS.equals(uri)) {
                        String text = currentText.toString().strip();
                        currentText.setLength(0);
                        if (!text.isBlank()) {
                            flushList();
                            pendingBlocks.add(new ContentBlock(
                                    ImporterUtils.headingType(currentHeadingLevel),
                                    text, 0, blockOrder++));
                        }
                        currentHeadingLevel = 0;
                        currentStyleName = null;
                    }
                }
                case "p" -> {
                    if (!TEXT_NS.equals(uri)) break;
                    String text = currentText.toString().strip();
                    currentText.setLength(0);
                    if (text.isBlank()) break;

                    if (inListItem) {
                        listBuffer.add(text);
                    } else if (inTable && inTableCell) {
                        if (tableRowBuf.length() > 0) tableRowBuf.append("   ");
                        tableRowBuf.append(text);
                    } else {
                        flushList();
                        int styleLevel = classifyStyleName(currentStyleName);
                        if (styleLevel > 0) {
                            pendingBlocks.add(new ContentBlock(
                                    ImporterUtils.headingType(styleLevel), text, 0, blockOrder++));
                        } else if (isQuoteStyle(currentStyleName)) {
                            pendingBlocks.add(new ContentBlock(
                                    ContentBlockType.QUOTE, text, 0, blockOrder++));
                        } else {
                            pendingBlocks.add(new ContentBlock(
                                    ContentBlockType.PARAGRAPH, text, 0, blockOrder++));
                        }
                    }
                    currentStyleName = null;
                }
                case "list-item" -> {
                    if (TEXT_NS.equals(uri)) inListItem = false;
                }
                case "list" -> {
                    if (TEXT_NS.equals(uri) && !inListItem) {
                        flushList();
                    }
                }
                case "table-row" -> {
                    if (TABLE_NS.equals(uri) && inTable) {
                        String row = tableRowBuf.toString().strip();
                        if (!row.isBlank()) tableRows.add(row);
                        tableRowBuf.setLength(0);
                    }
                }
                case "table-cell" -> {
                    if (TABLE_NS.equals(uri) && inTable) {
                        inTableCell = false;
                    }
                }
                case "table" -> {
                    if (TABLE_NS.equals(uri)) {
                        tableDepth--;
                        inTable = tableDepth > 0;
                        if (tableDepth == 0 && !tableRows.isEmpty()) {
                            String tableText = String.join("\n", tableRows).strip();
                            pendingBlocks.add(new ContentBlock(
                                    ContentBlockType.TABLE, tableText, 0, blockOrder++));
                            tableRows.clear();
                        }
                    }
                }
                case "span", "a" -> {
                    if (TEXT_NS.equals(uri) && !inlineClosers.isEmpty()) {
                        String closer = inlineClosers.pop();
                        if (closer != null && !closer.isEmpty()) currentText.append(closer);
                    }
                }
            }
        }

        List<Chapter> buildChapters() {
            flushList();

            // Determine chapter delimiter level
            boolean hasH1 = false, hasH2 = false;
            for (ContentBlock b : pendingBlocks) {
                if (b.getType() == ContentBlockType.HEADING_1) { hasH1 = true; break; }
                if (b.getType() == ContentBlockType.HEADING_2) hasH2 = true;
            }
            int chaptLevel = (!hasH1 && hasH2) ? 2 : 1;

            List<Chapter> result = new ArrayList<>();
            for (ContentBlock block : pendingBlocks) {
                boolean isChapterHeading =
                        (chaptLevel == 1 && block.getType() == ContentBlockType.HEADING_1)
                        || (chaptLevel == 2 && block.getType() == ContentBlockType.HEADING_2);

                if (isChapterHeading) {
                    int idx = result.size() + 1;
                    result.add(new Chapter(ImporterUtils.chapterId(idx), block.getText(), 0));
                } else {
                    if (result.isEmpty()) {
                        result.add(new Chapter(ImporterUtils.chapterId(1), "Documento", 0));
                    }
                    result.get(result.size() - 1).addBlock(block);
                }
            }
            return result;
        }

        // ── Helpers ──────────────────────────────────────────────────────────

        private int classifyStyleName(String styleId) {
            if (styleId == null) return 0;
            // ODT encodes spaces as _20_ in style names; normalize
            String s = styleId.replace("_20_", " ").toLowerCase().replaceAll("[\\s_-]", "");
            if (s.matches("heading([1-9])")) return digitSuffix(s);
            if (s.matches("titulo([1-9])")) return digitSuffix(s);
            if (s.matches("title([1-9])")) return digitSuffix(s);
            return 0;
        }

        private boolean isQuoteStyle(String styleId) {
            if (styleId == null) return false;
            String s = styleId.toLowerCase().replace("_20_", " ");
            return s.contains("quotation") || s.contains("quote") || s.contains("cita");
        }

        private int digitSuffix(String s) {
            char last = s.charAt(s.length() - 1);
            int level = Character.digit(last, 10);
            return Math.min(level, 3);
        }

        private int parseLevel(String s) {
            try { return Math.max(1, Math.min(Integer.parseInt(s.strip()), 6)); }
            catch (NumberFormatException e) { return 1; }
        }

        private void flushList() {
            if (!listBuffer.isEmpty()) {
                String joined = String.join("\n", listBuffer).strip();
                pendingBlocks.add(new ContentBlock(ContentBlockType.LIST, joined, 0, blockOrder++));
                listBuffer.clear();
            }
        }

        private String safeAttr(Attributes attrs, String ns, String local) {
            String val = attrs.getValue(ns, local);
            if (val == null) val = attrs.getValue(local);
            return val != null ? val : "";
        }

        private String openInlineForStyle(String styleName) {
            if (styleName == null || styleName.isBlank()) return "";
            String s = styleName.replace("_20_", " ").toLowerCase();
            StringBuilder close = new StringBuilder();

            if (s.contains("bold") || s.contains("strong") || s.contains("negrita")) {
                currentText.append("<strong>");
                close.insert(0, "</strong>");
            }
            if (s.contains("italic") || s.contains("emphasis") || s.contains("cursiva")) {
                currentText.append("<em>");
                close.insert(0, "</em>");
            }
            if (s.contains("underline") || s.contains("subrayado")) {
                currentText.append("<u>");
                close.insert(0, "</u>");
            }
            if (s.contains("code") || s.contains("mono") || s.contains("courier")) {
                currentText.append("<code>");
                close.insert(0, "</code>");
            }
            return close.toString();
        }

        private String escXml(String text) {
            return text.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;");
        }

        private String escAttr(String text) {
            return escXml(text).replace("'", "&apos;");
        }
    }

    // ── SAX handler: meta.xml ────────────────────────────────────────────────

    private static class OdtMetaHandler extends DefaultHandler {
        String title, creator, language;
        private final StringBuilder sb = new StringBuilder();

        @Override
        public void startElement(String u, String l, String q, Attributes a) { sb.setLength(0); }

        @Override
        public void characters(char[] ch, int s, int len) { sb.append(ch, s, len); }

        @Override
        public void endElement(String uri, String local, String qName) {
            String val = sb.toString().strip();
            switch (local) {
                case "title"    -> { if (DC_NS.equals(uri)) title = val; }
                case "creator"  -> { if (DC_NS.equals(uri)) creator = val; }
                case "language" -> { if (META_NS.equals(uri) || DC_NS.equals(uri)) language = val; }
            }
        }
    }

    private void log(Consumer<String> log, String msg) {
        if (log != null) log.accept(msg);
    }
}
