package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.AnimationMode;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.core.screen.WorldState;
import com.supermartijn642.papyrus.core.screen.editor.Durations;
import com.supermartijn642.papyrus.core.screen.model.Editability;
import com.supermartijn642.papyrus.core.screen.model.SectionNode;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.widget.Icons;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * What the list doesn't show about one value: its preview, description, default when it has another value, why it isn't
 * available, when it applies, who may change it and its problems. Its key and file are at the bottom, out of the way.
 * Without a value it tells about the section at the top of the list.
 * The wide layout shows it beside the list for the selected value; the narrower ones show it in a dialog from the row's
 * info button.
 */
final class DetailsPane extends WidgetBase {

    private static final int INSET = 10;
    private static final int BLOCK_GAP = 6;
    private static final int NOTE_GAP = 4;
    private static final int NOTE_ICON_SIZE = 8, NOTE_ICON_SPACE = 13;
    private static final float SMALL = 0.75f;
    private static final int SLIDE = 8;
    private static final int SCROLL_LINES = 2;
    private static final int CHANGE_MILLIS = 180;
    private static final int PREVIEW_INSET = 4, PREVIEW_GAP = 8;
    private static final int MIN_PREVIEW_HEIGHT = 40, MAX_PREVIEW_HEIGHT = 112;
    /**
     * The part of the panel the preview can take, so that the text keeps some room.
     */
    private static final float MAX_PREVIEW_PART = 0.45f;
    /**
     * With less room for the text than this, the key and file scroll with it instead of staying at the bottom.
     */
    private static final int MIN_TEXT_HEIGHT = 40;
    /**
     * Values with more characters than this don't fit in their editor.
     */
    private static final int LONG_VALUE_LENGTH = 20;
    private static final int SHOWN_VALUE_LENGTH = 200;

    private final ConfigScreenPage page;
    private final ValueEdit<?> fixed;
    private final PreviewHost preview;
    private final AnimatedValue arrival = new AnimatedValue(1, CHANGE_MILLIS, true);
    // The value or section whose text is showing
    private Object shown;
    private boolean drawn;
    private int scroll, contentHeight;
    private List<Integer> stops = List.of(0);
    private Rect textArea = Rect.EMPTY;

    /**
     * Something in the content, at a place relative to its top left.
     */
    private sealed interface Piece permits Line, Mark, Title {

        int y();
    }

    /**
     * One line of text.
     */
    private record Line(String text, int x, int y, int colour, boolean small) implements Piece {
    }

    /**
     * The icon before a note.
     */
    private record Mark(ResourceLocation icon, int y, int colour) implements Piece {
    }

    /**
     * The item or coloured square before the name, of the value or else the section.
     */
    private record Title(ValueEdit<?> edit, SectionNode section, int y, int space) implements Piece {
    }

    private record Content(List<Piece> pieces, int height) {
    }

    /**
     * @param fixed the value to show, or null to follow the page's selected value
     */
    DetailsPane(ConfigScreenPage page, ValueEdit<?> fixed){
        this.page = page;
        this.fixed = fixed;
        this.preview = new PreviewHost(page);
    }

    private ValueEdit<?> getEdit(){
        return this.fixed != null ? this.fixed : this.page.getSelected();
    }

    /**
     * Whether the keyboard is in the preview.
     */
    boolean hasPreviewFocus(){
        return this.preview.hasKeyboardFocus();
    }

    private Content content(TextMetrics text, int width){
        ValueEdit<?> edit = this.getEdit();
        return edit == null ? this.sectionContent(text, width) : this.valueContent(text, width, edit);
    }

    private Content sectionContent(TextMetrics text, int width){
        List<Piece> pieces = new ArrayList<>();
        SectionNode section = this.page.getPanelSection();
        // Above the first header, and in lists without headers, the tab itself is in view
        if(section == null)
            section = this.page.getTabRoot();
        boolean isTab = section.getName() == null;
        int y = title(pieces, text, isTab ? this.page.getTabName() : section.getName(), null, section,
            isTab ? 0 : this.page.getIcons().getSpace(section), width);
        Message description = section.getDescription();
        if(description != null)
            y = write(pieces, text, description, 0, y, width, Theme.TEXT_MUTED);
        y += BLOCK_GAP;
        int settings = section.getAllValues().size(), changed = section.countNotDefault();
        y = write(pieces, text, settings == 1
            ? PageDialogs.text("details.setting", "1 setting")
            : PageDialogs.text("details.settings", "%s settings", settings), 0, y, width, Theme.TEXT_DISABLED);
        if(changed > 0)
            y = note(pieces, text, Theme.ICON_FILTER, Theme.tint(Theme.BLUE), changed == 1
                ? PageDialogs.text("details.differs", "1 differs from its default")
                : PageDialogs.text("details.differ", "%s differ from their default", changed), y, width, Theme.TEXT_MUTED);
        return new Content(pieces, y);
    }

