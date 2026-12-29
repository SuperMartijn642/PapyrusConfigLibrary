package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.ApplyTiming;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.ArrowNavigation;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.editor.ValueEditor;
import com.supermartijn642.papyrus.core.screen.editor.Durations;
import com.supermartijn642.papyrus.core.screen.model.Editability;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.widget.IconButton;
import com.supermartijn642.papyrus.core.screen.widget.Icons;
import com.supermartijn642.papyrus.core.screen.widget.NarrationScope;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import com.supermartijn642.papyrus.core.screen.widget.TooltipAnchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * A value's row in a card: the name with its icons, the description, the editor and the reset button. Beside the details
 * panel the row is compact and only shows the name. Wide editors, and editors that don't fit in a narrow row, go below
 * the name.
 */
final class ValueRow extends ContainerWidget implements CardRow, TooltipAnchor, NarrationScope {

    static final int INDENT = 10;
    /**
     * From the card's edges to the name and the editor.
     */
    static final int INSET = 9;
    private static final int ICON_SIZE = 9;
    /**
     * Narrower rows may put the editor below the name.
     */
    private static final int STACK_WIDTH = 240;
    private static final int LEAST_NAME_WIDTH = 80;
    private static final int COMPACT_HEIGHT = 26;
    private static final int BUTTON_SIZE = 14;
    private static final int BUTTON_SPACE = BUTTON_SIZE + 1;
    private static final int DESCRIPTION_LINES = 3;
    private static final int TAG_INSET = 4;

    private final ConfigScreenPage page;
    private final ValueEdit<?> edit;
    private final Card card = new Card();
    private ValueEditor<?> editor;
    // Whether the editor was made for an editable value; editors read that only when they're made
    private boolean editorEditable;
    private final IconButton resetButton, infoButton;
    private final AnimatedValue resetShown = new AnimatedValue(0, 140, true);
    private final AnimatedValue dimmed = new AnimatedValue(0, 160, true);
    // Whether the label shows that a dedicated server's world has its own value
    private final AnimatedValue worldTag = new AnimatedValue(0, 180, true);
    private boolean rendered;
    private int depth;

    // Placed by the layout
    private Plan plan;
    // Hover areas found while drawing, for the tooltip
    private final List<Marker> markers = new ArrayList<>();
    private Rect nameArea = Rect.EMPTY;
    private boolean nameShortened;
    private int mouseX = Integer.MIN_VALUE, mouseY = Integer.MIN_VALUE;

    /**
     * Where everything goes for a width, relative to the row's top left.
     */
    private record Plan(int textX, int nameY, int nameWidth, int linesY, List<Line> lines, Rect editor, int buttonsRight, int height) {
    }

    private record Line(String text, int colour, float dimming) {
    }

    private record Marker(Rect area, List<Message> tooltip) {
    }

    private record Icon(ResourceLocation sprite, int colour, Message tooltip) {
    }

    ValueRow(ConfigScreenPage page, ValueEdit<?> edit, int depth){
        super(new RowLayout());
        ((RowLayout)this.getLayout()).row = this;
        this.page = page;
        this.edit = edit;
        this.depth = depth;
        this.editor = page.createEditor(edit);
        this.editorEditable = edit.isEditable();
        this.resetButton = new IconButton(Theme.ICON_RESET, this.resetText(), () -> this.page.resetValue(this.edit))
            .size(BUTTON_SIZE).tint(Theme.CORAL);
        this.resetButton.spinOnPress();
        this.resetButton.setVisible(false);
        this.infoButton = new IconButton(Theme.ICON_INFO, PageDialogs.text("details", "Details"), () -> this.page.showDetails(this.edit))
            .size(BUTTON_SIZE).tint(Theme.BLUE);
        this.add(this.editor);
        this.add(this.resetButton);
        this.add(this.infoButton);
        this.setArrowNavigation(ArrowNavigation.HORIZONTAL);
        this.updateButtons();
    }

    ValueEdit<?> getEdit(){
        return this.edit;
    }

