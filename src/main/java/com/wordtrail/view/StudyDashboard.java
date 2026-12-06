package com.wordtrail.view;

import com.wordtrail.adapter.StudyViewModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.util.Set;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;

final class StudyDashboard extends JPanel {
    private final JButton achievements = Ui.button("home.achievements", "Achievements");
    private final JButton start = Ui.button("home.start", "");
    private final JLabel action = Ui.heading("Start studying", 15);
    private final JLabel level = Ui.heading("", 29);
    private final JLabel mastered = Ui.muted("", 14);
    private final JLabel goal = Ui.label("", 14);
    private final JLabel session = Ui.muted("", 15);
    private final JProgressBar progress = new JProgressBar();

    private final GridLayout mainGrid = new GridLayout(0, 3, 12, 9);
    private final GridLayout toolGrid = new GridLayout(0, 4, 9, 7);
    private final JLabel illustration = new JLabel(Ui.icon("study-illustration", 155, 105));

    StudyDashboard(Consumer<StudyPanel.Page> open,
                   Consumer<String> openTool, Set<String> tools) {
        super(new BorderLayout());
        setBackground(Ui.BACKGROUND);
        JPanel body = new DashboardBody();
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(13, 23, 10, 23));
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
        start.setBorder(BorderFactory.createEmptyBorder(13, 18, 13, 16));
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
        start.add(illustration, BorderLayout.EAST);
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

        JPanel links = new JPanel(mainGrid);
        links.setOpaque(false);
        links.add(tile("mistakes", "Mistake notebook", "mistakes", () -> open.accept(StudyPanel.Page.MISTAKES)));
        links.add(tile("history", "Round history", "history", () -> open.accept(StudyPanel.Page.HISTORY)));
        links.add(tile("plan", "Review plan", "assessment", () -> openTool.accept("Review plan")));
        links.add(tile("words", "Word bank", "queue", () -> open.accept(StudyPanel.Page.WORDS)));
        decorateTile(achievements, "achievements", () -> open.accept(StudyPanel.Page.ACHIEVEMENTS));
        links.add(achievements);
        if (tools.contains("Backup & restore")) {
            links.add(tile("backup", "Backup & restore", "settings", () -> openTool.accept("Backup & restore")));
        } else {
            links.add(tile("vocabulary", "My vocabulary", "learning", () -> openTool.accept("Vocabulary")));
        }
        c.gridx = 0;
        c.gridy = 2;
        c.gridwidth = 2;
        c.insets = new Insets(0, 0, 0, 0);
        body.add(links, c);
        JPanel more = new JPanel(toolGrid);
        more.setOpaque(false);
        for (String tool : tools) {
            if (tool.equals("Study") || tool.equals("Review plan") || tool.equals("Backup & restore")
                    || (tool.equals("Vocabulary") && !tools.contains("Backup & restore"))) { continue; }
            boolean essay = tool.equals("Writing practice");
            String name = essay ? "home.write" : "home.tool." + tool;
            JButton button = Ui.button(name, essay ? "Write an essay" : tool);
            button.addActionListener(event -> openTool.accept(tool));
            more.add(button);
        }
        c.gridy = 3;
        c.insets = new Insets(11, 0, 6, 0);
        body.add(Ui.heading("Practice and tools", 17), c);
        c.gridy = 4;
        c.insets = new Insets(0, 0, 0, 0);
        body.add(more, c);
        c.gridy = 5;
        c.weighty = 1;
        body.add(Box.createVerticalGlue(), c);
        JScrollPane scroll = Ui.scroll(body);
        scroll.setName("home.scroll");
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getViewport().setBackground(Ui.BACKGROUND);
        add(scroll, BorderLayout.CENTER);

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
        JButton edit = Ui.button("home.goal", "Set level & goal");
        edit.addActionListener(event -> open.accept(StudyPanel.Page.GOAL));
        goalActions.add(edit);
        footer.add(goalActions, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
    }

    @Override public void doLayout() {
        boolean narrow = getWidth() < 760;
        int columns = narrow ? 2 : 3;
        if (mainGrid.getColumns() != columns) {
            mainGrid.setColumns(columns);
            toolGrid.setColumns(narrow ? 3 : 4);
            revalidate();
        }
        illustration.setVisible(!narrow);
        super.doLayout();
    }

    private static final class DashboardBody extends JPanel implements Scrollable {
        DashboardBody() { super(new GridBagLayout()); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport && getParent().getHeight() >= getPreferredSize().height;
        }
        @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return Math.max(24, visible.height - 24);
        }
    }

    void render(StudyViewModel data) {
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
        achievements.setText("Achievements  " + data.earnedBadges + "/" + data.badges.size());
    }

    private static JButton tile(String name, String label, String art, Runnable open) {
        JButton button = Ui.button("home." + name, label);
        decorateTile(button, art, open);
        return button;
    }

    private static void decorateTile(JButton button, String art, Runnable open) {
        button.setIcon(Ui.icon(art, 32, 32));
        button.setIconTextGap(10);
        button.setHorizontalAlignment(JButton.LEADING);
        button.setFont(button.getFont().deriveFont(15f));
        button.setPreferredSize(new Dimension(170, 55));
        button.addActionListener(event -> open.run());
    }

    private static JPanel column() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }
}
