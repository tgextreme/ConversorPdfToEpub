package tomas.gonzalez.ConversorPdfToEpub.ui.panel;

import tomas.gonzalez.ConversorPdfToEpub.domain.analyzer.HeaderFooterAnalyzer;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.BookProject;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.HeaderFooterPattern;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.PatternPosition;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Panel completo de gestión de encabezados y pies de página.
 *
 * <pre>
 * ┌─────────────────────────────────────────────────────────────────────┐
 * │  [Buscar: ___________________] [☑ Regex] [Buscar] [Limpiar texto]   │
 * ├─────────────────────────────────────┬───────────────────────────────┤
 * │  Tabla de patrones detectados       │  Vista previa de ocurrencias  │
 * │  [✓][Posición][Págs.][%][Tipo][Txt] │  Pág. 1 → «texto»             │
 * │  ...                                │  ...                          │
 * ├─────────────────────────────────────┴───────────────────────────────┤
 * │  [+ Añadir regex] [✕ Eliminar] [Marcar todos] [Desmarcar]           │
 * │                                     [Limpiar y re-analizar →]       │
 * └─────────────────────────────────────────────────────────────────────┘
 * </pre>
 */
public class HeaderFooterPanel extends JPanel {

    // ── Estado ───────────────────────────────────────────────────────────────
    private BookProject currentProject;
    private final HeaderFooterAnalyzer hfAnalyzer;
    private Runnable onReanalyzed;

    // ── Tabla ────────────────────────────────────────────────────────────────
    private final PatternTableModel tableModel = new PatternTableModel();
    private final JTable table = new JTable(tableModel);
    private TableRowSorter<PatternTableModel> rowSorter;

    // ── Búsqueda ─────────────────────────────────────────────────────────────
    private final JTextField searchField   = new JTextField(22);
    private final JCheckBox  regexCheck    = new JCheckBox("Regex");
    private final JButton    searchBtn     = new JButton("Buscar");
    private final JButton    clearSearchBtn = new JButton("✕");

    // ── Vista previa ─────────────────────────────────────────────────────────
    private final JTextArea previewArea = new JTextArea();

    // ── Botones de acción ────────────────────────────────────────────────────
    private final JButton addRegexBtn    = new JButton("+ Añadir patrón regex");
    private final JButton removeBtn      = new JButton("Eliminar seleccionado");
    private final JButton selectAllBtn   = new JButton("Marcar todos");
    private final JButton deselectAllBtn = new JButton("Desmarcar todos");
    private final JButton cleanBtn       = new JButton("Limpiar y re-analizar →");

    // ── Info ─────────────────────────────────────────────────────────────────
    private final JLabel statsLabel = new JLabel(" ");

    public HeaderFooterPanel(HeaderFooterAnalyzer analyzer) {
        this.hfAnalyzer = analyzer;
        setLayout(new BorderLayout(4, 4));
        setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        buildUi();
        updateButtonStates();
    }

    // ── Construcción del UI ──────────────────────────────────────────────────

    private void buildUi() {
        add(buildSearchBar(), BorderLayout.NORTH);
        add(buildCenter(),    BorderLayout.CENTER);
        add(buildActionBar(), BorderLayout.SOUTH);
    }

