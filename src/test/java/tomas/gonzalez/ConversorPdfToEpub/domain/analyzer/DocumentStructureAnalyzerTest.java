package tomas.gonzalez.ConversorPdfToEpub.domain.analyzer;

import org.junit.Test;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.BookProject;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.HeaderFooterPattern;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.PatternPosition;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class DocumentStructureAnalyzerTest {

    private final DocumentStructureAnalyzer analyzer = new DocumentStructureAnalyzer();

    @Test
    public void analyze_shouldUseEnabledHeaderPatternsWhenPresent() {
        BookProject project = new BookProject();
        project.setRawPages(Arrays.asList(
                "HEADER FIJO\nCapítulo 1 Introducción\n\nTexto del capítulo uno.",
                "HEADER FIJO\nCapítulo 2 Métodos\n\nTexto del capítulo dos."
        ));

        HeaderFooterPattern header = new HeaderFooterPattern(
                "HEADER FIJO", false, PatternPosition.HEADER, 2, 2, Arrays.asList(1, 2));
        header.setEnabled(true);
        project.setHeaderFooterPatterns(Arrays.asList(header));

        analyzer.analyze(project, null);

        assertTrue(project.getChapters().size() >= 2);
        assertTrue(project.getChapters().stream().noneMatch(c -> c.getTitle().contains("HEADER FIJO")));
        assertTrue(project.getTotalBlocks() > 0);
    }

    @Test
    public void analyze_shouldFallbackToInternalFrequencyCleanupWhenNoPatterns() {
        BookProject project = new BookProject();
        project.setRawPages(Arrays.asList(
                "HEADER REPETIDO\nCapítulo 1 Inicio\n\nTexto A",
                "HEADER REPETIDO\nCapítulo 2 Desarrollo\n\nTexto B",
                "HEADER REPETIDO\nCapítulo 3 Cierre\n\nTexto C"
        ));
        project.setHeaderFooterPatterns(List.of());

        analyzer.analyze(project, null);

        assertTrue(project.getChapters().size() >= 3);
        assertTrue(project.getChapters().stream().noneMatch(c -> c.getTitle().contains("HEADER REPETIDO")));
    }
}
