package tomas.gonzalez.ConversorPdfToEpub.infrastructure.tts;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.AudioOutputFormat;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.TextSegment;

import java.io.File;

/**
 * Representa el archivo de audio producido por un motor TTS para un segmento.
 */
public class AudioArtifact {

    private final File file;
    private final TextSegment segment;
    private final AudioOutputFormat format;
    private double durationSeconds;

    public AudioArtifact(File file, TextSegment segment, AudioOutputFormat format) {
        this.file = file;
        this.segment = segment;
        this.format = format;
        this.durationSeconds = segment != null ? segment.getEstimatedDuration() : 0;
    }

    public File getFile() { return file; }
    public TextSegment getSegment() { return segment; }
    public AudioOutputFormat getFormat() { return format; }

    public double getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(double durationSeconds) { this.durationSeconds = durationSeconds; }

    public boolean exists() { return file != null && file.exists(); }

    @Override
    public String toString() {
        return file != null ? file.getName() : "(sin archivo)";
    }
}
