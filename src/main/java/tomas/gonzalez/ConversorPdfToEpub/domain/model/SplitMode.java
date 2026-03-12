package tomas.gonzalez.ConversorPdfToEpub.domain.model;

public enum SplitMode {
    FULL_BOOK("Libro completo"),
    BY_CHAPTER("Por capítulo"),
    BY_HEADING("Por subtítulo"),
    BY_PARAGRAPH("Por párrafo"),
    BY_CHAR_COUNT("Por límite de caracteres"),
    BY_WORD_COUNT("Por límite de palabras"),
    BY_DURATION("Por duración estimada"),
    MANUAL("Manual"),
    HYBRID("Híbrido (capítulo + caracteres)");

    private final String label;

    SplitMode(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
