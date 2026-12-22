package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.core.PapyrusConfig;
import com.supermartijn642.papyrus.core.screen.PapyrusScreens;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;
import com.supermartijn642.papyrus.core.screen.model.ConfigCounts;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import com.supermartijn642.papyrus.core.screen.widget.Entrance;
import com.supermartijn642.papyrus.core.screen.widget.IconButton;
import com.supermartijn642.papyrus.core.screen.widget.Interaction;
import com.supermartijn642.papyrus.core.screen.widget.Label;
import com.supermartijn642.papyrus.core.screen.widget.ScrollPanel;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.TextField;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.ArrayList;
import java.util.List;

/**
 * The pause-menu list of mods with configs (D40): a column of cards straight on the backdrop, Papyrus mods first, then,
 * when {@code showOtherMods} is on, mods with only a loader config screen. Filtered by a search field.
 */
public class ModListPage extends WidgetBase {

    private static final int MAX_WIDTH = 560;
    private static final int SIDE = 14, WIDE_SIDE = 40, WIDE_ABOVE = 500;
    private static final int TOP = 10, TALL_TOP = 22, TALL_ABOVE = 260;
    private static final int HEADER_HEIGHT = 36;
    private static final int SUBTITLE_OFFSET = 20;
    private static final int SEARCH_WIDTH = 120, MINIMUM_SEARCH_WIDTH = 60;
    private static final int MESSAGE_HEIGHT = 10;
    private static final int THREE_COLUMNS_ABOVE = 440, ONE_COLUMN_BELOW = 260;
    private static final int CARD_HEIGHT = 40, CARD_GAP = 8;
    private static final int HEADING_HEIGHT = 14, GROUP_GAP = 6;
    private static final int EMPTY_OFFSET = 26;
    /**
     * Room around the cards inside the scrolling area, so shadows and lifted cards aren't cut off.
     */
    private static final int MARGIN = 6, TOP_MARGIN = 4;
    private static final int ICON_SIZE = 22, ICON_INSET = 9;
    private static final int TEXT_LEFT = 38, TEXT_RIGHT = 8;
    private static final int ACCENT_HEIGHT = 20;

    private final ModListModel model;
    private final ScreenPlatform platform;
    private final Message heading = Message.translatable("papyrus.menu.heading", "Mod settings");
    private final Message subtitle = Message.translatable("papyrus.menu.subtitle", "Pick a mod to change its settings");
    private final TextField search = new TextField(Message.translatable("papyrus.menu.search", "Search mods"));
    private final IconButton closeButton = new IconButton(Theme.ICON_CLOSE, PageDialogs.text("close", "Close"), this::close);
    private final ContainerWidget grid = new ContainerWidget(new CardLayout());
    private final ScrollPanel scroll = new ScrollPanel(this.grid);
    private final Label problem = new Label(Message.literal("")).colour(Theme.TEXT_INVALID).centered();
    private final List<Widget> children = List.of(this.search, this.closeButton, this.scroll, this.problem);
    private final List<ModCard> cards = new ArrayList<>();
    private final Entrance header = new Entrance();
    private int columnWidth, titleRoom;
    private boolean focusedSearch, entered;
    private Widget pressed;

    public ModListPage(ModListModel model){
        this(model, PapyrusScreens.getPlatform());
    }

    public ModListPage(ModListModel model, ScreenPlatform platform){
        this.model = model;
        this.platform = platform;
        this.search.maxLength(64).responder(this::onSearch);
        this.search.icon(Theme.ICON_SEARCH);
        this.search.clearable();
        this.closeButton.spinOnHover();
        this.problem.setVisible(false);
        this.rebuild();
    }

    /**
     * The list for the mods with Papyrus configs and, when the config allows it, the mods with only a loader screen.
     */
    public static ScreenRoot createRoot(ScreenPlatform platform){
        ModListModel model = new ModListModel(PapyrusScreens.getModsWithScreens(), platform.getOtherModScreens(),
            PapyrusConfig.SHOW_OTHER_MODS.get(), platform::getModName, ConfigCounts::countNotDefault);
        return new ScreenRoot(platform, Message.translatable("papyrus.menu.title", "Mod configs"), new ModListPage(model, platform));
    }

