package tomas.gonzalez.ConversorPdfToEpub.ui.panel;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.VoiceProfile;
import tomas.gonzalez.ConversorPdfToEpub.infrastructure.tts.WindowsSapiTtsEngine;

import javax.swing.*;
import java.awt.*;
import java.util.List;

/**
 * Panel de configuración de voz TTS.
 *
 * ┌─ Configuración de voz ─────────────────────────────────────────────┐
 * │  Motor: [SAPI ▼]   Voz: [Microsoft Helena ▼]  [↺ Refrescar voces] │
 * │  Velocidad: [──●──────]  Tono: [──●──────]  Volumen: [──────●──]   │
 * └────────────────────────────────────────────────────────────────────┘
 */
public class VoiceProfilePanel extends JPanel {

    private final JComboBox<String> engineCombo = new JComboBox<>(new String[]{"SAPI (Windows)"});
    private final JComboBox<String> voiceCombo  = new JComboBox<>();
    private final JButton           refreshBtn  = new JButton("↺");

    private final JSlider rateSlider   = new JSlider(5, 20, 10);  // 0.5–2.0 × 10
    private final JSlider pitchSlider  = new JSlider(-10, 10, 0);
    private final JSlider volumeSlider = new JSlider(0, 100, 100);

    private final JLabel rateLabel   = new JLabel("1.0×");
    private final JLabel pitchLabel  = new JLabel("0");
    private final JLabel volumeLabel = new JLabel("100");

    public VoiceProfilePanel() {
        setLayout(new BorderLayout(0, 4));
        setBorder(BorderFactory.createTitledBorder("Configuración de voz"));
        add(buildTopRow(), BorderLayout.NORTH);
        add(buildSlidersPanel(), BorderLayout.CENTER);
        bindActions();
        loadVoicesAsync();
    }

    // ── Construcción ──────────────────────────────────────────────────────────

    private JPanel buildTopRow() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        p.add(new JLabel("Motor:"));
        engineCombo.setPreferredSize(new Dimension(130, 26));
        p.add(engineCombo);
        p.add(new JLabel("Voz:"));
        voiceCombo.setPreferredSize(new Dimension(220, 26));
        p.add(voiceCombo);
        refreshBtn.setToolTipText("Refrescar lista de voces instaladas");
        p.add(refreshBtn);
        return p;
    }

    private JPanel buildSlidersPanel() {
        JPanel p = new JPanel(new GridLayout(3, 3, 8, 4));
        p.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

        configureSlider(rateSlider);
        configureSlider(pitchSlider);
        configureSlider(volumeSlider);

        p.add(new JLabel("Velocidad:"));
        p.add(rateSlider);
        p.add(rateLabel);

        p.add(new JLabel("Tono:"));
        p.add(pitchSlider);
        p.add(pitchLabel);

        p.add(new JLabel("Volumen:"));
        p.add(volumeSlider);
        p.add(volumeLabel);

        return p;
    }

    private void configureSlider(JSlider slider) {
        slider.setPaintTicks(true);
        slider.setSnapToTicks(false);
    }

    private void bindActions() {
        rateSlider.addChangeListener(e ->
                rateLabel.setText(String.format("%.1f×", rateSlider.getValue() / 10.0)));
        pitchSlider.addChangeListener(e ->
                pitchLabel.setText(String.valueOf(pitchSlider.getValue())));
        volumeSlider.addChangeListener(e ->
                volumeLabel.setText(String.valueOf(volumeSlider.getValue())));

        refreshBtn.addActionListener(e -> loadVoicesAsync());
    }

    // ── Carga de voces ────────────────────────────────────────────────────────

    private void loadVoicesAsync() {
        voiceCombo.removeAllItems();
        voiceCombo.addItem("Cargando voces…");
        voiceCombo.setEnabled(false);

        SwingWorker<List<String>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<String> doInBackground() {
                return new WindowsSapiTtsEngine().listVoices();
            }

            @Override
            protected void done() {
                try {
                    List<String> voices = get();
                    voiceCombo.removeAllItems();
                    if (voices.isEmpty()) {
                        voiceCombo.addItem("(sin voces instaladas)");
                    } else {
                        for (String v : voices) voiceCombo.addItem(v);
                    }
                } catch (Exception e) {
                    voiceCombo.removeAllItems();
                    voiceCombo.addItem("(error al cargar voces)");
                } finally {
                    voiceCombo.setEnabled(true);
                }
            }
        };
        worker.execute();
    }

    // ── API pública ───────────────────────────────────────────────────────────

    /** Construye un VoiceProfile con los valores actuales del panel. */
    public VoiceProfile buildProfile() {
        VoiceProfile p = new VoiceProfile();
        p.setEngineType("SAPI");
        Object selected = voiceCombo.getSelectedItem();
        if (selected != null && !selected.toString().startsWith("(")) {
            p.setVoiceId(selected.toString());
        }
        p.setRate(rateSlider.getValue() / 10.0f);
        p.setPitch(pitchSlider.getValue());
        p.setVolume(volumeSlider.getValue());
        return p;
    }

    /** Carga un perfil existente en los controles del panel. */
    public void loadProfile(VoiceProfile profile) {
        if (profile == null) return;
        if (profile.getVoiceId() != null) {
            for (int i = 0; i < voiceCombo.getItemCount(); i++) {
                if (profile.getVoiceId().equals(voiceCombo.getItemAt(i))) {
                    voiceCombo.setSelectedIndex(i);
                    break;
                }
            }
        }
        rateSlider.setValue(Math.round(profile.getRate() * 10));
        pitchSlider.setValue(Math.round(profile.getPitch()));
        volumeSlider.setValue(Math.round(profile.getVolume()));
    }
}
