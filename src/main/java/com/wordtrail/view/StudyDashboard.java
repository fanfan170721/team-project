package com.wordtrail.view;

import com.wordtrail.adapter.StudyController;
import com.wordtrail.adapter.StudyViewModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;

final class StudyDashboard extends JPanel implements Refreshable {
    private final StudyController controller;
    private final UiTasks tasks;
    private final JButton start = Ui.button("home.start", "");
    private final JLabel action = Ui.heading("Start studying", 15);
    private final JLabel level = Ui.heading("", 29);
    private final JLabel mastered = Ui.muted("", 14);
    private final JLabel goal = Ui.label("", 14);
    private final JLabel session = Ui.muted("", 15);
    private final JProgressBar progress = new JProgressBar();

    StudyDashboard(StudyController controller, UiTasks tasks, Consumer<StudyPanel.Page> open,
                   Consumer<String> openTool, boolean hasBackup) {
        super(new BorderLayout());
        this.controller = controller;
        this.tasks = tasks;
        setBackground(Ui.BACKGROUND);
        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(21, 32, 16, 32));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(0, 0, 16, 0);
        body.add(Ui.heading("My study", 31), c);

        start.setLayout(new BorderLayout(16, 0));
        start.setBackground(new Color(248, 252, 254));
        start.setBorder(BorderFactory.createEmptyBorder(20, 25, 20, 22));
        start.addActionListener(event -> open.accept(StudyPanel.Page.ROUND));
        JPanel copy = column();
        copy.add(Ui.heading("20-word practice", 29));
        copy.add(Box.createVerticalStrut(7));
        copy.add(session);
        copy.add(Box.createVerticalStrut(15));
        action.setForeground(Color.WHITE);
        action.setOpaque(true);
        action.setBackground(Ui.ACCENT);
        action.setBorder(BorderFactory.createEmptyBorder(8, 13, 8, 13));
        copy.add(action);
        start.add(copy, BorderLayout.CENTER);
        start.add(new JLabel(Ui.icon("study-illustration", 175, 130)), BorderLayout.EAST);
        c.gridy = 1;
        c.gridwidth = 1;
        c.weightx = 0.70;
        c.fill = GridBagConstraints.BOTH;
        c.insets = new Insets(0, 0, 18, 14);
        body.add(start, c);

        JPanel profile = Ui.surface(new BorderLayout(0, 8), 17);
        JPanel metrics = column();
        level.setForeground(Ui.ACCENT);
        metrics.add(level);
        metrics.add(Box.createVerticalStrut(5));
        metrics.add(mastered);
        profile.add(metrics, BorderLayout.CENTER);
        profile.add(new JLabel(Ui.icon("assessment", 36, 36)), BorderLayout.EAST);
        JButton placement = Ui.button("home.placement", "Check my level");
        placement.addActionListener(event -> open.accept(StudyPanel.Page.PLACEMENT));
        profile.add(placement, BorderLayout.SOUTH);
        c.gridx = 1;
        c.weightx = 0.30;
        c.insets = new Insets(0, 0, 18, 0);
        body.add(profile, c);

        JPanel links = new JPanel(new GridLayout(2, 3, 14, 12));
        links.setOpaque(false);
        links.add(tile("mistakes", "Mistake notebook", "mistakes", () -> open.accept(StudyPanel.Page.MISTAKES)));
        links.add(tile("history", "Round history", "history", () -> open.accept(StudyPanel.Page.HISTORY)));
        links.add(tile("plan", "Review plan", "assessment", () -> openTool.accept("Review plan")));
        links.add(tile("words", "Word bank", "queue", () -> open.accept(StudyPanel.Page.WORDS)));
        links.add(tile("goal", "New-word goal", "goals", () -> open.accept(StudyPanel.Page.GOAL)));
        if (hasBackup) {
            links.add(tile("backup", "Backup & restore", "settings", () -> openTool.accept("Backup & restore")));
        } else {
            links.add(tile("vocabulary", "My vocabulary", "learning", () -> openTool.accept("Vocabulary")));
        }
        c.gridx = 0;
        c.gridy = 2;
        c.gridwidth = 2;
        c.insets = new Insets(0, 0, 0, 0);
        body.add(links, c);
        c.gridy = 3;
        c.weighty = 1;
        body.add(Box.createVerticalGlue(), c);
        add(body, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(16, 0));
        footer.setBackground(Ui.SURFACE);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.BORDER),
                BorderFactory.createEmptyBorder(8, 28, 8, 28)));
        JLabel label = Ui.heading("New-word goal", 14);
        label.setIcon(Ui.icon("goals", 30, 30));
        label.setIconTextGap(10);
        footer.add(label, BorderLayout.WEST);
        progress.setForeground(Ui.ACCENT);
        progress.setBackground(Ui.TINT);
        progress.setBorderPainted(false);
        progress.setPreferredSize(new Dimension(150, 7));
        progress.getAccessibleContext().setAccessibleName("New-word goal progress");
        JPanel meter = new JPanel(new GridBagLayout());
        meter.setOpaque(false);
        GridBagConstraints fill = new GridBagConstraints();
        fill.weightx = 1;
        fill.fill = GridBagConstraints.HORIZONTAL;
        meter.add(progress, fill);
        footer.add(meter, BorderLayout.CENTER);
        JPanel goalActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        goalActions.setOpaque(false);
        goalActions.add(goal);
        JButton edit = Ui.button("home.editGoal", "Edit goal");
        edit.addActionListener(event -> open.accept(StudyPanel.Page.GOAL));
        goalActions.add(edit);
        footer.add(goalActions, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
    }

    @Override public void refresh() {
        tasks.run("Loading your study", controller::show, this::render);
    }

    private void render(StudyViewModel data) {
        boolean active = data.round != null && !"COMPLETED".equals(data.round.phase)
                && !"SUPERSEDED".equals(data.round.phase);
        String label = active ? "Continue studying" : "Start studying";
        start.getAccessibleContext().setAccessibleName(label);
        action.setText(label + "   →");
        session.setText(active ? "Resume your saved round" : "Learn the words, then test yourself.");
        level.setText("Level " + data.level);
        mastered.setText(data.mastered == 1 ? "1 word mastered" : data.mastered + " words mastered");
        progress.setMaximum(data.goal);
        progress.setValue(data.goalProgress);
        goal.setText(data.goalProgress + " / " + data.goal);
    }

    private static JButton tile(String name, String label, String art, Runnable open) {
        JButton button = Ui.button("home." + name, label);
        button.setIcon(Ui.icon(art, 42, 42));
        button.setIconTextGap(15);
        button.setHorizontalAlignment(JButton.LEADING);
        button.setFont(button.getFont().deriveFont(15f));
        button.setPreferredSize(new Dimension(185, 76));
        button.addActionListener(event -> open.run());
        return button;
    }

    private static JPanel column() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }
}
