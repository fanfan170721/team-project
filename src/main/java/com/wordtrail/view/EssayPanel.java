package com.wordtrail.view;

import com.wordtrail.adapter.EssayReviewController;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Keeps the original draft in the current signed-in session until the learner revises or leaves it. */
final class EssayPanel extends JPanel implements Refreshable {
    private final CardLayout pages = new CardLayout();
    private final JPanel body = new JPanel(pages);
    private final JTextArea draft = Ui.textArea("essay.draft", 12);
    private final JPasswordField key = new JPasswordField(24);
    private final JTextArea feedback = Ui.display("");
    private final JLabel length = Ui.muted("0 / 12,000 characters", 13);

    EssayPanel(EssayReviewController controller, UiTasks tasks) {
        super(new BorderLayout());
        JPanel page = Ui.page("Writing practice", "Write an English draft and get spelling, grammar and revision feedback.");
        JPanel editor = Ui.surface(new BorderLayout(0, 10), 18);
        draft.getAccessibleContext().setAccessibleName("English essay draft");
        editor.add(Ui.scroll(draft), BorderLayout.CENTER);
        JPanel bottom = new JPanel();
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.setOpaque(false);
        JPanel info = row();
        info.add(length);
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
        sendRow.add(Ui.muted("Sends this draft to Google. Use a free-tier project key.", 13));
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
            char[] sessionKey = key.getPassword();
            tasks.run("Reviewing your draft", () -> controller.analyze(submission, sessionKey), report -> {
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

    private static JPanel row() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 3));
        row.setOpaque(false);
        return row;
    }

    void clear() {
        key.setText("");
        draft.setText("");
        feedback.setText("");
        pages.show(body, "draft");
    }

    @Override public void refresh() { revalidate(); }
}
