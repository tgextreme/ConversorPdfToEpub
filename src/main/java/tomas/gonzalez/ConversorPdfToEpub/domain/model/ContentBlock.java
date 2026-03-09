package tomas.gonzalez.ConversorPdfToEpub.domain.model;

public class ContentBlock {

    private ContentBlockType type;
    private String text;
    private int sourcePage;
    private int order;
    private double confidence;

    public ContentBlock(ContentBlockType type, String text, int sourcePage, int order) {
        this.type = type;
        this.text = text;
        this.sourcePage = sourcePage;
        this.order = order;
        this.confidence = 1.0;
    }

    public ContentBlockType getType() { return type; }
    public void setType(ContentBlockType type) { this.type = type; }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public int getSourcePage() { return sourcePage; }
    public void setSourcePage(int sourcePage) { this.sourcePage = sourcePage; }

    public int getOrder() { return order; }
    public void setOrder(int order) { this.order = order; }

    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }

    @Override
    public String toString() {
        String preview = text.length() > 80 ? text.substring(0, 80) + "…" : text;
        return "[" + type.getLabel() + "] " + preview;
    }
}
