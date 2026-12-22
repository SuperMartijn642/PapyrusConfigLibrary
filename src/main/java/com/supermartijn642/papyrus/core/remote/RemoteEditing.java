package com.supermartijn642.papyrus.core.remote;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.condition.Values;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.core.PapyrusConfig;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.PapyrusPlatform;
import com.supermartijn642.papyrus.core.config.ChangeSource;
import com.supermartijn642.papyrus.core.config.ConfigFile;
import com.supermartijn642.papyrus.core.config.ConfigImpl;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.CrossCheck;
import com.supermartijn642.papyrus.core.config.FileLayer;
import com.supermartijn642.papyrus.core.config.ScreenEdit;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Conflict;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Edit;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.MalformedRequestException;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Problem;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.RemoteValue;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Request;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Response;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The server's side of remote editing: answers the config screens of players and applies their changes and those of the
 * commands. Everything a player sends is untrusted: each request is checked for permission, size and rate, and each
 * value like one from a file. Runs on the server thread.
 */
public final class RemoteEditing {

    /**
     * How many requests a player can make at once, and how fast they come back.
     */
    private static final double MAX_REQUESTS = 10, REQUESTS_PER_SECOND = 2;
    /**
     * With more changes at once, the other editors get one notice with the count.
     */
    private static final int MAX_NOTICES = 4;
    private static final int NOTICE_VALUE_CHARACTERS = 60;
    /**
     * How large a value may be, and all values of a config together. Synced configs are sent to every player who joins,
     * so one that is too large would keep everyone out.
     */
    static final int MAX_VALUE_BYTES = 256 * 1024, MAX_CONFIG_BYTES = 1024 * 1024;

    private static final Map<UUID,RequestBudget> BUDGETS = new HashMap<>();
    private static final Map<RemoteTarget,LastEdit> LAST_EDITS = new HashMap<>();

    private RemoteEditing(){
    }

    /**
     * Forgets who changed what and the request rates. Called when a server stops.
     */
    public static void reset(){
        BUDGETS.clear();
        LAST_EDITS.clear();
    }

    public static void onPlayerLeft(UUID player){
        BUDGETS.remove(player);
    }

    /**
     * Whether the value can be shown to and changed by editors: it is on the server and not hidden.
     */
    public static boolean isRemoteValue(ValueImpl<?,?> value){
        return value.getSide() != ConfigSide.CLIENT && value.isPresent() && !value.isHidden()
            && value.getPath().getBytes(StandardCharsets.UTF_8).length <= ConfigManager.MAX_PATH_BYTES;
    }

    /**
     * Answers a player's request.
     */
    public static byte[] handleRequest(RemoteActor player, byte[] data){
        return handleRequest(player, data, System.nanoTime());
    }

    static byte[] handleRequest(RemoteActor player, byte[] data, long nanos){
        // Before reading it, so a flood costs as little as possible
        if(!BUDGETS.computeIfAbsent(player.player(), p -> new RequestBudget(nanos)).take(nanos))
            return RemoteProtocol.writeResponse(Response.of(RemoteProtocol.readRequestId(data), Status.BUSY));
        Request request;
        try{
            request = RemoteProtocol.readRequest(data);
        }catch(MalformedRequestException e){
            PapyrusCore.LOGGER.warn("Could not read a config request of player '" + player.name() + "': " + e.getMessage() + "!");
            return RemoteProtocol.writeResponse(Response.of(e.getId(), Status.ERROR));
        }
        Response response;
        try{
            if(!PapyrusCore.getPlatform().canEditRemotely(player.player(), request.modid()))
                response = Response.of(request.id(), PapyrusConfig.REMOTE_EDITING_ENABLED.get() ? Status.NOT_ALLOWED : Status.DISABLED);
            else{
                // So the player sees and can't undo what someone just changed in the files
                Set<FileLayer> unreadable = ConfigManager.refreshFiles(getFiles(request.modid()));
                if(request.edits() == null)
                    response = new Response(request.id(), Status.OK, isDedicated(), createValues(request.modid(), Set.of()), List.of(), List.of(), List.of());
                else
                    response = save(player, request, unreadable);
            }
        }catch(RuntimeException | StackOverflowError e){
            PapyrusCore.LOGGER.error("Failed to handle a config request of player '" + player.name() + "' for mod '" + RemoteProtocol.shorten(request.modid(), 100) + "'!", e);
            response = Response.of(request.id(), Status.ERROR);
        }
        return RemoteProtocol.writeResponse(response);
    }

