package com.wordtrail.view;

import com.wordtrail.adapter.ViewModels;
import com.wordtrail.app.Application;
import com.wordtrail.usecase.port.DictionaryGateway;
import com.wordtrail.usecase.AppException;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import javax.imageio.ImageIO;
import javax.swing.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Clicks real Swing controls against real use cases and JSON persistence, without a display server. */
@Timeout(45)
class SwingWorkflowTest {
    @TempDir Path directory;
    private Application application;
    private AppPanel panel;
    private volatile String lastLookup;
    private volatile boolean failLookup;
    private final Clock clock = Clock.fixed(Instant.parse("2026-10-22T16:00:00Z"), ZoneId.of("America/New_York"));

    @BeforeEach void open() throws Exception { reopen(); }
    @AfterEach void close() throws Exception { if (application != null) { application.close(); } }

    private void reopen() throws Exception {
        application = new Application(directory, term -> {
            lastLookup = term;
            if (failLookup) { throw new AppException("Online lookup failed: HTTP 530. Your saved definition is unchanged."); }
            return new DictionaryGateway.Entry(term, "Definition from test dictionary.", "A test example.", "Local test server");
        }, clock);
        panel = edt(() -> { AppPanel root = new AppPanel(application.controller()); root.setSize(1080, 780); layout(root); return root; });
    }

    @Test void expandedTopicsShowTheirPoolSizesAndStartRealQuizzesAndDecks() throws Exception {
        authenticate("admin", true);
        int expectedOptions = application.controller().browse(null, "").topics.size() + 1;
        assertEquals(70, expectedOptions); // Includes the unfiltered selection.
        assertEquals(expectedOptions, edt(() -> topicSelector("library.topic").getItemCount()));
        String topic = "Weather and climate";
        assertTrue(edt(() -> topicSelector("library.topic").selectWithKeyChar('w')));
        assertEquals(topic, edt(() -> Ui.topic(topicSelector("library.topic"))));
        idle();
        assertEquals(26, edt(() -> component("library.table", JTable.class).getRowCount()));
        int pool = application.controller().browse(topic, "").words.size();
        assertEquals(26, pool);
        tab(1);
        assertEquals(expectedOptions, edt(() -> topicSelector("flash.topic").getItemCount()));
        edt(() -> { Ui.selectTopic(topicSelector("flash.topic"), topic); return null; });
        assertEquals(pool + " words in this pool", edt(() -> component("flash.pool", JLabel.class).getText()));
        click("flash.start");
        assertTrue(edt(() -> component("flash.counter", JLabel.class).getText()).contains("of " + pool));
        snapshot("topic-flashcards");
        tab(2);
        assertEquals(expectedOptions, edt(() -> topicSelector("quiz.topic").getItemCount()));
        edt(() -> {
            Ui.selectTopic(topicSelector("quiz.topic"), topic);
            component("quiz.count", JSpinner.class).setValue(100);
            return null;
        });
        assertEquals(pool + " words in this pool", edt(() -> component("quiz.pool", JLabel.class).getText()));
        click("quiz.start");
        assertEquals("Question 1 of " + pool, edt(() -> component("quiz.counter", JLabel.class).getText()));
        snapshot("topic-quiz");
    }

