package tomas.gonzalez.ConversorPdfToEpub.ui;

import javax.swing.*;
import javax.swing.border.TitledBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Diálogo dedicado para la función "Unir documentos".
 *
 * Permite:
 *   - Arrastrar archivos PDF/EPUB desde el explorador de archivos.
 *   - Reordenar los archivos arrastrando filas o con los botones ↑/↓.
 *   - Añadir/eliminar archivos con botones (alternativa al arrastre).
 *   - Configurar las opciones de unión (título, H/F, índices, OCR).
 *
 * Uso:
 * <pre>
 *   MergeDocumentsDialog dlg = new MergeDocumentsDialog(parentFrame, ocrAvailable);
 *   MergeDocumentsDialog.MergeRequest req = dlg.showAndGet();
 *   if (req != null) { ... }
 * </pre>
 */
public class MergeDocumentsDialog extends JDialog {

    // ── Resultado que devuelve el diálogo ─────────────────────────────────────
    public record MergeRequest(
            List<File> files,
            String title,
            boolean autoDetectHeaderFooter,
            boolean removeIndexPages,
            boolean autoDetectOcrForPdf,
            boolean useOcrForPdf,
            String ocrLanguage) {
    }

    // ── Modelo y lista ────────────────────────────────────────────────────────
    private final DefaultListModel<File> listModel = new DefaultListModel<>();
    private final JList<File> fileList;

    // ── Opciones ──────────────────────────────────────────────────────────────
    private final JTextField txtTitle;
    private final JCheckBox  chkAutoHF;
    private final JCheckBox  chkRemoveIndex;
    private final JCheckBox  chkAutoOcr;
    private final JCheckBox  chkForceOcr;
    private final JTextField txtOcrLang;
    private final boolean    ocrAvailable;

    // ── Estado ────────────────────────────────────────────────────────────────
    private boolean confirmed = false;

