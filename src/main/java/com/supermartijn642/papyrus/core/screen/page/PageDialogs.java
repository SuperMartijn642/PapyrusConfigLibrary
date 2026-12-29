package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.screen.widget.Button;
import com.supermartijn642.papyrus.core.screen.widget.Dialog;
import com.supermartijn642.papyrus.core.screen.widget.Label;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.ArrayList;
import java.util.List;

/**
 * Opens the config screen's dialogs: buttons close the dialog before running their action.
 */
final class PageDialogs {

    private PageDialogs(){
    }

    /**
     * A dialog button.
     *
     * @param action  run after the dialog closed, may be null
     * @param enabled whether the button can be pressed
     */
    record Action(Message label, Runnable action, boolean enabled) {

        Action(Message label, Runnable action){
            this(label, action, true);
        }
    }

    static Dialog open(ScreenContext context, Message title, Widget body, List<Action> actions, int defaultButton, Runnable onCancel){
        Dialog[] holder = new Dialog[1];
        List<Button> buttons = new ArrayList<>();
        for(Action action : actions){
            Button button = new Button(action.label(), () -> {
                holder[0].close();
                if(action.action() != null)
                    action.action().run();
            });
            button.setEnabled(action.enabled());
            // The accent shows which button Enter presses
            if(buttons.size() == defaultButton)
                button.primary();
            buttons.add(button);
        }
        Dialog dialog = new Dialog(title, body, buttons, defaultButton, onCancel == null ? () -> {} : onCancel);
        holder[0] = dialog;
        // The details scroll by themselves, line by line
        if(body instanceof DetailsPane)
            dialog.shrinkBody();
        context.openLayer(dialog);
        return dialog;
    }

    /**
     * Wrapped paragraphs below each other.
     */
    static ContainerWidget paragraphs(List<Message> lines){
        ContainerWidget column = new ContainerWidget(Layouts.column(Theme.PADDING));
        for(Message line : lines)
            column.add(new Label(line).colour(Theme.TEXT_MUTED).wrap());
        return column;
    }

    static Message text(String key, String fallback, Object... arguments){
        return Message.translatable("papyrus.screen." + key, fallback, arguments);
    }
}
