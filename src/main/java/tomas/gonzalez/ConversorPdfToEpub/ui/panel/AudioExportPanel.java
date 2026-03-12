package tomas.gonzalez.ConversorPdfToEpub.ui.panel;

import tomas.gonzalez.ConversorPdfToEpub.application.job.JobManager;
import tomas.gonzalez.ConversorPdfToEpub.application.job.JobStatus;
import tomas.gonzalez.ConversorPdfToEpub.application.job.SynthesizeSegmentJob;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;
import tomas.gonzalez.ConversorPdfToEpub.infrastructure.tts.AudioArtifact;
import tomas.gonzalez.ConversorPdfToEpub.infrastructure.tts.FfmpegAudioAdapter;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.util.List;
import java.util.Objects;

/**
 * Panel principal de exportación a audio.
 *
 * Agrupa:
 *  - Segmentación del texto
 *  - Configuración de voz
 *  - Opciones de formato de salida
 *  - Botón de síntesis + barra de progreso
 *  - Resultado de jobs (completados / errores)
 */
public class AudioExportPanel extends JPanel {

    private BookProject currentProject;
    private final JobManager jobManager = new JobManager();

    // ── Sub-paneles ───────────────────────────────────────────────────────────
    private final SegmentationPanel segmentationPanel = new SegmentationPanel();
    private final VoiceProfilePanel voicePanel        = new VoiceProfilePanel();

    // ── Opciones de salida ────────────────────────────────────────────────────
    private final JComboBox<AudioOutputFormat> formatCombo =
            new JComboBox<>(AudioOutputFormat.values());
    private final JTextField outputDirField = new JTextField(30);
    private final JButton    browseBtn      = new JButton("…");

    // ── Control de síntesis ───────────────────────────────────────────────────
    private final JButton    synthesizeBtn  = new JButton("🔊 Sintetizar audio");
    private final JButton    cancelBtn      = new JButton("✖ Cancelar");
    private final JProgressBar progressBar  = new JProgressBar();
    private final JLabel     statusLabel    = new JLabel(" ");

    public AudioExportPanel() {
        setLayout(new BorderLayout(0, 6));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        add(buildTopArea(), BorderLayout.NORTH);
        add(segmentationPanel, BorderLayout.CENTER);
        add(buildBottomArea(), BorderLayout.SOUTH);

        synthesizeBtn.setEnabled(false);
        cancelBtn.setEnabled(false);

        segmentationPanel.setOnSegmentsChanged(() -> {
            boolean hasSeg = !segmentationPanel.getCurrentSegments().isEmpty();
            synthesizeBtn.setEnabled(hasSeg);
        });

        bindActions();
        setDefaultOutputDir();
    }

    // ── Construcción ──────────────────────────────────────────────────────────

    private JPanel buildTopArea() {
        JPanel top = new JPanel(new BorderLayout(0, 4));
        top.add(voicePanel, BorderLayout.NORTH);
        top.add(buildOutputRow(), BorderLayout.SOUTH);
        return top;
    }

