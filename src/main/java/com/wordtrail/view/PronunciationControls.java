package com.wordtrail.view;

import com.wordtrail.adapter.PronunciationController;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.Objects;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

final class PronunciationControls extends JPanel {
    private final PronunciationController controller;
    private final JButton play = Ui.button("audio.play", "Listen");
    private final JButton stop = Ui.button("audio.stop", "Stop");
    private final JComboBox<String> accent = new JComboBox<>(new String[]{"en-US", "en-GB"});
    private final JTextArea status = Ui.display("");
    private final JScrollPane details = Ui.scroll(status);
    private String word = "";

    PronunciationControls(PronunciationController controller) {
        super(new BorderLayout(6, 0));
        this.controller = controller;
        setOpaque(false);
        accent.setName("audio.accent");
        Ui.styleCombo(accent);
        accent.setPreferredSize(new Dimension(79, 25));
        play.setBorder(javax.swing.BorderFactory.createEmptyBorder(3, 10, 3, 10));
        stop.setBorder(javax.swing.BorderFactory.createEmptyBorder(3, 10, 3, 10));
        accent.getAccessibleContext().setAccessibleName("Preferred recording accent");
        status.setName("audio.status");
        status.getAccessibleContext().setAccessibleName("Recording and attribution");
        status.setFont(status.getFont().deriveFont(12f));
        status.setRows(2);
        details.setPreferredSize(new Dimension(195, 38));
        details.setVisible(false);
        stop.setVisible(false);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        buttons.setOpaque(false);
        buttons.add(play);
        buttons.add(accent);
        buttons.add(stop);
        add(buttons, BorderLayout.WEST);
        add(details, BorderLayout.CENTER);
        play.setEnabled(false);
        play.addActionListener(event -> {
            stop.setVisible(true);
            details.setVisible(true);
            revalidate();
            controller.speak(word, (String) accent.getSelectedItem(), message -> {
                status.setText(message);
                status.setToolTipText(message);
                status.setCaretPosition(0);
            });
        });
        stop.addActionListener(event -> {
            controller.stop();
            stop.setVisible(false);
            status.setText("Audio stopped.");
            revalidate();
        });
    }

    void word(String next) {
        next = next == null ? "" : next;
        if (!Objects.equals(word, next)) {
            if (controller != null) { controller.stop(); }
            details.setVisible(false);
            stop.setVisible(false);
            status.setText("");
            revalidate();
        }
        word = next;
        play.setEnabled(controller != null && !word.isBlank());
    }

    @Override public void removeNotify() {
        if (controller != null) { controller.stop(); }
        super.removeNotify();
    }
}
