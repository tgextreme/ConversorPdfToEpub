package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import java.util.UUID;

/**
 * Perfil de voz para síntesis TTS.
 * Almacena la configuración de un motor y voz concretos.
 */
public class VoiceProfile {

    private String id;
    private String name;
    /** Nombre del motor: SAPI, EDGE, OPENAI, AZURE, GOOGLE, PIPER */
    private String engineType;
    /** Identificador de la voz dentro del motor (nombre o ID). */
    private String voiceId;
    private String language;
    /** Velocidad de habla: 0.5 (muy lento) a 2.0 (muy rápido). Valor normal = 1.0 */
    private float rate;
    /** Tono: -10 a +10 en SAPI; porcentaje en otros motores. */
    private float pitch;
    /** Volumen: 0 a 100. */
    private float volume;
    private boolean ssmlEnabled;

    public VoiceProfile() {
        this.id = UUID.randomUUID().toString();
        this.engineType = "SAPI";
        this.language = "es-ES";
        this.rate = 1.0f;
        this.pitch = 0f;
        this.volume = 100f;
        this.ssmlEnabled = false;
    }

    /** Perfil preconfigurado para narración neutra en español. */
    public static VoiceProfile neutralSpanish() {
        VoiceProfile p = new VoiceProfile();
        p.name = "Narración neutra (ES)";
        p.language = "es-ES";
        p.rate = 1.0f;
        return p;
    }

    /** Perfil preconfigurado para repaso rápido. */
    public static VoiceProfile fastReview() {
        VoiceProfile p = new VoiceProfile();
        p.name = "Repaso rápido";
        p.language = "es-ES";
        p.rate = 1.4f;
        return p;
    }

    // ── Getters y Setters ─────────────────────────────────────────────────────

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEngineType() { return engineType; }
    public void setEngineType(String engineType) { this.engineType = engineType; }

    public String getVoiceId() { return voiceId; }
    public void setVoiceId(String voiceId) { this.voiceId = voiceId; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public float getRate() { return rate; }
    public void setRate(float rate) { this.rate = Math.max(0.5f, Math.min(2.0f, rate)); }

    public float getPitch() { return pitch; }
    public void setPitch(float pitch) { this.pitch = pitch; }

    public float getVolume() { return volume; }
    public void setVolume(float volume) { this.volume = Math.max(0f, Math.min(100f, volume)); }

    public boolean isSsmlEnabled() { return ssmlEnabled; }
    public void setSsmlEnabled(boolean ssmlEnabled) { this.ssmlEnabled = ssmlEnabled; }

    @Override
    public String toString() {
        return name != null ? name : (engineType + " / " + (voiceId != null ? voiceId : "default"));
    }
}
