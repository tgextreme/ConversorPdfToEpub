package tomas.gonzalez.ConversorPdfToEpub.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import tomas.gonzalez.ConversorPdfToEpub.App;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.AppSettings;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.HeuristicOptions;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.ImportOptions;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.Hashtable;

/**
 * Diálogo de preferencias de la aplicación (Ctrl+,).
 *
 * <p>Se organiza en cuatro pestañas:
 * <ol>
 *   <li><b>Importación</b> — opciones de importación y de EPUB por defecto.</li>
 *   <li><b>Heurística</b> — procesado heurístico del texto por defecto.</li>
 *   <li><b>Apariencia</b> — tema visual y tamaño de letra.</li>
 *   <li><b>Accesibilidad</b> — alto contraste, negrita, espaciado y animaciones.</li>
 * </ol>
 *
 * <p>Al hacer clic en <em>Guardar</em>, los cambios se persisten en
 * {@code $HOME/.conversorpdf/settings.json} y se aplican en vivo.
 */
public class SettingsDialog extends JDialog {

    // ── Importación ───────────────────────────────────────────────────────────
    private final JCheckBox chkDetectHeaderFooter = new JCheckBox("Autodetectar encabezados y pies de página");
    private final JCheckBox chkRemoveIndex        = new JCheckBox("Eliminar páginas de índice");
    private final JCheckBox chkAutoOcr            = new JCheckBox("Detectar automáticamente si necesita OCR");
    private final JCheckBox chkOcr                = new JCheckBox("Forzar OCR (Tesseract)");
    private final JTextField txtOcrLang           = new JTextField("spa", 8);

    // ── EPUB ──────────────────────────────────────────────────────────────────
    private final JCheckBox chkIncludeImages = new JCheckBox("Incluir imágenes de páginas en el EPUB");

    // ── Heurística ────────────────────────────────────────────────────────────
    private final JCheckBox  chkHeuristic           = new JCheckBox("Activar procesado heurístico");
    private final JCheckBox  chkJoinLines            = new JCheckBox("Unir líneas");
    private final JSpinner   spnFactor               = new JSpinner(new SpinnerNumberModel(0.40, 0.10, 0.90, 0.05));
    private final JCheckBox  chkRemoveHyphens        = new JCheckBox("Eliminar guiones innecesarios");
    private final JCheckBox  chkFalseMargins         = new JCheckBox("Eliminar márgenes falsos");
    private final JCheckBox  chkBlankLines           = new JCheckBox("Borrar líneas en blanco redundantes");
    private final JCheckBox  chkSceneBreaks          = new JCheckBox("Normalizar cambios de escena");
    private final JTextField txtSceneBreak           = new JTextField("", 8);
    private final JCheckBox  chkUnformattedHeadings  = new JCheckBox("Detectar cabeceras sin formato");
    private final JCheckBox  chkRenumberH1H2         = new JCheckBox("Renumerar secuencias h1/h2 (EPUB)");
    private final JCheckBox  chkItalicize            = new JCheckBox("Marcar en cursiva palabras comunes (EPUB)");
    private final JCheckBox  chkEntityIndents        = new JCheckBox("Reemplazar sangrías por entidad CSS (EPUB)");

    // ── Apariencia ────────────────────────────────────────────────────────────
    private final JComboBox<String> cmbTheme      = new JComboBox<>(new String[]{"Oscuro", "Claro"});
    private final JSlider           sldFont        = new JSlider(8, 28, 13);
    private final JLabel            lblFontPreview = new JLabel("Texto de ejemplo — 13 pt");

    // ── Accesibilidad ─────────────────────────────────────────────────────────
    private final JCheckBox chkHighContrast = new JCheckBox("Modo de alto contraste");
    private final JCheckBox chkBoldText     = new JCheckBox("Texto en negrita en la interfaz");
    private final JCheckBox chkIncSpacing   = new JCheckBox("Aumentar espaciado entre filas");
    private final JCheckBox chkReduceAnim   = new JCheckBox("Reducir animaciones de la interfaz");

    private final JFrame mainFrame;

    // ─────────────────────────────────────────────────────────────────────────

    public SettingsDialog(JFrame owner) {
        super(owner, "Preferencias", true);
        this.mainFrame = owner;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        loadFromSettings();
        buildUi();
        pack();
        setMinimumSize(new Dimension(540, 480));
        setLocationRelativeTo(owner);
    }

    // ── Carga / Guardado ─────────────────────────────────────────────────────