    private static boolean isDedicated(){
        return PapyrusCore.getPlatform().isDedicatedServer();
    }

    /**
     * The files with values of the mod that editors can change.
     */
    private static Set<ConfigFile> getFiles(String modid){
        Set<ConfigFile> files = new LinkedHashSet<>();
        for(ConfigImpl config : ConfigManager.getConfigs()){
            if(config.getModid().equals(modid) && config.isPresent() && config.getValues().stream().anyMatch(RemoteEditing::isRemoteValue))
                files.add(config.getFile());
        }
        return files;
    }

    /**
     * @param first these come first, as the last ones are left out when there are too many
     */
    private static List<RemoteValue> createValues(String modid, Set<ValueImpl<?,?>> first){
        List<RemoteValue> values = new ArrayList<>();
        for(ValueImpl<?,?> value : first)
            values.add(createValue(value));
        for(ConfigImpl config : ConfigManager.getConfigs()){
            if(!config.getModid().equals(modid) || !config.isPresent())
                continue;
            for(ValueImpl<?,?> value : config.getValues()){
                if(isRemoteValue(value) && !first.contains(value))
                    values.add(createValue(value));
            }
        }
        return values;
    }

    private static <T> RemoteValue createValue(ValueImpl<T,?> value){
        T defaultValue = value.getDefault();
        return new RemoteValue(
            value.getConfig().getId(), value.getPath(), encode(value, value.fileTarget()),
            value.getPending().map(pending -> encode(value, pending)).orElse(null),
            value.getType().areEqual(defaultValue, value.getCodeDefault()) ? null : encode(value, defaultValue),
            hasWorldValue(value), value.getLayer(ValueLayer.WORLD_FILE) == null ? null : encode(value, value.getLayer(ValueLayer.WORLD_FILE))
        );
    }

    /**
     * Whether the open world can have its own value.
     */
    private static boolean hasWorldValue(ValueImpl<?,?> value){
        return value.isWorldValue() && value.getConfig().getFile().getWorldFile() != null;
    }

    public static <T> byte[] encode(ValueImpl<T,?> value, T object){
        PapyrusBuffer buffer = new PapyrusBuffer();
        value.getType().encode(object, buffer);
        return buffer.toByteArray();
    }

    /**
     * @throws InvalidValueException when the bytes aren't a value of the type
     */
    public static <T> T decode(ValueImpl<T,?> value, byte[] bytes) throws InvalidValueException{
        T decoded;
        PapyrusBuffer buffer = PapyrusBuffer.wrap(bytes);
        try{
            decoded = value.getType().decode(buffer);
        }catch(InvalidValueException e){
            throw e;
        }catch(RuntimeException e){
            throw new InvalidValueException("Could not be read");
        }
        if(decoded == null || buffer.readableBytes() != 0)
            throw new InvalidValueException("Could not be read");
        return decoded;
    }

    // Saving

