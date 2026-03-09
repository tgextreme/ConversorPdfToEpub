package tomas.gonzalez.ConversorPdfToEpub.ui;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.HeuristicOptions;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.ImportOptions;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.io.File;

/**
 * Diálogo modal que aparece al abrir un PDF para que el usuario elija
 * las opciones de importación antes de comenzar el procesamiento.
 */
public class ImportOptionsDialog extends JDialog {

    private final JCheckBox chkDetectHeaderFooter;
    private final JCheckBox chkRemoveIndex;
    private final JCheckBox chkAutoOcr;
    private final JCheckBox chkOcr;
    private final JTextField txtOcrLang;
    private final JLabel    lblOcrLang;
    private final boolean   ocrAvailable;
    private boolean confirmed = false;

    // ── Controles heurísticos ─────────────────────────────────────────────────
    private final JCheckBox chkHeuristic;
    private final JCheckBox chkJoinLines;
    private final JSpinner  spnFactor;
    private final JCheckBox chkRemoveHyphens;
    private final JCheckBox chkFalseMargins;
    private final JCheckBox chkBlankLines;
    private final JCheckBox chkSceneBreaks;
    private final JTextField txtSceneBreak;
    private final JCheckBox chkUnformattedHeadings;
    private final JCheckBox chkRenumberH1H2;
    private final JCheckBox chkItalicize;
    private final JCheckBox chkEntityIndents;

