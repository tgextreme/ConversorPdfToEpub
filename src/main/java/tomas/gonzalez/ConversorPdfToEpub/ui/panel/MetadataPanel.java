package tomas.gonzalez.ConversorPdfToEpub.ui.panel;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.BookMetadata;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.BookProject;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;

/**
 * Panel de edición de metadatos del libro (título, autor, idioma, etc.).
 */
public class MetadataPanel extends JPanel {

    private final JTextField titleField      = new JTextField();
    private final JTextField authorField     = new JTextField();
    private final JTextField publisherField  = new JTextField();
    private final JTextField languageField   = new JTextField();
    private final JTextField subjectField    = new JTextField();
    private final JTextField dateField       = new JTextField();
    private final JTextField identifierField = new JTextField();
    private final JTextArea  descArea        = new JTextArea(3, 20);

    private final JLabel pdfPathLabel    = new JLabel("—");
    private final JLabel totalPagesLabel = new JLabel("—");
    private final JLabel coverStatusLabel = new JLabel("Sin portada");
    private final JButton coverButton     = new JButton("Seleccionar portada…");

    /** Bytes JPEG pendientes hasta que se apliquen los cambios. */
    private byte[] pendingCoverBytes;

    private BookProject currentProject;

    public MetadataPanel() {
        setLayout(new BorderLayout(5, 5));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        buildForm();
    }

    private void buildForm() {
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets  = new Insets(4, 6, 4, 6);
        gc.fill    = GridBagConstraints.HORIZONTAL;
        gc.anchor  = GridBagConstraints.WEST;

        int row = 0;
        addField(form, gc, row++, "Título:",       titleField);
        addField(form, gc, row++, "Autor:",        authorField);
        addField(form, gc, row++, "Editorial:",   publisherField);
        addField(form, gc, row++, "Idioma:",       languageField);
        addField(form, gc, row++, "Materia:",      subjectField);
        addField(form, gc, row++, "Fecha:",        dateField);
        addField(form, gc, row++, "Identificador:", identifierField);

        // Descripción multilinea
        gc.gridx = 0; gc.gridy = row; gc.weightx = 0;
        form.add(new JLabel("Descripción:"), gc);
        gc.gridx = 1; gc.weightx = 1;
        descArea.setLineWrap(true);
        descArea.setWrapStyleWord(true);
        form.add(new JScrollPane(descArea), gc);
        row++;

        // Información de origen (solo lectura)
        gc.gridx = 0; gc.gridy = row; gc.weightx = 0;
        form.add(new JLabel("PDF origen:"), gc);
        gc.gridx = 1; gc.weightx = 1;
        pdfPathLabel.setForeground(Color.GRAY);
        form.add(pdfPathLabel, gc);
        row++;

        gc.gridx = 0; gc.gridy = row; gc.weightx = 0;
        form.add(new JLabel("Páginas:"), gc);
        gc.gridx = 1; gc.weightx = 1;
        totalPagesLabel.setForeground(Color.GRAY);
        form.add(totalPagesLabel, gc);
        row++;

        // Portada
        gc.gridx = 0; gc.gridy = row; gc.weightx = 0;
        form.add(new JLabel("Portada:"), gc);
        gc.gridx = 1; gc.weightx = 1;
        JPanel coverPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        coverStatusLabel.setForeground(Color.GRAY);
        coverPanel.add(coverStatusLabel);
        coverButton.addActionListener(e -> chooseCoverImage());
        coverPanel.add(coverButton);
        form.add(coverPanel, gc);

        // Panel izquierdo para que no se estire verticalmente
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(form, BorderLayout.NORTH);
        add(new JScrollPane(wrapper), BorderLayout.CENTER);

        // Botón aplicar
        JButton applyBtn = new JButton("Aplicar cambios");
        applyBtn.addActionListener(e -> applyChanges());
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        south.add(applyBtn);
        add(south, BorderLayout.SOUTH);

        setFieldsEnabled(false);
    }

    private void addField(JPanel panel, GridBagConstraints gc, int row, String label, JTextField field) {
        gc.gridx = 0; gc.gridy = row; gc.weightx = 0;
        panel.add(new JLabel(label), gc);
        gc.gridx = 1; gc.weightx = 1;
        panel.add(field, gc);
    }

