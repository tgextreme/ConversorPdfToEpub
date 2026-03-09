package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class BookProject {


    private BookMetadata metadata;
    private String sourcePdfPath;
    private int totalPages;
    private List<Chapter> chapters;
    private boolean modified;

    /** Páginas crudas extraídas del PDF, usadas durante el pipeline. No se persiste. */
    private transient List<String> rawPages;

    /** Patrones de encabezado/pie detectados automáticamente o añadidos por el usuario. */
    private transient List<HeaderFooterPattern> headerFooterPatterns;

    /** Secciones físicas (encabezado/pie por posición de coordenadas) extraídas del PDF. */
    private transient List<PageSection> pageSections;

    /** Bytes JPEG de la imagen de portada (null si no se ha detectado ni asignado). */
    private transient byte[] coverImageBytes;

    /** Imágenes embebidas por página: clave = número de página (base 1), valor = lista de bytes JPEG. */
    private transient Map<Integer, List<byte[]>> pageImages;

    public BookProject() {
        this.metadata = new BookMetadata();
        this.chapters = new ArrayList<>();
        this.rawPages = new ArrayList<>();
        this.headerFooterPatterns = new ArrayList<>();
        this.pageSections = new ArrayList<>();
        this.pageImages   = new LinkedHashMap<>();
        this.modified = false;
        this.totalPages = 0;
    }

    public BookMetadata getMetadata() { return metadata; }
    public void setMetadata(BookMetadata metadata) { this.metadata = metadata; }

    public String getSourcePdfPath() { return sourcePdfPath; }
    public void setSourcePdfPath(String sourcePdfPath) { this.sourcePdfPath = sourcePdfPath; }

    public int getTotalPages() { return totalPages; }
    public void setTotalPages(int totalPages) { this.totalPages = totalPages; }

    public List<Chapter> getChapters() { return chapters; }
    public void setChapters(List<Chapter> chapters) { this.chapters = chapters; }

    public boolean isModified() { return modified; }
    public void setModified(boolean modified) { this.modified = modified; }

    public List<String> getRawPages() { return rawPages; }
    public void setRawPages(List<String> rawPages) { this.rawPages = rawPages; }

    public List<HeaderFooterPattern> getHeaderFooterPatterns() { return headerFooterPatterns; }
    public void setHeaderFooterPatterns(List<HeaderFooterPattern> headerFooterPatterns) {
        this.headerFooterPatterns = headerFooterPatterns;
    }

    public List<PageSection> getPageSections() { return pageSections; }
    public void setPageSections(List<PageSection> pageSections) { this.pageSections = pageSections; }

    public byte[] getCoverImageBytes() { return coverImageBytes; }
    public void setCoverImageBytes(byte[] coverImageBytes) { this.coverImageBytes = coverImageBytes; }

    public Map<Integer, List<byte[]>> getPageImages() { return pageImages; }
    public void setPageImages(Map<Integer, List<byte[]>> pageImages) {
        this.pageImages = pageImages != null ? pageImages : new LinkedHashMap<>();
    }

    public int getTotalBlocks() {
        return chapters.stream().mapToInt(c -> c.getBlocks().size()).sum();
    }
}
