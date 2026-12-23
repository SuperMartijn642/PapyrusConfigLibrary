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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public class PapyrusNetwork {

    private static final ConfigurationTask.Type SYNC_TASK = new ConfigurationTask.Type(ResourceLocation.fromNamespaceAndPath(Papyrus.MODID, "sync_configs").toString());
    /**
     * The payload each player is sending in parts, gone when the player leaves. Only used on the server thread.
     */
    private static final Map<ServerGamePacketListenerImpl,AtomicReference<PayloadSplitter.Assembly>> SERVER_ASSEMBLIES = new WeakHashMap<>();
    /**
     * The payload the server is sending in parts. Only used on the client thread.
     */
    private static final AtomicReference<PayloadSplitter.Assembly> CLIENT_ASSEMBLY = new AtomicReference<>();

    /**
     * A payload which is too big for one packet is sent as parts, see {@link PayloadSplitter}.
     */
    public static void registerPayloads(){
        PayloadTypeRegistry.configurationS2C().register(SyncPayload.TYPE, SyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncPayload.TYPE, SyncPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ClientValuesPayload.TYPE, ClientValuesPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(RemoteRequestPayload.TYPE, RemoteRequestPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(RemoteResponsePayload.TYPE, RemoteResponsePayload.CODEC);
        PayloadTypeRegistry.configurationS2C().register(PartPayload.TYPE, PartPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PartPayload.TYPE, PartPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(PartPayload.TYPE, PartPayload.CODEC);
    }

    public static void registerServerReceivers(){
        ServerPlayNetworking.registerGlobalReceiver(ClientValuesPayload.TYPE, PapyrusNetwork::handleClientValues);
        ServerPlayNetworking.registerGlobalReceiver(RemoteRequestPayload.TYPE, PapyrusNetwork::handleRemoteRequest);
        ServerPlayNetworking.registerGlobalReceiver(PartPayload.TYPE, PapyrusNetwork::handleServerboundPart);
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

    /**
     * Called on the client thread.
     */
    public static void handleClientboundPart(PartPayload part){
        if(part.payload().equals(SyncPayload.TYPE.id()))
            PayloadSplitter.receive(part, CLIENT_ASSEMBLY, SyncPayload.MAX_BYTES, SyncPayload.CODEC, PapyrusNetwork::handleSync);
        else if(part.payload().equals(RemoteResponsePayload.TYPE.id()))
            PayloadSplitter.receive(part, CLIENT_ASSEMBLY, RemoteProtocol.MAX_RESPONSE_BYTES, RemoteResponsePayload.CODEC, PapyrusNetwork::handleRemoteResponse);
    }

    private static void handleServerboundPart(PartPayload part, ServerPlayNetworking.Context context){
        AtomicReference<PayloadSplitter.Assembly> assembly = SERVER_ASSEMBLIES.computeIfAbsent(context.player().connection, connection -> new AtomicReference<>());
        if(part.payload().equals(ClientValuesPayload.TYPE.id()))
            PayloadSplitter.receive(part, assembly, ClientValuesPayload.MAX_BYTES, ClientValuesPayload.CODEC, payload -> handleClientValues(payload, context));
        else if(part.payload().equals(RemoteRequestPayload.TYPE.id()))
            PayloadSplitter.receive(part, assembly, RemoteProtocol.MAX_REQUEST_BYTES, RemoteRequestPayload.CODEC, payload -> handleRemoteRequest(payload, context));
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
            RemoteResponsePayload response = new RemoteResponsePayload(PapyrusCore.handleRemoteRequest(player.getUUID(), player.getGameProfile().getName(), payload.data()));
            PayloadSplitter.send(context.responseSender()::sendPacket, PayloadSplitter.CLIENTBOUND_PART_BYTES, response, RemoteResponsePayload.CODEC);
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
            this.platform.recordConfigurationSync(this.listener.getOwner().getId());
            for(String configId : PapyrusCore.getSyncedConfigIds()){
                try{
                    PayloadSplitter.send(payload -> sender.accept(ServerConfigurationNetworking.createS2CPacket(payload)),
                        PayloadSplitter.CLIENTBOUND_PART_BYTES, createSyncPayload(configId), SyncPayload.CODEC);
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
