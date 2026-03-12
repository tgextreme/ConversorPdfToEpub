package tomas.gonzalez.ConversorPdfToEpub.ui;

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

    // Se mantiene opcional para que la app no falle al arrancar si faltan dependencias en runtime.
    private static final Object MAPPER = createOptionalMapper();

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
            if (MAPPER != null) {
                writeValue(MAPPER, path, settings);
            }
        } catch (IOException ignored) {
            // Fallos de guardado son no-fatales
        }
    }

    private void load() {
        Path path = settingsPath();
        if (Files.exists(path)) {
            try {
                if (MAPPER != null) {
                    settings = readValue(MAPPER, path, AppSettings.class);
                } else {
                    settings = new AppSettings();
                }
            } catch (Exception e) {
                settings = new AppSettings(); // Usa valores por defecto si el JSON es inválido
            }
        } else {
            settings = new AppSettings();
        }
    }

    private static Path settingsPath() {
        return Path.of(System.getProperty("user.home"), ".conversorpdf", "settings.json");
    }

    private static Object createOptionalMapper() {
        try {
            Class<?> mapperClass = Class.forName("com.fasterxml.jackson.databind.ObjectMapper");
            Object mapper = mapperClass.getDeclaredConstructor().newInstance();

            Class<?> serializationFeatureClass =
                    Class.forName("com.fasterxml.jackson.databind.SerializationFeature");
            @SuppressWarnings({"rawtypes", "unchecked"})
            Object indentOutput = Enum.valueOf((Class<? extends Enum>) serializationFeatureClass,
                    "INDENT_OUTPUT");
            mapperClass.getMethod("enable", serializationFeatureClass).invoke(mapper, indentOutput);

            Class<?> deserializationFeatureClass =
                    Class.forName("com.fasterxml.jackson.databind.DeserializationFeature");
            @SuppressWarnings({"rawtypes", "unchecked"})
            Object failUnknownProps = Enum.valueOf((Class<? extends Enum>) deserializationFeatureClass,
                    "FAIL_ON_UNKNOWN_PROPERTIES");
            mapperClass.getMethod("disable", deserializationFeatureClass).invoke(mapper, failUnknownProps);

            return mapper;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void writeValue(Object mapper, Path path, AppSettings settings) throws IOException {
        try {
            mapper.getClass()
                    .getMethod("writeValue", java.io.File.class, Object.class)
                    .invoke(mapper, path.toFile(), settings);
        } catch (ReflectiveOperationException e) {
            throw new IOException("No se pudo guardar configuración", e);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T readValue(Object mapper, Path path, Class<T> type) throws IOException {
        try {
            Object value = mapper.getClass()
                    .getMethod("readValue", java.io.File.class, Class.class)
                    .invoke(mapper, path.toFile(), type);
            return (T) value;
        } catch (ReflectiveOperationException e) {
            throw new IOException("No se pudo cargar configuración", e);
        }
    }
}
