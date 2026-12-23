package com.supermartijn642.papyrus.api.screen;

/**
 * A rectangle in GUI pixels: the space a widget is given.
 */
public record Rect(int x, int y, int width, int height) {

    public static final Rect EMPTY = new Rect(0, 0, 0, 0);

    public Rect{
        if(width < 0 || height < 0)
            throw new IllegalArgumentException("Width and height must not be negative, got " + width + "x" + height + "!");
    }

    public int right(){
        return this.x + this.width;
    }

    public int bottom(){
        return this.y + this.height;
    }

    public boolean contains(double x, double y){
        return x >= this.x && x < this.x + this.width && y >= this.y && y < this.y + this.height;
    }

    /**
     * The rectangle shrunk by the given amount on every side, never smaller than zero.
     */
    public Rect inset(int amount){
        return this.inset(amount, amount, amount, amount);
    }

    public Rect inset(int left, int top, int right, int bottom){
        return new Rect(this.x + left, this.y + top, Math.max(0, this.width - left - right), Math.max(0, this.height - top - bottom));
    }

    /**
     * The overlap of both rectangles, or {@link #EMPTY} when they don't overlap.
     */
    public Rect intersect(Rect other){
        int x1 = Math.max(this.x, other.x), y1 = Math.max(this.y, other.y);
        int x2 = Math.min(this.right(), other.right()), y2 = Math.min(this.bottom(), other.bottom());
        return x2 <= x1 || y2 <= y1 ? EMPTY : new Rect(x1, y1, x2 - x1, y2 - y1);
    }
}
