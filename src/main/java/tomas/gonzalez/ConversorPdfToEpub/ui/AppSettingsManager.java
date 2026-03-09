package tomas.gonzalez.ConversorPdfToEpub.ui;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.AppSettings;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Singleton que gestiona la configuración persistente de la aplicación.
 * La configuración se serializa a/desde {@code $HOME/.conversorpdf/settings.json}.
 */
public class AppSettingsManager {

    private static volatile AppSettingsManager instance;
    private AppSettings settings;

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    private AppSettingsManager() {
        load();
    }

    /** Devuelve la instancia única (hilo-seguro, doble verificación). */
    public static AppSettingsManager getInstance() {
        if (instance == null) {
            synchronized (AppSettingsManager.class) {
                if (instance == null) instance = new AppSettingsManager();
            }
        }
        return instance;
    }

    /** Devuelve la configuración en memoria (nunca {@code null}). */
    public AppSettings getSettings() { return settings; }

    /**
     * Persiste la configuración actual en disco.
     * Los fallos de escritura se ignoran para no interrumpir la aplicación.
     */
    public void save() {
        try {
            Path path = settingsPath();
            Files.createDirectories(path.getParent());
            MAPPER.writeValue(path.toFile(), settings);
        } catch (IOException ignored) {
            // Fallos de guardado son no-fatales
        }
    }

    private void load() {
        Path path = settingsPath();
        if (Files.exists(path)) {
            try {
                settings = MAPPER.readValue(path.toFile(), AppSettings.class);
            } catch (IOException e) {
                settings = new AppSettings(); // Usa valores por defecto si el JSON es inválido
            }
        } else {
            settings = new AppSettings();
        }
    }

    private static Path settingsPath() {
        return Path.of(System.getProperty("user.home"), ".conversorpdf", "settings.json");
    }
}