    @Test void allSevenStoriesWorkThroughTheUIAndSurviveRestart() throws Exception {
        authenticate("admin", true);
        assertHomeTabs(true);
        assertTrue(edt(() -> allEnabled(component("library.topic", JComboBox.class))));
        snapshot("01-vocabulary");
        edt(() -> { Ui.selectTopic(topicSelector("library.topic"), "Nature"); return null; });
        idle();
        text("library.search", "climate"); click("library.find");
        assertEquals(1, edt(() -> component("library.table", JTable.class).getRowCount()));
        click("library.save");
        tab(3);
        assertEquals(1, edt(() -> component("review.table", JTable.class).getRowCount()));
        snapshot("02-review-list");
        tab(1);
        edt(() -> { component("flash.reviewOnly", JCheckBox.class).setSelected(true); return null; });
        click("flash.start");
        assertEquals("climate", edt(() -> component("flash.term", JLabel.class).getText()));
        assertFalse(edt(() -> component("flash.studied", JButton.class).isEnabled()));
        click("flash.reveal"); snapshot("03-flashcards"); click("flash.studied");
        tab(2);
        edt(() -> { component("quiz.count", JSpinner.class).setValue(1); return null; });
        click("quiz.start");
        click("quiz.submit");
        assertTrue(status().contains("Select one answer"));
        click("quiz.choice0"); click("quiz.submit");
        assertTrue(edt(() -> component("quiz.feedback", JTextArea.class).getText()).contains("Quiz complete"));
        assertFalse(edt(() -> component("quiz.submit", JButton.class).isEnabled()));
        tab(5);
        text("admin.term", "resilient"); text("admin.topic", "Mindset");
        click("admin.lookup");
        assertEquals("Definition from test dictionary.", edt(() -> component("admin.definition", JTextArea.class).getText()));
        text("admin.definition", "Able to recover after difficulty.");
        text("admin.example", "The resilient learner tried again.");
        text("admin.source", "WordTrail original demo content");
        snapshot("04-admin"); click("admin.addWord");
        edt(() -> {
            component("admin.tabs", JTabbedPane.class).setSelectedIndex(1);
            JComboBox<?> words = component("admin.linkedWord", JComboBox.class);
            for (int i = 0; i < words.getItemCount(); i++) {
                if (((ViewModels.Word) words.getItemAt(i)).term.equals("resilient")) { words.setSelectedIndex(i); break; }
            }
            return null;
        });
        text("admin.prompt", "What does resilient mean?");
        text("admin.option0", "Able to recover after difficulty.");
        text("admin.option1", "Likely to arrive late.");
        text("admin.option2", "Unable to speak clearly.");
        text("admin.option3", "Made of glass.");
        click("admin.addQuestion");
        tab(2);
        edt(() -> { Ui.selectTopic(topicSelector("quiz.topic"), "Mindset"); return null; });
        click("quiz.start");
        for (int i = 0; i < 4; i++) {
            final int option = i;
            if (edt(() -> component("quiz.choiceText" + option, JTextArea.class).getText()).startsWith("Able to recover")) {
                click("quiz.choice" + i); break;
            }
        }
        click("quiz.submit");
        assertTrue(edt(() -> component("quiz.feedback", JTextArea.class).getText()).contains("1 / 1 (100%)"));
        snapshot("05-quiz");
        tab(4);
        assertTrue(edt(() -> component("progress.summary", JTextArea.class).getText()).contains("Words studied: 1 / 7505"));
        assertEquals(2, edt(() -> component("progress.history", JTable.class).getRowCount()));
        snapshot("06-progress");
        click("account.logout");
        edt(() -> { component("auth.mode", JButton.class).doClick(0); return null; });
        authenticate("learner", true);
        assertHomeTabs(false);
        tab(3);
        assertEquals(0, edt(() -> component("review.table", JTable.class).getRowCount()));
        tab(4);
        assertEquals(0, edt(() -> component("progress.history", JTable.class).getRowCount()));
        application.close();
        reopen();
        authenticate("admin", false);
        tab(3);
        assertEquals(1, edt(() -> component("review.table", JTable.class).getRowCount()));
        tab(4);
        assertEquals(2, edt(() -> component("progress.history", JTable.class).getRowCount()));
        assertTrue(edt(() -> component("progress.summary", JTextArea.class).getText()).contains("Words studied: 1 / 7505"));
    }

    @Test void mismatchedPasswordsShowAnErrorAndDoNotLeaveTheUIBusy() throws Exception {
        text("auth.username", "admin"); text("auth.password", "password123"); text("auth.confirm", "different");
        click("auth.submit");
        assertTrue(status().contains("do not match"));
        assertFalse(panel.isBusy());
        assertTrue(application.controller().needsSetup());
    }