    private Content valueContent(TextMetrics text, int width, ValueEdit<?> edit){
        List<Piece> pieces = new ArrayList<>();
        int y = 0;
        // The dialog has the name as its title
        if(this.fixed == null)
            y = title(pieces, text, this.page.getTitle(edit), edit, null, this.page.getIcons().get(edit).isEmpty() ? 0 : EntryIcons.SPACE, width);
        Message description = edit.getDescription();
        if(description != null)
            y = write(pieces, text, description, 0, y, width, Theme.TEXT_MUTED);

        boolean serverOnly = edit.getEditability() == Editability.SERVER_ONLY;
        if(!serverOnly){
            // Long values are cut off in the list
            String value = RowText.valueText(edit, false, SHOWN_VALUE_LENGTH);
            if(value.length() > LONG_VALUE_LENGTH)
                y = write(pieces, text, Message.literal(value), 0, y + BLOCK_GAP, width, Theme.TEXT);
        }
        if(!serverOnly){
            for(Message hint : Durations.hints(edit.getType(), edit.getValue(), edit.isEditable()))
                y = write(pieces, text, hint, 0, y + BLOCK_GAP, width, Theme.TEXT_MUTED);
        }

        int before = pieces.size(), end = y;
        y += BLOCK_GAP - NOTE_GAP;
        for(Message problem : edit.getProblems())
            y = note(pieces, text, Theme.ICON_WARNING, Theme.TEXT_INVALID, problem, y, width, Theme.TEXT_INVALID);
        // Why it can't be changed now
        Message reason = this.page.getInactiveReason(edit);
        if(reason != null)
            y = note(pieces, text, Theme.ICON_INFO, Theme.tint(Theme.AMBER), reason, y, width, Theme.TEXT);
        Message locked = switch(edit.getEditability()){
            case LOCKED -> PageDialogs.text("locked", "Only the config file can change this");
            case REMOTE -> RowText.setByServer(edit);
            case SERVER_ONLY -> PageDialogs.text("server_only.value", "Set on the server");
            default -> null;
        };
        if(locked != null)
            y = note(pieces, text, Theme.ICON_LOCK, Theme.tint(Theme.CORAL), locked, y, width, Theme.TEXT_MUTED);
        if(edit.isWorld())
            y = note(pieces, text, Theme.ICON_RESET, edit.isSetForWorld() ? Theme.tint(Theme.BLUE) : Theme.TEXT_DISABLED, RowText.worldState(edit),
                y, width, Theme.TEXT_MUTED);
        else if(!serverOnly && edit.isNotDefault())
            y = note(pieces, text, Theme.ICON_RESET, Theme.tint(Theme.BLUE),
                PageDialogs.text("details.default", "Default: %s", RowText.valueText(edit, true)), y, width, Theme.TEXT_MUTED);
        if(RowText.isMarkedForAllWorlds(edit))
            y = note(pieces, text, Theme.ICON_WORLD, Theme.tint(Theme.GREEN), RowText.forAllWorlds(), y, width, Theme.TEXT_MUTED);
        else if(edit.getConfigValue().isWorldValue() && edit.getSession().getWorldState() == WorldState.NONE)
            y = note(pieces, text, Theme.ICON_WORLD, Theme.TEXT_DISABLED, PageDialogs.text("world.default", "A world can have its own value instead of this one"),
                y, width, Theme.TEXT_MUTED);
        y = timing(pieces, text, edit, y, width);
        return new Content(pieces, pieces.size() == before ? end : y);
    }

