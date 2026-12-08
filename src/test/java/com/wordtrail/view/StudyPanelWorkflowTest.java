package com.wordtrail.view;

import com.wordtrail.adapter.StudyViewModel;
import com.wordtrail.app.Application;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import javax.imageio.ImageIO;
import javax.swing.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(90)
class StudyPanelWorkflowTest {
    @TempDir Path directory;
    private Application app;
    private AppPanel panel;
    private final LookAndFeel previousLookAndFeel = UIManager.getLookAndFeel();

    @AfterEach void close() throws Exception {
        if (app != null) { app.close(); }
        edt(() -> { UIManager.setLookAndFeel(previousLookAndFeel); return null; });
    }

    private void open(int width, int height, boolean setup) throws Exception {
        app = new Application(directory, term -> { throw new AssertionError("No network in UI tests."); },
                Clock.systemUTC());
        if (setup) { app.controller().setup("allen", "password123".toCharArray()); app.controller().logout(); }
        panel = edt(() -> {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            AppPanel root = new AppPanel(app.controller());
            root.setSize(width, height);
            return root;
        });
        edt(() -> {
            ((JTextField) find("auth.username")).setText("allen");
            ((JPasswordField) find("auth.password")).setText("password123");
            return null;
        });
        click("auth.submit");
        if (setup) {
            assertVisible("study.choice0", "onboarding.manual");
            click("onboarding.manual");
            click("study.goal.save");
        }
        assertVisible("home.start", "home.words", "home.placement", "home.goal");
    }

