package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.preview.PreviewPainter;

import java.util.Objects;

/**
 * A preview drawn by a mod's painter.
 */
public final class PainterPreview extends PreviewWidget {

    private final int height;
    private final PreviewPainter painter;

    public PainterPreview(int height, PreviewPainter painter){
        this.height = height;
        this.painter = Objects.requireNonNull(painter);
    }

    @Override
    public int getPreferredHeight(int width){
        return this.height;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.painter.draw(context, this.getBounds());
    }
}
