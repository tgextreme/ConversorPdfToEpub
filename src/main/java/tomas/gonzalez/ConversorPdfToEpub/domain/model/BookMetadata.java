package tomas.gonzalez.ConversorPdfToEpub.domain.model;

import java.time.LocalDate;
import java.util.UUID;

public class BookMetadata {

    private String title;
    private String author;
    private String language;
    private String identifier;
    private String publisher;
    private String subject;
    private String description;
    private String date;

    public BookMetadata() {
        this.title = "Sin título";
        this.author = "Autor desconocido";
        this.language = "es";
        this.identifier = UUID.randomUUID().toString();
        this.publisher = "";
        this.subject = "";
        this.description = "";
        this.date = LocalDate.now().toString();
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getIdentifier() { return identifier; }
    public void setIdentifier(String identifier) { this.identifier = identifier; }

    public String getPublisher() { return publisher; }
    public void setPublisher(String publisher) { this.publisher = publisher; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }
}
