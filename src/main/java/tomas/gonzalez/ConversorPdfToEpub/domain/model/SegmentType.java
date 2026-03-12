package tomas.gonzalez.ConversorPdfToEpub.domain.model;

public enum SegmentType {
    CHAPTER("Capítulo"),
    PARAGRAPH("Párrafo"),
    MANUAL("Manual"),
    AUDIO_NOTE("Apunte de audio");

    private final String label;

    SegmentType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