    private void loadFromSettings() {
        AppSettings s    = AppSettingsManager.getInstance().getSettings();
        ImportOptions imp = s.getDefaultImportOptions();
        HeuristicOptions heur = imp.getHeuristicOptions();

        // Importación
        chkDetectHeaderFooter.setSelected(imp.isAutoDetectHeaderFooter());
        chkRemoveIndex       .setSelected(imp.isRemoveIndexPages());
        chkAutoOcr           .setSelected(imp.isAutoDetectOcrNeeded());
        chkOcr               .setSelected(imp.isUseOcr());
        txtOcrLang           .setText(imp.getOcrLanguage());
        chkIncludeImages     .setSelected(s.isIncludeImagesInEpub());

        // Heurística
        chkHeuristic          .setSelected(heur.isHeuristicEnabled());
        chkJoinLines          .setSelected(heur.isJoinLines());
        spnFactor             .setValue(heur.getJoinLineFactor());
        chkRemoveHyphens      .setSelected(heur.isRemoveUnnecessaryHyphens());
        chkFalseMargins       .setSelected(heur.isRemoveFalseMargins());
        chkBlankLines         .setSelected(heur.isDeleteBlankLinesBetween());
        chkSceneBreaks        .setSelected(heur.isEnsureSceneBreaks());
        txtSceneBreak         .setText(heur.getSceneBreakReplacement());
        chkUnformattedHeadings.setSelected(heur.isDetectUnformattedHeadings());
        chkRenumberH1H2       .setSelected(heur.isRenumberH1H2Sequences());
        chkItalicize          .setSelected(heur.isItalicizeCommonWords());
        chkEntityIndents      .setSelected(heur.isReplaceEntityIndents());

        // Apariencia
        cmbTheme.setSelectedIndex("light".equals(s.getUiTheme()) ? 1 : 0);
        sldFont .setValue((int) s.getUiFontSize());

        // Accesibilidad
        chkHighContrast.setSelected(s.isHighContrastMode());
        chkBoldText    .setSelected(s.isBoldText());
        chkIncSpacing  .setSelected(s.isIncreasedLineSpacing());
        chkReduceAnim  .setSelected(s.isReduceAnimations());
    }

    private void saveToSettings() {
        AppSettings s    = AppSettingsManager.getInstance().getSettings();
        ImportOptions imp = s.getDefaultImportOptions();

        // Importación
        imp.setAutoDetectHeaderFooter(chkDetectHeaderFooter.isSelected());
        imp.setRemoveIndexPages(chkRemoveIndex.isSelected());
        imp.setAutoDetectOcrNeeded(chkAutoOcr.isSelected());
        imp.setUseOcr(chkOcr.isSelected());
        String lang = txtOcrLang.getText().trim();
        imp.setOcrLanguage(lang.isEmpty() ? "spa" : lang);

        // Heurística
        HeuristicOptions heur = imp.getHeuristicOptions();
        heur.setHeuristicEnabled(chkHeuristic.isSelected());
        heur.setJoinLines(chkJoinLines.isSelected());
        heur.setJoinLineFactor(((Number) spnFactor.getValue()).doubleValue());
        heur.setRemoveUnnecessaryHyphens(chkRemoveHyphens.isSelected());
        heur.setRemoveFalseMargins(chkFalseMargins.isSelected());
        heur.setDeleteBlankLinesBetween(chkBlankLines.isSelected());
        heur.setEnsureSceneBreaks(chkSceneBreaks.isSelected());
        heur.setSceneBreakReplacement(txtSceneBreak.getText().trim());
        heur.setDetectUnformattedHeadings(chkUnformattedHeadings.isSelected());
        heur.setRenumberH1H2Sequences(chkRenumberH1H2.isSelected());
        heur.setItalicizeCommonWords(chkItalicize.isSelected());
        heur.setReplaceEntityIndents(chkEntityIndents.isSelected());
        imp.setHeuristicOptions(heur);

        s.setDefaultImportOptions(imp);

        // EPUB
        s.setIncludeImagesInEpub(chkIncludeImages.isSelected());

        // Apariencia
        s.setUiTheme(cmbTheme.getSelectedIndex() == 1 ? "light" : "dark");
        s.setUiFontSize(sldFont.getValue());

        // Accesibilidad
        s.setHighContrastMode(chkHighContrast.isSelected());
        s.setBoldText(chkBoldText.isSelected());
        s.setIncreasedLineSpacing(chkIncSpacing.isSelected());
        s.setReduceAnimations(chkReduceAnim.isSelected());

        AppSettingsManager.getInstance().save();
    }

