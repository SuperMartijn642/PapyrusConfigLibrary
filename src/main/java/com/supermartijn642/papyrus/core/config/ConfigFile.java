package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.condition.Values;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.file.ConfigFileIO;
import com.supermartijn642.papyrus.core.file.FileWatcher;
import com.supermartijn642.papyrus.core.format.ConfigFormat;
import com.supermartijn642.papyrus.core.format.ConfigParseException;
import com.supermartijn642.papyrus.core.format.TomlFormat;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.*;

/**
 * A config file and the configs stored in it. Usually one config; a 1.1.x builder can store a config per side in one
 * file.
 */
public class ConfigFile {

    /**
     * Explains the folder with the remembered defaults to whoever opens it.
     */
    private static final String RECORD_README = """
        DO NOT EDIT THE FILES IN THIS FOLDER.
        Changes to them are overwritten and can reset your settings.

        Looking for the settings of a mod?
          They are in the 'config' folder itself, two folders up. You can also change them in game.

        Making a modpack?
          To change the defaults of a mod, put a file with the same name as its config file in the 'defaultconfigs' folder,
          next to the 'config' folder. Leave this 'papyrus/defaults' folder out of your modpack.

        What are these files for?
          Papyrus remembers the defaults each config file was last written with. When an update of a mod or modpack changes a
          default, Papyrus can tell which values you never changed. Those get the new default, the ones you changed stay.

        Everything about defaults and modpacks:
        https://github.com/SuperMartijn642/PapyrusConfigLibrary/wiki/Modpacks
        """;

    /**
     * Reads other values as the file sets them: the code defaults, the pack defaults and the config file only.
     */
    private static final Values FILE_VALUES = new Values() {
        @Override
        public <V> V get(ConfigValue<V> value){
            return value instanceof ValueImpl<V,?> impl ? impl.fileTarget() : value.get();
        }
    };
    /**
     * Like {@link #FILE_VALUES}, with the open world's values over them.
     */
    private static final Values WORLD_VALUES = new Values() {
        @Override
        public <V> V get(ConfigValue<V> value){
            return value instanceof ValueImpl<V,?> impl ? impl.worldTarget() : value.get();
        }
    };

    private final String modid;
    private final String relativePath;
    private final ConfigFormat format;
    private final List<ConfigImpl> configs = new ArrayList<>();
    private Path worldFile;
    private String comment;
    /**
     * The text on disk that the values' file layers were last read from or written to. Null when that isn't known.
     */
    private String knownText;
    /**
     * The text on disk when the last reload couldn't use it, else null.
     */
    private String brokenText;
    /**
     * The world file's text on disk that the values' world layers were last read from or written to. Null when there is
     * no such file or that isn't known.
     */
    private String knownWorldText;
    /**
     * Whether the world file couldn't be used when it was last read.
     */
    private boolean worldBroken;
    /**
     * What the world file has for values it can't override now, because the entry is invalid or fails a check. These stay
     * in the file, so they come back once the other values allow it or someone fixes them.
     */
    private final Map<ValueImpl<?,?>,ConfigElement> ignoredWorldValues = new LinkedHashMap<>();
    /**
     * What mods set from their code since the file was last written, see {@link CodeEdits}. Null for the default.
     */
    private final Map<ValueImpl<?,?>,Object> unsavedValues = new LinkedHashMap<>();
    /**
     * Like {@link #unsavedValues}, for the world file.
     */
    private final Map<ValueImpl<?,?>,Object> unsavedWorldValues = new LinkedHashMap<>();
    /**
     * The layers whose unsaved values couldn't be written the last time.
     */
    private final Set<ValueLayer> failedSaves = EnumSet.noneOf(ValueLayer.class);

    /**
     * @param relativePath the path relative to the config folder, with '/' between folders
     */
    public ConfigFile(String modid, String relativePath, ConfigFormat format){
        this.modid = modid;
        this.relativePath = relativePath;
        this.format = format;
    }

    public void addConfig(ConfigImpl config){
        this.configs.add(config);
    }

    /**
     * A comment written at the end of the file's header, or null.
     */
    public void setComment(String comment){
        this.comment = comment == null || comment.isEmpty() ? null : comment;
    }

