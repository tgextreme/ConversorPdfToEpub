package tomas.gonzalez.ConversorPdfToEpub.application;

import tomas.gonzalez.ConversorPdfToEpub.domain.analyzer.DocumentStructureAnalyzer;
import tomas.gonzalez.ConversorPdfToEpub.domain.analyzer.HeaderFooterAnalyzer;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.BookProject;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.HeaderFooterPattern;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.HeuristicOptions;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.ImportOptions;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.PageSection;
import tomas.gonzalez.ConversorPdfToEpub.infrastructure.epub.EpubBuilder;
import tomas.gonzalez.ConversorPdfToEpub.infrastructure.importer.*;
import tomas.gonzalez.ConversorPdfToEpub.infrastructure.ocr.OcrService;
import tomas.gonzalez.ConversorPdfToEpub.infrastructure.pdf.PdfImportService;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Servicio de aplicación que orquesta el pipeline completo de conversión:
 * PDF → detección de enc./pie → modelo intermedio → EPUB.
 */
public class ConversionPipelineService {

    private final PdfImportService pdfImportService         = new PdfImportService();
    private final HeaderFooterAnalyzer headerFooterAnalyzer = new HeaderFooterAnalyzer();
    private final DocumentStructureAnalyzer structAnalyzer  = new DocumentStructureAnalyzer();
    private final EpubBuilder epubBuilder                   = new EpubBuilder();
    private final OcrService ocrService                     = new OcrService();
    private final HeuristicProcessor heuristicProcessor     = new HeuristicProcessor();

    /** Importadores de formatos no-PDF registrados, en orden de prioridad. */
    private final List<DocumentImporter> documentImporters = List.of(
            new HtmlImporter(),
            new MarkdownImporter(),
            new DocxImporter(),
            new OdtImporter(),
            new TxtImporter()
    );

    /** Extensiones de archivo soportadas además de PDF. */
    public static final Set<String> SUPPORTED_EXTENSIONS = Set.of(
            "pdf", "html", "htm", "xhtml", "md", "markdown", "docx", "odt", "ott", "txt", "text"
    );

    /**
     * Pipeline completo con opciones por defecto (sin OCR, con detección de enc./pie).
     */
    public BookProject importAndAnalyze(File pdfFile, Consumer<String> log) throws IOException {
        return importAndAnalyze(pdfFile, ImportOptions.defaults(), log);
    }

