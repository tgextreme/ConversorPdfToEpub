package tomas.gonzalez.ConversorPdfToEpub.ui.panel;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;
import tomas.gonzalez.ConversorPdfToEpub.domain.segmentation.SegmentationEngine;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Panel de segmentación: permite configurar el perfil de corte de texto y
 * previsualizar los segmentos generados antes de la síntesis TTS.
 *
 * ┌─ Configuración de segmentación ──────────────────────────────────┐
 * │  Modo: [BY_CHAPTER ▼]  Máx. chars: [4000]  Fusionar cortos [✓] │
 * │                              [Segmentar →]                       │
 * ├───────────────────────────────────────────────────────────────────┤
 * │  Tabla de segmentos: Nº | Título | Chars | Duración est.         │
 * ├───────────────────────────────────────────────────────────────────┤
 * │  Total: N segmentos · X chars · ~HH:MM duración                   │
 * └───────────────────────────────────────────────────────────────────┘
 */
public class SegmentationPanel extends JPanel {

    private static final SplitMode[] SUPPORTED_MODES = {
            SplitMode.FULL_BOOK,
            SplitMode.BY_CHAPTER,
            SplitMode.BY_CHAR_COUNT,
            SplitMode.HYBRID
    };

    private BookProject currentProject;
    private List<TextSegment> currentSegments = new ArrayList<>();

    // ── Controles de configuración ────────────────────────────────────────────
    private final JComboBox<SplitMode>  modeCombo     = new JComboBox<>(SUPPORTED_MODES);
    private final JSpinner              maxCharsField = new JSpinner(new SpinnerNumberModel(4000, 100, 50000, 500));
    private final JCheckBox             mergeCheck    = new JCheckBox("Fusionar segmentos cortos", true);
    private final JButton               segmentBtn    = new JButton("Segmentar →");

    // ── Tabla de segmentos ────────────────────────────────────────────────────
    private final SegmentTableModel tableModel = new SegmentTableModel();
    private final JTable            table      = new JTable(tableModel);

    // ── Pie de resumen ────────────────────────────────────────────────────────
    private final JLabel summaryLabel = new JLabel(" ");

    /** Callback invocado cuando los segmentos cambian (para que MainFrame pueda usarlos). */
    private Runnable onSegmentsChanged;

    public SegmentationPanel() {
        setLayout(new BorderLayout(0, 6));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        add(buildConfigPanel(), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(summaryLabel, BorderLayout.SOUTH);
        configureTable();
        bindActions();
    }

    // ── Construcción ──────────────────────────────────────────────────────────

    private JPanel buildConfigPanel() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        p.setBorder(BorderFactory.createTitledBorder("Configuración de segmentación"));

        modeCombo.setPreferredSize(new Dimension(200, 26));
        maxCharsField.setPreferredSize(new Dimension(80, 26));

        p.add(new JLabel("Modo:"));
        p.add(modeCombo);
        p.add(new JLabel("Máx. chars:"));
        p.add(maxCharsField);
        p.add(mergeCheck);
        p.add(Box.createHorizontalStrut(16));
        p.add(segmentBtn);

        segmentBtn.setEnabled(false);
        return p;
    }

    private void configureTable() {
        table.setRowHeight(22);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setPreferredWidth(40);
        table.getColumnModel().getColumn(1).setPreferredWidth(320);
        table.getColumnModel().getColumn(2).setPreferredWidth(80);
        table.getColumnModel().getColumn(3).setPreferredWidth(90);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
    }

    private void bindActions() {
        modeCombo.addActionListener(e -> updateMaxCharsVisibility());
        segmentBtn.addActionListener(e -> runSegmentation());
        updateMaxCharsVisibility();
    }

    private void updateMaxCharsVisibility() {
        SplitMode mode = (SplitMode) modeCombo.getSelectedItem();
        boolean needsLimit = mode == SplitMode.FULL_BOOK
                || mode == SplitMode.BY_CHAR_COUNT
                || mode == SplitMode.HYBRID;
        maxCharsField.setEnabled(needsLimit);
        mergeCheck.setEnabled(mode == SplitMode.HYBRID);
    }

    // ── API pública ───────────────────────────────────────────────────────────

    public void setProject(BookProject project) {
        this.currentProject = project;
        this.currentSegments = new ArrayList<>();
        tableModel.setSegments(currentSegments);
        summaryLabel.setText(" ");
        segmentBtn.setEnabled(project != null && !project.getChapters().isEmpty());
    }

    public List<TextSegment> getCurrentSegments() {
        return List.copyOf(currentSegments);
    }

    public SegmentationProfile buildProfile() {
        SegmentationProfile p = new SegmentationProfile();
        p.setSplitMode((SplitMode) modeCombo.getSelectedItem());
        p.setMaxChars((Integer) maxCharsField.getValue());
        p.setMergeShortSegments(mergeCheck.isSelected());
        return p;
    }

    public void setOnSegmentsChanged(Runnable callback) {
        this.onSegmentsChanged = callback;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────

    private void runSegmentation() {
        if (currentProject == null) return;
        try {
            SegmentationProfile profile = buildProfile();
            SegmentationEngine engine = new SegmentationEngine();
            currentSegments = engine.segment(currentProject, profile);
            tableModel.setSegments(currentSegments);
            updateSummary();

            if (currentSegments.isEmpty()) {
                summaryLabel.setText("0 segmentos — no hay bloques legibles para TTS (párrafos, listas, citas, títulos). ");
                JOptionPane.showMessageDialog(this,
                        "No se pudo generar ningún segmento legible para audio.\n"
                                + "Revisa la estructura detectada o cambia el modo de segmentación.",
                        "Sin segmentos", JOptionPane.WARNING_MESSAGE);
            }
            if (onSegmentsChanged != null) onSegmentsChanged.run();
        } catch (Exception ex) {
            summaryLabel.setText("Error al segmentar: " + ex.getMessage());
            JOptionPane.showMessageDialog(this,
                    "Error al segmentar: " + ex.getMessage(),
                    "Segmentación", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateSummary() {
        int n = currentSegments.size();
        int chars = SegmentationEngine.totalChars(currentSegments);
        String dur = SegmentationEngine.formatTotalDuration(currentSegments);
        summaryLabel.setText(String.format("%d segmentos · %,d caracteres · ~%s duración estimada", n, chars, dur));
    }

    // ── Modelo de tabla ───────────────────────────────────────────────────────

    private static class SegmentTableModel extends AbstractTableModel {
        private static final String[] COLS = {"Nº", "Título", "Chars", "Duración est."};
        private List<TextSegment> segments = new ArrayList<>();

        void setSegments(List<TextSegment> segments) {
            this.segments = segments;
            fireTableDataChanged();
        }

        @Override public int getRowCount() { return segments.size(); }
        @Override public int getColumnCount() { return COLS.length; }
        @Override public String getColumnName(int col) { return COLS[col]; }

        @Override
        public Object getValueAt(int row, int col) {
            TextSegment s = segments.get(row);
            return switch (col) {
                case 0 -> s.getOrderIndex() + 1;
                case 1 -> s.getTitle();
                case 2 -> s.getCharCount();
                case 3 -> s.getFormattedDuration();
                default -> "";
            };
        }
    }
}
