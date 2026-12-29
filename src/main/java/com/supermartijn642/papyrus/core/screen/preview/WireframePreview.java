package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.Objects;
import java.util.function.DoubleSupplier;

/**
 * The outline of a box or sphere in blocks around one block, scaled to fit: a bigger shape shows a smaller block. It has
 * no perspective; lines at the back are darker.
 */
public final class WireframePreview extends PreviewWidget {

    private static final int RESIZE_MILLIS = 180;
    private static final int CIRCLE_STEPS = 28;
    /**
     * Boxes wider than this show no grid on their floor.
     */
    private static final int MAXIMUM_GRID = 24;

    private final DoubleSupplier[] sizes;
    private final boolean sphere;
    private final AnimatedValue[] shown = new AnimatedValue[3];
    private final Spin spin = new Spin(Math.PI / 5, 0.5);
    // Set while drawing
    private double centerX, centerY, scale, reach, sinTurn, cosTurn, sinTilt, cosTilt;

    private WireframePreview(boolean sphere, DoubleSupplier... sizes){
        this.sphere = sphere;
        this.sizes = sizes;
        for(DoubleSupplier size : sizes)
            Objects.requireNonNull(size);
    }

    public static WireframePreview box(DoubleSupplier sizeX, DoubleSupplier sizeY, DoubleSupplier sizeZ){
        return new WireframePreview(false, sizeX, sizeY, sizeZ);
    }

    public static WireframePreview sphere(DoubleSupplier radius){
        return new WireframePreview(true, radius, radius, radius);
    }

    private double size(int axis, AnimationClock clock){
        float target = (float)Math.max(0, this.sizes[axis].getAsDouble());
        if(this.shown[axis] == null)
            this.shown[axis] = new AnimatedValue(target, RESIZE_MILLIS, false);
        this.shown[axis].set(target, clock);
        return this.shown[axis].get(clock);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        AnimationClock clock = context.getClock();
        this.spin.update(clock);
        double x = this.size(0, clock), y = this.size(1, clock), z = this.size(2, clock);
        // Never smaller than the block in the centre
        this.reach = Math.max(0.9, this.sphere ? x : Math.sqrt(x * x + y * y + z * z) / 2);
        this.centerX = bounds.x() + bounds.width() / 2.0;
        this.centerY = bounds.y() + bounds.height() / 2.0;
        this.scale = Math.min(bounds.width(), bounds.height()) * 0.49 / this.reach;
        this.sinTurn = Math.sin(this.spin.getTurn());
        this.cosTurn = Math.cos(this.spin.getTurn());
        this.sinTilt = Math.sin(this.spin.getTilt());
        this.cosTilt = Math.cos(this.spin.getTilt());

        if(!this.sphere)
            this.floor(context, x, y, z);
        this.box(context, 1, 1, 1, Theme.TEXT, 1);
        if(this.sphere)
            this.sphere(context, x);
        else
            this.box(context, x, y, z, Theme.ACCENT, 1);
    }

    private void floor(DrawContext context, double sizeX, double sizeY, double sizeZ){
        // Lines closer together than this run into each other
        if(sizeX > MAXIMUM_GRID || sizeZ > MAXIMUM_GRID || this.scale < 3)
            return;
        double y = -sizeY / 2, halfX = sizeX / 2, halfZ = sizeZ / 2;
        int colour = Shapes.withAlpha(Theme.ACCENT, 0.3f);
        for(double x = -halfX + 1; x < halfX - 0.01; x++)
            this.edge(context, x, y, -halfZ, x, y, halfZ, colour, 1);
        for(double z = -halfZ + 1; z < halfZ - 0.01; z++)
            this.edge(context, -halfX, y, z, halfX, y, z, colour, 1);
    }

    private void box(DrawContext context, double sizeX, double sizeY, double sizeZ, int colour, float thickness){
        double x = sizeX / 2, y = sizeY / 2, z = sizeZ / 2;
        for(int a = -1; a <= 1; a += 2){
            for(int b = -1; b <= 1; b += 2){
                this.edge(context, -x, a * y, b * z, x, a * y, b * z, colour, thickness);
                this.edge(context, a * x, -y, b * z, a * x, y, b * z, colour, thickness);
                this.edge(context, a * x, b * y, -z, a * x, b * y, z, colour, thickness);
            }
        }
    }

    private void sphere(DrawContext context, double radius){
        int faint = Shapes.withAlpha(Theme.ACCENT, 0.55f);
        double previousSin = 0, previousCos = 1;
        for(int step = 1; step <= CIRCLE_STEPS; step++){
            double angle = Math.PI * 2 * step / CIRCLE_STEPS;
            double sin = Math.sin(angle), cos = Math.cos(angle);
            double x1 = previousCos * radius, y1 = previousSin * radius, x2 = cos * radius, y2 = sin * radius;
            this.edge(context, x1, 0, y1, x2, 0, y2, Theme.ACCENT, 1);
            this.edge(context, x1, y1, 0, x2, y2, 0, faint, 1);
            this.edge(context, 0, x1, y1, 0, x2, y2, faint, 1);
            for(int side = -1; side <= 1; side += 2){
                double height = side * radius * 0.6;
                this.edge(context, x1 * 0.8, height, y1 * 0.8, x2 * 0.8, height, y2 * 0.8, faint, 1);
            }
            previousSin = sin;
            previousCos = cos;
        }
    }

    /**
     * Draws a line between two points relative to the centre, in blocks with y up.
     */
    private void edge(DrawContext context, double x1, double y1, double z1, double x2, double y2, double z2, int colour, float thickness){
        double depth1 = this.depth(x1, y1, z1), depth2 = this.depth(x2, y2, z2);
        // From 0 at the back to 1 at the front
        float near = (float)Math.max(0, Math.min(1, ((depth1 + depth2) / 2 / this.reach + 1) / 2));
        context.line(this.screenX(x1, z1), this.screenY(x1, y1, z1), this.screenX(x2, z2), this.screenY(x2, y2, z2), thickness,
            Shapes.withAlpha(colour, 0.35f + 0.65f * near));
    }

    private float screenX(double x, double z){
        return (float)(this.centerX + (x * this.cosTurn + z * this.sinTurn) * this.scale);
    }

    private float screenY(double x, double y, double z){
        double back = z * this.cosTurn - x * this.sinTurn;
        return (float)(this.centerY - (y * this.cosTilt - back * this.sinTilt) * this.scale);
    }

    private double depth(double x, double y, double z){
        double back = z * this.cosTurn - x * this.sinTurn;
        return y * this.sinTilt + back * this.cosTilt;
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(!input.isLeft() || !this.isHovered(input.x(), input.y()))
            return false;
        this.spin.startDrag();
        return true;
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        return this.spin.drag(dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        return this.spin.endDrag();
    }

    @Override
    public boolean isFocusable(){
        return this.isVisible();
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(!this.isFocused() || input.hasControl() || input.hasAlt() || input.hasShift())
            return false;
        if(input.is(Keys.LEFT) || input.is(Keys.RIGHT))
            this.spin.turnBy(input.is(Keys.LEFT) ? -Spin.KEY_STEP : Spin.KEY_STEP, 0);
        else if(input.is(Keys.UP) || input.is(Keys.DOWN))
            this.spin.turnBy(0, input.is(Keys.UP) ? -Spin.KEY_STEP : Spin.KEY_STEP);
        else
            return false;
        return true;
    }

    @Override
    public void narrate(Narration narration){
        narration.usage(Message.translatable("papyrus.widget.usage.turn_tilt", "Arrow keys turn and tilt it"));
    }
}
