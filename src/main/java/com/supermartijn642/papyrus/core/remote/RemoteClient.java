package com.supermartijn642.papyrus.core.remote;

import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.PapyrusPlatform;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Edit;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Request;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Response;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Status;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * The client's side of remote editing: sends requests and matches the server's answers to them. Every request completes,
 * at the latest when the time is up or the client leaves the server. Runs on the client thread.
 */
public final class RemoteClient {

    private static final int TIMEOUT_SECONDS = 15;

    private static final Map<Integer,CompletableFuture<Response>> REQUESTS = new HashMap<>();
    private static int lastId;

    private RemoteClient(){
    }

    /**
     * Asks the server for the mod's values. Null when the server doesn't have remote editing.
     */
    public static CompletableFuture<Response> fetch(String modid){
        return send(modid, null);
    }

    /**
     * Asks the server to save the edits. Null when the server doesn't have remote editing.
     */
    public static CompletableFuture<Response> save(String modid, List<Edit> edits){
        return send(modid, edits);
    }

    private static CompletableFuture<Response> send(String modid, List<Edit> edits){
        PapyrusPlatform platform = PapyrusCore.getPlatform();
        int id = ++lastId;
        byte[] data = RemoteProtocol.writeRequest(new Request(id, modid, edits));
        // The server wouldn't read these
        if(data.length > RemoteProtocol.MAX_REQUEST_BYTES || edits != null && edits.size() > RemoteProtocol.MAX_EDITS)
            return CompletableFuture.completedFuture(Response.of(id, Status.ERROR));
        // Before sending, as the answer can come at once
        CompletableFuture<Response> future = new CompletableFuture<>();
        REQUESTS.put(id, future);
        if(!platform.sendRemoteRequest(data)){
            REQUESTS.remove(id);
            return null;
        }
        if(!future.isDone())
            CompletableFuture.delayedExecutor(TIMEOUT_SECONDS, TimeUnit.SECONDS).execute(() -> platform.executeOnMainThread(false, () -> complete(Response.of(id, Status.TIMED_OUT))));
        return future;
    }

    /**
     * Takes an answer of the server. Answers to nothing, such as ones that came too late, are ignored.
     */
    public static void handleResponse(byte[] data){
        Response response;
        try{
            response = RemoteProtocol.readResponse(data);
        }catch(RuntimeException e){
            // The request ends when its time is up
            PapyrusCore.LOGGER.error("Could not read the server's answer to a config request!", e);
            return;
        }
        complete(response);
    }

    private static void complete(Response response){
        CompletableFuture<Response> future = REQUESTS.remove(response.id());
        if(future != null)
            future.complete(response);
    }

    /**
     * Ends the open requests, when the client left the server.
     */
    public static void onClientLeft(){
        for(int id : new ArrayList<>(REQUESTS.keySet()))
            complete(Response.of(id, Status.DISCONNECTED));
    }
}