    @ParameterizedTest
    @CsvSource({"934,660", "1080,780"})
    void fullRoundUnknownRetryReopenAndIntegrationRemainUsable(int width, int height) throws Exception {
        open(width, height, true);
        assertNull(app.controller().study().show().round);
        assertEquals("Start studying", edt(() -> ((JButton) find("home.start")).getAccessibleContext().getAccessibleName()));
        snapshot("study-home-" + width);
        click("home.words");
        edt(() -> {
            JTable words = (JTable) find("bank.table");
            assertEquals(7500, words.getRowCount());
            ((JTextField) find("bank.search")).setText("glimmerphonic");
            assertEquals(0, words.getRowCount());
            assertTrue(((JTextArea) find("bank.meaning")).getText().contains("Listen to your spelling: glimmerphonic"));
            ((JTextField) find("bank.search")).setText("homeomorphism");
            assertEquals(1, words.getRowCount());
            words.setRowSelectionInterval(0, 0);
            JTextArea detail = (JTextArea) find("bank.meaning");
            assertTrue(detail.getText().contains("Source:"));
            ((JTextField) find("bank.search")).setText("commute");
            for (int row = 0; row < words.getRowCount(); row++) {
                if ("commute".equals(words.getValueAt(row, 0))) {
                    words.setRowSelectionInterval(row, row);
                    break;
                }
            }
            assertTrue(detail.getText().contains("place of work and home"));
            assertTrue(detail.getText().contains("Princeton WordNet 3.0 (verb 02061846)"));
            return null;
        });
        snapshot("english-word-bank-" + width);
        click("nav.home");
        click("home.start");
        assertEquals(20, edt(() -> ((JTable) find("study.overview")).getRowCount()));
        edt(() -> { ((JTable) find("study.overview")).setValueAt(true, 0, 3); return null; });
        idle();
        snapshot("guided-overview-" + width);
        click("study.advance");
        readable("study.meaning");
        snapshot("guided-learning-" + width);
        while (edt(() -> find("study.advance")) != null) { click("study.advance"); }
        assertVisible("study.unknown");
        StudyViewModel.RoundView first = app.controller().study().show().round;
        for (int index = 0; index < first.options.size(); index++) {
            int option = index;
            edt(() -> {
                JButton answer = (JButton) find("study.choice" + option);
                assertTrue(answer.getAccessibleContext().getAccessibleName().endsWith(first.options.get(option)));
                assertTrue(answer.getWidth() > 300);
                javax.swing.text.View text = (javax.swing.text.View) answer.getClientProperty("html");
                assertTrue(answer.getHeight() >= Math.ceil(text.getPreferredSpan(javax.swing.text.View.Y_AXIS))
                        + answer.getInsets().top + answer.getInsets().bottom, "All lines fit the answer button");
                answer.scrollRectToVisible(answer.getVisibleRect().isEmpty()
                        ? new Rectangle(0, 0, answer.getWidth(), answer.getHeight())
                        : new Rectangle(0, 0, answer.getWidth(), Math.min(answer.getHeight(), 38)));
                assertTrue(answer.getVisibleRect().height >= 32, "Answer can be reached with the scroll bar");
                return null;
            });
        }
        assertNull(edt(() -> find("study.goal.save")));
        snapshot("guided-test-" + width);
        if (width == 934) { shortcut(0); } else { click("study.unknown"); }
        String token = app.controller().study().show().round.token;
        assertNotEquals(first.token, token);
        app.close();
        app = null;
        open(width, height, false);
        assertEquals("Continue studying", edt(() -> ((JButton) find("home.start")).getAccessibleContext().getAccessibleName()));
        click("home.start");
        assertEquals(token, app.controller().study().show().round.token);
        StudyViewModel.RoundView resumed = app.controller().study().show().round;
        shortcut(resumed.options.indexOf(resumed.definition) + 1);
        assertNotEquals(token, app.controller().study().show().round.token);
        while (edt(() -> find("study.choice0")) != null) { correct(); }
        assertEquals("REVIEW", app.controller().study().show().round.phase);
        click("study.advance");
        correct();
        StudyViewModel done = app.controller().study().show();
        assertEquals("COMPLETED", done.round.phase);
        assertTrue(done.summary.contains("Mastered: 20"));
        assertTrue(done.summary.contains("Net-new learned: 19"));
        assertTrue(done.mistakes.contains("Unknown: 1"));
        assertTrue(done.mistakes.contains("Retests: 1"));
        assertEquals(1, app.controller().dashboard().quizRows.size());
        assertEquals(7504, app.controller().browse(null, "").words.size());
        Path csv = directory.resolve("guided.csv");
        assertTrue(app.controller().exportResults(csv.toString()).success);
        assertTrue(Files.readString(csv).contains("Guided study L1"));
        snapshot("guided-complete-" + width);
        click("nav.home");
        click("home.mistakes");
        assertTrue(edt(() -> ((JTextArea) find("study.mistakes")).getText()).contains("Unknown: 1"));
        click("nav.home");
        click("home.history");
        assertTrue(edt(() -> ((JTable) find("study.history")).getRowCount()) >= 1);
        click("nav.home");
        click("home.goal");
        edt(() -> { ((JSpinner) find("study.goal")).setValue(53); return null; });
        click("study.goal.save");
        assertEquals(53, app.controller().study().show().goal);
        click("home.achievements");
        assertEquals(7, edt(() -> ((JTable) find("study.badges")).getRowCount()));
        click("nav.home");
        click("home.start");
        String original = app.controller().study().show().round.token;
        click("nav.home");
        click("home.placement");
        for (int index = 0; index < 20; index++) { click("study.unknown"); }
        assertVisible("study.adopt");
        click("study.adopt");
        assertEquals(20, edt(() -> ((JTable) find("study.overview")).getRowCount()));
        assertNotEquals(original, app.controller().study().show().round.token);
        assertTrue(app.controller().study().show().summary.contains("Mastered: 20"));
        snapshot("guided-reassessed-" + width);
    }

    @org.junit.jupiter.api.Test void registrationResumesPlacementAndOffersAnAdjustableGoal() throws Exception {
        app = new Application(directory, term -> { throw new AssertionError("No network."); }, Clock.systemUTC());
        panel = edt(() -> { AppPanel root = new AppPanel(app.controller()); root.setSize(934, 660); return root; });
        edt(() -> {
            ((JTextField) find("auth.username")).setText("fresh");
            ((JPasswordField) find("auth.password")).setText("password123");
            ((JPasswordField) find("auth.confirm")).setText("password123");
            return null;
        });
        click("auth.submit");
        assertVisible("onboarding.manual", "study.unknown");
        assertTrue(edt(() -> ((JLabel) find("study.step")).getText()).contains("1 / 20 · Level 8"));
        snapshot("adaptive-placement-934");
        click("study.unknown");
        assertTrue(edt(() -> ((JLabel) find("study.step")).getText()).contains("2 / 20 · Level 7"));
        String question = app.controller().study().show().assessment.token;
        click("account.logout");
        edt(() -> {
            ((JTextField) find("auth.username")).setText("fresh");
            ((JPasswordField) find("auth.password")).setText("password123");
            return null;
        });
        click("auth.submit");
        assertEquals(question, app.controller().study().show().assessment.token);
        for (int i = 1; i < 20; i++) { click("study.unknown"); }
        click("onboarding.next");
        assertTrue(edt(() -> ((JTextArea) find("study.levelGuide")).getText()).contains("Levels 8–10"));
        snapshot("level-guide-934");
        edt(() -> {
            ((JSpinner) find("study.level")).setValue(7);
            ((JSpinner) find("study.goal")).setValue(250);
            return null;
        });
        click("study.goal.save");
        assertVisible("home.start", "home.achievements");
        StudyViewModel profile = app.controller().study().show();
        assertEquals(7, profile.level);
        assertEquals(250, profile.goal);
        assertFalse(profile.onboarding);
        assertEquals(0, profile.earnedBadges);
        click("home.start");
        assertEquals(1, app.controller().study().show().earnedBadges);
    }