    ValueEditor<?> getEditor(){
        return this.editor;
    }

    @Override
    public Card getCard(){
        return this.card;
    }

    @Override
    public int getDepth(){
        return this.depth;
    }

    void setDepth(int depth){
        this.depth = depth;
    }

    /**
     * Remakes the editor when the value became editable or stopped being editable (its conditions changed), enables the
     * reset button when the value isn't its default and can be edited, shows the info button when the page has no details
     * pane and places everything again.
     */
    void updateButtons(){
        if(this.edit.isEditable() != this.editorEditable){
            this.page.releaseEditor(this.edit, this.editor);
            this.clear();
            this.editor = this.page.createEditor(this.edit);
            this.editorEditable = this.edit.isEditable();
            this.add(this.editor);
            this.add(this.resetButton);
            this.add(this.infoButton);
        }
        // The default for all worlds can change while the screen is open
        this.resetButton.setTooltip(this.resetText(), Message.literal(RowText.valueText(this.edit, true)));
        boolean resettable = this.isResettable();
        this.resetButton.setEnabled(resettable);
        // Stays visible while it fades out, rendering hides it
        if(resettable)
            this.resetButton.setVisible(true);
        this.infoButton.setVisible(!this.page.hasDetailsPane());
        this.relayout();
    }

    private Message resetText(){
        return this.edit.isWorld() ? PageDialogs.text("reset_value_world", "Use the default for all worlds") : PageDialogs.text("reset_value", "Set to default");
    }

    private boolean isResettable(){
        return this.edit.isResettable() && this.edit.isEditable();
    }

    boolean contains(Widget widget){
        return containsWidget(this, widget);
    }

    static boolean containsWidget(Widget parent, Widget widget){
        if(parent == widget)
            return true;
        for(Widget child : parent.getChildren()){
            if(containsWidget(child, widget))
                return true;
        }
        return false;
    }

    private Plan plan(int width){
        TextMetrics text = this.page.getTextMetrics();
        int lineHeight = text.lineHeight();
        boolean compact = this.page.hasDetailsPane();
        // Values directly in a top section aren't indented, only those of nested sections and the "Not available" group
        int itemX = INSET + Math.max(0, this.depth - 1) * INDENT;
        int textX = itemX + this.page.getIcons().getSpace(this.edit);
        int right = width - INSET;
        int slots = compact ? BUTTON_SPACE : 2 * BUTTON_SPACE;
        int full = Math.max(0, right - textX);

        int natural = this.editor.getPreferredWidth(), minimum = this.editor.getMinimumWidth();
        int editorWidth = Math.max(Math.min(natural, width * 55 / 100), Math.min(minimum, full - slots - 40));
        editorWidth = Math.max(0, Math.min(editorWidth, full));
        // The name gets the width it needs first, the editor goes below when it doesn't fit beside that
        int nameNeed = text.width(text.translate(this.edit.getName())) + this.possibleIcons() * (ICON_SIZE + 3);
        boolean below = this.editor.isWide() || width < STACK_WIDTH && full - editorWidth - slots - Theme.GAP < LEAST_NAME_WIDTH
            || nameNeed > full - editorWidth - slots - 2;
        if(below)
            editorWidth = this.editor.isWide() ? full : Math.min(Math.max(natural, minimum), full);
        int nameWidth = Math.max(0, (below ? right : right - editorWidth) - slots - 2 - textX);
        int leastHeight = compact ? COMPACT_HEIGHT : Theme.ROW_HEIGHT;
        int editorHeight = Math.max(0, this.editor.getPreferredHeight(editorWidth));

        List<Line> lines = new ArrayList<>();
        int wrapWidth = Math.max(20, below ? full : nameWidth);
        int leastLinesY = 0;
        for(Message problem : this.edit.getProblems())
            wrap(text, problem, wrapWidth, Theme.TEXT_INVALID, 0, lines);
        if(!compact){
            Message description = this.edit.getDescription();
            if(description != null){
                // How many lines from here start beside the editor, those after it can use the whole row
                int editorBottom = Math.max(3, 6 + lineHeight / 2 - editorHeight / 2) + editorHeight;
                int firstTop = 6 + lineHeight + 2 + lines.size() * lineHeight;
                int beside = below ? 0 : Math.max(0, (editorBottom - firstTop + lineHeight) / lineHeight);
                String translated = text.translate(description);
                if(lines.isEmpty() && startsBelowEditor(text, translated, wrapWidth, full, beside)){
                    leastLinesY = editorBottom + 1;
                    wrapWidth = full;
                    beside = 0;
                }
                wrapDescription(text, translated, wrapWidth, Math.max(wrapWidth, full), beside, lines);
            }
            Message reason = this.page.getInactiveReason(this.edit);
            if(reason != null)
                wrap(text, reason, wrapWidth, Theme.TEXT_CHANGED, 0, lines);
        }

        int nameY = compact || lines.isEmpty() && !below ? (leastHeight - lineHeight + 1) / 2 : 6;
        int linesY = Math.max(nameY + lineHeight + 2, leastLinesY);
        int textBottom = lines.isEmpty() ? nameY + lineHeight : linesY + lines.size() * lineHeight;
        int editorY, height;
        if(below){
            editorY = textBottom + (lines.isEmpty() ? 4 : 3);
            height = editorY + editorHeight + 5;
        }else{
            editorY = Math.max(3, nameY + lineHeight / 2 - editorHeight / 2);
            height = Math.max(leastHeight, editorY + editorHeight + 3);
            if(!lines.isEmpty())
                height = Math.max(height, textBottom + (compact ? 4 : 2));
        }
        Rect editorArea = new Rect(right - editorWidth, editorY, editorWidth, editorHeight);
        return new Plan(textX, nameY, nameWidth, linesY, lines, editorArea, below ? right : editorArea.x() - 1, height);
    }

