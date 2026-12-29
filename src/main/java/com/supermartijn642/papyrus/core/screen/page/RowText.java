package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.core.config.ConfigImpl;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.remote.RemoteEditing;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;
import com.supermartijn642.papyrus.core.screen.editor.ValueTexts;
import com.supermartijn642.papyrus.core.screen.model.Editability;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Texts about a value for tooltips, the details pane and narration.
 */
final class RowText {

    private static final int MAX_VALUE_LENGTH = 80;

    private RowText(){
    }

    /**
     * The edited value, or the default, as the screen says it; shortened when long.
     */
    static String valueText(ValueEdit<?> edit, boolean defaultValue){
        return valueText(edit, defaultValue, MAX_VALUE_LENGTH);
    }

    static String valueText(ValueEdit<?> edit, boolean defaultValue, int maxLength){
        return shorten(typedText(edit, defaultValue), maxLength);
    }

    private static <T> String typedText(ValueEdit<T> edit, boolean defaultValue){
        return typedText(edit, defaultValue ? edit.getDefault() : edit.getValue());
    }

    private static <T> String typedText(ValueEdit<T> edit, T value){
        try{
            return translate(edit, ValueTexts.shown(edit.getType(), value));
        }catch(RuntimeException e){
            return String.valueOf(value);
        }
    }

    private static String translate(ValueEdit<?> edit, Message message){
        ScreenPlatform platform = edit.getSession().getPlatform();
        return platform == null ? message.getText() : platform.getText().translate(message);
    }

    /**
     * That the value isn't its default, with the default.
     */
    static Message notDefault(ValueEdit<?> edit){
        return edit.isWorld() ? worldState(edit) : PageDialogs.text("not_default", "Not the default. Default: %s", valueText(edit, true));
    }

    /**
     * For a value that is saved for the open world, whether the world has its own.
     */
    static Message worldState(ValueEdit<?> edit){
        return edit.isSetForWorld()
            ? PageDialogs.text("world.set", "Set for this world. The default for all worlds is %s", valueText(edit, true))
            : PageDialogs.text("world.follows", "The default for all worlds. A change here is only for this world");
    }

    /**
     * Whether the value gets the globe: it's saved for all worlds while others next to it are saved for the open world.
     */
    static boolean isMarkedForAllWorlds(ValueEdit<?> edit){
        return edit.isForAllWorlds() && edit.getSession().hasWorldValues();
    }

    static Message forAllWorlds(){
        return PageDialogs.text("all_worlds", "Saved for all worlds");
    }

    /**
     * The value's name for lists that can have both the open world's own value and the default for all worlds behind it.
     */
    static Message nameWithWorld(ValueEdit<?> edit){
        return edit.isHiddenDefault() ? PageDialogs.text("world.default_name", "%s (default for all worlds)", edit.getName()) : edit.getName();
    }

    private static String shorten(String text, int maxLength){
        return text.length() > maxLength ? text.substring(0, maxLength - 3) + "..." : text;
    }

    /**
     * A value as the server sent it, in the same form; shortened when long.
     */
    static <T> String remoteText(ValueEdit<T> edit, byte[] value, int maxLength){
        String text;
        try{
            text = translate(edit, ValueTexts.shown(edit.getType(), RemoteEditing.decode(edit.getConfigValue(), value)));
        }catch(RuntimeException e){
            // Another version of the mod can have values this one doesn't know
            text = "?";
        }
        return shorten(text, maxLength);
    }

    /**
     * The value's config file, relative to the game folder where possible, or null when the config has no file. For the
     * world's own value the file in the world's folder.
     */
    static String filePath(ValueEdit<?> edit){
        ConfigImpl config = edit.getConfigValue().getConfig();
        if(config == null || config.getFile() == null)
            return null;
        if(!edit.isWorld())
            return displayPath(config.getFile().getPath());
        Path worldFile = edit.isRemote() ? null : config.getFile().getWorldFile();
        return worldFile == null ? config.getFile().getWorldFileName() : displayPath(worldFile);
    }

    /**
     * When a value of the server the player is connected to applies, for values that don't right away.
     */
    static Message serverRestart(boolean pending){
        return pending
            ? PageDialogs.text("pending_server_restart", "Saved, applies after a server restart")
            : PageDialogs.text("applies_server_restart", "Applies after a server restart");
    }

    /**
     * Why a synced value can't be changed while the player is connected to a server.
     */
    static Message setByServer(ValueEdit<?> edit){
        return edit.isSentByServer()
            ? PageDialogs.text("remote", "Set by the server")
            : PageDialogs.text("not_sent", "The server didn't send this value");
    }

    /**
     * A path relative to the folder holding the config folder (the game folder), with forward slashes.
     */
    static String displayPath(Path path){
        try{
            Path base = ConfigManager.getConfigDirectory().toAbsolutePath().getParent();
            Path absolute = path.toAbsolutePath();
            if(base != null && absolute.startsWith(base))
                return base.relativize(absolute).toString().replace('\\', '/');
        }catch(RuntimeException ignored){
            // Fall back to the path as given
        }
        return path.toString().replace('\\', '/');
    }

    /**
     * "Radius, 2, not the default, changed": the name, the value and its state.
     */
    static Message narrationTitle(ValueEdit<?> edit, TextMetrics text){
        List<String> parts = new ArrayList<>();
        parts.add(text.translate(edit.getName()));
        if(edit.getEditability() != Editability.SERVER_ONLY)
            parts.add(edit.getInvalidText() != null ? edit.getInvalidText() : valueText(edit, false));
        if(edit.isSetForWorld())
            parts.add(text.translate(PageDialogs.text("state.world_set", "set for this world")));
        else if(edit.isNotDefault())
            parts.add(text.translate(PageDialogs.text("state.not_default", "not the default")));
        if(isMarkedForAllWorlds(edit))
            parts.add(text.translate(PageDialogs.text("state.all_worlds", "for all worlds")));
        if(edit.isChanged())
            parts.add(text.translate(PageDialogs.text("state.changed", "changed")));
        if(edit.isInvalid())
            parts.add(text.translate(PageDialogs.text("state.invalid", "invalid")));
        if(!edit.isWritable())
            parts.add(text.translate(PageDialogs.text("state.locked", "locked")));
        if(!edit.isActive())
            parts.add(text.translate(PageDialogs.text("state.not_available", "not available")));
        return Message.literal(String.join(", ", parts));
    }
}
