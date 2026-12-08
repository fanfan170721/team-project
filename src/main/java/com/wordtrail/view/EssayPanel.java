package com.wordtrail.view;

import com.wordtrail.adapter.EssayReviewController;
import com.wordtrail.adapter.EssayReviewReport;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.util.Objects;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Holds the learner's current prompt and draft only for this signed-in session. */
final class EssayPanel extends JPanel implements Refreshable {
    private final CardLayout pages = new CardLayout();
    private final JPanel body = new JPanel(pages);
    private final EssayReviewController controller;
    private final JRadioButton topicMode = new JRadioButton("Topic practice", true);
    private final JRadioButton freeMode = new JRadioButton("Free writing");
    private final JButton newTopic = Ui.button("essay.newTopic", "New topic");
    private final JTextArea topic = Ui.display("");
    private final JScrollPane topicBox = Ui.scroll(topic);
    private final JTextArea draft = Ui.textArea("essay.draft", 5);
    private final ReviewedEssayPane feedback = new ReviewedEssayPane();
    private final JTextArea revision = Ui.textArea("essay.revision", 4);
    private final JButton submitRevision = Ui.primaryButton("essay.submitRevision", "Submit revision");
    private final ButtonModel demoConsent = new JToggleButton.ToggleButtonModel();
    private EssayReviewReport lastReport;
    private long sessionGeneration;
    private final JLabel rubric = Ui.muted("", 13);
    private final JLabel length = Ui.muted("0 / 12,000 characters", 13);

    EssayPanel(EssayReviewController controller, UiTasks tasks) {
        super(new BorderLayout());
        this.controller = controller;
        JPanel page = Ui.page("Writing practice", "Write to a topic or practice freely, then review your English with Gemini.");
        JPanel editor = Ui.surface(new BorderLayout(0, 10), 18);
        editor.add(topicControls(), BorderLayout.NORTH);
        draft.getAccessibleContext().setAccessibleName("English essay draft");
        JPanel composition = new JPanel(new BorderLayout(0, 5));
        composition.setOpaque(false);
        JLabel draftLabel = Ui.heading("Your draft", 15);
        draftLabel.setLabelFor(draft);
        composition.add(draftLabel, BorderLayout.NORTH);
        composition.add(Ui.scroll(draft), BorderLayout.CENTER);
        editor.add(composition, BorderLayout.CENTER);
        JPanel bottom = new JPanel();
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.setOpaque(false);
        JPanel info = row();
        info.add(length);
        info.add(rubric);
        bottom.add(info);
        JTextArea notice = Ui.display("Shared demo eligibility: age 18+ and evaluating WordTrail in a Gemini-supported region "
                + "outside the EEA, UK and Switzerland. Reviews pause when the shared free quota runs out. "
                + "Google receives the draft, level and topic. Revisions also send the prior draft and feedback. "
                + "Google uses submissions to improve its products, and human reviewers may read them. "
                + "Use practice text free of personal, sensitive or confidential information.");
        notice.setName("essay.dataNotice");
        notice.setFont(Ui.muted("", 13).getFont());
        notice.setColumns(0);
        notice.setRows(4);
        bottom.add(notice);
        JPanel sendRow = row();
        JButton analyze = Ui.primaryButton("essay.submit", "Review with Gemini");
        sendRow.add(consentBox("essay.demoConsent"));
        sendRow.add(analyze);
        bottom.add(sendRow);
        editor.add(bottom, BorderLayout.SOUTH);
        draft.getDocument().addDocumentListener(new DocumentListener() {
            private void update() { length.setText(draft.getDocument().getLength() + " / 12,000 characters"); }
            public void insertUpdate(DocumentEvent event) { update(); }
            public void removeUpdate(DocumentEvent event) { update(); }
            public void changedUpdate(DocumentEvent event) { update(); }
        });
        analyze.addActionListener(event -> {
            String assignedTopic = topicMode.isSelected() ? topic.getText() : null;
            EssayReviewReport previous = lastReport != null && Objects.equals(assignedTopic, lastReport.topic)
                    ? lastReport : null;
            submit(tasks, draft, assignedTopic, previous);
        });
        JPanel result = Ui.surface(new BorderLayout(0, 10), 18);
        result.add(Ui.scroll(feedback), BorderLayout.CENTER);
        result.add(revisionEditor(tasks), BorderLayout.SOUTH);
        body.add(editor, "draft");
        body.add(result, "feedback");
        page.add(body, BorderLayout.CENTER);
        add(page);
    }