    public String getComment(){
        return this.comment;
    }

    public List<ConfigImpl> getConfigs(){
        return Collections.unmodifiableList(this.configs);
    }

    public String getModid(){
        return this.modid;
    }

    public String getRelativePath(){
        return this.relativePath;
    }

    public ConfigFormat getFormat(){
        return this.format;
    }

    public Path getPath(){
        return ConfigManager.getConfigDirectory().resolve(this.relativePath);
    }

    /**
     * The modpack's defaults: {@code <game>/defaultconfigs/<file>}.
     */
    public Path getPackDefaultsPath(){
        return ConfigManager.getGameDirectory().resolve("defaultconfigs").resolve(this.relativePath);
    }

    /**
     * The defaults the file was last written against (D32): {@code config/papyrus/defaults/<file>}, always TOML.
     */
    public Path getRecordPath(){
        String path = this.relativePath;
        int dot = path.lastIndexOf('.');
        if(dot > path.lastIndexOf('/'))
            path = path.substring(0, dot);
        return getRecordFolder().resolve(path + ".toml");
    }

    public Path getWorldPath(Path worldDirectory){
        return worldDirectory.resolve("serverconfig").resolve(this.relativePath);
    }

    /**
     * The values stored in the file on this physical side.
     */
    public List<ValueImpl<?,?>> getPresentValues(){
        List<ValueImpl<?,?>> values = new ArrayList<>();
        for(ConfigImpl config : this.configs){
            if(!config.isPresent())
                continue;
            for(ValueImpl<?,?> value : config.getValues()){
                if(value.isPresent())
                    values.add(value);
            }
        }
        return values;
    }

    public boolean hasPerWorldValues(){
        for(ValueImpl<?,?> value : this.getPresentValues()){
            if(value.isWorldValue())
                return true;
        }
        return false;
    }

    /**
     * Reads the pack defaults, the recorded defaults and the file into the values' layers, then writes the file and the
     * record when their text changed. Doesn't apply the values. A file that can't be parsed is moved aside and replaced
     * (D24); this is for the load when the config registers.
     */
    public void load(){
        this.load(true);
    }

    /**
     * Like {@link #load}, for when the file changed on disk while the game runs: a file that is empty or can't be parsed
     * is left where it is, and the values, the file and the record stay as they were until the file changes again.
     *
     * @return false when the file couldn't be used
     */
    public boolean reload(){
        String text = readText(this.getPath());
        boolean read = this.load(false);
        this.brokenText = read ? null : text;
        return read;
    }

    /**
     * Reads the file again if it changed on disk without that being noticed yet. Called before the file is written, as
     * that would undo the changes.
     */
    public RefreshResult refresh(){
        String text = readText(this.getPath());
        if(text != null && text.equals(this.knownText))
            return RefreshResult.UNCHANGED;
        // Its problem is in the log already
        if(text != null && text.equals(this.brokenText))
            return RefreshResult.UNREADABLE;
        return this.reload() ? RefreshResult.RELOADED : RefreshResult.UNREADABLE;
    }

    public enum RefreshResult {
        UNCHANGED, RELOADED,
        /**
         * The file has mistakes or can't be read, so writing it would lose what's in it.
         */
        UNREADABLE
    }