    private static void wrap(TextMetrics text, Message message, int width, int colour, float dimming, List<Line> lines){
        for(String line : text.wrap(text.translate(message), width))
            lines.add(new Line(line, colour, dimming));
    }

    /**
     * Whether a description that continues below the editor starts there too, as only a word or two would fit on the lines
     * beside the editor.
     */
    static boolean startsBelowEditor(TextMetrics text, String description, int narrow, int full, int beside){
        return beside > 0 && beside < DESCRIPTION_LINES && narrow < full / 2 && text.wrap(description, narrow).size() > DESCRIPTION_LINES;
    }

    /**
     * Adds the description's lines. One that fits beside the editor in {@link #DESCRIPTION_LINES} lines stays there, a
     * longer one continues over the whole row below the editor, and only one that's still too long is cut.
     *
     * @param narrow the width beside the editor
     * @param full   the width of the row
     * @param beside how many of the lines start beside the editor
     */
    static List<String> descriptionLines(TextMetrics text, String description, int narrow, int full, int beside){
        List<String> wrapped = text.wrap(description, narrow);
        if(wrapped.size() <= DESCRIPTION_LINES)
            return wrapped;
        List<String> result = new ArrayList<>();
        int width = narrow;
        if(full > narrow && beside < DESCRIPTION_LINES){
            // Find where the lines beside the editor end, to wrap the rest again
            int end = 0;
            for(int i = 0; i < beside; i++){
                String line = wrapped.get(i);
                result.add(line);
                end = Math.max(end, description.indexOf(line, end)) + line.length();
            }
            wrapped = text.wrap(description.substring(Math.min(end, description.length())).stripLeading(), full);
            width = full;
        }
        // A few more lines than beside the editor, so that usual descriptions are whole
        int most = DESCRIPTION_LINES + 1 - result.size();
        for(int i = 0; i < Math.min(most, wrapped.size()); i++){
            String line = wrapped.get(i);
            if(i == most - 1 && wrapped.size() > most)
                line = text.shorten(line + " " + wrapped.get(i + 1), width);
            result.add(line);
        }
        return result;
    }

