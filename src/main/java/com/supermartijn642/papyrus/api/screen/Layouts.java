package com.supermartijn642.papyrus.api.screen;

import com.supermartijn642.papyrus.core.screen.layout.LayoutsImpl;

/**
 * The built-in layouts.
 */
public final class Layouts {

    private Layouts(){
    }

    /**
     * Children below each other, each as wide as the area and as high as it needs.
     */
    public static Layout column(int gap){
        return LayoutsImpl.column(gap);
    }

    /**
     * Children next to each other, as high as the area. Each child gets its preferred width; space left over goes to the
     * children with a grow weight above zero, in proportion, and children with weight zero shrink to their minimum
     * width first when space is short.
     *
     * @param growWeights one weight per child, by index; children past the end have weight 0
     */
    public static Layout row(int gap, int... growWeights){
        return LayoutsImpl.row(gap, growWeights);
    }

    /**
     * Children in a grid of equal columns, filled row by row.
     */
    public static Layout grid(int columns, int gapX, int gapY){
        return LayoutsImpl.grid(columns, gapX, gapY);
    }

    /**
     * Every child gets the whole area, drawn over each other in order.
     */
    public static Layout stack(){
        return LayoutsImpl.stack();
    }

    /**
     * Another layout inside a margin.
     */
    public static Layout padded(Layout layout, int left, int top, int right, int bottom){
        return LayoutsImpl.padded(layout, left, top, right, bottom);
    }
}