    private boolean load(boolean startup){
        List<ValueImpl<?,?>> values = this.getPresentValues();
        if(values.isEmpty())
            return true;
        String fileName = this.relativePath;

        // The file, read first so that a reload that can't use it changes nothing
        Path path = this.getPath();
        ConfigTable table;
        boolean keepLayers;
        if(startup){
            table = ConfigFileIO.read(path, this.format);
            // Moved aside when it can't be parsed, so it still existing means it couldn't be read
            keepLayers = table == null && Files.exists(path);
        }else{
            FileRead read = readKeeping(path, this.format, true, "Keeping the current values until the file changes again");
            table = read.table();
            keepLayers = read.state() == ReadState.BROKEN || read.state() == ReadState.UNREADABLE;
            if(keepLayers)
                return false;
        }

        // Pack defaults
        ConfigTable packDefaults = readQuietly(this.getPackDefaultsPath(), this.format, "defaultconfigs/" + fileName);
        for(ValueImpl<?,?> value : values)
            loadPackDefault(value, packDefaults, "defaultconfigs/" + fileName);

        // A file that exists but can't be read leaves the layers, the file and the record of defaults alone
        if(keepLayers){
            PapyrusCore.LOGGER.warn("Not reading or writing config file '" + path + "' since it could not be read!");
            return false;
        }

        // Recorded defaults
        ConfigTable record = readQuietly(this.getRecordPath(), TomlFormat.INSTANCE, "the recorded defaults of " + fileName);

        for(ValueImpl<?,?> value : values)
            loadFileValue(value, table, record, fileName);
        this.applyUnsaved(ValueLayer.CONFIG_FILE, FILE_VALUES, fileName);

        // Cross-value checks, over the code defaults, the pack defaults and the file, not the server's or the world's values
        for(ConfigImpl config : this.configs){
            if(!config.isPresent())
                continue;
            for(CrossCheck check : config.getChecks()){
                if(check.test(FILE_VALUES))
                    continue;
                PapyrusCore.LOGGER.warn("Values in '" + fileName + "' fail the check '" + check.message().getText() + "', resetting " + describe(check.involved()) + " to the default!");
                for(ConfigValue<?> involved : check.involved()){
                    if(involved instanceof ValueImpl<?,?> impl && impl.getConfig() != null && impl.getConfig().getFile() == this)
                        impl.setLayer(ValueLayer.CONFIG_FILE, null);
                }
            }
        }

        this.write();
        this.writeRecord();
        // The world's values are checked together with the values that just changed
        if(this.worldFile != null)
            this.reloadWorld();
        return true;
    }

    private static <T> void loadPackDefault(ValueImpl<T,?> value, ConfigTable packDefaults, String fileName){
        value.setLayer(ValueLayer.PACK_DEFAULT, null);
        T packDefault = value.readFrom(packDefaults, fileName, true, "ignoring it");
        if(packDefault != null && !value.getType().areEqual(packDefault, value.getCodeDefault()))
            value.setLayer(ValueLayer.PACK_DEFAULT, packDefault);
    }

    private static <T> void loadFileValue(ValueImpl<T,?> value, ConfigTable table, ConfigTable record, String fileName){
        ValueType<T> type = value.getType();
        T fileValue = value.readFrom(table, fileName, true, "using the default instead");
        if(fileValue != null){
            T effectiveDefault = value.getDefault();
            if(type.areEqual(fileValue, effectiveDefault))
                fileValue = null;
            else{
                // D32: a value left at the old default follows the new default
                T recorded = value.readQuietly(record);
                if(recorded != null && type.areEqual(fileValue, recorded)){
                    PapyrusCore.LOGGER.info("Value '" + value.getPath() + "' in '" + fileName + "' was at its old default '" + type.toText(recorded) + "', it follows the new default '" + type.toText(effectiveDefault) + "'!");
                    fileValue = null;
                }
            }
        }
        value.setLayer(ValueLayer.CONFIG_FILE, fileValue);
    }

    private static String describe(List<ConfigValue<?>> values){
        StringBuilder builder = new StringBuilder();
        for(ConfigValue<?> value : values)
            builder.append(builder.isEmpty() ? "" : ", ").append('\'').append(value.getPath()).append('\'');
        return builder.toString();
    }

    /**
     * The file's content for the values' current file layers.
     */
    public String createText(){
        ConfigTable root = ConfigTable.section();
        for(ValueImpl<?,?> value : this.getPresentValues())
            putValue(root, value);
        for(ConfigImpl config : this.configs){
            if(config.isPresent()){
                addCategoryComments(root, config.getRoot());
                break;
            }
        }
        return this.format.write(root, this.createHeader());
    }

    private static <T> void putValue(ConfigTable root, ValueImpl<T,?> value){
        T fileValue = value.getLayer(ValueLayer.CONFIG_FILE);
        String[] path = value.getPathParts();
        root.put(path, value.getType().write(fileValue == null ? value.getDefault() : fileValue));
        root.getOrCreateSection(Arrays.copyOf(path, path.length - 1)).setComment(value.getKey(), value.getFileComment());
    }