    // ── Construcción de la UI ─────────────────────────────────────────────────

    private void buildUi() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Importación",   buildImportTab());
        tabs.addTab("Heurística",    buildHeuristicTab());
        tabs.addTab("Apariencia",    buildAppearanceTab());
        tabs.addTab("Accesibilidad", buildAccessibilityTab());

        JButton saveBtn   = new JButton("Guardar");
        JButton cancelBtn = new JButton("Cancelar");
        JButton resetBtn  = new JButton("Restablecer");

        saveBtn  .setPreferredSize(new Dimension(100, 30));
        cancelBtn.setPreferredSize(new Dimension(100, 30));
        resetBtn .setToolTipText("Restaura todos los valores a sus ajustes por defecto de fábrica");

        saveBtn.addActionListener(e -> {
            saveToSettings();
            applyAppearance();
            dispose();
        });
        cancelBtn.addActionListener(e -> dispose());
        resetBtn.addActionListener(e -> resetToDefaults());

        JPanel btnPanel = new JPanel(new BorderLayout(8, 0));
        btnPanel.setBorder(new EmptyBorder(8, 16, 12, 16));
        btnPanel.add(resetBtn, BorderLayout.WEST);
        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightBtns.add(cancelBtn);
        rightBtns.add(saveBtn);
        btnPanel.add(rightBtns, BorderLayout.EAST);

