package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.core.screen.ModLogo;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;
import com.supermartijn642.papyrus.core.screen.ScreenSettingsImpl;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/**
 * Draws a mod's icon: the one from its screen settings, else its logo, else a coloured square with its first letter.
 */
final class ModIcon {

    private static final int[] COLOURS = {0xFF4C7BD9, 0xFF3E9C6D, 0xFFB86A3C, 0xFF8A62C4, 0xFFC0506B, 0xFF2F94A8, 0xFFA8862F, 0xFF6C7A93};
    /**
     * Logos wider or higher than this many times their other side are banners, which are unreadable at icon size.
     */
    private static final float MAX_RATIO = 1.5f;

    private ModIcon(){
    }

    static void draw(DrawContext context, ScreenPlatform platform, String modid, String name, int x, int y, int size){
        ScreenSettingsImpl settings = ScreenSettingsImpl.find(modid);
        ResourceLocation icon = settings == null ? null : settings.getIcon();
        if(icon != null){
            context.texture(icon, x, y, size, size, 0, 0, size, size, size, size);
            return;
        }
        ModLogo logo = platform.getModLogo(modid);
        if(logo != null && Math.max(logo.width(), logo.height()) <= Math.min(logo.width(), logo.height()) * MAX_RATIO){
            float scale = (float)size / Math.max(logo.width(), logo.height());
            int width = Math.round(logo.width() * scale), height = Math.round(logo.height() * scale);
            context.texture(
                logo.texture(), x + (size - width) / 2, y + (size - height) / 2, width, height,
                0, 0, logo.width(), logo.height(), logo.width(), logo.height()
            );
            return;
        }
        Shapes.round(context, x, y, size, size, 3, COLOURS[Math.floorMod(modid.hashCode(), COLOURS.length)]);
        if(name.isEmpty())
            return;
        String letter = name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
        int scale = size >= 18 ? 2 : 1;
        context.pushTransform();
        // Letters are 7 pixels high, and their width includes one pixel of spacing
        context.translate(x + (size - (context.getText().width(letter) - 1) * scale) / 2f, y + (size - 7 * scale) / 2f);
        context.scale(scale, scale);
        context.text(letter, 0, 0, 0xFFFFFFFF, false);
        context.popTransform();
    }
}
