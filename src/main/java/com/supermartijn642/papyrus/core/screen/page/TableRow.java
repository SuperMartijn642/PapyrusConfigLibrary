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
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * A table category as one table in a card: a line of column names, then one line per subsection with its name and an
 * editor per column. Resetting goes through the section's header; the details pane or tooltip shows a cell's problems.
 */
final class TableRow extends ContainerWidget implements CardRow {

    private static final int CELL_PADDING = 4;
    private static final int LINE_HEIGHT = 26;

    private final ConfigScreenPage page;
    private final SectionNode section;
    private final Card card = new Card();
    private final List<Column> columns = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    private int depth;
    private int headerHeight;
    private boolean rendered;
    private int mouseX = Integer.MIN_VALUE, mouseY = Integer.MIN_VALUE;

    private record Column(String key, Message name) {
    }

    /**
     * @param editable whether the editor was made for an editable value; editors read that only when they're made
     * @param dimmed   how far the editor is faded out because it can't be used
     */
    private record Cell(ValueEdit<?> edit, ValueEditor<?> editor, boolean editable, AnimatedValue dimmed) {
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

    TableRow(ConfigScreenPage page, SectionNode section, int depth, boolean advanced){
        super(new TableLayout());
        ((TableLayout)this.getLayout()).table = this;
        this.page = page;
        this.section = section;
        this.depth = depth;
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
                ValueEditor<?> editor = edit == null ? null : this.add(page.createEditor(edit));
                line.cells.add(new Cell(edit, editor, edit != null && edit.isEditable(), new AnimatedValue(0, 160, true)));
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
                if(cell.editor() != null && ValueRow.containsWidget(cell.editor(), widget))
                    return cell.edit();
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
                if(cell.editor() != null && cell.edit().isEditable() != cell.editable()){
                    changed = true;
                    break;
                }
            }
        }
        if(!changed)
            return;
        this.clear();
        for(Line line : this.lines){
            for(int i = 0; i < line.cells.size(); i++){
                Cell cell = line.cells.get(i);
                if(cell.editor() == null)
                    continue;
                if(cell.edit().isEditable() != cell.editable()){
                    this.page.releaseEditor(cell.edit(), cell.editor());
                    cell = new Cell(cell.edit(), this.page.createEditor(cell.edit()), cell.edit().isEditable(), cell.dimmed());
                    line.cells.set(i, cell);
                }
                this.add(cell.editor());
            }
        }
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
    private int indent(){
        return ValueRow.INSET + Math.max(0, this.depth - 1) * ValueRow.INDENT;
    }

    private int columnWidth(int width){
        int available = width - this.indent() - RowFlattener.TABLE_NAME_WIDTH - CELL_PADDING;
        return this.columns.isEmpty() ? 0 : Math.max(20, available / this.columns.size());
    }

    private int lineHeight(Line line, int columnWidth){
        int height = LINE_HEIGHT;
        for(Cell cell : line.cells){
            if(cell.editor() != null)
                height = Math.max(height, cell.editor().getPreferredHeight(editorWidth(cell.editor(), columnWidth)) + 6);
        }
        return height;
    }

    private static int editorWidth(ValueEditor<?> editor, int columnWidth){
        int available = Math.max(0, columnWidth - 2 * CELL_PADDING);
        return editor.isWide() ? available : Math.min(editor.getPreferredWidth(), available);
    }

    private int computeHeight(int width){
        int columnWidth = this.columnWidth(width);
        int height = this.page.getTextMetrics().lineHeight() + 8;
        for(Line line : this.lines)
            height += this.lineHeight(line, columnWidth);
        return height + 2;
    }

