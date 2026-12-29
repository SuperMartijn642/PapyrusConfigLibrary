package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.ArrowNavigation;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.core.screen.model.SectionNode;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.widget.Button;
import com.supermartijn642.papyrus.core.screen.widget.Entrance;
import com.supermartijn642.papyrus.core.screen.widget.IconButton;
import com.supermartijn642.papyrus.core.screen.widget.Icons;
import com.supermartijn642.papyrus.core.screen.widget.Interaction;
import com.supermartijn642.papyrus.core.screen.widget.Label;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import com.supermartijn642.papyrus.core.screen.widget.TooltipAnchor;
import com.supermartijn642.papyrus.core.screen.widget.WidgetText;

import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * The value list's rows other than values and tables: section headers, the collapsible groups, server-only values,
 * the advanced hint and the empty list's text.
 */
final class ListRows {

    private static final int HEADER_HEIGHT = 20;
    private static final int NESTED_HEADER_HEIGHT = 16;
    /**
     * Between a section's card and the next header.
     */
    private static final int HEADER_SPACE = 12;
    private static final int NESTED_HEADER_SPACE = 6;
    private static final int GROUP_HEIGHT = 20;
    private static final int SERVER_ONLY_HEIGHT = 22;
    private static final int BUTTON_SIZE = 14;
    private static final int CHEVRON_SIZE = 8;

    private ListRows(){
    }

    /**
     * The arrow of a collapsible row, turning from pointing right (0) to pointing down (1).
     */
    private static void drawChevron(DrawContext context, int x, int y, float open, int colour){
        Shapes.pushRotation(context, new Rect(x, y, CHEVRON_SIZE, CHEVRON_SIZE), open * (float)(Math.PI / 2));
        Icons.draw(context, Theme.ICON_CHEVRON_RIGHT, x, y, CHEVRON_SIZE, colour);
        context.popTransform();
    }

    /**
     * A section's header: an arrow, the name, the changed and invalid counts and a button that resets the section, which
     * shows while the header is hovered or focused. Click, Enter or Space opens and closes it.
     */
    static final class SectionHeader extends ContainerWidget implements TooltipAnchor {

        @Override
        public Rect getTooltipAnchor(double x, double y){
            return this.getBounds();
        }

        private final ConfigScreenPage page;
        private final SectionNode section;
        private final IconButton resetButton;
        private final PreviewToggle previewToggle;
        private final Entrance entrance = new Entrance();
        private final AnimatedValue hover = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
        private final AnimatedValue open= new AnimatedValue(1, Theme.SLIDE_MILLIS, false);
        private final AnimatedValue resetShown = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
        private boolean resettable, first, rendered;
        private int depth;
        private int mouseY = Integer.MIN_VALUE;

        SectionHeader(ConfigScreenPage page, SectionNode section, int depth){
            super(new HeaderLayout());
            ((HeaderLayout)this.getLayout()).header = this;
            this.page = page;
            this.section = section;
            this.depth = depth;
            this.resetButton = new IconButton(Theme.ICON_RESET, PageDialogs.text("reset_section", "Reset section to defaults"),
                () -> this.page.resetSection(this.section)).size(BUTTON_SIZE).tint(Theme.CORAL);
            this.resetButton.spinOnPress();
            this.resetButton.setVisible(false);
            this.previewToggle = new PreviewToggle(page);
            this.previewToggle.setVisible(false);
            this.add(this.previewToggle);
            this.add(this.resetButton);
            this.setArrowNavigation(ArrowNavigation.HORIZONTAL);
        }

        SectionNode getSection(){
            return this.section;
        }

        Entrance getEntrance(){
            return this.entrance;
        }

        int getDepth(){
            return this.depth;
        }

        void setDepth(int depth){
            this.depth = depth;
        }

        /**
         * The first header of the list has no space above it.
         */
        void setFirst(boolean first){
            this.first = first;
        }

