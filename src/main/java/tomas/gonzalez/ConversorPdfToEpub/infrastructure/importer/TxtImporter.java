package tomas.gonzalez.ConversorPdfToEpub.infrastructure.importer;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Importador de ficheros de texto plano (.txt).
 *
 * <p>Heurísticas aplicadas:
 * <ul>
 *   <li>Líneas cortas completamente en MAYÚSCULAS (5–60 chars) → candidatos a HEADING_1.</li>
 *   <li>Líneas que encajan en {@code \d+(\.\d+)*\s+[A-ZÁ-Ú].{2,60}} → HEADING_2.</li>
 *   <li>Bloques de líneas separados por líneas en blanco → párrafos.</li>
 *   <li>Líneas que empiezan con {@code - }, {@code * }, {@code 1. } → ítem de lista.</li>
 *   <li>Guiones de final de línea pegados → palabras recompuestas automáticamente.</li>
 * </ul>
 * </p>
 */
public class TxtImporter implements DocumentImporter {

    private static final Set<String> SUPPORTED = Set.of("txt", "text");

    // All-caps heading: 5-60 chars, starts with a letter
    private static final Pattern ALL_CAPS_HEADING = Pattern.compile(
            "^[\\p{Lu}\\d][\\p{Lu}\\d\\s\\p{Punct}]{4,58}$", Pattern.UNICODE_CHARACTER_CLASS);

    // Numbered heading: "1.2.3 Title"
    private static final Pattern NUMBERED_HEADING = Pattern.compile(
            "^\\d+(\\.\\d+)*\\.?\\s+[\\p{L}\\d].{2,60}$");

    // Chapter keyword
    private static final Pattern CHAPTER_KEYWORD = Pattern.compile(
            "^\\s*(cap[ií]tulo|chapter|parte|tema|secci[oó]n|unidad)\\b.*",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    // List item
    private static final Pattern LIST_ITEM = Pattern.compile(
            "^\\s*([-*+]|\\d+[.)])\\s+.+");

    // Separator
    private static final Pattern SEPARATOR = Pattern.compile("^[-=*_#~]{4,}\\s*$");

    @Override
    public boolean supports(String extension) {
        return SUPPORTED.contains(extension.toLowerCase());
    }

    @Override
    public BookProject importDocument(File file, Consumer<String> log) throws IOException {
        log(log, "Parseando TXT: " + file.getName());
        String raw = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        String[] lines = raw.split("\\r?\\n", -1);

        BookProject project = new BookProject();
        ImporterUtils.applyFilenameMetadata(project, file);

        List<Chapter> chapters = parseLines(lines);
        chapters = ImporterUtils.removeEmptyChapters(chapters);

        if (chapters.isEmpty()) {
            Chapter ch = new Chapter(ImporterUtils.chapterId(1),
                    project.getMetadata().getTitle(), 0);
            if (!raw.isBlank()) ch.addBlock(
                    new ContentBlock(ContentBlockType.PARAGRAPH, raw.strip(), 0, 0));
            chapters.add(ch);
        }

        project.setChapters(chapters);
        project.setTotalPages(chapters.size());
        log(log, "  TXT importado: " + chapters.size() + " capítulo(s).");
        return project;
    }

    // ── Parseo ───────────────────────────────────────────────────────────────

    private List<Chapter> parseLines(String[] lines) {
        List<Chapter> chapters = new ArrayList<>();
        List<String> paraLines = new ArrayList<>();
        List<String> listItems = new ArrayList<>();
        int blockOrder = 0;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];

            // Separator line → flush and ignore
            if (SEPARATOR.matcher(line.strip()).matches()) {
                blockOrder = flush(paraLines, listItems, chapters, blockOrder);
                continue;
            }

            // Blank line → flush paragraph
            if (line.strip().isBlank()) {
                blockOrder = flush(paraLines, listItems, chapters, blockOrder);
                continue;
            }

            // List item
            if (LIST_ITEM.matcher(line).matches()) {
                if (!paraLines.isEmpty()) {
                    String joined = rejoinHyphens(String.join(" ", paraLines));
                    ImporterUtils.addBlock(chapters, ContentBlockType.PARAGRAPH, joined, blockOrder++);
                    paraLines.clear();
                }
                String item = line.replaceFirst("^\\s*([-*+]|\\d+[.)])\\s+", "").strip();
                listItems.add(item);
                continue;
            }

            // Detected as heading?
            int headingLevel = classifyHeading(line.strip());
            if (headingLevel > 0) {
                blockOrder = flush(paraLines, listItems, chapters, blockOrder);
                String title = line.strip();
                if (headingLevel == 1) {
                    // New chapter
                    int idx = chapters.size() + 1;
                    chapters.add(new Chapter(ImporterUtils.chapterId(idx), title, 0));
                    blockOrder = 0;
                } else {
                    ImporterUtils.addBlock(chapters, ImporterUtils.headingType(headingLevel),
                            title, blockOrder++);
                }
                continue;
            }

            // Check for hyphenated line continuation
            if (!paraLines.isEmpty()) {
                String last = paraLines.get(paraLines.size() - 1);
                if (last.endsWith("-")) {
                    paraLines.set(paraLines.size() - 1,
                            last.substring(0, last.length() - 1) + line.strip());
                    continue;
                }
            }

            // Regular paragraph line (flush list if needed)
            if (!listItems.isEmpty()) {
                String joined = String.join("\n", listItems).strip();
                ImporterUtils.addBlock(chapters, ContentBlockType.LIST, joined, blockOrder++);
                listItems.clear();
            }
            paraLines.add(line.strip());
        }

        flush(paraLines, listItems, chapters, blockOrder);
        return chapters;
    }

    private int classifyHeading(String line) {
        if (line.length() < 4 || line.length() > 80) return 0;
        if (CHAPTER_KEYWORD.matcher(line).matches()) return 1;
        if (ALL_CAPS_HEADING.matcher(line).matches() && !line.contains(" ")
                || (ALL_CAPS_HEADING.matcher(line).matches()
                && line.equals(line.toUpperCase())
                && line.length() <= 60)) return 1;
        if (NUMBERED_HEADING.matcher(line).matches()) return 2;
        return 0;
    }

    private int flush(List<String> paraLines, List<String> listItems,
                      List<Chapter> chapters, int blockOrder) {
        if (!listItems.isEmpty()) {
            String joined = String.join("\n", listItems).strip();
            ImporterUtils.addBlock(chapters, ContentBlockType.LIST, joined, blockOrder++);
            listItems.clear();
        }
        if (!paraLines.isEmpty()) {
            String joined = rejoinHyphens(String.join(" ", paraLines)).strip();
            if (!joined.isBlank())
                ImporterUtils.addBlock(chapters, ContentBlockType.PARAGRAPH, joined, blockOrder++);
            paraLines.clear();
        }
        return blockOrder;
    }

    private String rejoinHyphens(String text) {
        return text.replaceAll("(\\p{L}+)-\\s+(\\p{Ll})", "$1$2");
    }

    private void log(Consumer<String> log, String msg) {
        if (log != null) log.accept(msg);
    }
}