    private void arrange(Rect area){
        // Nothing to place before the list gave the row a size
        if(area.width() <= 0)
            return;
        int columnWidth = this.columnWidth(area.width());
        int left = area.x() + this.indent() + RowFlattener.TABLE_NAME_WIDTH;
        this.headerHeight = this.page.getTextMetrics().lineHeight() + 8;
        int y = area.y() + this.headerHeight;
        for(Line line : this.lines){
            int height = this.lineHeight(line, columnWidth);
            line.bounds = new Rect(area.x(), y, area.width(), height);
            for(int i = 0; i < line.cells.size(); i++){
                ValueEditor<?> editor = line.cells.get(i).editor();
                if(editor == null)
                    continue;
                int editorWidth = editorWidth(editor, columnWidth);
                int editorHeight = Math.max(0, Math.min(editor.getPreferredHeight(editorWidth), height - 4));
                editor.setBounds(new Rect(left + i * columnWidth + CELL_PADDING, y + (height - editorHeight) / 2, editorWidth, editorHeight));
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
        int left = bounds.x() + this.indent();
        int columnWidth = this.columnWidth(bounds.width());
        int cellsLeft = left + RowFlattener.TABLE_NAME_WIDTH;

        this.card.getEntrance().push(context);
        // Each line has its own highlight and unsaved bar, so the card as a whole gets neither
        this.card.draw(context, bounds, false, false);

        // Column names
        int headerY = bounds.y() + 5;
        for(int i = 0; i < this.columns.size(); i++){
            String name = text.shorten(text.translate(this.columns.get(i).name()), Math.max(0, columnWidth - 2 * CELL_PADDING));
            context.text(name, cellsLeft + i * columnWidth + CELL_PADDING, headerY, Theme.TEXT_MUTED, false);
        }
        divider(context, bounds, bounds.y() + this.headerHeight - 1);

        // Only items: the lines' names are short on room, so no coloured squares
        int iconSpace = 0;
        for(Line line : this.lines){
            if(!this.page.getIcons().get(line.section).isEmpty())
                iconSpace = EntryIcons.SPACE;
        }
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
            String name = text.shorten(text.translate(line.section.getName()), RowFlattener.TABLE_NAME_WIDTH - iconSpace - Theme.GAP);
            context.text(name, left + iconSpace, textY, Theme.TEXT, false);
            boolean unsaved = false;
            for(int i = 0; i < line.cells.size(); i++){
                Cell cell = line.cells.get(i);
                if(cell.editor() == null)
                    continue;
                int columnLeft = cellsLeft + i * columnWidth;
                if(lineHovered && mouseX >= columnLeft && mouseX < columnLeft + columnWidth)
                    this.page.selectHovered(cell.edit());
                unsaved |= cell.edit().isChanged();
                Rect cellBounds = cell.editor().getBounds();
                if(this.page.hasDetailsPane() && this.page.getSelected() == cell.edit())
                    Shapes.round(context, columnLeft, lineBounds.y() + 2, columnWidth, lineBounds.height() - 4, 3, Theme.ROW_SELECTED);

                float target = cell.edit().isEditable() ? 0 : 1;
                if(!this.rendered)
                    cell.dimmed().jump(target);
                cell.dimmed().set(target, clock);
                context.pushAlpha(1 - 0.6f * cell.dimmed().get(clock));
                cell.editor().render(context, mouseX, mouseY);
                context.popAlpha();
                if(cell.edit().isNotDefault())
                    context.fill(cellBounds.x() - 3, cellBounds.y() - 1, 2, 2, Theme.TEXT);
                if(cell.edit().isInvalid())
                    Shapes.ring(context, cellBounds.x() - 1, cellBounds.y() - 1, cellBounds.width() + 2, cellBounds.height() + 2, Theme.RADIUS, Theme.TEXT_INVALID);
            }
            if(unsaved)
                context.fill(bounds.x() + 2, lineBounds.y() + (lineBounds.height() - 14) / 2, 2, 14, Theme.TEXT_CHANGED);
        }
        this.rendered = true;
        this.card.getEntrance().pop(context);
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

    @Override
    public List<Message> getTooltip(){
        Cell cell = this.cellAt(this.mouseX, this.mouseY);
        if(cell == null)
            return List.of();
        List<Message> tooltip = new ArrayList<>();
        tooltip.add(cell.edit().getName());
        if(!cell.edit().getProblems().isEmpty())
            tooltip.addAll(cell.edit().getProblems());
        else if(cell.edit().isNotDefault() || cell.edit().isSetForWorld())
            tooltip.add(RowText.notDefault(cell.edit()));
        if(RowText.isMarkedForAllWorlds(cell.edit()))
            tooltip.add(RowText.forAllWorlds());
        Message reason = this.page.getInactiveReason(cell.edit());
        if(reason != null)
            tooltip.add(reason);
        return tooltip;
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
