package com.supermartijn642.papyrus.neoforge;

import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.core.PapyrusCore;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.configuration.ServerConfigurationPacketListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.neoforged.neoforge.network.configuration.ICustomConfigurationTask;
import net.neoforged.neoforge.network.event.RegisterConfigurationTasksEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.function.Consumer;

public class PapyrusNetwork {

    private static final ConfigurationTask.Type SYNC_TASK = new ConfigurationTask.Type(ResourceLocation.fromNamespaceAndPath(Papyrus.MODID, "sync_configs"));

    public static void registerPayloads(RegisterPayloadHandlersEvent event){
        PayloadRegistrar registrar = event.registrar(Papyrus.MODID).versioned("1").optional();
        registrar.commonToClient(SyncPayload.TYPE, SyncPayload.CODEC, PapyrusNetwork::handleSync);
        registrar.playToServer(ClientValuesPayload.TYPE, ClientValuesPayload.CODEC, PapyrusNetwork::handleClientValues);
        registrar.playToServer(RemoteRequestPayload.TYPE, RemoteRequestPayload.CODEC, PapyrusNetwork::handleRemoteRequest);
        registrar.playToClient(RemoteResponsePayload.TYPE, RemoteResponsePayload.CODEC, PapyrusNetwork::handleRemoteResponse);
    }

    public static void registerConfigurationTasks(RegisterConfigurationTasksEvent event, NeoForgePlatform platform){
        ServerConfigurationPacketListener listener = event.getListener();
        // The host of a singleplayer or LAN world has the values already
        if(listener.hasChannel(SyncPayload.TYPE) && !listener.getConnection().isMemoryConnection())
            event.register(new SyncTask(listener, platform));
    }

    public static SyncPayload createSyncPayload(String configId){
        PapyrusBuffer buffer = new PapyrusBuffer();
        PapyrusCore.writeSync(configId, buffer);
        return new SyncPayload(configId, buffer.toByteArray());
    }

    private static void handleSync(SyncPayload payload, IPayloadContext context){
        try{
            PapyrusCore.readSync(payload.configId(), PapyrusBuffer.wrap(payload.data()));
        }catch(Exception e){
            PapyrusCore.LOGGER.error("Failed to read the synced values of config '" + payload.configId() + "' sent by the server!", e);
        }
    }

    private static void handleClientValues(ClientValuesPayload payload, IPayloadContext context){
        try{
            PapyrusCore.readClientValues(context.player().getUUID(), PapyrusBuffer.wrap(payload.data()));
        }catch(Exception e){
            PapyrusCore.LOGGER.error("Failed to read the client values sent by player '" + context.player().getName().getString() + "'!", e);
        }
    }

    private static void handleRemoteRequest(RemoteRequestPayload payload, IPayloadContext context){
        // What was still waiting when the player left
        if(context.player() instanceof ServerPlayer player && player.hasDisconnected())
            return;
        try{
            context.reply(new RemoteResponsePayload(PapyrusCore.handleRemoteRequest(context.player().getUUID(), context.player().getGameProfile().getName(), payload.data())));
        }catch(Exception e){
            PapyrusCore.LOGGER.error("Failed to answer a config request of player '" + context.player().getName().getString() + "'!", e);
        }
    }

    private static void handleRemoteResponse(RemoteResponsePayload payload, IPayloadContext context){
        try{
            PapyrusCore.handleRemoteResponse(payload.data());
        }catch(Exception e){
            PapyrusCore.LOGGER.error("Failed to handle the server's answer to a config request!", e);
        }
    }

    private static class SyncTask implements ICustomConfigurationTask {

        private final ServerConfigurationPacketListener listener;
        private final NeoForgePlatform platform;

        private SyncTask(ServerConfigurationPacketListener listener, NeoForgePlatform platform){
            this.listener = listener;
            this.platform = platform;
        }

        @Override
        public void run(Consumer<CustomPacketPayload> sender){
            // A change after this point reaches the player when they join, see NeoForgePlatform#onPlayerLoggedIn
            if(this.listener instanceof ServerCommonPacketListenerImpl impl)
                this.platform.recordConfigurationSync(impl.getOwner().getId());
            for(String configId : PapyrusCore.getSyncedConfigIds()){
                try{
                    sender.accept(createSyncPayload(configId));
                }catch(Exception e){
                    PapyrusCore.LOGGER.error("Failed to write the synced values of config '" + configId + "'!", e);
                }
            }
            this.listener.finishCurrentTask(SYNC_TASK);
        }

        @Override
        public Type type(){
            return SYNC_TASK;
        }
    }
}
