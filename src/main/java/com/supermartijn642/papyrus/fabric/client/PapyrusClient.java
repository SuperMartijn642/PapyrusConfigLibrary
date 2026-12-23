package com.supermartijn642.papyrus.fabric.client;

import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.fabric.ClientValuesPayload;
import com.supermartijn642.papyrus.fabric.FabricPlatform;
import com.supermartijn642.papyrus.fabric.PapyrusNetwork;
import com.supermartijn642.papyrus.fabric.PartPayload;
import com.supermartijn642.papyrus.fabric.PayloadSplitter;
import com.supermartijn642.papyrus.fabric.RemoteRequestPayload;
import com.supermartijn642.papyrus.fabric.RemoteResponsePayload;
import com.supermartijn642.papyrus.fabric.SyncPayload;
import com.supermartijn642.papyrus.fabric.client.screen.ScreenHooks;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;

/**
 * Everything that touches client classes. A dedicated server never loads this class.
 */
public class PapyrusClient implements ClientModInitializer {

    /**
     * Event phase for what should run after the other mods' listeners.
     */
    public static final ResourceLocation LATE_PHASE = ResourceLocation.fromNamespaceAndPath(Papyrus.MODID, "late");

    @Override
    public void onInitializeClient(){
        if(!(PapyrusCore.getPlatform() instanceof FabricPlatform platform))
            throw new IllegalStateException("The platform of Papyrus isn't the Fabric platform!");
        ClientLifecycleEvents.CLIENT_STARTED.addPhaseOrdering(Event.DEFAULT_PHASE, LATE_PHASE);
        ClientLifecycleEvents.CLIENT_STARTED.register(LATE_PHASE, minecraft -> onClientStarted(platform));
        // Unlike the play receivers, these are called on the network thread
        ClientConfigurationNetworking.registerGlobalReceiver(SyncPayload.TYPE,
            (payload, context) -> context.client().execute(() -> PapyrusNetwork.handleSync(payload)));
        ClientConfigurationNetworking.registerGlobalReceiver(PartPayload.TYPE,
            (part, context) -> context.client().execute(() -> PapyrusNetwork.handleClientboundPart(part)));
        ClientPlayNetworking.registerGlobalReceiver(PartPayload.TYPE, (part, context) -> PapyrusNetwork.handleClientboundPart(part));
        ClientPlayNetworking.registerGlobalReceiver(SyncPayload.TYPE, (payload, context) -> PapyrusNetwork.handleSync(payload));
        ClientPlayNetworking.registerGlobalReceiver(RemoteResponsePayload.TYPE, (payload, context) -> PapyrusNetwork.handleRemoteResponse(payload));
        ClientPlayConnectionEvents.JOIN.register((listener, sender, minecraft) -> onLoggingIn());
        // A connection can end while still configuring, and either end can be reported on the network thread
        ClientPlayConnectionEvents.DISCONNECT.register((listener, minecraft) -> minecraft.execute(PapyrusCore::onClientLeft));
        ClientConfigurationConnectionEvents.DISCONNECT.register((listener, minecraft) -> minecraft.execute(PapyrusCore::onClientLeft));
        ScreenHooks.register();
    }

    private static void onClientStarted(FabricPlatform platform){
        // The game runs once every mod's entrypoints are done
        PapyrusCore.closeRegistration();
        platform.markLoadComplete();
    }

    private static void onLoggingIn(){
        PapyrusCore.onClientJoined();
        sendClientValues();
    }

    public static void execute(Runnable task){
        Minecraft minecraft = Minecraft.getInstance();
        if(minecraft == null)
            task.run();
        else
            minecraft.execute(task);
    }

    /**
     * Like {@link #execute}, but at once on the client thread, also when called from another task.
     */
    public static void executeNow(Runnable task){
        Minecraft minecraft = Minecraft.getInstance();
        if(minecraft != null && minecraft.isSameThread())
            task.run();
        else
            execute(task);
    }

    public static void sendClientValues(){
        execute(() -> {
            if(!ClientPlayNetworking.canSend(ClientValuesPayload.TYPE) || !PapyrusCore.hasClientValues())
                return;
            PapyrusBuffer buffer = new PapyrusBuffer();
            PapyrusCore.writeClientValues(buffer);
            PayloadSplitter.send(ClientPlayNetworking::send, PayloadSplitter.SERVERBOUND_PART_BYTES,
                new ClientValuesPayload(buffer.toByteArray()), ClientValuesPayload.CODEC);
        });
    }

    /**
     * @return false when the server doesn't have remote editing
     */
    public static boolean sendRemoteRequest(byte[] data){
        if(!ClientPlayNetworking.canSend(RemoteRequestPayload.TYPE))
            return false;
        PayloadSplitter.send(ClientPlayNetworking::send, PayloadSplitter.SERVERBOUND_PART_BYTES, new RemoteRequestPayload(data), RemoteRequestPayload.CODEC);
        return true;
    }

    public static void reloadResources(){
        execute(() -> Minecraft.getInstance().reloadResourcePacks().exceptionally(e -> {
            PapyrusCore.LOGGER.error("Failed to reload the resources after a config change!", e);
            return null;
        }));
    }

    public static void reloadChunks(){
        execute(() -> {
            if(Minecraft.getInstance().level != null)
                Minecraft.getInstance().levelRenderer.allChanged();
        });
    }

    public static RegistryAccess getRegistryAccess(){
        Minecraft minecraft = Minecraft.getInstance();
        ClientPacketListener listener = minecraft == null ? null : minecraft.getConnection();
        return listener == null ? null : listener.registryAccess();
    }
}
