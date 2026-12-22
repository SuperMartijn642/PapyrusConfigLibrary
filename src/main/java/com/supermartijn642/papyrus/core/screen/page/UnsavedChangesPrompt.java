package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.core.screen.widget.Button;
import com.supermartijn642.papyrus.core.screen.widget.Dialog;

import java.util.ArrayList;
import java.util.List;

/**
 * Asked when the config screen closes with unsaved changes: Keep editing, Discard or Save. Save is disabled while values
 * are invalid, and the prompt says how many are.
 */
public final class UnsavedChangesPrompt {

    private UnsavedChangesPrompt(){
    }

    /**
     * @param forAllWorlds how many changes are saved for all worlds although a world is open
     * @param save         saves, then closes the screen
     * @param discard      closes the screen without saving
     * @return the dialog, already open
     */
    public static Dialog open(ScreenContext context, int changed, int invalid, int forAllWorlds, Runnable save, Runnable discard){
        List<Message> lines = new ArrayList<>();
        lines.add(changed == 1
            ? PageDialogs.text("unsaved.text_one", "1 value was changed and not saved.")
            : PageDialogs.text("unsaved.text", "%s values were changed and not saved.", changed));
        if(forAllWorlds > 0)
            lines.add(forAllWorlds == 1
                ? PageDialogs.text("unsaved.all_worlds_one", "1 change is for all worlds, not only this one.")
                : PageDialogs.text("unsaved.all_worlds", "%s changes are for all worlds, not only this one.", forAllWorlds));
        if(invalid > 0)
            lines.add(invalid == 1
                ? PageDialogs.text("unsaved.invalid_one", "1 value is invalid and can't be saved. Fix it or discard the changes.")
                : PageDialogs.text("unsaved.invalid", "%s values are invalid and can't be saved. Fix them or discard the changes.", invalid));

        Dialog[] holder = new Dialog[1];
        Button keepEditing = new Button(PageDialogs.text("unsaved.keep_editing", "Keep editing"), () -> holder[0].close());
        Button discardButton = new Button(PageDialogs.text("unsaved.discard", "Discard"), () -> {
            holder[0].close();
            discard.run();
        });
        Button saveButton = new Button(PageDialogs.text("save", "Save"), () -> {
            holder[0].close();
            save.run();
        });
        saveButton.primary();
        saveButton.setEnabled(invalid == 0);
        holder[0] = new Dialog(PageDialogs.text("unsaved.title", "Save your changes?"), PageDialogs.paragraphs(lines),
            List.of(keepEditing, discardButton, saveButton), invalid == 0 ? 2 : 0, () -> {
        });
        context.openLayer(holder[0]);
        return holder[0];
    }
}
