package com.supermartijn642.papyrus.neoforge;

import com.mojang.serialization.MapCodec;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.command.PapyrusCommand;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.neoforge.client.PapyrusClient;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.event.RegisterConfigurationTasksEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.UUID;

/**
 * Registers the handlers on the mod and game event buses.
 */
public class PapyrusEvents {

    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITION_CODECS = DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, Papyrus.MODID);

    private final NeoForgePlatform platform;

    public PapyrusEvents(NeoForgePlatform platform){
        this.platform = platform;
    }

    public void register(IEventBus modEventBus){
        CONDITION_CODECS.register("value", () -> PapyrusValueCondition.CODEC);
        CONDITION_CODECS.register(modEventBus);
        modEventBus.addListener(PapyrusNetwork::registerPayloads);
        modEventBus.addListener(this::registerConfigurationTasks);
        modEventBus.addListener(this::onLoadComplete);

        NeoForge.EVENT_BUS.addListener(this::onServerAboutToStart);
        NeoForge.EVENT_BUS.addListener(this::onServerStarted);
        NeoForge.EVENT_BUS.addListener(this::onServerStopped);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(PapyrusPermissions::registerNodes);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> PapyrusCommand.register(event.getDispatcher()));
        if(FMLEnvironment.getDist().isClient())
            PapyrusClient.registerEventListeners(modEventBus);
    }

    private void onLoadComplete(FMLLoadCompleteEvent event){
        // Queued work runs on the main thread once every mod's handlers of this event have run
        event.enqueueWork(() -> {
            PapyrusCore.closeRegistration();
            this.platform.markLoadComplete();
        });
    }

    private void registerConfigurationTasks(RegisterConfigurationTasksEvent event){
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
