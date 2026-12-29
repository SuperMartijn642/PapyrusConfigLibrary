package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.core.types.NumberType;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The numbers behind the number editor: whether a slider fits a range, its step and turning slider values back into
 * the type's number class.
 */
public final class NumberLogic {

    /**
     * A slider with more steps than this can't be set precisely: it is only a few dozen pixels wide.
     */
    private static final double MAX_SLIDER_POSITIONS = 2000;
    private static final double MAX_EXACT_LONG = 9007199254740992.0;

    private NumberLogic(){
    }

    public static boolean isInteger(NumberType<?> type){
        return type.getMin() instanceof Integer || type.getMin() instanceof Long;
    }

    /**
     * Whether the type has a range narrow enough for a slider.
     */
    public static boolean wantsSlider(NumberType<?> type){
        if(!type.isBounded())
            return false;
        double min = type.getMin().doubleValue();
        double max = type.getMax().doubleValue();
        // Longs beyond 2^53 can't be told apart as doubles
        if(type.getMin() instanceof Long && (Math.abs(min) > MAX_EXACT_LONG || Math.abs(max) > MAX_EXACT_LONG))
            return false;
        return sliderFits(min, max, sliderStep(type));
    }

    /**
     * Whether a slider can cover the values between the two ends in steps of the given size.
     */
    static boolean sliderFits(double min, double max, double step){
        if(Double.isNaN(min) || Double.isNaN(max) || Double.isInfinite(min) || Double.isInfinite(max))
            return false;
        // Half-bounded ranges keep a huge end, which says nothing about where values are
        return max > min && (max - min) / step <= MAX_SLIDER_POSITIONS && Math.abs(min) < Float.MAX_VALUE && Math.abs(max) < Float.MAX_VALUE;
    }

    /**
     * Whether the steps of a slider are fine enough for the size of a value, usually the default. A decimal number smaller
     * than one step, such as 0.25 with steps of 1, needs typing instead.
     */
    public static boolean stepsReach(NumberType<?> type, Number value){
        double number = value.doubleValue();
        return isInteger(type) || number == 0 || Math.abs(number) >= sliderStep(type)
            || number == type.getMin().doubleValue() || number == type.getMax().doubleValue();
    }

    /**
     * An end of the range as text, or null where the type has none there, such as a range that only has a lowest number.
     */
    public static <N extends Number> String endText(NumberType<N> type, N end){
        double number = end.doubleValue();
        boolean open = end instanceof Integer ? end.intValue() == Integer.MIN_VALUE || end.intValue() == Integer.MAX_VALUE
            : end instanceof Long ? end.longValue() == Long.MIN_VALUE || end.longValue() == Long.MAX_VALUE
            : !(Math.abs(number) < Float.MAX_VALUE);
        return open ? null : type.toText(end);
    }

    /**
     * The step of a slider: 1 for whole numbers, else a power of ten that gives about a hundred to a thousand positions.
     */
    public static double sliderStep(NumberType<?> type){
        if(isInteger(type))
            return 1;
        return decimalStep(type.getMax().doubleValue() - type.getMin().doubleValue());
    }

    static double decimalStep(double range){
        double raw = range / 100;
        if(!(raw > 0) || Double.isInfinite(raw))
            return 1;
        double step = Math.pow(10, Math.floor(Math.log10(raw)));
        return Math.min(step, 1);
    }

    /**
     * The number of digits after the decimal point that a step needs.
     */
    public static int decimals(double step){
        if(step >= 1)
            return 0;
        return Math.min(12, (int)Math.ceil(-Math.log10(step) - 1e-9));
    }

    /**
     * Shows the value with as many decimals as the step has.
     */
    public static String format(double value, double step){
        int decimals = decimals(step);
        if(decimals == 0)
            return Long.toString(Math.round(value));
        return BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP).toPlainString();
    }

    /**
     * The value moved by an amount, kept inside the range of the type.
     */
    public static Number offset(NumberType<?> type, Number value, double amount){
        Number min = type.getMin();
        Number max = type.getMax();
        if(min instanceof Integer){
            long sum = value.longValue() + Math.round(amount);
            return (int)Math.max(min.intValue(), Math.min(max.intValue(), sum));
        }
        if(min instanceof Long){
            long start = value.longValue(), change = Math.round(amount);
            long sum = start + change;
            // Past either end of the longs the sum wraps around
            if(((start ^ sum) & (change ^ sum)) < 0)
                sum = change > 0 ? Long.MAX_VALUE : Long.MIN_VALUE;
            return Math.max(min.longValue(), Math.min(max.longValue(), sum));
        }
        if(!Double.isFinite(value.doubleValue()))
            return value;
        // Added as decimals, so 0.1 and 0.2 don't make 0.30000000000000004
        double sum = new BigDecimal(value.toString()).add(BigDecimal.valueOf(amount)).doubleValue();
        sum = Math.max(min.doubleValue(), Math.min(max.doubleValue(), sum));
        if(min instanceof Float)
            return (float)sum;
        return sum;
    }

    /**
     * The lowest number a control for the type goes down to: a special number at that end is left out.
     */
    public static <N extends Number> N normalMin(NumberType<N> type){
        N min = type.getMin();
        //noinspection unchecked
        return type.isSpecial(min) ? (N)offset(type, min, sliderStep(type)) : min;
    }

    /**
     * The highest number a control for the type goes up to: a special number at that end is left out.
     */
    public static <N extends Number> N normalMax(NumberType<N> type){
        N max = type.getMax();
        //noinspection unchecked
        return type.isSpecial(max) ? (N)offset(type, max, -sliderStep(type)) : max;
    }

    /**
     * Like {@link #offset(NumberType, Number, double)}, but never lands on the special number of the type: it's stepped
     * over, and where there's nothing beyond it the value stops before it.
     */
    public static <N extends Number> N offsetNormal(NumberType<N> type, N value, double amount){
        //noinspection unchecked
        N next = (N)offset(type, value, amount);
        if(!type.isSpecial(next))
            return next;
        //noinspection unchecked
        N beyond = (N)offset(type, next, Math.copySign(sliderStep(type), amount));
        if(!type.isSpecial(beyond))
            return beyond;
        // The special number is at this end of the range
        N end = amount < 0 ? normalMin(type) : normalMax(type);
        return amount < 0 == value.doubleValue() < end.doubleValue() ? value : end;
    }

    /**
     * Turns a slider value into the number class of the type, rounded to the step and kept inside the range.
     */
    public static Number convert(NumberType<?> type, double value, double step){
        Number min = type.getMin();
        Number max = type.getMax();
        double clamped = Math.max(min.doubleValue(), Math.min(max.doubleValue(), value));
        if(min instanceof Integer){
            int rounded = (int)Math.max(min.intValue(), Math.min(max.intValue(), Math.round(clamped)));
            return rounded;
        }
        if(min instanceof Long){
            // Large longs lose precision as doubles, so the rounded value can cross an end of the range
            return Math.max(min.longValue(), Math.min(max.longValue(), Math.round(clamped)));
        }
        if(Double.isNaN(clamped))
            clamped = min.doubleValue();
        double rounded = BigDecimal.valueOf(clamped).setScale(decimals(step), RoundingMode.HALF_UP).doubleValue();
        // Rounding to the step can push a value past an end that has more decimals than the step
        rounded = Math.max(min.doubleValue(), Math.min(max.doubleValue(), rounded));
        if(min instanceof Float)
            return (float)rounded;
        return rounded;
    }
}
