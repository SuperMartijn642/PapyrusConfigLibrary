package com.supermartijn642.papyrus.core.screen.page;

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
import com.supermartijn642.papyrus.core.screen.model.SectionNode;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.widget.ChildDescriber;
import com.supermartijn642.papyrus.core.screen.widget.IconButton;
import com.supermartijn642.papyrus.core.screen.widget.NarrationScope;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import com.supermartijn642.papyrus.core.screen.widget.TooltipAnchor;
import com.supermartijn642.papyrus.core.screen.widget.WidgetText;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.ToIntFunction;

/**
 * A table category as one table in a card: a line of column names, then one line per subsection with its name and an
 * editor per column. A column is at least as wide as its editors need, and the row names get the room the columns don't
 * use. A cell that isn't its default has a reset button, or a mark when the column has no room for one.
 */
final class TableRow extends ContainerWidget implements CardRow, TooltipAnchor, ChildDescriber, NarrationScope {

    private static final int CELL_PADDING = 4;
    private static final int LINE_HEIGHT = 26;
    private static final int RESET_SIZE = 14;
    /**
     * The room a reset button takes beside its cell's editor.
     */
    private static final int RESET_SPACE = RESET_SIZE + 2;

    private final ConfigScreenPage page;
    private final SectionNode section;
    private final Card card = new Card();
    private final List<Column> columns = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    private int depth;
    private boolean compact;
    private int headerHeight;
    private boolean rendered;
    private int mouseX = Integer.MIN_VALUE, mouseY = Integer.MIN_VALUE;

    private record Column(String key, Message name) {
    }

    /**
     * @param editable   whether the editor was made for an editable value; editors read that only when they're made
     * @param dimmed     how far the editor is faded out because it can't be used
     * @param resetShown how far the reset button is faded in
     */
    private record Cell(ValueEdit<?> edit, ValueEditor<?> editor, boolean editable, AnimatedValue dimmed, IconButton reset,
                        AnimatedValue resetShown) {
    }

    /**
     * The widths of the row names and of each column.
     */
    record Widths(int name, int[] columns) {
    }

    private static final class Line {

        final SectionNode section;
        final List<Cell> cells = new ArrayList<>();
        final AnimatedValue hover = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
        Rect bounds = Rect.EMPTY;

        Line(SectionNode section){
            this.section = section;
        }
    }

    /**
     * @param compact whether the cells use small editors, as the normal ones don't fit next to each other
     */
    TableRow(ConfigScreenPage page, SectionNode section, int depth, boolean advanced, boolean compact){
        super(new TableLayout());
        ((TableLayout)this.getLayout()).table = this;
        this.page = page;
        this.section = section;
        this.depth = depth;
        this.compact = compact;
        SessionTree tree = page.getTree();
        List<SectionNode> rows = RowFlattener.tableRows(tree, section, advanced);
        for(String key : RowFlattener.tableColumns(tree, section, advanced)){
            Message name = Message.literal(key);
            for(SectionNode row : rows){
                ValueEdit<?> edit = find(row, key, advanced);
                if(edit != null){
                    name = edit.getName();
                    break;
                }
            }
            this.columns.add(new Column(key, name));
        }
        for(SectionNode row : rows){
            Line line = new Line(row);
            for(Column column : this.columns){
                ValueEdit<?> edit = find(row, column.key(), advanced);
                if(edit == null){
                    line.cells.add(new Cell(null, null, false, null, null, null));
                    continue;
                }
                IconButton reset = new IconButton(Theme.ICON_RESET, resetText(edit), () -> page.resetValue(edit))
                    .size(RESET_SIZE).tint(Theme.CORAL);
                reset.spinOnPress();
                reset.setVisible(false);
                ValueEditor<?> editor = this.add(page.createEditor(edit, compact));
                this.add(reset);
                line.cells.add(new Cell(edit, editor, edit.isEditable(), new AnimatedValue(0, 160, true), reset,
                    new AnimatedValue(0, 140, true)));
            }
            this.lines.add(line);
        }
        this.setArrowNavigation(ArrowNavigation.GRID);
    }

