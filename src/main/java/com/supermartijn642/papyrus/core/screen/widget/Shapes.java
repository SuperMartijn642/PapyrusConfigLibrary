package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;

/**
 * The shapes the Papyrus look is made of: rounded rectangles, rings and soft shadows built from plain fills, and colour
 * mixing. No fills overlap, so translucent colours come out even.
 */
public final class Shapes {

    public static final int TOP_LEFT = 1, TOP_RIGHT = 2, BOTTOM_LEFT = 4, BOTTOM_RIGHT = 8;
    public static final int LEFT = TOP_LEFT | BOTTOM_LEFT, RIGHT = TOP_RIGHT | BOTTOM_RIGHT;
    public static final int TOP = TOP_LEFT | TOP_RIGHT, BOTTOM = BOTTOM_LEFT | BOTTOM_RIGHT;
    public static final int ALL = TOP | BOTTOM;

    /**
     * Per radius, how far each row from the edge starts inwards.
     */
    private static final int[][] INSETS = {
        {},
        {1},
        {2, 1},
        {3, 1, 1},
        {4, 2, 1, 1},
        {5, 3, 2, 1, 1},
        {6, 4, 3, 2, 1, 1},
        {7, 5, 3, 2, 2, 1, 1}
    };

    private Shapes(){
    }

    public static void round(DrawContext context, Rect area, int radius, int colour){
        round(context, area.x(), area.y(), area.width(), area.height(), radius, colour, ALL);
    }

    public static void round(DrawContext context, int x, int y, int width, int height, int radius, int colour){
        round(context, x, y, width, height, radius, colour, ALL);
    }

    /**
     * Fills a rectangle of which the given corners are rounded.
     * @param radius  up to 7, less when the rectangle is too small for it
     * @param corners the rounded corners, from the constants in this class
     */
    public static void round(DrawContext context, int x, int y, int width, int height, int radius, int colour, int corners){
        if(width <= 0 || height <= 0 || colour >>> 24 == 0)
            return;
        int[] insets = insets(width, height, radius);
        for(int i = 0; i < insets.length; i++){
            row(context, x, y + i, width, insets[i], corners & TOP_LEFT, corners & TOP_RIGHT, colour);
            row(context, x, y + height - 1 - i, width, insets[i], corners & BOTTOM_LEFT, corners & BOTTOM_RIGHT, colour);
        }
        int middle = height - insets.length * 2;
        if(middle > 0)
            context.fill(x, y + insets.length, width, middle, colour);
    }

    private static void row(DrawContext context, int x, int y, int width, int inset, int left, int right, int colour){
        int from = left != 0 ? inset : 0, to = right != 0 ? inset : 0;
        if(width - from - to > 0)
            context.fill(x + from, y, width - from - to, 1, colour);
    }

    public static void ring(DrawContext context, Rect area, int radius, int colour){
        ring(context, area.x(), area.y(), area.width(), area.height(), radius, colour);
    }

    /**
     * Draws the one pixel edge of a rounded rectangle, inside its bounds.
     */
    public static void ring(DrawContext context, int x, int y, int width, int height, int radius, int colour){
        if(width <= 1 || height <= 1 || colour >>> 24 == 0)
            return;
        int[] insets = insets(width, height, radius);
        if(insets.length == 0){
            context.outline(x, y, width, height, colour);
            return;
        }
        for(int i = 0; i < insets.length; i++){
            // Each row covers the step to the row before it, so the corner has no gaps
            int from = insets[i], length = i == 0 ? width - from * 2 : Math.max(1, insets[i - 1] - from);
            for(int row : new int[]{y + i, y + height - 1 - i}){
                context.fill(x + from, row, length, 1, colour);
                if(i > 0)
                    context.fill(x + width - from - length, row, length, 1, colour);
            }
        }
        int middle = height - insets.length * 2;
        if(middle > 0){
            context.fill(x, y + insets.length, 1, middle, colour);
            context.fill(x + width - 1, y + insets.length, 1, middle, colour);
        }
    }

    /**
     * Draws a soft shadow around and slightly below an area. Call it before drawing the area itself.
     * @param size  how far the shadow reaches, 2 to 8
     * @param alpha how dark each of its layers is, about 0.1
     */
    public static void shadow(DrawContext context, Rect area, int radius, int size, float alpha){
        int colour = withAlpha(0xFF000000, alpha);
        for(int i = size; i > 0; i -= 2)
            round(context, area.x() - i, area.y() - i + 2, area.width() + i * 2, area.height() + i * 2, Math.min(7, radius + i), colour);
    }

    private static int[] insets(int width, int height, int radius){
        return INSETS[Math.max(0, Math.min(Math.min(radius, INSETS.length - 1), Math.min(width, height) / 2))];
    }

    // Colours

    /**
     * The colour a part of the way from one to another, alpha included.
     */
    public static int mix(int from, int to, float amount){
        return Controls.lerpColour(from, to, amount);
    }

    /**
     * The colour with its alpha multiplied.
     */
    public static int withAlpha(int colour, float alpha){
        int a = Math.round((colour >>> 24) * Math.max(0, Math.min(1, alpha)));
        return a << 24 | colour & 0xFFFFFF;
    }

    // Transforms

    /**
     * Scales everything drawn until {@link DrawContext#popTransform()} around the center of an area.
     */
    public static void pushScale(DrawContext context, Rect area, float scale){
        float x = area.x() + area.width() / 2f, y = area.y() + area.height() / 2f;
        context.pushTransform();
        context.translate(x, y);
        context.scale(scale, scale);
        context.translate(-x, -y);
    }

    /**
     * Turns everything drawn until {@link DrawContext#popTransform()} around the center of an area.
     */
    public static void pushRotation(DrawContext context, Rect area, float radians){
        float x = area.x() + area.width() / 2f, y = area.y() + area.height() / 2f;
        context.pushTransform();
        context.translate(x, y);
        context.rotate(radians);
        context.translate(-x, -y);
    }
}
