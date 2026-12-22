package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ValueLayer;

import java.io.IOException;
import java.nio.file.Path;

/**
 * A file that values are saved to: a mod's config file, or the open world's file with the overrides of it.
 *
 * @param layer {@link ValueLayer#CONFIG_FILE} or {@link ValueLayer#WORLD_FILE}
 */
public record FileLayer(ConfigFile file, ValueLayer layer) {

    public static FileLayer of(ScreenEdit<?> edit){
        return new FileLayer(edit.value().getConfig().getFile(), edit.layer());
    }

    public static FileLayer global(ConfigFile file){
        return new FileLayer(file, ValueLayer.CONFIG_FILE);
    }

    public static FileLayer world(ConfigFile file){
        return new FileLayer(file, ValueLayer.WORLD_FILE);
    }

    public boolean isWorld(){
        return this.layer == ValueLayer.WORLD_FILE;
    }

    /**
     * Null for a world's file when no world is open.
     */
    public Path getPath(){
        return this.isWorld() ? this.file.getWorldFile() : this.file.getPath();
    }

    /**
     * The file as shown to the player: its path in the config folder or in the world's folder.
     */
    public String getName(){
        return this.isWorld() ? this.file.getWorldFileName() : this.file.getRelativePath();
    }

    void writeChecked() throws IOException{
        if(this.isWorld())
            this.file.writeWorldChecked();
        else
            this.file.writeChecked();
    }
}