    public ImportOptionsDialog(Frame owner, File pdfFile, boolean ocrAvailable) {
        super(owner, "Opciones de importación", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);
        this.ocrAvailable = ocrAvailable;

        chkDetectHeaderFooter = new JCheckBox(
                "<html><b>Autodetectar encabezados y pies</b><br>"
                + "<small>Detecta líneas repetidas en los primeros/últimos cm de cada página<br>"
                + "y las elimina del texto antes de analizar la estructura.</small></html>");
        chkDetectHeaderFooter.setSelected(true);
        chkDetectHeaderFooter.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

        chkRemoveIndex = new JCheckBox(
                "<html><b>Eliminar páginas de índice</b><br>"
                + "<small>Detecta y descarta páginas que sean tablas de contenido<br>"
                + "(entradas con números de página) antes de analizar la estructura.</small></html>");
        chkRemoveIndex.setSelected(false);
        chkRemoveIndex.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

        chkAutoOcr = new JCheckBox(
            "<html><b>Detectar automáticamente si necesita OCR</b><br>"
            + "<small>Activa OCR solo si el PDF parece escaneado o con texto insuficiente.</small></html>");
        chkAutoOcr.setSelected(true);
        chkAutoOcr.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

        chkOcr = new JCheckBox(
            "<html><b>Forzar OCR (Tesseract)</b><br>"
            + "<small>Aplica OCR siempre, incluso si el PDF ya tiene texto legible.</small></html>");
        chkOcr.setSelected(false);
        chkOcr.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

        lblOcrLang = new JLabel("  Idioma:");
        txtOcrLang = new JTextField("spa", 8);
        txtOcrLang.setToolTipText("Código de idioma Tesseract: spa, eng, spa+eng, por, fra…");
        txtOcrLang.setEnabled(false);

        Runnable refreshOcrControls = () -> {
            boolean useAnyOcr = chkAutoOcr.isSelected() || chkOcr.isSelected();
            lblOcrLang.setEnabled(useAnyOcr);
            txtOcrLang.setEnabled(useAnyOcr);
        };
        chkAutoOcr.addActionListener(e -> refreshOcrControls.run());
        chkOcr.addActionListener(e -> refreshOcrControls.run());

        // ── Controles heurísticos ─────────────────────────────────────────────
        chkHeuristic           = new JCheckBox("Activar procesado heurístico", true);
        chkJoinLines           = new JCheckBox("Unir líneas", true);
        spnFactor              = new JSpinner(new SpinnerNumberModel(0.40, 0.10, 0.90, 0.05));
        ((JSpinner.NumberEditor) spnFactor.getEditor()).getFormat().setMinimumFractionDigits(2);
        spnFactor.setPreferredSize(new Dimension(60, 22));
        spnFactor.setToolTipText("Factor de unión de líneas (0.10–0.90). Menor = más agresivo.");
        chkRemoveHyphens       = new JCheckBox("Eliminar guiones innecesarios", true);
        chkFalseMargins        = new JCheckBox("Eliminar márgenes falsos", true);
        chkBlankLines          = new JCheckBox("Borrar líneas en blanco redundantes", true);
        chkSceneBreaks         = new JCheckBox("Normalizar cambios de escena", true);
        txtSceneBreak          = new JTextField("", 8);
        txtSceneBreak.setToolTipText("Texto de sustitución del cambio de escena (vacío = \"* * *\")");
        chkUnformattedHeadings = new JCheckBox("Detectar cabeceras sin formato", true);
        chkRenumberH1H2        = new JCheckBox("<html>Renumerar h1/h2 consecutivos <small>(EPUB)</small></html>", true);
        chkItalicize           = new JCheckBox("<html>Poner en cursiva palabras habituales <small>(EPUB)</small></html>", true);
        chkEntityIndents       = new JCheckBox("<html>Reemplazar sangrías por CSS <small>(EPUB)</small></html>", true);

        Runnable refreshHeuristic = () -> {
            boolean on = chkHeuristic.isSelected();
            for (JComponent c : new JComponent[]{
                    chkJoinLines, spnFactor, chkRemoveHyphens, chkFalseMargins,
                    chkBlankLines, chkSceneBreaks, txtSceneBreak,
                    chkUnformattedHeadings, chkRenumberH1H2, chkItalicize, chkEntityIndents}) {
                c.setEnabled(on);
            }
        };
        chkHeuristic.addActionListener(e -> refreshHeuristic.run());

        // Pre-poblar desde los valores por defecto guardados en preferencias
        loadDefaults();

        // ── Layout ────────────────────────────────────────────────────────────
        JPanel main = new JPanel();
        main.setLayout(new BoxLayout(main, BoxLayout.Y_AXIS));
        main.setBorder(new EmptyBorder(12, 16, 8, 16));

        // Nombre del archivo
        String sourceLabel = pdfFile.isDirectory() ? "Carpeta:" : "Archivo:";
        JLabel lblFile = new JLabel("<html><small>" + sourceLabel + "</small> <b>"
                + truncate(pdfFile.getName(), 60) + "</b></html>");
        lblFile.setBorder(new EmptyBorder(0, 4, 10, 4));
        main.add(lblFile);

        addSeparator(main);

        main.add(chkDetectHeaderFooter);
        main.add(Box.createVerticalStrut(6));
        main.add(chkRemoveIndex);
        main.add(Box.createVerticalStrut(10));

        addSeparator(main);

        // ── Sección heurística ────────────────────────────────────────────────
        JPanel heurPanel = new JPanel();
        heurPanel.setLayout(new BoxLayout(heurPanel, BoxLayout.Y_AXIS));
        heurPanel.setBorder(new TitledBorder("Procesado heurístico"));
        heurPanel.setAlignmentX(LEFT_ALIGNMENT);

        chkHeuristic.setAlignmentX(LEFT_ALIGNMENT);
        heurPanel.add(chkHeuristic);
        heurPanel.add(Box.createVerticalStrut(4));

        // Fila: Unir líneas + factor
        JPanel joinRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        joinRow.add(chkJoinLines);
        joinRow.add(new JLabel("Factor:"));
        joinRow.add(spnFactor);
        joinRow.setAlignmentX(LEFT_ALIGNMENT);
        heurPanel.add(joinRow);

        for (JCheckBox chk : new JCheckBox[]{chkRemoveHyphens, chkFalseMargins, chkBlankLines}) {
            chk.setAlignmentX(LEFT_ALIGNMENT);
            heurPanel.add(chk);
        }

        // Fila: normalizar escena + marcador
        JPanel sceneRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        sceneRow.add(chkSceneBreaks);
        sceneRow.add(new JLabel("Marcador:"));
        sceneRow.add(txtSceneBreak);
        sceneRow.setAlignmentX(LEFT_ALIGNMENT);
        heurPanel.add(sceneRow);

        chkUnformattedHeadings.setAlignmentX(LEFT_ALIGNMENT);
        heurPanel.add(chkUnformattedHeadings);

        // Sub-grupo EPUB
        heurPanel.add(Box.createVerticalStrut(4));
        JSeparator heurSep = new JSeparator();
        heurSep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        heurPanel.add(heurSep);
        JLabel epubLbl = new JLabel("<html><small>Opciones que se aplican al HTML del EPUB:</small></html>");
        epubLbl.setBorder(new EmptyBorder(2, 0, 2, 0));
        epubLbl.setAlignmentX(LEFT_ALIGNMENT);
        heurPanel.add(epubLbl);
        for (JCheckBox chk : new JCheckBox[]{chkRenumberH1H2, chkItalicize, chkEntityIndents}) {
            chk.setAlignmentX(LEFT_ALIGNMENT);
            heurPanel.add(chk);
        }

        main.add(heurPanel);
        main.add(Box.createVerticalStrut(10));

        addSeparator(main);

        if (ocrAvailable) {
            main.add(chkAutoOcr);
            main.add(Box.createVerticalStrut(6));
            main.add(chkOcr);

            JPanel langPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
            langPanel.add(lblOcrLang);
            langPanel.add(txtOcrLang);
            JLabel langHint = new JLabel("<html><small>Usa el Tesseract instalado en el sistema.</small></html>");
            langPanel.add(langHint);
            langPanel.setAlignmentX(LEFT_ALIGNMENT);
            lblOcrLang.setEnabled(false);
            main.add(langPanel);
            main.add(Box.createVerticalStrut(16));

            JLabel warnOcr = new JLabel(
                "<html><small>⚠ El OCR puede tardar varios minutos en PDFs largos.</small></html>");
            warnOcr.setBorder(new EmptyBorder(0, 4, 4, 4));
            main.add(warnOcr);
            refreshOcrControls.run();
        }

        refreshHeuristic.run();

        // ── Botones ───────────────────────────────────────────────────────────
        JButton okBtn = new JButton("Procesar");
        okBtn.setPreferredSize(new Dimension(110, 30));
        getRootPane().setDefaultButton(okBtn);
        okBtn.addActionListener(e -> { confirmed = true; dispose(); });

        JButton cancelBtn = new JButton("Cancelar");
        cancelBtn.setPreferredSize(new Dimension(110, 30));
        cancelBtn.addActionListener(e -> dispose());

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnPanel.setBorder(new EmptyBorder(0, 16, 12, 16));
        btnPanel.add(cancelBtn);
        btnPanel.add(okBtn);

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(main, BorderLayout.CENTER);
        getContentPane().add(btnPanel, BorderLayout.SOUTH);

        pack();
        setMinimumSize(new Dimension(500, getHeight()));
        setLocationRelativeTo(owner);
    }

