package com.supermartijn642.papyrus.api.screen;

/**
 * A number that eases towards its target over a short time: a toggle's knob, a section's height, a fade. Follows the
 * player's {@link AnimationMode}: with animations off it jumps, with reduced animations only fades move.
 */
public final class AnimatedValue {

    private final int durationMillis;
    private final boolean fade;
    private float start, target;
    private long startMillis = -1;

    /**
     * @param initial        the starting value, without animation
     * @param durationMillis how long a change takes, normally 100 to 200
     * @param fade           whether this is a fade (opacity), which still animates with reduced animations
     */
    public AnimatedValue(float initial, int durationMillis, boolean fade){
        this.start = initial;
        this.target = initial;
        this.durationMillis = durationMillis;
        this.fade = fade;
    }

    /**
     * Starts moving to the target from the current position.
     */
    public void set(float target, AnimationClock clock){
        if(!this.animates(clock) || this.durationMillis <= 0){
            this.jump(target);
            return;
        }
        if(target == this.target)
            return;
        this.start = this.get(clock);
        this.target = target;
        this.startMillis = clock.getMillis();
    }

    /**
     * Moves to the target without animation.
     */
    public void jump(float target){
        this.start = target;
        this.target = target;
        this.startMillis = -1;
    }

    /**
     * The current value, eased out.
     */
    public float get(AnimationClock clock){
        if(this.startMillis < 0 || !this.animates(clock))
            return this.target;
        float progress = this.getProgress(clock);
        if(progress >= 1)
            return this.target;
        float inverse = 1 - progress;
        float eased = 1 - inverse * inverse * inverse;
        return this.start + (this.target - this.start) * eased;
    }

    public float getTarget(){
        return this.target;
    }

    public boolean isMoving(AnimationClock clock){
        return this.startMillis >= 0 && this.start != this.target && this.animates(clock) && this.getProgress(clock) < 1;
    }

    private boolean animates(AnimationClock clock){
        AnimationMode mode = clock.getMode();
        return mode == AnimationMode.ON || (mode == AnimationMode.REDUCED && this.fade);
    }

    private float getProgress(AnimationClock clock){
        if(this.durationMillis <= 0)
            return 1;
        float progress = (float)(clock.getMillis() - this.startMillis) / this.durationMillis;
        return Math.max(0, progress);
    }

    public int getDurationMillis(){
        return this.durationMillis;
    }

    public boolean isFade(){
        return this.fade;
    }
}