    private JPanel buildOutputRow() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        p.setBorder(BorderFactory.createTitledBorder("Salida de audio"));
        p.add(new JLabel("Formato:"));
        formatCombo.setPreferredSize(new Dimension(140, 26));
        p.add(formatCombo);
        p.add(new JLabel("Carpeta:"));
        p.add(outputDirField);
        p.add(browseBtn);
        return p;
    }

    private JPanel buildBottomArea() {
        JPanel p = new JPanel(new BorderLayout(6, 4));
        p.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        synthesizeBtn.setFont(synthesizeBtn.getFont().deriveFont(Font.BOLD));
        buttons.add(synthesizeBtn);
        buttons.add(cancelBtn);

        progressBar.setStringPainted(true);
        progressBar.setString("");
        p.add(buttons, BorderLayout.WEST);
        p.add(progressBar, BorderLayout.CENTER);
        p.add(statusLabel, BorderLayout.SOUTH);
        return p;
    }

    private void bindActions() {
        browseBtn.addActionListener(e -> chooseOutputDir());
        synthesizeBtn.addActionListener(e -> startSynthesis());
        cancelBtn.addActionListener(e -> jobManager.cancelPending());

        formatCombo.addActionListener(e -> {
            AudioOutputFormat fmt = (AudioOutputFormat) formatCombo.getSelectedItem();
            if (fmt == AudioOutputFormat.MP3 && !FfmpegAudioAdapter.isAvailable()) {
                statusLabel.setText("⚠ FFmpeg no encontrado — se exportará WAV");
            } else {
                statusLabel.setText(" ");
            }
        });
    }

    // ── API pública ───────────────────────────────────────────────────────────

    public void setProject(BookProject project) {
        this.currentProject = project;
        segmentationPanel.setProject(project);
        synthesizeBtn.setEnabled(false);
    }

    // ── Lógica ───────────────────────────────────────────────────────────────

    private void startSynthesis() {
        List<TextSegment> segments = segmentationPanel.getCurrentSegments();
        if (segments.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Primero segmenta el texto.", "Sin segmentos", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String outDir = outputDirField.getText().strip();
        if (outDir.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Elige una carpeta de salida.", "Carpeta vacía", JOptionPane.WARNING_MESSAGE);
            return;
        }

        File outputDir = new File(outDir);
        File targetDir = new File(outputDir, resolveProjectFolderName(segments));
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            JOptionPane.showMessageDialog(this,
                "No se pudo crear la carpeta de salida:\n" + targetDir.getAbsolutePath(),
                "Error de escritura", JOptionPane.ERROR_MESSAGE);
            return;
        }

        VoiceProfile voice = voicePanel.buildProfile();
        AudioProfile audio = new AudioProfile();
        audio.setFormat((AudioOutputFormat) formatCombo.getSelectedItem());

        progressBar.setMaximum(segments.size());
        progressBar.setValue(0);
        progressBar.setString("0 / " + segments.size());
        synthesizeBtn.setEnabled(false);
        cancelBtn.setEnabled(true);
        statusLabel.setText("Sintetizando con " + jobManager.getEngineName() + "…");

        final int[] done = {0};

        jobManager.setCallbacks(
            (job, total) -> SwingUtilities.invokeLater(() -> {
                done[0]++;
                progressBar.setValue(done[0]);
                progressBar.setString(done[0] + " / " + total);
                String icon = job.getStatus() == JobStatus.DONE ? "✓" : "✗";
                statusLabel.setText(icon + " " + job.getSegment().getTitle());
            }),
            (results) -> SwingUtilities.invokeLater(() -> {
                synthesizeBtn.setEnabled(true);
                cancelBtn.setEnabled(false);
                long ok = results.stream().filter(AudioArtifact::exists).count();
                long fail = segments.size() - ok;
                progressBar.setString("Completado");

                if (fail > 0) {
                    String firstError = jobManager.getQueue().stream()
                        .filter(j -> j.getStatus() == JobStatus.FAILED)
                        .map(SynthesizeSegmentJob::getErrorMessage)
                        .filter(Objects::nonNull)
                        .map(String::strip)
                        .filter(s -> !s.isEmpty())
                        .findFirst()
                        .orElse("Error no detallado");

                    statusLabel.setText(String.format("✓ %d OK / %d error(es). Primer error: %s",
                        ok, fail, firstError));
                    JOptionPane.showMessageDialog(this,
                        "La síntesis terminó con errores.\n\n"
                            + "Correctos: " + ok + "\n"
                            + "Errores: " + fail + "\n\n"
                            + "Primer error:\n" + firstError,
                        "Síntesis con errores", JOptionPane.WARNING_MESSAGE);
                } else {
                    statusLabel.setText(String.format("✓ %d archivos generados en: %s",
                        ok, targetDir.getAbsolutePath()));
                }
            })
        );

        jobManager.submitAll(segments, voice, audio, targetDir);
    }

    private void chooseOutputDir() {
        JFileChooser fc = new JFileChooser(outputDirField.getText());
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fc.setDialogTitle("Carpeta de salida de audio");
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            outputDirField.setText(fc.getSelectedFile().getAbsolutePath());
        }
    }

    private void setDefaultOutputDir() {
        String defaultDir = System.getProperty("user.home") + File.separator + "Audios";
        outputDirField.setText(defaultDir);
    }

    private String resolveProjectFolderName(List<TextSegment> segments) {
        String candidate = null;

        if (currentProject != null && currentProject.getMetadata() != null) {
            candidate = currentProject.getMetadata().getTitle();
        }

        if ((candidate == null || candidate.isBlank()) && currentProject != null
                && currentProject.getSourcePdfPath() != null && !currentProject.getSourcePdfPath().isBlank()) {
            String sourcePath = currentProject.getSourcePdfPath();
            String baseName = new File(sourcePath).getName();
            int dot = baseName.lastIndexOf('.');
            candidate = dot > 0 ? baseName.substring(0, dot) : baseName;
        }

        if ((candidate == null || candidate.isBlank()) && !segments.isEmpty()) {
            candidate = segments.get(0).getProjectId();
        }

        if (candidate == null || candidate.isBlank()) {
            candidate = "proyecto_audio";
        }

        return sanitizeFileNamePart(candidate);
    }

    private String sanitizeFileNamePart(String value) {
        String cleaned = value
            .replaceAll("[\\\\/:*?\"<>|]", " ")
            .strip()
            .replaceAll("\\s+", "_")
            .replaceAll("_+", "_");

        if (cleaned.isBlank()) {
            return "proyecto_audio";
        }

        if (cleaned.length() > 80) {
            return cleaned.substring(0, 80);
        }

        return cleaned;
    }
}