    /**
     * Adds when the value applies, for values that don't right away.
     *
     * @return the y below it
     */
    private static int timing(List<Piece> pieces, TextMetrics text, ValueEdit<?> edit, int y, int width){
        ApplyTiming timing = edit.getConfigValue().getTiming();
        boolean pending = edit.getPendingValue().isPresent();
        int colour = pending ? Theme.TEXT_CHANGED : Theme.TEXT_MUTED;
        if(edit.isRemote() && timing != ApplyTiming.LIVE)
            return note(pieces, text, Theme.ICON_RESTART, Theme.tint(Theme.AMBER), RowText.serverRestart(pending), y, width, colour);
        if(timing == ApplyTiming.GAME_RESTART)
            return note(pieces, text, Theme.ICON_RESTART, Theme.tint(Theme.AMBER), pending
                ? PageDialogs.text("pending_restart", "Saved, applies after a restart")
                : PageDialogs.text("applies_restart", "Applies after a restart"), y, width, colour);
        if(timing == ApplyTiming.REJOIN)
            return note(pieces, text, Theme.ICON_REJOIN, Theme.tint(Theme.CYAN), pending
                ? PageDialogs.text("pending_rejoin", "Saved, applies after rejoining the world")
                : PageDialogs.text("applies_rejoin", "Applies after rejoining the world"), y, width, colour);
        if(!pending)
            return y;
        return note(pieces, text, Theme.ICON_INFO, Theme.tint(Theme.AMBER),
            PageDialogs.text("details.pending", "A saved value is waiting to apply"), y, width, colour);
    }

    /**
     * The value's key and file, small, below a thin line; empty for sections.
     */
    private Content footer(TextMetrics text, int width){
        List<Piece> pieces = new ArrayList<>();
        ValueEdit<?> edit = this.getEdit();
        if(edit == null)
            return new Content(pieces, 0);
        int smallWidth = (int)(width / SMALL);
        List<String> lines = new ArrayList<>(wrapPath(text, edit.getConfigValue().getPath(), '.', smallWidth));
        String file = RowText.filePath(edit);
        if(file != null)
            lines.addAll(wrapPath(text, edit.isRemote() ? text.translate(PageDialogs.text("details.server_file", "Server: %s", file)) : file, '/', smallWidth));
        int y = BLOCK_GAP;
        for(String line : lines){
            pieces.add(new Line(line, 0, y, Theme.TEXT_DISABLED, true));
            y += Math.round(text.lineHeight() * SMALL) + 1;
        }
        return new Content(pieces, y);
    }

    /**
     * Wraps a path after its separators, and within a part only when that part doesn't fit on a line by itself.
     */
    private static List<String> wrapPath(TextMetrics text, String path, char separator, int width){
        List<String> lines = new ArrayList<>();
        String line = "";
        int start = 0;
        while(start < path.length()){
            int index = path.indexOf(separator, start);
            int end = index < 0 ? path.length() : index + 1;
            String part = path.substring(start, end);
            if(!line.isEmpty() && text.width(line + part) > width){
                lines.add(line);
                line = "";
            }
            line += part;
            if(text.width(line) > width){
                List<String> wrapped = text.wrap(line, width);
                lines.addAll(wrapped.subList(0, wrapped.size() - 1));
                line = wrapped.get(wrapped.size() - 1);
            }
            start = end;
        }
        if(!line.isEmpty())
            lines.add(line);
        return lines;
    }

    /**
     * Adds the name, after the value's or section's icon when there's space for one.
     *
     * @return the y of what's below it
     */
    private static int title(List<Piece> pieces, TextMetrics text, Message name, ValueEdit<?> edit, SectionNode section, int space, int width){
        int height = space == EntryIcons.SPACE ? EntryIcons.SIZE : text.lineHeight();
        if(space > 0)
            pieces.add(new Title(edit, section, 0, space));
        boolean single = text.width(name) <= width - space;
        int y = write(pieces, text, name, space, single ? (height - text.lineHeight() + 1) / 2 : 0, width, Theme.TEXT);
        return Math.max(y, height) + 3;
    }

    /**
     * Adds a message with an icon before it.
     *
     * @return the y below it
     */
    private static int note(List<Piece> pieces, TextMetrics text, ResourceLocation icon, int iconColour, Message message, int y, int width, int colour){
        y += NOTE_GAP;
        pieces.add(new Mark(icon, y + (text.lineHeight() - 1 - NOTE_ICON_SIZE) / 2, iconColour));
        return write(pieces, text, message, NOTE_ICON_SPACE, y, width, colour);
    }

    /**
     * Adds the message wrapped to the width that's left right of x.
     *
     * @return the y below it
     */
    private static int write(List<Piece> pieces, TextMetrics text, Message message, int x, int y, int width, int colour){
        for(String line : text.wrap(text.translate(message), Math.max(20, width - x))){
            pieces.add(new Line(line, x, y, colour, false));
            y += text.lineHeight() + 1;
        }
        return y;
    }

    @Override
    public int getPreferredWidth(){
        return PageGeometry.PANEL_WIDTH;
    }

    @Override
    public int getMinimumWidth(){
        return 100;
    }