    public ModListModel getModel(){
        return this.model;
    }

    private void onSearch(String text){
        this.model.setFilter(text);
        this.rebuild();
    }

    private void close(){
        if(this.getContext() instanceof ScreenRoot root)
            root.requestClose();
    }

    private void open(ModListModel.Entry entry){
        this.showProblem(null);
        if(entry.papyrus()){
            this.platform.show(ConfigScreenPage.createRoot(entry.modid(), this.platform));
            return;
        }
        this.showProblem(this.platform.openOtherModScreen(entry.modid()));
    }

    private void showProblem(Message message){
        this.problem.setVisible(message != null);
        if(message != null)
            this.problem.setText(message);
        this.relayout();
    }

    /**
     * Builds the headings and cards again from the model and scrolls back to the top.
     */
    private void rebuild(){
        this.grid.clear();
        this.cards.clear();
        this.addGroup(Message.translatable("papyrus.menu.group.papyrus", "Papyrus mods"), this.model.getPapyrusEntries());
        this.addGroup(Message.translatable("papyrus.menu.group.other", "Other mods"), this.model.getOtherEntries());
        if(this.cards.isEmpty()){
            Message empty = this.model.getFilter().isEmpty()
                ? Message.translatable("papyrus.menu.empty", "No mods have configs")
                : Message.translatable("papyrus.menu.no_match", "No mods match the search");
            this.grid.add(new Heading(empty, true));
        }
        this.scroll.relayout();
        this.scroll.getScroll().jumpTo(0);
    }

    private void addGroup(Message title, List<ModListModel.Entry> entries){
        if(entries.isEmpty())
            return;
        this.grid.add(new Heading(title, false));
        for(ModListModel.Entry entry : entries)
            this.cards.add(this.grid.add(new ModCard(entry)));
    }

    /**
     * Gives the cards the current counts, keeping the cards themselves so focus and scroll position stay.
     */
    private void refresh(){
        this.model.refreshCounts();
        List<ModListModel.Entry> entries = new ArrayList<>(this.model.getPapyrusEntries());
        entries.addAll(this.model.getOtherEntries());
        for(int i = 0; i < Math.min(entries.size(), this.cards.size()); i++)
            this.cards.get(i).setEntry(entries.get(i));
    }

    /**
     * Moves focus from a card to the next one in the direction of an arrow key. Up from the first row goes to the search.
     */
    private void moveFocus(ModCard from, int key){
        ScreenContext context = this.getContext();
        int index = this.cards.indexOf(from);
        if(context == null || index < 0)
            return;
        Rect current = from.getBounds();
        int step = key == Keys.UP || key == Keys.LEFT ? -1 : 1;
        ModCard target = null;
        if(key == Keys.LEFT || key == Keys.RIGHT){
            int next = index + step;
            if(next >= 0 && next < this.cards.size() && this.cards.get(next).getBounds().y() == current.y())
                target = this.cards.get(next);
        }else{
            int next = index;
            while(next >= 0 && next < this.cards.size() && this.cards.get(next).getBounds().y() == current.y())
                next += step;
            if(next >= 0 && next < this.cards.size()){
                int row = this.cards.get(next).getBounds().y();
                for(; next >= 0 && next < this.cards.size() && this.cards.get(next).getBounds().y() == row; next += step){
                    ModCard card = this.cards.get(next);
                    if(target == null || Math.abs(card.getBounds().x() - current.x()) < Math.abs(target.getBounds().x() - current.x()))
                        target = card;
                }
            }else if(key == Keys.UP){
                context.setFocus(this.search);
                return;
            }
        }
        if(target != null)
            this.focusCard(target);
    }

    private void focusCard(ModCard card){
        // In the first row the heading above it comes into view as well
        if(card.getBounds().y() == this.cards.get(0).getBounds().y())
            this.scroll.scrollTo(new Rect(0, 0, 1, 1));
        this.getContext().setFocus(card);
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        for(Widget child : this.children)
            child.attach(context);
        // The list shows again after a config screen, whose changes show in the counts
        this.refresh();
        if(!this.entered){
            this.entered = true;
            this.header.start(context.getClock(), 0);
            List<? extends Widget> parts = this.grid.getChildren();
            for(int i = 0; i < parts.size(); i++)
                ((Part)parts.get(i)).entrance.start(context.getClock(), i + 1);
        }
    }

