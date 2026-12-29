package com.supermartijn642.papyrus.api.value;

/**
 * A range of whole numbers, both ends included, with the number inside it that something starts at. Written as
 * {@code {min = 3, max = 11, default = 8}}. A config value's default number is always within its range.
 */
public record IntRangeWithDefault(int min, int max, int defaultValue) {

    public IntRangeWithDefault{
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