    public void loadProject(BookProject project) {
        this.currentProject = project;
        BookMetadata m = project.getMetadata();
        titleField    .setText(m.getTitle());
        authorField   .setText(m.getAuthor());
        publisherField.setText(m.getPublisher());
        languageField .setText(m.getLanguage());
        subjectField  .setText(m.getSubject());
        dateField     .setText(m.getDate());
        descArea      .setText(m.getDescription());
        identifierField.setText(m.getIdentifier());

        String pdfName = project.getSourcePdfPath() != null
                ? new File(project.getSourcePdfPath()).getName() : "—";
        pdfPathLabel  .setText(pdfName);
        totalPagesLabel.setText(String.valueOf(project.getTotalPages()));

        // Estado portada
        updateCoverLabel(project);
        pendingCoverBytes = null;

        setFieldsEnabled(true);
    }

    public void clear() {
        currentProject = null;
        pendingCoverBytes = null;
        titleField.setText(""); authorField.setText(""); publisherField.setText("");
        languageField.setText(""); subjectField.setText(""); dateField.setText("");
        identifierField.setText("");
        descArea.setText(""); pdfPathLabel.setText("—"); totalPagesLabel.setText("—");
        coverStatusLabel.setText("Sin portada");
        setFieldsEnabled(false);
    }

    private void applyChanges() {
        if (currentProject == null) return;
        BookMetadata m = currentProject.getMetadata();
        m.setTitle      (titleField    .getText().trim());
        m.setAuthor     (authorField   .getText().trim());
        m.setPublisher  (publisherField.getText().trim());
        m.setLanguage   (languageField .getText().trim());
        m.setSubject    (subjectField  .getText().trim());
        m.setDate       (dateField     .getText().trim());
        m.setDescription(descArea      .getText().trim());
        String id = identifierField.getText().trim();
        if (!id.isBlank()) m.setIdentifier(id);
        if (pendingCoverBytes != null) {
            currentProject.setCoverImageBytes(pendingCoverBytes);
            pendingCoverBytes = null;
        }
        currentProject.setModified(true);
        JOptionPane.showMessageDialog(this, "Metadatos actualizados.", "Éxito", JOptionPane.INFORMATION_MESSAGE);
    }

    private void setFieldsEnabled(boolean enabled) {
        titleField.setEnabled(enabled); authorField.setEnabled(enabled);
        publisherField.setEnabled(enabled); languageField.setEnabled(enabled);
        subjectField.setEnabled(enabled); dateField.setEnabled(enabled);
        identifierField.setEnabled(enabled);
        descArea.setEnabled(enabled);
        coverButton.setEnabled(enabled);
    }

    // ── Portada ────────────────────────────────────────────────────────────────────

    private void chooseCoverImage() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Seleccionar imagen de portada");
        chooser.setFileFilter(new FileNameExtensionFilter(
                "Imágenes (*.jpg, *.jpeg, *.png)", "jpg", "jpeg", "png"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File imgFile = chooser.getSelectedFile();
        try {
            pendingCoverBytes = imageFileToJpeg(imgFile);
            coverStatusLabel.setText(imgFile.getName() + " (pendiente)");
            coverStatusLabel.setForeground(new Color(0, 110, 0));
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this,
                    "No se pudo cargar la imagen: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateCoverLabel(BookProject project) {
        boolean hasCover = project.getCoverImageBytes() != null
                && project.getCoverImageBytes().length > 0;
        coverStatusLabel.setText(hasCover ? "Portada detectada del PDF" : "Sin portada");
        coverStatusLabel.setForeground(hasCover ? new Color(0, 100, 0) : Color.GRAY);
    }

    private byte[] imageFileToJpeg(File imageFile) throws IOException {
        BufferedImage img = ImageIO.read(imageFile);
        if (img == null) throw new IOException("Formato de imagen no reconocido");
        // JPEG no admite canal alfa — convertir a RGB
        if (img.getType() != BufferedImage.TYPE_INT_RGB) {
            BufferedImage rgb = new BufferedImage(
                    img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = rgb.createGraphics();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
            g.drawImage(img, 0, 0, null);
            g.dispose();
            img = rgb;
        }
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            ImageIO.write(img, "jpeg", baos);
            return baos.toByteArray();
        }
    }
}
