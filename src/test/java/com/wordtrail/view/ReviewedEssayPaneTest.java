package com.wordtrail.view;

import com.wordtrail.adapter.EssayReviewController;
import com.wordtrail.adapter.EssayReviewPresenter;
import com.wordtrail.adapter.EssayReviewReport;
import com.wordtrail.entity.EssayReview;
import com.wordtrail.usecase.EssayReviewInputBoundary;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;
import javax.swing.SwingUtilities;
import javax.swing.text.StyleConstants;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReviewedEssayPaneTest {
    @Test void preservesTheSubmittedTextAndPaintsRealOverlappingMarksAcrossWrappedLines() throws Exception {
        String error = "Our street have many cars and so much traffic every single morning";
        String draft = "  Park & school <here>.\n" + error + ".\nPark. Park.  ";
        EssayReview review = EssayReview.annotated(20, 19, 22, 20,
                List.of(new EssayReview.Correction("Grammar", error, "Our street has heavy traffic.", "Agreement."),
                        new EssayReview.Correction("Spelling", "Park", "Parks", "Ambiguous quotation.")),
                List.of(new EssayReview.Suggestion("Park & school", "low", "Use a full sentence."),
                        new EssayReview.Suggestion("Our street have many cars", "medium", "Give an example."),
                        new EssayReview.Suggestion("many cars", "high", "Explain the effect of traffic."),
                        new EssayReview.Suggestion("", "low", "Develop the conclusion.")), null);
        EssayReviewPresenter presenter = new EssayReviewPresenter();
        EssayReviewController controller = new EssayReviewController(new EssayReviewInputBoundary() {
            public String newTopic(String previousTopic) { throw new UnsupportedOperationException(); }
            public void analyze(String essay, String topic, com.wordtrail.entity.EssayRevisionContext previous,
                                char[] key) { presenter.present(review); }
        }, presenter);
        EssayReviewReport report = controller.review(draft, null, null);
        assertEquals(draft, report.draft);
        assertEquals(4, report.passages.size(), "Repeated and whole-draft quotations have no arbitrary anchor.");
        SwingUtilities.invokeAndWait(() -> {
            ReviewedEssayPane pane = new ReviewedEssayPane();
            pane.showReport(report);
            pane.setSize(250, 1200);
            String text = pane.getText();
            assertTrue(text.startsWith("Your submitted draft\n" + draft + "\n"));
            assertEquals(0, pane.getCaretPosition());
            assertEquals(1, pane.getHighlighter().getHighlights().length);
            assertTrue(text.contains("High priority · “many cars”"));
            assertTrue(text.contains("Develop the conclusion."));
            assertEquals(new Color(177, 216, 252), background(pane, text.indexOf("Park & school")));
            assertEquals(new Color(170, 231, 161), background(pane, text.indexOf("Our street")));
            assertEquals(new Color(255, 231, 106), background(pane, text.indexOf("many cars")));
            BufferedImage image = new BufferedImage(250, 1200, BufferedImage.TYPE_INT_RGB);
            Graphics2D canvas = image.createGraphics();
            try { pane.paint(canvas); } finally { canvas.dispose(); }
            // Count discrete rows of the squiggle; a single unwrapped line paints only one band.
            int redBands = 0;
            boolean previous = false;
            for (int y = 0; y < image.getHeight(); y++) {
                boolean red = false;
                for (int x = 0; x < image.getWidth(); x++) {
                    Color pixel = new Color(image.getRGB(x, y));
                    if (pixel.getRed() > 140 && pixel.getGreen() < 100 && pixel.getBlue() < 110) {
                        red = true;
                        break;
                    }
                }
                if (red && !previous) { redBands++; }
                previous = red;
            }
            assertTrue(redBands >= 2, "Red squiggles should follow the error across lines.");
            pane.clear();
            assertEquals("", pane.getText());
            assertEquals(0, pane.getHighlighter().getHighlights().length);
        });
    }

    private Color background(ReviewedEssayPane pane, int position) {
        return StyleConstants.getBackground(pane.getStyledDocument().getCharacterElement(position).getAttributes());
    }
}