    @org.junit.jupiter.api.Test void regularLearnerCanSkipTheFirstQuestionAndSelectAnInformedLevel() throws Exception {
        app = new Application(directory);
        app.controller().setup("owner", "password123".toCharArray());
        app.controller().logout();
        panel = edt(() -> { AppPanel root = new AppPanel(app.controller()); root.setSize(934, 660); return root; });
        click("auth.mode");
        edt(() -> {
            ((JTextField) find("auth.username")).setText("learner");
            ((JPasswordField) find("auth.password")).setText("password123");
            ((JPasswordField) find("auth.confirm")).setText("password123");
            return null;
        });
        click("auth.submit");
        assertVisible("onboarding.manual", "study.choice0");
        assertEquals(8, app.controller().study().show().assessment.level);
        assertEquals(1, app.controller().study().show().assessment.position);
        click("onboarding.manual");
        edt(() -> {
            String guide = ((JTextArea) find("study.levelGuide")).getText();
            for (String band : new String[]{"1–3", "4–7", "8–10", "11–13", "14–15"}) { assertTrue(guide.contains(band)); }
            assertTrue(guide.contains("middle-school reading"));
            ((JSpinner) find("study.level")).setValue(9);
            return null;
        });
        click("study.goal.save");
        assertVisible("home.words", "home.goal");
        assertNull(edt(() -> find("home.tool.Admin")));
        var profile = app.controller().study().show();
        assertFalse(profile.onboarding);
        assertNull(profile.assessment);
        assertEquals(9, profile.level);
        click("home.start");
        assertEquals(20, app.controller().study().show().round.total);
        assertEquals(9, app.controller().study().show().round.level);
    }

    @org.junit.jupiter.api.Test void compactHomeMakesEveryAvailableToolReachableAndKeepsTheGoalOnScreen() throws Exception {
        open(934, 660, true);
        edt(() -> { panel.setSize(740, 470); return null; });
        idle();
        assertVisible("home.goal");
        edt(() -> {
            JScrollPane scroll = (JScrollPane) find("home.scroll");
            assertFalse(scroll.getHorizontalScrollBar().isVisible());
            assertTrue(scroll.getVerticalScrollBar().isVisible());
            JComboBox<?> menu = (JComboBox<?>) find("home.tools");
            assertEquals(menu.getItemCount(), menu.getMaximumRowCount());
            for (String id : new String[]{"home.tool.Vocabulary", "home.tool.Flashcards", "home.tool.Quiz",
                    "home.tool.Review later", "home.tool.Progress", "home.tool.Export results", "home.tool.Admin", "home.write"}) {
                JComponent tool = (JComponent) find(id);
                assertNotNull(tool, id);
                tool.scrollRectToVisible(new Rectangle(0, 0, tool.getWidth(), tool.getHeight()));
                assertEquals(tool.getHeight(), tool.getVisibleRect().height, id);
                assertEquals(tool.getWidth(), tool.getVisibleRect().width, id);
            }
            return null;
        });
        snapshot("study-home-compact-740");
        click("home.tool.Flashcards");
        assertVisible("nav.home");
        click("nav.home");
        click("home.goal");
        assertVisible("study.goal.save");
    }

