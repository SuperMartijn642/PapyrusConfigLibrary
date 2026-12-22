package com.supermartijn642.papyrus.core.remote;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.config.ChangeSource;
import com.supermartijn642.papyrus.core.config.ConfigFile;
import com.supermartijn642.papyrus.core.config.ConfigImpl;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.types.BooleanType;
import com.supermartijn642.papyrus.core.types.EnumType;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What the {@code /papyrus} server commands do, without the game's command classes. Changes go the same way as those of
 * the config screens. The permission is checked by the caller.
 */
public final class RemoteCommands {

    private static final int VALUE_CHARACTERS = 1000;

    private RemoteCommands(){
    }

    /**
     * Why a command failed.
     */
    public static final class CommandProblem extends Exception {

        private final Message reason;

        public CommandProblem(Message reason){
            super(reason.getText());
            this.reason = reason;
        }

        public Message getReason(){
            return this.reason;
        }
    }

    /**
     * The mods with values the commands can show.
     *
     * @param world only those with values that can differ per world
     */
    public static Set<String> getMods(boolean world){
        Set<String> mods = new LinkedHashSet<>();
        for(ConfigImpl config : ConfigManager.getConfigs()){
            if(config.isPresent() && config.getValues().stream().anyMatch(value -> RemoteEditing.isRemoteValue(value) && (!world || value.isWorldValue())))
                mods.add(config.getModid());
        }
        return mods;
    }

    /**
     * The mod's values by what a command calls them: their path, with the config's id in front when several of the
     * mod's configs have the path.
     */
    public static Map<String,ValueImpl<?,?>> getValues(String modid){
        List<ValueImpl<?,?>> values = new ArrayList<>();
        for(ConfigImpl config : ConfigManager.getConfigs()){
            if(!config.getModid().equals(modid) || !config.isPresent())
                continue;
            for(ValueImpl<?,?> value : config.getValues()){
                if(RemoteEditing.isRemoteValue(value))
                    values.add(value);
            }
        }
        Map<String,Long> counts = values.stream().collect(Collectors.groupingBy(ValueImpl::getPath, Collectors.counting()));
        Map<String,ValueImpl<?,?>> names = new LinkedHashMap<>();
        for(ValueImpl<?,?> value : values)
            names.put(counts.get(value.getPath()) > 1 ? fullName(value) : value.getPath(), value);
        return names;
    }

    private static String fullName(ValueImpl<?,?> value){
        return value.getConfig().getId() + "/" + value.getPath();
    }

    private static ValueImpl<?,?> findValue(String modid, String name) throws CommandProblem{
        Map<String,ValueImpl<?,?>> values = getValues(modid);
        if(values.isEmpty())
            throw new CommandProblem(Message.translatable("papyrus.command.no_server_values", "There is no mod '%s' with values on the server", modid));
        ValueImpl<?,?> value = values.get(name);
        if(value != null)
            return value;
        List<String> choices = new ArrayList<>();
        for(ValueImpl<?,?> other : values.values()){
            if(fullName(other).equals(name))
                return other;
            if(other.getPath().equals(name))
                choices.add('"' + fullName(other) + '"');
        }
        if(!choices.isEmpty())
            throw new CommandProblem(Message.translatable("papyrus.command.ambiguous", "Several configs have '%s', use one of: %s", name, String.join(", ", choices)));
        throw new CommandProblem(Message.translatable("papyrus.command.unknown_value", "%s has no value '%s' on the server", PapyrusCore.modName(modid), name));
    }

    /**
     * What a value can be set to, for suggestions; empty when that's too much to list.
     *
     * @param world whether it is for the open world only
     */
    public static List<String> getSuggestions(String modid, String name, boolean world){
        ValueImpl<?,?> value;
        try{
            value = findValue(modid, name);
        }catch(CommandProblem e){
            return List.of();
        }
        if(value.isLocked() || (world && !value.isWorldValue()))
            return List.of();
        if(value.getType() instanceof BooleanType)
            return List.of("true", "false");
        if(value.getType() instanceof EnumType<?> type)
            return enumTexts(type);
        String text = text(value, world ? value.worldTarget() : value.fileTarget());
        // A cut off value would be wrong
        return text.endsWith("...") || text.isEmpty() ? List.of() : List.of(text);
    }

    private static <E extends Enum<E>> List<String> enumTexts(EnumType<E> type){
        return type.getConstants().stream().map(type::toText).toList();
    }

    /**
     * {@code /papyrus get}: the value, its default, and what waits for a restart.
     */
    public static List<Message> get(String modid, String name) throws CommandProblem{
        ValueImpl<?,?> value = findValue(modid, name);
        ConfigManager.refreshFiles(List.of(value.getConfig().getFile()));
        List<Message> lines = new ArrayList<>();
        lines.add(Message.translatable("papyrus.command.get", "%s is %s (default: %s)", name, text(value, value.get()), text(value, value.getDefault())));
        if(value.getLayer(ValueLayer.WORLD_FILE) != null)
            lines.add(Message.translatable("papyrus.command.get_world", "This world has its own value, worlds without one use %s", text(value, value.fileTarget())));
        addState(value, lines);
        return lines;
    }

    /**
     * {@code /papyrus set}, or {@code /papyrus world set} for the open world only.
     */
    public static List<Message> set(String modid, String name, boolean world, String text, RemoteActor actor) throws CommandProblem{
        ValueImpl<?,?> value = findValue(modid, name);
        Object newValue;
        try{
            newValue = value.getType().parseText(text);
        }catch(InvalidValueException e){
            throw new CommandProblem(invalid(name, e.getReason()));
        }catch(RuntimeException e){
            throw new CommandProblem(invalid(name, Message.translatable("papyrus.edit.invalid", "Invalid value")));
        }
        if(newValue == null)
            throw new CommandProblem(invalid(name, Message.translatable("papyrus.edit.invalid", "Invalid value")));
        return change(value, world, name, newValue, actor);
    }

