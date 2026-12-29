package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.ArrowNavigation;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.api.screen.preview.PreviewSound;
import com.supermartijn642.papyrus.core.screen.PapyrusScreens;
import com.supermartijn642.papyrus.core.screen.PlayingSound;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;
import com.supermartijn642.papyrus.core.screen.root.OwnOutline;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import net.minecraft.sounds.SoundEvent;

import java.util.List;

/**
 * A button per sound. A sound plays once when its button is pressed and stops when the preview goes away.
 */
public final class SoundPreview extends ContainerWidget {

    private static final int ROW_HEIGHT = 18, ROW_GAP = 2, COLUMN_GAP = 4;
    private static final int MINIMUM_COLUMN = 70, MAXIMUM_COLUMN = 140;
    private static final int PADDING = 4;
    /**
     * For sounds of which the length isn't known, in case the game doesn't say that they're done.
     */
    private static final long LONGEST_MILLIS = 30000;
    /**
     * The game may take a moment to report a sound as playing.
     */
    private static final long STARTING_MILLIS = 250;

    public SoundPreview(List<PreviewSound> sounds){
        super(new Rows());
        for(PreviewSound sound : sounds)
            this.add(new Row(sound));
        this.setArrowNavigation(ArrowNavigation.VERTICAL);
    }

    private static final class Rows implements Layout {

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return 150;
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return MINIMUM_COLUMN;
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            // Two columns in the wide strip
            int columns = width >= MAXIMUM_COLUMN * 2 && children.size() > 1 ? 2 : 1;
            return Math.min(PreviewWidget.DEFAULT_HEIGHT, height(children.size(), columns) + PADDING * 2);
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            if(children.isEmpty())
                return;
            int columns = 1;
            while(columns < children.size() && height(children.size(), columns) > area.height() && (columns + 1) * MINIMUM_COLUMN <= area.width())
                columns++;
            int width = Math.max(0, Math.min(MAXIMUM_COLUMN, (area.width() - PADDING * 2 - (columns - 1) * COLUMN_GAP) / columns));
            int left = area.x() + (area.width() - columns * width - (columns - 1) * COLUMN_GAP) / 2;
            int top = area.y() + Math.max(0, (area.height() - height(children.size(), columns)) / 2);
            for(int i = 0; i < children.size(); i++)
                children.get(i).setBounds(new Rect(left + i % columns * (width + COLUMN_GAP), top + i / columns * (ROW_HEIGHT + ROW_GAP), width, ROW_HEIGHT));
        }

        private static int height(int sounds, int columns){
            int rows = (sounds + columns - 1) / columns;
            return Math.max(0, rows * (ROW_HEIGHT + ROW_GAP) - ROW_GAP);
        }
    }

    /**
     * A round play button with the sound's name and, while it plays, how far it is.
     */
    private static final class Row extends WidgetBase implements OwnOutline {

        private final PreviewSound sound;
        private PlayingSound playing;
        private long startMillis;
        private boolean cut;

        private Row(PreviewSound sound){
            this.sound = sound;
        }

        @Override
        public int getPreferredWidth(){
            return MAXIMUM_COLUMN;
        }

        @Override
        public int getPreferredHeight(int width){
            return ROW_HEIGHT;
        }

        @Override
        public boolean isFocusable(){
            return this.isVisible();
        }

        private void play(){
            this.stop();
            ScreenContext context = this.getContext();
            ScreenPlatform platform = PapyrusScreens.getPlatform();
            SoundEvent event = this.sound.getSound().get();
            if(context == null || platform == null || event == null)
                return;
            this.playing = platform.playSound(event, this.sound.getCategory(), (float)this.sound.getVolume().getAsDouble(),
                (float)this.sound.getPitch().getAsDouble());
            this.startMillis = context.getClock().getMillis();
        }

        private void stop(){
            if(this.playing != null)
                this.playing.stop();
            this.playing = null;
        }

        private Message getMutedMessage(){
            ScreenPlatform platform = PapyrusScreens.getPlatform();
            ScreenContext context = this.getContext();
            if(context == null || platform == null || platform.isSoundAudible(this.sound.getCategory()))
                return null;
            String category = this.sound.getCategory().getName();
            return Message.translatable("papyrus.preview.sound.muted", "%s volume is off in the sound options",
                context.getText().translate(Message.translatable("soundCategory." + category, category)));
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            long elapsed = context.getClock().getMillis() - this.startMillis;
            if(this.playing != null){
                int length = this.playing.getLength();
                boolean done = length > 0 ? elapsed >= length || elapsed > STARTING_MILLIS && !this.playing.isPlaying()
                    : elapsed >= LONGEST_MILLIS || elapsed > STARTING_MILLIS && !this.playing.isPlaying();
                if(done)
                    this.playing = null;
            }

            Rect bounds = this.getBounds();
            boolean keyboard = this.isFocused() && this.getContext() != null && this.getContext().isKeyboardFocus();
            boolean muted = this.getMutedMessage() != null || this.sound.getSound().get() == null;
            if(this.isHovered(mouseX, mouseY) || keyboard)
                Shapes.round(context, bounds, Theme.RADIUS, Theme.ROW_HOVER);

            int x = bounds.x() + 2, y = bounds.y() + 2;
            Shapes.round(context, x, y, 14, 14, 7, this.playing != null ? Theme.ACCENT : Theme.TRACK_OFF);
            int icon = this.playing != null ? Theme.TEXT_ON_ACCENT : muted ? Theme.TEXT_DISABLED : Theme.TEXT;
            for(int i = 0; i < 4; i++)
                context.fill(x + 5 + i, y + 3 + i, 1, 7 - 2 * i, icon);

            int textX = x + 18, width = Math.max(0, bounds.right() - 3 - textX);
            String name = context.getText().translate(this.sound.getName());
            String shortened = context.getText().shorten(name, width);
            this.cut = !shortened.equals(name);
            context.text(shortened, textX, bounds.y() + 4, muted ? Theme.TEXT_DISABLED : Theme.TEXT, false);

            if(this.playing != null && this.playing.getLength() > 0){
                float progress = Math.min(1, (float)elapsed / this.playing.getLength());
                Shapes.round(context, textX, bounds.bottom() - 4, width, 2, 1, Theme.TRACK_OFF);
                Shapes.round(context, textX, bounds.bottom() - 4, Math.round(width * progress), 2, 1, Theme.ACCENT);
            }
            if(keyboard)
                Shapes.ring(context, bounds, Theme.RADIUS, Theme.FOCUS_OUTLINE);
        }

        @Override
        public boolean mouseClicked(MouseInput input, boolean doubleClick){
            if(!input.isLeft() || !this.isHovered(input.x(), input.y()))
                return false;
            this.play();
            return true;
        }

        @Override
        public boolean keyPressed(KeyInput input){
            if(!this.isFocused() || !input.isActivate())
                return false;
            this.play();
            return true;
        }

        @Override
        public List<Message> getTooltip(){
            Message muted = this.getMutedMessage();
            if(muted != null)
                return this.cut ? List.of(this.sound.getName(), muted) : List.of(muted);
            return this.cut ? List.of(this.sound.getName()) : List.of();
        }

        @Override
        public void narrate(Narration narration){
            narration.title(this.sound.getName());
            Message muted = this.getMutedMessage();
            if(muted != null)
                narration.hint(muted);
            narration.usage(Message.translatable("papyrus.widget.usage.sound", "Space or Enter plays the sound"));
        }

        @Override
        public void detach(){
            this.stop();
            super.detach();
        }
    }
}
