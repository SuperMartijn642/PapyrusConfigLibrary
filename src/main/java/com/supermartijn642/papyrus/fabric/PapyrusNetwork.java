package com.supermartijn642.papyrus.fabric;

import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol;
import com.supermartijn642.papyrus.fabric.mixin.ServerCommonPacketListenerImplAccessor;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;

import java.util.function.Consumer;

public class PapyrusNetwork {

    private static final ConfigurationTask.Type SYNC_TASK = new ConfigurationTask.Type(Identifier.fromNamespaceAndPath(Papyrus.MODID, "sync_configs").toString());
    /**
     * Room for what a payload holds besides its data.
     */
    private static final int PAYLOAD_OVERHEAD = 1024;

    /**
     * Payloads of this size don't fit in one packet, registering them as large makes Fabric API split them.
     */
    public static void registerPayloads(){
        PayloadTypeRegistry.clientboundConfiguration().registerLarge(SyncPayload.TYPE, SyncPayload.CODEC, SyncPayload.MAX_BYTES + PAYLOAD_OVERHEAD);
        PayloadTypeRegistry.clientboundPlay().registerLarge(SyncPayload.TYPE, SyncPayload.CODEC, SyncPayload.MAX_BYTES + PAYLOAD_OVERHEAD);
        PayloadTypeRegistry.serverboundPlay().registerLarge(ClientValuesPayload.TYPE, ClientValuesPayload.CODEC, ClientValuesPayload.MAX_BYTES + PAYLOAD_OVERHEAD);
        PayloadTypeRegistry.serverboundPlay().registerLarge(RemoteRequestPayload.TYPE, RemoteRequestPayload.CODEC, RemoteProtocol.MAX_REQUEST_BYTES + PAYLOAD_OVERHEAD);
        PayloadTypeRegistry.clientboundPlay().registerLarge(RemoteResponsePayload.TYPE, RemoteResponsePayload.CODEC, RemoteProtocol.MAX_RESPONSE_BYTES + PAYLOAD_OVERHEAD);
    }

    public static void registerServerReceivers(){
        ServerPlayNetworking.registerGlobalReceiver(ClientValuesPayload.TYPE, PapyrusNetwork::handleClientValues);
        ServerPlayNetworking.registerGlobalReceiver(RemoteRequestPayload.TYPE, PapyrusNetwork::handleRemoteRequest);
    }

    public static void registerConfigurationTasks(ServerConfigurationPacketListenerImpl listener, FabricPlatform platform){
        // The host of a singleplayer or LAN world has the values already
        if(ServerConfigurationNetworking.canSend(listener, SyncPayload.TYPE) && !((ServerCommonPacketListenerImplAccessor)listener).papyrus$getConnection().isMemoryConnection())
            listener.addTask(new SyncTask(listener, platform));
    }

    public static SyncPayload createSyncPayload(String configId){
        PapyrusBuffer buffer = new PapyrusBuffer();
        PapyrusCore.writeSync(configId, buffer);
        return new SyncPayload(configId, buffer.toByteArray());
    }

    public static void handleSync(SyncPayload payload){
        try{
            PapyrusCore.readSync(payload.configId(), PapyrusBuffer.wrap(payload.data()));
        }catch(Exception e){
            PapyrusCore.LOGGER.error("Failed to read the synced values of config '" + payload.configId() + "' sent by the server!", e);
        }
    }

    private static void handleClientValues(ClientValuesPayload payload, ServerPlayNetworking.Context context){
        try{
            PapyrusCore.readClientValues(context.player().getUUID(), PapyrusBuffer.wrap(payload.data()));
        }catch(Exception e){
            PapyrusCore.LOGGER.error("Failed to read the client values sent by player '" + context.player().getName().getString() + "'!", e);
        }
    }

    private static void handleRemoteRequest(RemoteRequestPayload payload, ServerPlayNetworking.Context context){
        ServerPlayer player = context.player();
        // What was still waiting when the player left
        if(player.hasDisconnected())
            return;
        try{
            context.responseSender().sendPacket(new RemoteResponsePayload(PapyrusCore.handleRemoteRequest(player.getUUID(), player.getGameProfile().name(), payload.data())));
        }catch(Exception e){
            PapyrusCore.LOGGER.error("Failed to answer a config request of player '" + player.getName().getString() + "'!", e);
        }
    }

    public static void handleRemoteResponse(RemoteResponsePayload payload){
        try{
            PapyrusCore.handleRemoteResponse(payload.data());
        }catch(Exception e){
            PapyrusCore.LOGGER.error("Failed to handle the server's answer to a config request!", e);
        }
    }

    private static class SyncTask implements ConfigurationTask {

        private final ServerConfigurationPacketListenerImpl listener;
        private final FabricPlatform platform;

        private SyncTask(ServerConfigurationPacketListenerImpl listener, FabricPlatform platform){
            this.listener = listener;
            this.platform = platform;
        }

        @Override
        public void start(Consumer<Packet<?>> sender){
            // A change after this point reaches the player when they join, see FabricPlatform#onPlayerLoggedIn
            this.platform.recordConfigurationSync(this.listener.getOwner().id());
            for(String configId : PapyrusCore.getSyncedConfigIds()){
                try{
                    sender.accept(ServerConfigurationNetworking.createClientboundPacket(createSyncPayload(configId)));
                }catch(Exception e){
                    PapyrusCore.LOGGER.error("Failed to write the synced values of config '" + configId + "'!", e);
                }
            }
            this.listener.completeTask(SYNC_TASK);
        }

        @Override
        public Type type(){
            return SYNC_TASK;
        }
    }
}