        void updateButtons(){
            boolean resettable = false;
            for(ValueEdit<?> edit : this.section.getAllValues()){
                if(edit.isResettable()){
                    resettable = true;
                    break;
                }
            }
            this.resettable = resettable;
            if(!resettable)
                this.resetButton.setVisible(false);
            this.previewToggle.setVisible(!this.page.isCollapsed(this.section) && this.page.canShowPreview(this.section));
        }

        private int space(){
            return this.first ? 0 : this.depth == 0 ? HEADER_SPACE : NESTED_HEADER_SPACE;
        }

        private int stripHeight(){
            return this.depth == 0 ? HEADER_HEIGHT : NESTED_HEADER_HEIGHT;
        }

        /**
         * The header itself, without the space above it.
         */
        Rect strip(){
            Rect bounds = this.getBounds();
            int height = Math.min(this.stripHeight(), bounds.height());
            return new Rect(bounds.x(), bounds.bottom() - height, bounds.width(), height);
        }

        @Override
        public boolean isFocusable(){
            return true;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            this.mouseY = mouseY;
            Rect strip = this.strip();
            TextMetrics text = context.getText();
            AnimationClock clock = context.getClock();
            boolean hovered = this.isHovered(mouseX, mouseY) && mouseY >= strip.y();
            boolean collapsed = this.page.isCollapsed(this.section);
            boolean wantsReset = this.resettable && (hovered || this.isFocused() || this.resetButton.isFocused());
            if(!this.rendered){
                this.open.jump(collapsed ? 0 : 1);
                this.rendered = true;
            }
            this.open.set(collapsed ? 0 : 1, clock);
            this.hover.set(hovered ? 1 : 0, clock);
            this.resetShown.set(wantsReset ? 1 : 0, clock);
            float resetAlpha = this.resetShown.get(clock);
            this.resetButton.setVisible(this.resettable && (wantsReset || resetAlpha > 0));

            this.entrance.push(context);
            float hoverAmount = this.hover.get(clock);
            // The top of the panel that ValueList draws around the section
            if(this.depth == 0)
                Shapes.round(context, strip.x(), strip.y(), strip.width(), strip.height(), Theme.CARD_RADIUS,
                    Shapes.withAlpha(EntryIcons.colour(this.section), 0.12f + 0.08f * hoverAmount), this.open.get(clock) > 0 ? Shapes.TOP : Shapes.ALL);
            else if(hoverAmount > 0)
                Shapes.round(context, strip, Theme.RADIUS, Shapes.withAlpha(Theme.CARD_HOVER, hoverAmount * 0.6f));
            if(this.isFocused() && this.getContext() != null && this.getContext().isKeyboardFocus())
                Shapes.ring(context, strip, Theme.RADIUS, Theme.FOCUS_OUTLINE);

            int x = strip.x() + (this.depth == 0 ? 4 : ValueRow.INSET + (this.depth - 1) * ValueRow.INDENT);
            int textY = strip.y() + (strip.height() - text.lineHeight() + 1) / 2;
            drawChevron(context, x, textY + (text.lineHeight() - CHEVRON_SIZE) / 2, this.open.get(clock), Theme.TEXT_MUTED);

            // The counts sit left of the reset button's place, so they don't move when it shows
            int right = strip.right() - 2 - BUTTON_SIZE - Theme.GAP;
            if(this.previewToggle.isVisible()){
                int width = this.previewToggle.getWidth(text);
                right -= width;
                this.previewToggle.setBounds(new Rect(right, strip.y() + (strip.height() - BUTTON_SIZE) / 2, width, BUTTON_SIZE));
                this.previewToggle.render(context, mouseX, mouseY);
                right -= Theme.GAP;
            }
            int invalid = this.section.countInvalid(), changed = this.section.countChanged();
            if(invalid > 0){
                String count = "!" + invalid;
                right -= text.width(count);
                context.text(count, right, textY, Theme.TEXT_INVALID, false);
                right -= 6;
            }
            if(changed > 0){
                String count = Integer.toString(changed);
                right -= text.width(count);
                context.text(count, right, textY, Theme.TEXT_MUTED, false);
                right -= 5;
                context.fill(right, textY, 2, text.lineHeight() - 2, Theme.TEXT_CHANGED);
                right -= 4;
            }
            int nameX = x + CHEVRON_SIZE + Theme.GAP;
            int iconSpace = this.page.getIcons().getSpace(this.section);
            this.page.getIcons().draw(context, this.section, nameX, strip.y() + strip.height() / 2, iconSpace);
            nameX += iconSpace;
            context.text(text.shorten(text.translate(this.section.getName()), Math.max(0, right - nameX)), nameX, textY,
                this.depth == 0 ? Theme.TEXT : Theme.TEXT_MUTED, false);

            if(this.resetButton.isVisible()){
                context.pushAlpha(resetAlpha);
                this.resetButton.render(context, mouseX, mouseY);
                context.popAlpha();
            }
            this.entrance.pop(context);
        }

