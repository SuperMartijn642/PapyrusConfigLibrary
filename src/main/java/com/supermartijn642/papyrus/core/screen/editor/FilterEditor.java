package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.editor.Choice;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.value.Filter;
import com.supermartijn642.papyrus.core.screen.widget.SegmentedChoice;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import com.supermartijn642.papyrus.core.types.FilterType;
import com.supermartijn642.papyrus.core.types.Texts;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

/**
 * Edits a filter: a choice between allowing only the entries and allowing everything but them, and the rows of entries
 * (ids, tags and mod ids) with a button to pick them from the registry when it is available.
 */
public class FilterEditor<T> extends EditorWidget<Filter<T>> {

    private final FilterType<T> filterType;
    private final SegmentedChoice<Boolean> mode;
    private final EntryList<String> list;
    private boolean whitelist;

    public FilterEditor(EditorContext<Filter<T>> editContext, FilterType<T> filterType){
        super(editContext, Layouts.column(Theme.GAP));
        this.filterType = filterType;
        this.whitelist = editContext.getValue().isWhitelist();
        this.mode = this.add(new SegmentedChoice<>(List.of(true, false),
            only -> only ? Message.translatable("papyrus.editor.filter.whitelist", "Only these")
                : Message.translatable("papyrus.editor.filter.blacklist", "All but these"),
            this.whitelist, this::setWhitelist));
        this.mode.setEnabled(editContext.isEditable());
        Supplier<Collection<Choice<String>>> suggestions = editContext.getRegistry(filterType.getRegistry()) == null ? null
            : () -> RegistryChoices.filterEntries(editContext, filterType.getRegistry());
        this.list = this.add(new EntryList<>(editContext, new FilterEntryType(filterType), suggestions, FilterEntryEditor::new,
            Integer.MAX_VALUE, this::commit));
        this.list.setSplitter(this::split);
        this.list.setSkipDuplicates(true);
        this.list.setMarkerListener(marker -> this.setMode(false));
        this.list.setValues(editContext.getValue().getEntries());
    }

    /**
     * Splits typed or pasted text into entries. A leading {@code !} is the marker of a blacklist, which the list applies
     * when it adds the entries.
     */
    private EntryList.Split split(String text){
        FilterEntries.Pasted pasted = FilterEntries.parsePaste(text);
        return new EntryList.Split(pasted.entries(), pasted.blacklist() ? "!" : "");
    }

    private void setMode(boolean whitelist){
        this.whitelist = whitelist;
        this.mode.setValue(whitelist);
    }

    private void setWhitelist(boolean whitelist){
        this.whitelist = whitelist;
        this.commit();
    }

    private void commit(){
        if(this.list.isInvalid()){
            this.setInvalid(this.list.getProblems());
            return;
        }
        Filter<T> filter;
        try{
            filter = this.filterType.create(this.whitelist, this.list.getValues());
        }catch(InvalidValueException e){
            this.setInvalid(List.of(e.getReason()));
            return;
        }catch(IllegalArgumentException e){
            this.setInvalid(List.of(Message.literal(String.valueOf(e.getMessage()))));
            return;
        }
        this.editContext.setValue(filter);
    }

    private void setInvalid(List<Message> problems){
        List<String> texts = new ArrayList<>();
        for(String text : this.list.getTexts())
            texts.add(Texts.quoteIfNeeded(text));
        String text = (this.whitelist ? "" : "!, ") + String.join(", ", texts);
        this.editContext.setInvalid(text, problems, new Snapshot(this.whitelist, this.list.captureRows()));
    }

    @Override
    public void showValue(Filter<T> value){
        if(this.editContext.getInvalidText() == null){
            this.setMode(value.isWhitelist());
            this.list.setValues(value.getEntries());
            return;
        }
        // After undo or redo into an invalid state the rows come back as they were, the invalid ones as typed
        if(this.editContext.getInvalidSnapshot() instanceof Snapshot snapshot){
            this.setMode(snapshot.whitelist());
            this.list.restoreRows(snapshot.rows());
        }
    }

    private record Snapshot(boolean whitelist, List<ChildContext.State<String>> rows) {
    }

    @Override
    public boolean isWide(){
        return true;
    }
}
