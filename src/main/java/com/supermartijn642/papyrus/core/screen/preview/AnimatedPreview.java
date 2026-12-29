package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.AnimationMode;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.preview.TimedPainter;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.Objects;
import java.util.function.IntSupplier;

/**
 * An animation over a thin line that shows how far it is, with a button that pauses it. Clicking or dragging the line, or
 * Left and Right, jump through it; Space pauses and plays.
 */
public final class AnimatedPreview extends PreviewWidget {

    /**
     * The height at the bottom that the button and the line take.
     */
    static final int STRIP = 10;
    private static final int BUTTON_WIDTH = 12;
    private static final int LINE = 2, THICK_LINE = 4;
    /**
     * How much of the length Left and Right skip.
     */
    private static final int STEPS = 20, MINIMUM_STEP = 50;

    private final int height;
    private final IntSupplier length, stillMoment;
    private final TimedPainter painter;
    private final Playback playback = new Playback();
    private final AnimatedValue thickness = new AnimatedValue(LINE, 120, false);

    public AnimatedPreview(int height, IntSupplier length, IntSupplier stillMoment, TimedPainter painter){
        this.height = height;
        this.length = Objects.requireNonNull(length);
        this.stillMoment = Objects.requireNonNull(stillMoment);
        this.painter = Objects.requireNonNull(painter);
    }

    @Override
    public int getPreferredHeight(int width){
        return this.height;
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        this.playback.restart();
    }

    private void update(){
        ScreenContext context = this.getContext();
        if(context == null)
            return;
        AnimationClock clock = context.getClock();
        this.playback.setLength(this.length.getAsInt());
        this.playback.follow(clock.getMode() != AnimationMode.ON, this.stillMoment.getAsInt());
        this.playback.update(clock.getMillis());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.update();
        Rect bounds = this.getBounds();
        this.painter.draw(context, new Rect(bounds.x(), bounds.y(), bounds.width(), Math.max(0, bounds.height() - STRIP)), this.playback.getTime());

        boolean keyboard = this.isFocused() && this.getContext() != null && this.getContext().isKeyboardFocus();
        boolean overStrip = this.isHovered(mouseX, mouseY) && mouseY >= bounds.bottom() - STRIP;
        boolean overButton = overStrip && mouseX < this.lineStart() - 2;
        int middle = bounds.bottom() - STRIP / 2;

        // Pause bars while it plays, a triangle while it stands
        int colour = overButton || keyboard ? Theme.TEXT : Theme.TEXT_MUTED;
        int left = bounds.x() + 3, top = middle - 3;
        if(this.playback.isPaused()){
            for(int i = 0; i < 4; i++)
                context.fill(left + i, top + i, 1, 7 - 2 * i, colour);
        }else{
            context.fill(left, top, 2, 7, colour);
            context.fill(left + 3, top, 2, 7, colour);
        }

        this.thickness.set(overStrip && !overButton || this.playback.isHeld() || keyboard ? THICK_LINE : LINE, context.getClock());
        int thickness = Math.round(this.thickness.get(context.getClock()));
        int start = this.lineStart(), width = this.lineWidth();
        int y = middle - thickness / 2;
        Shapes.round(context, start, y, width, thickness, thickness / 2, Theme.TRACK_OFF);
        Shapes.round(context, start, y, Math.round(width * this.playback.getProgress()), thickness, thickness / 2, Theme.ACCENT);
    }

    private int lineStart(){
        return this.getBounds().x() + BUTTON_WIDTH + 2;
    }

    private int lineWidth(){
        return Math.max(1, this.getBounds().right() - 4 - this.lineStart());
    }

    private void seekTo(double x){
        this.playback.seek(Math.round((x - this.lineStart()) / this.lineWidth() * this.playback.getLength()));
    }

    @Override
    public boolean isFocusable(){
        return this.isVisible();
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(!input.isLeft() || !this.isHovered(input.x(), input.y()) || input.y() < this.getBounds().bottom() - STRIP)
            return false;
        this.update();
        if(input.x() < this.lineStart() - 2){
            this.playback.toggle();
            if(this.getContext() != null)
                this.getContext().playClickSound();
        }else{
            this.playback.hold();
            this.seekTo(input.x());
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        if(!this.playback.isHeld())
            return false;
        this.seekTo(input.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        if(!this.playback.isHeld())
            return false;
        this.playback.release();
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(!this.isFocused())
            return false;
        this.update();
        long step = Math.max(MINIMUM_STEP, this.playback.getLength() / STEPS);
        if(input.isActivate())
            this.playback.toggle();
        else if(input.is(Keys.LEFT))
            this.playback.seek(this.playback.getTime() - step);
        else if(input.is(Keys.RIGHT))
            this.playback.seek(this.playback.getTime() + step);
        else
            return false;
        return true;
    }

    @Override
    public void narrate(Narration narration){
        narration.title(this.playback.isPaused() ? Message.translatable("papyrus.preview.paused", "Paused")
            : Message.translatable("papyrus.preview.playing", "Playing"));
        narration.usage(Message.translatable("papyrus.widget.usage.playback", "Space plays or pauses, Left and Right skip"));
    }
}
