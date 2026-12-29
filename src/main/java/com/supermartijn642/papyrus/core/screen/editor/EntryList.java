package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.api.screen.editor.Choice;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.api.screen.editor.ValueEditor;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.core.screen.widget.IconButton;
import com.supermartijn642.papyrus.core.screen.widget.Icons;
import com.supermartijn642.papyrus.core.screen.widget.NarrationScope;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The rows of a list: each entry has a drag handle, its editor and a remove button, and below them a field that adds
 * entries from typed or pasted text. Reports every change to its owner, which makes the value out of the entries.
 */
public class EntryList<E> extends ContainerWidget {

    private final EditorContext<?> parent;
    private final ValueType<E> entryType;
    private final Function<EditorContext<E>,ValueEditor<E>> editors;
    private final Runnable changed;
    private final int maxEntries;
    private final ContainerWidget rows = new ContainerWidget(Layouts.column(Theme.GAP));
    private final ContainerWidget addRow;
    private final List<Row> entries = new ArrayList<>();
    private final PasteField addField;
    private final ChoiceDialog<E> suggestions;
    private Function<String,Split> splitter = text -> new Split(PasteParser.parse(text), "");
    private Consumer<String> markerListener = marker -> {
    };
    private boolean skipDuplicates;
    private Row dragged;
    private int dropIndex = -1;

    /**
     * @param suggestions the choices for the button beside the add field, or null for no button
     * @param editors     makes the editor of a row
     * @param changed     called after the entries changed or an entry became (in)valid
     */
    public EntryList(EditorContext<?> parent, ValueType<E> entryType, Supplier<? extends Collection<Choice<E>>> suggestions,
                     Function<EditorContext<E>,ValueEditor<E>> editors, int maxEntries, Runnable changed){
        super(Layouts.column(Theme.GAP));
        this.parent = parent;
        this.entryType = entryType;
        this.editors = editors;
        this.maxEntries = maxEntries;
        this.changed = changed;
        this.add(this.rows);
        this.addRow = this.add(new ContainerWidget(suggestions == null ? Layouts.row(Theme.GAP, 1, 0) : Layouts.row(Theme.GAP, 1, 0, 0)));
        String hint = entryType.getHint();
        this.addField = this.addRow.add(new PasteField(Message.literal(hint == null ? "" : hint), this::submit));
        this.addField.responder(text -> this.showAddState(null));
        this.addField.setEditable(parent.isEditable());
        IconButton plus = this.addRow.add(new IconButton(Theme.ICON_ADD, Message.translatable("papyrus.editor.list.add", "Add"),
            () -> this.submit(this.addField.getText())));
        plus.setEnabled(parent.isEditable());
        if(suggestions == null)
            this.suggestions = null;
        else{
            this.suggestions = new ChoiceDialog<>(parent.getName(), suggestions, true, this::addPicked);
            IconButton pick = this.addRow.add(new IconButton(Theme.ICON_SEARCH,
                Message.translatable("papyrus.editor.picker.open", "Pick from a list"), this::openSuggestions));
            pick.setEnabled(parent.isEditable());
        }
    }

    /**
     * Sets how pasted or typed text becomes separate entries. Entries are split with the {@link PasteParser} by default.
     */
    public void setSplitter(Function<String,Split> splitter){
        this.splitter = splitter;
    }

    /**
     * Makes the list ignore entries it already has when they are typed, pasted or picked, for values that drop duplicates
     * themselves, such as a filter.
     */
    public void setSkipDuplicates(boolean skipDuplicates){
        this.skipDuplicates = skipDuplicates;
    }

    /**
     * Called with the marker of a split when its entries were added, or when the text was just the marker.
     */
    public void setMarkerListener(Consumer<String> markerListener){
        this.markerListener = markerListener;
    }

    /**
     * The entries in a text, and the marker in front of them that changes the whole list, such as the {@code !} of a filter.
     */
    public record Split(List<String> entries, String marker) {
    }

    // State

    public List<E> getValues(){
        List<E> values = new ArrayList<>();
        for(Row row : this.entries)
            values.add(row.context.getValue());
        return values;
    }

    public boolean isInvalid(){
        for(Row row : this.entries){
            if(row.context.isInvalid())
                return true;
        }
        return false;
    }

    /**
     * The entries as text, with the invalid ones as typed.
     */
    public List<String> getTexts(){
        List<String> texts = new ArrayList<>();
        for(Row row : this.entries)
            texts.add(row.context.isInvalid() ? row.context.getInvalidText() : this.entryType.toText(row.context.getValue()));
        return texts;
    }

