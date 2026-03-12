package tomas.gonzalez.ConversorPdfToEpub.infrastructure.tts;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.AudioOutputFormat;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.AudioProfile;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.TextSegment;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.VoiceProfile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Motor TTS usando Windows SAPI a través de PowerShell.
 *
 * La síntesis se hace en dos pasos:
 *  1. Se invoca PowerShell con System.Speech para generar un WAV.
 *  2. Si el perfil pide MP3/OGG, se delega a FfmpegAudioAdapter para la conversión.
 *
 * Para las voces instaladas se usa también PowerShell:
 *  Add-Type -AssemblyName System.Speech; ...GetInstalledVoices()...
 */
public class WindowsSapiTtsEngine implements TtsEngine {

    private static final Set<String> CAPABILITIES = Set.of("rate", "pitch", "volume");

    @Override
    public AudioArtifact synthesize(TextSegment segment, VoiceProfile voice,
                                    AudioProfile audio, File outputDir) throws IOException {
        outputDir.mkdirs();

        String projectName = sanitizeName(segment.getProjectId());
        int segmentNumber = Math.max(1, segment.getOrderIndex() + 1);
        String safeName = projectName + "_segmento" + segmentNumber;

        File wavFile = new File(outputDir, safeName + ".wav");

        // Escribir el texto a un archivo temporal para evitar problemas de codificación en la línea de comandos
        File textFile = File.createTempFile("tts_", ".txt");
        try {
            Files.writeString(textFile.toPath(), segment.getContent(), StandardCharsets.UTF_8);

            String ps = buildPowerShellScript(voice, wavFile, textFile);
            runPowerShell(ps);
        } finally {
            textFile.delete();
        }

        if (!wavFile.exists()) {
            throw new IOException("SAPI no generó el archivo: " + wavFile.getAbsolutePath());
        }

        // Si el perfil pide MP3 y FFmpeg está disponible, convertir
        File outputFile = wavFile;
        if (audio.getFormat() == AudioOutputFormat.MP3) {
            File mp3 = new File(outputDir, safeName + ".mp3");
            if (FfmpegAudioAdapter.isAvailable()) {
                FfmpegAudioAdapter.convertToMp3(wavFile, mp3, audio);
                wavFile.delete();
                outputFile = mp3;
            }
            // Si FFmpeg no está, simplemente se deja el WAV
        }

        return new AudioArtifact(outputFile, segment,
                outputFile.getName().endsWith(".mp3") ? AudioOutputFormat.MP3 : AudioOutputFormat.WAV);
    }

    private String sanitizeName(String value) {
        String base = (value == null ? "" : value)
                .replaceAll("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ_ ]", " ")
                .strip()
                .replaceAll("\\s+", "_")
                .replaceAll("_+", "_");

        if (base.isBlank()) {
            return "audio";
        }

        if (base.length() > 80) {
            return base.substring(0, 80);
        }

        return base;
    }

    @Override
    public List<String> listVoices() {
                LinkedHashSet<String> voices = new LinkedHashSet<>();

                String sapiPs = """
                Add-Type -AssemblyName System.Speech
                $s = New-Object System.Speech.Synthesis.SpeechSynthesizer
                $s.GetInstalledVoices() | ForEach-Object { $_.VoiceInfo.Name }
                $s.Dispose()
                """;
        try {
                        String output = runPowerShellCapture(sapiPs);
                        for (String line : output.split("\r?\n")) {
                                String v = line.strip();
                                if (!v.isEmpty()) voices.add(v);
                        }
                } catch (Exception ignored) {
                        // Fallback debajo
                }

                String registryPs = """
                                $paths = @(
                                    'HKLM:\\SOFTWARE\\Microsoft\\Speech\\Voices\\Tokens',
                                    'HKLM:\\SOFTWARE\\Microsoft\\Speech_OneCore\\Voices\\Tokens'
                                )
                                foreach ($p in $paths) {
                                    if (Test-Path $p) {
                                        Get-ChildItem $p | ForEach-Object {
                                            try {
                                                $name = (Get-ItemProperty $_.PSPath).'(default)'
                                                if (-not $name) { $name = (Get-ItemProperty $_.PSPath).Name }
                                                if (-not $name) { $name = $_.PSChildName }
                                                if ($name) { $name }
                                            } catch {}
                                        }
                                    }
                                }
                                """;
                try {
                        String output = runPowerShellCapture(registryPs);
            for (String line : output.split("\r?\n")) {
                String v = line.strip();
                                if (!v.isEmpty()) voices.add(v);
            }
                } catch (Exception ignored) {
                        // Sin más fallback
        }

                return new ArrayList<>(voices);
    }

