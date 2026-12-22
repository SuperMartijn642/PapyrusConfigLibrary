package com.supermartijn642.papyrus.core.file;

import com.supermartijn642.papyrus.core.PapyrusCore;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Watches config files for changes on one background thread. Several events for the same file in quick succession
 * (editors write in steps) cause one callback. Changes that leave the file with the content Papyrus last wrote or read
 * cause none, so Papyrus's own writes don't come back as changes. Call {@link #setKnownContent} before or right after
 * writing a file, well within the debounce time.
 */
public final class FileWatcher {

    private static final long DEFAULT_DEBOUNCE_MILLIS = 300;
    private static final long TICK_MILLIS = 50;
    private static final long RETRY_MILLIS = 1000;
    private static final int MAX_READ_RETRIES = 5;
    private static final long NONE = Long.MAX_VALUE;

    private final long debounceMillis;
    private final Map<Path,Entry> entries = new ConcurrentHashMap<>();
    private final Map<Path,WatchKey> folderKeys = new HashMap<>();
    private final Map<WatchKey,Path> keyFolders = new HashMap<>();
    private final Object lock = new Object();
    private volatile boolean enabled = true;
    private volatile boolean closed = false;
    private WatchService service;
    private Thread thread;

    public FileWatcher(){
        this(DEFAULT_DEBOUNCE_MILLIS);
    }

    FileWatcher(long debounceMillis){
        this.debounceMillis = debounceMillis;
    }

    /**
     * Calls the callback on the watcher thread when the file changes, is created or is deleted. Watching a file whose
     * folder doesn't exist yet starts once the folder appears or the file is watched again.
     */
    public void watch(Path file, Runnable onChange){
        Path path = file.toAbsolutePath().normalize();
        synchronized(this.lock){
            if(this.closed)
                return;
            Entry entry = this.entries.computeIfAbsent(path, Entry::new);
            entry.callback = onChange;
            try{
                if(this.service == null){
                    this.service = path.getFileSystem().newWatchService();
                    this.thread = new Thread(() -> this.run(this.service), "Papyrus file watcher");
                    this.thread.setDaemon(true);
                    this.thread.start();
                }
            }catch(IOException | RuntimeException e){
                PapyrusCore.LOGGER.error("Failed to start the file watcher for '" + path + "'!", e);
                return;
            }
            Path folder = path.getParent();
            if(folder != null)
                this.register(folder);
        }
    }

    public void unwatch(Path file){
        Path path = file.toAbsolutePath().normalize();
        synchronized(this.lock){
            Entry entry = this.entries.remove(path);
            if(entry == null)
                return;
            Path folder = path.getParent();
            if(folder == null)
                return;
            for(Entry other : this.entries.values()){
                if(other.callback != null && folder.equals(other.file.getParent()))
                    return;
            }
            WatchKey key = this.folderKeys.remove(folder);
            if(key != null){
                this.keyFolders.remove(key);
                key.cancel();
            }
        }
    }

    /**
     * Records the file's content as known (after Papyrus wrote or read it), so an event that leaves this content is
     * ignored. Null means the file doesn't exist.
     */
    public void setKnownContent(Path file, String content){
        Entry entry = this.entries.computeIfAbsent(file.toAbsolutePath().normalize(), Entry::new);
        synchronized(entry){
            entry.hasKnown = true;
            entry.known = content;
        }
    }

    /**
     * Turns the callbacks on or off; Papyrus's own config has the switch. Changes made while it is off are not reported
     * later.
     */
    public void setEnabled(boolean enabled){
        this.enabled = enabled;
        if(!enabled){
            for(Entry entry : this.entries.values())
                entry.dueAt = NONE;
        }
    }

    /**
     * Stops the thread.
     */
    public void close(){
        Thread thread;
        synchronized(this.lock){
            if(this.closed)
                return;
            this.closed = true;
            thread = this.thread;
            try{
                if(this.service != null)
                    this.service.close();
            }catch(IOException e){
                PapyrusCore.LOGGER.warn("Failed to close the file watcher!", e);
            }
            this.folderKeys.clear();
            this.keyFolders.clear();
            this.entries.clear();
        }
        if(thread != null && thread != Thread.currentThread()){
            thread.interrupt();
            try{
                thread.join(2000);
            }catch(InterruptedException e){
                Thread.currentThread().interrupt();
            }
        }
    }

    // Registers a folder, returns whether it is watched now. Call while holding the lock
    private boolean register(Path folder){
        if(this.folderKeys.containsKey(folder))
            return true;
        if(!Files.isDirectory(folder))
            return false;
        try{
            WatchKey key = folder.register(this.service, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE, StandardWatchEventKinds.ENTRY_MODIFY);
            this.folderKeys.put(folder, key);
            this.keyFolders.put(key, folder);
            return true;
        }catch(IOException | RuntimeException e){
            PapyrusCore.LOGGER.debug("Failed to watch folder '" + folder + "'!", e);
            return false;
        }
    }

    private void run(WatchService service){
        long lastRetry = 0;
        while(!this.closed){
            try{
                WatchKey key = service.poll(TICK_MILLIS, TimeUnit.MILLISECONDS);
                if(key != null)
                    this.handleKey(key);
                long now = nowMillis();
                if(now - lastRetry >= RETRY_MILLIS){
                    lastRetry = now;
                    this.retryRegistrations();
                }
                this.dispatchDue(now);
            }catch(ClosedWatchServiceException e){
                return;
            }catch(InterruptedException e){
                // The loop checks whether the watcher was closed
            }catch(Throwable e){
                PapyrusCore.LOGGER.error("The file watcher ran into an unexpected error!", e);
                try{
                    Thread.sleep(TICK_MILLIS);
                }catch(InterruptedException ignore){
                }
            }
        }
    }

    private static long nowMillis(){
        return System.nanoTime() / 1_000_000;
    }

    private void handleKey(WatchKey key){
        Path folder;
        synchronized(this.lock){
            folder = this.keyFolders.get(key);
        }
        if(folder == null){
            key.cancel();
            return;
        }
        for(WatchEvent<?> event : key.pollEvents()){
            if(!this.enabled)
                continue;
            if(event.kind() == StandardWatchEventKinds.OVERFLOW){
                this.markFolder(folder);
                continue;
            }
            Entry entry = this.entries.get(folder.resolve((Path)event.context()));
            if(entry != null && entry.callback != null)
                entry.dueAt = nowMillis() + this.debounceMillis;
        }
        if(!key.reset()){
            // The folder was deleted
            synchronized(this.lock){
                this.keyFolders.remove(key);
                this.folderKeys.remove(folder);
            }
            this.markFolder(folder);
        }
    }

    private void markFolder(Path folder){
        if(!this.enabled)
            return;
        for(Entry entry : this.entries.values()){
            if(entry.callback != null && folder.equals(entry.file.getParent()))
                entry.dueAt = nowMillis() + this.debounceMillis;
        }
    }

    private void retryRegistrations(){
        List<Path> folders = new ArrayList<>();
        for(Entry entry : this.entries.values()){
            Path folder = entry.file.getParent();
            if(entry.callback != null && folder != null && !folders.contains(folder))
                folders.add(folder);
        }
        for(Path folder : folders){
            boolean added;
            synchronized(this.lock){
                if(this.closed)
                    return;
                if(this.folderKeys.containsKey(folder))
                    continue;
                added = this.register(folder);
            }
            // Files may have appeared before the folder was watched
            if(added)
                this.markFolder(folder);
        }
    }

    private void dispatchDue(long now){
        for(Entry entry : this.entries.values()){
            if(entry.dueAt > now)
                continue;
            entry.dueAt = NONE;
            Runnable callback = entry.callback;
            if(callback == null || !this.enabled)
                continue;

            String content;
            try{
                content = readContent(entry.file);
            }catch(IOException e){
                if(entry.retries++ < MAX_READ_RETRIES)
                    entry.dueAt = now + this.debounceMillis;
                else{
                    entry.retries = 0;
                    PapyrusCore.LOGGER.warn("Failed to read changed config file '" + entry.file + "'!", e);
                }
                continue;
            }
            entry.retries = 0;
            synchronized(entry){
                if(entry.hasKnown && Objects.equals(entry.known, content))
                    continue;
                entry.hasKnown = true;
                entry.known = content;
            }

            try{
                callback.run();
            }catch(Throwable e){
                PapyrusCore.LOGGER.error("The change callback of config file '" + entry.file + "' threw an error!", e);
            }
        }
    }

    private static String readContent(Path file) throws IOException{
        try{
            String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            return !text.isEmpty() && text.charAt(0) == 0xFEFF ? text.substring(1) : text;
        }catch(NoSuchFileException e){
            return null;
        }
    }

    private static final class Entry {

        private final Path file;
        private volatile Runnable callback;
        private volatile long dueAt = NONE;
        private boolean hasKnown;
        private String known;
        private int retries;

        private Entry(Path file){
            this.file = file;
        }
    }
}