    /**
     * Saves the player's edits when all of them are valid and none of the values changed meanwhile, else nothing.
     */
    private static Response save(RemoteActor player, Request request, Set<FileLayer> unreadable){
        Map<RemoteTarget,Object> newValues = new LinkedHashMap<>();
        List<Problem> problems = new ArrayList<>();
        List<Conflict> conflicts = new ArrayList<>();
        for(Edit edit : request.edits()){
            ConfigImpl config = ConfigManager.getConfig(edit.configId());
            // The permission was checked for this mod only
            ValueImpl<?,?> value = config == null || !config.getModid().equals(request.modid()) ? null : config.getValue(edit.path());
            if(value == null || !isRemoteValue(value)){
                problems.add(new Problem(edit.configId(), edit.path(), edit.world(), "The server doesn't have this value"));
                continue;
            }
            if(newValues.containsKey(new RemoteTarget(value, edit.world()))){
                problems.add(new Problem(edit.configId(), edit.path(), edit.world(), "Changed twice"));
                continue;
            }
            readEdit(value, edit, newValues, problems, conflicts);
        }
        if(problems.isEmpty())
            checkTogether(newValues, problems);
        if(problems.isEmpty())
            checkSizes(newValues, problems);
        if(!problems.isEmpty())
            return new Response(request.id(), Status.INVALID, isDedicated(), List.of(), List.of(), problems, List.of());
        if(!conflicts.isEmpty())
            return new Response(request.id(), Status.CONFLICT, isDedicated(), List.of(), conflicts, List.of(), List.of());
        List<String> failedFiles = newValues.keySet().stream().map(RemoteTarget::getFile).filter(unreadable::contains).distinct().map(FileLayer::getName).toList();
        if(failedFiles.isEmpty())
            failedFiles = apply(newValues, ChangeSource.REMOTE, player);
        Set<ValueImpl<?,?>> changed = newValues.keySet().stream().map(RemoteTarget::value).collect(Collectors.toCollection(LinkedHashSet::new));
        return new Response(
            request.id(), failedFiles.isEmpty() ? Status.OK : Status.FAILED, isDedicated(), createValues(request.modid(), changed), List.of(), List.of(), failedFiles
        );
    }

    private static <T> void readEdit(ValueImpl<T,?> value, Edit edit, Map<RemoteTarget,Object> newValues, List<Problem> problems, List<Conflict> conflicts){
        // Before reading it, as checking a value can take a while when it's large
        if(edit.value() != null && edit.value().length > MAX_VALUE_BYTES){
            problems.add(new Problem(edit.configId(), edit.path(), edit.world(), tooLarge().getText()));
            return;
        }
        T newValue;
        try{
            newValue = edit.value() == null ? null : decode(value, edit.value());
        }catch(InvalidValueException e){
            problems.add(new Problem(edit.configId(), edit.path(), edit.world(), e.getReason().getText()));
            return;
        }
        Message problem = check(value, edit.world(), newValue);
        if(problem != null){
            problems.add(new Problem(edit.configId(), edit.path(), edit.world(), problem.getText()));
            return;
        }
        newValues.put(new RemoteTarget(value, edit.world()), newValue);
        T current = RemoteTarget.getStored(value, edit.world());
        boolean conflict;
        try{
            conflict = !RemoteTarget.areEqual(value, edit.base() == null ? null : decode(value, edit.base()), current);
        }catch(InvalidValueException e){
            conflict = true;
        }
        // Someone else making the same change is fine
        if(conflict && !RemoteTarget.areEqual(value, newValue, current))
            conflicts.add(new Conflict(edit.configId(), edit.path(), edit.world(), lastEditor(value, edit.world()), current == null ? null : encode(value, current)));
        else if(!edit.world() && !edit.fileOnly()){
            // The world got its own value meanwhile, so the new one wouldn't do anything
            T worldValue = RemoteTarget.getStored(value, true);
            if(worldValue != null && !RemoteTarget.areEqual(value, newValue, worldValue))
                conflicts.add(new Conflict(edit.configId(), edit.path(), true, lastEditor(value, true), encode(value, worldValue)));
        }
    }