    private static void wrapDescription(TextMetrics text, String description, int narrow, int full, int beside, List<Line> lines){
        for(String line : descriptionLines(text, description, narrow, full, beside))
            lines.add(new Line(line, Theme.TEXT_MUTED, 0.4f));
    }

    /**
     * The most icons the name can have after it, so that editing the value doesn't move the editor.
     */
    private int possibleIcons(){
        int icons = RowText.isMarkedForAllWorlds(this.edit) ? 1 : 0;
        ApplyTiming timing = this.edit.getConfigValue().getTiming();
        if(this.edit.isRemote() ? timing != ApplyTiming.LIVE : timing == ApplyTiming.GAME_RESTART || timing == ApplyTiming.REJOIN && this.edit.isWorldLoaded())
            icons++;
        Editability editability = this.edit.getEditability();
        if(editability == Editability.LOCKED || editability == Editability.REMOTE)
            icons++;
        // The "This world" label's icon, for names too long for the label
        if(this.edit.isSetForWorld() && !this.edit.getSession().isSavedPerWorld())
            icons++;
        return icons;
    }

    private void arrange(Rect bounds){
        // Nothing to place before the list gave the row a size
        if(bounds.width() <= 0)
            return;
        this.plan = this.plan(bounds.width());
        Rect editorArea = this.plan.editor();
        this.editor.setBounds(new Rect(bounds.x() + editorArea.x(), bounds.y() + editorArea.y(), editorArea.width(), editorArea.height()));
        int buttonY = bounds.y() + Math.max(0, this.plan.nameY() + this.page.getTextMetrics().lineHeight() / 2 - BUTTON_SIZE / 2);
        int resetX = bounds.x() + this.plan.buttonsRight() - BUTTON_SIZE;
        this.resetButton.setBounds(new Rect(resetX, buttonY, BUTTON_SIZE, BUTTON_SIZE));
        this.infoButton.setBounds(new Rect(resetX - BUTTON_SPACE, buttonY, BUTTON_SIZE, BUTTON_SIZE));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        if(this.plan == null)
            return;
        Rect bounds = this.getBounds();
        AnimationClock clock = context.getClock();
        boolean hovered = this.isHovered(mouseX, mouseY);
        if(hovered)
            this.page.selectHovered(this.edit);

        boolean resettable = this.isResettable();
        boolean dim = !this.edit.isEditable();
        // Only on dedicated servers, as their values are in the config file otherwise
        boolean tagged = this.edit.isSetForWorld() && !this.edit.getSession().isSavedPerWorld();
        if(!this.rendered){
            this.worldTag.jump(tagged ? 1 : 0);
            this.resetShown.jump(resettable ? 1 : 0);
            this.dimmed.jump(dim ? 1 : 0);
            this.rendered = true;
        }
        this.resetShown.set(resettable ? 1 : 0, clock);
        this.dimmed.set(dim ? 1 : 0, clock);
        this.worldTag.set(tagged ? 1 : 0, clock);
        float resetAlpha = this.resetShown.get(clock), dimming = this.dimmed.get(clock), tagAlpha = this.worldTag.get(clock);
        this.resetButton.setEnabled(resettable);
        this.resetButton.setVisible(resettable || resetAlpha > 0);

        this.card.getEntrance().push(context);
        boolean selected = this.page.hasDetailsPane() && this.page.getSelected() == this.edit;
        this.card.draw(context, bounds, hovered || selected, this.edit.isChanged());

        this.markers.clear();
        if(this.edit.isChanged())
            this.markers.add(new Marker(new Rect(bounds.x(), bounds.y(), 6, bounds.height()), List.of(PageDialogs.text("changed", "Changed, not saved yet"))));
        TextMetrics text = context.getText();
        int x = bounds.x() + this.plan.textX();
        int textY = bounds.y() + this.plan.nameY();

        ItemStack item = this.page.getIcons().get(this.edit);
        if(!item.isEmpty())
            context.item(item, x - EntryIcons.SPACE, textY + text.lineHeight() / 2 - EntryIcons.SIZE / 2);

        // The name with its icons
        List<Icon> icons = this.icons();
        String name = text.translate(this.edit.getName());
        int nameSpace = this.plan.nameWidth() - icons.size() * (ICON_SIZE + 3);
        // The label, without its text when that doesn't fit after the name
        boolean fullTag = text.width(name) + 3 + tagWidth(text) <= nameSpace;
        if(tagAlpha > 0 && !fullTag)
            nameSpace -= ICON_SIZE + 3;
        String shown = text.shorten(name, Math.max(0, nameSpace));
        context.pushAlpha(1 - 0.5f * dimming);
        context.text(shown, x, textY, Theme.TEXT, false);
        context.popAlpha();
        this.nameShortened = !shown.equals(name);
        this.nameArea = new Rect(x, textY - 1, Math.max(0, text.width(shown)), text.lineHeight() + 1);
        int iconX = x + text.width(shown) + 3;
        for(Icon icon : icons){
            int iconY = textY + (text.lineHeight() - ICON_SIZE) / 2;
            Icons.draw(context, icon.sprite(), iconX, iconY, ICON_SIZE, Theme.tint(icon.colour()));
            this.markers.add(new Marker(new Rect(iconX, iconY, ICON_SIZE, ICON_SIZE), List.of(icon.tooltip())));
            iconX += ICON_SIZE + 3;
        }
        if(tagAlpha > 0){
            context.pushAlpha(tagAlpha);
            this.drawWorldTag(context, iconX, textY, fullTag);
            context.popAlpha();
        }

        // Problems, the description and the condition's reason
        int lineY = bounds.y() + this.plan.linesY();
        for(Line line : this.plan.lines()){
            context.pushAlpha(1 - line.dimming() * dimming);
            context.text(line.text(), x, lineY, line.colour(), false);
            context.popAlpha();
            lineY += text.lineHeight();
        }

        context.pushAlpha(1 - 0.6f * dimming);
        this.editor.render(context, mouseX, mouseY);
        context.popAlpha();
        if(this.resetButton.isVisible()){
            context.pushAlpha(resetAlpha);
            this.resetButton.render(context, mouseX, mouseY);
            context.popAlpha();
        }
        if(this.infoButton.isVisible())
            this.infoButton.render(context, mouseX, mouseY);
        this.card.getEntrance().pop(context);
    }

