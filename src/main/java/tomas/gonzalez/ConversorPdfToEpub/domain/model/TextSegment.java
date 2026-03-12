package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import java.util.UUID;

/**
 * Unidad mínima de texto procesable para síntesis de voz.
 * Generada por el motor de segmentación a partir de un BookProject.
 */
public class TextSegment {

    private String id;
    private String projectId;
    private int orderIndex;
    private String chapterId;
    private String title;
    private String content;
    private int charCount;
    /** Duración estimada en segundos (aproximada: ~5 chars/segundo a velocidad normal). */
    private double estimatedDuration;
    private SegmentType type;

    public TextSegment() {
        this.id = UUID.randomUUID().toString();
    }

    public TextSegment(String chapterId, String title, String content, int orderIndex, SegmentType type) {
        this();
        this.chapterId = chapterId;
        this.title = title;
        this.content = content;
        this.orderIndex = orderIndex;
        this.type = type;
        this.charCount = content != null ? content.length() : 0;
        this.estimatedDuration = charCount / 5.0;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }

    public int getOrderIndex() { return orderIndex; }
    public void setOrderIndex(int orderIndex) { this.orderIndex = orderIndex; }

    public String getChapterId() { return chapterId; }
    public void setChapterId(String chapterId) { this.chapterId = chapterId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getContent() { return content; }
    public void setContent(String content) {
        this.content = content;
        this.charCount = content != null ? content.length() : 0;
        this.estimatedDuration = charCount / 5.0;
    }

    public int getCharCount() { return charCount; }

    public double getEstimatedDuration() { return estimatedDuration; }
    public void setEstimatedDuration(double estimatedDuration) {
        this.estimatedDuration = estimatedDuration;
    }

    public SegmentType getType() { return type; }
    public void setType(SegmentType type) { this.type = type; }

    /** Duración estimada formateada como mm:ss */
    public String getFormattedDuration() {
        int secs = (int) estimatedDuration;
        return String.format("%d:%02d", secs / 60, secs % 60);
    }

    @Override
    public String toString() {
        return String.format("[%d] %s (%d chars, ~%s)", orderIndex, title, charCount, getFormattedDuration());
    }
}