    private static void addCategoryComments(ConfigTable root, CategoryImpl category){
        for(CategoryImpl child : category.getChildren()){
            String[] parentPath = category.getPathParts();
            if(child.getComment() != null && root.get(child.getPathParts()) != null)
                root.getOrCreateSection(parentPath).setComment(child.getKey(), child.getComment());
            addCategoryComments(root, child);
        }
    }

    /**
     * The header (D26): which mod, which copy counts and how to edit the values in game.
     */
    public String createHeader(){
        Set<ConfigSide> sides = EnumSet.noneOf(ConfigSide.class);
        for(ConfigImpl config : this.configs){
            if(!config.isPresent())
                continue;
            // Sections and settings can have another side than the config itself
            for(ValueImpl<?,?> value : config.getValues())
                sides.add(value.getSide());
            if(config.getValues().isEmpty())
                sides.add(config.getSide());
        }
        List<String> lines = new ArrayList<>();
        lines.add("Config of " + PapyrusCore.modName(this.modid) + " (" + this.modid + ").");
        if(sides.contains(ConfigSide.COMMON))
            lines.add("Used by the game and by servers. On a server, the server's copy counts and is sent to its players.");
        if(sides.contains(ConfigSide.CLIENT))
            lines.add(sides.size() == 1 ? "Only used by the game on this computer; servers don't see it." : "Client values are only used by the game on this computer.");
        if(sides.contains(ConfigSide.SERVER))
            lines.add(sides.size() == 1 ? "Only used by servers, including the one inside singleplayer worlds." : "Server values are only used by servers, including the one inside singleplayer worlds.");
        if(this.hasPerWorldValues())
            lines.add("A world can override values marked per world in its 'serverconfig/" + this.relativePath + "'.");
        lines.add("Edit it in game with the Mod configs button in the pause menu, or the Config button in the mod list.");
        if(this.comment != null)
            lines.add(this.comment);
        return String.join("\n", lines);
    }

    /**
     * Writes the file when its text differs from what's on disk.
     */
    public void write(){
        try{
            String text = this.createText();
            this.knownText = writeIfChanged(this.getPath(), text, false);
            if(text.equals(this.knownText))
                this.clearUnsaved(ValueLayer.CONFIG_FILE);
        }catch(IOException ignored){
        }
    }

    /**
     * Like {@link #write}, but a failed write throws instead of being logged, for the config screen's save.
     */
    public void writeChecked() throws IOException{
        this.knownText = null;
        this.knownText = writeIfChanged(this.getPath(), this.createText(), true);
        this.clearUnsaved(ValueLayer.CONFIG_FILE);
    }

    // Values set from code

    private Map<ValueImpl<?,?>,Object> getUnsaved(ValueLayer layer){
        return layer == ValueLayer.WORLD_FILE ? this.unsavedWorldValues : this.unsavedValues;
    }

    /**
     * Keeps what the layer has for the value now until the file is written, also when the file is read again before that.
     */
    void markUnsaved(ValueImpl<?,?> value, ValueLayer layer){
        this.getUnsaved(layer).put(value, value.getLayer(layer));
        if(layer == ValueLayer.WORLD_FILE)
            this.forgetIgnoredWorldValue(value);
    }

    boolean hasUnsaved(ValueLayer layer){
        return !this.getUnsaved(layer).isEmpty();
    }

    boolean hasUnsaved(){
        return this.hasUnsaved(ValueLayer.CONFIG_FILE) || this.hasUnsaved(ValueLayer.WORLD_FILE);
    }

    void markSaveFailed(ValueLayer layer){
        this.failedSaves.add(layer);
    }

