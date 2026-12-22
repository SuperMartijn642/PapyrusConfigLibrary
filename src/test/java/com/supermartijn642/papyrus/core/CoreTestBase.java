package com.supermartijn642.papyrus.core;

import com.supermartijn642.papyrus.api.element.ConfigTable;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.file.ConfigFileIO;
import com.supermartijn642.papyrus.core.format.TomlFormat;
import com.supermartijn642.papyrus.core.remote.RemoteClient;
import com.supermartijn642.papyrus.core.remote.RemoteEditing;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Sets up a fresh config manager with a {@link FakePlatform} in a temporary game folder for each test.
 */
public abstract class CoreTestBase {

    @TempDir
    protected Path gameDirectory;
    protected FakePlatform platform;

    @BeforeEach
    public void setUpCore(){
        this.resetCore();
        this.platform = new FakePlatform(this.gameDirectory);
        PapyrusCore.setPlatform(this.platform);
    }

    @AfterEach
    public void tearDownCore(){
        this.resetCore();
        PapyrusCore.setPlatform(null);
    }

    private void resetCore(){
        ConfigManager.reset();
        RemoteEditing.reset();
        RemoteClient.onClientLeft();
    }

    protected Path configFile(String relativePath){
        return this.platform.getConfigDirectory().resolve(relativePath);
    }

    protected void writeFile(Path path, String text) throws IOException{
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
    }

    protected void writeConfig(String relativePath, String text) throws IOException{
        this.writeFile(this.configFile(relativePath), text);
    }

    protected String readConfig(String relativePath) throws IOException{
        return Files.readString(this.configFile(relativePath), StandardCharsets.UTF_8);
    }

    protected ConfigTable readToml(String relativePath){
        return ConfigFileIO.read(this.configFile(relativePath), TomlFormat.INSTANCE);
    }
}
