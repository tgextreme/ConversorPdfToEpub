package tomas.gonzalez.ConversorPdfToEpub.domain.model;

public enum AudioOutputFormat {
    WAV("WAV", "wav", "audio/wav"),
    MP3("MP3", "mp3", "audio/mpeg"),
    OGG("OGG Vorbis", "ogg", "audio/ogg"),
    M4B("M4B Audiolibro", "m4b", "audio/mp4");

    private final String label;
    private final String extension;
    private final String mimeType;

    AudioOutputFormat(String label, String extension, String mimeType) {
        this.label = label;
        this.extension = extension;
        this.mimeType = mimeType;
    }

    public String getLabel() { return label; }
    public String getExtension() { return extension; }
    public String getMimeType() { return mimeType; }

    @Override
    public String toString() { return label; }
}