    @Override
    public void detach(){
        this.pressed = null;
        for(Widget child : this.children)
            child.detach();
        super.detach();
    }

    @Override
    public List<? extends Widget> getChildren(){
        return this.children;
    }

    @Override
    public int getPreferredWidth(){
        return MAX_WIDTH + 2 * SIDE;
    }

    @Override
    public int getMinimumWidth(){
        return 160;
    }

    @Override
    public int getPreferredHeight(int width){
        return 240;
    }

    @Override
    protected void onBoundsChanged(Rect oldBounds){
        this.relayout();
    }

    private void relayout(){
        Rect bounds = this.getBounds();
        int side = bounds.width() > WIDE_ABOVE ? WIDE_SIDE : SIDE;
        int width = Math.max(0, Math.min(bounds.width() - 2 * side, MAX_WIDTH));
        int x = bounds.x() + (bounds.width() - width) / 2;
        int top = bounds.y() + (bounds.height() > TALL_ABOVE ? TALL_TOP : TOP);
        this.columnWidth = width;

        // The search field gives way to the title on narrow screens
        int buttons = Theme.BUTTON_HEIGHT + Theme.GAP;
        int titleWidth = this.getContext() == null ? 0 : 2 * this.getContext().getText().width(this.heading);
        int searchWidth = Math.max(MINIMUM_SEARCH_WIDTH, Math.min(SEARCH_WIDTH, width - buttons - titleWidth - 2 * Theme.GAP));
        searchWidth = Math.max(0, Math.min(searchWidth, width - buttons));
        this.titleRoom = Math.max(0, width - buttons - searchWidth - 2 * Theme.GAP);
        this.closeButton.setBounds(new Rect(x + width - Theme.BUTTON_HEIGHT, top + 2, Theme.BUTTON_HEIGHT, Theme.BUTTON_HEIGHT));
        this.search.setBounds(new Rect(x + width - buttons - searchWidth, top + 2, searchWidth, Theme.BUTTON_HEIGHT));

        int listTop = top + HEADER_HEIGHT - TOP_MARGIN;
        int listBottom = bounds.bottom() - Theme.GAP;
        if(this.problem.isVisible()){
            listBottom -= MESSAGE_HEIGHT + Theme.GAP;
            this.problem.setBounds(new Rect(x, listBottom + 2, width, MESSAGE_HEIGHT));
        }else
            this.problem.setBounds(Rect.EMPTY);
        this.scroll.setBounds(new Rect(x - MARGIN, listTop, width + 2 * MARGIN + ScrollPanel.BAR_SPACE, Math.max(0, listBottom - listTop)));
        this.scroll.relayout();
    }

