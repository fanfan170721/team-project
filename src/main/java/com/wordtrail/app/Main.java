package com.wordtrail.app;

import com.wordtrail.view.AppPanel;
import com.wordtrail.data.ResilientDictionaryGateway;
import com.wordtrail.usecase.port.DictionaryGateway;
import java.awt.GraphicsEnvironment;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;

/** Launch with java -jar target/wordtrail.jar [--data-dir PATH]. */
public final class Main {
    private Main() { }

    public static void main(String[] args) {
        Path directory;
        if (args.length == 1 && "--help".equals(args[0])) {
            System.out.println("WordTrail: java -jar wordtrail.jar [--data-dir PATH]\n"
                    + "API diagnostic: java -jar wordtrail.jar --check-api WORD\n"
                    + "Default data folder: .wordtrail in the working directory.");
            return;
        }
        if (args.length == 2 && "--check-api".equals(args[0])) {
            try {
                DictionaryGateway.Entry entry = new ResilientDictionaryGateway().lookup(args[1]);
                System.out.println(entry.term + "\n" + entry.definition + "\nSource: " + entry.source);
            }
            catch (RuntimeException ex) { System.err.println(ex.getMessage()); System.exit(1); }
            return;
        }
        if (args.length == 0) { directory = Path.of(".wordtrail"); }
        else if (args.length == 2 && "--data-dir".equals(args[0])) { directory = Path.of(args[1]); }
        else { System.err.println("Usage: java -jar wordtrail.jar [--data-dir PATH]"); System.exit(2); return; }
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println("WordTrail requires a graphical desktop to display its Swing window.");
            System.exit(2); return;
        }
        final Application application;
        try { application = new Application(directory); }
        catch (RuntimeException ex) {
            reportStartupFailure(ex);
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try { application.close(); }
            catch (java.io.IOException ex) { Logger.getLogger(Main.class.getName()).log(Level.WARNING, "Could not close data lock", ex); }
        }, "wordtrail-shutdown"));
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
            catch (Exception ex) { Logger.getLogger(Main.class.getName()).log(Level.FINE, "Using default Swing look and feel", ex); }
            JFrame frame = new JFrame("WordTrail — Vocabulary Learning");
            frame.setIconImage(new javax.swing.ImageIcon(Main.class.getResource("/icons/learning.png")).getImage());
            AppPanel panel = new AppPanel(application.controller());
            frame.setContentPane(panel);
            frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            frame.addWindowListener(new WindowAdapter() {
                @Override public void windowClosing(WindowEvent event) {
                    if (panel.isBusy()) { return; }
                    frame.dispose();
                    try { application.close(); }
                    catch (java.io.IOException ex) { Logger.getLogger(Main.class.getName()).log(Level.WARNING, "Could not close data lock", ex); }
                }
            });
            frame.pack();
            java.awt.Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            frame.setMinimumSize(new java.awt.Dimension(Math.min(680, usable.width), Math.min(440, usable.height)));
            frame.setSize(Math.min(frame.getWidth(), usable.width), Math.min(frame.getHeight(), usable.height));
            frame.setLocationRelativeTo(null); frame.setVisible(true);
        });
    }

    static void reportStartupFailure(RuntimeException failure) {
        Logger logger = Logger.getLogger(Main.class.getName());
        logger.log(Level.SEVERE, "Startup failed", failure);
        SwingUtilities.invokeLater(() -> {
            try {
                JOptionPane.showMessageDialog(null, failure.getMessage(),
                        "WordTrail could not start", JOptionPane.ERROR_MESSAGE);
            } catch (RuntimeException displayFailure) {
                logger.log(Level.WARNING, "Could not display startup error", displayFailure);
            } finally {
                System.exit(1);
            }
        });
    }
}
