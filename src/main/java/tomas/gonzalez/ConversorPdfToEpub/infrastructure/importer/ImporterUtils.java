package tomas.gonzalez.ConversorPdfToEpub.infrastructure.importer;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.BookProject;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.Chapter;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.ContentBlock;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.ContentBlockType;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Utilidades compartidas por los importadores de documentos.
 */
final class ImporterUtils {

    private ImporterUtils() {}

    /**
     * Genera un identificador de capítulo con cero-padding uniforme.
     * Ejemplo: chapterIndex=3 → "chapter003"
     */
    static String chapterId(int index) {
        return String.format("chapter%03d", index);
    }

    /**
     * Elimina la extensión de un nombre de fichero.
     */
    static String stripExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    /**
     * Inicializa los metadatos del proyecto con el nombre del archivo como título.
     */
    static void applyFilenameMetadata(BookProject project, File file) {
        project.setSourcePdfPath(file.getAbsolutePath());
        project.setTotalPages(0);
        if (project.getMetadata().getTitle() == null
                || project.getMetadata().getTitle().isBlank()
                || "Sin título".equals(project.getMetadata().getTitle())) {
            project.getMetadata().setTitle(stripExtension(file.getName()));
        }
    }

    /**
     * Añade un bloque de contenido al capítulo actual de la lista de capítulos.
     * Si la lista está vacía, crea un capítulo por defecto.
     */
    static void addBlock(List<Chapter> chapters, ContentBlockType type, String text, int order) {
        if (text == null || text.isBlank()) return;
        if (chapters.isEmpty()) {
            chapters.add(new Chapter(chapterId(1), "Documento", 0));
        }
        chapters.get(chapters.size() - 1).addBlock(new ContentBlock(type, text.strip(), 0, order));
    }

    /**
     * Finaliza los capítulos vacíos (sin bloques) de la lista.
     * Los capítulos sin contenido real se eliminan.
     */
    static List<Chapter> removeEmptyChapters(List<Chapter> chapters) {
        List<Chapter> cleaned = new ArrayList<>();
        for (Chapter ch : chapters) {
            if (!ch.getBlocks().isEmpty()) {
                cleaned.add(ch);
            }
        }
        return cleaned;
    }

    /**
     * Normaliza el nivel de encabezado al tipo de bloque correspondiente.
     */
    static ContentBlockType headingType(int level) {
        return switch (level) {
            case 1 -> ContentBlockType.HEADING_1;
            case 2 -> ContentBlockType.HEADING_2;
            default -> ContentBlockType.HEADING_3;
        };
    }
}
