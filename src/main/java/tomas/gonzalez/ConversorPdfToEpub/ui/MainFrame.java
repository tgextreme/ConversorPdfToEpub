package tomas.gonzalez.ConversorPdfToEpub.ui;

import org.jsoup.Jsoup;
import tomas.gonzalez.ConversorPdfToEpub.application.ConversionPipelineService;
import tomas.gonzalez.ConversorPdfToEpub.domain.analyzer.DocumentStructureAnalyzer;
import tomas.gonzalez.ConversorPdfToEpub.domain.analyzer.HeaderFooterAnalyzer;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.BookProject;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.Chapter;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.ContentBlock;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.HeaderFooterPattern;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.ImportOptions;
import tomas.gonzalez.ConversorPdfToEpub.ui.panel.*;
import tomas.gonzalez.ConversorPdfToEpub.ui.panel.AudioExportPanel;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Ventana principal — diseño inspirado en Calibre.
 *
 * ┌──────────────────────────────────────────────────────────────────┐
 * │  [📂 Abrir PDF]  [🗂 Carpeta]  [🔄 Re-analizar]  [🔎 Enc./Pies]  [💾 EPUB]  │
 * ├─────────────────┬────────────────────────────────────────────────┤
 * │   Árbol de      │  [Vista previa]  [Metadatos]                   │
 * │   capítulos     │                                                │
 * ├─────────────────┴────────────────────────────────────────────────┤
 * │  Consola de proceso                       [barra de estado]      │
 * └──────────────────────────────────────────────────────────────────┘
 *
 * El panel Enc./Pies se abre como ventana flotante no-modal.
 */
public class MainFrame extends JFrame {

    private static final Pattern NOISE_SEPARATOR_LINE = Pattern.compile("^\\s*[_\\-—=~.]{6,}\\s*$");
    private static final Pattern NOISE_TABLE_RULER_LINE = Pattern.compile("^\\s*[+|¦:;_\\-=~.]{8,}\\s*$");

    // ── Servicios ─────────────────────────────────────────────────────────────
    private final ConversionPipelineService pipeline = new ConversionPipelineService();    private final RecentFilesManager recentFiles = new RecentFilesManager();    private BookProject currentProject;

    // ── Paneles ───────────────────────────────────────────────────────────────
    private final BookTreePanel     treePanel          = new BookTreePanel();
    private final PreviewPanel      previewPanel       = new PreviewPanel();
    private final MetadataPanel     metadataPanel      = new MetadataPanel();
    private final AudioExportPanel  audioExportPanel   = new AudioExportPanel();
    private final HeaderFooterPanel headerFooterPanel  =
            new HeaderFooterPanel(pipeline.getHeaderFooterAnalyzer());
    private final LogPanel          logPanel           = new LogPanel();
    private final JTabbedPane       rightTabs          = new JTabbedPane();

    // ── Diálogo flotante de enc./pies (creado una sola vez, lazy) ────────────
    private JDialog encPiesDialog;
    // ── Menú de recientes ────────────────────────────────────────────────────
    private JMenu recentMenu;
    // ── Barra de estado ───────────────────────────────────────────────────────
    private final JLabel       statusLabel = new JLabel("Listo — abre un PDF para comenzar");
    private final JProgressBar progressBar = new JProgressBar();

    // ── Botones del toolbar ───────────────────────────────────────────────────
    private final JButton openBtn    = toolButton("Abrir doc.",    "📂");
    private final JButton folderBtn  = toolButton("Procesar carpeta", "🗂");
    private final JButton mergeBtn   = toolButton("Unir docs", "🧩");
    private final JButton analyzeBtn = toolButton("Re-analizar",   "🔄");
    private final JButton encPiesBtn = toolButton("Enc. / Pies",   "🔎");
    private final JButton exportBtn  = toolButton("Exportar EPUB", "💾");

    public MainFrame() {
        super("Conversor PDF → EPUB");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1200, 740);
        setMinimumSize(new Dimension(900, 560));
        setLocationRelativeTo(null);