        @Override
        public boolean mouseClicked(MouseInput input, boolean doubleClick){
            if(super.mouseClicked(input, doubleClick))
                return true;
            if(input.isLeft() && this.isHovered(input.x(), input.y()) && input.y() >= this.strip().y()){
                if(this.getContext() != null)
                    this.getContext().playClickSound();
                this.page.toggleSection(this.section);
                return true;
            }
            return false;
        }

        @Override
        public boolean keyPressed(KeyInput input){
            if(input.isActivate() && this.isFocused()){
                this.page.toggleSection(this.section);
                return true;
            }
            return false;
        }

        @Override
        public List<Message> getTooltip(){
            Message description = this.section.getDescription();
            // The panel already tells about the section at the top of the list
            boolean told = this.page.hasDetailsPane() && this.page.getSelected() == null && this.page.getSectionInView() == this.section;
            return description == null || told || this.mouseY < this.strip().y() ? List.of() : List.of(description);
        }

        @Override
        public void narrate(Narration narration){
            narration.title(this.section.getName());
            narration.usage(this.page.isCollapsed(this.section)
                ? PageDialogs.text("narration.expand", "Press Enter to open the section")
                : PageDialogs.text("narration.collapse", "Press Enter to close the section"));
        }

        private static final class HeaderLayout implements Layout {

            private SectionHeader header;

            @Override
            public int getPreferredWidth(List<? extends Widget> children){
                return 200;
            }

            @Override
            public int getMinimumWidth(List<? extends Widget> children){
                return 60;
            }

            @Override
            public int getPreferredHeight(List<? extends Widget> children, int width){
                return this.header.space() + this.header.stripHeight();
            }

            @Override
            public void arrange(List<? extends Widget> children, Rect area){
                int y = area.bottom() - this.header.stripHeight() + (this.header.stripHeight() - BUTTON_SIZE) / 2;
                this.header.resetButton.setBounds(new Rect(area.right() - 2 - BUTTON_SIZE, y, BUTTON_SIZE, BUTTON_SIZE));
            }
        }
    }

    /**
     * Shows and hides the previews in the list, for all sections at once. {@link SectionHeader} places it while drawing.
     */
    private static final class PreviewToggle extends WidgetBase {

        private static final int ICON_SIZE = 10, INSET = 3;

        private final ConfigScreenPage page;
        private final Interaction interaction = new Interaction();

        PreviewToggle(ConfigScreenPage page){
            this.page = page;
        }

        private Message getLabel(){
            return this.page.arePreviewsShown() ? PageDialogs.text("preview.hide", "Hide preview") : PageDialogs.text("preview.show", "Show preview");
        }

        int getWidth(TextMetrics text){
            return INSET * 2 + ICON_SIZE + (this.page.isNarrow() ? 0 : 3 + text.width(this.getLabel()));
        }

        private void toggle(){
            if(this.getContext() != null)
                this.getContext().playClickSound();
            this.page.togglePreviews();
        }

