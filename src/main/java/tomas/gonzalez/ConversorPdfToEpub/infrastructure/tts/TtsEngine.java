package tomas.gonzalez.ConversorPdfToEpub.infrastructure.tts;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.AudioProfile;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.TextSegment;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.VoiceProfile;

import java.io.IOException;
import java.util.List;

/**
 * Interfaz común a todos los motores de síntesis de voz.
 */
public interface TtsEngine {

    /**
     * Sintetiza el contenido de un segmento y lo escribe en un archivo de audio.
     *
     * @param segment    segmento de texto a sintetizar
     * @param voice      perfil de voz (motor, velocidad, tono, etc.)
     * @param audio      perfil de audio de salida (formato, bitrate, etc.)
     * @param outputDir  directorio donde se escribirá el archivo generado
     * @return artefacto con la referencia al archivo generado y metadatos
     * @throws IOException si falla la síntesis o la escritura del archivo
     */
    AudioArtifact synthesize(TextSegment segment, VoiceProfile voice,
                             AudioProfile audio, java.io.File outputDir) throws IOException;

    /**
     * Lista las voces disponibles en el motor actual.
     *
     * @return lista de nombres de voces instaladas/disponibles
     */
    List<String> listVoices();

    /**
     * Indica si el motor soporta una capacidad concreta.
     * Capacidades reconocidas: "pitch", "rate", "ssml", "batch", "streaming".
     */
    boolean supports(String capability);

    /** Nombre legible del motor (ej. "Windows SAPI", "Edge TTS"). */
    String getEngineName();
}