    @Test void personalEditingReviewCountsSortingAndQuizWorkForLearnersAndPersist() throws Exception {
        authenticate("admin", true); click("account.logout");
        edt(() -> { component("auth.mode", JButton.class).doClick(0); return null; });
        authenticate("alice", true);
        click("library.add");
        text("library.editor.term", "serendipity"); text("library.editor.topic", "My words");
        text("library.editor.definition", "A fortunate discovery.");
        text("library.editor.example", "A moment of serendipity.");
        snapshot("07-personal-editor"); click("library.editor.save");
        assertEquals(7505, edt(() -> component("library.table", JTable.class).getRowCount()));
        text("library.search", "serendipity"); click("library.find");
        click("library.edit"); text("library.editor.definition", "My lucky discovery."); click("library.editor.save");
        text("library.search", "serendipity"); click("library.find");
        assertEquals("My lucky discovery.", edt(() -> component("library.table", JTable.class).getValueAt(0, 2)));
        click("library.save");
        tab(1);
        edt(() -> { component("flash.reviewOnly", JCheckBox.class).setSelected(true); return null; });
        click("flash.start"); click("flash.reveal"); click("flash.studied");
        assertFalse(edt(() -> component("flash.studied", JButton.class).isEnabled()));
        click("flash.next"); click("flash.reveal");
        assertTrue(edt(() -> component("flash.studied", JButton.class).isEnabled()));
        click("flash.studied");
        assertTrue(edt(() -> component("flash.counter", JLabel.class).getText()).contains("Reviews: 2"));
        tab(0); text("library.search", "climate"); click("library.find"); click("library.save");
        click("library.edit"); text("library.editor.definition", "My description of long-term weather.");
        click("library.editor.save");
        tab(3);
        assertEquals(2, edt(() -> component("review.table", JTable.class).getRowCount()));
        assertEquals("climate", edt(() -> component("review.table", JTable.class).getValueAt(0, 0)));
        edt(() -> { component("review.order", JComboBox.class).setSelectedIndex(2); return null; });
        assertEquals("serendipity", edt(() -> component("review.table", JTable.class).getValueAt(0, 0)));
        assertEquals(2, edt(() -> component("review.table", JTable.class).getValueAt(0, 4)));
        assertEquals(Integer.class, edt(() -> component("review.table", JTable.class).getColumnClass(4)));
        snapshot("08-review-counts");
        tab(2);
        edt(() -> {
            Ui.selectTopic(topicSelector("quiz.topic"), "My words");
            component("quiz.count", JSpinner.class).setValue(1); return null;
        });
        click("quiz.start");
        int correct = -1;
        for (int i = 0; i < 4; i++) {
            final int index = i;
            if (edt(() -> component("quiz.choiceText" + index, JTextArea.class).getText()).equals("My lucky discovery.")) { correct = i; }
        }
        assertTrue(correct >= 0); click("quiz.choice" + correct); click("quiz.submit");
        assertTrue(edt(() -> component("quiz.feedback", JTextArea.class).getText()).contains("1 / 1 (100%)"));
        application.close(); reopen(); authenticate("alice", false); tab(3);
        edt(() -> { component("review.order", JComboBox.class).setSelectedIndex(2); return null; });
        assertEquals("serendipity", edt(() -> component("review.table", JTable.class).getValueAt(0, 0)));
        assertEquals(2, edt(() -> component("review.table", JTable.class).getValueAt(0, 4)));
        click("account.logout"); authenticate("admin", false);
        text("library.search", "serendipity"); click("library.find");
        assertEquals(0, edt(() -> component("library.table", JTable.class).getRowCount()));
        text("library.search", "climate"); click("library.find");
        assertFalse(edt(() -> component("library.table", JTable.class).getValueAt(0, 2)).equals("My description of long-term weather."));
    }

