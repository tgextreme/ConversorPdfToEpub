package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import org.junit.Test;

import static org.junit.Assert.*;

public class VoiceProfileTest {

    @Test
    public void defaultConstructor_shouldHaveSensibleDefaults() {
        VoiceProfile p = new VoiceProfile();
        assertNotNull(p.getEngineType());
        assertEquals("es-ES", p.getLanguage());
        assertEquals(1.0f, p.getRate(), 0.001f);
        assertEquals(0f, p.getPitch(), 0.001f);
        assertEquals(100f, p.getVolume(), 0.001f);
        assertFalse(p.isSsmlEnabled());
    }

    @Test
    public void defaultConstructor_shouldGenerateUniqueIds() {
        VoiceProfile a = new VoiceProfile();
        VoiceProfile b = new VoiceProfile();
        assertNotEquals(a.getId(), b.getId());
    }

    @Test
    public void neutralSpanish_factory_shouldHaveDefaultRate() {
        VoiceProfile p = VoiceProfile.neutralSpanish();
        assertEquals(1.0f, p.getRate(), 0.001f);
        assertNotNull(p.getName());
        assertFalse(p.getName().isEmpty());
    }

    @Test
    public void fastReview_factory_shouldHaveHigherRate() {
        VoiceProfile p = VoiceProfile.fastReview();
        assertEquals(1.4f, p.getRate(), 0.001f);
        assertNotNull(p.getName());
    }

    @Test
    public void setRate_tooLow_shouldClampToMin() {
        VoiceProfile p = new VoiceProfile();
        p.setRate(0.1f);
        assertEquals(0.5f, p.getRate(), 0.001f);
    }

    @Test
    public void setRate_tooHigh_shouldClampToMax() {
        VoiceProfile p = new VoiceProfile();
        p.setRate(3.0f);
        assertEquals(2.0f, p.getRate(), 0.001f);
    }

    @Test
    public void setRate_validValue_shouldSetDirectly() {
        VoiceProfile p = new VoiceProfile();
        p.setRate(1.25f);
        assertEquals(1.25f, p.getRate(), 0.001f);
    }

    @Test
    public void setVolume_negative_shouldClampToZero() {
        VoiceProfile p = new VoiceProfile();
        p.setVolume(-5f);
        assertEquals(0f, p.getVolume(), 0.001f);
    }

    @Test
    public void setVolume_tooHigh_shouldClampTo100() {
        VoiceProfile p = new VoiceProfile();
        p.setVolume(200f);
        assertEquals(100f, p.getVolume(), 0.001f);
    }

    @Test
    public void setVolume_validValue_shouldSetDirectly() {
        VoiceProfile p = new VoiceProfile();
        p.setVolume(75f);
        assertEquals(75f, p.getVolume(), 0.001f);
    }

    @Test
    public void toString_shouldReturnNameWhenSet() {
        VoiceProfile p = new VoiceProfile();
        p.setName("Voz principal");
        assertEquals("Voz principal", p.toString());
    }

    @Test
    public void toString_withoutName_shouldContainEngineType() {
        VoiceProfile p = new VoiceProfile();
        p.setName(null);
        String str = p.toString();
        assertNotNull(str);
        assertFalse(str.isEmpty());
    }

    @Test
    public void setters_shouldUpdateAllFields() {
        VoiceProfile p = new VoiceProfile();
        p.setVoiceId("Microsoft Zira");
        p.setLanguage("en-US");
        p.setPitch(2.0f);
        p.setSsmlEnabled(true);

        assertEquals("Microsoft Zira", p.getVoiceId());
        assertEquals("en-US", p.getLanguage());
        assertEquals(2.0f, p.getPitch(), 0.001f);
        assertTrue(p.isSsmlEnabled());
    }
}
