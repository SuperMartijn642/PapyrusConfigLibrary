package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.core.screen.model.SectionNode;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import com.supermartijn642.papyrus.core.screen.widget.TooltipAnchor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The tab's sections as a tree with their counts, with lines from a section to those inside it; a highlight slides to the section in view, a click scrolls
 * to a section. In the sidebar from {@link PageGeometry#SIDEBAR_BREAKPOINT}, else in a dialog from the menu button.
 */
final class OutlinePane extends WidgetBase implements TooltipAnchor {

    private static final int PITCH = 22;
    private static final int ROW_HEIGHT = 19;
    private static final int INSET = 2;
    private static final int TEXT_X = 7;
    private static final int INDENT = 14;
    private static final int BAR_HEIGHT = 11;
    private static final int DOT_SIZE = 4;
    private static final int DIALOG_WIDTH = 140;

    private final ConfigScreenPage page;
    private final Runnable afterJump;
    private final List<Entry> entries = new ArrayList<>();
    private final Map<SectionNode,RowAnimation> animations = new HashMap<>();
    private final AnimatedValue highlightY = new AnimatedValue(0, Theme.SLIDE_MILLIS, false);
    /**
     * For each entry the depths whose line goes on below it, as bits.
     */
    private int[] lines = {};
    private SectionNode root;
    private boolean highlightPlaced;
    private int scroll, keyboardIndex = -1, lastCurrent = -1;
    private final Set<SectionNode> cutNames = new HashSet<>();
    private int mouseX = Integer.MIN_VALUE, mouseY = Integer.MIN_VALUE;

    private record Entry(SectionNode section, int depth) {
    }

    private static final class RowAnimation {

        private final AnimatedValue hover = new AnimatedValue(0, Theme.HOVER_MILLIS, false);
        private final AnimatedValue dot = new AnimatedValue(0, Theme.SLIDE_MILLIS, false);
    }

    /**
     * @param afterJump run after a jump, to close the dialog the outline is in; may be null
     */
    OutlinePane(ConfigScreenPage page, Runnable afterJump){
        this.page = page;
        this.afterJump = afterJump;
    }

    /**
     * Collects the sections that show with the current Advanced toggle and have something in them.
     */
    void update(SectionNode root, boolean advanced){
        if(root != this.root){
            this.root = root;
            this.highlightPlaced = false;
            this.animations.clear();
            this.scroll = 0;
            this.keyboardIndex = -1;
        }
        this.entries.clear();
        collect(root, 0, advanced, this.entries);
        this.updateLines();
        if(this.keyboardIndex >= this.entries.size())
            this.keyboardIndex = this.entries.size() - 1;
    }

    private static void collect(SectionNode section, int depth, boolean advanced, List<Entry> entries){
        for(SectionNode child : section.getChildren()){
            if(!advanced && child.isAdvanced())
                continue;
            if(!hasShownValues(child, advanced))
                continue;
            entries.add(new Entry(child, depth));
            if(!child.isTable())
                collect(child, depth + 1, advanced, entries);
        }
    }

    /**
     * The width at which every name fits, also those of advanced sections, with room for one count after it.
     */
    int getNeededWidth(SectionNode root){
        List<Entry> all = new ArrayList<>();
        collect(root, 0, true, all);
        TextMetrics text = this.page.getTextMetrics();
        EntryIcons icons = this.page.getIcons();
        int iconSpace = 0, names = 0;
        for(Entry entry : all)
            iconSpace = Math.max(iconSpace, icons.getSpace(entry.section()));
        for(Entry entry : all)
            names = Math.max(names, entry.depth() * INDENT + text.width(text.translate(entry.section().getName())));
        return all.isEmpty() ? 0 : 2 * INSET + TEXT_X + iconSpace + names + 2 + 5 + 4 + text.width("9");
    }

    private void updateLines(){
        this.lines = new int[this.entries.size()];
        int below = 0;
        for(int i = this.lines.length - 1; i >= 0; i--){
            int bit = 1 << Math.min(30, this.entries.get(i).depth());
            this.lines[i] = below & (bit | bit - 1);
            // A line ends at the first section that is less deep
            below = below & bit - 1 | bit;
        }
    }

    /**
     * Draws the piece of the tree beside an entry: a branch to it from the section around it, and the lines of the
     * sections further out that go on below it.
     *
     * @param nameX where the entry's icon starts
     */
    private void drawLines(DrawContext context, int index, int y, int nameX, int iconSpace){
        Entry entry = this.entries.get(index);
        int colour = Shapes.withAlpha(Theme.TEXT_DISABLED, 0.7f);
        int top = y - (PITCH - ROW_HEIGHT), centre = y + ROW_HEIGHT / 2;
        for(int depth = 1; depth <= entry.depth(); depth++){
            int x = nameX - (entry.depth() - depth + 1) * INDENT + EntryIcons.getCentre(iconSpace);
            boolean goesOn = (this.lines[index] & 1 << Math.min(30, depth)) != 0;
            if(depth == entry.depth()){
                int end = nameX + this.page.getIcons().getStart(entry.section(), iconSpace) - 1;
                context.fill(x, top, 1, (goesOn ? y + ROW_HEIGHT : centre - 2) - top, colour);
                // The branch bends off the line with a round corner
                context.fill(x + 1, centre - 2, 1, 1, colour);
                context.fill(x + 1, centre - 1, 2, 1, colour);
                context.fill(x + 3, centre, Math.max(0, end - x - 3), 1, colour);
            }else if(goesOn)
                context.fill(x, top, 1, y + ROW_HEIGHT - top, colour);
        }
    }

    private static boolean hasShownValues(SectionNode section, boolean advanced){
        for(ValueEdit<?> edit : section.getAllValues()){
            if(advanced || !edit.getConfigValue().isAdvanced())
                return true;
        }
        return false;
    }

    boolean isEmpty(){
        return this.entries.isEmpty();
    }

    @Override
    public int getPreferredWidth(){
        return this.root == null ? DIALOG_WIDTH : Math.max(DIALOG_WIDTH, this.getNeededWidth(this.root));
    }

    @Override
    public int getPreferredHeight(int width){
        return Math.max(1, this.entries.size()) * PITCH;
    }

    @Override
    public boolean isFocusable(){
        return this.isVisible() && !this.entries.isEmpty();
    }

    @Override
    public void setFocused(boolean focused){
        super.setFocused(focused);
        if(focused && this.keyboardIndex < 0 && !this.entries.isEmpty())
            this.keyboardIndex = Math.max(0, this.indexOf(this.page.getSectionInView()));
    }

    /**
     * The entry of the section, or of the closest section around it that has one.
     */
    private int indexOf(SectionNode section){
        for(SectionNode node = section; node != null; node = node.getParent()){
            for(int i = 0; i < this.entries.size(); i++){
                if(this.entries.get(i).section() == node)
                    return i;
            }
        }
        return -1;
    }

    private int maxScroll(){
        return Math.max(0, this.entries.size() * PITCH - this.getBounds().height());
    }

    private Rect rowArea(int y){
        Rect bounds = this.getBounds();
        return new Rect(bounds.x() + INSET, y, Math.max(0, bounds.width() - 2 * INSET), ROW_HEIGHT);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        Rect bounds = this.getBounds();
        TextMetrics text = context.getText();
        AnimationClock clock = context.getClock();
        int current = this.indexOf(this.page.getSectionInView());
        // Follows the list, but leaves the player's own scrolling alone while the section stays the same
        if(current != this.lastCurrent){
            this.lastCurrent = current;
            if(current >= 0)
                this.scrollTo(current);
        }
        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll()));
        boolean keyboard = this.hasKeyboardFocus();
        context.pushClip(bounds);
        if(this.entries.isEmpty())
            context.text(PageDialogs.text("outline.empty", "No sections"), bounds.x() + INSET + TEXT_X, bounds.y() + 6, Theme.TEXT_DISABLED, false);

        if(current < 0)
            this.highlightPlaced = false;
        else{
            if(this.highlightPlaced)
                this.highlightY.set(current * PITCH, clock);
            else
                this.highlightY.jump(current * PITCH);
            this.highlightPlaced = true;
            Rect highlight = this.rowArea(bounds.y() - this.scroll + Math.round(this.highlightY.get(clock)));
            Shapes.round(context, highlight, Theme.RADIUS, Shapes.mix(Theme.CARD, Theme.ACCENT, 0.14f));
            Shapes.round(context, highlight.x(), highlight.y() + (ROW_HEIGHT - BAR_HEIGHT) / 2, 2, BAR_HEIGHT, 1, Theme.ACCENT);
        }

        // The same room for all, so the names line up
        EntryIcons icons = this.page.getIcons();
        int iconSpace = 0;
        for(Entry entry : this.entries)
            iconSpace = Math.max(iconSpace, icons.getSpace(entry.section()));
        int y = bounds.y() - this.scroll;
        for(int i = 0; i < this.entries.size(); i++, y += PITCH){
            if(y + PITCH < bounds.y() || y > bounds.bottom())
                continue;
            Entry entry = this.entries.get(i);
            Rect area = this.rowArea(y);
            RowAnimation animation = this.animations.computeIfAbsent(entry.section(), section -> new RowAnimation());
            animation.hover.set(area.contains(mouseX, mouseY) && bounds.contains(mouseX, mouseY) ? 1 : 0, clock);
            animation.dot.set(entry.section().countChanged() > 0 ? 1 : 0, clock);
            float hover = animation.hover.get(clock), dot = animation.dot.get(clock);
            if(keyboard && i == this.keyboardIndex)
                Shapes.ring(context, area, Theme.RADIUS, Theme.FOCUS_OUTLINE);
            int textY = y + (ROW_HEIGHT - text.lineHeight()) / 2 + 1;
            int right = area.right() - 5;
            int invalid = entry.section().countInvalid(), notDefault = entry.section().countNotDefault();
            if(invalid > 0){
                String count = "!" + invalid;
                right -= text.width(count);
                context.text(count, right, textY, Theme.TEXT_INVALID, false);
                right -= 4;
            }
            if(notDefault > 0){
                String count = Integer.toString(notDefault);
                right -= text.width(count);
                context.text(count, right, textY, Theme.TEXT_MUTED, false);
                right -= 4;
            }
            if(dot > 0.01f){
                right -= DOT_SIZE;
                Rect mark = new Rect(right, y + (ROW_HEIGHT - DOT_SIZE) / 2, DOT_SIZE, DOT_SIZE);
                Shapes.pushScale(context, mark, dot);
                Shapes.round(context, mark, 2, Theme.TEXT_CHANGED);
                context.popTransform();
                right -= 4;
            }
            int x = area.x() + TEXT_X + entry.depth() * INDENT;
            int colour = Shapes.mix(Theme.TEXT_MUTED, Theme.TEXT, i == current ? 1 : hover);
            String full = text.translate(entry.section().getName());
            String name = text.shorten(full, Math.max(0, right - x - iconSpace - 2));
            if(name.equals(full))
                this.cutNames.remove(entry.section());
            else
                this.cutNames.add(entry.section());
            this.drawLines(context, i, y, x, iconSpace);
            context.pushTransform();
            context.translate(Math.round(2 * hover), 0);
            icons.draw(context, entry.section(), x, y + ROW_HEIGHT / 2, iconSpace);
            context.text(name, x + iconSpace, textY, colour, false);
            context.popTransform();
        }
        context.popClip();
    }

    private int entryAt(double mouseX, double mouseY){
        Rect bounds = this.getBounds();
        if(!bounds.contains(mouseX, mouseY))
            return -1;
        int index = (int)Math.floor((mouseY - bounds.y() + this.scroll) / PITCH);
        return index >= 0 && index < this.entries.size() ? index : -1;
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        int index = this.entryAt(input.x(), input.y());
        if(index < 0 || !input.isLeft())
            return this.getBounds().contains(input.x(), input.y());
        if(this.getContext() != null)
            this.getContext().playClickSound();
        this.keyboardIndex = index;
        this.jump(index);
        return true;
    }

    private void jump(int index){
        SectionNode section = this.entries.get(index).section();
        if(this.afterJump != null)
            this.afterJump.run();
        this.page.jumpToSection(section);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        if(!this.getBounds().contains(mouseX, mouseY))
            return false;
        this.scroll = Math.max(0, Math.min(this.maxScroll(), this.scroll - (int)Math.round(scrollY * PITCH)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(!this.isFocused() || this.entries.isEmpty())
            return false;
        if(input.is(Keys.UP) && this.keyboardIndex > 0){
            this.keyboardIndex--;
            this.scrollToKeyboard();
            return true;
        }
        if(input.is(Keys.DOWN) && this.keyboardIndex < this.entries.size() - 1){
            this.keyboardIndex++;
            this.scrollToKeyboard();
            return true;
        }
        if(input.isActivate() && this.keyboardIndex >= 0){
            this.jump(this.keyboardIndex);
            return true;
        }
        return false;
    }

    private void scrollTo(int index){
        int top = index * PITCH;
        int height = this.getBounds().height();
        if(top < this.scroll)
            this.scroll = top;
        else if(top + ROW_HEIGHT > this.scroll + height)
            this.scroll = top + ROW_HEIGHT - height;
        this.scroll = Math.max(0, Math.min(this.maxScroll(), this.scroll));
    }

    private void scrollToKeyboard(){
        this.scrollTo(this.keyboardIndex);
        if(this.getContext() != null)
            this.getContext().narrate(this);
    }

    private boolean hasKeyboardFocus(){
        return this.isFocused() && this.getContext() != null && this.getContext().isKeyboardFocus();
    }

    /**
     * The entry a tooltip is about: the keyboard's, or the one under the point; -1 without one.
     */
    private int tooltipIndex(double x, double y){
        if(!this.hasKeyboardFocus())
            return this.entryAt(x, y);
        return this.keyboardIndex < this.entries.size() ? this.keyboardIndex : -1;
    }

    @Override
    public List<Message> getTooltip(){
        int index = this.tooltipIndex(this.mouseX, this.mouseY);
        if(index < 0 || !this.cutNames.contains(this.entries.get(index).section()))
            return List.of();
        return List.of(this.entries.get(index).section().getName());
    }

    @Override
    public Rect getTooltipAnchor(double x, double y){
        int index = this.tooltipIndex(x, y);
        return index < 0 ? null : this.rowArea(this.getBounds().y() - this.scroll + index * PITCH);
    }

    @Override
    public boolean isTooltipBeside(){
        return true;
    }

    @Override
    public void narrate(Narration narration){
        if(this.keyboardIndex >= 0 && this.keyboardIndex < this.entries.size()){
            narration.title(this.entries.get(this.keyboardIndex).section().getName());
            narration.position(PageDialogs.text("outline.position", "Section %s of %s", this.keyboardIndex + 1, this.entries.size()));
        }else
            narration.title(PageDialogs.text("sections", "Sections"));
        narration.usage(PageDialogs.text("outline.usage", "Use the arrow keys to choose a section and Enter to go there"));
    }
}