    @Test void lookupUsesTheSelectedSortedRowAndFailuresLeaveControlsUsable() throws Exception {
        authenticate("admin", true);
        String word = edt(() -> {
            JTable table = component("library.table", JTable.class);
            table.getRowSorter().setSortKeys(java.util.List.of(new RowSorter.SortKey(0, SortOrder.DESCENDING)));
            table.setRowSelectionInterval(0, 0);
            return (String) table.getValueAt(0, 0);
        });
        String saved = edt(() -> (String) component("library.table", JTable.class).getValueAt(0, 2));
        click("library.lookup");
        assertEquals(word, lastLookup);
        String online = edt(() -> component("library.detail", JTextArea.class).getText());
        assertTrue(online.contains(word + " — online definition"));
        assertTrue(online.contains("Definition from test dictionary."));
        assertTrue(online.contains("Your saved definition (unchanged):\n" + saved));
        snapshot("09-online-definition");
        failLookup = true; click("library.lookup");
        assertTrue(status().contains("HTTP 530"));
        assertTrue(edt(() -> component("library.lookup", JButton.class).isEnabled()));
        assertTrue(edt(() -> component("library.detail", JTextArea.class).getText()).contains(saved));
        assertFalse(edt(() -> component("library.detail", JTextArea.class).getText()).contains("Definition from test dictionary."));
        text("library.search", "no-such-word"); click("library.find");
        assertFalse(edt(() -> component("library.lookup", JButton.class).isEnabled()));
    }

    @Test void personalSaveFailuresPreserveInputAndSuccessSelectsTheSavedWord() throws Exception {
        authenticate("admin", true);
        click("library.add");
        text("library.editor.topic", "My words");
        text("library.editor.definition", "A fortunate discovery.");
        click("library.editor.save");
        assertTrue(status().contains("Word is required"));
        assertEquals("My words", edt(() -> component("library.editor.topic", JTextField.class).getText()));
        assertEquals("A fortunate discovery.",
                edt(() -> component("library.editor.definition", JTextArea.class).getText()));
        assertTrue(edt(() -> visibleInTree(component("library.editor.save", JButton.class))));
        assertEquals(7504, edt(() -> component("library.table", JTable.class).getRowCount()));

        text("library.editor.term", "serendipity");
        click("library.editor.save");
        assertEquals("Added \"serendipity\" to your vocabulary.", status());
        assertEquals("serendipity", edt(() -> {
            JTable table = component("library.table", JTable.class);
            return table.getValueAt(table.getSelectedRow(), 0);
        }));
        assertTrue(edt(() -> {
            JTable table = component("library.table", JTable.class);
            return table.getVisibleRect().intersects(table.getCellRect(table.getSelectedRow(), 0, true));
        }), "The saved word must be scrolled into view.");
        click("library.edit");
        text("library.editor.definition", " ");
        click("library.editor.save");
        assertTrue(status().contains("Definition is required"));
        assertEquals(" ", edt(() -> component("library.editor.definition", JTextArea.class).getText()));
        assertTrue(edt(() -> visibleInTree(component("library.editor.save", JButton.class))));
        assertEquals("A fortunate discovery.", application.controller().browse(null, "serendipity").words.get(0).definition);

        text("library.editor.definition", "My own lucky discovery.");
        click("library.editor.save");
        assertEquals("Updated your definition of \"serendipity\".", status());
        assertEquals("My own lucky discovery.", application.controller().browse(null, "serendipity").words.get(0).definition);
        snapshot("10-personal-save-result");
    }

