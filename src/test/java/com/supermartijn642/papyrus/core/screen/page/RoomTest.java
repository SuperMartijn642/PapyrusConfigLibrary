package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.core.screen.ImageTextMetrics;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * How texts and tables use the room they have.
 */
public class RoomTest {

    private static final String SENTENCE = "alpha beta gamma delta epsilon zeta eta theta iota kappa lambda mu nu xi omicron pi rho sigma tau upsilon";

    @Test
    public void aLongDescriptionContinuesBelowTheEditor() throws IOException{
        TextMetrics text = new ImageTextMetrics();
        List<String> lines = ValueRow.descriptionLines(text, SENTENCE, 100, 200, 1);
        assertEquals(text.wrap(SENTENCE, 100).get(0), lines.get(0));
        for(String line : lines.subList(1, lines.size()))
            assertTrue(text.width(line) <= 200, line);
        assertEquals(SENTENCE, String.join(" ", lines));
    }

    @Test
    public void aLongDescriptionStartsBelowTheEditorWhenLittleFitsBeside() throws IOException{
        TextMetrics text = new ImageTextMetrics();
        assertTrue(ValueRow.startsBelowEditor(text, SENTENCE, 60, 200, 1));
        // Enough room beside the editor, a short text, and an editor that is as tall as the text
        assertFalse(ValueRow.startsBelowEditor(text, SENTENCE, 120, 200, 1));
        assertFalse(ValueRow.startsBelowEditor(text, "A short one.", 60, 200, 1));
        assertFalse(ValueRow.startsBelowEditor(text, SENTENCE, 60, 200, 3));
    }

    @Test
    public void onlyAVeryLongDescriptionIsCut() throws IOException{
        TextMetrics text = new ImageTextMetrics();
        assertEquals(List.of("A short one."), ValueRow.descriptionLines(text, "A short one.", 100, 200, 1));
        List<String> lines = ValueRow.descriptionLines(text, (SENTENCE + " ").repeat(5).strip(), 100, 200, 1);
        assertEquals(4, lines.size());
        assertTrue(lines.get(3).endsWith("..."), lines.get(3));
    }

    @Test
    public void theDetailsScrollFromWholeLineToWholeLine(){
        List<DetailsPane.TextSpan> spans = List.of(new DetailsPane.TextSpan(0, 10), new DetailsPane.TextSpan(12, 22),
            new DetailsPane.TextSpan(24, 34), new DetailsPane.TextSpan(36, 46), new DetailsPane.TextSpan(48, 58));
        assertEquals(List.of(0, 12, 24, 36), DetailsPane.scrollStops(spans, 28));
        assertEquals(List.of(0), DetailsPane.scrollStops(spans, 0));
        // No half line at the bottom
        assertEquals(22, DetailsPane.shownHeight(spans, 0, 58, 30));
        assertEquals(30, DetailsPane.shownHeight(spans, 36, 58, 30));
    }

    @Test
    public void tableColumnsAreEqualUnlessOneNeedsMore(){
        TableRow.Widths widths = TableRow.split(400, 60, new int[]{40, 40}, new int[]{60, 60});
        assertEquals(RowFlattener.TABLE_NAME_WIDTH, widths.name());
        assertArrayEquals(new int[]{150, 150}, widths.columns());

        widths = TableRow.split(300, 100, new int[]{40, 150}, new int[]{58, 168});
        assertArrayEquals(new int[]{50, 150}, widths.columns());
    }

    @Test
    public void longRowNamesOnlyTakeRoomTheColumnsDontNeed(){
        TableRow.Widths widths = TableRow.split(300, 200, new int[]{40, 40}, new int[]{60, 60});
        assertEquals(180, widths.name());
        assertArrayEquals(new int[]{60, 60}, widths.columns());
    }
}