        headerFooterPanel.setOnReanalyzed(this::reanalyzeWithCurrentPatterns);
        initLayout();
        updateButtonStates();
    }

    // ── Construcción del layout ───────────────────────────────────────────────

    private void initLayout() {
        setJMenuBar(buildMenuBar());
        add(buildToolBar(), BorderLayout.NORTH);
        add(buildCenter(),  BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);
    }

    private JSplitPane buildCenter() {
        rightTabs.addTab("Vista previa", previewPanel);
        rightTabs.addTab("Metadatos",    metadataPanel);
        rightTabs.addTab("🔊 Audio",     audioExportPanel);
        int audioTabIndex = rightTabs.indexOfComponent(audioExportPanel);
        if (audioTabIndex >= 0) {
            rightTabs.setForegroundAt(audioTabIndex, Color.RED);
        }

        treePanel.setOnChapterSelected(chapter -> {
            rightTabs.setSelectedComponent(previewPanel);
            previewPanel.showChapter(chapter);
        });

        JSplitPane hSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, treePanel, rightTabs);
        hSplit.setDividerLocation(230);
        hSplit.setOneTouchExpandable(true);

        // Log inferior compacto
        JPanel logWrapper = new JPanel(new BorderLayout());
        logWrapper.setBorder(BorderFactory.createMatteBorder(
                1, 0, 0, 0, UIManager.getColor("Separator.foreground")));
        logWrapper.add(logPanel, BorderLayout.CENTER);
        logWrapper.setPreferredSize(new Dimension(0, 120));

        JSplitPane vSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, hSplit, logWrapper);
        vSplit.setResizeWeight(0.82);
        vSplit.setOneTouchExpandable(true);
        return vSplit;
    }

    // ── Menú (mínimo — sólo shortcuts de teclado) ────────────────────────────

    private JMenuBar buildMenuBar() {
        JMenuBar bar = new JMenuBar();

        JMenu fileMenu = new JMenu("Archivo");
        fileMenu.setMnemonic(KeyEvent.VK_A);

        JMenuItem openItem = new JMenuItem("Abrir documento…");
        openItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, KeyEvent.CTRL_DOWN_MASK));
        openItem.addActionListener(e -> openPdf());

        JMenu folderSubMenu = new JMenu("Procesar carpeta");
        JMenuItem folderPdfItem = new JMenuItem("Solo PDF…");
        folderPdfItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O,
            KeyEvent.CTRL_DOWN_MASK | KeyEvent.SHIFT_DOWN_MASK));
        folderPdfItem.addActionListener(e -> processFolder(FolderFileType.PDF_ONLY));

        JMenuItem folderEpubItem = new JMenuItem("Solo EPUB…");
        folderEpubItem.addActionListener(e -> processFolder(FolderFileType.EPUB_ONLY));

        JMenuItem folderBothItem = new JMenuItem("PDF y EPUB…");
        folderBothItem.addActionListener(e -> processFolder(FolderFileType.PDF_AND_EPUB));

        folderSubMenu.add(folderPdfItem);
        folderSubMenu.add(folderEpubItem);
        folderSubMenu.add(folderBothItem);

        JMenuItem mergeItem = new JMenuItem("Unir documentos…");
        mergeItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_U, KeyEvent.CTRL_DOWN_MASK));
        mergeItem.addActionListener(e -> mergeDocuments());

        JMenuItem exportItem = new JMenuItem("Exportar EPUB…");
        exportItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_E, KeyEvent.CTRL_DOWN_MASK));
        exportItem.addActionListener(e -> exportEpub());

        JMenuItem exitItem = new JMenuItem("Salir");
        exitItem.addActionListener(e -> System.exit(0));

        fileMenu.add(openItem);
        fileMenu.add(folderSubMenu);
        fileMenu.add(mergeItem);
        fileMenu.add(exportItem);
        fileMenu.addSeparator();

        recentMenu = new JMenu("Recientes");
        fileMenu.add(recentMenu);
        refreshRecentMenu();
        fileMenu.addSeparator();

        fileMenu.add(exitItem);

        JMenu helpMenu = new JMenu("Ayuda");
        JMenuItem aboutItem = new JMenuItem("Acerca de…");
        aboutItem.addActionListener(e -> showAbout());
        helpMenu.add(aboutItem);

        bar.add(fileMenu);

        JMenu optionsMenu = new JMenu("Opciones");
        optionsMenu.setMnemonic(KeyEvent.VK_O);
        JMenuItem prefsItem = new JMenuItem("Preferencias…");
        prefsItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_COMMA, KeyEvent.CTRL_DOWN_MASK));
        prefsItem.addActionListener(e -> new SettingsDialog(this).setVisible(true));
        optionsMenu.add(prefsItem);

        bar.add(optionsMenu);
        bar.add(helpMenu);
        return bar;
    }

    // ── Toolbar estilo Calibre ────────────────────────────────────────────────

    private JToolBar buildToolBar() {
        JToolBar tb = new JToolBar();
        tb.setFloatable(false);
        tb.setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));

        openBtn   .addActionListener(e -> openPdf());
        folderBtn .addActionListener(e -> showFolderProcessPopup());
        mergeBtn  .addActionListener(e -> mergeDocuments());
        analyzeBtn.addActionListener(e -> reAnalyze());
        encPiesBtn.addActionListener(e -> openEncPiesDialog());
        exportBtn .addActionListener(e -> exportEpub());

        tb.add(openBtn);
        tb.add(folderBtn);
        tb.add(mergeBtn);
        tb.addSeparator(new Dimension(6, 0));
        tb.add(analyzeBtn);
        tb.add(encPiesBtn);
        tb.addSeparator(new Dimension(6, 0));
        tb.add(exportBtn);
        return tb;
    }

    // ── Barra de estado ───────────────────────────────────────────────────────

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout(6, 0));
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0,
                        UIManager.getColor("Separator.foreground")),
                BorderFactory.createEmptyBorder(4, 10, 4, 10)));

        progressBar.setPreferredSize(new Dimension(160, 12));
        progressBar.setVisible(false);

        bar.add(statusLabel, BorderLayout.WEST);
        bar.add(progressBar, BorderLayout.EAST);
        return bar;
    }

    // ── Acciones ──────────────────────────────────────────────────────────────

    private void openPdf() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Abrir documento");
        chooser.addChoosableFileFilter(new FileNameExtensionFilter(
                "Archivos PDF (*.pdf)", "pdf"));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter(
                "Documentos HTML (*.html, *.htm, *.xhtml)", "html", "htm", "xhtml"));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter(
                "Markdown (*.md, *.markdown)", "md", "markdown"));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter(
                "Microsoft Word (*.docx)", "docx"));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter(
                "OpenDocument Text (*.odt, *.ott)", "odt", "ott"));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter(
                "Texto plano (*.txt)", "txt"));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter(
                "Todos los formatos soportados",
                "pdf", "html", "htm", "xhtml", "md", "markdown", "docx", "odt", "ott", "txt"));
        chooser.setFileFilter(chooser.getChoosableFileFilters()[chooser.getChoosableFileFilters().length - 1]);
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File docFile = chooser.getSelectedFile();
        openDocumentFile(docFile);
    }

    /**
     * Abre un documento (PDF u otro formato soportado) mostrando el diálogo de opciones
     * solo cuando corresponde (PDF), y enrutando al importador adecuado.
     */
    private void openDocumentFile(File docFile) {
        boolean isPdf = ConversionPipelineService.fileExtension(docFile).equals("pdf");

        if (isPdf) {
            ImportOptions options = new ImportOptionsDialog(this, docFile, pipeline.isOcrAvailable()).showAndGet();
            if (options == null) return;

            setStatus("Procesando " + docFile.getName() + "…", true);
            logPanel.log("Abriendo PDF: " + docFile.getAbsolutePath());
            if (options.isUseOcr())
                logPanel.log("OCR activado — idioma: " + options.getOcrLanguage());

            new SwingWorker<BookProject, String>() {
                @Override protected BookProject doInBackground() throws Exception {
                    return pipeline.importAndAnalyze(docFile, options, this::publish);
                }
                @Override protected void process(List<String> chunks) { chunks.forEach(logPanel::log); }
                @Override protected void done() {
                    try {
                        currentProject = get();
                        loadProjectIntoUI(currentProject);
                        recentFiles.addRecentFile(docFile);
                        refreshRecentMenu();
                    } catch (InterruptedException | ExecutionException ex) {
                        handleError("Error al procesar el PDF", ex);
                    }
                }
            }.execute();
        } else {
            setStatus("Procesando " + docFile.getName() + "…", true);
            logPanel.log("Abriendo documento: " + docFile.getAbsolutePath());

            new SwingWorker<BookProject, String>() {
                @Override protected BookProject doInBackground() throws Exception {
                    return pipeline.importDocument(docFile, this::publish);
                }
                @Override protected void process(List<String> chunks) { chunks.forEach(logPanel::log); }
                @Override protected void done() {
                    try {
                        currentProject = get();
                        loadProjectIntoUI(currentProject);
                        recentFiles.addRecentFile(docFile);
                        refreshRecentMenu();
                    } catch (InterruptedException | ExecutionException ex) {
                        handleError("Error al importar el documento", ex);
                    }
                }
            }.execute();
        }
    }

    /** Carga un proyecto en todos los paneles de la UI y actualiza el estado. */
    private void loadProjectIntoUI(BookProject project) {
        treePanel         .loadProject(project);
        metadataPanel     .loadProject(project);
        headerFooterPanel .loadProject(project);
        audioExportPanel  .setProject(project);
        previewPanel      .clear();
        int caps = project.getChapters().size();
        setStatus("Listo — " + caps + " capítulo(s) detectado(s)", false);
        logPanel.log("Proyecto listo. Capítulos: " + caps
                + "  |  Bloques: " + project.getTotalBlocks());
        updateButtonStates();
    }

    private void showFolderProcessPopup() {
        JPopupMenu popup = new JPopupMenu();

        JMenuItem pdfOnly = new JMenuItem("Solo PDF…");
        pdfOnly.addActionListener(e -> processFolder(FolderFileType.PDF_ONLY));
        popup.add(pdfOnly);

        JMenuItem epubOnly = new JMenuItem("Solo EPUB…");
        epubOnly.addActionListener(e -> processFolder(FolderFileType.EPUB_ONLY));
        popup.add(epubOnly);

        JMenuItem both = new JMenuItem("PDF y EPUB…");
        both.addActionListener(e -> processFolder(FolderFileType.PDF_AND_EPUB));
        popup.add(both);

        popup.show(folderBtn, 0, folderBtn.getHeight());
    }

    private void processFolder(FolderFileType fileType) {
        File inputFolder = chooseDirectory("Selecciona la carpeta con PDFs/EPUBs", null);
        if (inputFolder == null) return;

        ImportOptions options = new ImportOptionsDialog(this, inputFolder, pipeline.isOcrAvailable()).showAndGet();
        if (options == null) return;

        ExportCleanupChoice cleanupChoice = askExportCleanupChoice();
        if (cleanupChoice == ExportCleanupChoice.CANCEL) return;
        final boolean cleanNoise = cleanupChoice == ExportCleanupChoice.CLEAN_NOISE;

        Object[] modeOptions = {"Un EPUB por archivo", "Unir todo en un EPUB", "Cancelar"};
        int mode = JOptionPane.showOptionDialog(
                this,
                "Elige cómo guardar el resultado de la carpeta procesada.",
                "Modo de salida",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                modeOptions,
                modeOptions[0]);
        if (mode == 2 || mode == JOptionPane.CLOSED_OPTION) return;

        final boolean mergeIntoSingle = mode == 1;
        final File singleOutputFile;

        if (mergeIntoSingle) {
            JFileChooser outChooser = new JFileChooser();
            outChooser.setDialogTitle("Guardar EPUB combinado de carpeta");
            outChooser.setSelectedFile(new File(stripExtension(inputFolder.getName()) + "-combinado.epub"));
            outChooser.setFileFilter(new FileNameExtensionFilter("Archivos EPUB (*.epub)", "epub"));
            if (outChooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
            File selected = outChooser.getSelectedFile();
            if (!selected.getName().toLowerCase().endsWith(".epub")) {
                selected = new File(selected.getAbsolutePath() + ".epub");
            }
            singleOutputFile = selected;
        } else {
            singleOutputFile = null;
        }

        final File outputFolder;
        if (!mergeIntoSingle) {
            outputFolder = chooseDirectory("Selecciona la carpeta de salida para los EPUB", inputFolder);
            if (outputFolder == null) return;
        } else {
            outputFolder = null;
        }

        setStatus("Procesando carpeta…", true);
        logPanel.log("Carpeta origen: " + inputFolder.getAbsolutePath());
        if (mergeIntoSingle) {
            logPanel.log("Salida EPUB único: " + singleOutputFile.getAbsolutePath());
        } else {
            logPanel.log("Carpeta salida: " + outputFolder.getAbsolutePath());
        }
        logPanel.log("Formatos: " + fileType.label() + " — búsqueda recursiva activada.");
        if (options.isUseOcr()) {
            logPanel.log("OCR activado — idioma: " + options.getOcrLanguage());
        }
        if (cleanNoise) {
            logPanel.log("Limpieza previa activada: se eliminarán tablas detectadas y líneas de separadores (____, ----, ====).");
        }

        if (mergeIntoSingle) {
            new SwingWorker<MergeResult, String>() {
                @Override
                protected MergeResult doInBackground() throws Exception {
                    return processFolderAsSingleEpub(inputFolder.toPath(), options, fileType, singleOutputFile, cleanNoise, msg -> publish(msg));
                }

                @Override
                protected void process(List<String> chunks) {
                    chunks.forEach(logPanel::log);
                }

                @Override
                protected void done() {
                    try {
                        MergeResult result = get();
                        currentProject = result.project();
                        treePanel.loadProject(currentProject);
                        metadataPanel.loadProject(currentProject);
                        headerFooterPanel.loadProject(currentProject);
                        previewPanel.clear();
                        updateButtonStates();

                        setStatus("Carpeta unida — " + result.mergedInputs() + " documento(s)", false);
                        JOptionPane.showMessageDialog(MainFrame.this,
                                "EPUB combinado generado correctamente:\n" + singleOutputFile.getAbsolutePath()
                                        + "\n\nEntradas unidas: " + result.mergedInputs(),
                                "Procesamiento por carpeta completado", JOptionPane.INFORMATION_MESSAGE);
                    } catch (InterruptedException | ExecutionException ex) {
                        handleError("Error al procesar y unir la carpeta", ex);
                    }
                }
            }.execute();
            return;
        }

        new SwingWorker<BatchProcessResult, String>() {
            @Override
            protected BatchProcessResult doInBackground() throws Exception {
                return processFolderRecursively(inputFolder.toPath(), outputFolder.toPath(), options, fileType, cleanNoise, msg -> publish(msg));
            }

            @Override
            protected void process(List<String> chunks) {
                chunks.forEach(logPanel::log);
            }

            @Override
            protected void done() {
                try {
                    BatchProcessResult result = get();
                    if (result.lastProject() != null) {
                        currentProject = result.lastProject();
                        treePanel.loadProject(currentProject);
                        metadataPanel.loadProject(currentProject);
                        headerFooterPanel.loadProject(currentProject);
                        previewPanel.clear();
                        updateButtonStates();
                    }

                    String status = "Carpeta procesada — " + result.exportedCount()
                            + " EPUB(s), " + result.failedCount() + " fallo(s)";
                    setStatus(status, false);
                    logPanel.log(status);
                    if (!result.failures().isEmpty()) {
                        logPanel.log("Fallos:");
                        result.failures().forEach(logPanel::log);
                    }

                    JOptionPane.showMessageDialog(MainFrame.this,
                            buildBatchSummary(result, outputFolder),
                            "Procesamiento por carpeta completado",
                            result.failedCount() == 0 ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
                } catch (InterruptedException | ExecutionException ex) {
                    handleError("Error al procesar la carpeta", ex);
                }
            }
        }.execute();
    }

    private MergeResult processFolderAsSingleEpub(Path inputFolder,
                                                  ImportOptions options,
                                                  FolderFileType fileType,
                                                  File outputFile,
                                                  boolean cleanNoise,
                                                  java.util.function.Consumer<String> log) throws IOException {
        List<Path> files = collectFiles(inputFolder, fileType);
        if (files.isEmpty()) {
            throw new IOException("No se encontraron archivos " + fileType.label() + " en la carpeta seleccionada.");
        }

        List<File> selected = files.stream().map(Path::toFile).collect(Collectors.toList());
        MergeOptions mergeOptions = new MergeOptions(
                stripExtension(outputFile.getName()),
                options.isAutoDetectHeaderFooter(),
                options.isRemoveIndexPages(),
                options.isAutoDetectOcrNeeded(),
                options.isUseOcr(),
                options.getOcrLanguage());

        log.accept("Archivos encontrados " + fileType.label() + ": " + selected.size());
        return mergeDocumentsIntoSingleEpub(selected, mergeOptions, outputFile, cleanNoise, log);
    }

    private void mergeDocuments() {
        MergeDocumentsDialog dlg = new MergeDocumentsDialog(this, pipeline.isOcrAvailable());
        MergeDocumentsDialog.MergeRequest req = dlg.showAndGet();
        if (req == null) return;

        List<File> selected = req.files();

        JFileChooser outChooser = new JFileChooser();
        outChooser.setDialogTitle("Guardar EPUB combinado");
        outChooser.setSelectedFile(new File("documento-combinado.epub"));
        outChooser.setFileFilter(new FileNameExtensionFilter("Archivos EPUB (*.epub)", "epub"));
        if (outChooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File outputFile = outChooser.getSelectedFile();
        if (!outputFile.getName().toLowerCase().endsWith(".epub")) {
            outputFile = new File(outputFile.getAbsolutePath() + ".epub");
        }

        MergeOptions mergeOptions = new MergeOptions(
                req.title(),
                req.autoDetectHeaderFooter(),
                req.removeIndexPages(),
                req.autoDetectOcrForPdf(),
                req.useOcrForPdf(),
                req.ocrLanguage());

        ExportCleanupChoice cleanupChoice = askExportCleanupChoice();
        if (cleanupChoice == ExportCleanupChoice.CANCEL) return;
        final boolean cleanNoise = cleanupChoice == ExportCleanupChoice.CLEAN_NOISE;

        final File finalOutputFile = outputFile;
        setStatus("Uniendo documentos…", true);
        logPanel.log("Unión de documentos iniciada (" + selected.size() + " archivos).");
        if (cleanNoise) {
            logPanel.log("Limpieza previa activada para unión: tablas y separadores de ruido se eliminarán antes de exportar.");
        }

        new SwingWorker<MergeResult, String>() {
            @Override
            protected MergeResult doInBackground() throws Exception {
                return mergeDocumentsIntoSingleEpub(selected, mergeOptions, finalOutputFile, cleanNoise, msg -> publish(msg));
            }

            @Override
            protected void process(List<String> chunks) {
                chunks.forEach(logPanel::log);
            }

            @Override
            protected void done() {
                try {
                    MergeResult result = get();
                    currentProject = result.project();
                    treePanel.loadProject(currentProject);
                    metadataPanel.loadProject(currentProject);
                    headerFooterPanel.loadProject(currentProject);
                    previewPanel.clear();
                    updateButtonStates();

                    setStatus("Unión completada — " + result.mergedInputs() + " documento(s)", false);
                    JOptionPane.showMessageDialog(MainFrame.this,
                            "EPUB combinado generado correctamente:\n" + finalOutputFile.getAbsolutePath()
                            + "\n\nEntradas unidas: " + result.mergedInputs(),
                            "Unión completada", JOptionPane.INFORMATION_MESSAGE);
                } catch (InterruptedException | ExecutionException ex) {
                    handleError("Error al unir documentos", ex);
                }
            }
        }.execute();
    }

    private void reAnalyze() {
        if (currentProject == null) return;
        setStatus("Re-analizando…", true);
        logPanel.log("Re-análisis estructural…");

        new SwingWorker<Void, String>() {
            @Override protected Void doInBackground() throws Exception {
                pipeline.reanalyzeStructure(currentProject, this::publish);
                return null;
            }
            @Override protected void process(List<String> chunks) { chunks.forEach(logPanel::log); }
            @Override protected void done() {
                try {
                    get();
                    treePanel.loadProject(currentProject);
                    audioExportPanel.setProject(currentProject);
                    previewPanel.clear();
                    setStatus("Re-análisis — "
                            + currentProject.getChapters().size() + " capítulo(s)", false);
                } catch (InterruptedException | ExecutionException ex) {
                    handleError("Error en re-análisis", ex);
                }
            }
        }.execute();
    }

    // ── Menú de recientes ─────────────────────────────────────────────────────

    private void refreshRecentMenu() {
        recentMenu.removeAll();
        List<File> files = recentFiles.getRecentFiles();
        if (files.isEmpty()) {
            JMenuItem empty = new JMenuItem("(ninguno)");
            empty.setEnabled(false);
            recentMenu.add(empty);
        } else {
            for (File f : files) {
                JMenuItem item = new JMenuItem(f.getName());
                item.setToolTipText(f.getAbsolutePath());
                item.addActionListener(e -> openPdfFile(f));
                recentMenu.add(item);
            }
        }
    }

    /** Abre directamente un fichero reciente sin mostrar el selector de archivo. */
    private void openPdfFile(File pdfFile) {
        openDocumentFile(pdfFile);
    }

    @SuppressWarnings("unused") // kept for binary compatibility — use openDocumentFile instead
    private void openPdfFileOld(File pdfFile) {
        ImportOptions options = new ImportOptionsDialog(this, pdfFile, pipeline.isOcrAvailable()).showAndGet();
        if (options == null) return;

        setStatus("Procesando " + pdfFile.getName() + "…", true);
        logPanel.log("Abriendo: " + pdfFile.getAbsolutePath());

        new SwingWorker<BookProject, String>() {
            @Override
            protected BookProject doInBackground() throws Exception {
                return pipeline.importAndAnalyze(pdfFile, options, this::publish);
            }
            @Override
            protected void process(List<String> chunks) { chunks.forEach(logPanel::log); }
            @Override
            protected void done() {
                try {
                    currentProject = get();
                    treePanel.loadProject(currentProject);
                    metadataPanel.loadProject(currentProject);
                    headerFooterPanel.loadProject(currentProject);
                    previewPanel.clear();
                    int caps = currentProject.getChapters().size();
                    setStatus("Listo — " + caps + " capítulo(s) detectado(s)", false);
                    logPanel.log("Proyecto listo. Capítulos: " + caps
                            + "  |  Bloques: " + currentProject.getTotalBlocks());
                    recentFiles.addRecentFile(pdfFile);
                    refreshRecentMenu();
                    updateButtonStates();
                } catch (InterruptedException | ExecutionException ex) {
                    handleError("Error al procesar el PDF", ex);
                }
            }
        }.execute();
    }

    private void openEncPiesDialog() {
        if (currentProject == null) {
            JOptionPane.showMessageDialog(this,
                    "Abre un PDF primero.", "Sin proyecto", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (encPiesDialog == null) {
            encPiesDialog = new JDialog(this, "Encabezados y Pies de Página", false);
            encPiesDialog.setDefaultCloseOperation(JDialog.HIDE_ON_CLOSE);
            encPiesDialog.setSize(860, 540);
            encPiesDialog.setLocationRelativeTo(this);
            encPiesDialog.add(headerFooterPanel);
        }
        encPiesDialog.setVisible(true);
        encPiesDialog.toFront();
    }

    private void exportEpub() {
        if (currentProject == null) {
            JOptionPane.showMessageDialog(this,
                    "Primero abre y analiza un archivo PDF.",
                    "Sin proyecto", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String suggestedName = currentProject.getMetadata().getTitle()
                .replaceAll("[^\\w\\s\\-áéíóúñÁÉÍÓÚÑ]", "_").trim();

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Guardar archivo EPUB");
        chooser.setSelectedFile(new File(suggestedName + ".epub"));
        chooser.setFileFilter(new FileNameExtensionFilter("Archivos EPUB (*.epub)", "epub"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File out = chooser.getSelectedFile();
        if (!out.getName().toLowerCase().endsWith(".epub")) out = new File(out.getAbsolutePath() + ".epub");

        ExportCleanupChoice cleanupChoice = askExportCleanupChoice();
        if (cleanupChoice == ExportCleanupChoice.CANCEL) return;
        final boolean cleanNoise = cleanupChoice == ExportCleanupChoice.CLEAN_NOISE;

        final File outputFile = out;
        setStatus("Generando EPUB…", true);
        logPanel.log("Exportando a: " + outputFile.getAbsolutePath());
        if (cleanNoise) {
            logPanel.log("Limpieza previa activada: se quitarán tablas y separadores de ruido antes de exportar.");
        }

        new SwingWorker<Void, String>() {
            @Override
            protected Void doInBackground() throws Exception {
                boolean includeImages = AppSettingsManager.getInstance().getSettings().isIncludeImagesInEpub();
                BookProject projectToExport = prepareProjectForExport(currentProject, cleanNoise, msg -> publish(msg));
                pipeline.exportEpub(projectToExport, outputFile, includeImages, msg -> publish(msg));
                return null;
            }

            @Override
            protected void process(List<String> chunks) { chunks.forEach(logPanel::log); }

            @Override
            protected void done() {
                try {
                    get();
                    setStatus("EPUB guardado: " + outputFile.getName(), false);
                    logPanel.log("Exportación exitosa → " + outputFile.getAbsolutePath());
                    JOptionPane.showMessageDialog(MainFrame.this,
                            "EPUB generado correctamente:\n" + outputFile.getAbsolutePath(),
                            "Exportación completada", JOptionPane.INFORMATION_MESSAGE);
                } catch (InterruptedException | ExecutionException ex) {
                    handleError("Error al exportar el EPUB", ex);
                }
            }
        }.execute();
    }

    private void showAbout() {
        JOptionPane.showMessageDialog(this,
                "<html>"
                + "<b>Conversor PDF → EPUB</b><br>"
                + "v1.0<br><br>"
                + "Apache PDFBox 3  ·  jsoup  ·  FlatLaf  ·  Java 21<br><br>"
                + "<b>Hecho por Tomás González</b><br>"
                + "<small>Desarrollador · Formador · Técnico informático</small><br><br>"
                + "<small>¿Necesitas soporte técnico o quieres colaborar?</small><br>"
                + "<small>Escríbeme a: <b>tgextreme89@gmail.com</b></small>"
                + "</html>",
                "Acerca de", JOptionPane.INFORMATION_MESSAGE);
    }

    // ── Utilidades ────────────────────────────────────────────────────────────

    private void setStatus(String message, boolean showProgress) {
        SwingUtilities.invokeLater(() -> {
            statusLabel.setText(message);
            progressBar.setIndeterminate(showProgress);
            progressBar.setVisible(showProgress);
        });
    }

    private void reanalyzeWithCurrentPatterns() {
        if (currentProject == null) return;
        setStatus("Re-analizando con patrones de enc./pies…", true);
        logPanel.log("Re-análisis con patrones de encabezados/pies…");

        new SwingWorker<Void, String>() {
            @Override
            protected Void doInBackground() throws Exception {
                pipeline.reanalyzeStructure(currentProject, this::publish);
                return null;
            }

            @Override
            protected void process(List<String> chunks) { chunks.forEach(logPanel::log); }

            @Override
            protected void done() {
                try {
                    get();
                    treePanel.loadProject(currentProject);
                    audioExportPanel.setProject(currentProject);
                    previewPanel.clear();
                    setStatus("Re-análisis completado — "
                            + currentProject.getChapters().size() + " capítulo(s)", false);
                    logPanel.log("Re-análisis con limpieza finalizado.");
                } catch (InterruptedException | ExecutionException ex) {
                    handleError("Error en re-análisis", ex);
                }
            }
        }.execute();
    }

    private void updateButtonStates() {
        boolean has = currentProject != null;
        analyzeBtn.setEnabled(has);
        encPiesBtn.setEnabled(has);
        exportBtn .setEnabled(has);
    }

    private File chooseDirectory(String title, File initialSelection) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(title);
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setAcceptAllFileFilterUsed(false);
        if (initialSelection != null) chooser.setSelectedFile(initialSelection);
        return chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION
                ? chooser.getSelectedFile()
                : null;
    }

    private BatchProcessResult processFolderRecursively(Path inputFolder, Path outputFolder,
                                                        ImportOptions options,
                                                        FolderFileType fileType,
                                                        boolean cleanNoise,
                                                        java.util.function.Consumer<String> log) throws IOException {
        List<Path> files = collectFiles(inputFolder, fileType);
        if (files.isEmpty()) {
            throw new IOException("No se encontraron archivos " + fileType.label() + " en la carpeta seleccionada.");
        }

        Files.createDirectories(outputFolder);
        log.accept("Archivos encontrados " + fileType.label() + ": " + files.size());

        int exported = 0;
        int failed = 0;
        BookProject lastProject = null;
        List<String> failures = new ArrayList<>();

        for (int index = 0; index < files.size(); index++) {
            Path filePath = files.get(index);
            Path relative = inputFolder.relativize(filePath);
            Path outputPath = resolveOutputPath(outputFolder, relative);

            log.accept("[" + (index + 1) + "/" + files.size() + "] " + relative);
            try {
                Files.createDirectories(outputPath.getParent());
                BookProject project;
                String ext2 = ConversionPipelineService.fileExtension(filePath.toFile());
                if (ext2.equals("epub")) {
                    // Misma lógica que "Unir documentos"
                    project = importEpubProject(filePath.toFile(),
                            options.isAutoDetectHeaderFooter(), options.isRemoveIndexPages(), log);
                } else if (pipeline.isNonPdfFormat(filePath.toFile())) {
                    project = pipeline.importDocument(filePath.toFile(), log);
                } else {
                    project = pipeline.importAndAnalyze(filePath.toFile(), options, log);
                }
                boolean includeImages = AppSettingsManager.getInstance().getSettings().isIncludeImagesInEpub();
                BookProject projectToExport = prepareProjectForExport(project, cleanNoise, log);
                pipeline.exportEpub(projectToExport, outputPath.toFile(), includeImages, log);
                lastProject = project;
                exported++;
                log.accept("  OK → " + outputPath);
            } catch (Exception ex) {
                failed++;
                String failure = "  ERROR " + relative + " → " + ex.getMessage();
                failures.add(failure);
                log.accept(failure);
            }
        }

        return new BatchProcessResult(exported, failed, failures, lastProject);
    }

    private List<Path> collectFiles(Path rootFolder, FolderFileType type) throws IOException {
        try (Stream<Path> stream = Files.walk(rootFolder)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(path -> {
                        String name = path.getFileName().toString().toLowerCase();
                        return switch (type) {
                            case PDF_ONLY     -> name.endsWith(".pdf");
                            case EPUB_ONLY    -> name.endsWith(".epub");
                            case PDF_AND_EPUB -> name.endsWith(".pdf") || name.endsWith(".epub");
                            case ALL_FORMATS  -> ConversionPipelineService.SUPPORTED_EXTENSIONS
                                    .stream().anyMatch(ext -> name.endsWith("." + ext));
                        };
                    })
                    .sorted(Comparator.naturalOrder())
                    .collect(Collectors.toList());
        }
    }

    private Path resolveOutputPath(Path outputFolder, Path relativeFilePath) {
        String epubFileName = stripExtension(relativeFilePath.getFileName().toString()) + ".epub";
        Path relativeParent = relativeFilePath.getParent();
        return relativeParent == null
                ? outputFolder.resolve(epubFileName)
                : outputFolder.resolve(relativeParent).resolve(epubFileName);
    }

    private String buildBatchSummary(BatchProcessResult result, File outputFolder) {
        StringBuilder summary = new StringBuilder();
        summary.append("Proceso completado.\n\n")
                .append("EPUBs generados: ").append(result.exportedCount()).append("\n")
                .append("Fallos: ").append(result.failedCount()).append("\n")
                .append("Salida: ").append(outputFolder.getAbsolutePath());
        if (!result.failures().isEmpty()) {
            summary.append("\n\nPrimer error:\n")
                    .append(result.failures().get(0));
        }
        return summary.toString();
    }

    private void handleError(String context, Exception ex) {
        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
        setStatus("Error", false);
        String friendly = friendlyErrorMessage(cause);
        logPanel.log("ERROR: " + friendly);
        JOptionPane.showMessageDialog(this,
                context + ":\n" + friendly,
                "Error", JOptionPane.ERROR_MESSAGE);
    }

    private String friendlyErrorMessage(Throwable cause) {
        String msg = cause != null ? String.valueOf(cause.getMessage()) : "Error inesperado";
        if (msg == null || msg.isBlank()) {
            msg = cause != null ? cause.toString() : "Error inesperado";
        }

        String normalized = msg.replace('\\', '/');
        if (normalized.contains("org/apache/pdfbox/Loader")) {
            return "Faltan dependencias de PDFBox en tiempo de ejecución. "
                    + "Ejecuta con el JAR empaquetado (mvn package) o usa el launcher portable/instalador.";
        }
        return msg;
    }

    private MergeResult mergeDocumentsIntoSingleEpub(List<File> files,
                                                      MergeOptions options,
                                                      File outputFile,
                                                      boolean cleanNoise,
                                                      java.util.function.Consumer<String> log) throws IOException {
        ImportOptions pdfOptions = new ImportOptions();
        pdfOptions.setAutoDetectHeaderFooter(options.autoDetectHeaderFooter());
        pdfOptions.setRemoveIndexPages(options.removeIndexPages());
        pdfOptions.setAutoDetectOcrNeeded(options.autoDetectOcrForPdf());
        pdfOptions.setUseOcr(options.useOcrForPdf());
        pdfOptions.setOcrLanguage(options.ocrLanguage());

        List<BookProject> projects = new ArrayList<>();
        int processed = 0;
        for (File file : files) {
            String lower = file.getName().toLowerCase();
            if (lower.endsWith(".pdf")) {
                log.accept("Procesando PDF: " + file.getName());
                projects.add(pipeline.importAndAnalyze(file, pdfOptions, log));
                processed++;
            } else if (lower.endsWith(".epub")) {
                log.accept("Procesando EPUB: " + file.getName());
                projects.add(importEpubProject(file, options.autoDetectHeaderFooter(), options.removeIndexPages(), log));
                processed++;
            } else if (pipeline.isNonPdfFormat(file)) {
                log.accept("Procesando documento (" + ConversionPipelineService.fileExtension(file).toUpperCase() + "): " + file.getName());
                projects.add(pipeline.importDocument(file, log));
                processed++;
            } else {
                log.accept("Omitido (formato no soportado): " + file.getName());
            }
        }

        if (projects.isEmpty()) {
            throw new IOException("No se pudo procesar ningún archivo compatible (PDF/EPUB).");
        }

        BookProject merged = mergeProjects(projects, options.title());
        boolean includeImages = AppSettingsManager.getInstance().getSettings().isIncludeImagesInEpub();
        BookProject projectToExport = prepareProjectForExport(merged, cleanNoise, log);
        pipeline.exportEpub(projectToExport, outputFile, includeImages, log);
        return new MergeResult(merged, processed);
    }

    private ExportCleanupChoice askExportCleanupChoice() {
        Object[] options = {
                "Sí, limpiar ruido",
                "No, exportar tal cual",
                "Cancelar"
        };

        int selected = JOptionPane.showOptionDialog(
                this,
                "Antes de exportar, ¿quieres eliminar posibles tablas falsas y líneas de ruido\n"
                        + "como separadores de guiones bajos (__________), guiones (------) o iguales (======)?\n\n"
                        + "Recomendado para mejorar la calidad del audiolibro.",
                "Limpieza previa de texto",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                options,
                options[0]
        );

        if (selected == 0) return ExportCleanupChoice.CLEAN_NOISE;
        if (selected == 1) return ExportCleanupChoice.KEEP_AS_IS;
        return ExportCleanupChoice.CANCEL;
    }

    private BookProject prepareProjectForExport(BookProject source,
                                                boolean cleanNoise,
                                                java.util.function.Consumer<? super String> log) {
        if (!cleanNoise || source == null) return source;

        BookProject copy = deepCopyProject(source);
        int removedTables = 0;
        int removedNoiseLines = 0;

        for (Chapter chapter : copy.getChapters()) {
            List<ContentBlock> kept = new ArrayList<>();
            for (ContentBlock block : chapter.getBlocks()) {
                if (block.getType() == tomas.gonzalez.ConversorPdfToEpub.domain.model.ContentBlockType.TABLE) {
                    removedTables++;
                    continue;
                }

                String cleaned = cleanupBlockText(block.getText());
                int beforeLines = countLines(block.getText());
                int afterLines = countLines(cleaned);
                if (afterLines < beforeLines) {
                    removedNoiseLines += (beforeLines - afterLines);
                }

                if (cleaned.isBlank()) {
                    continue;
                }

                block.setText(cleaned);
                kept.add(block);
            }
            chapter.setBlocks(kept);
        }

        if (log != null) {
            log.accept("  Limpieza previa aplicada: tablas eliminadas=" + removedTables
                    + ", líneas de ruido eliminadas=" + removedNoiseLines + ".");
        }

        return copy;
    }

    private String cleanupBlockText(String text) {
        if (text == null || text.isBlank()) return "";

        String[] lines = text.split("\\n", -1);
        List<String> kept = new ArrayList<>(lines.length);
        for (String line : lines) {
            if (isNoiseLine(line)) continue;
            kept.add(line);
        }

        while (!kept.isEmpty() && kept.get(0).isBlank()) {
            kept.remove(0);
        }
        while (!kept.isEmpty() && kept.get(kept.size() - 1).isBlank()) {
            kept.remove(kept.size() - 1);
        }

        return String.join("\n", kept).replaceAll("\\n{3,}", "\\n\\n");
    }

    private boolean isNoiseLine(String line) {
        if (line == null) return false;
        String trimmed = line.trim();
        if (trimmed.isEmpty()) return false;
        if (NOISE_SEPARATOR_LINE.matcher(trimmed).matches()) return true;
        return NOISE_TABLE_RULER_LINE.matcher(trimmed).matches();
    }

    private int countLines(String text) {
        if (text == null || text.isEmpty()) return 0;
        return text.split("\\n", -1).length;
    }

    private BookProject deepCopyProject(BookProject source) {
        BookProject copy = new BookProject();
        copy.setSourcePdfPath(source.getSourcePdfPath());
        copy.setTotalPages(source.getTotalPages());
        copy.setModified(source.isModified());
        copy.setMetadata(deepCopyMetadata(source.getMetadata()));

        List<Chapter> chapterCopies = new ArrayList<>();
        for (Chapter chapter : source.getChapters()) {
            Chapter c = new Chapter(chapter.getId(), chapter.getTitle(), chapter.getSourcePageStart());
            List<ContentBlock> blockCopies = new ArrayList<>();
            for (ContentBlock block : chapter.getBlocks()) {
                ContentBlock b = new ContentBlock(block.getType(), block.getText(), block.getSourcePage(), block.getOrder());
                b.setConfidence(block.getConfidence());
                blockCopies.add(b);
            }
            c.setBlocks(blockCopies);
            chapterCopies.add(c);
        }
        copy.setChapters(chapterCopies);

        copy.setRawPages(source.getRawPages() == null ? new ArrayList<>() : new ArrayList<>(source.getRawPages()));
        copy.setHeaderFooterPatterns(source.getHeaderFooterPatterns() == null
                ? new ArrayList<>()
                : new ArrayList<>(source.getHeaderFooterPatterns()));
        copy.setPageSections(source.getPageSections() == null
                ? new ArrayList<>()
                : new ArrayList<>(source.getPageSections()));

        byte[] cover = source.getCoverImageBytes();
        copy.setCoverImageBytes(cover == null ? null : cover.clone());

        Map<Integer, List<byte[]>> copiedImages = new LinkedHashMap<>();
        if (source.getPageImages() != null) {
            for (Map.Entry<Integer, List<byte[]>> entry : source.getPageImages().entrySet()) {
                List<byte[]> imgs = new ArrayList<>();
                if (entry.getValue() != null) {
                    for (byte[] img : entry.getValue()) {
                        imgs.add(img == null ? null : img.clone());
                    }
                }
                copiedImages.put(entry.getKey(), imgs);
            }
        }
        copy.setPageImages(copiedImages);
        return copy;
    }

    private tomas.gonzalez.ConversorPdfToEpub.domain.model.BookMetadata deepCopyMetadata(
            tomas.gonzalez.ConversorPdfToEpub.domain.model.BookMetadata source) {
        tomas.gonzalez.ConversorPdfToEpub.domain.model.BookMetadata copy =
                new tomas.gonzalez.ConversorPdfToEpub.domain.model.BookMetadata();
        if (source == null) return copy;

        copy.setTitle(source.getTitle());
        copy.setAuthor(source.getAuthor());
        copy.setLanguage(source.getLanguage());
        copy.setIdentifier(source.getIdentifier());
        copy.setPublisher(source.getPublisher());
        copy.setSubject(source.getSubject());
        copy.setDescription(source.getDescription());
        copy.setDate(source.getDate());
        return copy;
    }

    private enum ExportCleanupChoice {
        CLEAN_NOISE,
        KEEP_AS_IS,
        CANCEL
    }

    private BookProject importEpubProject(File epubFile,
                                          boolean autoDetectHeaderFooter,
                                          boolean removeIndexes,
                                          java.util.function.Consumer<String> log) throws IOException {
        List<String> pages = extractEpubTextPages(epubFile);
        if (pages.isEmpty()) {
            throw new IOException("El EPUB no contiene contenido XHTML/HTML legible: " + epubFile.getName());
        }

        DocumentStructureAnalyzer analyzer = new DocumentStructureAnalyzer();
        HeaderFooterAnalyzer hfAnalyzer = pipeline.getHeaderFooterAnalyzer();

        if (autoDetectHeaderFooter) {
            List<HeaderFooterPattern> patterns = hfAnalyzer.detect(pages);
            if (!patterns.isEmpty()) {
                pages = hfAnalyzer.applyClean(pages, patterns);
                log.accept("  EPUB limpio de encabezado/pie: " + patterns.size() + " patrón(es).");
            }
            pages = hfAnalyzer.removeVariablePageNumbers(pages);
            log.accept("  Números de página variables eliminados.");
        }

        if (removeIndexes) {
            pages = analyzer.filterTocPages(pages, log);
        }

        BookProject project = new BookProject();
        project.setSourcePdfPath(epubFile.getAbsolutePath());
        project.setRawPages(pages);
        project.setTotalPages(pages.size());
        project.getMetadata().setTitle(stripExtension(epubFile.getName()));
        analyzer.analyze(project, log);
        return project;
    }

    private List<String> extractEpubTextPages(File epubFile) throws IOException {
        List<ZipEntry> htmlEntries = new ArrayList<>();
        try (ZipFile zip = new ZipFile(epubFile)) {
            zip.stream()
                    .filter(entry -> !entry.isDirectory())
                    .filter(entry -> {
                        String name = entry.getName().toLowerCase();
                        return name.endsWith(".xhtml") || name.endsWith(".html") || name.endsWith(".htm");
                    })
                    .sorted(Comparator.comparing(ZipEntry::getName))
                    .forEach(htmlEntries::add);

            List<String> pages = new ArrayList<>();
            for (ZipEntry entry : htmlEntries) {
                String html;
                try (var in = zip.getInputStream(entry)) {
                    html = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
                String text = Jsoup.parse(html).text().trim();
                if (!text.isBlank()) {
                    pages.add(text);
                }
            }
            return pages;
        }
    }

    private BookProject mergeProjects(List<BookProject> projects, String mergedTitle) {
        BookProject merged = new BookProject();
        merged.getMetadata().setTitle(mergedTitle);
        merged.getMetadata().setAuthor("Compilación automática");
        merged.setSourcePdfPath("MULTI_INPUT");

        List<Chapter> mergedChapters = new ArrayList<>();
        List<String> mergedRawPages = new ArrayList<>();
        int chapterIndex = 1;
        int totalPages = 0;

        for (BookProject project : projects) {
            String sourceName = project.getMetadata().getTitle();
            if (sourceName == null || sourceName.isBlank()) sourceName = "Documento";

            mergedRawPages.addAll(project.getRawPages());
            totalPages += project.getTotalPages();

            for (Chapter chapter : project.getChapters()) {
                String chapterTitle = sourceName + " — " + chapter.getTitle();
                Chapter copy = new Chapter("chapter" + chapterIndex++, chapterTitle, chapter.getSourcePageStart());

                int order = 0;
                for (ContentBlock block : chapter.getBlocks()) {
                    ContentBlock clone = new ContentBlock(
                            block.getType(),
                            block.getText(),
                            block.getSourcePage(),
                            order++
                    );
                    clone.setConfidence(block.getConfidence());
                    copy.addBlock(clone);
                }
                mergedChapters.add(copy);
            }
        }

        merged.setRawPages(mergedRawPages);
        merged.setTotalPages(totalPages);
        merged.setChapters(mergedChapters);
        return merged;
    }

    private String stripExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    // ── Helper: botón estilo Calibre (emoji grande + texto pequeño) ───────────

    private static JButton toolButton(String label, String emoji) {
        JButton btn = new JButton(
                "<html><center><span style='font-size:16pt'>" + emoji + "</span>"
                + "<br><small>" + label + "</small></center></html>");
        btn.setPreferredSize(new Dimension(120, 62));
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private enum FolderFileType {
        PDF_ONLY("PDF"), EPUB_ONLY("EPUB"), PDF_AND_EPUB("PDF y EPUB"),
        ALL_FORMATS("todos los formatos");
        private final String lbl;
        FolderFileType(String lbl) { this.lbl = lbl; }
        String label() { return lbl; }
    }

    private record BatchProcessResult(int exportedCount, int failedCount,
                                      List<String> failures, BookProject lastProject) {}

    private record MergeOptions(String title,
                                boolean autoDetectHeaderFooter,
                                boolean removeIndexPages,
                                boolean autoDetectOcrForPdf,
                                boolean useOcrForPdf,
                                String ocrLanguage) {}

    private record MergeResult(BookProject project, int mergedInputs) {}
}
