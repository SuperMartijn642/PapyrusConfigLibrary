package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.core.screen.model.SectionNode;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.widget.Button;
import com.supermartijn642.papyrus.core.screen.widget.Checkbox;
import com.supermartijn642.papyrus.core.screen.widget.Dialog;
import com.supermartijn642.papyrus.core.screen.widget.Icons;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Asks which of the open world's own values become the defaults for all worlds, with what each default changes from and to.
 */
final class DefaultsDialog {

    private static final int MAX_VALUE_LENGTH = 24;
    /**
     * From this many values on, there is a checkbox for all of them.
     */
    private static final int ALL_CHECKBOX = 3;

    private DefaultsDialog(){
    }

    /**
     * @param root    the section with all values, for the names of the sections they are in
     * @param confirm called with the chosen values, of which there is at least one
     */
    static Dialog open(ScreenContext context, List<ValueEdit<?>> values, SectionNode root, Consumer<List<ValueEdit<?>>> confirm){
        Set<ValueEdit<?>> chosen = new LinkedHashSet<>(values);
        Dialog[] holder = new Dialog[1];
        Button cancel = new Button(PageDialogs.text("cancel", "Cancel"), () -> holder[0].close());
        Button use = new Button(PageDialogs.text("defaults.confirm", "Use as defaults"), () -> {
            holder[0].close();
            // In the order of the list
            confirm.accept(values.stream().filter(chosen::contains).toList());
        });
        use.primary();

        ContainerWidget body = PageDialogs.paragraphs(List.of(
            PageDialogs.text("defaults.text", "Worlds without their own value for these settings will use the ones of this world. Worlds that have their own value keep it, and so does this world.")));
        ContainerWidget list = new ContainerWidget(Layouts.column(Theme.GAP));
        List<Checkbox> boxes = new ArrayList<>();
        Checkbox all = new Checkbox(PageDialogs.text("defaults.all", "All %s values", values.size()), true, checked -> {
            chosen.clear();
            if(checked)
                chosen.addAll(values);
            for(Checkbox box : boxes)
                box.setValue(checked);
            use.setEnabled(checked);
        });
        if(values.size() >= ALL_CHECKBOX)
            list.add(all);
        List<Message> names = names(context.getText(), values, root);
        for(int i = 0; i < values.size(); i++){
            ValueEdit<?> edit = values.get(i);
            Checkbox box = new Checkbox(names.get(i), true, checked -> {
                if(checked)
                    chosen.add(edit);
                else
                    chosen.remove(edit);
                all.setValue(chosen.size() == values.size());
                use.setEnabled(!chosen.isEmpty());
            });
            boxes.add(box);
            Change change = new Change(RowText.valueText(edit, true, MAX_VALUE_LENGTH), RowText.valueText(edit, false, MAX_VALUE_LENGTH));
            box.setTooltip(PageDialogs.text("defaults.change", "The default changes from %s to %s", RowText.valueText(edit, true), RowText.valueText(edit, false)));
            ContainerWidget row = new ContainerWidget(new RowLayout());
            row.add(box);
            row.add(change);
            list.add(row);
        }
        body.add(list);

        holder[0] = new Dialog(PageDialogs.text("defaults.title", "Use as defaults for all worlds?"), body, List.of(cancel, use), 1, () -> {
        });
        context.openLayer(holder[0]);
        return holder[0];
    }

    /**
     * The values' names, with the section for names that are there more than once.
     */
    static List<Message> names(TextMetrics text, List<ValueEdit<?>> values, SectionNode root){
        Map<String,Integer> counts = new HashMap<>();
        for(ValueEdit<?> edit : values)
            counts.merge(text.translate(edit.getName()), 1, Integer::sum);
        List<Message> names = new ArrayList<>();
        for(ValueEdit<?> edit : values){
            SectionNode section = counts.get(text.translate(edit.getName())) > 1 ? findSection(root, edit) : null;
            names.add(section == null || section.getName() == null ? edit.getName()
                : PageDialogs.text("defaults.name", "%s (%s)", edit.getName(), section.getName()));
        }
        return names;
    }

    private static SectionNode findSection(SectionNode section, ValueEdit<?> edit){
        if(section.getValues().contains(edit))
            return section;
        for(SectionNode child : section.getChildren()){
            SectionNode found = findSection(child, edit);
            if(found != null)
                return found;
        }
        return null;
    }

    /**
     * The default now, an arrow and what it becomes.
     */
    private static final class Change extends WidgetBase {

        private static final int ICON_SIZE = 8, GAP = 3;

        private final String from, to;

        private Change(String from, String to){
            this.from = from;
            this.to = to;
        }

        @Override
        public int getPreferredWidth(){
            ScreenContext context = this.getContext();
            return context == null ? 40 : context.getText().width(this.from) + context.getText().width(this.to) + ICON_SIZE + 2 * GAP;
        }

        @Override
        public int getPreferredHeight(int width){
            return Theme.BUTTON_HEIGHT;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            Rect bounds = this.getBounds();
            TextMetrics text = context.getText();
            int room = Math.max(0, bounds.width() - ICON_SIZE - 2 * GAP);
            // The new value gets the room the old one leaves, and at least half
            String to = text.shorten(this.to, Math.max(room / 2, room - text.width(this.from)));
            String from = text.shorten(this.from, Math.max(0, room - text.width(to)));
            int textY = bounds.y() + (bounds.height() - text.lineHeight() + 1) / 2;
            int toX = bounds.right() - text.width(to), iconX = toX - GAP - ICON_SIZE;
            context.text(from, iconX - GAP - text.width(from), textY, Theme.TEXT_MUTED, false);
            Icons.draw(context, Theme.ICON_CHEVRON_RIGHT, iconX, bounds.y() + (bounds.height() - ICON_SIZE) / 2, ICON_SIZE, Theme.TEXT_DISABLED);
            context.text(to, toX, textY, Theme.TEXT, false);
        }
    }

    /**
     * The checkbox from the left and the change at the right end, which gets at most half the width.
     */
    private static final class RowLayout implements Layout {

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return children.get(0).getPreferredWidth() + 3 * Theme.GAP + children.get(1).getPreferredWidth();
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return 2 * children.get(0).getMinimumWidth();
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            return Theme.BUTTON_HEIGHT;
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            // While the row is being filled
            if(children.size() < 2)
                return;
            int changeWidth = Math.min(children.get(1).getPreferredWidth(), area.width() / 2);
            children.get(0).setBounds(new Rect(area.x(), area.y(), Math.max(0, area.width() - changeWidth - Theme.GAP), area.height()));
            children.get(1).setBounds(new Rect(area.right() - changeWidth, area.y(), changeWidth, area.height()));
        }
    }
}