    /**
     * Puts the unsaved values over what was just read from the file. The file can have changed since they were set: ones
     * that no longer go together with the other values are given up, so those keep what the file has.
     */
    private void applyUnsaved(ValueLayer layer, Values values, String fileName){
        Map<ValueImpl<?,?>,Object> unsaved = this.getUnsaved(layer);
        if(unsaved.isEmpty())
            return;
        Map<ValueImpl<?,?>,Object> read = new LinkedHashMap<>();
        unsaved.forEach((value, unsavedValue) -> {
            read.put(value, value.getLayer(layer));
            ConfigManager.setLayerUnchecked(value, layer, unsavedValue);
        });
        // Giving up a value can make a check fail that passed because of it
        boolean changed = true;
        while(changed){
            changed = false;
            for(ConfigImpl config : this.configs){
                if(!config.isPresent())
                    continue;
                for(CrossCheck check : config.getChecks()){
                    List<ConfigValue<?>> involved = new ArrayList<>();
                    for(ConfigValue<?> value : check.involved()){
                        if(value instanceof ValueImpl<?,?> impl && unsaved.containsKey(impl))
                            involved.add(value);
                    }
                    if(involved.isEmpty() || check.test(values))
                        continue;
                    PapyrusCore.LOGGER.warn("File '" + fileName + "' changed, so values that mod '" + this.modid + "' set fail the check '" + check.message().getText() + "', using what the file has for " + describe(involved) + "!");
                    for(ConfigValue<?> value : involved){
                        ValueImpl<?,?> impl = (ValueImpl<?,?>)value;
                        unsaved.remove(impl);
                        ConfigManager.setLayerUnchecked(impl, layer, read.get(impl));
                    }
                    changed = true;
                }
            }
        }
    }

    /**
     * Whether the file on disk must be looked at before a mod sets a value: not again for each of many changes in a row.
     */
    boolean needsReadBeforeEdit(ValueLayer layer){
        return this.failedSaves.contains(layer) || !this.hasUnsaved(layer);
    }

    private void clearUnsaved(ValueLayer layer){
        this.failedSaves.remove(layer);
        Map<ValueImpl<?,?>,Object> unsaved = this.getUnsaved(layer);
        if(unsaved.isEmpty())
            return;
        StringBuilder values = new StringBuilder();
        for(ValueImpl<?,?> value : unsaved.keySet()){
            Object saved = value.getLayer(layer);
            values.append(values.isEmpty() ? "" : ", ").append('\'').append(value.getPath()).append("' to '").append(RemoteProtocol.shorten(value.toText(saved == null ? value.getDefault() : saved), 1000)).append('\'');
        }
        unsaved.clear();
        PapyrusCore.LOGGER.info("Mod '" + this.modid + "' set " + values + " in config file '" + (layer == ValueLayer.WORLD_FILE ? this.getWorldFileName() : this.relativePath) + "'!");
    }

    private void writeRecord(){
        ConfigTable root = ConfigTable.section();
        for(ValueImpl<?,?> value : this.getPresentValues())
            putDefault(root, value);
        String header = "DO NOT EDIT THIS FILE. Changes to it are overwritten and can reset your settings.\n"
            + "The settings are in 'config/" + this.relativePath + "'. Modpacks change defaults with 'defaultconfigs/" + this.relativePath + "'.\n"
            + "Papyrus uses this file to tell which values were left at their default. See '!README.txt' in 'config/papyrus/defaults'.";
        try{
            writeIfChanged(this.getRecordPath(), TomlFormat.INSTANCE.write(root, header), false);
            writeIfChanged(getRecordFolder().resolve("!README.txt"), RECORD_README, false);
        }catch(IOException ignored){
        }
    }

    private static Path getRecordFolder(){
        return ConfigManager.getConfigDirectory().resolve("papyrus").resolve("defaults");
    }

    private static <T> void putDefault(ConfigTable root, ValueImpl<T,?> value){
        root.put(value.getPathParts(), value.getType().write(value.getDefault()));
    }

    /**
     * @param rethrow whether a failed write throws, else it is logged
     * @return the text on disk now
     */
    private static String writeIfChanged(Path path, String text, boolean rethrow) throws IOException{
        String existing = readText(path);
        if(text.equals(existing))
            return text;
        FileWatcher watcher = ConfigManager.getWatcher();
        try{
            if(watcher != null)
                watcher.setKnownContent(path, text);
            ConfigFileIO.write(path, text);
            return text;
        }catch(IOException e){
            // The file keeps what it had, so its changes must come back as changes
            if(watcher != null)
                watcher.setKnownContent(path, existing);
            if(rethrow)
                throw e;
            PapyrusCore.LOGGER.error("Failed to write config file '" + path + "'!", e);
            return existing;
        }
    }

