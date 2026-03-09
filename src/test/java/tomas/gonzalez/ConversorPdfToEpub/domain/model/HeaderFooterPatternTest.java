package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public class HeaderFooterPatternTest {

    @Test
    public void getPercent_shouldCalculateCorrectly() {
        HeaderFooterPattern p = new HeaderFooterPattern(
                "texto", false, PatternPosition.HEADER, 3, 12, Arrays.asList(1, 2, 3));
        assertEquals(25, p.getPercent());
    }

    @Test
    public void getPercent_shouldReturnZeroWhenTotalPagesIsZero() {
        HeaderFooterPattern p = new HeaderFooterPattern();
        p.setTotalPages(0);
        p.setFrequency(5);
        assertEquals(0, p.getPercent());
    }

    @Test
    public void getPercent_shouldReturn100WhenAllPagesMatch() {
        HeaderFooterPattern p = new HeaderFooterPattern(
                "texto", false, PatternPosition.FOOTER, 4, 4, Arrays.asList(1, 2, 3, 4));
        assertEquals(100, p.getPercent());
    }

    @Test
    public void toString_withoutRegex_shouldReturnText() {
        HeaderFooterPattern p = new HeaderFooterPattern(
                "Mi Libro", false, PatternPosition.HEADER, 4, 4, Arrays.asList(1, 2, 3, 4));
        assertEquals("Mi Libro", p.toString());
    }

    @Test
    public void toString_withRegex_shouldHaveRegexPrefixAndText() {
        HeaderFooterPattern p = new HeaderFooterPattern(
                "Pag\\.\\d+", true, PatternPosition.FOOTER, 4, 4, Arrays.asList(1, 2, 3, 4));
        assertTrue(p.toString().contains("[regex]"));
        assertTrue(p.toString().contains("Pag\\.\\d+"));
    }

    @Test
    public void fullConstructor_shouldSetEnabledToTrue() {
        HeaderFooterPattern p = new HeaderFooterPattern(
                "text", false, PatternPosition.BOTH, 2, 4, Arrays.asList(1, 2));
        assertTrue(p.isEnabled());
    }

    @Test
    public void setEnabled_shouldToggleEnabledState() {
        HeaderFooterPattern p = new HeaderFooterPattern(
                "text", false, PatternPosition.HEADER, 2, 4, Arrays.asList(1, 2));
        assertTrue(p.isEnabled());
        p.setEnabled(false);
        assertFalse(p.isEnabled());
    }

    @Test
    public void setters_shouldUpdateAllFields() {
        HeaderFooterPattern p = new HeaderFooterPattern();
        p.setText("nuevo");
        p.setRegex(true);
        p.setPosition(PatternPosition.FOOTER);
        p.setFrequency(7);
        p.setTotalPages(10);
        p.setPageNumbers(Arrays.asList(1, 3, 5));

        assertEquals("nuevo", p.getText());
        assertTrue(p.isRegex());
        assertEquals(PatternPosition.FOOTER, p.getPosition());
        assertEquals(7, p.getFrequency());
        assertEquals(10, p.getTotalPages());
        assertEquals(3, p.getPageNumbers().size());
    }
}
