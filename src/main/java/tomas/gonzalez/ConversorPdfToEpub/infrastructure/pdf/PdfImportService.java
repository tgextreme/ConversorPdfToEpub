package tomas.gonzalez.ConversorPdfToEpub.infrastructure.pdf;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.PDFTextStripperByArea;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.BookMetadata;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.BookProject;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.PageSection;

import java.awt.geom.Rectangle2D;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class PdfImportService {

    /** Zona superior que se considera encabezado (en centímetros). */
    private static final float HEADER_CM = 2.0f;
    /** Zona inferior que se considera pie de página (en centímetros). */
    private static final float FOOTER_CM = 2.0f;
    /** Puntos por centímetro en el espacio PDF (1 inch = 72 pt, 1 inch = 2.54 cm). */
    private static final float CM_TO_PT  = 72f / 2.54f;  // ≈ 28.35

    /**
     * Carga el PDF, extrae metadatos y el texto crudo de cada página.
     */
    public BookProject importPdf(File pdfFile, Consumer<String> logConsumer) throws IOException {
        log(logConsumer, "Cargando PDF: " + pdfFile.getName());

        try (PDDocument document = Loader.loadPDF(pdfFile)) {
            BookProject project = new BookProject();
            project.setSourcePdfPath(pdfFile.getAbsolutePath());
            project.setTotalPages(document.getNumberOfPages());

            log(logConsumer, "Total de páginas: " + document.getNumberOfPages());

            extractMetadata(document, project.getMetadata(), pdfFile);
            log(logConsumer, "Título detectado: \"" + project.getMetadata().getTitle() + "\"");

            List<String> pages = extractPagesText(document, logConsumer);
            project.setRawPages(pages);

            List<PageSection> sections = extractPageSections(document, logConsumer);
            project.setPageSections(sections);

            // Extraer portada e imágenes embebidas (misma sesión de documento)
            PdfImageExtractor imgExtractor = new PdfImageExtractor();
            try {
                project.setCoverImageBytes(imgExtractor.extractCoverImage(document));
                log(logConsumer, "Portada generada desde la primera página.");
            } catch (Exception ex) {
                log(logConsumer, "Aviso: no se pudo generar la portada (" + ex.getMessage() + ").");
            }
            try {
                project.setPageImages(imgExtractor.extractPageImages(document));
                int pagesWithImages = project.getPageImages().size();
                if (pagesWithImages > 0)
                    log(logConsumer, "Imágenes embebidas: " + pagesWithImages + " página(s) con imágenes.");
            } catch (Exception ex) {
                log(logConsumer, "Aviso: error al extraer imágenes (" + ex.getMessage() + ").");
            }

            log(logConsumer, "Extracción de texto completada. " + pages.size() + " páginas procesadas.");
            return project;
        }
    }

    private void extractMetadata(PDDocument document, BookMetadata metadata, File pdfFile) {
        PDDocumentInformation info = document.getDocumentInformation();
        if (info != null) {
            String title = info.getTitle();
            String author = info.getAuthor();
            String subject = info.getSubject();
            String keywords = info.getKeywords();
            String publisher = info.getCustomMetadataValue("Publisher");

            metadata.setTitle((title != null && !title.isBlank()) ? title : stripExtension(pdfFile.getName()));
            if (author != null && !author.isBlank()) metadata.setAuthor(author);
            if (subject != null && !subject.isBlank()) metadata.setSubject(subject);
            if (keywords != null && !keywords.isBlank()) metadata.setDescription(keywords);
            if (publisher != null && !publisher.isBlank()) metadata.setPublisher(publisher);
        } else {
            metadata.setTitle(stripExtension(pdfFile.getName()));
        }
    }

    private List<String> extractPagesText(PDDocument document, Consumer<String> logConsumer) throws IOException {
        List<String> pages = new ArrayList<>();
        int total = document.getNumberOfPages();
        PDFTextStripper stripper = new PDFTextStripper();

        for (int i = 1; i <= total; i++) {
            stripper.setStartPage(i);
            stripper.setEndPage(i);
            pages.add(stripper.getText(document));
            if (i % 20 == 0) {
                log(logConsumer, "Procesadas " + i + "/" + total + " páginas...");
            }
        }
        return pages;
    }

    private String stripExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    /**
     * Extrae para cada página el texto comprendido en la zona física de encabezado
     * (primeros {@value #HEADER_CM} cm) y de pie ({@value #FOOTER_CM} cm inferiores)
     * usando las coordenadas reales del PDF.
     */
    private List<PageSection> extractPageSections(PDDocument document,
                                                  Consumer<String> logConsumer) throws IOException {
        List<PageSection> sections = new ArrayList<>();
        float headerPt = HEADER_CM * CM_TO_PT;
        float footerPt = FOOTER_CM * CM_TO_PT;

        for (int i = 0; i < document.getNumberOfPages(); i++) {
            PDPage page = document.getPage(i);
            float pageWidth  = page.getMediaBox().getWidth();
            float pageHeight = page.getMediaBox().getHeight();

            PDFTextStripperByArea stripper = new PDFTextStripperByArea();
            stripper.setSortByPosition(true);

            // Coordenadas en Java2D (y=0 en la parte superior de la página)
            stripper.addRegion("header",
                    new Rectangle2D.Float(0, 0, pageWidth, headerPt));
            stripper.addRegion("footer",
                    new Rectangle2D.Float(0, pageHeight - footerPt, pageWidth, footerPt));

            stripper.extractRegions(page);

            sections.add(new PageSection(
                    i + 1,
                    stripper.getTextForRegion("header"),
                    stripper.getTextForRegion("footer")
            ));
        }
        log(logConsumer, "Secciones posicionales extraídas: " + sections.size()
                + " páginas (enc. " + HEADER_CM + " cm / pie " + FOOTER_CM + " cm).");
        return sections;
    }

    private void log(Consumer<String> log, String message) {
        if (log != null) log.accept(message);
    }
}