    @Override
    public void tick(){
        if(!this.focusedSearch && this.getContext() != null){
            this.focusedSearch = true;
            this.getContext().setFocus(this.search);
        }
        for(Widget child : this.children)
            child.tick();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        ThemeColours.update(null);
        Rect search =this.search.getBounds();
        int x = this.closeButton.getBounds().right() - this.columnWidth;
        int top = search.y() - 2;
        TextMetrics text = context.getText();

        this.header.push(context);
        context.pushTransform();
        context.translate(x, top);
        context.scale(2, 2);
        context.text(text.shorten(text.translate(this.heading), this.titleRoom / 2), 0, 0, Theme.TEXT, false);
        context.popTransform();
        context.text(text.shorten(text.translate(this.subtitle), this.columnWidth), x + 1, top + SUBTITLE_OFFSET, Theme.TEXT_MUTED, false);
        this.search.render(context, mouseX, mouseY);
        this.closeButton.render(context, mouseX, mouseY);
        this.header.pop(context);

        this.scroll.render(context, mouseX, mouseY);
        if(this.problem.isVisible())
            this.problem.render(context, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        this.pressed = null;
        for(int i = this.children.size() - 1; i >= 0; i--){
            Widget child = this.children.get(i);
            if(!child.isVisible() || !child.getBounds().contains(input.x(), input.y()))
                continue;
            if(child.mouseClicked(input, doubleClick)){
                this.pressed = child;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        Widget child = this.pressed;
        this.pressed = null;
        return child != null && child.mouseReleased(input);
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        return this.pressed != null && this.pressed.mouseDragged(input, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        // The wheel scrolls the cards from anywhere on the page
        Rect area = this.scroll.getBounds();
        return this.scroll.mouseScrolled(area.x(), area.y(), scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyInput input){
        ScreenContext context = this.getContext();
        if(context == null)
            return false;
        if(input.hasControl() && input.is(Keys.F)){
            context.setFocus(this.search);
            return true;
        }
        if(context.getFocus() == this.search && !this.cards.isEmpty()
            && (input.is(Keys.DOWN) || input.is(Keys.ENTER) || input.is(Keys.KEYPAD_ENTER))){
            this.focusCard(this.cards.get(0));
            return true;
        }
        return false;
    }

    private int columns(){
        if(this.columnWidth > THREE_COLUMNS_ABOVE)
            return 3;
        return this.columnWidth < ONE_COLUMN_BELOW ? 1 : 2;
    }

    /**
     * Puts the cards in columns, each group below its heading.
     */
    private final class CardLayout implements Layout {

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return MAX_WIDTH;
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return 100;
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            return this.place(children, null);
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            this.place(children, area);
        }

        /**
         * @param area where to put the widgets, {@code null} to only measure
         * @return the height they take
         */
        private int place(List<? extends Widget> children, Rect area){
            int width = ModListPage.this.columnWidth;
            int columns = ModListPage.this.columns();
            int cardWidth = Math.max(0, (width - CARD_GAP * (columns - 1)) / columns);
            int y = TOP_MARGIN, column = 0;
            for(Widget child : children){
                if(child instanceof ModCard){
                    if(area != null)
                        child.setBounds(new Rect(area.x() + MARGIN + column * (cardWidth + CARD_GAP), area.y() + y, cardWidth, CARD_HEIGHT));
                    if(++column == columns){
                        column = 0;
                        y += CARD_HEIGHT + CARD_GAP;
                    }
                    continue;
                }
                if(column > 0){
                    column = 0;
                    y += CARD_HEIGHT + CARD_GAP;
                }
                if(y > TOP_MARGIN)
                    y += GROUP_GAP;
                if(((Heading)child).centered)
                    y += EMPTY_OFFSET;
                if(area != null)
                    child.setBounds(new Rect(area.x() + MARGIN, area.y() + y, width, HEADING_HEIGHT));
                y += HEADING_HEIGHT;
            }
            if(column > 0)
                y += CARD_HEIGHT + CARD_GAP;
            return y;
        }
    }

    /**
     * A part of the grid, which comes in after the ones before it when the page opens.
     */
    private abstract static class Part extends WidgetBase {

        final Entrance entrance = new Entrance();

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            this.entrance.push(context);
            this.draw(context, mouseX, mouseY);
            this.entrance.pop(context);
        }

        abstract void draw(DrawContext context, int mouseX, int mouseY);

        @Override
        public int getPreferredWidth(){
            return 0;
        }

        @Override
        public int getPreferredHeight(int width){
            return this.getBounds().height();
        }
    }

    /**
     * The name of a group, or the message in place of the cards.
     */
    private static final class Heading extends Part {

        private final Message text;
        private final boolean centered;

        Heading(Message text, boolean centered){
            this.text = text;
            this.centered = centered;
        }

        @Override
        void draw(DrawContext context, int mouseX, int mouseY){
            Rect bounds = this.getBounds();
            TextMetrics metrics = context.getText();
            String shown = metrics.shorten(metrics.translate(this.text), bounds.width());
            int x = this.centered ? bounds.x() + (bounds.width() - metrics.width(shown)) / 2 : bounds.x();
            context.text(shown, x, bounds.y() + 1, Theme.TEXT_MUTED, false);
        }

        @Override
        public void narrate(Narration narration){
            narration.title(this.text);
        }
    }

    /**
     * One mod: its icon, name and a line about it. Lifts under the mouse and opens the config screen when used.
     */
    private final class ModCard extends Part {

        private final Interaction interaction = new Interaction();
        private ModListModel.Entry entry;
        private Message detail;

        ModCard(ModListModel.Entry entry){
            this.setEntry(entry);
        }

        void setEntry(ModListModel.Entry entry){
            this.entry = entry;
            if(entry.notDefault() > 0){
                this.detail = Message.translatable("papyrus.menu.changed", "%s changed", entry.notDefault());
                return;
            }
            String version = ModListPage.this.platform.getModVersion(entry.modid());
            if(version != null)
                this.detail = PageDialogs.text("about.version", "Version %s", version);
            else if(entry.papyrus())
                this.detail = Message.translatable("papyrus.menu.all_default", "All values are default");
            else
                this.detail = Message.translatable("papyrus.menu.own_screen", "Its own config screen");
        }

        @Override
        public boolean isFocusable(){
            return true;
        }

        @Override
        void draw(DrawContext context, int mouseX, int mouseY){
            Rect bounds = this.getBounds();
            ScreenContext screen = this.getContext();
            boolean keyboard = this.isFocused() && screen != null && screen.isKeyboardFocus();
            this.interaction.update(context, keyboard || this.isHovered(mouseX, mouseY));
            float hover = this.interaction.hover();

            context.pushTransform();
            context.translate(0, -1.5f * hover);
            Shapes.pushScale(context, bounds, 1 + 0.02f * hover - 0.025f * this.interaction.press());
            Shapes.shadow(context, bounds, Theme.CARD_RADIUS, 4, 0.05f + 0.07f * hover);
            Shapes.round(context, bounds, Theme.CARD_RADIUS, Shapes.mix(Theme.CARD, Theme.CARD_HOVER, hover));
            int accent = Math.round(ACCENT_HEIGHT * hover);
            if(accent > 0)
                Shapes.round(context, bounds.x(), bounds.y() + (bounds.height() - accent) / 2, 2, accent, 1, Theme.ACCENT);
            int iconX = bounds.x() + ICON_INSET, iconY = bounds.y() + ICON_INSET;
            ModIcon.draw(context, ModListPage.this.platform, this.entry.modid(), this.entry.name(), iconX, iconY, ICON_SIZE);

            TextMetrics text = context.getText();
            int width = Math.max(0, bounds.width() - TEXT_LEFT - TEXT_RIGHT);
            context.text(text.shorten(this.entry.name(), width), bounds.x() + TEXT_LEFT, bounds.y() + 11, Theme.TEXT, false);
            context.text(text.shorten(text.translate(this.detail), width), bounds.x() + TEXT_LEFT, bounds.y() + 22, Theme.TEXT_MUTED, false);
            if(keyboard)
                Shapes.ring(context, bounds, Theme.CARD_RADIUS, Theme.FOCUS_OUTLINE);
            context.popTransform();
            context.popTransform();
        }

        private void use(){
            if(this.getContext() == null)
                return;
            this.interaction.press(this);
            this.getContext().playClickSound();
            ModListPage.this.open(this.entry);
        }

        @Override
        public boolean mouseClicked(MouseInput input, boolean doubleClick){
            if(!input.isLeft() || !this.isHovered(input.x(), input.y()))
                return false;
            this.use();
            return true;
        }

        @Override
        public boolean keyPressed(KeyInput input){
            if(input.isActivate()){
                this.use();
                return true;
            }
            if(input.hasShift() || input.hasControl() || input.hasAlt())
                return false;
            if(!input.is(Keys.UP) && !input.is(Keys.DOWN) && !input.is(Keys.LEFT) && !input.is(Keys.RIGHT))
                return false;
            ModListPage.this.moveFocus(this, input.key());
            return true;
        }

        @Override
        public List<Message> getTooltip(){
            ScreenContext screen = this.getContext();
            if(screen == null || screen.getText().width(this.entry.name()) <= this.getBounds().width() - TEXT_LEFT - TEXT_RIGHT)
                return List.of();
            return List.of(Message.literal(this.entry.name()));
        }

        @Override
        public void narrate(Narration narration){
            narration.title(Message.literal(this.entry.name()));
            if(this.entry.notDefault() > 0)
                narration.hint(this.detail);
        }
    }
}