        @Override
        public boolean isFocusable(){
            return true;
        }

        @Override
        public int getPreferredWidth(){
            return this.getBounds().width();
        }

        @Override
        public int getPreferredHeight(int width){
            return BUTTON_SIZE;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            Rect bounds = this.getBounds();
            this.interaction.update(context, this.isHovered(mouseX, mouseY) || this.isFocused());
            float hover = this.interaction.hover();
            int colour = Shapes.mix(Theme.TEXT_MUTED, Theme.TEXT, hover);
            if(hover > 0)
                Shapes.round(context, bounds, Theme.RADIUS, Shapes.withAlpha(Theme.CARD_HOVER, hover));
            Icons.draw(context, this.page.arePreviewsShown() ? Theme.ICON_EYE : Theme.ICON_EYE_OFF, bounds.x() + INSET, bounds.y() + (bounds.height() - ICON_SIZE) / 2,
                ICON_SIZE, colour);
            if(!this.page.isNarrow())
                context.text(this.getLabel(), bounds.x() + INSET + ICON_SIZE + 3, bounds.y() + (bounds.height() - context.getText().lineHeight() + 1) / 2, colour, false);
            if(this.isFocused() && this.getContext() != null && this.getContext().isKeyboardFocus())
                Shapes.ring(context, bounds, Theme.RADIUS, Theme.FOCUS_OUTLINE);
        }

        @Override
        public boolean mouseClicked(MouseInput input, boolean doubleClick){
            if(!input.isLeft() || !this.isHovered(input.x(), input.y()))
                return false;
            this.toggle();
            return true;
        }

        @Override
        public boolean keyPressed(KeyInput input){
            if(!input.isActivate() || !this.isFocused())
                return false;
            this.toggle();
            return true;
        }

        @Override
        public List<Message> getTooltip(){
            // Always with a tooltip, otherwise the header's own would show here
            Message all = this.page.arePreviewsShown() ? PageDialogs.text("preview.hide.all", "Hides the previews of all sections")
                : PageDialogs.text("preview.show.all", "Shows the previews of all sections");
            return this.page.isNarrow() ? List.of(this.getLabel(), all) : List.of(all);
        }

        @Override
        public void narrate(Narration narration){
            narration.title(this.getLabel());
        }
    }

    /**
     * The header of a collapsible group:"Not available" in a section, or "Set on the server" at the end of the tab.
     */
    static final class GroupHeader extends WidgetBase implements CardRow, TooltipAnchor {

        @Override
        public Rect getTooltipAnchor(double x, double y){
            return this.getBounds();
        }

        private final Message name;
        private final Message description;
        private final Runnable toggle;
        private final BooleanSupplier open;
        private final Card card = new Card();
        private final AnimatedValue turned = new AnimatedValue(0, Theme.SLIDE_MILLIS, false);
        private boolean rendered;
        private int depth, count;

        GroupHeader(Message name, Message description, int depth, Runnable toggle, BooleanSupplier open){
            this.name = name;
            this.description = description;
            this.depth = depth;
            this.toggle = toggle;
            this.open = open;
            this.setTooltip(description);
        }

        void update(int depth, int count){
            this.depth = depth;
            this.count = count;
        }

        @Override
        public int getDepth(){
            return this.depth;
        }

        @Override
        public Card getCard(){
            return this.card;
        }

        @Override
        public boolean isFocusable(){
            return true;
        }

        @Override
        public int getPreferredWidth(){
            return 200;
        }

