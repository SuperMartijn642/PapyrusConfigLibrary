package com.supermartijn642.papyrus.api.value;

/**
 * A range of numbers, both ends included. Written as {@code {min = 0.5, max = 2.0}}.
 */
public record DoubleRange(double min, double max) {

    public DoubleRange{
        if(!(min <= max))
            throw new IllegalArgumentException("Minimum " + min + " is larger than maximum " + max + "!");
    }

    public boolean contains(double value){
        return value >= this.min && value <= this.max;
    }

    public double clamp(double value){
        return Math.max(this.min, Math.min(this.max, value));
    }
}
