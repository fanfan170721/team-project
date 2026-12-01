package com.wordtrail.view;

import com.wordtrail.adapter.AppController;
import com.wordtrail.adapter.ViewModels;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

final class HomePanel extends JPanel {
    private static final String TOOLS = "All tools";
    private final AppController controller;
    private final UiTasks tasks;
    private boolean onboarding;
    private final JPanel body = new JPanel(new BorderLayout());
    private final Map<String, JPanel> tools = new LinkedHashMap<>();
    private final JComboBox<String> choices = new JComboBox<>();
    private final JButton home = Ui.button("nav.home", "Home");
    private final JPanel accountTools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
    private final EssayPanel writing;
    private final JButton write = Ui.button("home.write", "Write an essay");
    private final StudyPanel study;
    private final StudyDashboard dashboard;

    HomePanel(AppController controller, UiTasks tasks, ViewModels.Account account, Runnable onLogout) {
        this(controller, tasks, account, onLogout, new SwingExportDestinationChooser());
    }

    HomePanel(AppController controller, UiTasks tasks, ViewModels.Account account, Runnable onLogout,
              ExportDestinationChooser exportChooser) {
        super(new BorderLayout());
        this.controller = controller;
        this.tasks = tasks;
        writing = controller.essay() == null ? null : new EssayPanel(controller.essay(), tasks);
        Runnable signedOut = () -> {
            if (writing != null) { writing.clear(); }
            onLogout.run();
        };
        study = controller.study() == null ? null : new StudyPanel(controller.study(), tasks, controller.audio(), this::showHome);
        dashboard = study == null ? null : new StudyDashboard(this::openStudy,
                choices::setSelectedItem, controller.backup() != null);
        tools.put("Vocabulary", new LibraryPanel(controller, tasks, false));
        tools.put("Flashcards", new FlashcardPanel(controller, tasks));
        tools.put("Quiz", new QuizPanel(controller, tasks));
        tools.put("Review later", new LibraryPanel(controller, tasks, true));
        tools.put("Progress", new ProgressPanel(controller, tasks));
        if (account.admin) { tools.put("Admin", new AdminPanel(controller, tasks)); }
        tools.put("Export results", new ExportResultsPanel(controller, tasks, exportChooser));
        tools.put("Review plan", new ReviewPlanPanel(controller, tasks));
        if (study != null) { tools.put("Study", study); }
        if (controller.backup() != null) {
            tools.put("Backup & restore", new BackupPanel(controller.backup(), tasks, () -> {
                stopAudio();
                signedOut.run();
            }));
        }

        if (writing != null) { tools.put("Writing practice", writing); }
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setBackground(Ui.SURFACE);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.BORDER),
                BorderFactory.createEmptyBorder(10, 20, 10, 20)));
        JLabel brand = Ui.heading("WordTrail", 24);
        brand.setForeground(Ui.ACCENT);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        left.add(home);
        brand.setIcon(Ui.icon("learning", 32, 32));
        brand.setIconTextGap(8);
        left.add(brand);
        home.addActionListener(event -> showHome());
        header.add(left, BorderLayout.WEST);

        choices.setName("home.tools");
        Ui.styleCombo(choices);
        choices.getAccessibleContext().setAccessibleName("All tools");
        choices.addItem(TOOLS);
        tools.keySet().forEach(choices::addItem);
        choices.addActionListener(event -> {
            String selected = (String) choices.getSelectedItem();
            if (TOOLS.equals(selected)) { return; }
            if ("Study".equals(selected)) {
                openStudy(StudyPanel.Page.ROUND);
            } else {
                JPanel page = tools.get(selected);
                display(page);
                ((Refreshable) page).refresh();
            }
        });
        JButton logout = Ui.button("account.logout", "Log out");
        logout.addActionListener(event -> tasks.run("Logging out", () -> {
            controller.logout();
            return true;
        }, ignored -> signedOut.run()));
        accountTools.setOpaque(false);
        write.addActionListener(event -> choices.setSelectedItem("Writing practice"));
        accountTools.add(write);
        accountTools.add(choices);
        accountTools.add(Ui.muted(account.username, 13));
        accountTools.add(logout);
        header.add(accountTools, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
    }

    void showHome() {
        if (dashboard == null) {
            choices.setSelectedItem("Vocabulary");
            return;
        }
        choices.setSelectedItem(TOOLS);
        tasks.run("Opening study profile", controller.study()::show, profile -> {
            onboarding = profile.onboarding;
            if (onboarding) {
                openStudy(StudyPanel.Page.PLACEMENT);
            } else {
                display(dashboard);
                dashboard.render(profile);
            }
        });
    }

    private void openStudy(StudyPanel.Page destination) {
        choices.setSelectedItem(TOOLS);
        display(study);
        study.open(destination);
    }

    private void display(JPanel screen) {
        stopAudio();
        body.removeAll();
        body.add(screen, BorderLayout.CENTER);
        home.setVisible(dashboard != null && screen != dashboard && !onboarding);
        choices.setVisible(!onboarding);
        write.setVisible(screen == dashboard && writing != null);
        accountTools.setVisible(screen != study || onboarding);
        body.revalidate();
        body.repaint();
    }

    private void stopAudio() {
        if (controller.audio() != null) { controller.audio().stop(); }
    }
}
