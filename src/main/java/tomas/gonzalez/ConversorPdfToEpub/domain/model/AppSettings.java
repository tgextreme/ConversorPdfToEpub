package tomas.gonzalez.ConversorPdfToEpub.domain.model;

/**
 * Configuración persistente de la aplicación guardada en settings.json.
 * Cubre opciones de importación por defecto, EPUB, apariencia y accesibilidad.
 */
public class AppSettings {

    // ── Opciones de importación por defecto ───────────────────────────────────
    private ImportOptions defaultImportOptions = new ImportOptions();

    // ── EPUB ──────────────────────────────────────────────────────────────────
    /** Si {@code true}, incluye las imágenes extraídas de las páginas en el EPUB. */
    private boolean includeImagesInEpub = true;

    // ── Apariencia ────────────────────────────────────────────────────────────
    /** Tamaño de fuente de la interfaz en puntos (rango 8–28). */
    private float uiFontSize = 13f;

    /** Tema visual: {@code "dark"} (oscuro) o {@code "light"} (claro). */
    private String uiTheme = "dark";

    // ── Accesibilidad ─────────────────────────────────────────────────────────
    /** Modo de alto contraste: incrementa el contraste entre texto y fondo. */
    private boolean highContrastMode = false;

    /** Aumenta el espaciado entre filas de listas y árboles. */
    private boolean increasedLineSpacing = false;

    /** Muestra el texto de la interfaz en negrita. */
    private boolean boldText = false;

    /** Reduce o elimina animaciones de la interfaz (arcos, transiciones). */
    private boolean reduceAnimations = false;

    public AppSettings() {}

    // ── Opciones de importación ───────────────────────────────────────────────

    public ImportOptions getDefaultImportOptions() { return defaultImportOptions; }
    public void setDefaultImportOptions(ImportOptions v) {
        this.defaultImportOptions = v == null ? new ImportOptions() : v;
    }

    // ── EPUB ──────────────────────────────────────────────────────────────────

    public boolean isIncludeImagesInEpub() { return includeImagesInEpub; }
    public void setIncludeImagesInEpub(boolean v) { this.includeImagesInEpub = v; }

    // ── Apariencia ────────────────────────────────────────────────────────────

    public float getUiFontSize() { return uiFontSize; }
    public void setUiFontSize(float v) { this.uiFontSize = Math.max(8f, Math.min(28f, v)); }

    public String getUiTheme() { return uiTheme; }
    public void setUiTheme(String v) { this.uiTheme = "light".equals(v) ? "light" : "dark"; }

    // ── Accesibilidad ─────────────────────────────────────────────────────────

    public boolean isHighContrastMode() { return highContrastMode; }
    public void setHighContrastMode(boolean v) { this.highContrastMode = v; }

    public boolean isIncreasedLineSpacing() { return increasedLineSpacing; }
    public void setIncreasedLineSpacing(boolean v) { this.increasedLineSpacing = v; }

    public boolean isBoldText() { return boldText; }
    public void setBoldText(boolean v) { this.boldText = v; }

    public boolean isReduceAnimations() { return reduceAnimations; }
    public void setReduceAnimations(boolean v) { this.reduceAnimations = v; }
}