    private static ValueEdit<?> find(SectionNode row, String key, boolean advanced){
        for(ValueEdit<?> edit : row.getValues()){
            if((advanced || !edit.getConfigValue().isAdvanced()) && edit.getConfigValue().getKey().equals(key))
                return edit;
        }
        return null;
    }

    private static Message resetText(ValueEdit<?> edit){
        return edit.isWorld() ? PageDialogs.text("reset_value_world", "Use the default for all worlds") : PageDialogs.text("reset_value", "Set to default");
    }

    /**
     * The least list width at which every editor of the table has the width it needs.
     *
     * @param minimum the least width of a value's editor
     */
    static int requiredWidth(SessionTree tree, SectionNode section, int depth, boolean advanced, ToIntFunction<ValueEdit<?>> minimum){
        List<SectionNode> rows = RowFlattener.tableRows(tree, section, advanced);
        int width = indent(depth) + RowFlattener.TABLE_NAME_WIDTH + CELL_PADDING;
        for(String key : RowFlattener.tableColumns(tree, section, advanced)){
            int column = 0;
            for(SectionNode row : rows){
                ValueEdit<?> edit = find(row, key, advanced);
                if(edit != null)
                    column = Math.max(column, minimum.applyAsInt(edit));
            }
            width += column + 2 * CELL_PADDING;
        }
        return width;
    }

    /**
     * Splits the width over the row names and the columns. The columns are equally wide unless one needs more than its
     * share. The names get more than their usual width only for room the columns can do without.
     *
     * @param available   the width for the names and the columns together
     * @param nameWanted  the width the longest row name takes
     * @param minimum     the least width of each column
     * @param comfortable the width of each column that fits its editor and reset button
     */
    static Widths split(int available, int nameWanted, int[] minimum, int[] comfortable){
        int name = Math.max(RowFlattener.TABLE_NAME_WIDTH, Math.min(nameWanted, available - Arrays.stream(comfortable).sum()));
        int rest = available - name;
        return new Widths(name, share(rest, Arrays.stream(comfortable).sum() <= rest ? comfortable : minimum));
    }

    private static int[] share(int available, int[] minimum){
        int count = minimum.length;
        int[] widths = new int[count];
        if(count == 0)
            return widths;
        if(Arrays.stream(minimum).sum() > available){
            Arrays.fill(widths, Math.max(20, available / count));
            return widths;
        }
        // Columns that need more than an equal share get what they need, the others share what is left
        int rest = available, open = count;
        boolean[] done = new boolean[count];
        for(int i = 0; i < count; i++){
            if(!done[i] && minimum[i] > rest / open){
                widths[i] = minimum[i];
                done[i] = true;
                rest -= minimum[i];
                open--;
                // The share of the others changed
                i = -1;
            }
        }
        for(int i = 0; i < count; i++){
            if(!done[i])
                widths[i] = rest / open;
        }
        return widths;
    }