    /**
     * The problems of the invalid entries, numbered.
     */
    public List<Message> getProblems(){
        List<Message> problems = new ArrayList<>();
        for(int i = 0; i < this.entries.size(); i++){
            ChildContext<E> context = this.entries.get(i).context;
            if(!context.isInvalid())
                continue;
            for(Message problem : context.getProblems())
                problems.add(Message.translatable("papyrus.type.list.entry", "Entry %s: %s", i + 1, problem));
        }
        return problems;
    }

    /**
     * Shows the values without reporting a change: the rows are refreshed in place when the count is the same.
     */
    public void setValues(List<E> values){
        if(values.size() == this.entries.size()){
            for(int i = 0; i < values.size(); i++)
                this.entries.get(i).show(values.get(i));
            return;
        }
        this.entries.clear();
        for(E value : values)
            this.entries.add(new Row(value));
        this.rebuildRows();
    }

    /**
     * The state of every row, with the invalid ones as typed, for showing the same rows again after undo or redo.
     */
    public List<ChildContext.State<E>> captureRows(){
        List<ChildContext.State<E>> states = new ArrayList<>();
        for(Row row : this.entries)
            states.add(row.context.capture());
        return states;
    }

    /**
     * Shows rows as captured, including the invalid ones, without reporting a change.
     */
    public void restoreRows(List<ChildContext.State<E>> states){
        this.entries.clear();
        for(ChildContext.State<E> state : states){
            Row row = new Row(state.value());
            row.context.restore(state);
            row.editor.showValue(state.value());
            this.entries.add(row);
        }
        this.rebuildRows();
    }

    private void rebuildRows(){
        this.rows.clear();
        for(Row row : this.entries)
            this.rows.add(row);
        this.relayout();
    }

    public void closeDialogs(){
        if(this.suggestions != null)
            this.suggestions.close();
    }

    // Adding

    private void showAddState(Message error){
        this.addField.setInvalid(error != null);
        if(error != null)
            this.addField.setTooltip(error);
        else
            this.addField.setTooltip(List.of());
    }

    private boolean isFull(){
        return this.entries.size() >= this.maxEntries;
    }

    /**
     * Adds the entries in the text. The ones that can't be added stay in the field, marked in red. Everything the submit
     * changes is one undo step.
     */
    void submit(String text){
        this.parent.beginGroup();
        try{
            this.submitText(text);
        }finally{
            this.parent.endGroup();
        }
    }

    private void submitText(String text){
        List<String> failed = new ArrayList<>();
        Message error = null;
        boolean added = false;
        Split split = this.splitter.apply(text);
        for(String piece : split.entries()){
            if(this.isFull()){
                error = Message.translatable("papyrus.editor.list.full", "The list can't have more than %s entries", this.maxEntries);
                failed.add(piece);
                continue;
            }
            TextParsing.Result<E> result = TextParsing.tryParse(this.entryType, piece);
            if(result.isValid()){
                if(this.skipDuplicates && this.contains(result.value()))
                    continue;
                this.addEntry(result.value());
                added = true;
            }else{
                error = result.problem();
                failed.add(piece);
            }
        }
        // The marker, such as the ! of a filter, counts when entries were added or when nothing failed (it stands alone, or
        // every entry was already there); else it stays in front of the entries that failed
        boolean markerCounts = !split.marker().isEmpty() && (added || failed.isEmpty());
        this.addField.setText((split.marker().isEmpty() || markerCounts ? "" : split.marker()) + this.joinPieces(failed));
        this.showAddState(error);
        if(markerCounts)
            this.markerListener.accept(split.marker());
        if(added)
            this.rebuildRows();
        if(added || markerCounts)
            this.changed.run();
    }

    private String joinPieces(List<String> pieces){
        List<String> quoted = new ArrayList<>();
        for(String piece : pieces)
            quoted.add(piece.contains(",") && PasteParser.parse(piece).size() > 1 ? "\"" + piece.replace("\"", "\\\"") + "\"" : piece);
        return String.join(", ", quoted);
    }

    private boolean contains(E value){
        for(Row row : this.entries){
            if(!row.context.isInvalid() && this.entryType.areEqual(row.context.getValue(), value))
                return true;
        }
        return false;
    }