    private static Message worldTagText(){
        return PageDialogs.text("world.tag", "This world");
    }

    private static int tagWidth(TextMetrics text){
        return text.width(worldTagText()) + 2 * TAG_INSET;
    }

    /**
     * Draws the "This world" label.
     *
     * @param full whether the text fits, else it's an icon
     */
    private void drawWorldTag(DrawContext context, int x, int textY, boolean full){
        TextMetrics text = context.getText();
        int green = Theme.tint(Theme.GREEN);
        Rect area;
        if(full){
            area = new Rect(x, textY - 2, tagWidth(text), text.lineHeight() + 3);
            Shapes.round(context, area, 3, Shapes.withAlpha(green, 0.2f));
            context.text(text.translate(worldTagText()), x + TAG_INSET, textY, green, false);
        }else{
            area = new Rect(x, textY + (text.lineHeight() - ICON_SIZE) / 2, ICON_SIZE, ICON_SIZE);
            Icons.draw(context, Theme.ICON_WORLD, area.x(), area.y(), ICON_SIZE, green);
        }
        this.markers.add(new Marker(area, List.of(RowText.worldState(this.edit))));
    }

    private List<Icon> icons(){
        List<Icon> icons = new ArrayList<>();
        if(RowText.isMarkedForAllWorlds(this.edit))
            icons.add(new Icon(Theme.ICON_WORLD, Theme.GREEN, RowText.forAllWorlds()));
        ApplyTiming timing = this.edit.getConfigValue().getTiming();
        boolean pending = this.edit.getPendingValue().isPresent();
        if(this.edit.isChanged() || pending){
            if(this.edit.isRemote()){
                if(timing != ApplyTiming.LIVE)
                    icons.add(new Icon(Theme.ICON_RESTART, Theme.AMBER, RowText.serverRestart(pending && !this.edit.isChanged())));
            }else if(timing == ApplyTiming.GAME_RESTART)
                icons.add(new Icon(Theme.ICON_RESTART, Theme.AMBER, pending && !this.edit.isChanged()
                    ? PageDialogs.text("pending_restart", "Saved, applies after a restart")
                    : PageDialogs.text("applies_restart", "Applies after a restart")));
            else if(timing == ApplyTiming.REJOIN && this.edit.isWorldLoaded())
                icons.add(new Icon(Theme.ICON_REJOIN, Theme.CYAN, pending && !this.edit.isChanged()
                    ? PageDialogs.text("pending_rejoin", "Saved, applies after rejoining the world")
                    : PageDialogs.text("applies_rejoin", "Applies after rejoining the world")));
        }
        Editability editability = this.edit.getEditability();
        if(editability == Editability.LOCKED)
            icons.add(new Icon(Theme.ICON_LOCK, Theme.CORAL, PageDialogs.text("locked", "Only the config file can change this")));
        else if(editability == Editability.REMOTE)
            icons.add(new Icon(Theme.ICON_LOCK, Theme.CORAL, RowText.setByServer(this.edit)));
        return icons;
    }

