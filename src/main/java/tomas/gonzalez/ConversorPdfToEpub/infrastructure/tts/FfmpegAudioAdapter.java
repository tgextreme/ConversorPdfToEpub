package tomas.gonzalez.ConversorPdfToEpub.infrastructure.tts;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.AudioOutputFormat;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.AudioProfile;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Adaptador para FFmpeg: convierte archivos WAV a otros formatos y une pistas.
 *
 * FFmpeg debe estar instalado en el PATH del sistema. Si no está disponible,
 * {@link #isAvailable()} devuelve false y las conversiones se omiten silenciosamente.
 */
public class FfmpegAudioAdapter {

    private FfmpegAudioAdapter() {}

    /** Comprueba si FFmpeg está en el PATH. */
    public static boolean isAvailable() {
        try {
            Process p = new ProcessBuilder("ffmpeg", "-version")
                    .redirectErrorStream(true).start();
            p.waitFor();
            return p.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Convierte un WAV a MP3 usando FFmpeg.
     *
     * @param input  archivo WAV de entrada
     * @param output archivo MP3 de salida
     * @param audio  perfil con bitrate y sampleRate
     */
    public static void convertToMp3(File input, File output, AudioProfile audio) throws IOException {
        List<String> cmd = new ArrayList<>(List.of(
                "ffmpeg", "-y", "-i", input.getAbsolutePath(),
                "-ar", String.valueOf(audio.getSampleRate()),
                "-ac", String.valueOf(audio.getChannels()),
                "-b:a", audio.getBitrate() + "k",
                output.getAbsolutePath()
        ));
        runFfmpeg(cmd);
    }

    /**
     * Une múltiples archivos de audio en uno solo (concatenación simple).
     *
     * @param inputs   lista de archivos a unir en orden
     * @param output   archivo de salida
     * @throws IOException si FFmpeg falla
     */
    public static void joinAudios(List<File> inputs, File output) throws IOException {
        // Crear archivo de lista para el filtro concat de FFmpeg
        File listFile = File.createTempFile("ffmpeg_concat_", ".txt");
        try {
            StringBuilder sb = new StringBuilder();
            for (File f : inputs) {
                sb.append("file '").append(f.getAbsolutePath().replace("'", "'\\''")).append("'\n");
            }
            java.nio.file.Files.writeString(listFile.toPath(), sb.toString(),
                    java.nio.charset.StandardCharsets.UTF_8);

            List<String> cmd = List.of(
                    "ffmpeg", "-y",
                    "-f", "concat", "-safe", "0",
                    "-i", listFile.getAbsolutePath(),
                    "-c", "copy",
                    output.getAbsolutePath()
            );
            runFfmpeg(cmd);
        } finally {
            listFile.delete();
        }
    }

    private static void runFfmpeg(List<String> cmd) throws IOException {
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
            Process p = pb.start();
            int exit = p.waitFor();
            if (exit != 0) {
                String out = new String(p.getInputStream().readAllBytes());
                throw new IOException("FFmpeg falló (código " + exit + "): " + out.strip());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("FFmpeg interrumpido", e);
        }
    }
}
