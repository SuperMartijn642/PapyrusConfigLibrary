package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.core.screen.widget.Interaction;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.TextField;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import com.supermartijn642.papyrus.core.screen.widget.WidgetText;

/**
 * A chip with a rounded swatch and the colour's hex text. Clicking it opens a small popup next to it with swatches, a hue
 * bar, a slider per channel and a hex field.
 */
public class ColourEditor extends EditorWidget<Integer> {

    private final boolean alpha;
    private final Chip chip;
    private ColourPopup popup;

    public ColourEditor(EditorContext<Integer> editContext, boolean alpha){
        super(editContext, Layouts.stack());
        this.alpha = alpha;
        this.chip = this.add(new Chip());
        this.chip.setEnabled(editContext.isEditable());
        this.chip.show(editContext.getValue());
    }

    private int normalize(int colour){
        return this.alpha ? colour : colour | 0xFF000000;
    }

    private void open(){
        ScreenContext screen = this.getContext();
        if(screen == null || this.popup != null && this.popup.isAttached())
            return;
        this.startGroup();
        this.popup = new ColourPopup(this.editContext, this.alpha, this.chip, this::apply, this::refresh, this::close);
        screen.openLayer(this.popup);
    }

    private void apply(int colour){
        this.editContext.setValue(colour);
        this.refresh(colour);
    }

    private void refresh(int colour){
        this.chip.show(colour);
        if(this.popup != null)
            this.popup.showValue(colour);
    }

    private void close(){
        if(this.popup != null){
            ColourPopup closing = this.popup;
            this.popup = null;
            if(closing.getContext() != null)
                closing.getContext().closeLayer(closing);
        }
        this.stopGroup();
    }

    @Override
    public void showValue(Integer value){
        this.refresh(value);
    }

    @Override
    public void detach(){
        this.close();
        super.detach();
    }

    private final class Chip extends WidgetBase {

        private static final int WIDTH = 64;
        private static final int SWATCH_SIZE = 12;
        private static final int TEXT_OFFSET = 18;
        private static final int RIGHT_PADDING = 4;

        private final Interaction interaction = new Interaction();
        private int colour;
        private String hex = "";

        private void show(int colour){
            this.colour = ColourEditor.this.normalize(colour);
            this.hex = ColourEditor.this.editContext.getType().toText(colour);
        }

        @Override
        public boolean isFocusable(){
            return this.isVisible() && this.isEnabled();
        }

        @Override
        public int getPreferredWidth(){
            String widest = ColourEditor.this.alpha ? "#DDDDDDDD" : "#DDDDDD";
            ScreenContext context = this.getContext();
            int text = context == null ? widest.length() * 6 : context.getText().width(widest);
            return Math.max(WIDTH, TEXT_OFFSET + text + RIGHT_PADDING);
        }

        @Override
        public int getPreferredHeight(int width){
            return Theme.BUTTON_HEIGHT;
        }

        @Override
        public boolean mouseClicked(MouseInput input, boolean doubleClick){
            if(!input.isLeft() || !this.isHovered(input.x(), input.y()))
                return false;
            ScreenContext context = this.getContext();
            if(this.isEnabled() && context != null){
                context.setFocus(this);
                context.playClickSound();
                this.activate();
            }
            return true;
        }

        @Override
        public boolean keyPressed(KeyInput input){
            if(!this.isEnabled() || !this.isFocused() || !input.isActivate())
                return false;
            this.activate();
            return true;
        }

        private void activate(){
            this.interaction.press(this);
            ColourEditor.this.open();
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            Rect bounds = this.getBounds();
            ScreenContext screen = this.getContext();
            boolean enabled = this.isEnabled();
            boolean keyboard = this.isFocused() && screen != null && screen.isKeyboardFocus();
            this.interaction.update(context, enabled && (this.isHovered(mouseX, mouseY) || keyboard));
            float hover = this.interaction.hover();
            String invalid = ColourEditor.this.editContext.getInvalidText();
            boolean wrong = invalid != null || !ColourEditor.this.editContext.getProblems().isEmpty();

            Shapes.pushScale(context, bounds, this.interaction.scale());
            Shapes.round(context, bounds, Theme.RADIUS, Shapes.mix(Theme.WELL, Theme.WELL_HOVER, hover));
            int grow = Math.round(hover);
            int size = SWATCH_SIZE + 2 * grow;
            int swatchX = bounds.x() + 2 - grow, swatchY = bounds.y() + (bounds.height() - size) / 2;
            // A grey backdrop shows how see-through a colour with alpha is
            if(this.colour >>> 24 != 0xFF)
                Shapes.round(context, swatchX, swatchY, size, size, 3, 0xFF808080);
            Shapes.round(context, swatchX, swatchY, size, size, 3, this.colour);
            String text = context.getText().shorten(invalid != null ? invalid : this.hex, bounds.width() - TEXT_OFFSET - RIGHT_PADDING);
            int textX = bounds.right() - RIGHT_PADDING - context.getText().width(text);
            context.text(text, textX, bounds.y() + (bounds.height() - (context.getText().lineHeight() - 1)) / 2,
                wrong ? Theme.TEXT_INVALID : enabled ? Theme.TEXT : Theme.TEXT_DISABLED, false);
            if(wrong)
                TextField.underline(context, bounds, 1, Theme.TEXT_INVALID);
            if(keyboard)
                Shapes.ring(context, bounds, Theme.RADIUS, Theme.FOCUS_OUTLINE);
            context.popTransform();
        }

        @Override
        public void narrate(Narration narration){
            Message title = WidgetText.value(ColourEditor.this.editContext.getName(), Message.literal(this.hex));
            narration.title(this.isEnabled() ? title : WidgetText.disabled(title));
            narration.usage(WidgetText.USAGE_BUTTON);
        }
    }
}
