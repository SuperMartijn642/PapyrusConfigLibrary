package com.supermartijn642.papyrus.core.file;

import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;
import com.supermartijn642.papyrus.core.format.JsonFormat;
import com.supermartijn642.papyrus.core.format.TomlFormat;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

public class ConfigFileIOTest {

    private static final String E_ACUTE = String.valueOf((char)0xE9);

    @TempDir
    Path folder;

    private List<String> names() throws IOException{
        List<String> names = new ArrayList<>();
        try(Stream<Path> stream = Files.list(this.folder)){
            stream.forEach(path -> names.add(path.getFileName().toString()));
        }
        return names;
    }

    @Test
    public void missingFileReturnsNull(){
        assertNull(ConfigFileIO.read(this.folder.resolve("missing.toml"), TomlFormat.INSTANCE));
    }

    @Test
    public void readsAFile() throws Exception{
        Path file = this.folder.resolve("a.toml");
        Files.writeString(file, "a = 1\n# About b\nb = \"" + E_ACUTE + "\"\n", StandardCharsets.UTF_8);
        ConfigTable table = ConfigFileIO.read(file, TomlFormat.INSTANCE);
        assertEquals(1, table.get("a").asLong());
        assertEquals(E_ACUTE, table.get("b").asString());
        assertEquals("About b", table.getComment("b"));
    }

    @Test
    public void skipsTheByteOrderMark() throws Exception{
        Path file = this.folder.resolve("bom.toml");
        Files.write(file, new byte[]{(byte)0xEF, (byte)0xBB, (byte)0xBF, 'a', ' ', '=', ' ', '1', '\n'});
        ConfigTable table = ConfigFileIO.read(file, TomlFormat.INSTANCE);
        assertNotNull(table);
        assertEquals(1, table.get("a").asLong());
    }

    @Test
    public void readsJsonToo() throws Exception{
        Path file = this.folder.resolve("a.json");
        Files.writeString(file, "{\"a\": {\"value\": 1}}", StandardCharsets.UTF_8);
        assertEquals(1, ConfigFileIO.read(file, JsonFormat.INSTANCE).get("a").asLong());
    }

    @Test
    public void brokenFileIsMovedAside() throws Exception{
        Path file = this.folder.resolve("broken.toml");
        Files.writeString(file, "a = 1\nb = \n", StandardCharsets.UTF_8);
        assertNull(ConfigFileIO.read(file, TomlFormat.INSTANCE));
        assertFalse(Files.exists(file));
        List<String> names = this.names();
        assertEquals(1, names.size(), names.toString());
        assertTrue(names.get(0).matches("broken\\.toml\\.broken-\\d{4}-\\d{2}-\\d{2}-\\d{6}"), names.get(0));
        assertEquals("a = 1\nb = \n", Files.readString(this.folder.resolve(names.get(0)), StandardCharsets.UTF_8));
    }

    @Test
    public void severalBrokenFilesInTheSameSecondKeepApart() throws Exception{
        Path file = this.folder.resolve("broken.toml");
        for(int i = 0; i < 3; i++){
            Files.writeString(file, "x = " + i + "\n=\n", StandardCharsets.UTF_8);
            assertNull(ConfigFileIO.read(file, TomlFormat.INSTANCE));
        }
        assertEquals(3, this.names().size());
    }

    @Test
    public void invalidUtf8IsTreatedAsBroken() throws Exception{
        Path file = this.folder.resolve("bytes.toml");
        Files.write(file, new byte[]{'a', ' ', '=', ' ', '"', (byte)0xFF, (byte)0xFE, '"', '\n'});
        assertNull(ConfigFileIO.read(file, TomlFormat.INSTANCE));
        assertFalse(Files.exists(file));
    }

    @Test
    public void unreadableFileIsLeftAlone() throws Exception{
        Path directory = this.folder.resolve("dir.toml");
        Files.createDirectory(directory);
        assertNull(ConfigFileIO.read(directory, TomlFormat.INSTANCE));
        assertTrue(Files.isDirectory(directory));
    }

    @Test
    public void writeCreatesFoldersAndLeavesNoTempFiles() throws Exception{
        Path file = this.folder.resolve("one").resolve("two").resolve("c.toml");
        ConfigFileIO.write(file, "a = 1\n");
        assertEquals("a = 1\n", Files.readString(file, StandardCharsets.UTF_8));
        List<String> siblings = new ArrayList<>();
        try(Stream<Path> stream = Files.list(file.getParent())){
            stream.forEach(path -> siblings.add(path.getFileName().toString()));
        }
        assertEquals(List.of("c.toml"), siblings);
    }

