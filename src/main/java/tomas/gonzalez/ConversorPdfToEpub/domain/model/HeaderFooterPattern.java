package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Representa un patrón de encabezado o pie de página detectado (o definido
 * manualmente como expresión regular) en el texto extraído del PDF.
 */
public class HeaderFooterPattern {

    /** Texto exacto o expresión regular del patrón. */
    private String text;

    /** true → el campo {@code text} es una regex; false → coincidencia exacta. */
    private boolean regex;

    /** Posición donde se detectó el patrón. */
    private PatternPosition position;

    /** Número de páginas donde aparece este patrón. */
    private int frequency;

    /** Total de páginas del documento (para calcular el porcentaje). */
    private int totalPages;

    /** Números de página (1-based) donde fue encontrado. */
    private List<Integer> pageNumbers = new ArrayList<>();

    /** Si está activo, se eliminará durante la limpieza. */
    private boolean enabled;

    public HeaderFooterPattern() {}

    public HeaderFooterPattern(String text, boolean regex, PatternPosition position,
                                int frequency, int totalPages, List<Integer> pageNumbers) {
        this.text = text;
        this.regex = regex;
        this.position = position;
        this.frequency = frequency;
        this.totalPages = totalPages;
        this.pageNumbers = pageNumbers;
        this.enabled = true;
    }

    // ── Getters / Setters ────────────────────────────────────────────────────

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public boolean isRegex() { return regex; }
    public void setRegex(boolean regex) { this.regex = regex; }

    public PatternPosition getPosition() { return position; }
    public void setPosition(PatternPosition position) { this.position = position; }

    public int getFrequency() { return frequency; }
    public void setFrequency(int frequency) { this.frequency = frequency; }

    public int getTotalPages() { return totalPages; }
    public void setTotalPages(int totalPages) { this.totalPages = totalPages; }

    public List<Integer> getPageNumbers() { return pageNumbers; }
    public void setPageNumbers(List<Integer> pageNumbers) { this.pageNumbers = pageNumbers; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    /** Porcentaje de páginas donde aparece (0–100). */
    public int getPercent() {
        return totalPages > 0 ? (int) Math.round(frequency * 100.0 / totalPages) : 0;
    }

    @Override
    public String toString() {
        return (regex ? "[regex] " : "") + text;
    }
}
