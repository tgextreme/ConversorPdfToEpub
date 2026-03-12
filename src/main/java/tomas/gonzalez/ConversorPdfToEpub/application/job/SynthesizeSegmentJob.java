package tomas.gonzalez.ConversorPdfToEpub.application.job;

import tomas.gonzalez.ConversorPdfToEpub.infrastructure.tts.AudioArtifact;

import java.util.function.Consumer;

/**
 * Job de síntesis de un único segmento de texto.
 * Se ejecuta en un hilo del JobManager.
 */
public class SynthesizeSegmentJob {

    private final String id;
    private final tomas.gonzalez.ConversorPdfToEpub.domain.model.TextSegment segment;
    private final tomas.gonzalez.ConversorPdfToEpub.domain.model.VoiceProfile voice;
    private final tomas.gonzalez.ConversorPdfToEpub.domain.model.AudioProfile audio;
    private final java.io.File outputDir;

    private volatile JobStatus status = JobStatus.PENDING;
    private volatile AudioArtifact result;
    private volatile String errorMessage;

    /** Callback invocado cuando el job termina (DONE o FAILED), en el hilo del worker. */
    private Consumer<SynthesizeSegmentJob> onComplete;

    public SynthesizeSegmentJob(
            tomas.gonzalez.ConversorPdfToEpub.domain.model.TextSegment segment,
            tomas.gonzalez.ConversorPdfToEpub.domain.model.VoiceProfile voice,
            tomas.gonzalez.ConversorPdfToEpub.domain.model.AudioProfile audio,
            java.io.File outputDir) {
        this.id = java.util.UUID.randomUUID().toString();
        this.segment = segment;
        this.voice = voice;
        this.audio = audio;
        this.outputDir = outputDir;
    }

    public String getId() { return id; }
    public tomas.gonzalez.ConversorPdfToEpub.domain.model.TextSegment getSegment() { return segment; }
    public JobStatus getStatus() { return status; }
    public AudioArtifact getResult() { return result; }
    public String getErrorMessage() { return errorMessage; }

    public void setOnComplete(Consumer<SynthesizeSegmentJob> onComplete) {
        this.onComplete = onComplete;
    }

    /**
     * Ejecuta la síntesis. Llamado internamente por el JobManager.
     * No invocar desde el EDT.
     */
    void execute(tomas.gonzalez.ConversorPdfToEpub.infrastructure.tts.TtsEngine engine) {
        status = JobStatus.RUNNING;
        try {
            result = engine.synthesize(segment, voice, audio, outputDir);
            status = JobStatus.DONE;
        } catch (Exception e) {
            status = JobStatus.FAILED;
            errorMessage = e.getMessage();
        } finally {
            if (onComplete != null) onComplete.accept(this);
        }
    }

    void cancel() {
        if (status == JobStatus.PENDING) status = JobStatus.CANCELLED;
    }

    @Override
    public String toString() {
        return "Job[" + segment.getOrderIndex() + " " + segment.getTitle() + " → " + status + "]";
    }
}
