package tomas.gonzalez.ConversorPdfToEpub.ui.panel;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.BookProject;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.Chapter;

import javax.swing.*;
import javax.swing.tree.*;
import java.awt.*;
import java.util.function.Consumer;

/**
 * Panel lateral con árbol de navegación del libro (capítulos y estadísticas).
 */
public class BookTreePanel extends JPanel {

    private final DefaultTreeModel treeModel;
    private final JTree tree;
    private Consumer<Chapter> onChapterSelected;

    public BookTreePanel() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createTitledBorder("Estructura del libro"));
        setPreferredSize(new Dimension(230, 0));

        DefaultMutableTreeNode root = new DefaultMutableTreeNode("Sin proyecto");
        treeModel = new DefaultTreeModel(root);
        tree = new JTree(treeModel);
        tree.setShowsRootHandles(true);
        tree.setCellRenderer(new BookCellRenderer());
        tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);

        tree.addTreeSelectionListener(e -> {
            TreePath path = e.getPath();
            if (path == null || onChapterSelected == null) return;
            Object obj = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
            if (obj instanceof Chapter chapter) {
                onChapterSelected.accept(chapter);
            }
        });

        add(new JScrollPane(tree), BorderLayout.CENTER);
    }

    public void loadProject(BookProject project) {
        DefaultMutableTreeNode root = new DefaultMutableTreeNode(project.getMetadata().getTitle());

        DefaultMutableTreeNode chaptersNode = new DefaultMutableTreeNode(
                "Capítulos (" + project.getChapters().size() + ")");
        for (Chapter ch : project.getChapters()) {
            chaptersNode.add(new DefaultMutableTreeNode(ch));
        }
        root.add(chaptersNode);

        root.add(new DefaultMutableTreeNode("Bloques totales: " + project.getTotalBlocks()));
        root.add(new DefaultMutableTreeNode("Páginas: " + project.getTotalPages()));

        treeModel.setRoot(root);
        tree.expandRow(0);
        tree.expandRow(1);
    }

    public void clear() {
        treeModel.setRoot(new DefaultMutableTreeNode("Sin proyecto"));
    }

    public void setOnChapterSelected(Consumer<Chapter> listener) {
        this.onChapterSelected = listener;
    }

    // ── Renderer personalizado ───────────────────────────────────────────────

    private static class BookCellRenderer extends DefaultTreeCellRenderer {
        @Override
        public Component getTreeCellRendererComponent(
                JTree tree, Object value, boolean sel, boolean expanded,
                boolean leaf, int row, boolean hasFocus) {

            super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus);

            if (value instanceof DefaultMutableTreeNode node) {
                Object obj = node.getUserObject();
                if (obj instanceof Chapter ch) {
                    setText("\uD83D\uDCC4 " + ch.getTitle());  // 📄
                } else if (node.isRoot()) {
                    setText("\uD83D\uDCDA " + obj);           // 📚
                }
            }
            return this;
        }
    }
}
