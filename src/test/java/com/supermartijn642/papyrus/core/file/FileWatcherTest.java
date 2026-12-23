package com.supermartijn642.papyrus.core.file;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

public class FileWatcherTest {

    private static final long DEBOUNCE = 100;
    private static final long QUIET = 700;

    @TempDir
    Path folder;

    private FileWatcher watcher;
    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicReference<Thread> callbackThread = new AtomicReference<>();

    @BeforeEach
    public void setUp(){
        this.watcher = new FileWatcher(DEBOUNCE);
    }

    @AfterEach
    public void tearDown(){
        this.watcher.close();
    }

    private void watch(Path file){
        this.watcher.watch(file, () -> {
            this.callbackThread.set(Thread.currentThread());
            this.calls.incrementAndGet();
        });
    }

    private static void write(Path file, String text) throws IOException{
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    private boolean await(int count, long millis) throws InterruptedException{
        long end = System.currentTimeMillis() + millis;
        while(System.currentTimeMillis() < end){
            if(this.calls.get() >= count)
                return true;
            Thread.sleep(20);
        }
        return this.calls.get() >= count;
    }

    private static void deleteRecursively(Path path) throws IOException{
        try(Stream<Path> stream = Files.walk(path)){
            for(Path child : stream.sorted(Comparator.reverseOrder()).toList())
                Files.delete(child);
        }
    }

    @Test
    public void changeCallsBackOnTheWatcherThread() throws Exception{
        Path file = this.folder.resolve("a.toml");
        write(file, "a = 1\n");
        this.watch(file);
        write(file, "a = 2\n");
        assertTrue(this.await(1, 5000));
        Thread thread = this.callbackThread.get();
        assertNotEquals(Thread.currentThread(), thread);
        assertTrue(thread.isDaemon());
    }

    @Test
    public void quickSuccessiveWritesCauseOneCallback() throws Exception{
        Path file = this.folder.resolve("a.toml");
        write(file, "a = 1\n");
        this.watch(file);
        for(int i = 2; i < 8; i++){
            write(file, "a = " + i + "\n");
            Thread.sleep(10);
        }
        assertTrue(this.await(1, 5000));
        Thread.sleep(QUIET);
        assertEquals(1, this.calls.get());
    }

    @Test
    public void creationAndDeletionAreReported() throws Exception{
        Path file = this.folder.resolve("a.toml");
        this.watch(file);
        write(file, "a = 1\n");
        assertTrue(this.await(1, 5000));
        Files.delete(file);
        assertTrue(this.await(2, 5000));
    }

    @Test
    public void ownWritesAreIgnored() throws Exception{
        Path file = this.folder.resolve("a.toml");
        write(file, "a = 1\n");
        this.watch(file);
        this.watcher.setKnownContent(file, "a = 2\n");
        ConfigFileIO.write(file, "a = 2\n");
        Thread.sleep(QUIET);
        assertEquals(0, this.calls.get());

        // A real change still arrives
        write(file, "a = 3\n");
        assertTrue(this.await(1, 5000));
    }

    @Test
    public void rewritingTheSameContentIsIgnored() throws Exception{
        Path file = this.folder.resolve("a.toml");
        write(file, "a = 1\n");
        this.watch(file);
        this.watcher.setKnownContent(file, "a = 1\n");
        write(file, "a = 1\n");
        Thread.sleep(QUIET);
        assertEquals(0, this.calls.get());
    }

    @Test
    public void callbackIsNotRepeatedForTheSameContent() throws Exception{
        Path file = this.folder.resolve("a.toml");
        write(file, "a = 1\n");
        this.watch(file);
        write(file, "a = 2\n");
        assertTrue(this.await(1, 5000));
        // Touching the file again without changing it leaves the content the callback saw
        write(file, "a = 2\n");
        Thread.sleep(QUIET);
        assertEquals(1, this.calls.get());
    }

    @Test
    public void disabledWatcherStaysQuietButKeepsWatching() throws Exception{
        Path file = this.folder.resolve("a.toml");
        write(file, "a = 1\n");
        this.watch(file);
        this.watcher.setEnabled(false);
        write(file, "a = 2\n");
        Thread.sleep(QUIET);
        assertEquals(0, this.calls.get());

        this.watcher.setEnabled(true);
        write(file, "a = 3\n");
        assertTrue(this.await(1, 5000));
    }

    @Test
    public void unwatchedFilesAreNotReported() throws Exception{
        Path file = this.folder.resolve("a.toml");
        Path other = this.folder.resolve("b.toml");
        write(file, "a = 1\n");
        this.watch(file);
        this.watch(other);
        this.watcher.unwatch(file);
        write(file, "a = 2\n");
        Thread.sleep(QUIET);
        assertEquals(0, this.calls.get());
        write(other, "b = 1\n");
        assertTrue(this.await(1, 5000));
    }

    @Test
    public void otherFilesInTheFolderAreIgnored() throws Exception{
        Path file = this.folder.resolve("a.toml");
        write(file, "a = 1\n");
        this.watch(file);
        write(this.folder.resolve("unrelated.txt"), "x");
        Thread.sleep(QUIET);
        assertEquals(0, this.calls.get());
    }

    @Test
    public void severalFilesInSeveralFoldersShareOneThread() throws Exception{
        Path first = this.folder.resolve("one").resolve("a.toml");
        Path second = this.folder.resolve("two").resolve("b.toml");
        Files.createDirectories(first.getParent());
        Files.createDirectories(second.getParent());
        AtomicInteger firstCalls = new AtomicInteger();
        AtomicInteger secondCalls = new AtomicInteger();
        AtomicReference<Thread> firstThread = new AtomicReference<>();
        AtomicReference<Thread> secondThread = new AtomicReference<>();
        this.watcher.watch(first, () -> {
            firstThread.set(Thread.currentThread());
            firstCalls.incrementAndGet();
        });
        this.watcher.watch(second, () -> {
            secondThread.set(Thread.currentThread());
            secondCalls.incrementAndGet();
        });
        write(first, "1");
        write(second, "2");
        long end = System.currentTimeMillis() + 5000;
        while((firstCalls.get() == 0 || secondCalls.get() == 0) && System.currentTimeMillis() < end)
            Thread.sleep(20);
        assertEquals(1, firstCalls.get());
        assertEquals(1, secondCalls.get());
        assertSame(firstThread.get(), secondThread.get());
    }

    @Test
    public void folderThatAppearsLater() throws Exception{
        Path file = this.folder.resolve("later").resolve("a.toml");
        this.watch(file);
        Files.createDirectories(file.getParent());
        write(file, "a = 1\n");
        assertTrue(this.await(1, 6000));
    }

    @Test
    public void survivesADeletedAndRecreatedFolder() throws Exception{
        Path directory = this.folder.resolve("config");
        Path file = directory.resolve("a.toml");
        Files.createDirectories(directory);
        write(file, "a = 1\n");
        this.watch(file);
        this.watcher.setKnownContent(file, "a = 1\n");

        deleteRecursively(directory);
        assertTrue(this.await(1, 6000));

        Files.createDirectories(directory);
        write(file, "a = 5\n");
        assertTrue(this.await(2, 8000));
        assertTrue(this.watcherStillReports(file));
    }

    private boolean watcherStillReports(Path file) throws Exception{
        int before = this.calls.get();
        write(file, "a = 6\n");
        return this.await(before + 1, 5000);
    }

    @Test
    public void aThrowingCallbackDoesNotKillTheThread() throws Exception{
        Path file = this.folder.resolve("a.toml");
        write(file, "a = 1\n");
        AtomicInteger count = new AtomicInteger();
        this.watcher.watch(file, () -> {
            count.incrementAndGet();
            throw new IllegalStateException("Expected failure in a test");
        });
        write(file, "a = 2\n");
        long end = System.currentTimeMillis() + 5000;
        while(count.get() < 1 && System.currentTimeMillis() < end)
            Thread.sleep(20);
        assertEquals(1, count.get());
        write(file, "a = 3\n");
        end = System.currentTimeMillis() + 5000;
        while(count.get() < 2 && System.currentTimeMillis() < end)
            Thread.sleep(20);
        assertEquals(2, count.get());
    }

    @Test
    public void closeStopsEverything() throws Exception{
        Path file = this.folder.resolve("a.toml");
        write(file, "a = 1\n");
        this.watch(file);
        this.watcher.close();
        write(file, "a = 2\n");
        Thread.sleep(QUIET);
        assertEquals(0, this.calls.get());
        // Closing twice and using it afterwards is harmless
        this.watcher.close();
        this.watch(file);
        this.watcher.unwatch(file);
        this.watcher.setKnownContent(file, "x");
        this.watcher.setEnabled(true);
    }

    @Test
    public void closeBeforeAnythingWasWatched(){
        this.watcher.close();
    }
}
