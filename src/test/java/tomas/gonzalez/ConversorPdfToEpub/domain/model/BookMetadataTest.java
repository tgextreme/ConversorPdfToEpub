package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import org.junit.Test;

import static org.junit.Assert.*;

public class BookMetadataTest {

    @Test
    public void constructor_shouldSetDefaultValues() {
        BookMetadata m = new BookMetadata();
        assertEquals("Sin título", m.getTitle());
        assertEquals("Autor desconocido", m.getAuthor());
        assertEquals("es", m.getLanguage());
        assertNotNull(m.getIdentifier());
        assertFalse(m.getIdentifier().isEmpty());
        assertEquals("", m.getPublisher());
        assertEquals("", m.getSubject());
        assertEquals("", m.getDescription());
        assertNotNull(m.getDate());
    }

    @Test
    public void setters_shouldUpdateValues() {
        BookMetadata m = new BookMetadata();
        m.setTitle("El libro");
        m.setAuthor("Tomas");
        m.setLanguage("en");
        m.setPublisher("Editorial X");
        m.setSubject("Tecnología");
        m.setDescription("Una descripción.");
        m.setDate("2026-01-01");

        assertEquals("El libro", m.getTitle());
        assertEquals("Tomas", m.getAuthor());
        assertEquals("en", m.getLanguage());
        assertEquals("Editorial X", m.getPublisher());
        assertEquals("Tecnología", m.getSubject());
        assertEquals("Una descripción.", m.getDescription());
        assertEquals("2026-01-01", m.getDate());
    }

    @Test
    public void identifier_setterShouldOverrideUuid() {
        BookMetadata m = new BookMetadata();
        m.setIdentifier("id-fijo-123");
        assertEquals("id-fijo-123", m.getIdentifier());
    }

    @Test
    public void twoInstances_shouldHaveDifferentIdentifiers() {
        BookMetadata a = new BookMetadata();
        BookMetadata b = new BookMetadata();
        assertNotEquals(a.getIdentifier(), b.getIdentifier());
    }
}
