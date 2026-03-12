package tomas.gonzalez.ConversorPdfToEpub.domain.segmentation;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Utilidades compartidas entre estrategias de segmentación.
 */
class SegmentationUtils {

    /** Tipos de bloque que aportan texto legible para TTS. */
    static boolean isReadableBlock(ContentBlockType type) {
        return type == ContentBlockType.HEADING_1
                || type == ContentBlockType.HEADING_2
                || type == ContentBlockType.HEADING_3
                || type == ContentBlockType.PARAGRAPH
                || type == ContentBlockType.QUOTE
                || type == ContentBlockType.LIST
                || type == ContentBlockType.FOOTNOTE;
    }

    /** Extrae el texto TTS de un capítulo, uniendo solo los bloques legibles. */
    static String extractText(Chapter chapter) {
        if (chapter == null || chapter.getBlocks() == null || chapter.getBlocks().isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (ContentBlock block : chapter.getBlocks()) {
            if (block == null || block.getType() == null || !isReadableBlock(block.getType())) continue;
            String text = block.getText();
            if (text != null && !text.isBlank()) {
                sb.append(text.strip()).append("\n\n");
            }
        }
        return sb.toString().strip();
    }

    /**
     * Divide un texto largo en sub-segmentos respetando el límite de caracteres.
     * Intenta cortar en límites de oración o párrafo.
     */
    static List<String> splitByChars(String text, int maxChars) {
        List<String> parts = new ArrayList<>();
        if (text == null || text.isBlank()) return parts;
        if (text.length() <= maxChars) {
            parts.add(text);
            return parts;
        }

        int start = 0;
        while (start < text.length()) {
            int end = Math.min(start + maxChars, text.length());
            if (end < text.length()) {
                // Buscar último separador fuerte antes del límite
                int cut = findBestCut(text, start, end);
                parts.add(text.substring(start, cut).strip());
                start = cut;
                // Saltar espacios/saltos de línea iniciales
                while (start < text.length() && Character.isWhitespace(text.charAt(start))) {
                    start++;
                }
            } else {
                String last = text.substring(start).strip();
                if (!last.isBlank()) parts.add(last);
                break;
            }
        }
        return parts;
    }

    /** Encuentra el mejor punto de corte entre start y end (prioriza párrafo > oración > coma > palabra). */
    private static int findBestCut(String text, int start, int end) {
        // 1. Párrafo doble (\n\n)
        int idx = text.lastIndexOf("\n\n", end);
        if (idx > start) return idx + 2;

        // 2. Fin de oración: . ? ! ;
        for (char sep : new char[]{'.', '?', '!', ';'}) {
            int i = lastIndexOfChar(text, sep, start, end);
            if (i > start) return i + 1;
        }

        // 3. Coma
        int i = lastIndexOfChar(text, ',', start, end);
        if (i > start) return i + 1;

        // 4. Espacio (corte por palabra)
        i = lastIndexOfChar(text, ' ', start, end);
        if (i > start) return i + 1;

        // 5. Corte duro
        return end;
    }

    private static int lastIndexOfChar(String text, char c, int from, int to) {
        for (int i = to - 1; i >= from; i--) {
            if (text.charAt(i) == c) return i;
        }
        return -1;
    }
}
