package tomas.gonzalez.ConversorPdfToEpub.infrastructure.importer;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.BookProject;

import java.io.File;
import java.io.IOException;
import java.util.function.Consumer;

/**
 * Contrato para importadores de formatos de documento distintos del PDF.
 * Cada implementación parsea el fichero de origen y construye directamente
 * un {@link BookProject} con sus capítulos y bloques de contenido.
 */
public interface DocumentImporter {

    /**
     * Importa el fichero y devuelve un {@link BookProject} poblado con capítulos.
     *
     * @param file fichero fuente
     * @param log  consumidor de mensajes de progreso (puede ser null)
     * @return proyecto con capítulos y metadatos extraídos del documento
     * @throws IOException si el fichero no puede leerse o el formato es inválido
     */
    BookProject importDocument(File file, Consumer<String> log) throws IOException;

    /**
     * Indica si este importador puede manejar la extensión indicada (sin punto, en minúsculas).
     * Ejemplo: {@code "html"}, {@code "md"}, {@code "docx"}, {@code "odt"}.
     */
    boolean supports(String extension);
}