    /**
     * Whether an editor may give the value this new value. Null when they may, else why not.
     *
     * @param world    whether it is for the open world only
     * @param newValue for the world, null to use the config file's value again
     */
    static <T> Message check(ValueImpl<T,?> value, boolean world, T newValue){
        if(value.isLocked())
            return Message.translatable("papyrus.remote.locked", "Can only be changed in the config file");
        if(world && !hasWorldValue(value))
            return Message.translatable("papyrus.remote.not_per_world", "Is the same for all worlds");
        if(world && newValue == null)
            return null;
        Message problem = value.checkRemote(newValue);
        if(problem != null)
            return problem;
        if(encode(value, newValue).length > MAX_VALUE_BYTES)
            return tooLarge();
        // Ids that aren't loaded, except those that were there already
        List<Message> notLoaded = new ArrayList<>(value.getType().checkLoaded(newValue));
        if(!notLoaded.isEmpty())
            notLoaded.removeAll(value.getType().checkLoaded(world ? value.worldTarget() : value.fileTarget()));
        return notLoaded.isEmpty() ? null : notLoaded.get(0);
    }

    private static Message tooLarge(){
        return Message.translatable("papyrus.remote.too_large", "Too large to send to the players");
    }

    /**
     * Checks that the configs don't get too large with the open world's own values, which are sent along with the config
     * file's. One that is already can still be made smaller.
     */
    static void checkSizes(Map<RemoteTarget,Object> newValues, List<Problem> problems){
        for(ConfigImpl config : newValues.keySet().stream().<ConfigImpl>map(target -> target.value().getConfig()).distinct().toList()){
            if(!isTooLarge(config, newValues))
                continue;
            for(RemoteTarget target : newValues.keySet()){
                if(target.value().getConfig() == config)
                    problems.add(createProblem(target, tooLarge()));
            }
        }
    }

    private static boolean isTooLarge(ConfigImpl config, Map<RemoteTarget,Object> newValues){
        long oldSize = 0, newSize = 0;
        for(ValueImpl<?,?> value : config.getValues()){
            if(!isRemoteValue(value))
                continue;
            int size = encodedSize(value, Map.of());
            oldSize += size;
            newSize += newValues.containsKey(new RemoteTarget(value, false)) || newValues.containsKey(new RemoteTarget(value, true)) ? encodedSize(value, newValues) : size;
        }
        return newSize > MAX_CONFIG_BYTES && newSize > oldSize;
    }

    private static <T> int encodedSize(ValueImpl<T,?> value, Map<RemoteTarget,Object> newValues){
        EditedValues values = new EditedValues(newValues, true);
        T worldValue = values.getWorldValue(value);
        return value.getPath().length() + encode(value, values.getFileValue(value)).length + (worldValue == null ? 0 : encode(value, worldValue).length);
    }

    private static Problem createProblem(RemoteTarget target, Message message){
        return new Problem(target.value().getConfig().getId(), target.value().getPath(), target.world(), message.getText());
    }

    /**
     * Runs the checks that involve a new value, also those of other configs, with the other values as they are in the
     * files. The values must go together in the config files, and in the open world with its own values.
     */
    static void checkTogether(Map<RemoteTarget,Object> newValues, List<Problem> problems){
        Values globalView = new EditedValues(newValues, false), worldView = new EditedValues(newValues, true);
        for(ConfigImpl config : ConfigManager.getConfigs()){
            if(!config.isPresent())
                continue;
            for(CrossCheck check : config.getChecks()){
                List<RemoteTarget> globalTargets = new ArrayList<>(), worldTargets = new ArrayList<>();
                boolean differsInWorld = false;
                for(ConfigValue<?> value : check.involved()){
                    if(!(value instanceof ValueImpl<?,?> impl))
                        continue;
                    RemoteTarget global = new RemoteTarget(impl, false), world = new RemoteTarget(impl, true);
                    if(newValues.containsKey(global))
                        globalTargets.add(global);
                    if(newValues.containsKey(world))
                        worldTargets.add(world);
                    differsInWorld |= newValues.containsKey(world) || impl.getLayer(ValueLayer.WORLD_FILE) != null;
                }
                if(!globalTargets.isEmpty() && !check.test(globalView)){
                    for(RemoteTarget target : globalTargets)
                        problems.add(createProblem(target, check.message()));
                }else if(differsInWorld && !(globalTargets.isEmpty() && worldTargets.isEmpty()) && !check.test(worldView)){
                    for(RemoteTarget target : worldTargets)
                        problems.add(createProblem(target, check.message()));
                    // The new value is only wrong because of what this world has
                    for(RemoteTarget target : globalTargets)
                        problems.add(createProblem(target, Message.translatable("papyrus.remote.in_world", "With this world's own values: %s", check.message())));
                }
            }
        }
    }