    @Test void librarySummaryFollowsSelectionAndClearsAfterAnEmptySearch() throws Exception {
        authenticate("admin", true);
        assertEquals("7504 words shown", edt(() -> component("library.resultCount", JLabel.class).getText()));
        String selected = edt(() -> {
            JTable table = component("library.table", JTable.class);
            table.getRowSorter().setSortKeys(List.of(new RowSorter.SortKey(0, SortOrder.DESCENDING)));
            table.setRowSelectionInterval(0, 0);
            return (String) table.getValueAt(0, 0);
        });
        assertEquals(selected, edt(() -> component("library.selectedTerm", JLabel.class).getText()));

        text("library.search", "climate"); click("library.find");
        assertEquals("3 words shown", edt(() -> component("library.resultCount", JLabel.class).getText()));
        assertEquals("climate", edt(() -> component("library.selectedTerm", JLabel.class).getText()));
        assertTrue(edt(() -> component("library.selectedMeta", JLabel.class).getText()).contains("Nature"));
        click("library.save"); tab(3);
        assertEquals("1 word shown", edt(() -> component("review.resultCount", JLabel.class).getText()));
        assertEquals("climate", edt(() -> component("review.selectedTerm", JLabel.class).getText()));
        click("review.save");
        assertEmptySummary("review");

        tab(0); text("library.search", "no-such-word"); click("library.find");
        assertEmptySummary("library");

        String longTerm = "longword".repeat(10);
        String longTopic = "Topic".repeat(10);
        click("library.add");
        text("library.editor.term", longTerm); text("library.editor.topic", longTopic);
        text("library.editor.definition", "A definition whose complete word and topic must remain readable.");
        click("library.editor.save");
        String detail = edt(() -> component("library.detail", JTextArea.class).getText());
        assertTrue(detail.contains(longTerm), "The wrapping details must retain the complete 80-character word.");
        assertTrue(detail.contains(longTopic), "The wrapping details must retain the complete 50-character topic.");
        edt(() -> { panel.setSize(934, 660); layout(panel); return null; });
        assertLibraryLayout("library");
        snapshot("16-long-word-layout");
    }

    @Test void libraryLayoutsKeepPrimaryActionsUsableAtMinimumAndDefaultSizes() throws Exception {
        LookAndFeel original = edt(UIManager::getLookAndFeel);
        try {
            edt(() -> {
                try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
                catch (UnsupportedLookAndFeelException ignored) { UIManager.setLookAndFeel(original); }
                SwingUtilities.updateComponentTreeUI(panel);
                return null;
            });
            authenticate("admin", true);
            for (int[] size : new int[][]{{934, 660}, {1080, 780}}) {
                String suffix = size[0] + "x" + size[1];
                edt(() -> { panel.setSize(size[0], size[1]); layout(panel); return null; });
                text("library.search", ""); click("library.find");
                snapshot("11-library-layout-" + suffix);
                assertLibraryLayout("library");

                text("library.search", "climate"); click("library.find"); click("library.save");
                tab(3);
                assertLibraryLayout("review");
                snapshot("12-review-layout-" + suffix);
                click("review.save");
                assertEmptySummary("review");
                assertLibraryLayout("review");
                snapshot("13-review-empty-layout-" + suffix);

                tab(0); text("library.search", "no-such-word"); click("library.find");
                assertEmptySummary("library");
                assertLibraryLayout("library");
                snapshot("14-library-empty-layout-" + suffix);
                click("library.add");
                text("library.editor.term", "serendipity");
                text("library.editor.topic", "My words");
                text("library.editor.definition", "A fortunate discovery that happens unexpectedly.");
                edt(() -> {
                    assertFullyVisible(component("library.editor.save", JButton.class));
                    assertFullyVisible(component("library.editor.cancel", JButton.class));
                    assertUsableViewport(component("library.editor.term", JTextField.class));
                    return null;
                });
                snapshot("15-library-editor-layout-" + suffix);
                click("library.editor.cancel");
            }
        } finally {
            edt(() -> {
                UIManager.setLookAndFeel(original);
                SwingUtilities.updateComponentTreeUI(panel);
                return null;
            });
        }
    }