    @org.junit.jupiter.api.Test void writingPracticeKeepsTheDraftAndDisplaysSuggestionsOnlyAfterExplicitSubmit() throws Exception {
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicReference<String> submittedTopic = new java.util.concurrent.atomic.AtomicReference<>();
        app = new Application(directory, term -> { throw new AssertionError("No dictionary."); }, Clock.systemUTC(),
                (essay, topic, level, previous, key) -> {
                    assertNull(key, "The desktop UI sends no learner credential.");
                    assertNull(previous, "Changing to free writing starts a fresh review.");
                    assertEquals(1, level);
                    submittedTopic.set(topic);
                    if (calls.incrementAndGet() == 1) { throw new com.wordtrail.usecase.AppException("Quota exhausted."); }
                    assertEquals("She go to class.", essay);
                    java.util.List<com.wordtrail.entity.EssayReview.Correction> corrections = java.util.List.of(
                            new com.wordtrail.entity.EssayReview.Correction("Grammar", "She go", "She goes",
                                    "Use a singular verb."));
                    java.util.List<String> suggestions = java.util.List.of("Explain why she goes to class.");
                    if (topic == null) {
                        return new com.wordtrail.entity.EssayReview(24, 19, 22, 20, corrections, suggestions);
                    }
                    return new com.wordtrail.entity.EssayReview(18, 16, 15, 14, corrections, suggestions,
                            new com.wordtrail.entity.EssayReview.TopicFeedback(topic, 12,
                                    "The draft does not answer the assigned question.",
                                    "Connect the classroom example to the question."));
                });
        app.controller().setup("writer", "password123".toCharArray());
        app.controller().study().configure(1, 100, false);
        app.controller().logout();
        panel = edt(() -> { AppPanel root = new AppPanel(app.controller()); root.setSize(934, 660); return root; });
        edt(() -> {
            ((JTextField) find("auth.username")).setText("writer");
            ((JPasswordField) find("auth.password")).setText("password123");
            return null;
        });
        click("auth.submit");
        click("home.write");
        snapshot("writing-topic-934");
        assertVisible("essay.draft", "essay.dataNotice", "essay.demoConsent", "essay.submit", "essay.topic", "essay.newTopic");
        JCheckBox demoConsent = edt(() -> (JCheckBox) find("essay.demoConsent"));
        assertFalse(edt(demoConsent::isSelected));
        assertTrue(edt(() -> ((JRadioButton) find("essay.topicMode")).isSelected()));
        JTextArea prompt = edt(() -> (JTextArea) find("essay.topic"));
        String firstPrompt = edt(prompt::getText);
        assertFalse(firstPrompt.isBlank());
        assertEquals(0, calls.get());
        edt(() -> {
            ((JTextArea) find("essay.draft")).setText("She go to class.");
            return null;
        });
        click("essay.newTopic");
        String assigned = edt(prompt::getText);
        assertNotEquals(firstPrompt, assigned);
        click("essay.freeMode");
        assertFalse(edt(() -> find("essay.newTopic").isVisible()));
        click("essay.demoConsent");
        click("essay.topicMode");
        click("nav.home");
        click("home.write");
        assertEquals(assigned, edt(prompt::getText));
        assertEquals("She go to class.", edt(() -> ((JTextArea) find("essay.draft")).getText()));
        assertEquals(0, calls.get(), "Opening, changing mode and generating topics make no API requests.");
        click("essay.submit");
        assertTrue(edt(() -> ((JTextArea) find("app.status")).getText()).contains("Quota"));
        assertEquals(assigned, submittedTopic.get());
        assertEquals(assigned, edt(prompt::getText));
        assertEquals("She go to class.", edt(() -> ((JTextArea) find("essay.draft")).getText()));
        click("essay.submit");
        String report = edt(() -> ((ReviewedEssayPane) find("essay.feedback")).getText());
        assertTrue(edt(() -> ((JCheckBox) find("essay.revisionDemoConsent")).isSelected()));
        assertTrue(report.startsWith("Your submitted draft\nShe go to class."));
        assertTrue(report.contains("75 / 100"));
        assertTrue(report.contains("Topic relevance   12/20"));
        assertTrue(report.contains(assigned));
        assertTrue(report.contains("does not answer"));
        assertTrue(report.contains("Connect the classroom example"));
        assertTrue(report.contains("She goes"));
        snapshot("writing-feedback-934");
        click("essay.revise");
        assertEquals(assigned, edt(prompt::getText));
        click("essay.freeMode");
        click("essay.submit");
        assertNull(submittedTopic.get());
        String freeReport = edt(() -> ((ReviewedEssayPane) find("essay.feedback")).getText());
        assertTrue(freeReport.contains("85 / 100"));
        assertFalse(freeReport.contains("Topic relevance"));
        assertFalse(freeReport.contains(assigned));
        click("essay.revise");
        assertTrue(edt(() -> ((JRadioButton) find("essay.freeMode")).isSelected()));
        assertEquals("She go to class.", edt(() -> ((JTextArea) find("essay.draft")).getText()));
        JTextArea original = edt(() -> (JTextArea) find("essay.draft"));
        click("account.logout");
        assertEquals("", edt(original::getText));
        assertFalse(edt(demoConsent::isSelected));
        assertEquals("", edt(prompt::getText));
    }

