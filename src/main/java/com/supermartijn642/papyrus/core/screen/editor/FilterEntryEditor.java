package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.core.screen.widget.Label;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

/**
 * The editor of one filter entry: a text field, with a short label in front that says whether the entry is an id, a tag or
 * a mod.
 */
public class FilterEntryEditor extends EditorWidget<String> {

    private final Label kind;
    private final TextEditor<String> text;

    public FilterEntryEditor(EditorContext<String> editContext){
        super(editContext, Layouts.row(Theme.GAP, 0, 1));
        this.kind = this.add(new Label(kindName(editContext.getValue())).colour(Theme.TEXT_MUTED));
        this.text = this.add(new TextEditor<>(editContext).showProblemsAsTooltip());
        this.text.follow(value -> this.kind.setText(kindName(value)));
    }

    private static Message kindName(String entry){
        return switch(FilterEntries.kindOf(entry)){
            case TAG -> Message.translatable("papyrus.editor.filter.kind.tag", "Tag");
            case MODID -> Message.translatable("papyrus.editor.filter.kind.modid", "Mod");
            case ID -> Message.translatable("papyrus.editor.filter.kind.id", "Id");
        };
    }

    @Override
    public void showValue(String value){
        this.kind.setText(kindName(value));
        this.text.showValue(value);
    }
}
