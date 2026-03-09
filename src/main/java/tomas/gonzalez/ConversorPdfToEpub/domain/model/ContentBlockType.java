package tomas.gonzalez.ConversorPdfToEpub.domain.model;

public enum ContentBlockType {

    HEADING_1("H1"),
    HEADING_2("H2"),
    HEADING_3("H3"),
    PARAGRAPH("Párrafo"),
    IMAGE("Imagen"),
    QUOTE("Cita"),
    LIST("Lista"),
    TABLE("Tabla"),
    PAGE_BREAK("Salto de página"),
    FOOTNOTE("Nota al pie"),
    UNKNOWN("Desconocido");

    private final String label;

    ContentBlockType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