    @org.junit.jupiter.api.Test void revisesAgainstTheLastSuccessfulDraftAndKeepsTheAssignedQuestion() throws Exception {
        java.util.List<String> drafts = new java.util.ArrayList<>();
        java.util.List<String> prompts = new java.util.ArrayList<>();
        java.util.List<com.wordtrail.entity.EssayRevisionContext> baselines = new java.util.ArrayList<>();
        app = new Application(directory, term -> { throw new AssertionError("No dictionary."); }, Clock.systemUTC(),
                (essay, topic, level, previous, key) -> {
                    drafts.add(essay);
                    prompts.add(topic);
                    baselines.add(previous);
                    if (drafts.size() == 2) { throw new com.wordtrail.usecase.AppException("Temporary review failure."); }
                    com.wordtrail.entity.EssayReview.Comparison changes = previous == null ? null
                            : new com.wordtrail.entity.EssayReview.Comparison(java.util.List.of("Clearer example."),
                                    java.util.List.of("Connect the ending to the prompt."));
                    com.wordtrail.entity.EssayReview.TopicFeedback relevance = topic == null ? null
                            : new com.wordtrail.entity.EssayReview.TopicFeedback(topic, 14,
                                    "Your example addresses part of the question.", "Explain the connection.");
                    return com.wordtrail.entity.EssayReview.annotated(19, 18, 18, 17, java.util.List.of(),
                            java.util.List.of(), relevance, changes);
                });
        app.controller().setup("writer", "password123".toCharArray());
        app.controller().study().configure(1, 100, false);
        app.controller().logout();
        panel = edt(() -> { AppPanel root = new AppPanel(app.controller()); root.setSize(934, 660); return root; });
        edt(() -> {
            ((JTextField) find("auth.username")).setText("writer");
            ((JPasswordField) find("auth.password")).setText("password123");
            return null;
        });
        click("auth.submit");
        click("home.write");
        String assigned = edt(() -> ((JTextArea) find("essay.topic")).getText());
        JTextArea draft = edt(() -> (JTextArea) find("essay.draft"));
        JTextArea revision = edt(() -> (JTextArea) find("essay.revision"));
        ReviewedEssayPane feedback = edt(() -> (ReviewedEssayPane) find("essay.feedback"));
        edt(() -> { draft.setText("The garden is good."); return null; });
        click("essay.submit");
        String firstFeedback = edt(feedback::getText);
        assertEquals("The garden is good.", edt(revision::getText));
        assertFalse(edt(() -> find("essay.submitRevision").isEnabled()));
        assertVisible("essay.revision", "essay.submitRevision", "essay.revise");
        edt(() -> { revision.setText("The garden grows beans."); return null; });
        click("essay.submitRevision");
        assertEquals(firstFeedback, edt(feedback::getText));
        assertEquals("The garden grows beans.", edt(revision::getText));
        click("essay.submitRevision");
        String secondFeedback = edt(feedback::getText);
        assertTrue(secondFeedback.contains("What improved\n• Clearer example."));
        assertTrue(secondFeedback.contains("What still needs work\n• Connect the ending to the prompt."));
        assertTrue(secondFeedback.contains(assigned));
        assertEquals("The garden is good.", baselines.get(1).draft);
        assertEquals(baselines.get(1).draft, baselines.get(2).draft);
        assertTrue(baselines.get(2).feedback.contains("Topic relevance"));
        snapshot("writing-revision-934");
        edt(() -> { revision.setText("Homegrown beans feed our neighbors."); return null; });
        click("essay.revise");
        assertEquals("Homegrown beans feed our neighbors.", edt(draft::getText));
        click("essay.submit");
        assertEquals("The garden grows beans.", baselines.get(3).draft);
        assertTrue(baselines.get(3).feedback.contains("Clearer example."));
        assertEquals(java.util.List.of(assigned, assigned, assigned, assigned), prompts);
        click("essay.revise");
        click("essay.freeMode");
        click("essay.submit");
        assertNull(baselines.get(4));
        assertNull(prompts.get(4));
        edt(() -> { revision.setText("Fresh beans make a good soup."); return null; });
        click("essay.submitRevision");
        assertNull(prompts.get(5));
        assertFalse(edt(feedback::getText).contains("Topic relevance"));
        click("account.logout");
        assertEquals("", edt(revision::getText));
        assertEquals("", edt(feedback::getText));
    }