    @Override
    public Rect getTooltipAnchor(double x, double y){
        return this.getBounds();
    }

    @Override
    public List<Message> getTooltip(){
        for(Marker marker : this.markers){
            if(marker.area().contains(this.mouseX, this.mouseY))
                return marker.tooltip();
        }
        if(!this.nameArea.contains(this.mouseX, this.mouseY))
            return List.of();
        // Without a reset button nothing else tells that the value isn't the default
        boolean fixedNotDefault = this.edit.isNotDefault() && !this.edit.isEditable();
        boolean compact = this.page.hasDetailsPane();
        if(compact && !this.nameShortened && !fixedNotDefault)
            return List.of();
        List<Message> tooltip = new ArrayList<>();
        tooltip.add(this.edit.getName());
        Message description = this.edit.getDescription();
        if(description != null && !compact && !this.isShownWhole(description))
            tooltip.add(description);
        if(!compact && this.edit.getEditability() != Editability.SERVER_ONLY)
            tooltip.addAll(Durations.hints(this.edit.getType(), this.edit.getValue(), this.edit.isEditable()));
        if(fixedNotDefault)
            tooltip.add(RowText.notDefault(this.edit));
        // Only what the row says already
        return tooltip.size() == 1 && !this.nameShortened ? List.of() : tooltip;
    }

    /**
     * Whether the row has room for the whole description, so that a tooltip would only repeat it.
     */
    private boolean isShownWhole(Message description){
        if(this.plan == null)
            return false;
        StringBuilder shown = new StringBuilder();
        for(Line line : this.plan.lines())
            shown.append(line.text());
        String whole = this.page.getTextMetrics().translate(description);
        return shown.toString().replaceAll("\\s", "").contains(whole.replaceAll("\\s", ""));
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(super.mouseClicked(input, doubleClick)){
            this.page.select(this.edit);
            return true;
        }
        if(this.isHovered(input.x(), input.y())){
            this.page.select(this.edit);
            return true;
        }
        return false;
    }

    @Override
    public Message getNarrationName(Widget child){
        return this.edit.getName();
    }

    @Override
    public void narrate(Narration narration){
        narration.title(RowText.narrationTitle(this.edit, this.page.getTextMetrics()));
        Message description = this.edit.getDescription();
        if(description != null)
            narration.hint(description);
    }

    private static final class RowLayout implements Layout {

        private ValueRow row;

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return STACK_WIDTH;
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return 100;
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            return this.row.plan(width).height();
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            this.row.arrange(area);
        }
    }
}
