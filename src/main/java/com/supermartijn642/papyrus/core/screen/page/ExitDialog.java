package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.widget.Label;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.ArrayList;
import java.util.List;

/**
 * Shown after a save when saved values apply later: the values that need a restart, the values that need rejoining the
 * world, the values that need a restart of the server, "Save and quit to title" in singleplayer when there are rejoin
 * values, and OK.
 */
public final class ExitDialog {

    /**
     * Longer groups end in "and N more".
     */
    static final int MAX_NAMES = 8;

    private ExitDialog(){
    }

    /**
     * The lines of a group: its heading, then one line per value, at most {@link #MAX_NAMES}.
     */
    static List<Message> groupLines(Message heading, List<ValueEdit<?>> values){
        List<Message> lines = new ArrayList<>();
        lines.add(heading);
        for(int i = 0; i < values.size() && i < MAX_NAMES; i++)
            lines.add(PageDialogs.text("exit.entry", "- %s", values.get(i).getName()));
        if(values.size() > MAX_NAMES)
            lines.add(PageDialogs.text("exit.more", "and %s more", values.size() - MAX_NAMES));
        return lines;
    }

    /**
     * @param quitToTitle saves and leaves the world, for the singleplayer button
     * @param onClose     run after OK, or when the dialog is closed otherwise
     */
    public static void open(ScreenContext context, ExitGrouping<ValueEdit<?>> grouping, Runnable quitToTitle, Runnable onClose){
        ContainerWidget body = new ContainerWidget(Layouts.column(Theme.PADDING + Theme.GAP));
        if(!grouping.restart().isEmpty())
            body.add(group(PageDialogs.text("exit.restart", "These changes apply after a restart:"), grouping.restart()));
        if(!grouping.rejoin().isEmpty())
            body.add(group(PageDialogs.text("exit.rejoin", "These changes apply after rejoining the world:"), grouping.rejoin()));
        if(!grouping.serverRestart().isEmpty())
            body.add(group(PageDialogs.text("exit.server_restart", "These changes apply after a server restart:"), grouping.serverRestart()));

        List<PageDialogs.Action> actions = new ArrayList<>();
        if(grouping.offerQuitToTitle())
            actions.add(new PageDialogs.Action(PageDialogs.text("exit.quit_to_title", "Save and quit to title"), quitToTitle));
        actions.add(new PageDialogs.Action(PageDialogs.text("ok", "OK"), onClose));
        PageDialogs.open(context, PageDialogs.text("exit.title", "Saved"), body, actions, actions.size() - 1, onClose);
    }

    /**
     * The lines of a group, with the names standing out from the text around them.
     */
    private static ContainerWidget group(Message heading, List<ValueEdit<?>> values){
        ContainerWidget group = new ContainerWidget(Layouts.column(Theme.GAP));
        List<Message> lines = groupLines(heading, values);
        for(int i = 0; i < lines.size(); i++){
            boolean name = i > 0 && i <= Math.min(values.size(), MAX_NAMES);
            group.add(new Label(lines.get(i)).colour(name ? Theme.TEXT : Theme.TEXT_MUTED).wrap());
        }
        return group;
    }
}
