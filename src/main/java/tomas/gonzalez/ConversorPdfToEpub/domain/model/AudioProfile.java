package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import java.util.UUID;

/**
 * Perfil de exportación de audio.
 * Define el formato y los parámetros de procesado de la salida.
 */
public class AudioProfile {

    private String id;
    private String name;
    private AudioOutputFormat format;
    private int bitrate;       // kbps (MP3/OGG)
    private int sampleRate;    // Hz
    private int channels;      // 1 = mono, 2 = estéreo
    private boolean normalizeLoudness;
    private boolean trimSilence;
    private int introSilenceMs;
    private int outroSilenceMs;

    public AudioProfile() {
        this.id = UUID.randomUUID().toString();
        this.format = AudioOutputFormat.WAV;
        this.bitrate = 128;
        this.sampleRate = 22050;
        this.channels = 1;
        this.normalizeLoudness = false;
        this.trimSilence = false;
        this.introSilenceMs = 0;
        this.outroSilenceMs = 0;
    }

    /** Perfil preconfigurado: WAV sin post-procesado (para pruebas rápidas). */
    public static AudioProfile rawWav() {
        AudioProfile p = new AudioProfile();
        p.name = "WAV sin procesar";
        p.format = AudioOutputFormat.WAV;
        return p;
    }

    /** Perfil preconfigurado: MP3 para móvil. */
    public static AudioProfile mp3Mobile() {
        AudioProfile p = new AudioProfile();
        p.name = "MP3 móvil";
        p.format = AudioOutputFormat.MP3;
        p.bitrate = 128;
        p.sampleRate = 22050;
        p.channels = 1;
        p.normalizeLoudness = true;
        return p;
    }

    // ── Getters y Setters ─────────────────────────────────────────────────────

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public AudioOutputFormat getFormat() { return format; }
    public void setFormat(AudioOutputFormat format) { this.format = format; }

    public int getBitrate() { return bitrate; }
    public void setBitrate(int bitrate) { this.bitrate = bitrate; }

    public int getSampleRate() { return sampleRate; }
    public void setSampleRate(int sampleRate) { this.sampleRate = sampleRate; }

    public int getChannels() { return channels; }
    public void setChannels(int channels) { this.channels = channels; }

    public boolean isNormalizeLoudness() { return normalizeLoudness; }
    public void setNormalizeLoudness(boolean normalizeLoudness) {
        this.normalizeLoudness = normalizeLoudness;
    }

    public boolean isTrimSilence() { return trimSilence; }
    public void setTrimSilence(boolean trimSilence) { this.trimSilence = trimSilence; }

    public int getIntroSilenceMs() { return introSilenceMs; }
    public void setIntroSilenceMs(int introSilenceMs) { this.introSilenceMs = introSilenceMs; }

    public int getOutroSilenceMs() { return outroSilenceMs; }
    public void setOutroSilenceMs(int outroSilenceMs) { this.outroSilenceMs = outroSilenceMs; }

    @Override
    public String toString() {
        return name != null ? name : format.getLabel();
    }
}
