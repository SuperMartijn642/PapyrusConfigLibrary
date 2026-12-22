package com.supermartijn642.papyrus.forge;

import com.mojang.serialization.MapCodec;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.command.PapyrusCommand;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.forge.client.PapyrusClient;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.network.GatherLoginConfigurationTasksEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.eventbus.api.listener.Priority;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.server.permission.events.PermissionGatherEvent;

import java.util.UUID;

/**
 * Registers the handlers on the mod and game event buses.
 */
public class PapyrusEvents {

    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITION_CODECS = DeferredRegister.create(ForgeRegistries.Keys.CONDITION_SERIALIZERS, Papyrus.MODID);

    private final ForgePlatform platform;

    public PapyrusEvents(ForgePlatform platform){
        this.platform = platform;
    }

    public void register(BusGroup modBusGroup){
        CONDITION_CODECS.register("value", () -> PapyrusValueCondition.CODEC);
        CONDITION_CODECS.register(modBusGroup);
        PapyrusNetwork.registerPayloads();
        // A low priority puts the task behind Forge's own: once those are done, the server knows which channels the client has
        GatherLoginConfigurationTasksEvent.BUS.addListener(Priority.LOW, this::registerConfigurationTasks);
        FMLLoadCompleteEvent.getBus(modBusGroup).addListener(this::onLoadComplete);

        ServerAboutToStartEvent.BUS.addListener(this::onServerAboutToStart);
        ServerStartedEvent.BUS.addListener(this::onServerStarted);
        ServerStoppedEvent.BUS.addListener(this::onServerStopped);
        PlayerEvent.PlayerLoggedInEvent.BUS.addListener(this::onPlayerLoggedIn);
        PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(this::onPlayerLoggedOut);
        PermissionGatherEvent.Nodes.BUS.addListener(PapyrusPermissions::registerNodes);
        RegisterCommandsEvent.BUS.addListener((RegisterCommandsEvent event) -> PapyrusCommand.register(event.getDispatcher()));
        if(FMLEnvironment.dist.isClient())
            PapyrusClient.registerEventListeners(modBusGroup);
    }

    private void onLoadComplete(FMLLoadCompleteEvent event){
        // Queued work runs on the main thread once every mod's handlers of this event have run
        event.enqueueWork(() -> {
            PapyrusCore.closeRegistration();
            this.platform.markLoadComplete();
        });
    }

    private void registerConfigurationTasks(GatherLoginConfigurationTasksEvent event){
        PapyrusNetwork.registerConfigurationTasks(event, this.platform);
    }

    private void onServerAboutToStart(ServerAboutToStartEvent event){
        this.platform.onServerAboutToStart();
        PapyrusCore.onServerStarting(event.getServer().getWorldPath(LevelResource.ROOT));
    }

    private void onServerStarted(ServerStartedEvent event){
        // A datapack reload because the world files changed a value that data conditions read waits for this
        this.platform.onServerStarted();
    }

    private void onServerStopped(ServerStoppedEvent event){
        this.platform.onServerStopped();
        PapyrusCore.onServerStopped();
    }

    private void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event){
        if(event.getEntity() instanceof ServerPlayer player)
            this.platform.onPlayerLoggedIn(player);
    }

    private void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event){
        UUID player = event.getEntity().getUUID();
        this.platform.onPlayerLoggedOut(player);
        PapyrusCore.onPlayerLeft(player);
    }
}