    @Test
    void longUnselectedTopicsDoNotHideReviewPlanControlsAndSelectionSurvivesRefresh() throws Exception {
        LookAndFeel original = useSystemLookAndFeel();
        try {
            prepareLongTopicLayoutFixture();
            tab(7);
            selectLayoutTopic("reviewPlan.topic", "Demo");
            snapshot("17-review-plan-long-topic");
            assertVisibleControls("reviewPlan.topic", "reviewPlan.limit", "reviewPlan.generate");
            byte[] stored = Files.readAllBytes(directory.resolve("wordtrail.json"));

            click("reviewPlan.generate");
            assertLayoutPlanWord("demolayout");
            edt(() -> {
                JSpinner spinner = component("reviewPlan.limit", JSpinner.class);
                ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().setText("0");
                return null;
            });
            click("reviewPlan.generate");
            assertEquals(0, edt(() -> component("reviewPlan.table", JTable.class).getRowCount()));
            assertEquals("Enter a whole number from 1 to 20.",
                    edt(() -> component("reviewPlan.message", JLabel.class).getText()));
            edt(() -> {
                JSpinner spinner = component("reviewPlan.limit", JSpinner.class);
                ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().setText("10");
                return null;
            });
            click("reviewPlan.generate");
            assertLayoutPlanWord("demolayout");
            assertEquals("Demo", edt(() -> Ui.topic(topicSelector("reviewPlan.topic"))));

            selectLayoutTopic("reviewPlan.topic", "W".repeat(50));
            click("reviewPlan.generate");
            assertLayoutPlanWord("layoutcheck");
            tab(0);
            tab(7);
            assertEquals("W".repeat(50), edt(() -> Ui.topic(topicSelector("reviewPlan.topic"))));
            assertVisibleControls("reviewPlan.topic", "reviewPlan.limit", "reviewPlan.generate");
            click("reviewPlan.generate");
            assertLayoutPlanWord("layoutcheck");
            assertArrayEquals(stored, Files.readAllBytes(directory.resolve("wordtrail.json")),
                    "Layout fixes and plan generation must not alter stored learning progress.");
        } finally {
            edt(() -> {
                UIManager.setLookAndFeel(original);
                return null;
            });
        }
    }

    @Test
    void longTopicsKeepFlashcardAndQuizActionsReachableWithoutChangingTheirValues() throws Exception {
        LookAndFeel original = useSystemLookAndFeel();
        try {
            prepareLongTopicLayoutFixture();
            tab(1);
            selectLayoutTopic("flash.topic", "Demo");
            snapshot("18-flashcards-long-topic");
            assertVisibleControls("flash.topic", "flash.reviewOnly", "flash.start");
            click("flash.start");
            assertEquals("demolayout", edt(() -> component("flash.term", JLabel.class).getText()));
            selectLayoutTopic("flash.topic", "W".repeat(50));
            assertVisibleControls("flash.topic", "flash.reviewOnly", "flash.start");
            click("flash.start");
            assertEquals("layoutcheck", edt(() -> component("flash.term", JLabel.class).getText()));
            assertEquals("W".repeat(50), edt(() -> Ui.topic(topicSelector("flash.topic"))));

            tab(2);
            selectLayoutTopic("quiz.topic", "Demo");
            snapshot("19-quiz-long-topic");
            assertVisibleControls("quiz.topic", "quiz.count", "quiz.start");
            click("quiz.start");
            assertTrue(edt(() -> component("quiz.prompt", JTextArea.class).getText()).contains("demolayout"));
            selectLayoutTopic("quiz.topic", "W".repeat(50));
            assertVisibleControls("quiz.topic", "quiz.count", "quiz.start");
            click("quiz.start");
            assertTrue(edt(() -> component("quiz.prompt", JTextArea.class).getText()).contains("layoutcheck"));
            assertEquals("W".repeat(50), edt(() -> Ui.topic(topicSelector("quiz.topic"))));
        } finally {
            edt(() -> {
                UIManager.setLookAndFeel(original);
                return null;
            });
        }
    }

    private LookAndFeel useSystemLookAndFeel() throws Exception {
        return edt(() -> {
            LookAndFeel original = UIManager.getLookAndFeel();
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (UnsupportedLookAndFeelException ignored) {
                UIManager.setLookAndFeel(original);
            }
            SwingUtilities.updateComponentTreeUI(panel);
            return original;
        });
    }