    /**
     * Pipeline completo: importa el PDF, opcionalmente aplica OCR,
     * detecta patrones de enc./pie según las opciones, y analiza la estructura.
     */
    public BookProject importAndAnalyze(File pdfFile, ImportOptions options,
                                        Consumer<String> log) throws IOException {
        log(log, "═══════════════════════════════════════");
        log(log, " PASO 1 — Importación del PDF");
        log(log, "═══════════════════════════════════════");
        BookProject project = pdfImportService.importPdf(pdfFile, log);

        boolean runOcr = options.isUseOcr();
        if (!runOcr && options.isAutoDetectOcrNeeded()) {
            OcrDecision decision = evaluateOcrNeed(project.getRawPages());
            if (decision.recommended()) {
                if (isOcrAvailable()) {
                    runOcr = true;
                    log(log, "OCR automático: recomendado (" + decision.reason() + ").");
                } else {
                    log(log, "OCR automático: recomendado, pero Tesseract no está disponible.");
                }
            } else {
                log(log, "OCR automático: no necesario (" + decision.reason() + ").");
            }
        }

        // OCR opcional: reemplaza el texto nativo del PDF con el texto reconocido por Tesseract
        if (runOcr) {
            log(log, "═══════════════════════════════════════");
            log(log, " PASO 2 — OCR con Tesseract");
            log(log, "═══════════════════════════════════════");
            List<String> ocrPages = ocrService.ocrAllPages(pdfFile, options.getOcrLanguage(), log);
            project.setRawPages(ocrPages);
            // Las secciones posicionales no aplican para texto OCR
            project.setPageSections(Collections.emptyList());
        }

        // Detección de enc./pie (opcional según opciones de importación)
        if (options.isAutoDetectHeaderFooter()) {
            log(log, "═══════════════════════════════════════");
            log(log, " PASO " + (runOcr ? "3" : "2") + " — Detección de enc./pie");
            log(log, "═══════════════════════════════════════");
            detectHeadersFooters(project, log);
        } else {
            project.setHeaderFooterPatterns(Collections.emptyList());
            log(log, "  Detección de enc./pie omitida por el usuario.");
        }

        // Eliminación de páginas de índice / tabla de contenido (opcional)
        if (options.isRemoveIndexPages()) {
            int stepIdx = 2 + (runOcr ? 1 : 0) + (options.isAutoDetectHeaderFooter() ? 1 : 0);
            log(log, "═══════════════════════════════════════");
            log(log, " PASO " + stepIdx + " — Eliminación de índices");
            log(log, "═══════════════════════════════════════");
            List<String> filtered = structAnalyzer.filterTocPages(project.getRawPages(), log);
            project.setRawPages(filtered);
        }

        // Procesado heurístico del texto (opcional)
        HeuristicOptions heurOpts = options.getHeuristicOptions();
        if (heurOpts.isHeuristicEnabled()) {
            int stepH = 2 + (runOcr ? 1 : 0)
                          + (options.isAutoDetectHeaderFooter() ? 1 : 0)
                          + (options.isRemoveIndexPages() ? 1 : 0);
            log(log, "═══════════════════════════════════════");
            log(log, " PASO " + stepH + " — Procesado heurístico");
            log(log, "═══════════════════════════════════════");
            List<String> heuristicPages = heuristicProcessor.process(project.getRawPages(), heurOpts, log);
            project.setRawPages(heuristicPages);
        }

        int analysisStep = 2 + (runOcr ? 1 : 0)
                             + (options.isAutoDetectHeaderFooter() ? 1 : 0)
                             + (options.isRemoveIndexPages() ? 1 : 0)
                             + (heurOpts.isHeuristicEnabled() ? 1 : 0);
        log(log, "═══════════════════════════════════════");
        log(log, " PASO " + analysisStep + " — Análisis estructural");
        log(log, "═══════════════════════════════════════");
        structAnalyzer.analyze(project, log);

        log(log, "───────────────────────────────────────");
        log(log, " Pipeline completado. Proyecto listo.");
        log(log, "───────────────────────────────────────");
        return project;
    }

    /**
     * Detecta (o re-detecta) patrones de encabezado/pie en las páginas ya cargadas.
     * Reemplaza la lista previa de patrones en el proyecto.
     */
    public void detectHeadersFooters(BookProject project, Consumer<String> log) {
        List<PageSection> sections = project.getPageSections();
        List<HeaderFooterPattern> patterns;

        if (sections != null && !sections.isEmpty()) {
            // Detección por posición física (primeros/últimos N cm de la página)
            patterns = headerFooterAnalyzer.detectFromSections(sections);
            log(log, "  Patrones detectados por posición física: " + patterns.size() + " candidato(s).");
        } else {
            // Fallback: escaneo de primeras/últimas líneas del texto crudo
            patterns = headerFooterAnalyzer.detect(project.getRawPages());
            log(log, "  Patrones detectados por frecuencia de líneas: " + patterns.size() + " candidato(s).");
        }
        project.setHeaderFooterPatterns(patterns);
    }

    /**
     * Re-ejecuta SOLO el análisis estructural (sin re-importar el PDF).
     * Usa los patrones de enc./pie habilitados actualmente en el proyecto.
     */
    public void reanalyzeStructure(BookProject project, Consumer<String> log) {
        log(log, "═══════════════════════════════════════");
        log(log, " Re-análisis estructural");
        log(log, "═══════════════════════════════════════");
        project.getChapters().clear();
        structAnalyzer.analyze(project, log);
        log(log, "───────────────────────────────────────");
        log(log, " Re-análisis completado.");
        log(log, "───────────────────────────────────────");
    }

