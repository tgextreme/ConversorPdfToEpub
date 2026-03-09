package tomas.gonzalez.ConversorPdfToEpub.domain.model;

/**
 * Texto extraído de una página dividido en zonas físicas:
 * encabezado (primeros N cm) y pie (últimos N cm).
 * Generado por {@code PdfImportService} usando {@code PDFTextStripperByArea}.
 */
public class PageSection {

    private final int    pageNumber;   // 1-based
    private final String headerText;  // texto en la zona superior (primeros HEADER_CM cm)
    private final String footerText;  // texto en la zona inferior (últimos FOOTER_CM cm)

    public PageSection(int pageNumber, String headerText, String footerText) {
        this.pageNumber  = pageNumber;
        this.headerText  = headerText  != null ? headerText  : "";
        this.footerText  = footerText  != null ? footerText  : "";
    }

    public int    getPageNumber() { return pageNumber; }
    public String getHeaderText() { return headerText; }
    public String getFooterText() { return footerText; }
}
