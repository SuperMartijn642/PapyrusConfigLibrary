package com.supermartijn642.papyrus.fabric;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.ReloadAction;
import com.supermartijn642.papyrus.core.Messages;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.PapyrusPlatform;
import com.supermartijn642.papyrus.fabric.client.PapyrusClient;
import com.supermartijn642.papyrus.fabric.mixin.ServerCommonPacketListenerImplAccessor;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Created by {@link java.util.ServiceLoader} the first time the core needs it, which can be before Papyrus's own
 * entrypoint runs, when another mod builds a config first. Only Fabric Loader's directories, environment type and mod
 * list are used before load is complete, and those are set up before any entrypoint runs.
 */
public class FabricPlatform implements PapyrusPlatform {

    private final Object lock = new Object();
    private final List<PendingTask> pendingTasks = new ArrayList<>();
    private volatile boolean loadComplete = false;
    private volatile boolean serverStarted = false;
    /**
     * The server that is starting, running or stopping, else null.
     */
    private volatile MinecraftServer currentServer = null;
    /**
     * Only used on the server thread.
     */
    private boolean datapacksReloading = false;
    private volatile boolean datapackReloadPending = false;

    /**
     * Counts the calls of {@link #sendSync}, to tell players who were still configuring that they missed one.
     */
    private final AtomicLong syncGeneration = new AtomicLong();
    private final Map<UUID,Long> configurationSyncs = new ConcurrentHashMap<>();

    public FabricPlatform(){
    }

    /**
     * Called when mod loading is over: on the client thread when the game starts running, or on the server thread when a
     * dedicated server is about to start. The tasks that came in while mods loaded run then.
     */
    public void markLoadComplete(){
        this.loadComplete = true;
        this.runPendingTasks();
    }

