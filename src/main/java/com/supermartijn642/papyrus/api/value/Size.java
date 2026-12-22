package com.supermartijn642.papyrus.api.value;

/**
 * Rows and columns, such as an inventory of 4 rows of 9. Written as {@code "4x9"}.
 */
public record Size(int rows, int columns) {

    public Size{
        if(rows < 1 || columns < 1)
            throw new IllegalArgumentException("Size " + rows + "x" + columns + " must be at least 1x1!");
    }

    public int area(){
        return this.rows * this.columns;
    }

    @Override
    public String toString(){
        return this.rows + "x" + this.columns;
    }
}
