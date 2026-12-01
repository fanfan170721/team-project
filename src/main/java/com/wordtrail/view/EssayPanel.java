package com.wordtrail.view;

import com.wordtrail.adapter.EssayReviewController;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Holds the learner's current prompt, draft and key only for this signed-in session. */
final class EssayPanel extends JPanel implements Refreshable {
    private final CardLayout pages = new CardLayout();
    private final JPanel body = new JPanel(pages);
    private final EssayReviewController controller;
    private final JRadioButton topicMode = new JRadioButton("Topic practice", true);
    private final JRadioButton freeMode = new JRadioButton("Free writing");
    private final JButton newTopic = Ui.button("essay.newTopic", "New topic");
    private final JTextArea topic = Ui.display("");
    private final JScrollPane topicBox = Ui.scroll(topic);
    private final JTextArea draft = Ui.textArea("essay.draft", 6);
    private final JPasswordField key = new JPasswordField(24);
    private final JTextArea feedback = Ui.display("");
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
        JPanel keyRow = row();
        JLabel keyLabel = Ui.label("Gemini API key", 14);
        key.setName("essay.key");
        keyLabel.setLabelFor(key);
        key.getAccessibleContext().setAccessibleName("Gemini API key for this session");
        keyRow.add(keyLabel);
        keyRow.add(key);
        keyRow.add(Ui.muted("Optional if GEMINI_API_KEY is set", 13));
        bottom.add(keyRow);
        JPanel sendRow = row();
        JButton analyze = Ui.primaryButton("essay.submit", "Review with Gemini");
        sendRow.add(analyze);
        sendRow.add(Ui.muted("Sends your draft and any assigned topic to Google.", 13));
        bottom.add(sendRow);
        editor.add(bottom, BorderLayout.SOUTH);
        draft.getDocument().addDocumentListener(new DocumentListener() {
            private void update() { length.setText(draft.getDocument().getLength() + " / 12,000 characters"); }
            public void insertUpdate(DocumentEvent event) { update(); }
            public void removeUpdate(DocumentEvent event) { update(); }
            public void changedUpdate(DocumentEvent event) { update(); }
        });
        analyze.addActionListener(event -> {
            String submission = draft.getText();
            String assignedTopic = topicMode.isSelected() ? topic.getText() : null;
            char[] sessionKey = key.getPassword();
            tasks.run("Reviewing your draft", () -> controller.analyze(submission, assignedTopic, sessionKey), report -> {
                feedback.setText(report);
                feedback.setCaretPosition(0);
                pages.show(body, "feedback");
            });
        });
        JPanel result = Ui.surface(new BorderLayout(0, 10), 18);
        feedback.setName("essay.feedback");
        feedback.setFont(feedback.getFont().deriveFont(16f));
        feedback.getAccessibleContext().setAccessibleName("Practice scores and revision feedback");
        result.add(Ui.scroll(feedback), BorderLayout.CENTER);
        JButton revise = Ui.button("essay.revise", "Revise my draft");
        revise.addActionListener(event -> {
            pages.show(body, "draft");
            draft.requestFocusInWindow();
        });
        result.add(Ui.row(revise), BorderLayout.SOUTH);
        body.add(editor, "draft");
        body.add(result, "feedback");
        page.add(body, BorderLayout.CENTER);
        add(page);
    }

    private JPanel topicControls() {
        ButtonGroup modes = new ButtonGroup();
        modes.add(topicMode);
        modes.add(freeMode);
        topicMode.setName("essay.topicMode");
        freeMode.setName("essay.freeMode");
        topicMode.setOpaque(false);
        freeMode.setOpaque(false);
        topicMode.addActionListener(event -> refresh());
        freeMode.addActionListener(event -> refresh());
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
    }

    private static JPanel row() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 3));
        row.setOpaque(false);
        return row;
    }

    void clear() {
        key.setText("");
        draft.setText("");
        topic.setText("");
        topicMode.setSelected(true);
        feedback.setText("");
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
