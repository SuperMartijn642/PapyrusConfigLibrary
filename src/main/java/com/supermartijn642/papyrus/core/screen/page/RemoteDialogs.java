package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Status;
import com.supermartijn642.papyrus.core.screen.model.RemoteProblem;
import com.supermartijn642.papyrus.core.screen.widget.Label;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Shown when the server the player is connected to didn't save the edits: what went wrong, or for values that someone
 * else changed meanwhile, both values and the choice between them.
 */
final class RemoteDialogs {

    /**
     * Longer lists end in "and N more".
     */
    private static final int MAX_ENTRIES = 6;
    private static final int MAX_VALUE_LENGTH = 40;

    private RemoteDialogs(){
    }

    /**
     * @param resolve called with true to save the player's values over the others, false to take the others
     */
    static void open(ScreenContext context, RemoteProblem problem, Consumer<Boolean> resolve){
        if(problem.status() == Status.CONFLICT && !problem.conflicts().isEmpty()){
            openConflicts(context, problem.conflicts(), resolve);
            return;
        }
        ContainerWidget body = PageDialogs.paragraphs(List.of(explain(problem.status())));
        if(!problem.refused().isEmpty())
            body.add(entries(problem.refused(), refused -> RowText.nameWithWorld(refused.edit()), refused -> Message.literal(refused.reason())));
        for(String file : problem.failedFiles())
            body.add(new Label(Message.literal(file)).colour(Theme.TEXT).wrap());
        PageDialogs.open(context, PageDialogs.text("remote_failed.title", "Not saved on the server"), body,
            List.of(new PageDialogs.Action(PageDialogs.text("ok", "OK"), null)), 0, null);
    }

    private static void openConflicts(ScreenContext context, List<RemoteProblem.Conflict> conflicts, Consumer<Boolean> resolve){
        ContainerWidget body = PageDialogs.paragraphs(List.of(conflicts.size() == 1
            ? PageDialogs.text("conflict.text_one", "This value was changed on the server while you were editing it. Nothing was saved yet.")
            : PageDialogs.text("conflict.text", "These values were changed on the server while you were editing them. Nothing was saved yet.")));
        body.add(entries(conflicts, conflict -> RowText.nameWithWorld(conflict.edit()), RemoteDialogs::describe));
        PageDialogs.open(context, PageDialogs.text("conflict.title", "Changed by someone else"), body, List.of(
            new PageDialogs.Action(PageDialogs.text("cancel", "Cancel"), null),
            new PageDialogs.Action(PageDialogs.text("conflict.theirs", "Use theirs"), () -> resolve.accept(false)),
            new PageDialogs.Action(PageDialogs.text("conflict.mine", "Save mine"), () -> resolve.accept(true))
        ), 0, null);
    }

    static Message describe(RemoteProblem.Conflict conflict){
        // A world without its own value uses the default for all worlds
        Message follows = PageDialogs.text("conflict.follows", "the default for all worlds");
        Message theirs = conflict.current() == null ? follows : Message.literal(RowText.remoteText(conflict.edit(), conflict.current(), MAX_VALUE_LENGTH));
        Message mine = conflict.edit().isWorld() && !conflict.edit().isSetForWorld() ? follows
            : Message.literal(RowText.valueText(conflict.edit(), false, MAX_VALUE_LENGTH));
        return conflict.changedBy() == null
            ? PageDialogs.text("conflict.entry_unknown", "Now %s on the server, yours is %s", theirs, mine)
            : PageDialogs.text("conflict.entry", "%s changed it to %s, yours is %s", conflict.changedBy(), theirs, mine);
    }

    static Message explain(Status status){
        return switch(status){
            case CONFLICT -> PageDialogs.text("remote_failed.conflict", "Some values were changed on the server meanwhile. Open the screen again to see them.");
            case INVALID -> PageDialogs.text("remote_failed.invalid", "The server didn't accept these values. Nothing was saved.");
            case FAILED -> PageDialogs.text("remote_failed.files", "The server could not save to these config files, as they can't be written or have mistakes in them. Nothing was saved; the server's log has the details.");
            case NOT_ALLOWED -> PageDialogs.text("remote_failed.not_allowed", "You may no longer edit the server's config, so the changes to it weren't saved.");
            case DISABLED -> PageDialogs.text("remote_failed.disabled", "The server has turned off editing its config from the game, so the changes to it weren't saved.");
            case BUSY -> PageDialogs.text("remote_failed.busy", "The server got too many config requests from you. Nothing was saved; try again in a moment.");
            case DISCONNECTED -> PageDialogs.text("remote_failed.disconnected", "The connection to the server was lost. The changes may not have been saved.");
            case TIMED_OUT -> PageDialogs.text("remote_failed.timed_out", "The server didn't answer in time. The changes may or may not have been saved; saving again is safe.");
            case OK, ERROR -> PageDialogs.text("remote_failed.error", "Something went wrong and nothing was saved. The server's log may have the details.");
        };
    }

    /**
     * A name with a text under it for each entry.
     */
    private static <T> ContainerWidget entries(List<T> entries, Function<T,Message> name, Function<T,Message> text){
        ContainerWidget column = new ContainerWidget(Layouts.column(Theme.PADDING));
        List<T> shown = new ArrayList<>(entries.subList(0, Math.min(MAX_ENTRIES, entries.size())));
        for(T entry : shown){
            ContainerWidget group = new ContainerWidget(Layouts.column(Theme.GAP));
            group.add(new Label(name.apply(entry)).colour(Theme.TEXT).wrap());
            group.add(new Label(text.apply(entry)).colour(Theme.TEXT_MUTED).wrap());
            column.add(group);
        }
        if(entries.size() > shown.size())
            column.add(new Label(PageDialogs.text("exit.more", "and %s more", entries.size() - shown.size())).colour(Theme.TEXT_MUTED).wrap());
        return column;
    }
}
