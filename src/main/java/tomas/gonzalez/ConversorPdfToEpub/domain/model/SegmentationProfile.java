package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import java.util.UUID;

/**
 * Perfil de segmentación: define cómo se divide el texto de un proyecto en segmentos.
 */
public class SegmentationProfile {

    private String id;
    private String name;
    private SplitMode splitMode;
    private int maxChars;
    private int maxWords;
    private boolean splitByChapter;
    private boolean splitByHeading;
    private boolean splitByParagraph;
    private boolean mergeShortSegments;
    private int mergeMinChars;
    private boolean preserveDialogues;
    private int targetDurationSeconds;

    public SegmentationProfile() {
        this.id = UUID.randomUUID().toString();
        // Defaults razonables
        this.splitMode = SplitMode.BY_CHAPTER;
        this.maxChars = 4000;
        this.maxWords = 700;
        this.splitByChapter = true;
        this.splitByHeading = false;
        this.splitByParagraph = false;
        this.mergeShortSegments = true;
        this.mergeMinChars = 200;
        this.preserveDialogues = true;
        this.targetDurationSeconds = 240; // 4 minutos
    }

    /** Perfil preconfigurado: audiolibro (capítulos largos). */
    public static SegmentationProfile audiobook() {
        SegmentationProfile p = new SegmentationProfile();
        p.name = "Audiolibro";
        p.splitMode = SplitMode.BY_CHAPTER;
        return p;
    }

    /** Perfil preconfigurado: apuntes cortos (≤1500 chars por segmento). */
    public static SegmentationProfile shortNotes() {
        SegmentationProfile p = new SegmentationProfile();
        p.name = "Apuntes cortos";
        p.splitMode = SplitMode.HYBRID;
        p.maxChars = 1500;
        p.targetDurationSeconds = 90;
        return p;
    }

    /** Perfil preconfigurado: pistas de 2–4 minutos. */
    public static SegmentationProfile mediaTracks() {
        SegmentationProfile p = new SegmentationProfile();
        p.name = "Pistas 2–4 min";
        p.splitMode = SplitMode.BY_DURATION;
        p.targetDurationSeconds = 180;
        return p;
    }

    // ── Getters y Setters ─────────────────────────────────────────────────────

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public SplitMode getSplitMode() { return splitMode; }
    public void setSplitMode(SplitMode splitMode) { this.splitMode = splitMode; }

    public int getMaxChars() { return maxChars; }
    public void setMaxChars(int maxChars) { this.maxChars = maxChars; }

    public int getMaxWords() { return maxWords; }
    public void setMaxWords(int maxWords) { this.maxWords = maxWords; }

    public boolean isSplitByChapter() { return splitByChapter; }
    public void setSplitByChapter(boolean splitByChapter) { this.splitByChapter = splitByChapter; }

    public boolean isSplitByHeading() { return splitByHeading; }
    public void setSplitByHeading(boolean splitByHeading) { this.splitByHeading = splitByHeading; }

    public boolean isSplitByParagraph() { return splitByParagraph; }
    public void setSplitByParagraph(boolean splitByParagraph) { this.splitByParagraph = splitByParagraph; }

    public boolean isMergeShortSegments() { return mergeShortSegments; }
    public void setMergeShortSegments(boolean mergeShortSegments) {
        this.mergeShortSegments = mergeShortSegments;
    }

    public int getMergeMinChars() { return mergeMinChars; }
    public void setMergeMinChars(int mergeMinChars) { this.mergeMinChars = mergeMinChars; }

    public boolean isPreserveDialogues() { return preserveDialogues; }
    public void setPreserveDialogues(boolean preserveDialogues) { this.preserveDialogues = preserveDialogues; }

    public int getTargetDurationSeconds() { return targetDurationSeconds; }
    public void setTargetDurationSeconds(int targetDurationSeconds) {
        this.targetDurationSeconds = targetDurationSeconds;
    }

    @Override
    public String toString() {
        return name != null ? name : splitMode.getLabel();
    }
}
