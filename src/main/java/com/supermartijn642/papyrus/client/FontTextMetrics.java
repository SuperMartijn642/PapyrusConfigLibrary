package com.supermartijn642.papyrus.client;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.core.Messages;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;

/**
 * Text metrics from the game's font and language.
 */
public final class FontTextMetrics implements TextMetrics {

    private static final String ELLIPSIS = "...";

    private final Font font;

    public FontTextMetrics(Font font){
        this.font = font;
    }

    public Font getFont(){
        return this.font;
    }

    @Override
    public int width(String text){
        return this.font.width(text);
    }

    @Override
    public int width(Message message){
        return this.font.width(Messages.toComponent(message));
    }

    @Override
    public int lineHeight(){
        return this.font.lineHeight;
    }

    @Override
    public String translate(Message message){
        return Messages.toComponent(message).getString();
    }

    @Override
    public List<String> wrap(String text, int width){
        List<String> lines = new ArrayList<>();
        for(FormattedText line : this.font.getSplitter().splitLines(text, Math.max(1, width), Style.EMPTY))
            lines.add(line.getString(text.length()));
        if(lines.isEmpty())
            lines.add("");
        return lines;
    }

    @Override
    public String shorten(String text, int width){
        if(this.font.width(text) <= width)
            return text;
        int ellipsisWidth = this.font.width(ELLIPSIS);
        if(width <= ellipsisWidth)
            return this.font.plainSubstrByWidth(ELLIPSIS, Math.max(0, width));
        return this.font.plainSubstrByWidth(text, width - ellipsisWidth).stripTrailing() + ELLIPSIS;
    }
}
