package com.supermartijn642.papyrus.forge;

import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.Connection;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.event.network.GatherLoginConfigurationTasksEvent;
import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.config.ConfigurationTaskContext;

import java.util.function.Consumer;

public class PapyrusNetwork {

    private static final ConfigurationTask.Type SYNC_TASK = new ConfigurationTask.Type(Papyrus.MODID + ":sync_configs");

    private static Channel<CustomPacketPayload> channel;

    public static void registerPayloads(){
        // Optional: a client or server without Papyrus can still connect
        channel = ChannelBuilder.named(ResourceLocation.fromNamespaceAndPath(Papyrus.MODID, "main"))
            .networkProtocolVersion(1)
            .optional()
            .payloadChannel()
            .any()
                .clientbound()
                    .addMain(SyncPayload.TYPE, SyncPayload.CODEC.cast(), PapyrusNetwork::handleSync)
                .bidirectional()
                    .addMain(PartPayload.TYPE, PartPayload.CODEC.cast(), PapyrusNetwork::handlePart)
            .play()
                .serverbound()
                    .addMain(ClientValuesPayload.TYPE, ClientValuesPayload.CODEC.cast(), PapyrusNetwork::handleClientValues)
                    .addMain(RemoteRequestPayload.TYPE, RemoteRequestPayload.CODEC.cast(), PapyrusNetwork::handleRemoteRequest)
                .clientbound()
                    .addMain(RemoteResponsePayload.TYPE, RemoteResponsePayload.CODEC.cast(), PapyrusNetwork::handleRemoteResponse)
            .build();
    }

    public static void registerConfigurationTasks(GatherLoginConfigurationTasksEvent event, ForgePlatform platform){
        // The host of a singleplayer or LAN world has the values already
        if(!event.getConnection().isMemoryConnection())
            event.addTask(new SyncTask(platform));
    }

    /**
     * Whether the other side of the connection has Papyrus, nothing may be sent to it otherwise.
     */
    public static boolean hasChannel(Connection connection){
        return channel.isRemotePresent(connection);
    }

    /**
     * Sends the payload to the other side of the connection, in parts if it is too big for one packet.
     */
    public static <T extends CustomPacketPayload> void send(Connection connection, T payload, StreamCodec<ByteBuf,T> codec){
        PayloadSplitter.send(channel, connection, payload, codec);
    }

    public static SyncPayload createSyncPayload(String configId){
        PapyrusBuffer buffer = new PapyrusBuffer();
        PapyrusCore.writeSync(configId, buffer);
        return new SyncPayload(configId, buffer.toByteArray());
    }

    private static void handleSync(SyncPayload payload, CustomPayloadEvent.Context context){
        try{
            PapyrusCore.readSync(payload.configId(), PapyrusBuffer.wrap(payload.data()));
        }catch(Exception e){
            PapyrusCore.LOGGER.error("Failed to read the synced values of config '" + payload.configId() + "' sent by the server!", e);
        }
    }

    private static void handleClientValues(ClientValuesPayload payload, CustomPayloadEvent.Context context){
        ServerPlayer player = context.getSender();
        if(player == null)
            return;
        try{
            PapyrusCore.readClientValues(player.getUUID(), PapyrusBuffer.wrap(payload.data()));
        }catch(Exception e){
            PapyrusCore.LOGGER.error("Failed to read the client values sent by player '" + player.getName().getString() + "'!", e);
        }
    }

    private static void handleRemoteRequest(RemoteRequestPayload payload, CustomPayloadEvent.Context context){
        ServerPlayer player = context.getSender();
        // What was still waiting when the player left
        if(player == null || player.hasDisconnected())
            return;
        try{
            send(context.getConnection(), new RemoteResponsePayload(PapyrusCore.handleRemoteRequest(player.getUUID(), player.getGameProfile().getName(), payload.data())), RemoteResponsePayload.CODEC);
        }catch(Exception e){
            PapyrusCore.LOGGER.error("Failed to answer a config request of player '" + player.getName().getString() + "'!", e);
        }
    }

    private static void handleRemoteResponse(RemoteResponsePayload payload, CustomPayloadEvent.Context context){
        try{
            PapyrusCore.handleRemoteResponse(payload.data());
        }catch(Exception e){
            PapyrusCore.LOGGER.error("Failed to handle the server's answer to a config request!", e);
        }
    }

    private static void handlePart(PartPayload part, CustomPayloadEvent.Context context){
        // Only the payloads which go in this direction
        if(context.isServerSide()){
            if(part.payload().equals(ClientValuesPayload.TYPE.id()))
                PayloadSplitter.receive(part, context, ClientValuesPayload.MAX_BYTES, ClientValuesPayload.CODEC, PapyrusNetwork::handleClientValues);
            else if(part.payload().equals(RemoteRequestPayload.TYPE.id()))
                PayloadSplitter.receive(part, context, RemoteProtocol.MAX_REQUEST_BYTES, RemoteRequestPayload.CODEC, PapyrusNetwork::handleRemoteRequest);
        }else{
            if(part.payload().equals(SyncPayload.TYPE.id()))
                PayloadSplitter.receive(part, context, SyncPayload.MAX_BYTES, SyncPayload.CODEC, PapyrusNetwork::handleSync);
            else if(part.payload().equals(RemoteResponsePayload.TYPE.id()))
                PayloadSplitter.receive(part, context, RemoteProtocol.MAX_RESPONSE_BYTES, RemoteResponsePayload.CODEC, PapyrusNetwork::handleRemoteResponse);
        }
    }

    private static class SyncTask implements ConfigurationTask {

        private final ForgePlatform platform;

        private SyncTask(ForgePlatform platform){
            this.platform = platform;
        }

        @Override
        public void start(ConfigurationTaskContext context){
            Connection connection = context.getConnection();
            // Which channels the client has is only known once the tasks before this one are done
            if(hasChannel(connection)){
                // A change after this point reaches the player when they join, see ForgePlatform#onPlayerLoggedIn
                if(connection.getPacketListener() instanceof ServerCommonPacketListenerImpl impl)
                    this.platform.recordConfigurationSync(impl.getOwner().getId());
                for(String configId : PapyrusCore.getSyncedConfigIds()){
                    try{
                        send(connection, createSyncPayload(configId), SyncPayload.CODEC);
                    }catch(Exception e){
                        PapyrusCore.LOGGER.error("Failed to write the synced values of config '" + configId + "'!", e);
                    }
                }
            }
            context.finish(SYNC_TASK);
        }

        @Override
        public void start(Consumer<Packet<?>> sender){
            throw new IllegalStateException("This should never be called");
        }

        @Override
        public Type type(){
            return SYNC_TASK;
        }
    }
}