    @Override
    public int getPreferredHeight(int width){
        this.preview.show(this.previewTargets());
        int previewHeight = this.preview.getWantedHeight(width - 2 * PREVIEW_INSET, MIN_PREVIEW_HEIGHT, MAX_PREVIEW_HEIGHT);
        TextMetrics text = this.page.getTextMetrics();
        return (previewHeight > 0 ? previewHeight + PREVIEW_GAP : 0)
            + this.content(text, width - 2 * INSET).height() + BLOCK_GAP + this.footer(text, width - 2 * INSET).height();
    }

    private List<Object> previewTargets(){
        // The dialog is about its value alone; the previews of sections are in the list then
        if(this.fixed != null)
            return List.of(this.fixed);
        ValueEdit<?> edit = this.getEdit();
        return edit != null ? PreviewHost.targetsOf(edit) : PreviewHost.targetsOf(this.page.getPanelSection());
    }

    /**
     * Places the preview at the top.
     *
     * @return the area below it
     */
    private Rect arrangePreview(AnimationClock clock){
        Rect bounds = this.getBounds();
        this.preview.show(this.previewTargets());
        int width = Math.max(0, bounds.width() - 2 * PREVIEW_INSET);
        int maximum = Math.max(MIN_PREVIEW_HEIGHT, Math.min(MAX_PREVIEW_HEIGHT, (int)(bounds.height() * MAX_PREVIEW_PART)));
        int wanted = this.preview.getWantedHeight(width, MIN_PREVIEW_HEIGHT, maximum);
        int height = Math.min(bounds.height(), this.preview.animateHeight(wanted, clock, !this.drawn));
        this.preview.setBounds(new Rect(bounds.x() + PREVIEW_INSET, bounds.y(), width, height));
        int used = Math.min(bounds.height(), height + Math.min(height, PREVIEW_GAP));
        return new Rect(bounds.x(), bounds.y() + used, bounds.width(), bounds.height() - used);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        TextMetrics text = context.getText();
        AnimationClock clock = context.getClock();
        // The preview stays in place while the text below it scrolls
        Rect area = this.arrangePreview(clock);
        this.preview.render(context, mouseX, mouseY);
        int width = Math.max(0, area.width() - 2 * INSET);

        // New text slides in when the panel changes to another value or section
        ValueEdit<?> edit = this.getEdit();
        Object showing = edit != null ? edit : this.page.getPanelSection();
        if(this.drawn && showing != this.shown){
            this.arrival.jump(0);
            this.arrival.set(1, clock);
            this.scroll = 0;
        }
        this.shown = showing;
        this.drawn = true;
        float arrived = this.arrival.get(clock);

        Content content = this.content(text, width);
        Content footer = this.footer(text, width);
        boolean anchored = area.height() - footer.height() >= Math.min(MIN_TEXT_HEIGHT, content.height());
        Rect bounds = anchored ? new Rect(area.x(), area.y(), area.width(), area.height() - footer.height()) : area;
        this.textArea = bounds;
        this.contentHeight = content.height() + (anchored ? 0 : BLOCK_GAP + footer.height());
        List<TextSpan> spans = new ArrayList<>();
        addSpans(spans, content, 0, text);
        if(!anchored)
            addSpans(spans, footer, content.height() + BLOCK_GAP, text);
        this.stops = scrollStops(spans, this.contentHeight - bounds.height());
        this.scroll = this.stops.get(stopIndex(this.stops, this.scroll));
        int left = bounds.x() + INSET;
        int top = bounds.y() - this.scroll;
        // Ends after a whole line, not halfway through one
        Rect shownBounds = new Rect(bounds.x(), bounds.y(), bounds.width(), shownHeight(spans, this.scroll, this.contentHeight, bounds.height()));

        context.pushAlpha(arrived);
        context.pushClip(shownBounds);
        context.pushTransform();
        if(arrived < 1 && clock.getMode() == AnimationMode.ON)
            context.translate((1 - arrived) * SLIDE, 0);
        this.draw(context, content, left, top, shownBounds);
        if(!anchored)
            this.drawFooter(context, footer, left, top + content.height() + BLOCK_GAP, width, shownBounds);
        context.popTransform();
        context.popClip();
        if(anchored)
            this.drawFooter(context, footer, left, bounds.bottom(), width, area);
        context.popAlpha();

        // How far the text is scrolled, when it doesn't fit
        if(this.contentHeight > bounds.height() && bounds.height() > 0){
            int thumb = Math.min(bounds.height(), Math.max(8, bounds.height() * bounds.height() / this.contentHeight));
            int thumbY = bounds.y() + (bounds.height() - thumb) * this.scroll / (this.contentHeight - bounds.height());
            context.fill(bounds.right() - 3, thumbY, 2, thumb, Theme.TEXT_DISABLED);
        }
    }

