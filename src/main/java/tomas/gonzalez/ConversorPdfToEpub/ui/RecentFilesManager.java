package tomas.gonzalez.ConversorPdfToEpub.ui;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * Gestiona el historial de archivos PDF abiertos recientemente.
 * Los rutas se almacenan en {@link Preferences} del sistema y persisten entre sesiones.
 */
public class RecentFilesManager {

    private static final int MAX_RECENT = 8;
    private static final String KEY_PREFIX = "recent_";
    private static final String KEY_COUNT  = "recent_count";

    private final Preferences prefs =
            Preferences.userNodeForPackage(RecentFilesManager.class);

    /**
     * Devuelve la lista de archivos recientes (solo los que siguen existiendo en disco).
     * El más reciente va primero.
     */
    public List<File> getRecentFiles() {
        int count = prefs.getInt(KEY_COUNT, 0);
        List<File> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String path = prefs.get(KEY_PREFIX + i, null);
            if (path != null) {
                File f = new File(path);
                if (f.exists()) result.add(f);
            }
        }
        return result;
    }

    /**
     * Añade un archivo al principio del historial.
     * Si ya estaba, lo mueve al principio. Limita la lista a {@value #MAX_RECENT} entradas.
     */
    public void addRecentFile(File file) {
        String newPath = file.getAbsolutePath();
        List<File> current = getRecentFiles();

        // Eliminar duplicado si existía
        current.removeIf(f -> f.getAbsolutePath().equals(newPath));

        // Insertar al principio
        current.add(0, file);

        // Truncar al máximo
        if (current.size() > MAX_RECENT) {
            current = current.subList(0, MAX_RECENT);
        }

        // Persistir
        prefs.putInt(KEY_COUNT, current.size());
        for (int i = 0; i < current.size(); i++) {
            prefs.put(KEY_PREFIX + i, current.get(i).getAbsolutePath());
        }
    }
}
