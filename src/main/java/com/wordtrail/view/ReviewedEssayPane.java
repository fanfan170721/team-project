package com.wordtrail.view;

import com.wordtrail.adapter.EssayReviewReport;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.util.List;
import javax.swing.JTextPane;
import javax.swing.border.EmptyBorder;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultEditorKit;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.JTextComponent;
import javax.swing.text.Position;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.text.View;

/** Displays plain learner text as submitted. All markup is applied to document positions. */
final class ReviewedEssayPane extends JTextPane {
    private static final String TITLE = "Your submitted draft\n";
    private static final List<EssayReviewReport.Mark> PRIORITY_ORDER = List.of(
            EssayReviewReport.Mark.LOW, EssayReviewReport.Mark.MEDIUM, EssayReviewReport.Mark.HIGH);
    private static final Color RED = new Color(193, 36, 52);
    private static final WavyUnderline WAVE = new WavyUnderline();
    private static final Color YELLOW = new Color(255, 231, 106);
    private static final Color GREEN = new Color(170, 231, 161);
    private static final Color BLUE = new Color(177, 216, 252);

    ReviewedEssayPane() {
        setName("essay.feedback");
        setEditable(false);
        setFont(Ui.label("", 16).getFont());
        setForeground(Ui.INK);
        setBackground(Ui.SURFACE);
        setBorder(new EmptyBorder(4, 6, 12, 8));
        getAccessibleContext().setAccessibleName("Submitted essay with corrections, revision priorities and scores");
    }

    void showReport(EssayReviewReport report) {
        clear();
        StyledDocument doc = getStyledDocument();
        try {
            append(doc, TITLE, heading());
            int start = doc.getLength();
            append(doc, report.draft, null);
            // Paint lower priorities first so an overlapping high-priority passage stays yellow.
            for (EssayReviewReport.Mark priority : PRIORITY_ORDER) {
                SimpleAttributeSet fill = highlight(priority);
                for (EssayReviewReport.Passage passage : report.passages) {
                    if (passage.mark == priority) {
                        doc.setCharacterAttributes(start + passage.start, passage.end - passage.start, fill, false);
                    }
                }
            }
            for (EssayReviewReport.Passage passage : report.passages) {
                if (passage.mark == EssayReviewReport.Mark.ERROR) {
                    getHighlighter().addHighlight(start + passage.start, start + passage.end, WAVE);
                }
            }
            append(doc, "\n\n", null);
            SimpleAttributeSet legend = new SimpleAttributeSet();
            StyleConstants.setForeground(legend, Ui.MUTED);
            StyleConstants.setFontSize(legend, 13);
            append(doc, "Red wavy underline: spelling or grammar\nRevision priority:  ", legend);
            append(doc, " High ", highlight(EssayReviewReport.Mark.HIGH));
            append(doc, "   ", null);
            append(doc, " Medium ", highlight(EssayReviewReport.Mark.MEDIUM));
            append(doc, "   ", null);
            append(doc, " Low ", highlight(EssayReviewReport.Mark.LOW));
            append(doc, "\n\n", null);
            int details = doc.getLength();
            append(doc, report.feedback, null);
            for (String label : List.of("Practice score", "What improved", "What still needs work",
                    "Topic relevance", "Spelling and grammar", "Revision suggestions")) {
                int index = report.feedback.indexOf(label);
                if (index >= 0) { doc.setCharacterAttributes(details + index, label.length(), heading(), false); }
            }
            setCaretPosition(0);
        } catch (BadLocationException ex) {
            throw new IllegalStateException("Could not display the reviewed essay.", ex);
        }
    }

    void clear() {
        getHighlighter().removeAllHighlights();
        setText("");
        getDocument().putProperty(DefaultEditorKit.EndOfLineStringProperty, "\n");
    }

    private static void append(StyledDocument doc, String text, SimpleAttributeSet style) throws BadLocationException {
        doc.insertString(doc.getLength(), text, style);
    }

    private static SimpleAttributeSet heading() {
        SimpleAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setBold(style, true);
        StyleConstants.setFontSize(style, 18);
        return style;
    }

    private static SimpleAttributeSet highlight(EssayReviewReport.Mark priority) {
        SimpleAttributeSet style = new SimpleAttributeSet();
        switch (priority) {
            case HIGH: StyleConstants.setBackground(style, YELLOW); break;
            case MEDIUM: StyleConstants.setBackground(style, GREEN); break;
            case LOW: StyleConstants.setBackground(style, BLUE); break;
            default: throw new IllegalArgumentException("A revision priority is required.");
        }
        return style;
    }

    /** Swing calls the layer painter separately for each visible text fragment on each wrapped line. */
    private static final class WavyUnderline extends DefaultHighlighter.DefaultHighlightPainter {
        WavyUnderline() { super(RED); }

        @Override public Shape paintLayer(Graphics graphics, int start, int end, Shape bounds,
                                           JTextComponent component, View view) {
            try {
                Shape segment = view.modelToView(start, Position.Bias.Forward, end, Position.Bias.Backward, bounds);
                Rectangle line = segment.getBounds();
                if (line.width <= 0) { return line; }
                Graphics2D canvas = (Graphics2D) graphics.create();
                try {
                    canvas.clip(line);
                    canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    canvas.setStroke(new BasicStroke(1.3f));
                    canvas.setColor(RED);
                    int y = line.y + line.height - 2;
                    Path2D wave = new Path2D.Double();
                    wave.moveTo(line.x, y);
                    for (int x = line.x; x < line.x + line.width; x += 6) {
                        wave.quadTo(x + 1.5, y - 2.5, x + 3, y);
                        wave.quadTo(x + 4.5, y + 2.5, x + 6, y);
                    }
                    canvas.draw(wave);
                } finally { canvas.dispose(); }
                return line;
            } catch (BadLocationException ex) {
                return null;
            }
        }
    }
}