    @Override
    public Path getConfigDirectory(){
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public Path getGameDirectory(){
        return FabricLoader.getInstance().getGameDir();
    }

    @Override
    public boolean isPhysicalClient(){
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
    }

    @Override
    public boolean isDevelopmentEnvironment(){
        return FabricLoader.getInstance().isDevelopmentEnvironment();
    }

    @Override
    public boolean isModLoaded(String modid){
        return FabricLoader.getInstance().isModLoaded(modid);
    }

    @Override
    public String getModName(String modid){
        return FabricLoader.getInstance().getModContainer(modid).map(container -> container.getMetadata().getName()).orElse(modid);
    }

    @Override
    public void executeOnMainThread(boolean serverSide, Runnable task){
        synchronized(this.lock){
            if(!this.loadComplete){
                this.pendingTasks.add(new PendingTask(serverSide, task));
                return;
            }
        }
        this.dispatch(serverSide, task);
    }

    private void dispatch(boolean serverSide, Runnable task){
        MinecraftServer server = this.currentServer;
        if(this.isPhysicalClient()){
            // The integrated server has its own thread, the client thread is for the client's own values and while no server runs
            if(serverSide && server != null)
                executeOn(server, task);
            else
                PapyrusClient.executeNow(task);
        }else if(server != null)
            executeOn(server, task);
        else{
            // A dedicated server's thread doesn't exist yet: wait for it
            synchronized(this.lock){
                this.pendingTasks.add(new PendingTask(serverSide, task));
            }
        }
    }

    /**
     * Runs the task now on the server's own thread, where {@code execute} makes it wait when called from another task.
     */
    private static void executeOn(MinecraftServer server, Runnable task){
        if(server.isSameThread())
            task.run();
        else
            server.execute(task);
    }

    private void runPendingTasks(){
        List<PendingTask> tasks;
        synchronized(this.lock){
            tasks = new ArrayList<>(this.pendingTasks);
            this.pendingTasks.clear();
        }
        for(PendingTask task : tasks)
            this.dispatch(task.serverSide(), task.task());
    }

    /**
     * Called when a server is about to start, on its thread.
     */
    public void onServerAboutToStart(MinecraftServer server){
        this.currentServer = server;
        this.serverStarted = false;
        this.datapackReloadPending = false;
        this.datapacksReloading = false;
        this.runPendingTasks();
    }

    /**
     * Called when a server has started, on its thread.
     */
    public void onServerStarted(){
        this.serverStarted = true;
        if(this.datapackReloadPending){
            this.datapackReloadPending = false;
            this.reloadDatapacks();
        }
    }

    /**
     * Called when a server has stopped.
     */
    public void onServerStopped(){
        this.serverStarted = false;
        this.datapackReloadPending = false;
        this.configurationSyncs.clear();
    }

    /**
     * Called after the core has handled the stopped server, which it can still reach until then.
     */
    public void forgetServer(){
        this.currentServer = null;
    }

    @Override
    public void sendSync(String configId){
        this.syncGeneration.incrementAndGet();
        MinecraftServer server = this.currentServer;
        if(server == null)
            return;
        server.execute(() -> {
            SyncPayload payload = null;
            for(ServerPlayer player : server.getPlayerList().getPlayers()){
                if(!this.receivesSync(player))
                    continue;
                if(payload == null)
                    payload = PapyrusNetwork.createSyncPayload(configId);
                PayloadSplitter.send(part -> ServerPlayNetworking.send(player, part), PayloadSplitter.CLIENTBOUND_PART_BYTES, payload, SyncPayload.CODEC);
            }
        });
    }

    /**
     * The host of a singleplayer or LAN world shares the values; guests and remote players have a network connection.
     */
    private boolean receivesSync(ServerPlayer player){
        return ServerPlayNetworking.canSend(player, SyncPayload.TYPE)
            && !((ServerCommonPacketListenerImplAccessor)player.connection).papyrus$getConnection().isMemoryConnection();
    }

    /**
     * Called by the configuration task right before it sends the synced values to the player.
     */
    public void recordConfigurationSync(UUID player){
        this.configurationSyncs.put(player, this.syncGeneration.get());
    }

    /**
     * Called when a player joined the game. A player who was still in the configuration phase when a config changed
     * missed that change, so every synced config is sent again.
     */
    public void onPlayerLoggedIn(ServerPlayer player){
        Long recorded = this.configurationSyncs.remove(player.getUUID());
        if(recorded == null || recorded == this.syncGeneration.get() || !this.receivesSync(player))
            return;
        for(String configId : PapyrusCore.getSyncedConfigIds()){
            try{
                PayloadSplitter.send(payload -> ServerPlayNetworking.send(player, payload), PayloadSplitter.CLIENTBOUND_PART_BYTES,
                    PapyrusNetwork.createSyncPayload(configId), SyncPayload.CODEC);
            }catch(Exception e){
                PapyrusCore.LOGGER.error("Failed to send the values of config '" + configId + "' to player '" + player.getName().getString() + "'!", e);
            }
        }
    }

    /**
     * Called when a player left the game.
     */
    public void onPlayerLoggedOut(UUID player){
        this.configurationSyncs.remove(player);
    }

    @Override
    public void sendClientValues(){
        if(this.isPhysicalClient())
            PapyrusClient.sendClientValues();
    }

    @Override
    public boolean isDedicatedServer(){
        return !this.isPhysicalClient();
    }

    @Override
    public boolean canEditRemotely(UUID player, String modid){
        MinecraftServer server = this.currentServer;
        ServerPlayer serverPlayer = server == null ? null : server.getPlayerList().getPlayer(player);
        return serverPlayer != null && PapyrusPermissions.canEdit(server, serverPlayer, modid);
    }

    @Override
    public void onEditorsChanged(){
        MinecraftServer server = this.currentServer;
        if(server == null)
            return;
        // Players only know the commands they may use
        server.execute(() -> server.getPlayerList().getPlayers().forEach(player -> server.getCommands().sendCommands(player)));
    }

    @Override
    public void notifyEditors(String modid, UUID except, Message message){
        MinecraftServer server = this.currentServer;
        if(server == null)
            return;
        Component component = Messages.toComponent(message).copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
        for(ServerPlayer player : server.getPlayerList().getPlayers()){
            if(!player.getUUID().equals(except) && PapyrusPermissions.canEdit(server, player, modid))
                player.sendSystemMessage(component);
        }
    }

    @Override
    public boolean sendRemoteRequest(byte[] data){
        return this.isPhysicalClient() && PapyrusClient.sendRemoteRequest(data);
    }

    @Override
    public void runReloadAction(ReloadAction action){
        if(!action.isBuiltIn())
            return;
        if(action.equals(ReloadAction.DATAPACKS)){
            if(this.currentServer == null)
                return;
            // While the server starts (a world file changed a value that data conditions read) the reload waits until it has started
            if(this.serverStarted)
                this.reloadDatapacks();
            else
                this.datapackReloadPending = true;
        }else if(this.isPhysicalClient()){
            // PapyrusClient hops to the client thread, this can be called from the server thread
            if(action.equals(ReloadAction.RESOURCES))
                PapyrusClient.reloadResources();
            else if(action.equals(ReloadAction.CHUNKS))
                PapyrusClient.reloadChunks();
        }
    }

    private void reloadDatapacks(){
        MinecraftServer server = this.currentServer;
        if(server == null)
            return;
        server.execute(() -> {
            // Changes during a reload share one more after it, so quick changes don't pile up reloads
            if(this.datapacksReloading){
                this.datapackReloadPending = true;
                return;
            }
            this.datapacksReloading = true;
            server.reloadResources(server.getPackRepository().getSelectedIds()).whenCompleteAsync((result, e) -> {
                if(e != null)
                    PapyrusCore.LOGGER.error("Failed to reload the data packs after a config change!", e);
                this.datapacksReloading = false;
                if(this.datapackReloadPending && this.serverStarted){
                    this.datapackReloadPending = false;
                    this.reloadDatapacks();
                }
            }, server);
        });
    }

    @Override
    public RegistryAccess getRegistryAccess(){
        MinecraftServer server = this.currentServer;
        if(server != null)
            return server.registryAccess();
        return this.isPhysicalClient() ? PapyrusClient.getRegistryAccess() : null;
    }

    private record PendingTask(boolean serverSide, Runnable task) {
    }
}
