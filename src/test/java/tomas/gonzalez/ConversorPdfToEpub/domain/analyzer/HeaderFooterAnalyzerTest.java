package tomas.gonzalez.ConversorPdfToEpub.domain.analyzer;

import org.junit.Test;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.HeaderFooterPattern;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.PatternPosition;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class HeaderFooterAnalyzerTest {

    private final HeaderFooterAnalyzer analyzer = new HeaderFooterAnalyzer();

    @Test
    public void detect_shouldFindHeaderAndFooterPatternsByFrequency() {
        List<String> pages = Arrays.asList(
                "Mi Libro\nL2\nL3\nContenido pagina 1\nL5\nL6\nConfidencial",
                "Mi Libro\nL2\nL3\nContenido pagina 2\nL5\nL6\nConfidencial",
                "Mi Libro\nL2\nL3\nContenido pagina 3\nL5\nL6\nConfidencial",
                "Mi Libro\nL2\nL3\nContenido pagina 4\nL5\nL6\nConfidencial"
        );

        List<HeaderFooterPattern> patterns = analyzer.detect(pages);

        assertTrue(patterns.size() >= 2);

        HeaderFooterPattern header = patterns.stream()
                .filter(p -> "Mi Libro".equals(p.getText()))
                .findFirst().orElse(null);
        HeaderFooterPattern footer = patterns.stream()
                .filter(p -> "Confidencial".equals(p.getText()))
                .findFirst().orElse(null);

        assertNotNull(header);
        assertNotNull(footer);
        assertEquals(PatternPosition.HEADER, header.getPosition());
        assertEquals(PatternPosition.FOOTER, footer.getPosition());
        assertEquals(4, header.getFrequency());
        assertEquals(4, footer.getFrequency());
    }

    @Test
    public void search_shouldSupportExactAndRegex() {
        List<String> pages = Arrays.asList(
                "Mi Libro\nContenido pagina 1\nConfidencial",
                "Mi Libro\nContenido pagina 2\nConfidencial"
        );

        List<String> exact = analyzer.search(pages, "confidencial", false);
        List<String> regex = analyzer.search(pages, "Contenido pagina \\d", true);

        assertEquals(2, exact.size());
        assertEquals(2, regex.size());
        assertTrue(regex.get(0).contains("Pág. 1"));
    }

    @Test
    public void search_shouldReturnMessageForInvalidRegex() {
        List<String> pages = Arrays.asList("A\nB\nC");

        List<String> result = analyzer.search(pages, "(", true);

        assertEquals(1, result.size());
        assertTrue(result.get(0).contains("inválida"));
    }

    @Test
    public void applyClean_shouldRemoveOnlyEnabledPatterns() {
        List<String> pages = Arrays.asList(
                "Mi Libro\nTexto importante\nConfidencial"
        );

        HeaderFooterPattern enabled = new HeaderFooterPattern(
                "Mi Libro", false, PatternPosition.HEADER, 1, 1, Arrays.asList(1));
        HeaderFooterPattern disabled = new HeaderFooterPattern(
                "Confidencial", false, PatternPosition.FOOTER, 1, 1, Arrays.asList(1));
        disabled.setEnabled(false);

        List<String> cleaned = analyzer.applyClean(pages, Arrays.asList(enabled, disabled));

        assertEquals(1, cleaned.size());
        assertFalse(cleaned.get(0).contains("Mi Libro"));
        assertTrue(cleaned.get(0).contains("Confidencial"));
        assertTrue(cleaned.get(0).contains("Texto importante"));
    }

    @Test
    public void detect_shouldHandleOddEvenAlternatingHeaders() {
        List<String> pages = Arrays.asList(
                "Libro A\nParrafo 1\nContenido\nPie Fijo",
                "Libro B\nParrafo 2\nContenido\nPie Fijo",
                "Libro A\nParrafo 3\nContenido\nPie Fijo",
                "Libro B\nParrafo 4\nContenido\nPie Fijo",
                "Libro A\nParrafo 5\nContenido\nPie Fijo",
                "Libro B\nParrafo 6\nContenido\nPie Fijo"
        );

        List<HeaderFooterPattern> patterns = analyzer.detect(pages);

        HeaderFooterPattern oddHeader = patterns.stream()
                .filter(p -> "Libro A".equals(p.getText()))
                .findFirst().orElse(null);
        HeaderFooterPattern evenHeader = patterns.stream()
                .filter(p -> "Libro B".equals(p.getText()))
                .findFirst().orElse(null);

        assertNotNull(oddHeader);
        assertNotNull(evenHeader);
    }

    @Test
    public void detect_shouldIgnoreSparseCoverPageInFirstFivePages() {
        List<String> pages = Arrays.asList(
                "PORTADA",
                "Mi Libro\nSeccion\nTexto 2\nConfidencial",
                "Mi Libro\nSeccion\nTexto 3\nConfidencial",
                "Mi Libro\nSeccion\nTexto 4\nConfidencial",
                "Mi Libro\nSeccion\nTexto 5\nConfidencial"
        );

        List<HeaderFooterPattern> patterns = analyzer.detect(pages);

        HeaderFooterPattern cover = patterns.stream()
                .filter(p -> "PORTADA".equals(p.getText()))
                .findFirst().orElse(null);
        HeaderFooterPattern header = patterns.stream()
                .filter(p -> "Mi Libro".equals(p.getText()))
                .findFirst().orElse(null);

        assertNull(cover);
        assertNotNull(header);
    }

    // ── removeVariablePageNumbers ─────────────────────────────────────────────

    @Test
    public void removePageNumbers_shouldRemovePureDigitAtTopAndBottom() {
        List<String> pages = Arrays.asList(
                "42\nContenido de la página.\nTexto normal.\n1",  // 42 en cabecera, 1 en pie
                "43\nOtro contenido.\nMás texto.\n2"
        );
        List<String> cleaned = analyzer.removeVariablePageNumbers(pages);
        assertFalse("Debe eliminar '42' del inicio", cleaned.get(0).startsWith("42"));
        assertFalse("Debe eliminar '1' del final",   cleaned.get(0).trim().endsWith("\n1".trim()));
        assertFalse("Debe eliminar '43' del inicio", cleaned.get(1).startsWith("43"));
        assertTrue("Debe conservar el contenido",    cleaned.get(0).contains("Contenido de la página."));
    }

    @Test
    public void removePageNumbers_shouldRemoveDecoratedPageNumbers() {
        List<String> pages = Arrays.asList(
                "— 7 —\nTexto del capítulo.\nMás contenido.",
                "- 8 -\nTexto del capítulo.\nMás contenido."
        );
        List<String> cleaned = analyzer.removeVariablePageNumbers(pages);
        assertFalse(cleaned.get(0).contains("— 7 —"));
        assertFalse(cleaned.get(1).contains("- 8 -"));
        assertTrue(cleaned.get(0).contains("Texto del capítulo."));
    }

    @Test
    public void removePageNumbers_shouldRemovePagPrefixForms() {
        List<String> pages = Arrays.asList(
                "Pág. 12\nTexto de la página.",
                "Página 13\nTexto de la página.",
                "Page 14\nTexto de la página."
        );
        List<String> cleaned = analyzer.removeVariablePageNumbers(pages);
        assertFalse(cleaned.get(0).contains("Pág. 12"));
        assertFalse(cleaned.get(1).contains("Página 13"));
        assertFalse(cleaned.get(2).contains("Page 14"));
    }

    @Test
    public void removePageNumbers_shouldRemoveRomanNumerals() {
        List<String> pages = Arrays.asList(
                "XIV\nTexto del prólogo."
        );
        List<String> cleaned = analyzer.removeVariablePageNumbers(pages);
        assertFalse(cleaned.get(0).contains("XIV"));
        assertTrue(cleaned.get(0).contains("Texto del prólogo."));
    }

    @Test
    public void removePageNumbers_shouldNotRemoveNormalContentLines() {
        List<String> pages = Arrays.asList(
                "Capítulo 1. El inicio\nHabía una vez un reino.\nFin del capítulo."
        );
        List<String> cleaned = analyzer.removeVariablePageNumbers(pages);
        // "Capítulo 1. El inicio" no es un número de página, no debe eliminarse
        assertEquals(cleaned.get(0), pages.get(0));
    }

    @Test
    public void removePageNumbers_shouldNotRemoveSingleRomanLetter() {
        // Una letra sola como "I" o "V" puede ser texto normal, no eliminar
        List<String> pages = Arrays.asList(
                "I\nTexto que empieza con la letra I sola."
        );
        List<String> cleaned = analyzer.removeVariablePageNumbers(pages);
        // El patrón exige {2,} para romanos, así que "I" sola no debe eliminarse
        assertEquals(pages.get(0), cleaned.get(0));
    }

    @Test
    public void removePageNumbers_shouldHandleEmptyAndNullPages() {
        List<String> empty = Arrays.asList();
        assertEquals(empty, analyzer.removeVariablePageNumbers(empty));
        assertEquals(null, analyzer.removeVariablePageNumbers(null));
    }

    // ── Variable prefix + number (2-pass detection) ───────────────────────────

    /** "Mi Libro — N" en zona de cabecera con N distinto en cada página → eliminar. */
    @Test
    public void removePageNumbers_shouldRemoveVariablePrefixWithSeparator() {
        List<String> pages = new ArrayList<>();
        for (int i = 1; i <= 6; i++)
            pages.add("Mi Libro — " + i + "\nTexto normal del capítulo.\nMás contenido aquí.");
        List<String> cleaned = analyzer.removeVariablePageNumbers(pages);
        for (String p : cleaned)
            assertFalse("No debe quedar 'Mi Libro — N' en el resultado", p.contains("Mi Libro — "));
    }

    /** "Capítulo Uno N" en zona de cabecera (sin separador) → eliminar. */
    @Test
    public void removePageNumbers_shouldRemoveVariablePrefixWithoutSeparator() {
        List<String> pages = new ArrayList<>();
        for (int i = 1; i <= 5; i++)
            pages.add("Capítulo Uno " + (i * 7) + "\nContenido de la sección.\nMás texto.");
        List<String> cleaned = analyzer.removeVariablePageNumbers(pages);
        for (String p : cleaned)
            assertFalse("No debe quedar 'Capítulo Uno N' en el resultado", p.contains("Capítulo Uno "));
    }

    /** Un prefijo que aparece en menos del 25 % de páginas NO debe eliminarse. */
    @Test
    public void removePageNumbers_shouldNotRemoveRarePrefix() {
        List<String> pages = new ArrayList<>();
        for (int i = 1; i <= 8; i++)
            pages.add("Contenido de la página " + i + ".\nMás texto normal.\nFin de sección.");
        // "Título Raro — N" solo en la primera página → 1/8 = 12,5 % < umbral 25 %
        pages.set(0, "Título Raro — 1\n" + pages.get(0));
        List<String> cleaned = analyzer.removeVariablePageNumbers(pages);
        assertTrue("Un prefijo poco frecuente no debe eliminarse",
                cleaned.get(0).contains("Título Raro — 1"));
    }

    /** Formas abreviadas "pg. N" y "p. N" son números de página → eliminar. */
    @Test
    public void removePageNumbers_shouldRemovePgAndPAbbreviations() {
        List<String> pages = Arrays.asList(
                "pg. 5\nContenido de la página.\nFin de zona.",
                "pg. 6\nOtro contenido.\nOtro final.",
                "p. 7\nTercer página.\nCierre."
        );
        List<String> cleaned = analyzer.removeVariablePageNumbers(pages);
        assertFalse("pg. 5 debe eliminarse", cleaned.get(0).contains("pg. 5"));
        assertFalse("pg. 6 debe eliminarse", cleaned.get(1).contains("pg. 6"));
        assertFalse("p. 7 debe eliminarse",  cleaned.get(2).contains("p. 7"));
        assertTrue("El contenido debe conservarse", cleaned.get(0).contains("Contenido de la página."));
    }
}
