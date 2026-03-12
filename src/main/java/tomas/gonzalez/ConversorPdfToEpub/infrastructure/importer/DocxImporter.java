package tomas.gonzalez.ConversorPdfToEpub.infrastructure.importer;

import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Importador de ficheros DOCX (Office Open XML).
 *
 * <p>Parsea el fichero {@code word/document.xml} dentro del ZIP usando SAX
 * con protección anti-XXE. Mapea los estilos de párrafo estándar de Word
 * ({@code Heading1}…{@code Heading9}, y equivalentes en español) a los tipos
 * de bloque {@code HEADING_1/2/3} del modelo de dominio. Los estilos de lista
 * ({@code ListParagraph}, {@code ListBullet}) se agregan como {@code LIST}.</p>
 *
 * <p>No requiere ninguna dependencia adicional (Apache POI u otras).</p>
 */
public class DocxImporter implements DocumentImporter {

    private static final String WML_NS =
            "http://schemas.openxmlformats.org/wordprocessingml/2006/main";

    @Override
    public boolean supports(String extension) {
        return "docx".equalsIgnoreCase(extension);
    }

    @Override
    public BookProject importDocument(File file, Consumer<String> log) throws IOException {
        log(log, "Parseando DOCX: " + file.getName());

        BookProject project = new BookProject();
        ImporterUtils.applyFilenameMetadata(project, file);

        try (ZipFile zip = new ZipFile(file)) {
            // Extraer metadatos básicos del core properties
            readCoreProperties(zip, project, log);

            // Leer el documento principal
            ZipEntry docEntry = zip.getEntry("word/document.xml");
            if (docEntry == null) {
                throw new IOException("No se encontró word/document.xml en el DOCX: " + file.getName());
            }

            DocxContentHandler handler = new DocxContentHandler();
            try (InputStream in = zip.getInputStream(docEntry)) {
                SAXParser parser = buildSafeParser();
                parser.parse(in, handler);
            } catch (SAXException e) {
                throw new IOException("Error al parsear el DOCX: " + e.getMessage(), e);
            } catch (Exception e) {
                throw new IOException("Error inesperado al procesar el DOCX: " + e.getMessage(), e);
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
            log(log, "  DOCX importado: " + chapters.size() + " capítulo(s).");
        }
        return project;
    }

    // ── Core properties ──────────────────────────────────────────────────────

    private void readCoreProperties(ZipFile zip, BookProject project,
                                    Consumer<String> log) {
        ZipEntry core = zip.getEntry("docProps/core.xml");
        if (core == null) return;
        try (InputStream in = zip.getInputStream(core)) {
            CorePropsHandler h = new CorePropsHandler();
            buildSafeParser().parse(in, h);
            if (h.title != null && !h.title.isBlank())
                project.getMetadata().setTitle(h.title.strip());
            if (h.creator != null && !h.creator.isBlank())
                project.getMetadata().setAuthor(h.creator.strip());
            if (h.language != null && !h.language.isBlank())
                project.getMetadata().setLanguage(h.language.strip());
        } catch (Exception ignored) {
            // Non-critical; metadata defaults remain
        }
    }

    // ── SAX parser factory (anti-XXE) ────────────────────────────────────────

    static SAXParser buildSafeParser() throws IOException {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(
                    "http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature(
                    "http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature(
                    "http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature(
                    "http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            SAXParser parser = factory.newSAXParser();
            parser.getXMLReader().setEntityResolver(
                    (publicId, systemId) -> new InputSource(new StringReader("")));
            return parser;
        } catch (Exception e) {
            throw new IOException("No se pudo crear el parser SAX: " + e.getMessage(), e);
        }
    }

    // ── SAX handler: document.xml ────────────────────────────────────────────

    private static class DocxContentHandler extends DefaultHandler {

        // Paragraph-level state
        private String currentStyleId = null;
        private boolean inParagraphProps = false;
        private boolean inRun = false;
        private boolean inRunText = false;
        private boolean preserveSpace = false;
        private final StringBuilder currentText = new StringBuilder();
        private final StringBuilder runText = new StringBuilder();
        private boolean runBold = false;
        private boolean runItalic = false;
        private boolean runUnderline = false;

        // List accumulation
        private boolean currentIsListItem = false;
        private final List<String> listBuffer = new ArrayList<>();

        // Output
        private final List<Chapter> chapters = new ArrayList<>();
        private int blockOrder = 0;
        private final List<ContentBlock> pendingBlocks = new ArrayList<>();

        // ── SAX events ───────────────────────────────────────────────────────

        @Override
        public void startElement(String uri, String localName, String qName,
                                 Attributes attrs) {
            switch (localName) {
                case "p" -> {
                    currentStyleId = null;
                    currentText.setLength(0);
                    inParagraphProps = false;
                    inRun = false;
                    currentIsListItem = false;
                }
                case "pPr" -> inParagraphProps = true;
                case "pStyle" -> {
                    if (inParagraphProps) {
                        currentStyleId = safeAttr(attrs, WML_NS, "val");
                    }
                }
                case "numPr" -> {
                    // presence of numPr means paragraph is a list item
                    if (inParagraphProps) currentIsListItem = true;
                }
                case "r" -> {
                    inRun = true;
                    runText.setLength(0);
                    runBold = false;
                    runItalic = false;
                    runUnderline = false;
                }
                case "b" -> { if (inRun) runBold = true; }
                case "i" -> { if (inRun) runItalic = true; }
                case "u" -> { if (inRun) runUnderline = true; }
                case "t" -> {
                    if (inRun) {
                        inRunText = true;
                        String space = safeAttr(attrs,
                                "http://www.w3.org/XML/1998/namespace", "space");
                        preserveSpace = "preserve".equals(space);
                    }
                }
                case "br" -> {
                    // Page break
                    String type = safeAttr(attrs, WML_NS, "type");
                    if ("page".equals(type) && currentText.length() > 0) {
                        currentText.append(" ");
                    }
                }
            }
        }

        @Override
        public void characters(char[] ch, int start, int length) {
            if (inRunText) {
                if (preserveSpace) {
                    runText.append(ch, start, length);
                } else {
                    runText.append(ch, start, length);
                }
            }
        }

        @Override
        public void endElement(String uri, String localName, String qName) {
            switch (localName) {
                case "t" -> {
                    inRunText = false;
                    preserveSpace = false;
                }
                case "r" -> {
                    appendRun();
                    inRun = false;
                }
                case "pPr" -> inParagraphProps = false;
                case "p" -> {
                    String text = currentText.toString().strip();
                    currentText.setLength(0);
                    if (!text.isBlank()) {
                        int level = classifyStyle(currentStyleId);
                        if (currentIsListItem) {
                            flushListIfStyleBreak(-1);
                            listBuffer.add(text);
                        } else if (level > 0) {
                            flushList();
                            pendingBlocks.add(new ContentBlock(
                                    ImporterUtils.headingType(level), text, 0, blockOrder++));
                        } else {
                            flushList();
                            ContentBlockType t = isStyleQuote(currentStyleId)
                                    ? ContentBlockType.QUOTE : ContentBlockType.PARAGRAPH;
                            pendingBlocks.add(new ContentBlock(t, text, 0, blockOrder++));
                        }
                    } else {
                        flushList();
                    }
                    currentStyleId = null;
                    currentIsListItem = false;
                }
                case "body" -> flushList();
            }
        }

        private void appendRun() {
            if (runText.length() == 0) {
                runBold = false;
                runItalic = false;
                runUnderline = false;
                return;
            }

            String s = escXml(runText.toString());
            if (runUnderline) s = "<u>" + s + "</u>";
            if (runItalic) s = "<em>" + s + "</em>";
            if (runBold) s = "<strong>" + s + "</strong>";
            currentText.append(s);

            runText.setLength(0);
            runBold = false;
            runItalic = false;
            runUnderline = false;
        }

        private String escXml(String text) {
            return text.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;");
        }

        // ── Output assembly ──────────────────────────────────────────────────

        List<Chapter> buildChapters() {
            flushList(); // safety

            // Find the highest heading level present → chapter delimiter
            int chapterLevel = 1;
            boolean hasH1 = false, hasH2 = false;
            for (ContentBlock b : pendingBlocks) {
                if (b.getType() == ContentBlockType.HEADING_1) { hasH1 = true; break; }
                if (b.getType() == ContentBlockType.HEADING_2) hasH2 = true;
            }
            if (!hasH1 && hasH2) chapterLevel = 2;

            List<Chapter> result = new ArrayList<>();
            for (ContentBlock block : pendingBlocks) {
                boolean isChapterHeading =
                        (chapterLevel == 1 && block.getType() == ContentBlockType.HEADING_1)
                        || (chapterLevel == 2 && block.getType() == ContentBlockType.HEADING_2);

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

        /** Classifies a paragraph style ID into a heading level (1-3) or 0 for non-heading. */
        private int classifyStyle(String styleId) {
            if (styleId == null) return 0;
            String s = styleId.toLowerCase().replaceAll("[\\s_-]", "");
            // Match: heading1..9, titulo1..9, titre1..9, berschrift1..9, rubrik1..9, tit1..9
            if (s.matches("heading([1-9])")) return digitSuffix(s);
            if (s.matches("titulo([1-9])")) return digitSuffix(s);
            if (s.matches("titre([1-9])")) return digitSuffix(s);
            if (s.matches("[uü]berschrift([1-9])")) return digitSuffix(s);
            if (s.matches("rubrik([1-9])")) return digitSuffix(s);
            if (s.matches("tit([1-9])")) return digitSuffix(s);
            return 0;
        }

        private int digitSuffix(String s) {
            char last = s.charAt(s.length() - 1);
            int level = Character.digit(last, 10);
            return Math.min(level, 3); // cap at 3 for our block types
        }

        private boolean isStyleQuote(String styleId) {
            if (styleId == null) return false;
            String s = styleId.toLowerCase();
            return s.contains("quote") || s.contains("cita");
        }

        private void flushList() {
            if (!listBuffer.isEmpty()) {
                String joined = String.join("\n", listBuffer).strip();
                pendingBlocks.add(new ContentBlock(ContentBlockType.LIST, joined, 0, blockOrder++));
                listBuffer.clear();
            }
        }

        private void flushListIfStyleBreak(int level) {
            // Only flush if we're switching away from list
            if (level > 0) flushList();
        }

        private String safeAttr(Attributes attrs, String ns, String local) {
            String val = attrs.getValue(ns, local);
            if (val == null) val = attrs.getValue(local);
            return val != null ? val : "";
        }
    }

    // ── SAX handler: core.xml ────────────────────────────────────────────────

    private static class CorePropsHandler extends DefaultHandler {

        String title, creator, language;
        private String current;
        private final StringBuilder sb = new StringBuilder();

        @Override
        public void startElement(String uri, String local, String qName, Attributes a) {
            current = local;
            sb.setLength(0);
        }

        @Override
        public void characters(char[] ch, int start, int length) {
            sb.append(ch, start, length);
        }

        @Override
        public void endElement(String uri, String local, String qName) {
            String val = sb.toString().strip();
            switch (local) {
                case "title"    -> title = val;
                case "creator"  -> creator = val;
                case "language" -> language = val;
            }
            current = null;
        }
    }

    private void log(Consumer<String> log, String msg) {
        if (log != null) log.accept(msg);
    }
}
