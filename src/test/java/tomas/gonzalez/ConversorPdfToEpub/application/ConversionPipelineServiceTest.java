package tomas.gonzalez.ConversorPdfToEpub.application;

import org.junit.Test;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.Assert.*;

public class ConversionPipelineServiceTest {

    private final ConversionPipelineService service = new ConversionPipelineService();

    /** Crea páginas con encabezado y pie fijo visibles en zona de escaneo (7 líneas). */
    private List<String> pagesWithFixedHeaderFooter() {
        return Arrays.asList(
                "Encabezado\nL2\nL3\nContenido 1\nL5\nL6\nPie de página",
                "Encabezado\nL2\nL3\nContenido 2\nL5\nL6\nPie de página",
                "Encabezado\nL2\nL3\nContenido 3\nL5\nL6\nPie de página",
                "Encabezado\nL2\nL3\nContenido 4\nL5\nL6\nPie de página"
        );
    }

    @Test
    public void detectHeadersFooters_shouldPopulatePatternsOnProject() {
        BookProject project = new BookProject();
        project.setRawPages(pagesWithFixedHeaderFooter());

        service.detectHeadersFooters(project, null);

        assertNotNull(project.getHeaderFooterPatterns());
        assertTrue(project.getHeaderFooterPatterns().size() >= 2);
    }

    @Test
    public void detectHeadersFooters_shouldReturnEmptyListForEmptyPages() {
        BookProject project = new BookProject();

        service.detectHeadersFooters(project, null);

        assertNotNull(project.getHeaderFooterPatterns());
        assertTrue(project.getHeaderFooterPatterns().isEmpty());
    }

    @Test
    public void detectHeadersFooters_shouldReplaceExistingPatterns() {
        BookProject project = new BookProject();
        project.getHeaderFooterPatterns().add(
                new HeaderFooterPattern("viejo", false, PatternPosition.HEADER, 1, 1, Arrays.asList(1)));

        project.setRawPages(pagesWithFixedHeaderFooter());
        service.detectHeadersFooters(project, null);

        // La lista vieja debe haber sido reemplazada con los nuevos patrones
        assertTrue(project.getHeaderFooterPatterns().stream()
                .noneMatch(p -> "viejo".equals(p.getText())));
    }

    @Test
    public void reanalyzeStructure_shouldClearAndRebuildChapters() {
        BookProject project = new BookProject();
        project.setRawPages(Arrays.asList(
                "Capítulo 1 El inicio\n\nTexto de la primera sección.",
                "Capítulo 2 El desarrollo\n\nTexto de la segunda sección."
        ));

        // Simular un capítulo previo
        project.getChapters().add(new Chapter("old", "viejo", 1));
        assertEquals(1, project.getChapters().size());

        service.reanalyzeStructure(project, null);

        // Los capítulos viejos deben haber sido reemplazados
        assertFalse(project.getChapters().isEmpty());
        assertTrue(project.getChapters().stream().noneMatch(c -> "old".equals(c.getId())));
    }

    @Test
    public void getHeaderFooterAnalyzer_shouldReturnNonNull() {
        assertNotNull(service.getHeaderFooterAnalyzer());
    }

    @Test
    public void evaluateOcrNeed_shouldRecommendWhenMostPagesAreBlank() {
        List<String> pages = Arrays.asList("", "   ", "Texto muy corto", "", " ");

        ConversionPipelineService.OcrDecision decision = service.evaluateOcrNeed(pages);

        assertTrue(decision.recommended());
    }

    @Test
    public void evaluateOcrNeed_shouldNotRecommendWhenTextIsSufficient() {
        List<String> pages = IntStream.range(0, 6)
                .mapToObj(i -> "Este es un bloque de texto largo y legible para una pagina normal de PDF con suficiente contenido "+
                        "para no necesitar OCR automatico. Se repite con variacion " + i)
                .collect(Collectors.toList());

        ConversionPipelineService.OcrDecision decision = service.evaluateOcrNeed(pages);

        assertFalse(decision.recommended());
    }
}
