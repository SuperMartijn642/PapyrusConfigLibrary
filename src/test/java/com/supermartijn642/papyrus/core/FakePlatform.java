package com.supermartijn642.papyrus.core;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.ReloadAction;
import com.supermartijn642.papyrus.core.remote.RemoteActor;
import com.supermartijn642.papyrus.core.remote.RemoteClient;
import com.supermartijn642.papyrus.core.remote.RemoteEditing;
import net.minecraft.core.RegistryAccess;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;

/**
 * A platform for tests: folders in a temporary directory, tasks run at once (their side is recorded), and network calls
 * recorded.
 */
public class FakePlatform implements PapyrusPlatform {

    public static final RemoteActor PLAYER = new RemoteActor(new UUID(0, 1), "Alex");

    public final Path gameDirectory;
    public final Set<String> loadedMods = new HashSet<>();
    public final List<String> sentSyncs = new ArrayList<>();
    public final List<ReloadAction> reloadActions = new ArrayList<>();
    public final List<Boolean> taskSides = new ArrayList<>();
    /**
     * Where tasks wait to be run by the test, null to run them at once.
     */
    public List<Runnable> waitingTasks;
    public boolean physicalClient = true;
    public boolean developmentEnvironment = false;
    public int clientValueSends;
    /**
     * Who may edit what; the mod id is null for "any mod".
     */
    public BiPredicate<UUID,String> editors = (player, modid) -> false;
    public final List<Message> notices = new ArrayList<>();
    public final List<UUID> noticeExceptions = new ArrayList<>();
    public final List<byte[]> remoteRequests = new ArrayList<>();
    public boolean serverHasRemoteEditing = true;
    public boolean dedicatedServer = true;
    /**
     * Whether remote requests are answered at once, by the configs in this game as if they were the server's.
     */
    public boolean answersRemoteRequests;

    public FakePlatform(Path gameDirectory){
        this.gameDirectory = gameDirectory;
    }

    @Override
    public Path getConfigDirectory(){
        return this.gameDirectory.resolve("config");
    }

    @Override
    public Path getGameDirectory(){
        return this.gameDirectory;
    }

    @Override
    public boolean isPhysicalClient(){
        return this.physicalClient;
    }

    @Override
    public boolean isDevelopmentEnvironment(){
        return this.developmentEnvironment;
    }

    @Override
    public boolean isModLoaded(String modid){
        return this.loadedMods.contains(modid);
    }

    @Override
    public String getModName(String modid){
        return modid.equals("testmod") ? "Test Mod" : modid;
    }

    @Override
    public void executeOnMainThread(boolean serverSide, Runnable task){
        this.taskSides.add(serverSide);
        if(this.waitingTasks == null)
            task.run();
        else
            this.waitingTasks.add(task);
    }

    @Override
    public void sendSync(String configId){
        this.sentSyncs.add(configId);
    }

    @Override
    public void sendClientValues(){
        this.clientValueSends++;
    }

    @Override
    public boolean isDedicatedServer(){
        return this.dedicatedServer;
    }

    @Override
    public boolean canEditRemotely(UUID player, String modid){
        return this.editors.test(player, modid);
    }

    @Override
    public void notifyEditors(String modid, UUID except, Message message){
        this.notices.add(message);
        this.noticeExceptions.add(except);
    }

    @Override
    public boolean sendRemoteRequest(byte[] data){
        if(this.serverHasRemoteEditing)
            this.remoteRequests.add(data);
        if(this.serverHasRemoteEditing && this.answersRemoteRequests)
            this.answer(data);
        return this.serverHasRemoteEditing;
    }

    /**
     * Has the player {@link #PLAYER} send the request to the server and get its answer.
     */
    public void answer(byte[] request){
        RemoteClient.handleResponse(RemoteEditing.handleRequest(PLAYER, request));
    }

    @Override
    public void runReloadAction(ReloadAction action){
        this.reloadActions.add(action);
    }

    @Override
    public RegistryAccess getRegistryAccess(){
        return null;
    }
}
