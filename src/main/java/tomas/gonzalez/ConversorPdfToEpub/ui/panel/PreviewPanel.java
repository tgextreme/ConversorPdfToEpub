package tomas.gonzalez.ConversorPdfToEpub.ui.panel;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.Chapter;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.ContentBlock;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.ContentBlockType;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Panel central con vista previa del capítulo seleccionado:
 * - pestaña "Bloques": tabla con tipo, página y fragmento de texto
 * - pestaña "Texto":   texto limpio editable del capítulo
 */
public class PreviewPanel extends JPanel {

    private final JLabel chapterLabel;
    private final BlockTableModel tableModel;
    private final JTextArea textArea;
    private final JEditorPane htmlPane;

    public PreviewPanel() {
        setLayout(new BorderLayout(4, 4));

        // Título del capítulo
        chapterLabel = new JLabel("  Selecciona un capítulo del árbol");
        chapterLabel.setFont(chapterLabel.getFont().deriveFont(Font.BOLD, 14f));
        chapterLabel.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        add(chapterLabel, BorderLayout.NORTH);

        // Pestañas
        JTabbedPane tabs = new JTabbedPane();

        // ── Pestaña 1: tabla de bloques ───────────────────────────
        tableModel = new BlockTableModel();
        JTable table = new JTable(tableModel);
        table.setRowHeight(22);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        table.getColumnModel().getColumn(0).setPreferredWidth(85);
        table.getColumnModel().getColumn(1).setPreferredWidth(50);
        table.getColumnModel().getColumn(2).setPreferredWidth(500);
        tabs.addTab("Bloques", null, new JScrollPane(table), "Lista estructurada de bloques del capítulo");

        // ── Pestaña 2: texto plano ────────────────────────────────
        textArea = new JTextArea();
        textArea.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        tabs.addTab("Texto", null, new JScrollPane(textArea), "Texto completo del capítulo");

        // ── Pestaña 3: vista HTML ─────────────────────────────────────────
        htmlPane = new JEditorPane("text/html", "");
        htmlPane.setEditable(false);
        tabs.addTab("Vista HTML", null, new JScrollPane(htmlPane), "Vista previa HTML del capítulo");

        add(tabs, BorderLayout.CENTER);
    }

    public void showChapter(Chapter chapter) {
        chapterLabel.setText("  " + chapter.getTitle()
                + "  —  " + chapter.getBlocks().size() + " bloques"
                + "  |  pág. " + chapter.getSourcePageStart());

        tableModel.setBlocks(chapter.getBlocks());

        StringBuilder sb = new StringBuilder();
        for (ContentBlock block : chapter.getBlocks()) {
            sb.append("[").append(block.getType().getLabel()).append("]\n");
            sb.append(block.getText()).append("\n\n");
        }
        textArea.setText(sb.toString());
        textArea.setCaretPosition(0);

        htmlPane.setText(generateHtml(chapter));
        htmlPane.setCaretPosition(0);
    }

    public void clear() {
        chapterLabel.setText("  Selecciona un capítulo del árbol");
        tableModel.setBlocks(new ArrayList<>());
        textArea.setText("");
        htmlPane.setText("");
    }

    // ── Generación HTML ───────────────────────────────────────────────────────

    private String generateHtml(Chapter chapter) {
        StringBuilder html = new StringBuilder();
        html.append("<html><head><style>");
        html.append("body{font-family:Georgia,serif;margin:20px;line-height:1.6;color:#222;}");
        html.append("h1{font-size:1.5em;border-bottom:1px solid #999;padding-bottom:4px;}");
        html.append("h2{font-size:1.2em;}h3{font-size:1.05em;}");
        html.append("p{text-align:justify;margin:0.7em 0;}");
        html.append("blockquote{border-left:3px solid #aaa;padding-left:10px;color:#555;font-style:italic;}");
        html.append("table{border-collapse:collapse;width:100%;margin:0.8em 0;}");
        html.append("td{border:1px solid #ccc;padding:3px 7px;}");
        html.append("small{color:#888;font-size:0.85em;}");
        html.append("figure{text-align:center;font-style:italic;color:#999;margin:0.8em 0;}");
        html.append("</style></head><body>");
        html.append("<h1>").append(escHtml(chapter.getTitle())).append("</h1>");
        for (ContentBlock block : chapter.getBlocks()) {
            html.append(blockToHtml(block));
        }
        html.append("</body></html>");
        return html.toString();
    }

    private String blockToHtml(ContentBlock block) {
        String t = escHtml(block.getText());
        return switch (block.getType()) {
            case HEADING_1 -> "<h1>" + t + "</h1>";
            case HEADING_2 -> "<h2>" + t + "</h2>";
            case HEADING_3 -> "<h3>" + t + "</h3>";
            case PARAGRAPH -> "<p>" + t + "</p>";
            case QUOTE     -> "<blockquote><p>" + t + "</p></blockquote>";
            case FOOTNOTE  -> "<p><small><i>" + t + "</i></small></p>";
            case IMAGE     -> "<figure>[Imagen: " + t + "]</figure>";
            case LIST -> {
                StringBuilder sb = new StringBuilder("<ul>");
                for (String item : block.getText().split("[\\n;]")) {
                    String ti = item.trim();
                    if (!ti.isBlank()) sb.append("<li>").append(escHtml(ti)).append("</li>");
                }
                sb.append("</ul>");
                yield sb.toString();
            }
            case TABLE -> {
                StringBuilder sb = new StringBuilder("<table>");
                for (String row : block.getText().split("\n")) {
                    if (row.trim().isBlank()) continue;
                    sb.append("<tr>");
                    for (String cell : row.split("[ \\t]{3,}|\t")) {
                        String c = cell.trim();
                        if (!c.isBlank()) sb.append("<td>").append(escHtml(c)).append("</td>");
                    }
                    sb.append("</tr>");
                }
                sb.append("</table>");
                yield sb.toString();
            }
            default -> t.isBlank() ? "" : "<p>" + t + "</p>";
        };
    }

    private static String escHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // ── Modelo de tabla ──────────────────────────────────────────────────────

    private static class BlockTableModel extends AbstractTableModel {

        private static final String[] COLUMNS = {"Tipo", "Pág.", "Texto"};
        private List<ContentBlock> blocks = new ArrayList<>();

        void setBlocks(List<ContentBlock> blocks) {
            this.blocks = blocks;
            fireTableDataChanged();
        }

        @Override public int getRowCount()    { return blocks.size(); }
        @Override public int getColumnCount() { return COLUMNS.length; }
        @Override public String getColumnName(int col) { return COLUMNS[col]; }

        @Override
        public Object getValueAt(int row, int col) {
            ContentBlock b = blocks.get(row);
            return switch (col) {
                case 0 -> b.getType().getLabel();
                case 1 -> b.getSourcePage();
                case 2 -> {
                    String t = b.getText();
                    yield t.length() > 130 ? t.substring(0, 130) + "…" : t;
                }
                default -> "";
            };
        }
    }
}