    private void addPicked(E value){
        if(this.isFull() || this.skipDuplicates && this.contains(value))
            return;
        this.addEntry(value);
        this.rebuildRows();
        this.changed.run();
    }

    private void addEntry(E value){
        Row row = new Row(value);
        row.fadeIn();
        this.entries.add(row);
    }

    private void openSuggestions(){
        if(this.getContext() != null && this.suggestions != null)
            this.suggestions.open(this.getContext(), null);
    }

    // Moving and removing

    private void remove(Row row){
        this.entries.remove(row);
        this.rebuildRows();
        this.changed.run();
    }

    private void move(Row row, int target){
        this.entries.remove(row);
        this.entries.add(Math.max(0, Math.min(this.entries.size(), target)), row);
        this.rebuildRows();
        this.changed.run();
    }

    private void moveBy(Row row, int delta){
        int from = this.entries.indexOf(row);
        int to = from + delta;
        if(from < 0 || to < 0 || to >= this.entries.size())
            return;
        this.move(row, to);
        if(this.getContext() != null)
            this.getContext().setFocus(row.handle);
    }

    private void startDrag(Row row){
        this.dragged = row;
        this.dropIndex = this.entries.indexOf(row);
    }

    private void dragTo(double mouseY){
        if(this.dragged == null)
            return;
        this.dropIndex = this.dropIndexAt(mouseY);
    }

    /**
     * The place the dragged row would take: the number of other rows that lie above the mouse.
     */
    private int dropIndexAt(double mouseY){
        int index = 0;
        for(Row other : this.entries){
            if(other == this.dragged)
                continue;
            Rect bounds = other.getBounds();
            if(bounds.y() + bounds.height() / 2.0 < mouseY)
                index++;
        }
        return index;
    }

    private void drop(){
        Row row = this.dragged;
        int target = this.dropIndex;
        this.dragged = null;
        this.dropIndex = -1;
        if(row != null && target != this.entries.indexOf(row))
            this.move(row, target);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        super.render(context, mouseX, mouseY);
        if(this.dragged != null && this.dropIndex >= 0)
            this.renderDropMarker(context);
    }

    private void renderDropMarker(DrawContext context){
        List<Row> others = new ArrayList<>(this.entries);
        others.remove(this.dragged);
        if(others.isEmpty())
            return;
        Rect bounds = this.rows.getBounds();
        int y;
        if(this.dropIndex < others.size())
            y = others.get(this.dropIndex).getBounds().y() - Theme.GAP / 2 - 1;
        else{
            Rect last = others.get(others.size() - 1).getBounds();
            y = last.y() + last.height() + Theme.GAP / 2 - 1;
        }
        Shapes.round(context, bounds.x(), y, bounds.width(), 2, 1, Theme.ACCENT);
    }

    @Override
    public void detach(){
        this.closeDialogs();
        this.dragged = null;
        this.dropIndex = -1;
        super.detach();
    }

    /**
     * One entry: [drag handle] [editor] [remove] on a rounded background.
     */
    private final class Row extends ContainerWidget implements NarrationScope {

        private static final int PADDING = 2;

        private final ChildContext<E> context;
        private final ValueEditor<E> editor;
        private final DragHandle handle;
        private final AnimatedValue appear = new AnimatedValue(1, Theme.SLIDE_MILLIS, true);
        private final AnimatedValue hover = new AnimatedValue(0, Theme.HOVER_MILLIS, true);

        private Row(E value){
            super(Layouts.row(Theme.GAP, 0, 1, 0));
            this.context = new ChildContext<>(EntryList.this.parent, EntryList.this.entryType, EntryList.this.parent.getName(), value,
                value, EntryList.this.changed);
            this.handle = this.add(new DragHandle(this));
            this.editor = this.add(EntryList.this.editors.apply(this.context));
            IconButton remove = this.add(new IconButton(Theme.ICON_REMOVE, Message.translatable("papyrus.editor.list.remove", "Remove"),
                () -> EntryList.this.remove(this)));
            boolean editable = EntryList.this.parent.isEditable();
            this.handle.setEnabled(editable);
            remove.setEnabled(editable);
        }

        private void show(E value){
            this.context.reset(value);
            this.editor.showValue(value);
        }

        @Override
        public Message getNarrationName(Widget child){
            return Message.translatable("papyrus.editor.list.entry_name", "Entry %s", EntryList.this.entries.indexOf(this) + 1);
        }

        /**
         * Fades the row in from the next frame on, for entries the player just added.
         */
        private void fadeIn(){
            this.appear.jump(0);
        }

