package tomas.gonzalez.ConversorPdfToEpub.application.job;

/**
 * Estado de un job de procesamiento de audio.
 */
public enum JobStatus {
    PENDING("Pendiente"),
    RUNNING("Procesando"),
    DONE("Completado"),
    FAILED("Error"),
    CANCELLED("Cancelado");

    private final String label;

    JobStatus(String label) {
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