    /**
     * Exporta el EPUB a partir del proyecto actual.
     *
     * @param includeImages si es {@code false}, las imágenes de página se omiten del EPUB.
     */
    public void exportEpub(BookProject project, File outputFile, boolean includeImages, Consumer<String> log) throws IOException {
        log(log, "═══════════════════════════════════════");
        log(log, " Generación del EPUB");
        log(log, "═══════════════════════════════════════");
        epubBuilder.build(project, outputFile, includeImages, log);
        log(log, "───────────────────────────────────────");
        log(log, " Exportación finalizada.");
        log(log, "───────────────────────────────────────");
    }

    /** Compatibilidad hacia atrás: incluye siempre imágenes. */
    public void exportEpub(BookProject project, File outputFile, Consumer<String> log) throws IOException {
        exportEpub(project, outputFile, true, log);
    }

    /** Expone el analizador de enc./pie para uso desde la UI (búsqueda manual). */
    public HeaderFooterAnalyzer getHeaderFooterAnalyzer() { return headerFooterAnalyzer; }

    /** Indica si la instalación del sistema expone un Tesseract usable. */
    public boolean isOcrAvailable() { return ocrService.isTesseractAvailable(); }

    // ── Formatos no-PDF ───────────────────────────────────────────────────────

    /**
     * Devuelve la extensión del fichero en minúsculas (sin punto).
     */
    public static String fileExtension(File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(dot + 1).toLowerCase() : "";
    }

    /**
     * Indica si el fichero tiene una extensión soportada por los importadores
     * de formatos no-PDF.
     */
    public boolean isNonPdfFormat(File file) {
        String ext = fileExtension(file);
        return !ext.equals("pdf") && documentImporters.stream().anyMatch(i -> i.supports(ext));
    }

    /**
     * Importa un documento no-PDF (HTML, Markdown, DOCX, ODT, TXT) y devuelve
     * el {@link BookProject} con capítulos y bloques de contenido.
     *
     * @throws IOException si el formato no está soportado o el fichero es inválido
     */
    public BookProject importDocument(File file, Consumer<String> log) throws IOException {
        String ext = fileExtension(file);
        for (DocumentImporter importer : documentImporters) {
            if (importer.supports(ext)) {
                log(log, "═══════════════════════════════════════");
                log(log, " Importación de documento (" + ext.toUpperCase() + ")");
                log(log, "═══════════════════════════════════════");
                BookProject project = importer.importDocument(file, log);
                log(log, "───────────────────────────────────────");
                log(log, " Importación completada. " + project.getChapters().size()
                        + " capítulo(s), " + project.getTotalBlocks() + " bloque(s).");
                log(log, "───────────────────────────────────────");
                return project;
            }
        }
        throw new IOException("Formato no soportado: " + file.getName()
                + " (extensión: " + ext + ")");
    }

    OcrDecision evaluateOcrNeed(List<String> pages) {
        if (pages == null || pages.isEmpty()) {
            return new OcrDecision(true, "sin texto extraído");
        }

        int total = pages.size();
        int nonBlankPages = 0;
        int meaningfulPages = 0;
        int totalChars = 0;

        for (String page : pages) {
            String text = page == null ? "" : page.trim();
            if (!text.isBlank()) {
                nonBlankPages++;
                totalChars += text.length();
                if (text.length() >= 120) meaningfulPages++;
            }
        }

        double nonBlankRatio = nonBlankPages / (double) total;
        double avgChars = nonBlankPages == 0 ? 0 : totalChars / (double) nonBlankPages;
        double meaningfulRatio = meaningfulPages / (double) total;

        if (nonBlankRatio < 0.35) {
            return new OcrDecision(true, "muy pocas páginas con texto legible");
        }
        if (avgChars < 100) {
            return new OcrDecision(true, "poco texto por página");
        }
        if (meaningfulRatio < 0.40) {
            return new OcrDecision(true, "contenido insuficiente en la mayoría de páginas");
        }
        return new OcrDecision(false, "texto nativo suficiente");
    }

    private void log(Consumer<String> log, String msg) {
        if (log != null) log.accept(msg);
    }

    record OcrDecision(boolean recommended, String reason) {}
}