    private void shortcut(int digit) throws Exception {
        edt(() -> {
            KeyStroke key = KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_0 + digit, 0, true);
            JComponent scope = (JComponent) find("study.choice0");
            while (scope.getActionForKeyStroke(key) == null) {
                scope = (JComponent) scope.getParent();
                assertNotNull(scope, "Shortcut is bound on the current question");
            }
            scope.getActionForKeyStroke(key).actionPerformed(
                    new java.awt.event.ActionEvent(scope, java.awt.event.ActionEvent.ACTION_PERFORMED, "answer"));
            return null;
        });
        idle();
    }

    private void correct() throws Exception {
        StudyViewModel.RoundView round = app.controller().study().show().round;
        click("study.choice" + round.options.indexOf(round.definition));
    }

    private void readable(String name) throws Exception {
        edt(() -> {
            JTextArea text = (JTextArea) find(name);
            JViewport viewport = (JViewport) text.getParent();
            assertTrue(viewport.getExtentSize().height >= text.getFontMetrics(text.getFont()).getHeight(),
                    name + " viewport=" + viewport.getExtentSize() + " line=" + text.getFontMetrics(text.getFont()).getHeight());
            assertTrue(viewport.getExtentSize().width >= 150, name);
            return null;
        });
    }

    private void assertVisible(String... names) throws Exception {
        edt(() -> {
            for (String name : names) {
                Component control = find(name);
                assertNotNull(control, name);
                Rectangle bounds = new Rectangle(0, 0, control.getWidth(), control.getHeight());
                assertTrue(bounds.width > 0 && bounds.height > 0, name);
                for (Container ancestor = control.getParent(); ancestor != null; ancestor = ancestor.getParent()) {
                    Rectangle relative = SwingUtilities.convertRectangle(control, bounds, ancestor);
                    assertTrue(new Rectangle(0, 0, ancestor.getWidth(), ancestor.getHeight()).contains(relative),
                            name + " " + relative + " inside " + ancestor.getClass().getSimpleName() + " " + ancestor.getSize());
                }
            }
            return null;
        });
    }

    private void click(String name) throws Exception {
        edt(() -> {
            AbstractButton button = (AbstractButton) find(name);
            assertNotNull(button, name);
            assertTrue(button.isEnabled(), name);
            button.doClick(0);
            return null;
        });
        idle();
    }

    private Component find(String name) { return find(panel, name); }
    private Component find(Component current, String name) {
        if (name.equals(current.getName())) { return current; }
        if (current instanceof Container) {
            for (Component child : ((Container) current).getComponents()) {
                Component found = find(child, name);
                if (found != null) { return found; }
            }
        }
        return null;
    }

    private void idle() throws Exception {
        for (int attempt = 0; attempt < 1000; attempt++) {
            if (edt(() -> {
                if (panel.isBusy()) { return false; }
                layout(panel);
                layout(panel);
                return true;
            })) { return; }
            Thread.sleep(10);
        }
        fail("UI did not finish its operation.");
    }

    private static void layout(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container) { layout((Container) child); }
        }
    }

    private void snapshot(String name) throws Exception {
        Path output = Path.of("target/ui-snapshots", name + ".png");
        Files.createDirectories(output.getParent());
        edt(() -> {
            layout(panel);
            BufferedImage image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            panel.printAll(graphics);
            graphics.dispose();
            ImageIO.write(image, "png", output.toFile());
            return null;
        });
    }

    private static <T> T edt(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }
}
