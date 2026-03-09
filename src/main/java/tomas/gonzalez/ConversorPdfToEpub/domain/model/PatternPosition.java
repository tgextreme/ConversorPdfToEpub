package tomas.gonzalez.ConversorPdfToEpub.domain.model;

public enum PatternPosition {

    HEADER("Encabezado"),
    FOOTER("Pie de página"),
    BOTH("Encab. y pie");

    private final String label;

    PatternPosition(String label) { this.label = label; }

    public String getLabel() { return label; }
}