    // ─────────────────────────────────────────────────────────────────────────
    public MergeDocumentsDialog(Frame owner, boolean ocrAvailable) {
        super(owner, "Unir documentos — PDF y EPUB", true);
        this.ocrAvailable = ocrAvailable;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        // ── Lista de archivos ─────────────────────────────────────────────────
        fileList = new JList<>(listModel);
        fileList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        fileList.setCellRenderer(new FileCellRenderer());
        fileList.setDragEnabled(true);
        fileList.setDropMode(DropMode.INSERT);
        fileList.setTransferHandler(new FileDropTransferHandler(fileList, listModel));

        JScrollPane listScroll = new JScrollPane(fileList);
        listScroll.setPreferredSize(new Dimension(390, 280));
        listScroll.setMinimumSize(new Dimension(260, 160));

        JLabel hint = new JLabel(
                "<html><center><font color='#888888'>"
                + "⬇ Arrastra archivos PDF/EPUB aquí<br>"
                + "o usa el botón «Añadir archivos»"
                + "</font></center></html>");
        hint.setHorizontalAlignment(SwingConstants.CENTER);
        hint.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

        // ── Barra de herramientas de lista ────────────────────────────────────
        JButton btnAdd    = new JButton("＋ Añadir archivos…");
        JButton btnRemove = new JButton("✕");
        JButton btnUp     = new JButton("↑");
        JButton btnDown   = new JButton("↓");

        btnRemove.setToolTipText("Eliminar archivo seleccionado");
        btnUp.setToolTipText("Mover arriba");
        btnDown.setToolTipText("Mover abajo");

        Dimension smallBtn = new Dimension(36, 26);
        btnRemove.setPreferredSize(smallBtn);
        btnUp.setPreferredSize(smallBtn);
        btnDown.setPreferredSize(smallBtn);

        btnAdd.addActionListener(e -> addFiles());
        btnRemove.addActionListener(e -> removeSelected());
        btnUp.addActionListener(e -> moveSelected(-1));
        btnDown.addActionListener(e -> moveSelected(1));

        JToolBar listBar = new JToolBar();
        listBar.setFloatable(false);
        listBar.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
        listBar.add(btnAdd);
        listBar.addSeparator(new Dimension(8, 1));
        listBar.add(btnUp);
        listBar.add(btnDown);
        listBar.addSeparator(new Dimension(8, 1));
        listBar.add(btnRemove);

        JPanel listPanel = new JPanel(new BorderLayout(0, 4));
        listPanel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createEtchedBorder(),
                "Documentos a unir (en orden)",
                TitledBorder.DEFAULT_JUSTIFICATION,
                TitledBorder.DEFAULT_POSITION));
        listPanel.add(listBar,   BorderLayout.NORTH);
        listPanel.add(listScroll, BorderLayout.CENTER);
        listPanel.add(hint,       BorderLayout.SOUTH);

        // ── Panel de opciones ─────────────────────────────────────────────────
        txtTitle       = new JTextField("Documento combinado", 22);
        chkAutoHF      = new JCheckBox("Autodetectar encabezado/pie en cada PDF", true);
        chkRemoveIndex = new JCheckBox("Eliminar índices en cada documento", true);
        chkAutoOcr     = new JCheckBox("Detectar automáticamente si PDF necesita OCR", true);
        chkForceOcr    = new JCheckBox("Forzar OCR en todos los PDF", false);
        txtOcrLang     = new JTextField("spa", 6);
        txtOcrLang.setMaximumSize(new Dimension(80, 26));

        chkAutoOcr.setEnabled(ocrAvailable);
        chkForceOcr.setEnabled(ocrAvailable);

        Runnable refreshOcr = () ->
                txtOcrLang.setEnabled(ocrAvailable && (chkAutoOcr.isSelected() || chkForceOcr.isSelected()));
        chkAutoOcr.addActionListener(e -> refreshOcr.run());
        chkForceOcr.addActionListener(e -> refreshOcr.run());
        refreshOcr.run();

        JPanel optPanel = new JPanel();
        optPanel.setLayout(new BoxLayout(optPanel, BoxLayout.Y_AXIS));
        optPanel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createEtchedBorder(),
                "Opciones de unión",
                TitledBorder.DEFAULT_JUSTIFICATION,
                TitledBorder.DEFAULT_POSITION));

        JLabel lblTitle = new JLabel("Título del EPUB resultante:");
        lblTitle.setAlignmentX(LEFT_ALIGNMENT);
        txtTitle.setAlignmentX(LEFT_ALIGNMENT);
        optPanel.add(lblTitle);
        optPanel.add(Box.createVerticalStrut(3));
        optPanel.add(txtTitle);
        optPanel.add(Box.createVerticalStrut(12));

        chkAutoHF.setAlignmentX(LEFT_ALIGNMENT);
        chkRemoveIndex.setAlignmentX(LEFT_ALIGNMENT);
        optPanel.add(chkAutoHF);
        optPanel.add(Box.createVerticalStrut(2));
        optPanel.add(chkRemoveIndex);

        optPanel.add(Box.createVerticalStrut(10));
        JSeparator sep = new JSeparator();
        sep.setAlignmentX(LEFT_ALIGNMENT);
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        optPanel.add(sep);
        optPanel.add(Box.createVerticalStrut(8));

        if (ocrAvailable) {
            chkAutoOcr.setAlignmentX(LEFT_ALIGNMENT);
            chkForceOcr.setAlignmentX(LEFT_ALIGNMENT);
            optPanel.add(chkAutoOcr);
            optPanel.add(Box.createVerticalStrut(2));
            optPanel.add(chkForceOcr);
            optPanel.add(Box.createVerticalStrut(6));
            JPanel ocrLangRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            ocrLangRow.setAlignmentX(LEFT_ALIGNMENT);
            ocrLangRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
            ocrLangRow.add(new JLabel("Idioma OCR: "));
            ocrLangRow.add(txtOcrLang);
            optPanel.add(ocrLangRow);
        } else {
            JLabel noOcr = new JLabel("<html><font color='#888888'><small>"
                    + "Tesseract no detectado — OCR no disponible.</small></font></html>");
            noOcr.setAlignmentX(LEFT_ALIGNMENT);
            optPanel.add(noOcr);
        }
        optPanel.add(Box.createVerticalGlue());

        // ── Layout central ────────────────────────────────────────────────────
        JPanel center = new JPanel(new BorderLayout(12, 0));
        center.setBorder(BorderFactory.createEmptyBorder(10, 12, 6, 12));
        center.add(listPanel, BorderLayout.CENTER);
        center.add(optPanel,  BorderLayout.EAST);

        // ── Botones de acción ─────────────────────────────────────────────────
        JButton btnMerge  = new JButton("▶  Unir documentos");
        JButton btnCancel = new JButton("Cancelar");
        btnMerge.setPreferredSize(new Dimension(180, 32));
        btnCancel.setPreferredSize(new Dimension(100, 32));
        getRootPane().setDefaultButton(btnMerge);

        btnMerge.addActionListener(e -> {
            if (listModel.size() < 2) {
                JOptionPane.showMessageDialog(this,
                        "Añade al menos 2 archivos para unir.",
                        "Archivos insuficientes", JOptionPane.WARNING_MESSAGE);
                return;
            }
            confirmed = true;
            dispose();
        });
        btnCancel.addActionListener(e -> dispose());

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnPanel.setBorder(BorderFactory.createEmptyBorder(0, 12, 10, 12));
        btnPanel.add(btnCancel);
        btnPanel.add(btnMerge);

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(center,   BorderLayout.CENTER);
        getContentPane().add(btnPanel, BorderLayout.SOUTH);

        setPreferredSize(new Dimension(820, 520));
        pack();
        setMinimumSize(new Dimension(680, 420));
        setLocationRelativeTo(owner);
    }

    // ─────────────────────────────────────────────────────────────────────────
    /** Muestra el diálogo (modal) y devuelve el resultado, o {@code null} si se canceló. */
    public MergeRequest showAndGet() {
        setVisible(true); // blocks until dispose()
        if (!confirmed || listModel.isEmpty()) return null;

        List<File> files = new ArrayList<>();
        for (int i = 0; i < listModel.size(); i++) files.add(listModel.get(i));

        String title = txtTitle.getText().trim();
        if (title.isEmpty()) title = "Documento combinado";
        String lang = txtOcrLang.getText().trim();
        if (lang.isEmpty()) lang = "spa";

        return new MergeRequest(
                files,
                title,
                chkAutoHF.isSelected(),
                chkRemoveIndex.isSelected(),
                ocrAvailable && chkAutoOcr.isSelected(),
                ocrAvailable && chkForceOcr.isSelected(),
                lang);
    }

    // ── Acciones de la barra de herramientas ──────────────────────────────────
    private void addFiles() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Añadir documentos PDF/EPUB");
        chooser.setMultiSelectionEnabled(true);
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("Archivos PDF (*.pdf)", "pdf"));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("Documentos HTML (*.html, *.htm, *.xhtml)", "html", "htm", "xhtml"));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("Markdown (*.md)", "md", "markdown"));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("Word (*.docx)", "docx"));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("OpenDocument (*.odt, *.ott)", "odt", "ott"));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("Texto plano (*.txt)", "txt"));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("EPUB (*.epub)", "epub"));
        chooser.setFileFilter(new FileNameExtensionFilter(
                "Todos los formatos soportados",
                "pdf", "html", "htm", "xhtml", "md", "markdown", "docx", "odt", "ott", "txt", "epub"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        for (File f : chooser.getSelectedFiles()) {
            if (!containsFile(f)) listModel.addElement(f);
        }
    }

    private void removeSelected() {
        int idx = fileList.getSelectedIndex();
        if (idx < 0) return;
        listModel.remove(idx);
        if (idx < listModel.size())         fileList.setSelectedIndex(idx);
        else if (!listModel.isEmpty())      fileList.setSelectedIndex(listModel.size() - 1);
    }

    private void moveSelected(int delta) {
        int idx    = fileList.getSelectedIndex();
        int newIdx = idx + delta;
        if (idx < 0 || newIdx < 0 || newIdx >= listModel.size()) return;
        File f = listModel.remove(idx);
        listModel.add(newIdx, f);
        fileList.setSelectedIndex(newIdx);
        fileList.ensureIndexIsVisible(newIdx);
    }

    private boolean containsFile(File f) {
        for (int i = 0; i < listModel.size(); i++) if (listModel.get(i).equals(f)) return true;
        return false;
    }

    // ── Renderer de celdas ────────────────────────────────────────────────────
    private static class FileCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            if (value instanceof File f) {
                boolean isEpub = f.getName().toLowerCase().endsWith(".epub");
                String icon    = isEpub ? "📘" : "📄";
                String folder  = f.getParentFile() != null ? f.getParentFile().getName() : "";
                setText(String.format(
                        "<html>%s &nbsp;<b>%s</b>&nbsp;&nbsp;"
                        + "<font color='#888888'><small>%s</small></font></html>",
                        icon, f.getName(), folder));
                setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
            }
            return this;
        }
    }

    // ── TransferHandler: drop externo (OS) + reordenación interna ────────────
    private static class FileDropTransferHandler extends TransferHandler {

        /** Sabor para el arrastre interno de índices. */
        private static final DataFlavor INDICES_FLAVOR;
        static {
            try {
                INDICES_FLAVOR = new DataFlavor(
                        DataFlavor.javaJVMLocalObjectMimeType + ";class=\"[Ljava.lang.Integer;\"");
            } catch (ClassNotFoundException e) {
                throw new ExceptionInInitializerError(e);
            }
        }

        private final JList<File>          list;
        private final DefaultListModel<File> model;

        FileDropTransferHandler(JList<File> list, DefaultListModel<File> model) {
            this.list  = list;
            this.model = model;
        }

        // ── Exportación (cuando el usuario arrastra desde la lista) ───────────
        @Override
        public int getSourceActions(JComponent c) { return MOVE; }

        @Override
        protected Transferable createTransferable(JComponent c) {
            int[] sel = list.getSelectedIndices();
            if (sel.length == 0) return null;
            Integer[] boxed = new Integer[sel.length];
            for (int i = 0; i < sel.length; i++) boxed[i] = sel[i];
            return new Transferable() {
                public DataFlavor[] getTransferDataFlavors()        { return new DataFlavor[]{INDICES_FLAVOR}; }
                public boolean isDataFlavorSupported(DataFlavor f)  { return INDICES_FLAVOR.equals(f); }
                public Object  getTransferData(DataFlavor f)        { return boxed; }
            };
        }

        /** No hacemos nada en exportDone: los ítems ya se movieron en importData. */
        @Override
        protected void exportDone(JComponent source, Transferable data, int action) { }

        // ── Importación ───────────────────────────────────────────────────────
        @Override
        public boolean canImport(TransferSupport support) {
            return support.isDataFlavorSupported(INDICES_FLAVOR)
                || support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
        }

        @Override
        @SuppressWarnings("unchecked")
        public boolean importData(TransferSupport support) {
            if (!canImport(support)) return false;

            JList.DropLocation dl = (JList.DropLocation) support.getDropLocation();
            int dropIdx = dl.getIndex();
            if (dropIdx < 0) dropIdx = model.size();

            try {
                // ── Archivos externos desde el explorador ─────────────────────
                if (support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                    List<File> files = (List<File>) support.getTransferable()
                            .getTransferData(DataFlavor.javaFileListFlavor);
                    int insertAt = dropIdx;
                    for (File f : files) {
                        String lower = f.getName().toLowerCase();
                        if ((lower.endsWith(".pdf") || lower.endsWith(".epub")) && !containsFile(f)) {
                            model.add(insertAt++, f);
                        }
                    }
                    return true;
                }

                // ── Reordenación interna (arrastre dentro de la lista) ─────────
                if (support.isDataFlavorSupported(INDICES_FLAVOR)) {
                    Integer[] indices = (Integer[]) support.getTransferable()
                            .getTransferData(INDICES_FLAVOR);
                    Arrays.sort(indices);

                    List<File> toMove = new ArrayList<>();
                    for (int idx : indices) toMove.add(model.get(idx));

                    // Ajustar el índice destino por los ítems que se eliminarán antes
                    int target = dropIdx;
                    for (int idx : indices) if (idx < target) target--;

                    // Eliminar de mayor a menor para no desplazar índices
                    for (int i = indices.length - 1; i >= 0; i--) model.remove(indices[i]);

                    // Insertar en la posición ajustada
                    for (int i = 0; i < toMove.size(); i++) model.add(target + i, toMove.get(i));

                    list.setSelectionInterval(target, target + toMove.size() - 1);
                    list.ensureIndexIsVisible(target);
                    return true;
                }
            } catch (Exception ex) {
                // Si el arrastre falla silenciosamente, no bloqueamos la UI
            }
            return false;
        }

        private boolean containsFile(File f) {
            for (int i = 0; i < model.size(); i++) if (model.get(i).equals(f)) return true;
            return false;
        }
    }
}
