package com.wordtrail.view;

import com.wordtrail.adapter.PronunciationController;
import com.wordtrail.adapter.StudyController;
import com.wordtrail.adapter.StudyViewModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.KeyEvent;
import java.text.ParseException;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.View;

final class StudyPanel extends JPanel {
    enum Page {
        ROUND("Study"), PLACEMENT("Placement"), WORDS("Word bank"), MISTAKES("Mistake notebook"),
        HISTORY("Round history"), GOAL("Your level and goal"), ACHIEVEMENTS("Achievements");
        final String title;
        Page(String title) { this.title = title; }
    }

    private final StudyController controller;
    private final UiTasks tasks;
    private final Runnable home;
    private final JButton manual = Ui.button("onboarding.manual", "Skip test and choose my level");
    private final PronunciationController pronunciation;
    private final PronunciationControls audio;
    private final JLabel title = Ui.heading("Study", 29);
    private final JPanel content = new JPanel(new BorderLayout(12, 12));
    private WordBankPanel bank;
    private Page page;

    StudyPanel(StudyController controller, UiTasks tasks, PronunciationController pronunciation, Runnable home) {
        super(new BorderLayout(0, 12));
        this.controller = controller;
        this.tasks = tasks;
        this.home = home;
        this.pronunciation = pronunciation;
        audio = new PronunciationControls(pronunciation);
        setBackground(Ui.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(20, 30, 18, 30));
        content.setOpaque(false);
        title.setIcon(Ui.icon("learning", 36, 36));
        title.setIconTextGap(11);
        JPanel heading = new JPanel(new BorderLayout(12, 0));
        heading.setOpaque(false);
        heading.add(title, BorderLayout.WEST);
        manual.addActionListener(event -> open(Page.GOAL));
        manual.setVisible(false);
        heading.add(manual, BorderLayout.EAST);
        add(heading, BorderLayout.NORTH);
        add(content, BorderLayout.CENTER);
    }

    void open(Page destination) {
        page = destination;
        manual.setVisible(false);
        title.setText(page.title);
        audio.word("");
        content.removeAll();
        if (page == Page.WORDS) {
            if (bank == null) { bank = new WordBankPanel(controller, pronunciation); }
            content.add(bank);
        } else if (page == Page.ROUND) {
            run(controller::start);
        } else if (page == Page.PLACEMENT) {
            run(controller::assess);
        } else {
            run(controller::show);
        }
        revalidate();
        repaint();
    }

    private void run(Supplier<StudyViewModel> action) {
        tasks.run("Loading study", action, this::render);
    }

    private void render(StudyViewModel value) {
        content.removeAll();
        title.setText(page.title);
        tasks.message(value.feedback.isEmpty() ? "Ready" : value.feedback);
        manual.setVisible(value.onboarding && page == Page.PLACEMENT);
        if (manual.isVisible() && value.assessment != null) {
            manual.setText("COMPLETED".equals(value.assessment.phase) ? "Choose my own level" : "Skip test and choose my level");
        }
        if (page == Page.ACHIEVEMENTS) {
            badges(value);
        } else if (page == Page.HISTORY) {
            history(value);
        } else if (page == Page.GOAL) {
            goal(value);
        } else if (page == Page.MISTAKES) {
            JTextArea mistakes = Ui.display(value.mistakes);
            mistakes.setName("study.mistakes");
            content.add(Ui.scroll(mistakes));
        } else {
            boolean assessing = page == Page.PLACEMENT;
            StudyViewModel.RoundView round = assessing ? value.assessment : value.round;
            title.setText(round.title);
            audio.word(round.word);
            JLabel step = Ui.muted(round.heading, 14);
            step.setName("study.step");
            content.add(step, BorderLayout.NORTH);
            if (assessing && value.onboarding && "COMPLETED".equals(round.phase)) {
                title.setText("Your placement result");
                JPanel result = Ui.surface(new BorderLayout(0, 18), 24);
                result.add(Ui.display(round.result), BorderLayout.CENTER);
                JButton next = Ui.primaryButton("onboarding.next", "Choose my goal");
                next.addActionListener(event -> open(Page.GOAL));
                result.add(rightAligned(next), BorderLayout.SOUTH);
                content.add(result);
            } else if ("OVERVIEW".equals(round.phase)) { overview(round); }
            else if ("COMPLETED".equals(round.phase)) { completed(round, assessing); }
            else { question(round, assessing); }
        }
        revalidate();
        repaint();
    }

