package com.supermartijn642.papyrus.core.file;

import com.supermartijn642.papyrus.api.element.ConfigTable;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.format.ConfigFormat;
import com.supermartijn642.papyrus.core.format.ConfigParseException;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Reads and writes config files safely (D24).
 */
public final class ConfigFileIO {

    private static final DateTimeFormatter BROKEN_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss");

    private ConfigFileIO(){
    }

    /**
     * Reads and parses the file. Returns null when the file doesn't exist. When it can't be parsed, moves it to
     * {@code <name>.broken-<yyyy-MM-dd-HHmmss>}, logs an error naming both files, the line and the reason, and returns
     * null. An existing file that is empty or only whitespace counts as one that can't be parsed. When it can't be read
     * at all, logs an error and returns null without moving it.
     */
    public static ConfigTable read(Path file, ConfigFormat format){
        String text;
        try{
            byte[] bytes = Files.readAllBytes(file);
            text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString();
        }catch(NoSuchFileException e){
            return null;
        }catch(CharacterCodingException e){
            moveBroken(file, "The file is not valid UTF-8");
            return null;
        }catch(IOException e){
            PapyrusCore.LOGGER.error("Failed to read config file '" + file + "'!", e);
            return null;
        }
        if(!text.isEmpty() && text.charAt(0) == 0xFEFF)
            text = text.substring(1);
        if(text.isBlank()){
            // A crash during a save can leave an empty file, which must not load silently as all defaults
            moveBroken(file, "The file is empty");
            return null;
        }

        try{
            return format.read(text);
        }catch(ConfigParseException e){
            moveBroken(file, e.getMessage());
            return null;
        }catch(RuntimeException e){
            moveBroken(file, "Unexpected error: " + e);
            return null;
        }
    }

    private static void moveBroken(Path file, String reason){
        String name = file.getFileName().toString();
        String stamp = LocalDateTime.now().format(BROKEN_FORMAT);
        Path target = file.resolveSibling(name + ".broken-" + stamp);
        for(int i = 2; Files.exists(target); i++)
            target = file.resolveSibling(name + ".broken-" + stamp + "-" + i);
        try{
            Files.move(file, target);
            PapyrusCore.LOGGER.error("Failed to parse config file '" + file + "': " + reason + ". The file was moved to '" + target.getFileName() + "' and a new one will be created!");
        }catch(IOException e){
            PapyrusCore.LOGGER.error("Failed to parse config file '" + file + "': " + reason + ". It could not be moved aside either!", e);
        }
    }

    /**
     * Writes the text to a temporary file next to the target ({@code <name>.tmp}, reused by every save), flushes it to
     * disk, then moves it over the target (atomically where the file system allows). Creates missing parent folders.
     * An existing file keeps its permissions where the file system has them, and a symbolic link stays a link: the file
     * it points to is replaced instead.
     */
    public static void write(Path file, String text) throws IOException{
        file = file.toAbsolutePath();
        if(Files.isSymbolicLink(file)){
            try{
                file = file.toRealPath();
            }catch(IOException e){
                // A dangling link: write the file it points to
                file = file.resolveSibling(Files.readSymbolicLink(file)).normalize();
            }
        }
        Path folder = file.getParent();
        if(folder != null)
            Files.createDirectories(folder);
        Path temp = file.resolveSibling(file.getFileName().toString() + ".tmp");
        try{
            try(FileChannel channel = FileChannel.open(temp, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)){
                ByteBuffer buffer = ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8));
                while(buffer.hasRemaining())
                    channel.write(buffer);
                channel.force(true);
            }
            copyPermissions(file, temp);
            try{
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }catch(IOException e){
                // Not every file system supports atomic moves, and Windows refuses some while another program has the target open
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        }finally{
            Files.deleteIfExists(temp);
        }
    }

    // Copies the POSIX permissions of the existing target to the temporary file; does nothing on other file systems
    private static void copyPermissions(Path target, Path temp){
        try{
            if(Files.exists(target) && target.getFileSystem().supportedFileAttributeViews().contains("posix"))
                Files.setPosixFilePermissions(temp, Files.getPosixFilePermissions(target));
        }catch(IOException | RuntimeException ignore){
        }
    }
}
