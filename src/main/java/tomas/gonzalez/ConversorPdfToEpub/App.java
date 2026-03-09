package tomas.gonzalez.ConversorPdfToEpub;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.AppSettings;
import tomas.gonzalez.ConversorPdfToEpub.ui.AppSettingsManager;
import tomas.gonzalez.ConversorPdfToEpub.ui.MainFrame;

import javax.swing.*;
import java.awt.*;

public class App {

    public static void main(String[] args) {
        AppSettings settings = AppSettingsManager.getInstance().getSettings();

        // Aplicar tamaño de fuente y estilo antes de inicializar el LaF
        int fontStyle = settings.isBoldText() ? Font.BOLD : Font.PLAIN;
        UIManager.put("defaultFont", new Font("Dialog", fontStyle, (int) settings.getUiFontSize()));

        // Inicializar look and feel según el tema guardado
        try {
            if ("light".equals(settings.getUiTheme())) {
                FlatLightLaf.setup();
            } else {
                FlatDarkLaf.setup();
            }
        } catch (Exception e) {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }
        }

        // Opciones de accesibilidad estáticas (se aplican antes de crear ventanas)
        if (settings.isHighContrastMode()) {
            applyHighContrast("dark".equals(settings.getUiTheme()));
        }
        if (settings.isIncreasedLineSpacing()) {
            UIManager.put("Tree.rowHeight", 28);
            UIManager.put("Table.rowHeight", 28);
            UIManager.put("List.rowHeight", 28);
        }
        if (settings.isReduceAnimations()) {
            UIManager.put("Button.arc", 0);
            UIManager.put("Component.arc", 0);
        }

        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame();
            frame.setVisible(true);
        });
    }

    public static void applyHighContrast(boolean darkTheme) {
        if (darkTheme) {
            UIManager.put("Panel.background",         Color.BLACK);
            UIManager.put("Label.foreground",         Color.WHITE);
            UIManager.put("TextField.background",     new Color(20, 20, 20));
            UIManager.put("TextArea.background",      new Color(20, 20, 20));
            UIManager.put("List.background",          Color.BLACK);
            UIManager.put("Tree.background",          Color.BLACK);
        } else {
            UIManager.put("Panel.background",         Color.WHITE);
            UIManager.put("Label.foreground",         Color.BLACK);
            UIManager.put("TextField.background",     Color.WHITE);
            UIManager.put("TextArea.background",      Color.WHITE);
            UIManager.put("List.background",          Color.WHITE);
            UIManager.put("Tree.background",          Color.WHITE);
        }
    }
}
