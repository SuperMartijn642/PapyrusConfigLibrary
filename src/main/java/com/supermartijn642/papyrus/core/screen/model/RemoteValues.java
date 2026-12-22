package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.config.ConfigImpl;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.remote.RemoteEditing;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.RemoteValue;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Response;

import java.util.HashMap;
import java.util.Map;

/**
 * A mod's values as the server the player is connected to has them, for a player who may edit them.
 */
public final class RemoteValues {

    private final Map<ValueImpl<?,?>,Entry<?>> entries = new HashMap<>();
    private final boolean dedicated;

    private RemoteValues(boolean dedicated){
        this.dedicated = dedicated;
    }

    /**
     * Reads the server's answer. Leaves out values that this client doesn't have or can't read, such as when the server
     * has another version of the mod.
     */
    public static RemoteValues of(String modid, Response response){
        RemoteValues remoteValues = new RemoteValues(response.dedicated());
        for(RemoteValue remoteValue : response.values()){
            ConfigImpl config = ConfigManager.getConfig(remoteValue.configId());
            ValueImpl<?,?> value = config == null || !config.getModid().equals(modid) ? null : config.getValue(remoteValue.path());
            if(value != null && RemoteEditing.isRemoteValue(value))
                remoteValues.read(value, remoteValue);
        }
        return remoteValues;
    }

    private <T> void read(ValueImpl<T,?> value, RemoteValue remoteValue){
        try{
            boolean perWorld = remoteValue.perWorld() && value.isWorldValue();
            this.entries.put(value, new Entry<>(
                RemoteEditing.decode(value, remoteValue.stored()), remoteValue.stored(),
                remoteValue.pending() == null ? null : RemoteEditing.decode(value, remoteValue.pending()),
                remoteValue.defaultValue() == null ? value.getCodeDefault() : RemoteEditing.decode(value, remoteValue.defaultValue()),
                perWorld,
                perWorld && remoteValue.worldValue() != null ? RemoteEditing.decode(value, remoteValue.worldValue()) : null,
                perWorld ? remoteValue.worldValue() : null
            ));
        }catch(InvalidValueException e){
            PapyrusCore.LOGGER.warn("Could not read the server's value of '" + value.getPath() + "' of config '" + value.getConfig().getId() + "': " + e.getReason().getText() + "!");
        }
    }

    /**
     * Whether it's a dedicated server instead of another player's world.
     */
    boolean isDedicated(){
        return this.dedicated;
    }

    /**
     * These values, with those of an earlier answer for the values that didn't fit in this one.
     */
    RemoteValues withMissing(RemoteValues earlier){
        RemoteValues merged = new RemoteValues(this.dedicated);
        merged.entries.putAll(earlier.entries);
        merged.entries.putAll(this.entries);
        return merged;
    }

    /**
     * Takes over what an edit knows that the server's last answer didn't tell.
     *
     * @param world whether the edit is for the world's own value, else for the one in the config file
     */
    <T> void update(ValueImpl<T,?> value, Entry<T> entry, boolean world){
        Entry<T> current = this.get(value);
        if(current == null)
            this.entries.put(value, entry);
        else if(world)
            this.entries.put(value, new Entry<>(current.stored, current.base, entry.pending, current.defaultValue, current.perWorld, entry.worldValue, entry.worldBase));
        else{
            // Nothing waits in the config file when the world has its own value
            T pending = current.worldValue == null ? entry.pending : current.pending;
            this.entries.put(value, new Entry<>(entry.stored, entry.base, pending, current.defaultValue, current.perWorld, current.worldValue, current.worldBase));
        }
    }

    /**
     * What the server has for the value, or null.
     */
    @SuppressWarnings("unchecked")
    <T> Entry<T> get(ValueImpl<T,?> value){
        return (Entry<T>)this.entries.get(value);
    }

    /**
     * @param stored       the value in the server's config file, or its default
     * @param base         the stored value as the server sent it, which goes back with an edit
     * @param pending      the value that applies after a server restart, or null
     * @param defaultValue the server's default
     * @param perWorld     whether the server's world can have its own value
     * @param worldValue   the server's world's own value, or null when it follows the config file
     * @param worldBase    the world's own value as the server sent it, or null
     */
    record Entry<T>(T stored, byte[] base, T pending, T defaultValue, boolean perWorld, T worldValue, byte[] worldBase) {

        Entry<T> withStored(T stored, byte[] base){
            return new Entry<>(stored, base, this.pending, this.defaultValue, this.perWorld, this.worldValue, this.worldBase);
        }

        Entry<T> withWorld(T worldValue, byte[] worldBase){
            return new Entry<>(this.stored, this.base, this.pending, this.defaultValue, this.perWorld, worldValue, worldBase);
        }

        /**
         * @param restart whether the saved value applies after a server restart
         */
        Entry<T> withSaved(T saved, byte[] base, boolean restart){
            return new Entry<>(saved, base, restart ? saved : null, this.defaultValue, this.perWorld, this.worldValue, this.worldBase);
        }

        /**
         * @param saved   the world's own value, or null when it follows the config file again
         * @param restart whether the saved value applies after a server restart
         */
        Entry<T> withSavedWorld(T saved, byte[] base, boolean restart){
            return new Entry<>(this.stored, this.base, restart ? saved : null, this.defaultValue, this.perWorld, saved, base);
        }
    }
}
