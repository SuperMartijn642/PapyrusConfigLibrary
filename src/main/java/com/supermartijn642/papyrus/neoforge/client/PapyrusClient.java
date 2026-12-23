package com.supermartijn642.papyrus.neoforge.client;

import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.neoforge.ClientValuesPayload;
import com.supermartijn642.papyrus.neoforge.RemoteRequestPayload;
import com.supermartijn642.papyrus.neoforge.client.screen.ScreenHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.RegistryAccess;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Everything that touches client classes. A dedicated server never loads this class.
 */
public class PapyrusClient {

    public static void registerEventListeners(IEventBus modEventBus){
        NeoForge.EVENT_BUS.addListener(PapyrusClient::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(PapyrusClient::onLoggingOut);
        ScreenHooks.register(modEventBus);
    }

    private static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event){
        PapyrusCore.onClientJoined();
        sendClientValues();
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event){
        PapyrusCore.onClientLeft();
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
            ClientPacketListener listener = Minecraft.getInstance().getConnection();
            if(listener == null || !listener.hasChannel(ClientValuesPayload.TYPE) || !PapyrusCore.hasClientValues())
                return;
            PapyrusBuffer buffer = new PapyrusBuffer();
            PapyrusCore.writeClientValues(buffer);
            ClientPacketDistributor.sendToServer(new ClientValuesPayload(buffer.toByteArray()));
        });
    }

    /**
     * @return false when the server doesn't have remote editing
     */
    public static boolean sendRemoteRequest(byte[] data){
        ClientPacketListener listener = Minecraft.getInstance().getConnection();
        if(listener == null || !listener.hasChannel(RemoteRequestPayload.TYPE))
            return false;
        ClientPacketDistributor.sendToServer(new RemoteRequestPayload(data));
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
                Minecraft.getInstance().levelExtractor.allChanged();
        });
    }

    public static RegistryAccess getRegistryAccess(){
        Minecraft minecraft = Minecraft.getInstance();
        ClientPacketListener listener = minecraft == null ? null : minecraft.getConnection();
        return listener == null ? null : listener.registryAccess();
    }
}
