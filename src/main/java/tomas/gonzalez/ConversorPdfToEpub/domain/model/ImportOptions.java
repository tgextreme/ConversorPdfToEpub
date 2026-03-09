package tomas.gonzalez.ConversorPdfToEpub.domain.model;

/**
 * Opciones de importación elegidas por el usuario antes de procesar un PDF.
 */
public class ImportOptions {

    /** Detectar automáticamente patrones de encabezado/pie y eliminarlos del texto. */
    private boolean autoDetectHeaderFooter = true;

    /** Eliminar páginas que sean índices / tablas de contenido del PDF. */
    private boolean removeIndexPages = false;

    /** Detectar automáticamente si el PDF necesita OCR por baja calidad de texto extraído. */
    private boolean autoDetectOcrNeeded = true;

    /** Pasar cada página por OCR con Tesseract en vez de usar el texto nativo del PDF. */
    private boolean useOcr = false;

    /** Idioma(s) de Tesseract: ej. "spa", "eng", "spa+eng". */
    private String ocrLanguage = "spa";

    /** Opciones de procesado heurístico del texto (equivalente a Calibre). */
    private HeuristicOptions heuristicOptions = new HeuristicOptions();

    public ImportOptions() {}

    public boolean isAutoDetectHeaderFooter() { return autoDetectHeaderFooter; }
    public void setAutoDetectHeaderFooter(boolean v) { this.autoDetectHeaderFooter = v; }

    public boolean isRemoveIndexPages() { return removeIndexPages; }
    public void setRemoveIndexPages(boolean v) { this.removeIndexPages = v; }

    public boolean isAutoDetectOcrNeeded() { return autoDetectOcrNeeded; }
    public void setAutoDetectOcrNeeded(boolean v) { this.autoDetectOcrNeeded = v; }

    public boolean isUseOcr() { return useOcr; }
    public void setUseOcr(boolean v) { this.useOcr = v; }

    public String getOcrLanguage() { return ocrLanguage; }
    public void setOcrLanguage(String v) { this.ocrLanguage = v; }

    public HeuristicOptions getHeuristicOptions() { return heuristicOptions; }
    public void setHeuristicOptions(HeuristicOptions v) { this.heuristicOptions = v == null ? new HeuristicOptions() : v; }

    /** Crea las opciones por defecto (detección activada, OCR desactivado). */
    public static ImportOptions defaults() {
        return new ImportOptions();
    }
}