        getRootPane().setDefaultButton(saveBtn);
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(tabs,     BorderLayout.CENTER);
        getContentPane().add(btnPanel, BorderLayout.SOUTH);
    }

    private void resetToDefaults() {
        AppSettings fresh = new AppSettings();
        AppSettingsManager.getInstance().getSettings().setDefaultImportOptions(fresh.getDefaultImportOptions());
        AppSettingsManager.getInstance().getSettings().setIncludeImagesInEpub(fresh.isIncludeImagesInEpub());
        AppSettingsManager.getInstance().getSettings().setUiFontSize(fresh.getUiFontSize());
        AppSettingsManager.getInstance().getSettings().setUiTheme(fresh.getUiTheme());
        AppSettingsManager.getInstance().getSettings().setHighContrastMode(fresh.isHighContrastMode());
        AppSettingsManager.getInstance().getSettings().setBoldText(fresh.isBoldText());
        AppSettingsManager.getInstance().getSettings().setIncreasedLineSpacing(fresh.isIncreasedLineSpacing());
        AppSettingsManager.getInstance().getSettings().setReduceAnimations(fresh.isReduceAnimations());
        loadFromSettings();
    }

    // ── Pestaña 1: Importación ────────────────────────────────────────────────

    private JScrollPane buildImportTab() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(12, 16, 12, 16));

        addSection(p, "Estructura del documento");
        p.add(chkDetectHeaderFooter);
        p.add(Box.createVerticalStrut(4));
        p.add(chkRemoveIndex);
        p.add(Box.createVerticalStrut(14));

        addSection(p, "Reconocimiento óptico (OCR)");
        p.add(chkAutoOcr);
        p.add(Box.createVerticalStrut(4));
        p.add(chkOcr);
        JPanel langRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        langRow.add(new JLabel("Idioma Tesseract:"));
        langRow.add(txtOcrLang);
        langRow.add(new JLabel("<html><small>ej. spa, eng, spa+eng</small></html>"));
        langRow.setAlignmentX(LEFT_ALIGNMENT);
        p.add(langRow);
        p.add(Box.createVerticalStrut(4));
        JLabel ocrHint = new JLabel("<html><small>Estas opciones se usan como valores por defecto al abrir un PDF.</small></html>");
        ocrHint.setAlignmentX(LEFT_ALIGNMENT);
        p.add(ocrHint);
        p.add(Box.createVerticalStrut(14));

        addSection(p, "Imágenes en el EPUB");
        p.add(chkIncludeImages);
        JLabel imgHint = new JLabel("<html><small>Si está marcado, las imágenes extraídas de las páginas se incluyen en el EPUB exportado.</small></html>");
        imgHint.setAlignmentX(LEFT_ALIGNMENT);
        p.add(imgHint);

        // Refrescar controles OCR
        Runnable refreshOcr = () -> {
            boolean any = chkAutoOcr.isSelected() || chkOcr.isSelected();
            txtOcrLang.setEnabled(any);
        };
        chkAutoOcr.addActionListener(e -> refreshOcr.run());
        chkOcr    .addActionListener(e -> refreshOcr.run());
        refreshOcr.run();

        return scrollWrap(p);
    }

    // ── Pestaña 2: Heurística ─────────────────────────────────────────────────

    private JScrollPane buildHeuristicTab() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(12, 16, 12, 16));

        p.add(chkHeuristic);
        JLabel heurHint = new JLabel("<html><small>Estos valores se aplican por defecto a cada PDF que abras.</small></html>");
        heurHint.setAlignmentX(LEFT_ALIGNMENT);
        p.add(heurHint);
        p.add(Box.createVerticalStrut(10));

        addSection(p, "Corrección de texto");
        p.add(chkJoinLines);
        JPanel factorRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        ((JSpinner.NumberEditor) spnFactor.getEditor()).getFormat().setMinimumFractionDigits(2);
        spnFactor.setPreferredSize(new Dimension(65, 22));
        factorRow.add(new JLabel("  Factor de unión:"));
        factorRow.add(spnFactor);
        factorRow.add(new JLabel("<html><small>(0.10 – 0.90, menor = más agresivo)</small></html>"));
        factorRow.setAlignmentX(LEFT_ALIGNMENT);
        p.add(factorRow);
        p.add(Box.createVerticalStrut(4));
        p.add(chkRemoveHyphens);
        p.add(Box.createVerticalStrut(4));
        p.add(chkFalseMargins);
        p.add(Box.createVerticalStrut(4));
        p.add(chkBlankLines);
        p.add(Box.createVerticalStrut(10));

        addSection(p, "Estructura narrativa");
        p.add(chkSceneBreaks);
        JPanel breakRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        breakRow.add(new JLabel("  Texto de escena:"));
        breakRow.add(txtSceneBreak);
        breakRow.add(new JLabel("<html><small>(vacío = \"* * *\")</small></html>"));
        breakRow.setAlignmentX(LEFT_ALIGNMENT);
        p.add(breakRow);
        p.add(Box.createVerticalStrut(4));
        p.add(chkUnformattedHeadings);
        p.add(Box.createVerticalStrut(10));

        addSection(p, "EPUB");
        p.add(chkRenumberH1H2);
        p.add(Box.createVerticalStrut(4));
        p.add(chkItalicize);
        p.add(Box.createVerticalStrut(4));
        p.add(chkEntityIndents);

        // Refrescar controles heurísticos según si está activo
        Runnable refreshHeur = () -> {
            boolean on = chkHeuristic.isSelected();
            for (JCheckBox c : new JCheckBox[]{chkJoinLines, chkRemoveHyphens, chkFalseMargins,
                    chkBlankLines, chkSceneBreaks, chkUnformattedHeadings,
                    chkRenumberH1H2, chkItalicize, chkEntityIndents}) {
                c.setEnabled(on);
            }
            spnFactor   .setEnabled(on && chkJoinLines.isSelected());
            txtSceneBreak.setEnabled(on && chkSceneBreaks.isSelected());
        };
        chkHeuristic .addActionListener(e -> refreshHeur.run());
        chkJoinLines .addActionListener(e -> refreshHeur.run());
        chkSceneBreaks.addActionListener(e -> refreshHeur.run());
        refreshHeur.run();

        return scrollWrap(p);
    }

    // ── Pestaña 3: Apariencia ─────────────────────────────────────────────────

    private JPanel buildAppearanceTab() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(16, 20, 16, 20));

        addSection(p, "Tema visual");
        JPanel themeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        themeRow.add(new JLabel("Tema:"));
        themeRow.add(cmbTheme);
        themeRow.setAlignmentX(LEFT_ALIGNMENT);
        p.add(themeRow);
        JLabel themeHint = new JLabel("<html><small>El cambio se aplica al pulsar Guardar.</small></html>");
        themeHint.setAlignmentX(LEFT_ALIGNMENT);
        p.add(themeHint);

        p.add(Box.createVerticalStrut(18));
        addSection(p, "Tamaño de letra de la interfaz");

        sldFont.setMajorTickSpacing(4);
        sldFont.setMinorTickSpacing(1);
        sldFont.setPaintTicks(true);
        sldFont.setPaintLabels(true);
        Hashtable<Integer, JLabel> labels = new Hashtable<>();
        for (int i = 8; i <= 28; i += 4) labels.put(i, new JLabel(String.valueOf(i)));
        sldFont.setLabelTable(labels);
        sldFont.setAlignmentX(LEFT_ALIGNMENT);
        sldFont.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));

        sldFont.addChangeListener(e -> {
            int v = sldFont.getValue();
            lblFontPreview.setText("Texto de ejemplo — " + v + " pt");
            lblFontPreview.setFont(lblFontPreview.getFont().deriveFont((float) v));
        });

        p.add(sldFont);
        p.add(Box.createVerticalStrut(8));
        lblFontPreview.setAlignmentX(LEFT_ALIGNMENT);
        lblFontPreview.setFont(lblFontPreview.getFont().deriveFont((float) sldFont.getValue()));
        p.add(lblFontPreview);

        return p;
    }

    // ── Pestaña 4: Accesibilidad ──────────────────────────────────────────────

    private JPanel buildAccessibilityTab() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(16, 20, 16, 20));

        addSection(p, "Visibilidad del texto");
        p.add(chkHighContrast);
        addHint(p, "Aumenta el contraste entre el texto y el fondo de la interfaz.");
        p.add(Box.createVerticalStrut(8));

        p.add(chkBoldText);
        addHint(p, "Muestra el texto de la interfaz en negrita para mayor legibilidad.");
        p.add(Box.createVerticalStrut(8));

        p.add(chkIncSpacing);
        addHint(p, "Añade más espacio entre filas en listas y árboles.");
        p.add(Box.createVerticalStrut(16));

        addSection(p, "Rendimiento visual");
        p.add(chkReduceAnim);
        addHint(p, "Desactiva las esquinas redondeadas y otras animaciones de la interfaz.");

        return p;
    }

    // ── Aplicar apariencia en vivo ────────────────────────────────────────────

    /**
     * Aplica los cambios de tema, fuente y accesibilidad a toda la aplicación.
     * Llamado automáticamente al guardar.
     */
    public void applyAppearance() {
        AppSettings s = AppSettingsManager.getInstance().getSettings();

        // Calcular estilo y tamaño de fuente
        int style = s.isBoldText() ? Font.BOLD : Font.PLAIN;
        float size = s.getUiFontSize();

        // Aplicar fuente antes de re-inicializar el LaF
        UIManager.put("defaultFont", new Font("Dialog", style, (int) size));

        // Cambiar tema
        try {
            if ("light".equals(s.getUiTheme())) FlatLightLaf.setup();
            else                                 FlatDarkLaf.setup();
        } catch (Exception ignored) {}

        // Accesibilidad
        if (s.isHighContrastMode()) App.applyHighContrast("dark".equals(s.getUiTheme()));

        if (s.isIncreasedLineSpacing()) {
            UIManager.put("Tree.rowHeight",  28);
            UIManager.put("Table.rowHeight", 28);
            UIManager.put("List.rowHeight",  28);
        } else {
            UIManager.put("Tree.rowHeight",  0);
            UIManager.put("Table.rowHeight", 0);
            UIManager.put("List.rowHeight",  0);
        }

        if (s.isReduceAnimations()) {
            UIManager.put("Button.arc",    0);
            UIManager.put("Component.arc", 0);
        } else {
            UIManager.put("Button.arc",    null);
            UIManager.put("Component.arc", null);
        }

        // Repintar toda la ventana principal
        SwingUtilities.updateComponentTreeUI(mainFrame);
        mainFrame.revalidate();
        mainFrame.repaint();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void addSection(JPanel p, String title) {
        JLabel lbl = new JLabel(title);
        lbl.setFont(lbl.getFont().deriveFont(Font.BOLD));
        lbl.setAlignmentX(LEFT_ALIGNMENT);
        p.add(lbl);
        JSeparator sep = new JSeparator();
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        sep.setAlignmentX(LEFT_ALIGNMENT);
        p.add(sep);
        p.add(Box.createVerticalStrut(6));
    }

    private void addHint(JPanel p, String hint) {
        JLabel lbl = new JLabel("<html><small>  " + hint + "</small></html>");
        lbl.setAlignmentX(LEFT_ALIGNMENT);
        p.add(lbl);
    }

    private JScrollPane scrollWrap(JPanel p) {
        JScrollPane sp = new JScrollPane(p);
        sp.setBorder(new EmptyBorder(0, 0, 0, 0));
        sp.getVerticalScrollBar().setUnitIncrement(16);
        return sp;
    }
}