    @Test
    public void writeReplacesAnExistingFile() throws Exception{
        Path file = this.folder.resolve("c.toml");
        ConfigFileIO.write(file, "a = 1\n");
        ConfigFileIO.write(file, "a = 2\n# " + E_ACUTE + "\n");
        assertEquals("a = 2\n# " + E_ACUTE + "\n", Files.readString(file, StandardCharsets.UTF_8));
        assertEquals(List.of("c.toml"), this.names());
    }

    @Test
    public void emptyFileIsTreatedAsBroken() throws Exception{
        Path file = this.folder.resolve("empty.toml");
        Files.write(file, new byte[0]);
        assertNull(ConfigFileIO.read(file, TomlFormat.INSTANCE));
        assertFalse(Files.exists(file));
        assertEquals(1, this.names().size());
        assertTrue(this.names().get(0).startsWith("empty.toml.broken-"), this.names().get(0));
    }

    @Test
    public void whitespaceOnlyFileIsTreatedAsBroken() throws Exception{
        Path file = this.folder.resolve("blank.json");
        Files.write(file, new byte[]{(byte)0xEF, (byte)0xBB, (byte)0xBF, ' ', '\n', '\t', '\r', '\n'});
        assertNull(ConfigFileIO.read(file, JsonFormat.INSTANCE));
        assertFalse(Files.exists(file));
        assertEquals(1, this.names().size());
    }

    @Test
    public void writeReusesOneTempFileAndLeavesNothingBehind() throws Exception{
        Path file = this.folder.resolve("c.toml");
        // What a crash in the middle of an earlier save leaves behind
        Files.writeString(this.folder.resolve("c.toml.tmp"), "half a fi", StandardCharsets.UTF_8);
        ConfigFileIO.write(file, "a = 1\n");
        assertEquals("a = 1\n", Files.readString(file, StandardCharsets.UTF_8));
        assertEquals(List.of("c.toml"), this.names());
    }

    @Test
    public void writeKeepsTheSymbolicLink() throws Exception{
        Path real = this.folder.resolve("shared.toml");
        Files.writeString(real, "a = 1\n", StandardCharsets.UTF_8);
        Path link = this.folder.resolve("link.toml");
        try{
            Files.createSymbolicLink(link, real);
        }catch(IOException | UnsupportedOperationException | SecurityException e){
            Assumptions.abort("Symbolic links are not available: " + e);
        }
        ConfigFileIO.write(link, "a = 2\n");
        assertTrue(Files.isSymbolicLink(link), "the link is still a link");
        assertEquals("a = 2\n", Files.readString(real, StandardCharsets.UTF_8), "the file it points to was replaced");
        assertEquals("a = 2\n", Files.readString(link, StandardCharsets.UTF_8));
        assertEquals(List.of("link.toml", "shared.toml"), this.names().stream().sorted().toList());
    }

    @Test
    public void writeKeepsThePermissions() throws Exception{
        Path file = this.folder.resolve("perm.toml");
        Files.writeString(file, "a = 1\n", StandardCharsets.UTF_8);
        Set<PosixFilePermission> permissions = PosixFilePermissions.fromString("rw-rw-r--");
        try{
            Files.setPosixFilePermissions(file, permissions);
        }catch(IOException | UnsupportedOperationException e){
            Assumptions.abort("POSIX permissions are not available: " + e);
        }
        ConfigFileIO.write(file, "a = 2\n");
        assertEquals(permissions, Files.getPosixFilePermissions(file));
        assertEquals("a = 2\n", Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    public void writeWorksWithARelativeLookingName() throws Exception{
        Path file = this.folder.resolve("sub").resolve("..").resolve("d.toml");
        Files.createDirectories(this.folder.resolve("sub"));
        ConfigFileIO.write(file, "x = 1\n");
        assertEquals("x = 1\n", Files.readString(this.folder.resolve("d.toml"), StandardCharsets.UTF_8));
    }

    @Test
    public void writtenTextReadsBack() throws Exception{
        Path file = this.folder.resolve("rt.toml");
        ConfigTable table = ConfigTable.section();
        table.put("a", ConfigElement.of("x"));
        table.setComment("a", "About a");
        ConfigFileIO.write(file, TomlFormat.INSTANCE.write(table, "Header"));
        ConfigTable back = ConfigFileIO.read(file, TomlFormat.INSTANCE);
        assertEquals(table, back);
        assertEquals("About a", back.getComment("a"));
    }
}