        @Override
        public void relayout(){
            this.getLayout().arrange(this.getChildren(), this.getBounds().inset(PADDING));
        }

        @Override
        public int getPreferredWidth(){
            return super.getPreferredWidth() + 2 * PADDING;
        }

        @Override
        public int getMinimumWidth(){
            return super.getMinimumWidth() + 2 * PADDING;
        }

        @Override
        public int getPreferredHeight(int width){
            return super.getPreferredHeight(Math.max(0, width - 2 * PADDING)) + 2 * PADDING;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            AnimationClock clock = context.getClock();
            boolean dragged = EntryList.this.dragged == this;
            this.appear.set(1, clock);
            this.hover.set(this.isHovered(mouseX, mouseY) ? 1 : 0, clock);
            context.pushAlpha(this.appear.get(clock));
            int background = dragged ? Theme.ROW_SELECTED
                : Shapes.mix(Shapes.withAlpha(Theme.WELL, 0.55f), Shapes.withAlpha(Theme.TRACK_OFF, 0.45f), this.hover.get(clock));
            Shapes.round(context, this.getBounds(), Theme.RADIUS, background);
            super.render(context, mouseX, mouseY);
            context.popAlpha();
        }
    }

    /**
     * The grip of a row: drag it to move the row, or press Alt with Up or Down while it has focus.
     */
    private final class DragHandle extends WidgetBase {

        private static final int WIDTH = 12;

        private final Row row;
        private final AnimatedValue hover = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
        private boolean dragging;

        private DragHandle(Row row){
            this.row = row;
            this.setTooltip(Message.translatable("papyrus.editor.list.drag", "Drag to move"));
        }

        @Override
        public boolean isFocusable(){
            return this.isEnabled();
        }

        @Override
        public int getPreferredWidth(){
            return WIDTH;
        }

        @Override
        public int getPreferredHeight(int width){
            return Theme.BUTTON_HEIGHT;
        }

        @Override
        public boolean mouseClicked(MouseInput input, boolean doubleClick){
            if(!this.isEnabled() || !input.isLeft() || !this.isHovered(input.x(), input.y()))
                return false;
            if(this.isAttached())
                this.getContext().setFocus(this);
            this.dragging = true;
            EntryList.this.startDrag(this.row);
            return true;
        }

        @Override
        public boolean mouseDragged(MouseInput input, double dragX, double dragY){
            if(!this.dragging)
                return false;
            EntryList.this.dragTo(input.y());
            return true;
        }

        @Override
        public boolean mouseReleased(MouseInput input){
            if(!this.dragging)
                return false;
            this.dragging = false;
            EntryList.this.drop();
            return true;
        }

        @Override
        public boolean keyPressed(KeyInput input){
            if(!this.isEnabled() || !this.isFocused() || !input.hasAlt())
                return false;
            if(input.is(Keys.UP)){
                EntryList.this.moveBy(this.row, -1);
                return true;
            }
            if(input.is(Keys.DOWN)){
                EntryList.this.moveBy(this.row, 1);
                return true;
            }
            return false;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            Rect bounds = this.getBounds();
            AnimationClock clock = context.getClock();
            boolean keyboard = this.isFocused() && this.isAttached() && this.getContext().isKeyboardFocus();
            this.hover.set(this.isEnabled() && this.isHovered(mouseX, mouseY) ? 1 : 0, clock);
            int colour = this.dragging || keyboard ? Theme.ACCENT : Shapes.mix(Theme.TEXT_MUTED, Theme.TEXT, this.hover.get(clock));
            int size = Math.min(bounds.width(), bounds.height());
            Icons.draw(context, Theme.ICON_DRAG, bounds.x() + (bounds.width() - size) / 2, bounds.y() + (bounds.height() - size) / 2,
                size, colour);
            if(keyboard)
                Shapes.ring(context, bounds, Theme.RADIUS, Theme.FOCUS_OUTLINE);
        }

        @Override
        public void narrate(Narration narration){
            ChildContext<E> entry = this.row.context;
            Object shown = entry.isInvalid() ? entry.getInvalidText() : ValueTexts.shown(EntryList.this.entryType, entry.getValue());
            narration.title(Message.translatable("papyrus.editor.list.move", "Move %s", shown));
            narration.usage(Message.translatable("papyrus.editor.list.move.usage", "Hold Alt and press Up or Down to move it"));
        }
    }
}
