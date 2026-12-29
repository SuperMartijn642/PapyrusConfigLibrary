package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * A preview with a line of text below it, on two lines when one isn't enough.
 */
public final class CaptionedPreview extends ContainerWidget {

    private static final int INSET = 4, GAP = 1;

    private final Widget preview;
    private final Supplier<Message> caption;
    private final Below layout;
    private List<String> lines = List.of();
    private Message cut;

    public CaptionedPreview(Widget preview, Supplier<Message> caption){
        this(Objects.requireNonNull(preview), Objects.requireNonNull(caption), new Below());
    }

    private CaptionedPreview(Widget preview, Supplier<Message> caption, Below layout){
        super(layout);
        this.preview = preview;
        this.caption = caption;
        this.layout = layout;
        this.add(preview);
    }

    /**
     * The caption of this preview or of one inside it, or null. The narrator reads it for the setting.
     */
    public static Message captionOf(Widget widget){
        if(widget instanceof CaptionedPreview captioned)
            return captioned.caption.get();
        for(Widget child : widget.getChildren()){
            Message caption = captionOf(child);
            if(caption != null)
                return caption;
        }
        return null;
    }

    @Override
    public int getPreferredWidth(){
        return 150;
    }

    @Override
    public int getPreferredHeight(int width){
        ScreenContext context = this.getContext();
        Message caption = this.caption.get();
        int text = 0;
        if(context != null && caption != null)
            text = Math.min(2, context.getText().wrap(context.getText().translate(caption), Math.max(1, width - INSET * 2)).size())
                * context.getText().lineHeight() + GAP;
        return Math.min(PreviewWidget.DEFAULT_HEIGHT, this.preview.getPreferredHeight(width) + text);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        int lineHeight = context.getText().lineHeight();
        Message caption = this.caption.get();
        this.cut = null;
        this.lines = List.of();
        if(caption != null){
            int width = Math.max(1, bounds.width() - INSET * 2);
            String text = context.getText().translate(caption);
            List<String> wrapped = context.getText().wrap(text, width);
            // A low preview keeps its room for the picture
            int most = bounds.height() < lineHeight * 6 ? 1 : 2;
            if(wrapped.size() <= most)
                this.lines = wrapped;
            else{
                String rest = String.join(" ", wrapped.subList(most - 1, wrapped.size()));
                this.lines = most == 1 ? List.of(context.getText().shorten(rest, width))
                    : List.of(wrapped.get(0), context.getText().shorten(rest, width));
                this.cut = caption;
            }
        }
        this.layout.height = this.lines.isEmpty() ? 0 : this.lines.size() * lineHeight + GAP;
        this.relayout();
        super.render(context, mouseX, mouseY);
        int y = bounds.bottom() - this.layout.height + GAP;
        for(String line : this.lines){
            context.text(line, bounds.x() + (bounds.width() - context.getText().width(line)) / 2, y, Theme.TEXT_MUTED, false);
            y += lineHeight;
        }
    }

    /**
     * The whole text when it was cut.
     */
    @Override
    public List<Message> getTooltip(){
        return this.cut == null ? List.of() : List.of(this.cut);
    }

    private static final class Below implements Layout {

        private int height;

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return 150;
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return 0;
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            return PreviewWidget.DEFAULT_HEIGHT;
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            for(Widget child : children)
                child.setBounds(new Rect(area.x(), area.y(), area.width(), Math.max(0, area.height() - this.height)));
        }
    }
}
