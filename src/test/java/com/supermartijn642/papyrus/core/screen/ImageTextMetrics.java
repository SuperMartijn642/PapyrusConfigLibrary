package com.supermartijn642.papyrus.core.screen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import net.minecraft.SharedConstants;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Text sizes from the game's own font texture and texts from Papyrus's English translations.
 */
public class ImageTextMetrics implements TextMetrics {

    private final BufferedImage font;
    private final JsonObject translations;

    public ImageTextMetrics() throws IOException{
        try(InputStream stream = open("assets/minecraft/textures/font/ascii.png")){
            this.font = ImageIO.read(stream);
        }
        try(InputStream stream = open("assets/papyrus/lang/en_us.json")){
            this.translations = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    /**
     * Opens a file of the game or the mod. The game's assets are in a jar of their own, which only some class loaders see.
     */
    static InputStream open(String path) throws IOException{
        ClassLoader[] loaders = {
            ImageTextMetrics.class.getClassLoader(), SharedConstants.class.getClassLoader(), Thread.currentThread().getContextClassLoader(),
            ClassLoader.getSystemClassLoader()
        };
        for(ClassLoader loader : loaders){
            InputStream stream = loader == null ? null : loader.getResourceAsStream(path);
            if(stream != null)
                return stream;
        }
        throw new IOException("Could not find '" + path + "' on the test classpath '" + System.getProperty("java.class.path") + "'!");
    }

    /**
     * Whether the pixel of the character's 8 by 8 glyph is set. Characters outside ASCII show as a question mark.
     */
    public boolean isSet(char character, int column, int row){
        int index = character < 128 ? character : '?';
        return this.font.getRGB(index % 16 * 8 + column, index / 16 * 8 + row) >>> 24 != 0;
    }

    public int width(char character){
        if(character == ' ')
            return 4;
        for(int column = 7; column >= 0; column--){
            for(int row = 0; row < 8; row++){
                if(this.isSet(character, column, row))
                    return column + 2;
            }
        }
        return 1;
    }

    @Override
    public int width(String text){
        int width = 0;
        for(int i = 0; i < text.length(); i++)
            width += this.width(text.charAt(i));
        return width;
    }

    @Override
    public int width(Message message){
        return this.width(this.translate(message));
    }

    @Override
    public int lineHeight(){
        return 9;
    }

    public boolean hasTranslation(String key){
        return this.translations.has(key);
    }

    @Override
    public String translate(Message message){
        Object[] arguments = message.getArguments();
        for(int i = 0; i < arguments.length; i++){
            if(arguments[i] instanceof Message argument)
                arguments[i] = this.translate(argument);
        }
        String key = message.getTranslationKey();
        String text = key != null && this.hasTranslation(key) ? this.translations.get(key).getAsString() : message.getFallback();
        return arguments.length == 0 ? text : String.format(text, arguments);
    }

    @Override
    public List<String> wrap(String text, int width){
        List<String> lines = new ArrayList<>();
        for(String paragraph : text.split("\n", -1)){
            String line = "";
            for(String word : paragraph.split(" ")){
                String longer = line.isEmpty() ? word : line + " " + word;
                if(!line.isEmpty() && this.width(longer) > width){
                    lines.add(line);
                    line = word;
                }else
                    line = longer;
                // Like the game, a word that doesn't fit on a line of its own breaks anywhere
                while(this.width(line) > width && line.length() > 1){
                    int end = line.length() - 1;
                    while(end > 1 && this.width(line.substring(0, end)) > width)
                        end--;
                    lines.add(line.substring(0, end));
                    line = line.substring(end);
                }
            }
            lines.add(line);
        }
        return lines;
    }

    @Override
    public String shorten(String text, int width){
        if(this.width(text) <= width)
            return text;
        String shorter = text;
        while(!shorter.isEmpty() && this.width(shorter + "...") > width)
            shorter = shorter.substring(0, shorter.length() - 1);
        return shorter.stripTrailing() + "...";
    }
}