    /**
     * The values as they would be stored with the new values.
     *
     * @param world whether the open world's own values count
     */
    private record EditedValues(Map<RemoteTarget,Object> newValues, boolean world) implements Values {

        @Override
        public <T> T get(ConfigValue<T> value){
            if(!(value instanceof ValueImpl<T,?> impl))
                return value.get();
            T worldValue = this.world ? this.getWorldValue(impl) : null;
            return worldValue == null ? this.getFileValue(impl) : worldValue;
        }

        /**
         * The world's own value, or null when it follows the config file.
         */
        @SuppressWarnings("unchecked")
        <T> T getWorldValue(ValueImpl<T,?> value){
            RemoteTarget target = new RemoteTarget(value, true);
            return this.newValues.containsKey(target) ? (T)this.newValues.get(target) : value.getLayer(ValueLayer.WORLD_FILE);
        }

        @SuppressWarnings("unchecked")
        <T> T getFileValue(ValueImpl<T,?> value){
            Object newValue = this.newValues.get(new RemoteTarget(value, false));
            return newValue == null ? value.fileTarget() : (T)newValue;
        }
    }

    /**
     * Applies checked values: writes the files, applies what can apply now, sends the changes to the players, and tells
     * the log and the other editors who did it.
     *
     * @return the files that couldn't be written, relative to the config folder or the world's folder; when there are any,
     * nothing was saved
     */
    static List<String> apply(Map<RemoteTarget,Object> newValues, ChangeSource source, RemoteActor actor){
        Map<RemoteTarget,String> oldTexts = new LinkedHashMap<>();
        List<ScreenEdit<?>> edits = new ArrayList<>();
        newValues.forEach((target, newValue) -> {
            ScreenEdit<?> edit = createEdit(target.value(), target.world(), newValue);
            if(edit != null){
                oldTexts.put(target, storedText(target));
                edits.add(edit);
            }
        });
        if(edits.isEmpty())
            return List.of();
        ConfigManager.ServerEditResult result = ConfigManager.applyServerEdits(edits, source, actor.name());
        if(!result.failedFiles().isEmpty())
            return result.failedFiles().stream().map(FileLayer::getName).toList();

        Map<String,List<Message>> notices = new LinkedHashMap<>();
        oldTexts.forEach((target, oldText) -> {
            ValueImpl<?,?> value = target.value();
            Object newValue = RemoteTarget.getStored(value, target.world());
            LAST_EDITS.put(target, new LastEdit(actor.name(), newValue));
            String newText = storedText(target);
            // The changes that applied are in the log already; with a value of its own, the world doesn't use the config file's
            boolean used = target.world() || value.getLayer(ValueLayer.WORLD_FILE) == null;
            if(!used || !result.applied().contains(value)){
                PapyrusCore.LOGGER.info("Value '" + value.getPath() + "' of config '" + value.getConfig().getId() + "' changed from '" + RemoteProtocol.shorten(oldText, 1000)
                    + "' to '" + RemoteProtocol.shorten(newText, 1000) + "' in " + (target.world() ? "the world's" : "its") + " file (" + source.name().toLowerCase(Locale.ROOT)
                    + ", by '" + actor.name() + "'), which has no effect yet!");
            }
            notices.computeIfAbsent(value.getModid(), m -> new ArrayList<>()).add(createNotice(target, actor, newValue == null,
                RemoteProtocol.shorten(oldText, NOTICE_VALUE_CHARACTERS), RemoteProtocol.shorten(newText, NOTICE_VALUE_CHARACTERS)));
        });
        notices.forEach((modid, messages) -> notifyEditors(modid, messages, actor));
        return List.of();
    }