    private JPanel buildSearchBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 4));
        bar.setBorder(BorderFactory.createTitledBorder("Buscar texto / patrón en todas las páginas"));

        clearSearchBtn.setToolTipText("Limpiar texto de búsqueda");
        clearSearchBtn.addActionListener(e -> {
            searchField.setText("");
            previewArea.setText("");
        });

        searchBtn.addActionListener(e -> runSearch());
        searchField.addActionListener(e -> runSearch());

        bar.add(new JLabel("Buscar:"));
        bar.add(searchField);
        bar.add(regexCheck);
        bar.add(searchBtn);
        bar.add(clearSearchBtn);
        return bar;
    }

    private JSplitPane buildCenter() {
        // ── Tabla de patrones ──────────────────────────────────────────────
        configureTable();

        JPanel tablePanel = new JPanel(new BorderLayout());
        tablePanel.setBorder(BorderFactory.createTitledBorder(
                "Patrones detectados  (doble clic → previsualizar)"));

        // Filtro de tabla por texto
        rowSorter = new TableRowSorter<>(tableModel);
        table.setRowSorter(rowSorter);

        statsLabel.setForeground(Color.GRAY);
        statsLabel.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 0));

        tablePanel.add(statsLabel,         BorderLayout.NORTH);
        tablePanel.add(new JScrollPane(table), BorderLayout.CENTER);

        // ── Vista previa ───────────────────────────────────────────────────
        previewArea.setEditable(false);
        previewArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        previewArea.setLineWrap(true);
        previewArea.setWrapStyleWord(true);

        JPanel previewPanel = new JPanel(new BorderLayout());
        previewPanel.setBorder(BorderFactory.createTitledBorder("Vista previa de ocurrencias"));
        previewPanel.add(new JScrollPane(previewArea), BorderLayout.CENTER);
        previewPanel.setPreferredSize(new Dimension(330, 0));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tablePanel, previewPanel);
        split.setResizeWeight(0.65);
        split.setOneTouchExpandable(true);
        return split;
    }

    private void configureTable() {
        table.setRowHeight(22);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // Columna checkbox
        table.getColumnModel().getColumn(PatternTableModel.COL_ENABLED).setPreferredWidth(45);
        table.getColumnModel().getColumn(PatternTableModel.COL_ENABLED).setMaxWidth(50);
        table.getColumnModel().getColumn(PatternTableModel.COL_POSITION).setPreferredWidth(100);
        table.getColumnModel().getColumn(PatternTableModel.COL_FREQ).setPreferredWidth(65);
        table.getColumnModel().getColumn(PatternTableModel.COL_PERCENT).setPreferredWidth(45);
        table.getColumnModel().getColumn(PatternTableModel.COL_TYPE).setPreferredWidth(60);
        table.getColumnModel().getColumn(PatternTableModel.COL_TEXT).setPreferredWidth(400);

        // Selección → mostrar ocurrencias
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) showOccurrencesForSelected();
        });

        // Doble clic → también mostrar (redundante pero explícito)
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) showOccurrencesForSelected();
            }
        });
    }

    private JPanel buildActionBar() {
        JPanel bar = new JPanel(new BorderLayout(6, 0));
        bar.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        addRegexBtn.setToolTipText("Añade un patrón de expresión regular personalizado");
        removeBtn  .setToolTipText("Elimina el patrón seleccionado de la lista");

        addRegexBtn.addActionListener(e -> addCustomPattern());
        removeBtn  .addActionListener(e -> removeSelected());
        selectAllBtn  .addActionListener(e -> setAllEnabled(true));
        deselectAllBtn.addActionListener(e -> setAllEnabled(false));

        left.add(addRegexBtn);
        left.add(removeBtn);
        left.add(new JSeparator(SwingConstants.VERTICAL));
        left.add(selectAllBtn);
        left.add(deselectAllBtn);

        cleanBtn.setBackground(new Color(60, 120, 60));
        cleanBtn.setForeground(Color.WHITE);
        cleanBtn.setFont(cleanBtn.getFont().deriveFont(Font.BOLD));
        cleanBtn.setToolTipText("Aplica los patrones habilitados y re-ejecuta el análisis estructural");
        cleanBtn.addActionListener(e -> cleanAndReanalyze());

        bar.add(left,     BorderLayout.WEST);
        bar.add(cleanBtn, BorderLayout.EAST);
        return bar;
    }

    // ── API pública ──────────────────────────────────────────────────────────

    /** Carga el proyecto y sus patrones detectados en la tabla. */
    public void loadProject(BookProject project) {
        this.currentProject = project;
        tableModel.setPatterns(project.getHeaderFooterPatterns());
        previewArea.setText("");
        updateStats();
        updateButtonStates();
    }

    /** Limpia el panel (cuando no hay proyecto cargado). */
    public void clear() {
        this.currentProject = null;
        tableModel.setPatterns(new ArrayList<>());
        previewArea.setText("");
        statsLabel.setText(" ");
        updateButtonStates();
    }

    /** Callback que se invoca cuando el panel solicita un re-análisis. */
    public void setOnReanalyzed(Runnable callback) {
        this.onReanalyzed = callback;
    }

    // ── Acciones ─────────────────────────────────────────────────────────────

    private void runSearch() {
        if (currentProject == null) {
            previewArea.setText("No hay proyecto cargado.");
            return;
        }
        String query = searchField.getText().trim();
        if (query.isBlank()) {
            previewArea.setText("Escribe el texto a buscar.");
            return;
        }

        boolean useRegex = regexCheck.isSelected();
        List<String> ocurrences = hfAnalyzer.search(
                currentProject.getRawPages(), query, useRegex);

        if (ocurrences.isEmpty()) {
            previewArea.setText("Sin resultados para: «" + query + "»");
        } else {
            previewArea.setText(ocurrences.size() + " resultado(s):\n\n"
                    + String.join("\n", ocurrences));
        }
        previewArea.setCaretPosition(0);
    }

    private void showOccurrencesForSelected() {
        if (currentProject == null) return;
        int row = table.getSelectedRow();
        if (row < 0) return;
        int modelRow = table.convertRowIndexToModel(row);
        HeaderFooterPattern pattern = tableModel.getPatternAt(modelRow);
        if (pattern == null) return;

        List<String> ocurrences = hfAnalyzer.findOccurrences(
                currentProject.getRawPages(), pattern);

        if (ocurrences.isEmpty()) {
            previewArea.setText("Sin ocurrencias para: «" + pattern.getText() + "»");
        } else {
            previewArea.setText(ocurrences.size() + " ocurrencia(s):\n\n"
                    + String.join("\n", ocurrences));
        }
        previewArea.setCaretPosition(0);
    }

    private void addCustomPattern() {
        JTextField textField = new JTextField(30);
        JCheckBox  rxCheck   = new JCheckBox("Es expresión regular", true);
        JComboBox<PatternPosition> posCombo = new JComboBox<>(PatternPosition.values());

        JPanel dlgPanel = new JPanel(new GridLayout(3, 2, 6, 6));
        dlgPanel.add(new JLabel("Patrón:"));
        dlgPanel.add(textField);
        dlgPanel.add(new JLabel("Posición:"));
        dlgPanel.add(posCombo);
        dlgPanel.add(new JLabel(""));
        dlgPanel.add(rxCheck);

        int result = JOptionPane.showConfirmDialog(this, dlgPanel,
                "Añadir patrón personalizado", JOptionPane.OK_CANCEL_OPTION);
        if (result != JOptionPane.OK_OPTION) return;

        String text = textField.getText().trim();
        if (text.isBlank()) return;

        int total = currentProject != null ? currentProject.getTotalPages() : 0;
        HeaderFooterPattern p = new HeaderFooterPattern(
                text, rxCheck.isSelected(), (PatternPosition) posCombo.getSelectedItem(),
                0, total, new ArrayList<>()
        );
        p.setEnabled(true);
        tableModel.addPattern(p);

        if (currentProject != null) {
            currentProject.getHeaderFooterPatterns().add(p);
        }
        updateStats();
    }

    private void removeSelected() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        int modelRow = table.convertRowIndexToModel(row);
        HeaderFooterPattern pattern = tableModel.getPatternAt(modelRow);
        if (pattern == null) return;

        int confirm = JOptionPane.showConfirmDialog(this,
                "¿Eliminar el patrón «" + shorten(pattern.getText(), 50) + "»?",
                "Confirmar eliminación", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;

        tableModel.removeAt(modelRow);
        if (currentProject != null) {
            currentProject.getHeaderFooterPatterns().remove(pattern);
        }
        previewArea.setText("");
        updateStats();
    }

    private void setAllEnabled(boolean state) {
        for (HeaderFooterPattern p : tableModel.getPatterns()) {
            p.setEnabled(state);
        }
        tableModel.fireTableDataChanged();
    }

    private void cleanAndReanalyze() {
        if (currentProject == null) {
            JOptionPane.showMessageDialog(this,
                    "No hay proyecto cargado.", "Aviso", JOptionPane.WARNING_MESSAGE);
            return;
        }
        long active = tableModel.getPatterns().stream()
                .filter(HeaderFooterPattern::isEnabled).count();
        if (active == 0) {
            JOptionPane.showMessageDialog(this,
                    "No hay ningún patrón habilitado (✓) para limpiar.",
                    "Sin patrones activos", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (onReanalyzed != null) onReanalyzed.run();
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private void updateStats() {
        if (currentProject == null) { statsLabel.setText(" "); return; }
        List<HeaderFooterPattern> list = tableModel.getPatterns();
        long enabled = list.stream().filter(HeaderFooterPattern::isEnabled).count();
        statsLabel.setText("  " + list.size() + " patrón(es) detectado(s)  |  " + enabled + " habilitado(s)");
    }

    private void updateButtonStates() {
        boolean hasProject = currentProject != null;
        addRegexBtn.setEnabled(hasProject);
        removeBtn  .setEnabled(hasProject);
        selectAllBtn  .setEnabled(hasProject);
        deselectAllBtn.setEnabled(hasProject);
        cleanBtn      .setEnabled(hasProject);
        searchBtn     .setEnabled(hasProject);
    }

    private String shorten(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }

    // ── Modelo de tabla ──────────────────────────────────────────────────────

    static class PatternTableModel extends AbstractTableModel {

        static final int COL_ENABLED  = 0;
        static final int COL_POSITION = 1;
        static final int COL_FREQ     = 2;
        static final int COL_PERCENT  = 3;
        static final int COL_TYPE     = 4;
        static final int COL_TEXT     = 5;

        private static final String[] COLUMNS = {"✓", "Posición", "Págs.", "%", "Tipo", "Texto"};

        private List<HeaderFooterPattern> patterns = new ArrayList<>();

        void setPatterns(List<HeaderFooterPattern> patterns) {
            this.patterns = patterns != null ? patterns : new ArrayList<>();
            fireTableDataChanged();
        }

        List<HeaderFooterPattern> getPatterns() { return patterns; }

        void addPattern(HeaderFooterPattern p) {
            patterns.add(p);
            fireTableRowsInserted(patterns.size() - 1, patterns.size() - 1);
        }

        void removeAt(int modelRow) {
            patterns.remove(modelRow);
            fireTableRowsDeleted(modelRow, modelRow);
        }

        HeaderFooterPattern getPatternAt(int modelRow) {
            if (modelRow < 0 || modelRow >= patterns.size()) return null;
            return patterns.get(modelRow);
        }

        @Override public int getRowCount()    { return patterns.size(); }
        @Override public int getColumnCount() { return COLUMNS.length; }
        @Override public String getColumnName(int col) { return COLUMNS[col]; }

        @Override
        public Class<?> getColumnClass(int col) {
            return col == COL_ENABLED ? Boolean.class : String.class;
        }

        @Override
        public boolean isCellEditable(int row, int col) {
            return col == COL_ENABLED;
        }

        @Override
        public Object getValueAt(int row, int col) {
            HeaderFooterPattern p = patterns.get(row);
            return switch (col) {
                case COL_ENABLED  -> p.isEnabled();
                case COL_POSITION -> p.getPosition() != null ? p.getPosition().getLabel() : "—";
                case COL_FREQ     -> p.getFrequency() + "/" + p.getTotalPages();
                case COL_PERCENT  -> p.getPercent() + "%";
                case COL_TYPE     -> p.isRegex() ? "Regex" : "Exacto";
                case COL_TEXT     -> p.getText();
                default -> "";
            };
        }

        @Override
        public void setValueAt(Object value, int row, int col) {
            if (col == COL_ENABLED && value instanceof Boolean b) {
                patterns.get(row).setEnabled(b);
                fireTableCellUpdated(row, col);
            }
        }
    }
}