    @Override
    public boolean supports(String capability) {
        return CAPABILITIES.contains(capability.toLowerCase());
    }

    @Override
    public String getEngineName() {
        return "Windows SAPI";
    }

    // ── Construcción del script PowerShell ───────────────────────────────────

    private String buildPowerShellScript(VoiceProfile voice, File wavFile, File textFile) {
        // Rate SAPI: -10 (lento) a +10 (rápido). Nuestra rate es 0.5-2.0 centrada en 1.0.
        int sapiRate = Math.round((voice.getRate() - 1.0f) * 10f);
        sapiRate = Math.max(-10, Math.min(10, sapiRate));

        int sapiVolume = Math.round(voice.getVolume());
        sapiVolume = Math.max(0, Math.min(100, sapiVolume));

        String wavPath = wavFile.getAbsolutePath().replace("\\", "\\\\");
        String txtPath = textFile.getAbsolutePath().replace("\\", "\\\\");

        StringBuilder sb = new StringBuilder();
        sb.append("Add-Type -AssemblyName System.Speech\n");
        sb.append("$s = New-Object System.Speech.Synthesis.SpeechSynthesizer\n");
        sb.append("$s.Rate = ").append(sapiRate).append("\n");
        sb.append("$s.Volume = ").append(sapiVolume).append("\n");

        if (voice.getVoiceId() != null && !voice.getVoiceId().isBlank()) {
            String escapedVoice = voice.getVoiceId().replace("'", "''");
            sb.append("try { $s.SelectVoice('").append(escapedVoice).append("') } catch {}\n");
        }

        sb.append("$s.SetOutputToWaveFile('").append(wavPath).append("')\n");
        sb.append("$text = [System.IO.File]::ReadAllText('").append(txtPath)
                .append("', [System.Text.Encoding]::UTF8)\n");
        sb.append("$s.Speak($text)\n");
        sb.append("$s.Dispose()\n");

        return sb.toString();
    }

    // ── Ejecución de PowerShell ───────────────────────────────────────────────

    private void runPowerShell(String script) throws IOException {
        File scriptFile = writeTempScript(script);
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    "powershell.exe", "-NonInteractive", "-NoProfile",
                    "-ExecutionPolicy", "Bypass",
                    "-File", scriptFile.getAbsolutePath()
            );
            pb.redirectErrorStream(true);
            Process process = pb.start();
            try {
                int exitCode = process.waitFor();
                if (exitCode != 0) {
                    String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                    throw new IOException("PowerShell SAPI falló (código " + exitCode + "): " + out.strip());
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Síntesis interrumpida", e);
            }
        } finally {
            scriptFile.delete();
        }
    }

    private String runPowerShellCapture(String script) throws IOException, InterruptedException {
        File scriptFile = writeTempScript(script);
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    "powershell.exe", "-NonInteractive", "-NoProfile",
                    "-ExecutionPolicy", "Bypass",
                    "-File", scriptFile.getAbsolutePath()
            );
            pb.redirectErrorStream(false);
            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            process.waitFor();
            return output;
        } finally {
            scriptFile.delete();
        }
    }

    private File writeTempScript(String script) throws IOException {
        File f = File.createTempFile("sapi_", ".ps1");
        Files.writeString(f.toPath(), script, StandardCharsets.UTF_8);
        return f;
    }
}
