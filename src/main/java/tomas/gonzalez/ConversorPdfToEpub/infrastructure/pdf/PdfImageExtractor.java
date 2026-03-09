package tomas.gonzalez.ConversorPdfToEpub.infrastructure.pdf;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;
import java.util.List;

/**
 * Extrae imágenes de un documento PDF ya abierto:
 * <ul>
 *   <li><b>Portada</b>: renderiza la primera página a {@value #COVER_DPI} DPI como JPEG.</li>
 *   <li><b>Imágenes embebidas</b>: itera los XObjects raster de cada página.</li>
 * </ul>
 */
public class PdfImageExtractor {

    /** DPI de renderizado para la portada. */
    private static final float COVER_DPI = 120f;

    /** Dimensión mínima (px) de una imagen para incluirla (filtra decoraciones). */
    private static final int MIN_IMAGE_DIM = 80;

    /** Calidad de compresión JPEG (0.0–1.0). */
    private static final float JPEG_QUALITY = 0.75f;

    // ── API pública ──────────────────────────────────────────────────────────

    /**
     * Renderiza la primera página del documento como JPEG y devuelve los bytes.
     * Retorna {@code null} si el documento no tiene páginas.
     */
    public byte[] extractCoverImage(PDDocument document) throws IOException {
        if (document.getNumberOfPages() == 0) return null;
        PDFRenderer renderer = new PDFRenderer(document);
        BufferedImage image = renderer.renderImageWithDPI(0, COVER_DPI, ImageType.RGB);
        return toJpegBytes(image);
    }

    /**
     * Extrae imágenes raster embebidas en cada página del documento.
     *
     * @return mapa de página (base 1) → lista de arrays de bytes JPEG.
     *         Las páginas sin imágenes no aparecen en el mapa.
     */
    public Map<Integer, List<byte[]>> extractPageImages(PDDocument document) {
        Map<Integer, List<byte[]>> result = new LinkedHashMap<>();
        int total = document.getNumberOfPages();

        for (int i = 0; i < total; i++) {
            PDPage page = document.getPage(i);
            List<byte[]> images = new ArrayList<>();
            try {
                for (var name : page.getResources().getXObjectNames()) {
                    var xobj = page.getResources().getXObject(name);
                    if (xobj instanceof PDImageXObject imgObj) {
                        BufferedImage img = imgObj.getImage();
                        if (img != null
                                && img.getWidth()  >= MIN_IMAGE_DIM
                                && img.getHeight() >= MIN_IMAGE_DIM) {
                            images.add(toJpegBytes(img));
                        }
                    }
                }
            } catch (Exception ignored) {
                // Página con recursos problemáticos — continuar con la siguiente
            }
            if (!images.isEmpty()) result.put(i + 1, images);
        }
        return result;
    }

    // ── Conversión a JPEG ────────────────────────────────────────────────────

    /**
     * Convierte un {@link BufferedImage} a bytes JPEG con la calidad configurada.
     * Convierte automáticamente a RGB si la imagen tiene canal alfa (JPEG no lo soporta).
     */
    byte[] toJpegBytes(BufferedImage image) throws IOException {
        if (image.getType() != BufferedImage.TYPE_INT_RGB) {
            BufferedImage rgb = new BufferedImage(
                    image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = rgb.createGraphics();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
            g.drawImage(image, 0, 0, null);
            g.dispose();
            image = rgb;
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            // Fallback sin compresor JPEG disponible
            ImageIO.write(image, "png", baos);
            return baos.toByteArray();
        }

        ImageWriter writer = writers.next();
        ImageWriteParam params = writer.getDefaultWriteParam();
        params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        params.setCompressionQuality(JPEG_QUALITY);
        try (MemoryCacheImageOutputStream out = new MemoryCacheImageOutputStream(baos)) {
            writer.setOutput(out);
            writer.write(null, new IIOImage(image, null, null), params);
        } finally {
            writer.dispose();
        }
        return baos.toByteArray();
    }
}
