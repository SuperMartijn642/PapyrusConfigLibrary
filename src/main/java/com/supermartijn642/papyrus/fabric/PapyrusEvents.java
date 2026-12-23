package com.supermartijn642.papyrus.fabric;

import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.command.PapyrusCommand;
import com.supermartijn642.papyrus.core.PapyrusCore;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.util.UUID;

/**
 * Registers what Papyrus adds on both sides and the handlers of Fabric API's events.
 */
public class PapyrusEvents {

    /**
     * Event phase for what should run before the other mods' listeners.
     */
    private static final ResourceLocation EARLY_PHASE = ResourceLocation.fromNamespaceAndPath(Papyrus.MODID, "early");

    private final FabricPlatform platform;

    public PapyrusEvents(FabricPlatform platform){
        this.platform = platform;
    }

    public void register(){
        ResourceConditions.register(PapyrusValueCondition.TYPE);
        PapyrusNetwork.registerPayloads();
        PapyrusNetwork.registerServerReceivers();
        ServerConfigurationConnectionEvents.CONFIGURE.register((listener, server) -> PapyrusNetwork.registerConfigurationTasks(listener, this.platform));

        ServerLifecycleEvents.SERVER_STARTING.addPhaseOrdering(EARLY_PHASE, Event.DEFAULT_PHASE);
        ServerLifecycleEvents.SERVER_STARTING.register(EARLY_PHASE, this::onServerAboutToStart);
        ServerLifecycleEvents.SERVER_STARTED.register(this::onServerStarted);
        ServerLifecycleEvents.SERVER_STOPPED.register(this::onServerStopped);
        ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> this.platform.onPlayerLoggedIn(listener.getPlayer()));
        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> this.onPlayerLoggedOut(server, listener.getPlayer().getUUID()));
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> PapyrusCommand.register(dispatcher));
    }

    private void onServerAboutToStart(MinecraftServer server){
        // A dedicated server has no other moment at which mods are done loading, on the client the game has started already
        if(!this.platform.isPhysicalClient()){
            PapyrusCore.closeRegistration();
            this.platform.markLoadComplete();
        }
        this.platform.onServerAboutToStart(server);
        PapyrusCore.onServerStarting(server.getWorldPath(LevelResource.ROOT));
    }

    private void onServerStarted(MinecraftServer server){
        // A datapack reload because the world files changed a value that data conditions read waits for this
        this.platform.onServerStarted();
    }

    private void onServerStopped(MinecraftServer server){
        this.platform.onServerStopped();
        PapyrusCore.onServerStopped();
        this.platform.forgetServer();
    }

    private void onPlayerLoggedOut(MinecraftServer server, UUID player){
        Runnable task = () -> {
            this.platform.onPlayerLoggedOut(player);
            PapyrusCore.onPlayerLeft(player);
        };
        // A connection which drops is reported on the network thread
        if(server.isSameThread())
            task.run();
        else
            server.execute(task);
    }
}