    private JPanel revisionEditor(UiTasks tasks) {
        JPanel panel = new JPanel(new BorderLayout(0, 5));
        panel.setOpaque(false);
        JLabel heading = Ui.heading("Your revision", 15);
        revision.getAccessibleContext().setAccessibleName("Revised essay draft");
        heading.setLabelFor(revision);
        panel.add(heading, BorderLayout.NORTH);
        revision.setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
        JScrollPane revisionBox = Ui.scroll(revision);
        revisionBox.setBorder(BorderFactory.createLineBorder(Ui.BORDER));
        panel.add(revisionBox, BorderLayout.CENTER);
        submitRevision.setEnabled(false);
        revision.getDocument().addDocumentListener(new DocumentListener() {
            private void update() {
                String text = revision.getText();
                submitRevision.setEnabled(lastReport != null && !text.isBlank() && !text.strip().equals(lastReport.draft.strip()));
            }
            public void insertUpdate(DocumentEvent e) { update(); }
            public void removeUpdate(DocumentEvent e) { update(); }
            public void changedUpdate(DocumentEvent e) { update(); }
        });
        submitRevision.addActionListener(event -> {
            if (lastReport != null) { submit(tasks, revision, lastReport.topic, lastReport); }
        });
        JButton back = Ui.button("essay.revise", "Back to editor");
        back.addActionListener(event -> {
            draft.setText(revision.getText());
            pages.show(body, "draft");
            draft.requestFocusInWindow();
        });
        panel.add(Ui.row(submitRevision, back, consentBox("essay.revisionDemoConsent")), BorderLayout.SOUTH);
        return panel;
    }

    private JCheckBox consentBox(String name) {
        JCheckBox box = new JCheckBox("I meet the eligibility terms and choose the shared demo.");
        box.setName(name);
        box.setOpaque(false);
        box.setModel(demoConsent);
        box.setToolTipText("Shared demo eligibility and data use are described above the draft review button.");
        return box;
    }

    private void submit(UiTasks tasks, JTextArea editor, String assignedTopic, EssayReviewReport previous) {
        String submission = editor.getText();
        boolean useSharedDemo = demoConsent.isSelected();
        long generation = sessionGeneration;
        tasks.run(previous == null ? "Reviewing your draft" : "Comparing your revision",
                () -> previous == null ? controller.review(submission, assignedTopic, null, useSharedDemo)
                        : controller.revise(submission, previous, null, useSharedDemo), report -> {
                    if (generation != sessionGeneration) { return; }
                    lastReport = report;
                    feedback.showReport(report);
                    revision.setText(editor.getText());
                    revision.setCaretPosition(0);
                    pages.show(body, "feedback");
                });
    }

    private JPanel topicControls() {
        ButtonGroup modes = new ButtonGroup();
        modes.add(topicMode);
        modes.add(freeMode);
        topicMode.setName("essay.topicMode");
        freeMode.setName("essay.freeMode");
        topicMode.setOpaque(false);
        freeMode.setOpaque(false);
        topicMode.addActionListener(event -> updateMode());
        freeMode.addActionListener(event -> updateMode());
        newTopic.addActionListener(event -> chooseTopic());
        JPanel controls = new JPanel(new BorderLayout());
        controls.setOpaque(false);
        controls.add(Ui.row(topicMode, freeMode), BorderLayout.WEST);
        controls.add(newTopic, BorderLayout.EAST);

        topic.setName("essay.topic");
        topic.setRows(2);
        topic.setColumns(0);
        topic.getAccessibleContext().setAccessibleName("Assigned writing topic");
        topicBox.getViewport().setBackground(Ui.TINT);
        topicBox.setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));
        topicBox.setBackground(Ui.TINT);
        JPanel header = new JPanel(new BorderLayout(0, 7));
        header.setOpaque(false);
        header.add(controls, BorderLayout.NORTH);
        header.add(topicBox, BorderLayout.CENTER);
        return header;
    }

    private void chooseTopic() {
        topic.setText(controller.newTopic(topic.getText()));
        topic.setCaretPosition(0);
        lastReport = null;
    }

    private void updateMode() {
        if (lastReport != null && (lastReport.topic == null) != freeMode.isSelected()) { lastReport = null; }
        refresh();
    }

    private static JPanel row() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 3));
        row.setOpaque(false);
        return row;
    }

    void clear() {
        sessionGeneration++;
        demoConsent.setSelected(false);
        lastReport = null;
        revision.setText("");
        draft.setText("");
        topic.setText("");
        topicMode.setSelected(true);
        feedback.clear();
        pages.show(body, "draft");
    }

    @Override public void refresh() {
        boolean guided = topicMode.isSelected();
        if (guided && topic.getText().isEmpty()) { chooseTopic(); }
        topicBox.setVisible(guided);
        newTopic.setVisible(guided);
        rubric.setText(guided ? "Topic relevance counts for 20 of 100 points." : "Four writing scores, 25 points each.");
        revalidate();
        repaint();
    }
}