    private void history(StudyViewModel value) {
        DefaultTableModel rows = new DefaultTableModel(
                new String[]{"Completed", "Mode", "Status", "Level", "First correct", "New words"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        value.history.forEach(item -> rows.addRow(item.cells));
        JTable table = new JTable(rows);
        table.setName("study.history");
        Ui.styleTable(table);
        JScrollPane scroll = Ui.scroll(table);
        scroll.setColumnHeaderView(table.getTableHeader());
        content.add(scroll);
        JButton replay = Ui.button("study.replay", "Replay selected round");
        replay.addActionListener(event -> {
            int index = table.getSelectedRow();
            if (index < 0 || !value.history.get(index).completed) {
                tasks.message("Select a completed round to replay.");
                return;
            }
            tasks.run("Opening replay", () -> controller.replay(value.history.get(index).id), restored -> {
                page = Page.ROUND;
                render(restored);
            });
        });
        content.add(Ui.row(replay), BorderLayout.SOUTH);
    }

    private void badges(StudyViewModel value) {
        DefaultTableModel rows = new DefaultTableModel(
                new String[]{"Achievement", "Status", "Progress", "Date earned (UTC)"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        value.badges.forEach(rows::addRow);
        JTable table = new JTable(rows);
        table.setName("study.badges");
        Ui.styleTable(table);
        JScrollPane scroll = Ui.scroll(table);
        scroll.setColumnHeaderView(table.getTableHeader());
        content.add(Ui.muted(value.earnedBadges + " of " + value.badges.size()
                + " earned. Each completed new round counts 20 practice words.", 14), BorderLayout.NORTH);
        content.add(scroll, BorderLayout.CENTER);
    }

    private void goal(StudyViewModel value) {
        boolean recommended = value.onboarding && value.assessment != null && "COMPLETED".equals(value.assessment.phase);
        int firstLevel = recommended ? value.assessment.level : value.level;
        JSpinner level = new JSpinner(new SpinnerNumberModel(firstLevel, 1, 15, 1));
        level.setName("study.level");
        level.getAccessibleContext().setAccessibleName("Starting vocabulary level");
        JSpinner target = new JSpinner(new SpinnerNumberModel(value.goal, 1, 1000000, 10));
        target.setName("study.goal");
        target.getAccessibleContext().setAccessibleName("New-word goal");
        javax.swing.JCheckBox replace = new javax.swing.JCheckBox("Replace my unfinished round with 20 words at the new level");
        replace.setName("study.replace");
        replace.setOpaque(false);
        boolean active = value.round != null && !"COMPLETED".equals(value.round.phase);
        replace.setVisible(false);
        level.addChangeListener(event -> {
            replace.setSelected(false);
            replace.setVisible(active && !level.getValue().equals(value.level));
            revalidate();
        });
        JButton save = Ui.primaryButton("study.goal.save", value.onboarding ? "Finish setup" : "Save preferences");
        save.addActionListener(event -> {
            try {
                level.commitEdit();
                target.commitEdit();
                int selectedLevel = (Integer) level.getValue();
                int selectedGoal = (Integer) target.getValue();
                boolean confirmed = replace.isSelected();
                tasks.run("Saving study preferences", () -> controller.configure(selectedLevel, selectedGoal, confirmed),
                        saved -> home.run());
            } catch (ParseException invalid) {
                tasks.message("Enter a whole-number level and goal.");
            }
        });
        JPanel card = Ui.surface(new BorderLayout(0, 12), 24);
        card.add(Ui.label(recommended ? "Your placement suggests Level " + firstLevel + ". You can adjust it here."
                : "Choose your starting level and how many new words you want to learn.", 16), BorderLayout.NORTH);
        JPanel fields = new JPanel(new java.awt.GridBagLayout());
        fields.setOpaque(false);
        Ui.formRow(fields, 0, "Level (1–15)", level);
        Ui.formRow(fields, 1, "New words to learn", target);
        JPanel settings = new JPanel(new BorderLayout(0, 12));
        settings.setOpaque(false);
        settings.add(fields, BorderLayout.NORTH);
        JTextArea guide = Ui.display("Choose the reading you can usually follow. These are approximate examples for this word bank."
                + "\n\nLevels 1–3   Everyday English: family, places and routines (family, week)."
                + "\nLevels 4–7   Everyday articles and school texts (explore, democracy)."
                + "\nLevels 8–10   English-language middle-school reading: science and social studies (calculation, immigration)."
                + "\nLevels 11–13   High-school reading: analysis and subject vocabulary (genre, specification)."
                + "\nLevels 14–15   Advanced reading: academic and specialist writing (advocacy, niche).");
        guide.setName("study.levelGuide");
        guide.setFont(guide.getFont().deriveFont(14f));
        guide.getAccessibleContext().setAccessibleName("Reading examples for all 15 levels");
        settings.add(guide, BorderLayout.CENTER);
        card.add(settings, BorderLayout.CENTER);
        JPanel actions = new JPanel(new BorderLayout(0, 6));
        actions.setOpaque(false);
        actions.add(replace, BorderLayout.NORTH);
        actions.add(rightAligned(save), BorderLayout.SOUTH);
        JScrollPane optionsScroll = Ui.scroll(card);
        optionsScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        content.add(optionsScroll, BorderLayout.CENTER);
        content.add(actions, BorderLayout.SOUTH);
    }

    private void overview(StudyViewModel.RoundView round) {
        DefaultTableModel rows = new DefaultTableModel(new String[]{"Word", "Definition", "Level", "Known"}, 0) {
            @Override public Class<?> getColumnClass(int column) { return column == 3 ? Boolean.class : String.class; }
            @Override public boolean isCellEditable(int row, int column) { return column == 3; }
            @Override public void setValueAt(Object value, int row, int column) {
                run(() -> controller.known(round.token, row, Boolean.TRUE.equals(value)));
            }
        };
        round.overview.forEach(rows::addRow);
        JTable table = new JTable(rows);
        table.setName("study.overview");
        Ui.styleTable(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(140);
        table.getColumnModel().getColumn(1).setPreferredWidth(510);
        table.getColumnModel().getColumn(2).setMaxWidth(75);
        table.getColumnModel().getColumn(3).setMaxWidth(120);
        javax.swing.JScrollPane overviewScroll = Ui.scroll(table);
        overviewScroll.setColumnHeaderView(table.getTableHeader());
        content.add(overviewScroll, BorderLayout.CENTER);
        JButton begin = Ui.primaryButton("study.advance", "Learn these words");
        begin.addActionListener(event -> run(() -> controller.advance(round.token)));
        content.add(rightAligned(begin), BorderLayout.SOUTH);
    }

    private void question(StudyViewModel.RoundView round, boolean assessing) {
        JPanel card = Ui.surface(new BorderLayout(10, 15), 24);
        JPanel word = new JPanel(new BorderLayout(0, 6));
        word.setOpaque(false);
        JLabel term = Ui.heading(round.word, 42);
        term.setName("study.word");
        term.setHorizontalAlignment(SwingConstants.CENTER);
        term.setToolTipText(round.word);
        word.add(term, BorderLayout.NORTH);
        JPanel audioRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 0));
        audioRow.setOpaque(false);
        audioRow.add(audio);
        word.add(audioRow, BorderLayout.SOUTH);
        card.add(word, BorderLayout.NORTH);
        if ("TEST".equals(round.phase)) {
            JPanel answers = new AnswerList();
            answers.setOpaque(false);
            for (int index = 0; index < round.options.size(); index++) {
                int answer = index;
                String meaning = round.options.get(index);
                JButton choice = Ui.button("study.choice" + index, "");
                choice.putClientProperty("html.disable", false);
                String number = Integer.toString(index + 1);
                String escaped = meaning.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
                choice.setText("<html><b>" + number + ".</b>&nbsp;&nbsp; " + escaped + "</html>");
                choice.getAccessibleContext().setAccessibleName(number + ". " + meaning);
                choice.setToolTipText("Answer " + number + ". " + meaning);
                choice.setHorizontalAlignment(SwingConstants.LEADING);
                choice.setVerticalAlignment(SwingConstants.TOP);
                choice.setBorder(BorderFactory.createEmptyBorder(8, 15, 8, 15));
                choice.setFont(choice.getFont().deriveFont(Font.PLAIN, 16f));
                choice.addActionListener(event -> run(() -> controller.answer(round.token, answer, assessing)));
                bindAnswer(card, index + 1, choice);
                answers.add(choice);
            }
            JScrollPane scroll = Ui.scroll(answers);
            scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            card.add(scroll, BorderLayout.CENTER);
            JButton unknown = Ui.button("study.unknown", "I don't know");
            unknown.addActionListener(event -> run(() -> controller.answer(round.token, 4, assessing)));
            bindAnswer(card, 0, unknown);
            JPanel bottom = new JPanel(new BorderLayout(0, 5));
            bottom.setOpaque(false);
            bottom.add(unknown, BorderLayout.CENTER);
            bottom.add(Ui.muted("1–4 to answer   ·   0 for I don't know", 12), BorderLayout.SOUTH);
            card.add(bottom, BorderLayout.SOUTH);
        } else {
            JTextArea meaning = Ui.display(round.definition);
            meaning.setName("study.meaning");
            meaning.setFont(meaning.getFont().deriveFont(21f));
            card.add(Ui.scroll(meaning), BorderLayout.CENTER);
            JButton next = Ui.primaryButton("study.advance", round.position == round.total ? "Start quiz" : "Next word");
            next.addActionListener(event -> run(() -> controller.advance(round.token)));
            JProgressBar meter = new JProgressBar(0, round.total);
            meter.setName("study.progress");
            meter.setValue(round.position);
            meter.setForeground(Ui.ACCENT);
            meter.setPreferredSize(new Dimension(150, 7));
            meter.getAccessibleContext().setAccessibleName("Words reviewed this pass");
            JPanel below = new JPanel(new BorderLayout(0, 10));
            below.setOpaque(false);
            below.add(meter, BorderLayout.NORTH);
            below.add(rightAligned(next), BorderLayout.SOUTH);
            card.add(below, BorderLayout.SOUTH);
        }
        content.add(card, BorderLayout.CENTER);
    }

    private static JPanel rightAligned(JButton button) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        row.setOpaque(false);
        row.add(button);
        return row;
    }

    private static void bindAnswer(JPanel card, int digit, JButton button) {
        java.awt.event.ActionListener select = event -> {
            if (button.isEnabled()) { button.doClick(0); }
        };
        card.registerKeyboardAction(select, KeyStroke.getKeyStroke(KeyEvent.VK_0 + digit, 0, true),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        card.registerKeyboardAction(select, KeyStroke.getKeyStroke(KeyEvent.VK_NUMPAD0 + digit, 0, true),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    /** Keeps wrapped options readable when the window is narrow or a personal definition is long. */
    private static final class AnswerList extends JPanel {
        private static final int GAP = 8;
        AnswerList() { super(null); }

        private int neededHeight(JButton answer, int width) {
            View text = (View) answer.getClientProperty(BasicHTML.propertyKey);
            Insets padding = answer.getInsets();
            text.setSize(Math.max(1, width - padding.left - padding.right - 4), 0);
            return Math.max(40, (int) Math.ceil(text.getPreferredSpan(View.Y_AXIS))
                    + padding.top + padding.bottom + 2);
        }

        private int contentHeight(int width) {
            int height = Math.max(0, getComponentCount() - 1) * GAP;
            for (Component component : getComponents()) {
                height += neededHeight((JButton) component, width);
            }
            return height;
        }

        @Override public Dimension getPreferredSize() {
            int width = getParent() == null ? 500 : Math.max(100, getParent().getWidth());
            return new Dimension(1, contentHeight(width));
        }

        @Override public void doLayout() {
            int width = getWidth();
            int extra = Math.max(0, getHeight() - contentHeight(width)) / Math.max(1, getComponentCount());
            int y = 0;
            for (Component component : getComponents()) {
                int height = neededHeight((JButton) component, width) + extra;
                component.setBounds(0, y, width, height);
                y += height + GAP;
            }
        }
    }

    private void completed(StudyViewModel.RoundView round, boolean assessing) {
        JTextArea result = Ui.display(round.result);
        result.setFont(result.getFont().deriveFont(19f));
        content.add(Ui.scroll(result));
        if (assessing) {
            JPanel actions = new JPanel(new BorderLayout(0, 6));
            actions.setOpaque(false);
            actions.add(Ui.label("Applying this level replaces your unfinished round and keeps completed progress.", 14),
                    BorderLayout.NORTH);
            JButton adopt = Ui.primaryButton("study.adopt", "Apply level and start fresh 20 words");
            adopt.setEnabled(!round.adopted);
            adopt.addActionListener(event -> tasks.run("Applying placement", () -> controller.adopt(round.token), value -> {
                page = Page.ROUND;
                render(value);
            }));
            actions.add(adopt, BorderLayout.SOUTH);
            content.add(actions, BorderLayout.SOUTH);
        } else {
            JButton another = Ui.primaryButton("study.nextRound", "Start another round");
            another.addActionListener(event -> open(Page.ROUND));
            content.add(another, BorderLayout.SOUTH);
        }
    }
}