    /**
     * What the target's file sets, as text. Without its own value, the world has the config file's.
     */
    private static String storedText(RemoteTarget target){
        Object stored = RemoteTarget.getStored(target.value(), target.world());
        return target.value().toText(stored == null ? target.value().fileTarget() : stored);
    }

    private static Message createNotice(RemoteTarget target, RemoteActor actor, boolean unset, String oldText, String newText){
        String path = target.value().getPath(), mod = PapyrusCore.modName(target.value().getModid());
        if(!target.world())
            return Message.translatable("papyrus.remote.notice", "%s changed %s of %s from %s to %s", actor.name(), path, mod, oldText, newText);
        if(unset)
            return Message.translatable("papyrus.remote.notice_world_reset", "%s made this world use the default for all worlds for %s of %s, %s", actor.name(), path, mod, newText);
        return Message.translatable("papyrus.remote.notice_world", "%s changed %s of %s from %s to %s in this world", actor.name(), path, mod, oldText, newText);
    }

    /**
     * The edit for the new value, or null when the file has that value already.
     */
    @SuppressWarnings("unchecked")
    private static <T> ScreenEdit<T> createEdit(ValueImpl<T,?> value, boolean world, Object newValue){
        if(RemoteTarget.areEqual(value, (T)newValue, RemoteTarget.getStored(value, world)))
            return null;
        return new ScreenEdit<>(value, world ? ValueLayer.WORLD_FILE : ValueLayer.CONFIG_FILE, (T)newValue);
    }

    private static void notifyEditors(String modid, List<Message> messages, RemoteActor actor){
        PapyrusPlatform platform = PapyrusCore.getPlatform();
        if(messages.size() > MAX_NOTICES)
            messages = List.of(Message.translatable("papyrus.remote.notice_many", "%s changed %s values of %s", actor.name(), messages.size(), PapyrusCore.modName(modid)));
        for(Message message : messages){
            try{
                platform.notifyEditors(modid, actor.player(), message);
            }catch(RuntimeException e){
                PapyrusCore.LOGGER.error("Failed to tell the other editors about a config change of mod '" + modid + "'!", e);
            }
        }
    }

    /**
     * Who gave the value what is stored now, or null when that isn't known, such as after an edit of the file.
     */
    @SuppressWarnings("unchecked")
    private static <T> String lastEditor(ValueImpl<T,?> value, boolean world){
        LastEdit lastEdit = LAST_EDITS.get(new RemoteTarget(value, world));
        return lastEdit != null && RemoteTarget.areEqual(value, (T)lastEdit.value(), RemoteTarget.getStored(value, world)) ? lastEdit.name() : null;
    }

    private record LastEdit(String name, Object value) {
    }

    /**
     * How many requests a player may still make now.
     */
    private static final class RequestBudget {

        private double requests = MAX_REQUESTS;
        private long lastNanos;

        private RequestBudget(long nanos){
            this.lastNanos = nanos;
        }

        private boolean take(long nanos){
            this.requests = Math.min(MAX_REQUESTS, this.requests + (nanos - this.lastNanos) / 1_000_000_000d * REQUESTS_PER_SECOND);
            this.lastNanos = nanos;
            if(this.requests < 1)
                return false;
            this.requests--;
            return true;
        }
    }
}