    private void prepareLongTopicLayoutFixture() throws Exception {
        authenticate("admin", true);
        addLayoutWord("layoutcheck", "W".repeat(50));
        addLayoutWord("demolayout", "Demo");
        edt(() -> {
            panel.setSize(934, 660);
            layout(panel);
            return null;
        });
    }

    private void addLayoutWord(String term, String topic) throws Exception {
        click("library.add");
        text("library.editor.term", term);
        text("library.editor.topic", topic);
        text("library.editor.definition", "A synthetic word for checking usable topic controls.");
        click("library.editor.save");
    }

    private void selectLayoutTopic(String name, String value) throws Exception {
        edt(() -> {
            Ui.selectTopic(topicSelector(name), value);
            return null;
        });
        idle();
        assertEquals(value, edt(() -> Ui.topic(topicSelector(name))));
    }

    private void assertVisibleControls(String... names) throws Exception {
        edt(() -> {
            for (String name : names) {
                assertFullyVisible(component(name, JComponent.class));
            }
            return null;
        });
    }

    private void assertLayoutPlanWord(String term) throws Exception {
        edt(() -> {
            JTable table = component("reviewPlan.table", JTable.class);
            assertEquals(1, table.getRowCount());
            assertEquals(term, table.getValueAt(0, 0));
            return null;
        });
    }

    private void assertEmptySummary(String prefix) throws Exception {
        edt(() -> {
            assertEquals("0 words shown", component(prefix + ".resultCount", JLabel.class).getText());
            assertEquals("No word selected", component(prefix + ".selectedTerm", JLabel.class).getText());
            String metadata = component(prefix + ".selectedMeta", JLabel.class).getText();
            assertFalse(metadata.contains("Nature"), "Empty results must clear the previous topic.");
            assertFalse(metadata.contains("climate"), "Empty results must clear the previous word.");
            for (String action : List.of("save", "edit", "lookup")) {
                assertFalse(component(prefix + "." + action, JButton.class).isEnabled());
            }
            return null;
        });
    }

    private void assertLibraryLayout(String prefix) throws Exception {
        edt(() -> {
            for (String suffix : List.of("refresh", "order", "save", "edit", "lookup", "resultCount", "selectedTerm")) {
                assertFullyVisible(component(prefix + "." + suffix, JComponent.class));
            }
            if (prefix.equals("library")) {
                for (String suffix : List.of("topic", "search", "find", "add")) {
                    assertFullyVisible(component(prefix + "." + suffix, JComponent.class));
                }
            }
            assertUsableViewport(component(prefix + ".table", JTable.class));
            assertUsableViewport(component(prefix + ".detail", JTextArea.class));
            return null;
        });
    }

