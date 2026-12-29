package com.supermartijn642.papyrus.core.screen;

import com.supermartijn642.papyrus.core.screen.page.ConfigScreenPage;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Loads the classes of the config screens in the background once the game shows its first screen. Loading them takes most of
 * the time the first config screen needs to open.
 */
public final class ScreenWarmUp {

    /**
     * Only classes from here are loaded, everything else is either needed before any screen opens or not part of them.
     */
    private static final List<String> PACKAGES = List.of(
        "com/supermartijn642/papyrus/core/screen/",
        "com/supermartijn642/papyrus/api/screen/",
        "com/supermartijn642/papyrus/client/"
    );

    private static final AtomicBoolean STARTED = new AtomicBoolean();

    private ScreenWarmUp(){
    }

    /**
     * Only the first call does something.
     *
     * @param screenClass the game's screen that shows the config screens
     */
    public static void start(Class<?> screenClass){
        if(STARTED.getAndSet(true))
            return;
        Thread thread = new Thread(() -> load(List.of(screenClass, ConfigScreenPage.class)), "Papyrus screen loader");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    /**
     * Loads the classes of the config screens the given classes use, the ones those use, and so on. The classes are not
     * initialized, that is left to the thread which uses them.
     *
     * @return the internal names of the loaded classes
     */
    static Set<String> load(List<Class<?>> start){
        ClassLoader loader = ScreenWarmUp.class.getClassLoader();
        Set<String> found = new HashSet<>();
        Set<String> loaded = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        for(Class<?> type : start){
            String name = type.getName().replace('.', '/');
            if(found.add(name))
                queue.add(name);
        }
        while(!queue.isEmpty()){
            String name = queue.poll();
            try{
                Class.forName(name.replace('/', '.'), false, loader);
                loaded.add(name);
                try(InputStream stream = loader.getResourceAsStream(name + ".class")){
                    if(stream == null)
                        continue;
                    for(String used : readUsedClasses(new DataInputStream(new BufferedInputStream(stream)))){
                        if(PACKAGES.stream().anyMatch(used::startsWith) && found.add(used))
                            queue.add(used);
                    }
                }
            }catch(ClassNotFoundException | LinkageError | RuntimeException | IOException ignored){
                // This only saves time later: whatever really needs the class reports what is wrong with it
            }
        }
        return loaded;
    }

    /**
     * The internal names of the classes in a class file's constant pool.
     */
    private static List<String> readUsedClasses(DataInputStream data) throws IOException{
        data.skipNBytes(8); // Magic number and version
        int size = data.readUnsignedShort();
        String[] texts = new String[size];
        List<Integer> classes = new ArrayList<>();
        for(int i = 1; i < size; i++){
            int tag = data.readUnsignedByte();
            switch(tag){
                case 1 -> texts[i] = data.readUTF();
                case 7 -> classes.add(data.readUnsignedShort());
                case 8, 16, 19, 20 -> data.skipNBytes(2);
                case 15 -> data.skipNBytes(3);
                case 3, 4, 9, 10, 11, 12, 17, 18 -> data.skipNBytes(4);
                case 5, 6 -> {
                    data.skipNBytes(8);
                    i++; // Longs and doubles take two places
                }
                default -> throw new IOException("Unknown constant " + tag);
            }
        }
        List<String> names = new ArrayList<>();
        for(int index : classes)
            names.add(texts[index]);
        return names;
    }
}
