package tomas.gonzalez.ConversorPdfToEpub.infrastructure.ocr;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Servicio de OCR que convierte cada página del PDF en imagen y la procesa
 * con el binario de Tesseract.
 *
 * <h3>Configuración local</h3>
 * Coloca la copia portable de Tesseract en el directorio raíz del proyecto:
 * <pre>
 *   tesseract/
 *     tesseract.exe          ← binario (Windows) o tesseract (Linux/Mac)
 *     tessdata/
 *       spa.traineddata      ← archivo de idioma descargado desde
 *                               https://github.com/tesseract-ocr/tessdata
 *       eng.traineddata
 *       ...
 * </pre>
 * Si el binario local no existe, se intenta usar {@code tesseract} del PATH del sistema.
 */
public class OcrService {

    /** Resolución de renderizado: mayor DPI = mejor OCR, más lento. */
    private static final float RENDER_DPI = 200f;

    /** Nombre del binario esperado en el PATH del sistema. */
    private static final String SYSTEM_TESSERACT = "tesseract";

    // ── Detección del binario de Tesseract ───────────────────────────────────

    /** Devuelve el comando del binario de Tesseract del sistema. */
    public String resolveTesseractBinary() {
        return SYSTEM_TESSERACT;
    }

    /**
     * Devuelve la ruta al directorio tessdata local si existe.
     * Retorna {@code null} si no hay tessdata local (se usará el del sistema).
     */
    public String resolveTessdataDir() {
        File local = new File("tesseract/tessdata");
        return local.isDirectory() ? local.getAbsolutePath() : null;
    }

    /** Indica si existe un Tesseract ejecutable accesible desde el sistema. */
    public boolean isTesseractAvailable() {
        try {
            return checkTesseractAvailable(resolveTesseractBinary());
        } catch (IOException e) {
            return false;
        }
    }

    // ── OCR completo del PDF ─────────────────────────────────────────────────

    /**
     * Procesa todas las páginas del PDF y devuelve una lista de texto por página.
     *
     * @param pdfFile  archivo PDF a procesar
     * @param language idioma Tesseract (ej. {@code "spa"}, {@code "spa+eng"})
     * @param log      consumidor de mensajes de progreso (puede ser null)
     * @return texto OCR extraído, una cadena por página
     */
    public List<String> ocrAllPages(File pdfFile, String language,
                                    Consumer<String> log) throws IOException {
        String tesseract = resolveTesseractBinary();
        String tessdata  = resolveTessdataDir();
        log(log, "Tesseract: " + tesseract
                + (tessdata != null ? "  tessdata: " + tessdata : " (tessdata del sistema)"));

        // Verificar que el binario es accesible
        requireTesseractAvailable(tesseract);

        List<String> pages = new ArrayList<>();
        Path tempDir = Files.createTempDirectory("ocr_");

        try (PDDocument doc = Loader.loadPDF(pdfFile)) {
            PDFRenderer renderer = new PDFRenderer(doc);
            int total = doc.getNumberOfPages();

            for (int i = 0; i < total; i++) {
                log(log, "  OCR página " + (i + 1) + "/" + total + "…");

                // Renderizar página como imagen
                BufferedImage img = renderer.renderImageWithDPI(i, RENDER_DPI, ImageType.GRAY);
                Path imgFile = tempDir.resolve("page_" + i + ".png");
                ImageIO.write(img, "png", imgFile.toFile());

                // Ejecutar Tesseract
                String text = runTesseract(tesseract, tessdata, imgFile, language);
                pages.add(text);

                // Limpiar imagen temporal inmediatamente
                Files.deleteIfExists(imgFile);
            }
        } finally {
            Files.deleteIfExists(tempDir);
        }

        log(log, "OCR completado: " + pages.size() + " páginas procesadas.");
        return pages;
    }

    // ── Ejecución de Tesseract ───────────────────────────────────────────────

    private String runTesseract(String binary, String tessdataDir,
                                Path imgFile, String language) throws IOException {
        Path outBase = imgFile.getParent().resolve("out_" + imgFile.getFileName());

        List<String> cmd = new ArrayList<>();
        cmd.add(binary);
        cmd.add(imgFile.toAbsolutePath().toString());
        cmd.add(outBase.toAbsolutePath().toString());
        cmd.add("-l");
        cmd.add(language);
        if (tessdataDir != null) {
            cmd.add("--tessdata-dir");
            cmd.add(tessdataDir);
        }

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process proc = pb.start();

        // Consumir stdout/stderr para evitar bloqueo del buffer
        String procOutput = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        try {
            int exit = proc.waitFor();
            if (exit != 0) {
                throw new IOException("Tesseract terminó con código " + exit + ": " + procOutput.trim());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Tesseract interrumpido", e);
        }

        // Tesseract escribe el texto en <outBase>.txt
        Path txtFile = Path.of(outBase + ".txt");
        String text = "";
        if (Files.exists(txtFile)) {
            text = Files.readString(txtFile, StandardCharsets.UTF_8);
            Files.deleteIfExists(txtFile);
        }
        return text;
    }

    private boolean checkTesseractAvailable(String binary) throws IOException {
        try {
            ProcessBuilder pb = new ProcessBuilder(binary, "--version");
            pb.redirectErrorStream(true);
            Process p = pb.start();
            p.getInputStream().readAllBytes();
            int exitCode = p.waitFor();
            return exitCode == 0;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (IOException e) {
            throw new IOException("No se encontró Tesseract en el PATH del sistema.", e);
        }
    }

    private void requireTesseractAvailable(String binary) throws IOException {
        if (!checkTesseractAvailable(binary)) {
            throw new IOException(
                "No se encontró Tesseract en el PATH del sistema. "
                + "Instálalo en Windows antes de usar OCR.");
        }
    }

    private void log(Consumer<String> log, String msg) {
        if (log != null) log.accept(msg);
    }
}
