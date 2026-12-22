package com.supermartijn642.papyrus.api.value;

/**
 * A range of whole numbers, both ends included. Written as {@code {min = 1, max = 11}}.
 */
public record IntRange(int min, int max) {

    public IntRange{
        if(min > max)
            throw new IllegalArgumentException("Minimum " + min + " is larger than maximum " + max + "!");
    }

    public boolean contains(int value){
        return value >= this.min && value <= this.max;
    }

    public int clamp(int value){
        return Math.max(this.min, Math.min(this.max, value));
    }
}
