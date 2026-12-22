package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.editor.Choice;
import com.supermartijn642.papyrus.core.screen.widget.Button;
import com.supermartijn642.papyrus.core.screen.widget.Dialog;
import com.supermartijn642.papyrus.core.screen.widget.SelectionList;
import com.supermartijn642.papyrus.core.screen.widget.TextField;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A dialog with a search field and a list of choices. A dialog for one choice closes after the pick; a dialog for several
 * stays open until the player is done.
 */
public class ChoiceDialog<T> {

    private final Message title;
    private final Supplier<? extends Collection<Choice<T>>> choices;
    private final boolean several;
    private final Consumer<T> pick;
    private Dialog dialog;

    public ChoiceDialog(Message title, Supplier<? extends Collection<Choice<T>>> choices, boolean several, Consumer<T> pick){
        this.title = title;
        this.choices = choices;
        this.several = several;
        this.pick = pick;
    }

    public boolean isOpen(){
        return this.dialog != null;
    }

    /**
     * Opens the dialog on the screen. Does nothing while it is open.
     *
     * @param highlighted the choice to mark, or null
     */
    public void open(ScreenContext screen, T highlighted){
        if(this.dialog != null)
            return;
        List<Choice<T>> shown = new ArrayList<>(this.choices.get());
        SelectionList<T> list = new SelectionList<>(shown, this::picked);
        if(highlighted != null)
            list.setHighlighted(highlighted);
        TextField filter = createFilterField(list);
        filter.responder(list::setFilter);
        filter.submitListener(() -> pickCurrent(list, this::picked));
        ContainerWidget body = new ContainerWidget(new SearchLayout());
        body.add(filter);
        body.add(list);
        Message label = this.several ? Message.translatable("papyrus.editor.picker.done", "Done")
            : Message.translatable("papyrus.editor.picker.cancel", "Cancel");
        Button close = new Button(label, this::close);
        // The dialog closes itself on Escape and on clicks outside it
        this.dialog = new Dialog(this.title, body, List.of(close), 0, () -> this.dialog = null).shrinkBody();
        screen.openLayer(this.dialog);
        screen.setFocus(filter);
    }

    /**
     * A search field that passes Up, Down, Page Up and Page Down on to the list, so the highlight moves while typing.
     */
    public static <T> TextField createFilterField(SelectionList<T> list){
        return new TextField(Message.translatable("papyrus.editor.picker.search", "Search")){
            @Override
            public boolean keyPressed(KeyInput input){
                if(super.keyPressed(input))
                    return true;
                if(this.isFocused() && (input.is(Keys.UP) || input.is(Keys.DOWN) || input.is(Keys.PAGE_UP) || input.is(Keys.PAGE_DOWN)))
                    return list.keyPressed(input);
                return false;
            }
        };
    }

    /**
     * Enter in the search field picks the highlighted choice, or the only one left.
     */
    public static <T> void pickCurrent(SelectionList<T> list, Consumer<T> pick){
        T value = list.getHighlightedValue();
        if(value == null && list.getShown().size() == 1)
            value = list.getShown().get(0).value();
        if(value != null)
            pick.accept(value);
    }

    private void picked(T value){
        this.pick.accept(value);
        if(!this.several)
            this.close();
    }

    public void close(){
        if(this.dialog != null){
            Dialog closing = this.dialog;
            this.dialog = null;
            closing.close();
        }
    }

    /**
     * The search field above the list, with the list filling the rest of the height.
     */
    private static final class SearchLayout implements Layout {

        private final Layout column = Layouts.column(Theme.GAP);

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return this.column.getPreferredWidth(children);
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return this.column.getMinimumWidth(children);
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            return this.column.getPreferredHeight(children, width);
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            if(children.size() < 2)
                return;
            int fieldHeight = children.get(0).getPreferredHeight(area.width());
            int listTop = area.y() + fieldHeight + Theme.GAP;
            children.get(0).setBounds(new Rect(area.x(), area.y(), area.width(), fieldHeight));
            children.get(1).setBounds(new Rect(area.x(), listTop, area.width(), Math.max(0, area.bottom() - listTop)));
        }
    }
}
