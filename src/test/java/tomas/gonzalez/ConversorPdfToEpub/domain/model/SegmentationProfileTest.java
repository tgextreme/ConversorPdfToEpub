package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import org.junit.Test;

import static org.junit.Assert.*;

public class SegmentationProfileTest {

    @Test
    public void defaultConstructor_shouldHaveSensibleDefaults() {
        SegmentationProfile p = new SegmentationProfile();
        assertEquals(SplitMode.BY_CHAPTER, p.getSplitMode());
        assertEquals(4000, p.getMaxChars());
        assertEquals(700, p.getMaxWords());
        assertTrue(p.isSplitByChapter());
        assertFalse(p.isSplitByHeading());
        assertFalse(p.isSplitByParagraph());
        assertTrue(p.isMergeShortSegments());
        assertEquals(200, p.getMergeMinChars());
        assertTrue(p.isPreserveDialogues());
        assertEquals(240, p.getTargetDurationSeconds());
    }

    @Test
    public void defaultConstructor_shouldGenerateUniqueIds() {
        SegmentationProfile a = new SegmentationProfile();
        SegmentationProfile b = new SegmentationProfile();
        assertNotEquals(a.getId(), b.getId());
    }

    @Test
    public void audiobook_factory_shouldReturnByChapterMode() {
        SegmentationProfile p = SegmentationProfile.audiobook();
        assertEquals(SplitMode.BY_CHAPTER, p.getSplitMode());
        assertEquals("Audiolibro", p.getName());
    }

    @Test
    public void shortNotes_factory_shouldUseHybridWithSmallLimit() {
        SegmentationProfile p = SegmentationProfile.shortNotes();
        assertEquals(SplitMode.HYBRID, p.getSplitMode());
        assertEquals(1500, p.getMaxChars());
        assertEquals(90, p.getTargetDurationSeconds());
    }

    @Test
    public void mediaTracks_factory_shouldUseByDurationMode() {
        SegmentationProfile p = SegmentationProfile.mediaTracks();
        assertEquals(SplitMode.BY_DURATION, p.getSplitMode());
        assertEquals(180, p.getTargetDurationSeconds());
    }

    @Test
    public void setters_shouldUpdateAllFields() {
        SegmentationProfile p = new SegmentationProfile();
        p.setName("Mi perfil");
        p.setSplitMode(SplitMode.HYBRID);
        p.setMaxChars(2000);
        p.setMaxWords(400);
        p.setSplitByChapter(false);
        p.setSplitByHeading(true);
        p.setSplitByParagraph(true);
        p.setMergeShortSegments(false);
        p.setMergeMinChars(100);
        p.setPreserveDialogues(false);
        p.setTargetDurationSeconds(120);

        assertEquals("Mi perfil", p.getName());
        assertEquals(SplitMode.HYBRID, p.getSplitMode());
        assertEquals(2000, p.getMaxChars());
        assertEquals(400, p.getMaxWords());
        assertFalse(p.isSplitByChapter());
        assertTrue(p.isSplitByHeading());
        assertTrue(p.isSplitByParagraph());
        assertFalse(p.isMergeShortSegments());
        assertEquals(100, p.getMergeMinChars());
        assertFalse(p.isPreserveDialogues());
        assertEquals(120, p.getTargetDurationSeconds());
    }
}
