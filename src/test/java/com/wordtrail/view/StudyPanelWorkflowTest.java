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
            assertEquals(1128, words.getRowCount());
            ((JTextField) find("bank.search")).setText("homeomorphism");
            assertEquals(1, words.getRowCount());
            words.setRowSelectionInterval(0, 0);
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
        assertEquals(36, app.controller().browse(null, "").words.size());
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
        click("study.unknown");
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

    @org.junit.jupiter.api.Test void writingPracticeKeepsTheDraftAndDisplaysSuggestionsOnlyAfterExplicitSubmit() throws Exception {
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
        app = new Application(directory, term -> { throw new AssertionError("No dictionary."); }, Clock.systemUTC(),
                (essay, key) -> {
                    calls.incrementAndGet();
                    if (calls.get() == 1) { throw new com.wordtrail.usecase.AppException("Quota exhausted."); }
                    assertEquals("She go to class.", essay);
                    return new com.wordtrail.entity.EssayReview(24, 19, 22, 20, java.util.List.of(
                            new com.wordtrail.entity.EssayReview.Correction("Grammar", "She go", "She goes",
                                    "Use a singular verb.")), java.util.List.of("Explain why she goes to class."));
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
        assertVisible("essay.draft", "essay.key", "essay.submit");
        assertEquals(0, calls.get());
        edt(() -> {
            ((JTextArea) find("essay.draft")).setText("She go to class.");
            ((JPasswordField) find("essay.key")).setText("fixture-only");
            return null;
        });
        click("essay.submit");
        assertTrue(edt(() -> ((JTextArea) find("app.status")).getText()).contains("Quota"));
        assertEquals("She go to class.", edt(() -> ((JTextArea) find("essay.draft")).getText()));
        click("essay.submit");
        String report = edt(() -> ((JTextArea) find("essay.feedback")).getText());
        assertTrue(report.contains("85 / 100"));
        assertTrue(report.contains("She goes"));
        assertTrue(report.contains("Explain why"));
        snapshot("writing-feedback-934");
        click("essay.revise");
        assertEquals("She go to class.", edt(() -> ((JTextArea) find("essay.draft")).getText()));
        JTextArea original = edt(() -> (JTextArea) find("essay.draft"));
        JPasswordField originalKey = edt(() -> (JPasswordField) find("essay.key"));
        click("account.logout");
        assertEquals("", edt(original::getText));
        assertEquals(0, edt(() -> originalKey.getPassword().length));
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
                    assertTrue(new Rectangle(0, 0, ancestor.getWidth(), ancestor.getHeight()).contains(relative), name);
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