        @Override
        public int getPreferredHeight(int width){
            return GROUP_HEIGHT;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            Rect bounds = this.getBounds();
            TextMetrics text = context.getText();
            AnimationClock clock = context.getClock();
            float target = this.open.getAsBoolean() ? 1 : 0;
            if(!this.rendered){
                this.turned.jump(target);
                this.rendered = true;
            }
            this.turned.set(target, clock);

            this.card.getEntrance().push(context);
            this.card.draw(context, bounds, this.isHovered(mouseX, mouseY), false);
            if(this.isFocused() && this.getContext() != null && this.getContext().isKeyboardFocus())
                Shapes.ring(context, bounds.inset(2, 1, 2, 1), Theme.RADIUS, Theme.FOCUS_OUTLINE);
            int x = bounds.x() + ValueRow.INSET + Math.max(0, this.depth - 1) * ValueRow.INDENT;
            int textY = bounds.y() + (bounds.height() - text.lineHeight() + 1) / 2;
            drawChevron(context, x, textY + (text.lineHeight() - CHEVRON_SIZE) / 2, this.turned.get(clock), Theme.TEXT_MUTED);
            String label = text.translate(this.name) + " (" + this.count + ")";
            int nameX = x + CHEVRON_SIZE + Theme.GAP;
            context.text(text.shorten(label, Math.max(0, bounds.right() - nameX - ValueRow.INSET)), nameX, textY, Theme.TEXT_MUTED, false);
            this.card.getEntrance().pop(context);
        }

        @Override
        public boolean mouseClicked(MouseInput input, boolean doubleClick){
            if(input.isLeft() && this.isHovered(input.x(), input.y())){
                if(this.getContext() != null)
                    this.getContext().playClickSound();
                this.toggle.run();
                return true;
            }
            return false;
        }

        @Override
        public boolean keyPressed(KeyInput input){
            if(input.isActivate() && this.isFocused()){
                this.toggle.run();
                return true;
            }
            return false;
        }

        @Override
        public void narrate(Narration narration){
            narration.title(this.count == 1
                ? Message.translatable("papyrus.screen.group_count_one", "%s, 1 value", this.name)
                : Message.translatable("papyrus.screen.group_count", "%s, %s values", this.name, this.count));
            narration.hint(this.description);
        }
    }

    /**
     * A value the remote server doesn't send: its name and "Set on the server", without a value.
     */
    static final class ServerOnlyValue extends WidgetBase implements CardRow, TooltipAnchor {

        @Override
        public Rect getTooltipAnchor(double x, double y){
            return this.getBounds();
        }

        private final ValueEdit<?> edit;
        private final Card card = new Card();

        ServerOnlyValue(ValueEdit<?> edit){
            this.edit = edit;
            Message description = edit.getDescription();
            if(description != null)
                this.setTooltip(edit.getName(), description);
        }

        @Override
        public Card getCard(){
            return this.card;
        }

        @Override
        public int getDepth(){
            return 1;
        }

        @Override
        public int getPreferredWidth(){
            return 200;
        }

        @Override
        public int getPreferredHeight(int width){
            return SERVER_ONLY_HEIGHT;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            Rect bounds = this.getBounds();
            TextMetrics text = context.getText();
            this.card.getEntrance().push(context);
            this.card.draw(context, bounds, false, false);
            int textY = bounds.y() + (bounds.height() - text.lineHeight() + 1) / 2;
            int nameX = bounds.x() + ValueRow.INSET + ValueRow.INDENT;
            int right = bounds.right() - ValueRow.INSET;
            String note = text.shorten(text.translate(PageDialogs.text("server_only.value", "Set on the server")), Math.max(0, (right - nameX) / 2));
            int noteX = right - text.width(note);
            context.text(note, noteX, textY, Theme.TEXT_DISABLED, false);
            context.text(text.shorten(text.translate(this.edit.getName()), Math.max(0, noteX - nameX - Theme.GAP)), nameX, textY, Theme.TEXT_MUTED, false);
            this.card.getEntrance().pop(context);
        }

        @Override
        public void narrate(Narration narration){
            narration.title(this.edit.getName());
            narration.hint(PageDialogs.text("server_only.value", "Set on the server"));
        }
    }

    /**
     * Above the rows of the Server tab when they are the values of the server the player is connected to.
     */
    static TabNote remoteNote(){
        return new TabNote(Theme.ICON_INFO, Theme.CYAN, PageDialogs.text("remote_note", "Changes here are saved on the server"),
            PageDialogs.text("remote_note.tooltip", "You may edit the config of the server you are playing on. Its other operators see what you change."));
    }