    private static String readText(Path path){
        try{
            return Files.readString(path, StandardCharsets.UTF_8);
        }catch(NoSuchFileException e){
            return null;
        }catch(IOException e){
            return null;
        }
    }

    /**
     * Reads a file without moving it when broken. Null when it doesn't exist or can't be read.
     */
    private static ConfigTable readQuietly(Path path, ConfigFormat format, String description){
        String text = readText(path);
        if(text == null)
            return null;
        // Byte order mark
        if(!text.isEmpty() && text.charAt(0) == 0xFEFF)
            text = text.substring(1);
        try{
            return format.read(text);
        }catch(ConfigParseException e){
            PapyrusCore.LOGGER.warn("Failed to parse " + description + ": " + e.getMessage() + "!");
        }catch(RuntimeException e){
            PapyrusCore.LOGGER.warn("Failed to parse " + description + ": " + e + "!");
        }
        return null;
    }

    /**
     * Reads and parses a file without ever moving it. Problems are logged as errors naming the file, followed by what
     * happens to the file's values.
     *
     * @param blankIsBroken whether a file that is empty or only whitespace counts as broken
     */
    private static FileRead readKeeping(Path path, ConfigFormat format, boolean blankIsBroken, String consequence){
        byte[] bytes;
        try{
            bytes = Files.readAllBytes(path);
        }catch(NoSuchFileException e){
            return new FileRead(ReadState.MISSING, null);
        }catch(IOException e){
            PapyrusCore.LOGGER.error("Failed to read config file '" + path + "'! " + consequence + "!", e);
            return new FileRead(ReadState.UNREADABLE, null);
        }
        String text;
        try{
            text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString();
        }catch(CharacterCodingException e){
            PapyrusCore.LOGGER.error("Failed to parse config file '" + path + "': The file is not valid UTF-8. " + consequence + "!");
            return new FileRead(ReadState.BROKEN, null);
        }
        // Byte order mark
        if(!text.isEmpty() && text.charAt(0) == 0xFEFF)
            text = text.substring(1);
        // An editor or tool may have emptied the file for a moment
        if(blankIsBroken && text.isBlank()){
            PapyrusCore.LOGGER.error("Failed to parse config file '" + path + "': The file is empty. " + consequence + "!");
            return new FileRead(ReadState.BROKEN, null);
        }
        try{
            return new FileRead(ReadState.READ, format.read(text));
        }catch(ConfigParseException e){
            PapyrusCore.LOGGER.error("Failed to parse config file '" + path + "': " + e.getMessage() + ". " + consequence + "!");
        }catch(RuntimeException e){
            PapyrusCore.LOGGER.error("Failed to parse config file '" + path + "': " + e + ". " + consequence + "!");
        }
        return new FileRead(ReadState.BROKEN, null);
    }

    private enum ReadState {
        MISSING, READ, BROKEN, UNREADABLE
    }

    private record FileRead(ReadState state, ConfigTable table) {
    }

    // World files

    /**
     * Reads the world's overrides of per-world values. Doesn't apply them.
     */
    public void loadWorld(Path worldDirectory){
        this.worldFile = this.getWorldPath(worldDirectory);
        this.reloadWorld();
    }

    /**
     * Reads the world file again. A broken one stays where it is, and its overrides are ignored until it is fixed. When
     * the file can't be read at the moment, the values stay as they are.
     *
     * @return false when the file couldn't be used
     */
    public boolean reloadWorld(){
        if(this.worldFile == null)
            return true;
        String text = readText(this.worldFile);
        FileRead read = readKeeping(this.worldFile, this.format, false, "The file is left as it is and isn't used until that is fixed");
        if(read.state() == ReadState.UNREADABLE){
            // Read again at the next chance
            this.knownWorldText = null;
            this.worldBroken = true;
            return false;
        }
        this.knownWorldText = text;
        this.worldBroken = read.state() == ReadState.BROKEN;
        this.ignoredWorldValues.clear();
        String fileName = this.getWorldFileName();
        Set<ValueImpl<?,?>> loaded = new LinkedHashSet<>();
        for(ValueImpl<?,?> value : this.getPresentValues()){
            if(value.isWorldValue()){
                this.loadWorldValue(value, read.table(), fileName);
                loaded.add(value);
            }
        }
        this.applyUnsaved(ValueLayer.WORLD_FILE, WORLD_VALUES, fileName);
        this.unsavedWorldValues.keySet().forEach(this::forgetIgnoredWorldValue);
        this.checkWorld(loaded, fileName);
        return !this.worldBroken;
    }

