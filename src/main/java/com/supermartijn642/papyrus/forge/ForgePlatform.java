package com.supermartijn642.papyrus.forge;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.ReloadAction;
import com.supermartijn642.papyrus.core.Messages;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.PapyrusPlatform;
import com.supermartijn642.papyrus.forge.client.PapyrusClient;
import net.minecraft.ChatFormatting;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Created by {@link java.util.ServiceLoader} the first time the core needs it, which can be on any thread while mods are
 * constructed in parallel. Only FMLPaths, FMLEnvironment and the mod list are used before load is complete, and FML sets
 * those up before it constructs any mod.
 */
public class ForgePlatform implements PapyrusPlatform {

    private final Object lock = new Object();
    private final List<PendingTask> pendingTasks = new ArrayList<>();
    private volatile boolean loadComplete = false;
    private volatile boolean serverStarted = false;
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

    public ForgePlatform(){
    }

    /**
     * Called when mod loading is over, on the main thread. From then on the client and server threads are running, and
     * the tasks that came in while mods loaded run.
     */
    public void markLoadComplete(){
        this.loadComplete = true;
        this.runPendingTasks();
    }

    @Override
    public Path getConfigDirectory(){
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public Path getGameDirectory(){
        return FMLPaths.GAMEDIR.get();
    }

    @Override
    public boolean isPhysicalClient(){
        return FMLEnvironment.dist.isClient();
    }

    @Override
    public boolean isDevelopmentEnvironment(){
        return !FMLEnvironment.production;
    }

    @Override
    public boolean isModLoaded(String modid){
        return ModList.get().isLoaded(modid);
    }

    @Override
    public String getModName(String modid){
        return ModList.get().getModContainerById(modid).map(container -> container.getModInfo().getDisplayName()).orElse(modid);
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
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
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
    public void onServerAboutToStart(){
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

    @Override
    public void sendSync(String configId){
        this.syncGeneration.incrementAndGet();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if(server == null)
            return;
        server.execute(() -> {
            SyncPayload payload = null;
            for(ServerPlayer player : server.getPlayerList().getPlayers()){
                if(!this.receivesSync(player))
                    continue;
                if(payload == null)
                    payload = PapyrusNetwork.createSyncPayload(configId);
                PapyrusNetwork.send(player.connection.getConnection(), payload, SyncPayload.CODEC);
            }
        });
    }

    /**
     * The host of a singleplayer or LAN world shares the values; guests and remote players have a network connection.
     */
    private boolean receivesSync(ServerPlayer player){
        return PapyrusNetwork.hasChannel(player.connection.getConnection()) && !player.connection.getConnection().isMemoryConnection();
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
                PapyrusNetwork.send(player.connection.getConnection(), PapyrusNetwork.createSyncPayload(configId), SyncPayload.CODEC);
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
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        ServerPlayer serverPlayer = server == null ? null : server.getPlayerList().getPlayer(player);
        return serverPlayer != null && PapyrusPermissions.canEdit(server, serverPlayer, modid);
    }

    @Override
    public void onEditorsChanged(){
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if(server == null)
            return;
        // Players only know the commands they may use
        server.execute(() -> server.getPlayerList().getPlayers().forEach(player -> server.getCommands().sendCommands(player)));
    }

    @Override
    public void notifyEditors(String modid, UUID except, Message message){
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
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
            if(ServerLifecycleHooks.getCurrentServer() == null)
                return;
            // While the server starts (a world file changed a value that data conditions read) the reload waits for ServerStartedEvent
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
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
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
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if(server != null)
            return server.registryAccess();
        return this.isPhysicalClient() ? PapyrusClient.getRegistryAccess() : null;
    }

    private record PendingTask(boolean serverSide, Runnable task) {
    }
}