    /**
     * Above the rows of a mod without values that a world can set for itself, instead of a globe on all of them.
     */
    static TabNote allWorldsNote(){
        return new TabNote(Theme.ICON_WORLD, Theme.GREEN, PageDialogs.text("all_worlds_note", "Everything here is saved for all worlds"),
            PageDialogs.text("all_worlds_note.tooltip", "These settings can't differ from world to world."));
    }

    /**
     * A line above a tab's rows about where its values are saved.
     */
    static final class TabNote extends WidgetBase implements TooltipAnchor {

        @Override
        public Rect getTooltipAnchor(double x, double y){
            return this.getBounds();
        }

        private static final int HEIGHT = 16, SPACE_BELOW = 3, ICON_SIZE = 8;

        private final ResourceLocation icon;
        private final int iconColour;
        private final Message text;

        TabNote(ResourceLocation icon, int iconColour, Message text, Message tooltip){
            this.icon = icon;
            this.iconColour = iconColour;
            this.text = text;
            this.setTooltip(tooltip);
        }

        @Override
        public int getPreferredWidth(){
            return 200;
        }

        @Override
        public int getPreferredHeight(int width){
            return HEIGHT + SPACE_BELOW;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            Rect bounds = this.getBounds();
            TextMetrics text = context.getText();
            int x = bounds.x() + ValueRow.INSET;
            Icons.draw(context, this.icon, x, bounds.y() + (HEIGHT - ICON_SIZE) / 2, ICON_SIZE, Theme.tint(this.iconColour));
            int textX = x + ICON_SIZE + Theme.GAP;
            context.text(text.shorten(text.translate(this.text), Math.max(0, bounds.right() - textX - ValueRow.INSET)), textX,
                bounds.y() + (HEIGHT - text.lineHeight() + 1) / 2, Theme.TEXT_MUTED, false);
        }

        @Override
        public void narrate(Narration narration){
            narration.title(this.text);
        }
    }

    /**
     * "N more in advanced" with a button that turns Advanced on.
     */
    static ContainerWidget advancedHint(int count, Runnable showAdvanced){
        ContainerWidget row = new ContainerWidget(Layouts.padded(Layouts.row(Theme.GAP, 1, 0), ValueRow.INSET, 6, ValueRow.INSET, 4));
        row.add(new Label(PageDialogs.text("advanced_hint", "%s more in advanced", count)).colour(Theme.TEXT_MUTED));
        row.add(new Button(PageDialogs.text("show_advanced", "Show advanced"), showAdvanced));
        return row;
    }

    /**
     * What the line about another tab says: how many settings the tab has and the names of its categories.
     */
    record OtherTabLine<T>(T tab, int settings, List<Message> categories) {

        Message text(Message tabName){
            Message count = this.settings == 1
                ? PageDialogs.text("other_tab_one", "1 more option under %s", tabName)
                : PageDialogs.text("other_tab", "%s more options under %s", this.settings, tabName);
            if(this.categories.isEmpty())
                return count;
            Message names = this.categories.get(0);
            for(Message category : this.categories.subList(1, this.categories.size()))
                names = PageDialogs.text("other_tab.list", "%s, %s", names, category);
            return PageDialogs.text("other_tab.categories", "%s: %s", count, names);
        }
    }

    /**
     * The line at the end of a tab's list that names what another tab has and opens it. Click, Enter or Space.
     */
    static final class OtherTab extends WidgetBase implements TooltipAnchor {

        private static final int HEIGHT = 18, SPACE_ABOVE = 6;

        private final Runnable open;
        private final AnimatedValue hover = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
        private Message text;
        private boolean shortened;

        OtherTab(Runnable open){
            this.open = open;
        }

        void setText(Message text){
            this.text = text;
        }