    /**
     * Uses the world file's ignored entries that go together with the values as they are now, since a change of other
     * values can allow them.
     */
    void retryIgnoredWorldValues(){
        if(this.worldFile == null || this.ignoredWorldValues.isEmpty())
            return;
        ConfigTable entries = ConfigTable.section();
        this.ignoredWorldValues.forEach((value, element) -> entries.put(value.getPathParts(), element));
        Set<ValueImpl<?,?>> retried = new LinkedHashSet<>(this.ignoredWorldValues.keySet());
        this.ignoredWorldValues.clear();
        String fileName = this.getWorldFileName();
        for(ValueImpl<?,?> value : retried)
            this.loadWorldValue(value, entries, fileName);
        this.checkWorld(retried, fileName);
    }

    /**
     * Forgets the ignored entry of a value that gets a new value for the world or is reset.
     */
    void forgetIgnoredWorldValue(ValueImpl<?,?> value){
        this.ignoredWorldValues.remove(value);
    }

    boolean hasIgnoredWorldValue(ValueImpl<?,?> value){
        return this.ignoredWorldValues.containsKey(value);
    }

    /**
     * Whether a world is open whose file has mistakes or can't be read, so which values it has isn't known.
     */
    boolean isWorldBroken(){
        return this.worldFile != null && this.worldBroken;
    }

    Map<ValueImpl<?,?>,ConfigElement> getIgnoredWorldValues(){
        return new LinkedHashMap<>(this.ignoredWorldValues);
    }

    void setIgnoredWorldValues(Map<ValueImpl<?,?>,ConfigElement> values){
        this.ignoredWorldValues.clear();
        this.ignoredWorldValues.putAll(values);
    }

    /**
     * Ignores the world's values that don't go together with each other or with the config file's values.
     *
     * @param values the values that may be ignored
     */
    private void checkWorld(Set<ValueImpl<?,?>> values, String fileName){
        // Ignoring a value can make a check fail that passed because of it
        while(this.ignoreFailing(values, fileName));
    }

    /**
     * @return whether values were ignored
     */
    private boolean ignoreFailing(Set<ValueImpl<?,?>> values, String fileName){
        boolean ignored = false;
        for(ConfigImpl config : this.configs){
            if(!config.isPresent())
                continue;
            for(CrossCheck check : config.getChecks()){
                List<ConfigValue<?>> overridden = new ArrayList<>();
                for(ConfigValue<?> involved : check.involved()){
                    if(involved instanceof ValueImpl<?,?> impl && values.contains(impl) && impl.getLayer(ValueLayer.WORLD_FILE) != null)
                        overridden.add(involved);
                }
                if(overridden.isEmpty() || check.test(WORLD_VALUES))
                    continue;
                // Only one of them when that is enough
                for(ConfigValue<?> value : overridden){
                    if(passesWithout((ValueImpl<?,?>)value, check)){
                        overridden = List.of(value);
                        break;
                    }
                }
                PapyrusCore.LOGGER.warn("Values in '" + fileName + "' fail the check '" + check.message().getText() + "', ignoring " + describe(overridden) + "!");
                for(ConfigValue<?> value : overridden)
                    this.ignoreWorldValue((ValueImpl<?,?>)value);
                ignored = true;
            }
        }
        return ignored;
    }

    private static <T> boolean passesWithout(ValueImpl<T,?> value, CrossCheck check){
        T worldValue = value.getLayer(ValueLayer.WORLD_FILE);
        value.setLayer(ValueLayer.WORLD_FILE, null);
        try{
            return check.test(WORLD_VALUES);
        }finally{
            value.setLayer(ValueLayer.WORLD_FILE, worldValue);
        }
    }

    private <T> void ignoreWorldValue(ValueImpl<T,?> value){
        this.ignoredWorldValues.put(value, value.getType().write(value.getLayer(ValueLayer.WORLD_FILE)));
        value.setLayer(ValueLayer.WORLD_FILE, null);
    }

