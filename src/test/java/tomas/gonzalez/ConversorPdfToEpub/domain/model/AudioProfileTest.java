package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import org.junit.Test;

import static org.junit.Assert.*;

public class AudioProfileTest {

    @Test
    public void defaultConstructor_shouldHaveSensibleDefaults() {
        AudioProfile p = new AudioProfile();
        assertEquals(AudioOutputFormat.WAV, p.getFormat());
        assertEquals(128, p.getBitrate());
        assertEquals(22050, p.getSampleRate());
        assertEquals(1, p.getChannels());
        assertFalse(p.isNormalizeLoudness());
        assertFalse(p.isTrimSilence());
        assertEquals(0, p.getIntroSilenceMs());
        assertEquals(0, p.getOutroSilenceMs());
    }

    @Test
    public void defaultConstructor_shouldGenerateUniqueIds() {
        AudioProfile a = new AudioProfile();
        AudioProfile b = new AudioProfile();
        assertNotEquals(a.getId(), b.getId());
    }

    @Test
    public void rawWav_factory_shouldReturnWavFormat() {
        AudioProfile p = AudioProfile.rawWav();
        assertEquals(AudioOutputFormat.WAV, p.getFormat());
        assertNotNull(p.getName());
        assertFalse(p.getName().isEmpty());
    }

    @Test
    public void mp3Mobile_factory_shouldReturnMp3WithNormalization() {
        AudioProfile p = AudioProfile.mp3Mobile();
        assertEquals(AudioOutputFormat.MP3, p.getFormat());
        assertEquals(128, p.getBitrate());
        assertEquals(22050, p.getSampleRate());
        assertEquals(1, p.getChannels());
        assertTrue(p.isNormalizeLoudness());
    }

    @Test
    public void toString_shouldReturnNameWhenSet() {
        AudioProfile p = new AudioProfile();
        p.setName("Mi perfil");
        assertEquals("Mi perfil", p.toString());
    }

    @Test
    public void toString_shouldReturnFormatLabelWhenNameIsNull() {
        AudioProfile p = new AudioProfile();
        p.setName(null);
        assertNotNull(p.toString());
        assertFalse(p.toString().isEmpty());
    }

    @Test
    public void setters_shouldUpdateAllFields() {
        AudioProfile p = new AudioProfile();
        p.setFormat(AudioOutputFormat.OGG);
        p.setBitrate(192);
        p.setSampleRate(44100);
        p.setChannels(2);
        p.setNormalizeLoudness(true);
        p.setTrimSilence(true);
        p.setIntroSilenceMs(500);
        p.setOutroSilenceMs(300);

        assertEquals(AudioOutputFormat.OGG, p.getFormat());
        assertEquals(192, p.getBitrate());
        assertEquals(44100, p.getSampleRate());
        assertEquals(2, p.getChannels());
        assertTrue(p.isNormalizeLoudness());
        assertTrue(p.isTrimSilence());
        assertEquals(500, p.getIntroSilenceMs());
        assertEquals(300, p.getOutroSilenceMs());
    }
}
