package com.supermartijn642.papyrus.core;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.ReloadAction;
import net.minecraft.core.RegistryAccess;

import java.nio.file.Path;
import java.util.UUID;

/**
 * What the core needs from the loader. Implemented once per loader (NeoForge: {@code neoforge.NeoForgePlatform}).
 */
public interface PapyrusPlatform {

    /**
     * The game's {@code config} folder.
     */
    Path getConfigDirectory();

    /**
     * The game's folder, which holds {@code config} and {@code defaultconfigs}.
     */
    Path getGameDirectory();

    boolean isPhysicalClient();

    boolean isDevelopmentEnvironment();

    boolean isModLoaded(String modid);

    /**
     * The mod's display name, or the id when the mod isn't loaded.
     */
    String getModName(String modid);

    /**
     * Runs the task on the thread config changes are applied on. Server side changes (from COMMON and SERVER config
     * files and world files) run on the server thread when a server is running, which on a physical client is the
     * integrated server (singleplayer or LAN); otherwise on the client thread on a physical client and the server
     * thread on a dedicated server. Client side changes (from CLIENT config files) run on the client thread. While mods
     * load, and on a dedicated server until the server exists, the task waits and runs on the main thread afterwards.
     *
     * @param serverSide whether the task changes values of the server side (COMMON or SERVER) rather than CLIENT values
     */
    void executeOnMainThread(boolean serverSide, Runnable task);

    /**
     * Sends the config's synced values ({@link PapyrusCore#writeSync}) to every player on the running server that has
     * Papyrus. Does nothing without a running server.
     */
    void sendSync(String configId);

    /**
     * Sends the client values marked to be sent to the server ({@link PapyrusCore#writeClientValues}) to the server the
     * client is connected to, when that server has Papyrus.
     */
    void sendClientValues();

    /**
     * Server side: whether this is a dedicated server instead of a player's world.
     */
    boolean isDedicatedServer();

    /**
     * Server side: whether the player may change the mod's values on this server, by the server's settings and the
     * loader's permissions. The host of a singleplayer or LAN world always may.
     *
     * @param modid the mod, or null for whether they may for any mod
     */
    boolean canEditRemotely(UUID player, String modid);

    /**
     * Server side: called when a setting changed who may edit the server's values.
     */
    default void onEditorsChanged(){
    }

    /**
     * Server side: shows the message in the chat of every player who may change the mod's values.
     *
     * @param except the player to leave out, or null
     */
    void notifyEditors(String modid, UUID except, Message message);

    /**
     * Client side: sends a request of the config screens to the server the client is connected to. Its answer goes to
     * {@link PapyrusCore#handleRemoteResponse}.
     *
     * @return false when that server can't answer it
     */
    boolean sendRemoteRequest(byte[] data);

    /**
     * Runs one of the built-in reload actions ({@link ReloadAction#RESOURCES}, {@link ReloadAction#CHUNKS},
     * {@link ReloadAction#DATAPACKS}) where it applies; does nothing where it doesn't (chunks on a dedicated server).
     */
    void runReloadAction(ReloadAction action);

    /**
     * The registries of the running server, else those of the server the client is connected to, else null. Used to
     * check registry, tag and filter values against what's loaded, data-driven registries included.
     */
    RegistryAccess getRegistryAccess();
}