        private Rect area(){
            Rect bounds = this.getBounds();
            return new Rect(bounds.x(), bounds.y() + SPACE_ABOVE, bounds.width(), HEIGHT);
        }

        @Override
        public boolean isFocusable(){
            return true;
        }

        @Override
        public int getPreferredWidth(){
            return 200;
        }

        @Override
        public int getPreferredHeight(int width){
            return SPACE_ABOVE + HEIGHT;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            Rect area = this.area();
            TextMetrics metrics = context.getText();
            AnimationClock clock = context.getClock();
            this.hover.set(area.contains(mouseX, mouseY) && this.isHovered(mouseX, mouseY) ? 1 : 0, clock);
            float hover = this.hover.get(clock);

            // An outline without a fill, so it reads as something to press and stays quieter than the settings' cards
            Shapes.round(context, area, Theme.RADIUS, Shapes.withAlpha(Theme.CARD, hover));
            Shapes.ring(context, area, Theme.RADIUS, Shapes.withAlpha(Theme.TEXT_MUTED, 0.25f + 0.25f * hover));
            if(this.isFocused() && this.getContext() != null && this.getContext().isKeyboardFocus())
                Shapes.ring(context, area, Theme.RADIUS, Theme.FOCUS_OUTLINE);

            int x = area.x() + ValueRow.INSET;
            int chevronX = area.right() - ValueRow.INSET - CHEVRON_SIZE;
            String label = metrics.translate(this.text);
            String shown = metrics.shorten(label, Math.max(0, chevronX - Theme.GAP - x));
            this.shortened = !shown.equals(label);
            int textY = area.y() + (area.height() - metrics.lineHeight() + 1) / 2;
            context.text(shown, x, textY, Shapes.mix(Theme.TEXT_MUTED, Theme.TEXT, hover), false);
            Icons.draw(context, Theme.ICON_CHEVRON_RIGHT, chevronX, area.y() + (area.height() - CHEVRON_SIZE) / 2, CHEVRON_SIZE,
                Theme.tint(Theme.CYAN));
        }

        @Override
        public List<Message> getTooltip(){
            return this.shortened ? List.of(this.text) : List.of();
        }

        @Override
        public Rect getTooltipAnchor(double x, double y){
            return this.area();
        }

        @Override
        public boolean mouseClicked(MouseInput input, boolean doubleClick){
            if(!input.isLeft() || !this.isHovered(input.x(), input.y()) || !this.area().contains(input.x(), input.y()))
                return false;
            if(this.getContext() != null)
                this.getContext().playClickSound();
            this.open.run();
            return true;
        }

        @Override
        public boolean keyPressed(KeyInput input){
            if(!input.isActivate() || !this.isFocused())
                return false;
            if(this.getContext() != null)
                this.getContext().playClickSound();
            this.open.run();
            return true;
        }

        @Override
        public void narrate(Narration narration){
            narration.title(this.text);
            narration.usage(WidgetText.USAGE_BUTTON);
        }
    }

    /**
     * The text of an empty list.
     */
    static final class Empty extends WidgetBase {

        private static final int LINES = 3;

        private final Message text;

        Empty(Message text){
            this.text = text;
        }

        @Override
        public int getPreferredWidth(){
            return 200;
        }

        @Override
        public int getPreferredHeight(int width){
            return 64;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            Rect bounds = this.getBounds();
            TextMetrics text = context.getText();
            List<String> lines = text.wrap(text.translate(this.text), Math.max(20, bounds.width() - 4 * ValueRow.INSET));
            int count = Math.min(LINES, lines.size());
            int y = bounds.y() + (bounds.height() - count * text.lineHeight()) / 2;
            for(int i = 0; i < count; i++){
                String line = lines.get(i);
                context.text(line, bounds.x() + (bounds.width() - text.width(line)) / 2, y + i * text.lineHeight(), Theme.TEXT_MUTED, false);
            }
        }

        @Override
        public void narrate(Narration narration){
            narration.title(this.text);
        }
    }
}