    private void assertUsableViewport(JComponent content) {
        JViewport viewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, content);
        assertNotNull(viewport, content.getName() + " must remain scrollable.");
        assertTrue(viewport.getWidth() >= 160 && viewport.getHeight() >= 48,
                content.getName() + " needs usable reading space: " + viewport.getSize());
        assertFullyVisible(viewport);
    }

    private void assertFullyVisible(JComponent control) {
        String description = control.getName() == null ? control.getClass().getSimpleName() : control.getName();
        assertTrue(visibleInTree(control), description + " must be visible.");
        assertTrue(control.getWidth() > 0 && control.getHeight() > 0, description + " must have usable bounds.");
        java.awt.Rectangle bounds = new java.awt.Rectangle(0, 0, control.getWidth(), control.getHeight());
        for (Container parent = control.getParent(); parent != null; parent = parent.getParent()) {
            java.awt.Rectangle relative = SwingUtilities.convertRectangle(control, bounds, parent);
            assertTrue(new java.awt.Rectangle(0, 0, parent.getWidth(), parent.getHeight()).contains(relative),
                    description + " is clipped by " + parent.getClass().getSimpleName() + ": " + relative);
        }
    }

    private boolean visibleInTree(Component component) {
        for (Component current = component; current != null; current = current.getParent()) {
            if (!current.isVisible()) {
                return false;
            }
        }
        return true;
    }

    private void authenticate(String username, boolean creating) throws Exception {
        text("auth.username", username); text("auth.password", "password123");
        if (creating) { text("auth.confirm", "password123"); }
        click("auth.submit");
        if (creating) {
            assertNotNull(edt(() -> component("study.choice0", JButton.class)));
            click("onboarding.manual");
            click("study.goal.save");
        }
        assertNotNull(edt(() -> component("home.start", JButton.class)), status());
        openTool("Vocabulary");
    }

    private void assertHomeTabs(boolean admin) throws Exception {
        List<String> expected = new ArrayList<>(List.of("All tools", "Vocabulary", "Flashcards", "Quiz", "Review later", "Progress"));
        if (admin) { expected.add("Admin"); }
        expected.addAll(List.of("Export results", "Review plan", "Study", "Backup & restore", "Writing practice"));
        assertEquals(expected, edt(() -> {
            JComboBox<?> menu = component("home.tools", JComboBox.class);
            List<String> options = new ArrayList<>();
            for (int i = 0; i < menu.getItemCount(); i++) { options.add(menu.getItemAt(i).toString()); }
            return options;
        }));
    }

    private void openTool(String title) throws Exception {
        edt(() -> { component("home.tools", JComboBox.class).setSelectedItem(title); return null; });
        idle();
    }

    private void tab(int index) throws Exception {
        String title = edt(() -> component("home.tools", JComboBox.class).getItemAt(index + 1).toString());
        openTool(title);
    }

    private void text(String name, String value) throws Exception {
        edt(() -> {
            Component control = component(name, Component.class);
            if (control instanceof JTextField) { ((JTextField) control).setText(value); }
            else { ((JTextArea) control).setText(value); }
            return null;
        });
    }

    private void click(String name) throws Exception {
        edt(() -> { AbstractButton button = component(name, AbstractButton.class); assertTrue(button.isEnabled(), name); button.doClick(0); return null; }); idle();
    }

    private String status() throws Exception { return edt(() -> component("app.status", JTextArea.class).getText()); }

    private void idle() throws Exception {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < deadline) {
            if (edt(() -> {
                if (panel.isBusy()) { return false; }
                // No native window performs validation for this headless component tree.
                layout(panel);
                return true;
            })) { return; }
            Thread.sleep(15);
        }
        fail("UI did not become idle: " + status());
    }

    private <T extends Component> T component(String name, Class<T> type) {
        Component found = find(panel, name);
        assertNotNull(found, "Missing control: " + name);
        return type.cast(found);
    }

    private JComboBox<Ui.TopicOption> topicSelector(String name) {
        JComboBox<?> selector = component(name, JComboBox.class);
        for (int index = 0; index < selector.getItemCount(); index++) {
            assertTrue(selector.getItemAt(index) instanceof Ui.TopicOption, name);
        }
        @SuppressWarnings("unchecked")
        JComboBox<Ui.TopicOption> typed = (JComboBox<Ui.TopicOption>) selector;
        return typed;
    }

    private static Component find(Component current, String name) {
        if (name.equals(current.getName())) { return current; }
        if (current instanceof Container) {
            for (Component child : ((Container) current).getComponents()) {
                Component result = find(child, name);
                if (result != null) { return result; }
            }
        }
        return null;
    }

    private static boolean allEnabled(Component current) {
        if (!current.isEnabled()) { return false; }
        if (current instanceof Container) {
            for (Component child : ((Container) current).getComponents()) { if (!allEnabled(child)) { return false; } }
        }
        return true;
    }

    private void snapshot(String name) throws Exception {
        Path output = Path.of(System.getProperty("wordtrail.uiSnapshots", "target/ui-snapshots"), name + ".png");
        Files.createDirectories(output.getParent());
        edt(() -> {
            layout(panel);
            BufferedImage image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            graphics.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING,
                    java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            panel.printAll(graphics); graphics.dispose();
            ImageIO.write(image, "png", output.toFile()); return null;
        });
    }

    private static void layout(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) { if (child instanceof Container) { layout((Container) child); } }
    }

    private static <T> T edt(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }
}