    private <T> void loadWorldValue(ValueImpl<T,?> value, ConfigTable table, String fileName){
        T worldValue = value.readFrom(table, fileName, true, "ignoring it");
        value.setLayer(ValueLayer.WORLD_FILE, worldValue);
        ConfigElement element = table == null ? null : table.get(value.getPathParts());
        if(worldValue == null && element != null)
            this.ignoredWorldValues.put(value, element);
    }

    /**
     * Reads the world file again if it changed on disk without that being noticed yet, like {@link #refresh}.
     */
    public RefreshResult refreshWorld(){
        if(this.worldFile == null)
            return RefreshResult.UNCHANGED;
        String text = readText(this.worldFile);
        // Without text the file is either missing or can't be read
        if(Objects.equals(text, this.knownWorldText) && (text != null || Files.notExists(this.worldFile)))
            return this.worldBroken ? RefreshResult.UNREADABLE : RefreshResult.UNCHANGED;
        return this.reloadWorld() ? RefreshResult.RELOADED : RefreshResult.UNREADABLE;
    }

    /**
     * The world file's content for the values' current world layers: only the values the world overrides, and the entries
     * that are ignored for now.
     */
    public String createWorldText(){
        ConfigTable root = ConfigTable.section();
        for(ValueImpl<?,?> value : this.getPresentValues()){
            if(value.isWorldValue())
                this.putWorldValue(root, value);
        }
        for(ConfigImpl config : this.configs){
            if(config.isPresent()){
                addCategoryComments(root, config.getRoot());
                break;
            }
        }
        return this.format.write(root, "Values of " + PapyrusCore.modName(this.modid) + " (" + this.modid + ") for this world only.\n"
            + "Values that aren't in this file follow 'config/" + this.relativePath + "'.\n"
            + "Edit it in game in the World tab of the mod's config screen.");
    }

    private <T> void putWorldValue(ConfigTable root, ValueImpl<T,?> value){
        T worldValue = value.getLayer(ValueLayer.WORLD_FILE);
        ConfigElement element = worldValue == null ? this.ignoredWorldValues.get(value) : value.getType().write(worldValue);
        if(element == null)
            return;
        String[] path = value.getPathParts();
        root.put(path, element);
        root.getOrCreateSection(Arrays.copyOf(path, path.length - 1)).setComment(value.getKey(), value.getFileComment());
    }

    /**
     * Writes the world's overrides. A world without any gets no file.
     */
    public void writeWorldChecked() throws IOException{
        if(this.worldFile == null)
            throw new IOException("There is no world open");
        // Writing would lose what's in the file
        if(this.worldBroken)
            throw new IOException("The world's config file '" + this.worldFile + "' has mistakes");
        boolean overrides = !this.ignoredWorldValues.isEmpty();
        for(ValueImpl<?,?> value : this.getPresentValues())
            overrides |= value.getLayer(ValueLayer.WORLD_FILE) != null;
        if(!overrides && Files.notExists(this.worldFile)){
            this.knownWorldText = null;
            return;
        }
        this.knownWorldText = null;
        this.knownWorldText = writeIfChanged(this.worldFile, this.createWorldText(), true);
        this.clearUnsaved(ValueLayer.WORLD_FILE);
    }

    /**
     * Takes back that a save made the world's file.
     */
    void deleteWorldFile() throws IOException{
        this.knownWorldText = null;
        Files.deleteIfExists(this.worldFile);
    }

    /**
     * The open world's file, or null when no world is open.
     */
    public Path getWorldFile(){
        return this.worldFile;
    }

    /**
     * The world file as shown to the player: its path in the world's folder.
     */
    public String getWorldFileName(){
        return "serverconfig/" + this.relativePath;
    }

    public void clearWorld(){
        this.worldFile = null;
        this.knownWorldText = null;
        this.worldBroken = false;
        this.ignoredWorldValues.clear();
        this.unsavedWorldValues.clear();
        this.failedSaves.remove(ValueLayer.WORLD_FILE);
        for(ValueImpl<?,?> value : this.getPresentValues())
            value.setLayer(ValueLayer.WORLD_FILE, null);
    }

    @Override
    public String toString(){
        return this.relativePath;
    }
}