    /** Muestra el diálogo y retorna las opciones elegidas, o {@code null} si se canceló. */
    public ImportOptions showAndGet() {
        setVisible(true);   // bloqueante por ser modal
        if (!confirmed) return null;

        ImportOptions opts = new ImportOptions();
        opts.setAutoDetectHeaderFooter(chkDetectHeaderFooter.isSelected());
        opts.setRemoveIndexPages(chkRemoveIndex.isSelected());
        opts.setAutoDetectOcrNeeded(ocrAvailable && chkAutoOcr.isSelected());
        opts.setUseOcr(ocrAvailable && chkOcr.isSelected());
        String lang = txtOcrLang.getText().trim();
        opts.setOcrLanguage(lang.isEmpty() ? "spa" : lang);

        // Opciones heurísticas
        HeuristicOptions heur = new HeuristicOptions();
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
        opts.setHeuristicOptions(heur);

        return opts;
    }

    private void addSeparator(JPanel panel) {
        JSeparator sep = new JSeparator();
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        panel.add(sep);
        panel.add(Box.createVerticalStrut(8));
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : "…" + s.substring(s.length() - max);
    }

    /**
     * Pre-pobla todos los controles del diálogo con los valores guardados en
     * {@link AppSettingsManager} (configuración global de preferencias).
     */
    private void loadDefaults() {
        ImportOptions defaults = AppSettingsManager.getInstance().getSettings().getDefaultImportOptions();
        chkDetectHeaderFooter.setSelected(defaults.isAutoDetectHeaderFooter());
        chkRemoveIndex       .setSelected(defaults.isRemoveIndexPages());
        if (ocrAvailable) {
            chkAutoOcr.setSelected(defaults.isAutoDetectOcrNeeded());
            chkOcr    .setSelected(defaults.isUseOcr());
            txtOcrLang.setText(defaults.getOcrLanguage());
        }
        HeuristicOptions heur = defaults.getHeuristicOptions();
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
    }
}
