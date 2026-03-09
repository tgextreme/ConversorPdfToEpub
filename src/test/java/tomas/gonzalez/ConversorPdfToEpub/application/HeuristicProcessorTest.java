package tomas.gonzalez.ConversorPdfToEpub.application;

import org.junit.Test;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.HeuristicOptions;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Tests unitarios para {@link HeuristicProcessor}.
 */
public class HeuristicProcessorTest {

    private final HeuristicProcessor proc = new HeuristicProcessor();

    // ── removeFalseMargins ────────────────────────────────────────────────────

    @Test
    public void removeFalseMargins_shouldStripTwoOrMoreLeadingSpaces() {
        List<String> result = proc.removeFalseMargins(Arrays.asList("  texto", "   otro", " uno", "limpio"));
        assertEquals("texto",  result.get(0));
        assertEquals("otro",   result.get(1));
        assertEquals(" uno",   result.get(2)); // un solo espacio se conserva
        assertEquals("limpio", result.get(3));
    }

    @Test
    public void removeFalseMargins_shouldStripLeadingTabs() {
        List<String> result = proc.removeFalseMargins(Arrays.asList("\t\tindentado", "\tnormal"));
        assertEquals("indentado", result.get(0));
        assertEquals("normal",    result.get(1));
    }

    // ── removeUnnecessaryHyphens ──────────────────────────────────────────────

    @Test
    public void removeHyphens_shouldJoinWordSplitAcrossLines() {
        List<String> input  = Arrays.asList("Esta es una pala-", "bra cortada aquí.");
        List<String> result = proc.removeUnnecessaryHyphens(input);
        assertEquals("Esta es una palabra", result.get(0));
        assertEquals("cortada aquí.",       result.get(1));
    }

    @Test
    public void removeHyphens_shouldNotJoinWhenNextStartsUppercase() {
        List<String> input  = Arrays.asList("texto cor-", "Nuevo párrafo.");
        List<String> result = proc.removeUnnecessaryHyphens(input);
        // La siguiente línea empieza con mayúscula → no es partición tipográfica
        assertEquals("texto cor-",       result.get(0));
        assertEquals("Nuevo párrafo.",   result.get(1));
    }

    @Test
    public void removeHyphens_shouldNotJoinWhenNextIsBlank() {
        List<String> input  = Arrays.asList("pala-", "");
        List<String> result = proc.removeUnnecessaryHyphens(input);
        assertEquals("pala-", result.get(0));
        assertEquals("",      result.get(1));
    }

    // ── joinLines ─────────────────────────────────────────────────────────────

    @Test
    public void joinLines_shouldJoinContinuationLines() {
        List<String> input = Arrays.asList(
                "Esta es la primera línea del párrafo que continúa",
                "en la segunda línea sin punto final",
                "y termina aquí.");
        List<String> result = proc.joinLines(input, 0.40);
        // Las tres líneas deben unirse en una sola (sin fin de oración en medio)
        assertEquals(1, result.size());
        assertTrue(result.get(0).contains("primera") && result.get(0).contains("termina aquí."));
    }

    @Test
    public void joinLines_shouldNotJoinAfterSentenceEnd() {
        List<String> input = Arrays.asList(
                "Fin de la primera oración.",
                "Inicio de la segunda oración aquí.");
        List<String> result = proc.joinLines(input, 0.40);
        assertEquals(2, result.size());
    }

    @Test
    public void joinLines_shouldNotJoinAcrossBlankLines() {
        List<String> input = Arrays.asList("párrafo uno", "", "párrafo dos");
        List<String> result = proc.joinLines(input, 0.40);
        assertEquals(3, result.size());
    }

    // ── deleteBlankLinesBetween ───────────────────────────────────────────────

    @Test
    public void deleteBlankLines_shouldCollapseMultipleBlanks() {
        List<String> input  = Arrays.asList("línea 1", "", "", "", "línea 2");
        List<String> result = proc.deleteBlankLinesBetween(input);
        assertEquals(3, result.size());
        assertEquals("línea 1", result.get(0));
        assertEquals("",        result.get(1));
        assertEquals("línea 2", result.get(2));
    }

    @Test
    public void deleteBlankLines_shouldPreserveSingleBlank() {
        List<String> input  = Arrays.asList("a", "", "b");
        List<String> result = proc.deleteBlankLinesBetween(input);
        assertEquals(3, result.size());
    }

    // ── normalizeSceneBreaks ──────────────────────────────────────────────────

    @Test
    public void sceneBreaks_shouldNormalizeAsterisks() {
        List<String> input  = Arrays.asList("texto", "***", "más texto");
        List<String> result = proc.normalizeSceneBreaks(input, "");
        assertEquals("texto",   result.get(0));
        assertEquals("* * *",   result.get(1)); // reemplazado por defecto
        assertEquals("más texto", result.get(2));
    }

    @Test
    public void sceneBreaks_shouldNormalizeDashes() {
        List<String> input  = Arrays.asList("texto", "---", "más texto");
        List<String> result = proc.normalizeSceneBreaks(input, "──────");
        assertEquals("──────", result.get(1));
    }

    @Test
    public void sceneBreaks_shouldNotReplaceNormalText() {
        List<String> input  = Arrays.asList("--no es escena--");
        List<String> result = proc.normalizeSceneBreaks(input, "");
        assertEquals("--no es escena--", result.get(0));
    }

    // ── process (integración) ─────────────────────────────────────────────────

    @Test
    public void process_shouldReturnUnchangedWhenDisabled() {
        List<String> pages = Arrays.asList("  texto con margen", "pala-\nbra");
        HeuristicOptions opts = HeuristicOptions.disabled();
        List<String> result = proc.process(pages, opts, null);
        assertSame(pages, result);
    }

    @Test
    public void process_shouldApplyAllEnabledTransformations() {
        // Página con margen falso, guión de partición, líneas en blanco extra y escena
        String page = "  párrafo con mar-\n" +
                      "gen falso\n" +
                      "\n" +
                      "\n" +
                      "***\n" +
                      "siguiente párrafo";
        List<String> pages  = Arrays.asList(page);
        HeuristicOptions opts = HeuristicOptions.defaults();
        List<String> result = proc.process(pages, opts, null);
        String out = result.get(0);
        assertFalse("Márgenes falsos deben eliminarse", out.startsWith("  "));
        assertFalse("Guión de partición debe eliminarse", out.contains("mar-"));
        assertFalse("Líneas en blanco dobles deben colapsarse", out.contains("\n\n\n"));
        assertTrue("Cambio de escena debe normalizarse", out.contains("* * *"));
    }
}
