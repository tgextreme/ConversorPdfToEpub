package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import java.util.ArrayList;
import java.util.List;

public class Chapter {

    private String id;
    private String title;
    private List<ContentBlock> blocks;
    private int sourcePageStart;

    public Chapter(String id, String title, int sourcePageStart) {
        this.id = id;
        this.title = title;
        this.blocks = new ArrayList<>();
        this.sourcePageStart = sourcePageStart;
    }

    public void addBlock(ContentBlock block) {
        blocks.add(block);
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public List<ContentBlock> getBlocks() { return blocks; }
    public void setBlocks(List<ContentBlock> blocks) { this.blocks = blocks; }

    public int getSourcePageStart() { return sourcePageStart; }
    public void setSourcePageStart(int sourcePageStart) { this.sourcePageStart = sourcePageStart; }

    @Override
    public String toString() {
        return title;
    }
}