    /**
     * Where a line of text starts and ends in the scrolled content.
     */
    record TextSpan(int top, int bottom) {
    }

    private static void addSpans(List<TextSpan> spans, Content content, int offset, TextMetrics text){
        for(Piece piece : content.pieces()){
            if(piece instanceof Line line)
                spans.add(new TextSpan(offset + line.y(), offset + line.y() + (line.small() ? Math.round(text.lineHeight() * SMALL) : text.lineHeight())));
        }
    }

    /**
     * The places the text scrolls to, so that it starts with a whole line: the top, then the lines up to the first one from
     * which the rest fits.
     *
     * @param overflow how much taller the content is than its area
     */
    static List<Integer> scrollStops(List<TextSpan> spans, int overflow){
        List<Integer> stops = new ArrayList<>();
        stops.add(0);
        for(TextSpan span : spans){
            int last = stops.get(stops.size() - 1);
            if(last >= overflow)
                break;
            if(span.top() > last)
                stops.add(span.top());
        }
        if(stops.get(stops.size() - 1) < overflow)
            stops.add(overflow);
        return stops;
    }

    private static int stopIndex(List<Integer> stops, int scroll){
        int index = 0;
        while(index + 1 < stops.size() && stops.get(index + 1) <= scroll)
            index++;
        return index;
    }

    /**
     * How much of the area shows: up to the end of the last line that fits whole.
     */
    static int shownHeight(List<TextSpan> spans, int scroll, int contentHeight, int height){
        if(contentHeight - scroll <= height)
            return height;
        int shown = 0;
        for(TextSpan span : spans){
            if(span.bottom() - scroll <= height)
                shown = Math.max(shown, span.bottom() - scroll);
        }
        return shown > 0 ? shown : height;
    }

    private void drawFooter(DrawContext context, Content footer, int left, int top, int width, Rect visible){
        if(footer.pieces().isEmpty())
            return;
        context.fill(left, top, width, 1, Theme.SEPARATOR);
        this.draw(context, footer, left, top, visible);
    }

    /**
     * Draws the pieces that are at least partly in the visible area.
     */
    private void draw(DrawContext context, Content content, int left, int top, Rect visible){
        for(Piece piece : content.pieces()){
            int y = top + piece.y();
            if(y + EntryIcons.SIZE < visible.y() || y > visible.bottom())
                continue;
            switch(piece){
                case Line line -> draw(context, line, left + line.x(), y);
                case Mark mark -> Icons.draw(context, mark.icon(), left, y, NOTE_ICON_SIZE, mark.colour());
                case Title title -> {
                    int height = title.space() == EntryIcons.SPACE ? EntryIcons.SIZE : context.getText().lineHeight() - 1;
                    if(title.edit() != null)
                        context.item(this.page.getIcons().get(title.edit()), left, y);
                    else
                        this.page.getIcons().draw(context, title.section(), left, y + height / 2, title.space());
                }
            }
        }
    }

    private static void draw(DrawContext context, Line line, int x, int y){
        if(!line.small()){
            context.text(line.text(), x, y, line.colour(), false);
            return;
        }
        context.pushTransform();
        context.translate(x, y);
        context.scale(SMALL, SMALL);
        context.text(line.text(), 0, 0, line.colour(), false);
        context.popTransform();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        if(this.preview.mouseScrolled(mouseX, mouseY, scrollX, scrollY))
            return true;
        if(!this.getBounds().contains(mouseX, mouseY) || this.contentHeight <= this.textArea.height() || scrollY == 0)
            return false;
        int index = stopIndex(this.stops, this.scroll) + (scrollY > 0 ? -SCROLL_LINES : SCROLL_LINES);
        this.scroll = this.stops.get(Math.max(0, Math.min(this.stops.size() - 1, index)));
        return true;
    }

    // The preview is a widget of its own, which can react to the mouse

    @Override
    public List<? extends Widget> getChildren(){
        return List.of(this.preview);
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        this.preview.attach(context);
    }

    @Override
    public void detach(){
        this.preview.detach();
        super.detach();
    }

    @Override
    public void tick(){
        this.preview.tick();
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        return this.preview.mouseClicked(input, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        return this.preview.mouseReleased(input);
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        return this.preview.mouseDragged(input, dragX, dragY);
    }
}