    /**
     * {@code /papyrus reset}: back to the default. {@code /papyrus world reset}: the open world uses the config file's
     * value again.
     */
    public static List<Message> reset(String modid, String name, boolean world, RemoteActor actor) throws CommandProblem{
        ValueImpl<?,?> value = findValue(modid, name);
        return change(value, world, name, world ? null : value.getDefault(), actor);
    }

    /**
     * {@code /papyrus file}: where the mod's files on the server are.
     */
    public static List<Message> file(String modid) throws CommandProblem{
        Set<Path> paths = new LinkedHashSet<>();
        for(ValueImpl<?,?> value : getValues(modid).values()){
            ConfigFile file = value.getConfig().getFile();
            paths.add(file.getPath());
            if(value.isWorldValue() && file.getWorldFile() != null)
                paths.add(file.getWorldFile());
        }
        if(paths.isEmpty())
            throw new CommandProblem(Message.translatable("papyrus.command.no_server_values", "There is no mod '%s' with values on the server", modid));
        return paths.stream().map(path -> Message.literal(displayPath(path))).toList();
    }

    /**
     * The path below the game's folder, so it doesn't tell where on the machine the server is.
     */
    private static String displayPath(Path path){
        Path directory = PapyrusCore.getPlatform().getGameDirectory().toAbsolutePath().normalize();
        Path absolute = path.toAbsolutePath().normalize();
        return (absolute.startsWith(directory) ? directory.relativize(absolute) : absolute).toString().replace('\\', '/');
    }

    @SuppressWarnings("unchecked")
    private static <T> List<Message> change(ValueImpl<T,?> value, boolean world, String name, Object object, RemoteActor actor) throws CommandProblem{
        T newValue = (T)object;
        RemoteTarget target = new RemoteTarget(value, world);
        if(ConfigManager.refreshFiles(List.of(value.getConfig().getFile())).contains(target.getFile()))
            throw new CommandProblem(Message.translatable("papyrus.command.unreadable", "The config file has mistakes or can't be read, so nothing changed. The log says why"));
        Message problem = RemoteEditing.check(value, world, newValue);
        if(problem != null)
            throw new CommandProblem(invalid(name, problem));
        List<Message> lines = new ArrayList<>();
        if(RemoteTarget.areEqual(value, newValue, RemoteTarget.getStored(value, world))){
            if(!world)
                lines.add(Message.translatable("papyrus.command.same", "%s is already set to %s", name, text(value, newValue)));
            else if(newValue == null)
                lines.add(Message.translatable("papyrus.command.world_same_default", "This world already uses the default for all worlds for %s, %s", name, text(value, value.fileTarget())));
            else
                lines.add(Message.translatable("papyrus.command.world_same", "%s is already set to %s in this world", name, text(value, newValue)));
            addState(value, world, lines);
            return lines;
        }
        // The new value can be null
        Map<RemoteTarget,Object> newValues = Collections.singletonMap(target, newValue);
        List<RemoteProtocol.Problem> problems = new ArrayList<>();
        RemoteEditing.checkTogether(newValues, problems);
        if(problems.isEmpty())
            RemoteEditing.checkSizes(newValues, problems);
        if(!problems.isEmpty())
            throw new CommandProblem(invalid(name, Message.literal(problems.get(0).text())));
        if(!RemoteEditing.apply(newValues, ChangeSource.COMMAND, actor).isEmpty())
            throw new CommandProblem(Message.translatable("papyrus.command.not_saved", "The config file could not be written, nothing changed. The log says why"));
        T stored = RemoteTarget.getStored(value, world);
        if(!world)
            lines.add(Message.translatable("papyrus.command.set", "Set %s to %s", name, text(value, stored)));
        else if(stored == null)
            lines.add(Message.translatable("papyrus.command.world_reset", "This world now uses the default for all worlds for %s, %s", name, text(value, value.fileTarget())));
        else
            lines.add(Message.translatable("papyrus.command.world_set", "Set %s to %s in this world", name, text(value, stored)));
        addState(value, world, lines);
        return lines;
    }

    private static Message invalid(String name, Message reason){
        return Message.translatable("papyrus.command.invalid", "Can't change %s: %s", name, reason);
    }

    /**
     * Adds why the value that was stored isn't the one in use.
     *
     * @param world whether it was stored for the open world only
     */
    private static <T> void addState(ValueImpl<T,?> value, boolean world, List<Message> lines){
        T worldValue = value.getLayer(ValueLayer.WORLD_FILE);
        if(!world && worldValue != null)
            lines.add(Message.translatable("papyrus.command.world", "This world has its own value, %s, in its config file", text(value, worldValue)));
        addState(value, lines);
    }

    private static <T> void addState(ValueImpl<T,?> value, List<Message> lines){
        if(!value.testConditions())
            lines.add(Message.translatable("papyrus.command.inactive", "It has no effect with the current values of other settings"));
        value.getPending().ifPresent(pending -> lines.add(Message.translatable("papyrus.command.pending", "It becomes %s after a server restart", text(value, pending))));
    }

    private static <T> String text(ValueImpl<T,?> value, Object object){
        return RemoteProtocol.shorten(value.toText(object), VALUE_CHARACTERS);
    }
}
