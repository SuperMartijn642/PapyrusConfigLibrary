package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.Objects;
import java.util.function.IntSupplier;

/**
 * A swatch of a colour, over a checkerboard where it's transparent.
 */
public final class ColourPreview extends PreviewWidget {

    private static final int HEIGHT = 48;
    private static final int SQUARE = 6;
    private static final int LIGHT = 0xFFB8BCC4, DARK = 0xFF80858F;

    private final IntSupplier colour;

    public ColourPreview(IntSupplier colour){
        this.colour = Objects.requireNonNull(colour);
    }

    @Override
    public int getPreferredHeight(int width){
        return HEIGHT;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect area = this.getBounds();
        int colour = this.colour.getAsInt();
        if(colour >>> 24 < 255){
            Shapes.round(context, area, Theme.RADIUS, LIGHT);
            for(int row = 0; row * SQUARE < area.height(); row++){
                for(int column = row % 2; column * SQUARE < area.width(); column += 2){
                    Rect square = new Rect(area.x() + column * SQUARE, area.y() + row * SQUARE, SQUARE, SQUARE).intersect(area);
                    // The corners stay round
                    boolean corner = (row == 0 || square.bottom() == area.bottom()) && (column == 0 || square.right() == area.right());
                    if(corner)
                        square = square.inset(2);
                    context.fill(square.x(), square.y(), square.width(), square.height(), DARK);
                }
            }
        }
        Shapes.round(context, area, Theme.RADIUS, colour);
    }
}
