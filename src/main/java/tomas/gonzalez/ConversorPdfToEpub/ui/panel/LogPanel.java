package tomas.gonzalez.ConversorPdfToEpub.ui.panel;

import javax.swing.*;
import java.awt.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Panel inferior con consola de logs del proceso de conversión.
 */
public class LogPanel extends JPanel {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final JTextArea area;

    public LogPanel() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createTitledBorder("Consola de proceso"));

        area = new JTextArea();
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        area.setRows(7);

        JScrollPane scroll = new JScrollPane(area);
        add(scroll, BorderLayout.CENTER);

        JButton clearBtn = new JButton("Limpiar");
        clearBtn.addActionListener(e -> area.setText(""));
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 2));
        bar.add(clearBtn);
        add(bar, BorderLayout.SOUTH);
    }

    /** Agrega una línea al log (thread-safe). */
    public void log(String message) {
        String line = "[" + LocalTime.now().format(TIME) + "] " + message + "\n";
        SwingUtilities.invokeLater(() -> {
            area.append(line);
            area.setCaretPosition(area.getDocument().getLength());
        });
    }
}