    SectionNode getSection(){
        return this.section;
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
     * The value whose cell holds the widget, or null.
     */
    ValueEdit<?> findEdit(Widget widget){
        for(Line line : this.lines){
            for(Cell cell : line.cells){
                if(cell.editor() != null && (cell.reset() == widget || ValueRow.containsWidget(cell.editor(), widget)))
                    return cell.edit();
            }
        }
        return null;
    }

    /**
     * The editor in the value's cell, or null when the table doesn't have the value.
     */
    ValueEditor<?> getEditor(ValueEdit<?> edit){
        for(Line line : this.lines){
            for(Cell cell : line.cells){
                if(cell.editor() != null && cell.edit() == edit)
                    return cell.editor();
            }
        }
        return null;
    }

    /**
     * Remakes the editors of values that became editable or stopped being editable (their conditions changed).
     */
    void updateEditors(){
        boolean changed = false;
        for(Line line : this.lines){
            for(Cell cell : line.cells){
                if(cell.editor() == null)
                    continue;
                // The default for all worlds can change while the screen is open
                cell.reset().setTooltip(resetText(cell.edit()), Message.literal(RowText.valueText(cell.edit(), true)));
                changed |= cell.edit().isEditable() != cell.editable();
            }
        }
        if(changed)
            this.remakeEditors(false);
    }

    void setCompact(boolean compact){
        if(this.compact == compact)
            return;
        this.compact = compact;
        this.remakeEditors(true);
    }

    /**
     * @param all whether to remake every editor rather than those whose value became editable or stopped being it
     */
    private void remakeEditors(boolean all){
        Widget focus = this.getContext() == null ? null : this.getContext().getFocus();
        ValueEditor<?> refocused = null;
        int focusIndex = 0;
        List<Widget> children = new ArrayList<>();
        for(Line line : this.lines){
            for(int i = 0; i < line.cells.size(); i++){
                Cell cell = line.cells.get(i);
                if(cell.editor() == null)
                    continue;
                if(all || cell.edit().isEditable() != cell.editable()){
                    this.page.releaseEditor(cell.edit(), cell.editor());
                    boolean focused = focus != null && ValueRow.containsWidget(cell.editor(), focus);
                    if(focused)
                        focusIndex = ConfigScreenPage.focusIndex(cell.editor(), focus);
                    cell = new Cell(cell.edit(), this.page.createEditor(cell.edit(), this.compact), cell.edit().isEditable(), cell.dimmed(),
                        cell.reset(), cell.resetShown());
                    line.cells.set(i, cell);
                    if(focused)
                        refocused = cell.editor();
                }
                children.add(cell.editor());
                children.add(cell.reset());
            }
        }
        // The other cells stay attached, so typing or dragging in them goes on
        this.setChildren(children);
        if(refocused != null)
            ConfigScreenPage.focusEditor(this.getContext(), refocused, focusIndex);
    }

    /**
     * Every cell's value with its editor, for showing values after undo and resets.
     */
    void forEachCell(BiConsumer<ValueEdit<?>,ValueEditor<?>> consumer){
        for(Line line : this.lines){
            for(Cell cell : line.cells){
                if(cell.editor() != null)
                    consumer.accept(cell.edit(), cell.editor());
            }
        }
    }

    /**
     * From the card's left edge to the row names.
     */
    private static int indent(int depth){
        return ValueRow.INSET + Math.max(0, depth - 1) * ValueRow.INDENT;
    }

    /**
     * The room the items before the row names take. Only items: the names are short on room, so no coloured squares.
     */
    private int iconSpace(){
        for(Line line : this.lines){
            if(!this.page.getIcons().get(line.section).isEmpty())
                return EntryIcons.SPACE;
        }
        return 0;
    }

    private Widths widths(int width){
        TextMetrics text = this.page.getTextMetrics();
        int longest = 0;
        for(Line line : this.lines)
            longest = Math.max(longest, text.width(text.translate(line.section.getName())));
        int[] minimum = new int[this.columns.size()], comfortable = new int[this.columns.size()];
        for(int i = 0; i < this.columns.size(); i++){
            int least = 0, preferred = 0;
            for(Line line : this.lines){
                ValueEditor<?> editor = line.cells.get(i).editor();
                if(editor == null)
                    continue;
                least = Math.max(least, editor.getMinimumWidth());
                preferred = Math.max(preferred, editor.getPreferredWidth());
            }
            minimum[i] = least + 2 * CELL_PADDING;
            comfortable[i] = Math.max(minimum[i] + RESET_SPACE,
                Math.min(preferred + 2 * CELL_PADDING + RESET_SPACE, RowFlattener.TABLE_COLUMN_WIDTH));
        }
        return split(width - indent(this.depth) - CELL_PADDING, this.iconSpace() + longest + Theme.GAP, minimum, comfortable);
    }

    private int lineHeight(Line line, Widths widths){
        int height = LINE_HEIGHT;
        for(int i = 0; i < line.cells.size(); i++){
            ValueEditor<?> editor = line.cells.get(i).editor();
            if(editor != null)
                height = Math.max(height, editor.getPreferredHeight(editorWidth(editor, widths.columns()[i])) + 6);
        }
        return height;
    }

    private static int editorWidth(ValueEditor<?> editor, int columnWidth){
        int available = Math.max(0, columnWidth - 2 * CELL_PADDING);
        int width = editor.isWide() ? available : Math.min(editor.getPreferredWidth(), available);
        // Leaves the reset button its room where the editor can do without it
        if(width > available - RESET_SPACE && available - RESET_SPACE >= editor.getMinimumWidth())
            width = available - RESET_SPACE;
        return width;
    }

    private int computeHeight(int width){
        Widths widths = this.widths(width);
        int height = this.page.getTextMetrics().lineHeight() + 8;
        for(Line line : this.lines)
            height += this.lineHeight(line, widths);
        return height + 2;
    }

    private void arrange(Rect area){
        // Nothing to place before the list gave the row a size
        if(area.width() <= 0)
            return;
        Widths widths = this.widths(area.width());
        this.headerHeight = this.page.getTextMetrics().lineHeight() + 8;
        int y = area.y() + this.headerHeight;
        for(Line line : this.lines){
            int height = this.lineHeight(line, widths);
            line.bounds = new Rect(area.x(), y, area.width(), height);
            int x = area.x() + indent(this.depth) + widths.name();
            for(int i = 0; i < line.cells.size(); i++){
                Cell cell = line.cells.get(i);
                int columnWidth = widths.columns()[i];
                if(cell.editor() != null){
                    int editorWidth = editorWidth(cell.editor(), columnWidth);
                    int editorHeight = Math.max(0, Math.min(cell.editor().getPreferredHeight(editorWidth), height - 4));
                    cell.editor().setBounds(new Rect(x + CELL_PADDING, y + (height - editorHeight) / 2, editorWidth, editorHeight));
                    boolean room = columnWidth - 2 * CELL_PADDING - editorWidth >= RESET_SPACE;
                    cell.reset().setBounds(room ? new Rect(x + CELL_PADDING + editorWidth + RESET_SPACE - RESET_SIZE,
                        y + (height - RESET_SIZE) / 2, RESET_SIZE, RESET_SIZE) : Rect.EMPTY);
                }
                x += columnWidth;
            }
            y += height;
        }
    }

    private static void divider(DrawContext context, Rect bounds, int y){
        context.fill(bounds.x() + 8, y, Math.max(0, bounds.width() - 16), 1, Shapes.withAlpha(Theme.SEPARATOR, 0.6f));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        Rect bounds = this.getBounds();
        TextMetrics text = context.getText();
        AnimationClock clock = context.getClock();
        boolean hovered = this.isHovered(mouseX, mouseY);
        int left = bounds.x() + indent(this.depth);
        Widths widths = this.widths(bounds.width());
        int cellsLeft = left + widths.name();

        this.card.getEntrance().push(context);
        // Each line has its own highlight and unsaved bar, so the card as a whole gets neither
        this.card.draw(context, bounds, false, false);

        // Column names
        int headerY = bounds.y() + 5;
        int headerLeft = cellsLeft;
        for(int i = 0; i < this.columns.size(); i++){
            String name = text.shorten(text.translate(this.columns.get(i).name()), Math.max(0, widths.columns()[i] - 2 * CELL_PADDING));
            context.text(name, headerLeft + CELL_PADDING, headerY, Theme.TEXT_MUTED, false);
            headerLeft += widths.columns()[i];
        }
        divider(context, bounds, bounds.y() + this.headerHeight - 1);

        int iconSpace = this.iconSpace();
        for(int index = 0; index < this.lines.size(); index++){
            Line line = this.lines.get(index);
            Rect lineBounds = line.bounds;
            boolean lineHovered = hovered && lineBounds.contains(mouseX, mouseY);
            line.hover.set(lineHovered ? 1 : 0, clock);
            float hoverAmount = line.hover.get(clock);
            if(hoverAmount > 0)
                Shapes.round(context, lineBounds.inset(2, 1, 2, 1), 3, Shapes.withAlpha(Theme.CARD_HOVER, hoverAmount));
            if(index < this.lines.size() - 1)
                divider(context, bounds, lineBounds.bottom() - 1);
            int textY = lineBounds.y() + (lineBounds.height() - text.lineHeight() + 1) / 2;
            if(iconSpace > 0)
                this.page.getIcons().draw(context, line.section, left, lineBounds.y() + lineBounds.height() / 2, iconSpace);
            String name = text.shorten(text.translate(line.section.getName()), widths.name() - iconSpace - Theme.GAP);
            context.text(name, left + iconSpace, textY, Theme.TEXT, false);
            boolean unsaved = false;
            int columnLeft = cellsLeft;
            for(int i = 0; i < line.cells.size(); i++){
                Cell cell = line.cells.get(i);
                int columnWidth = widths.columns()[i];
                if(cell.editor() != null){
                    if(lineHovered && mouseX >= columnLeft && mouseX < columnLeft + columnWidth)
                        this.page.selectHovered(cell.edit());
                    unsaved |= cell.edit().isChanged();
                    if(this.page.hasDetailsPane() && this.page.getSelected() == cell.edit())
                        Shapes.round(context, columnLeft, lineBounds.y() + 2, columnWidth, lineBounds.height() - 4, 3, Theme.ROW_SELECTED);
                    this.renderCell(context, cell, mouseX, mouseY);
                }
                columnLeft += columnWidth;
            }
            if(unsaved)
                context.fill(bounds.x() + 2, lineBounds.y() + (lineBounds.height() - 14) / 2, 2, 14, Theme.TEXT_CHANGED);
        }
        this.rendered = true;
        this.card.getEntrance().pop(context);
    }

    private void renderCell(DrawContext context, Cell cell, int mouseX, int mouseY){
        AnimationClock clock = context.getClock();
        float dim = cell.edit().isEditable() ? 0 : 1;
        boolean resettable = cell.edit().isResettable() && cell.edit().isEditable();
        if(!this.rendered){
            cell.dimmed().jump(dim);
            cell.resetShown().jump(resettable ? 1 : 0);
        }
        cell.dimmed().set(dim, clock);
        cell.resetShown().set(resettable ? 1 : 0, clock);
        context.pushAlpha(1 - 0.6f * cell.dimmed().get(clock));
        cell.editor().render(context, mouseX, mouseY);
        context.popAlpha();

        Rect cellBounds = cell.editor().getBounds();
        float resetAlpha = cell.resetShown().get(clock);
        boolean room = cell.reset().getBounds().width() > 0;
        cell.reset().setEnabled(resettable);
        // Stays visible while it fades out
        cell.reset().setVisible(room && (resettable || resetAlpha > 0));
        if(cell.reset().isVisible()){
            context.pushAlpha(resetAlpha);
            cell.reset().render(context, mouseX, mouseY);
            context.popAlpha();
        }
        // Without a button a bar beside the editor says that the value isn't the default
        if(cell.edit().isNotDefault() && (!room || !resettable))
            context.fill(cellBounds.x() - 3, cellBounds.y() + 1, 2, Math.max(0, cellBounds.height() - 2), Theme.tint(Theme.CORAL));
        if(cell.edit().isInvalid())
            Shapes.ring(context, cellBounds.x() - 1, cellBounds.y() - 1, cellBounds.width() + 2, cellBounds.height() + 2, Theme.RADIUS, Theme.TEXT_INVALID);
    }

    private Cell cellAt(double x, double y){
        for(Line line : this.lines){
            if(!line.bounds.contains(x, y))
                continue;
            for(Cell cell : line.cells){
                if(cell.editor() != null && cell.editor().getBounds().contains(x, y))
                    return cell;
            }
        }
        return null;
    }

    private Line lineOf(Cell cell){
        for(Line line : this.lines){
            if(line.cells.contains(cell))
                return line;
        }
        return null;
    }

    private Message title(Cell cell){
        return WidgetText.value(this.lineOf(cell).section.getName(), cell.edit().getName());
    }

    /**
     * Adds what there is to say about the cell's value below its title.
     */
    private void addState(Cell cell, List<Message> tooltip){
        if(!cell.edit().getProblems().isEmpty())
            tooltip.addAll(cell.edit().getProblems());
        else if(cell.edit().isNotDefault() || cell.edit().isSetForWorld())
            tooltip.add(RowText.notDefault(cell.edit()));
        if(RowText.isMarkedForAllWorlds(cell.edit()))
            tooltip.add(RowText.forAllWorlds());
        Message reason = this.page.getInactiveReason(cell.edit());
        if(reason != null)
            tooltip.add(reason);
    }

    /**
     * The full name under the point, for a row or column name that is cut short.
     */
    private List<Message> nameTooltip(int x, int y){
        Rect bounds = this.getBounds();
        if(!bounds.contains(x, y))
            return List.of();
        TextMetrics text = this.page.getTextMetrics();
        Widths widths = this.widths(bounds.width());
        int left = bounds.x() + indent(this.depth);
        int columnLeft = left + widths.name();
        if(y < bounds.y() + this.headerHeight){
            for(int i = 0; i < this.columns.size(); i++){
                if(x >= columnLeft && x < columnLeft + widths.columns()[i])
                    return cutName(text, this.columns.get(i).name(), widths.columns()[i] - 2 * CELL_PADDING);
                columnLeft += widths.columns()[i];
            }
        }else if(x < columnLeft){
            for(Line line : this.lines){
                if(line.bounds.contains(x, y))
                    return cutName(text, line.section.getName(), widths.name() - this.iconSpace() - Theme.GAP);
            }
        }
        return List.of();
    }

    private static List<Message> cutName(TextMetrics text, Message name, int width){
        return text.width(text.translate(name)) > width ? List.of(name) : List.of();
    }

    @Override
    public List<Message> getTooltip(){
        Cell cell = this.cellAt(this.mouseX, this.mouseY);
        if(cell == null)
            return this.nameTooltip(this.mouseX, this.mouseY);
        List<Message> tooltip = new ArrayList<>();
        tooltip.add(this.title(cell));
        this.addState(cell, tooltip);
        return tooltip;
    }

    @Override
    public Rect getTooltipAnchor(double x, double y){
        for(Line line : this.lines){
            if(line.bounds.contains(x, y))
                return line.bounds;
        }
        Rect bounds = this.getBounds();
        Rect header = new Rect(bounds.x(), bounds.y(), bounds.width(), this.headerHeight);
        return header.contains(x, y) ? header : null;
    }

    @Override
    public List<Message> describeTooltip(Widget child, List<Message> lines){
        for(Line line : this.lines){
            for(Cell cell : line.cells){
                if(cell.editor() == null || cell.reset() != child && !ValueRow.containsWidget(cell.editor(), child))
                    continue;
                List<Message> tooltip = new ArrayList<>();
                tooltip.add(this.title(cell));
                tooltip.addAll(lines);
                // The reset button's own tooltip already says the default
                if(cell.reset() != child)
                    this.addState(cell, tooltip);
                return tooltip;
            }
        }
        return lines;
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        Cell cell = this.cellAt(input.x(), input.y());
        boolean used = super.mouseClicked(input, doubleClick);
        if(cell != null){
            this.page.select(cell.edit());
            return true;
        }
        return used;
    }

    @Override
    public Message getNarrationName(Widget child){
        for(Line line : this.lines){
            for(Cell cell : line.cells){
                if(cell.editor() != null && (cell.reset() == child || cell.editor() == child))
                    return this.title(cell);
            }
        }
        return null;
    }

    @Override
    public void narrate(Narration narration){
        narration.title(this.section.getName());
    }

    private static final class TableLayout implements Layout {

        private TableRow table;

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return 2 * ValueRow.INSET + RowFlattener.TABLE_NAME_WIDTH + this.table.columns.size() * RowFlattener.TABLE_COLUMN_WIDTH;
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return this.getPreferredWidth(children);
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            return this.table.computeHeight(width);
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            this.table.arrange(area);
        }
    }
}
