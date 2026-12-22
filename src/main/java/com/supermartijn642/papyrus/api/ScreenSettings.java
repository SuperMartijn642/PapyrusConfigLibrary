package com.supermartijn642.papyrus.api;

import net.minecraft.resources.ResourceLocation;

/**
 * How a mod's config screen looks, from {@link Papyrus#screen(String)}. Everything is optional; set it while mods
 * initialize. The screen works on servers too, so this is safe to call from common code.
 */
public interface ScreenSettings {

    /**
     * An icon shown beside the mod's name in the screen's header and in the pause-menu list: a square texture, drawn at
     * 16 by 16 GUI pixels. Without one the header shows the name only.
     */
    ScreenSettings icon(ResourceLocation texture);

    /**
     * A texture tiled behind the value list, darkened like vanilla's menu background. Without one the screen uses the
     * game's menu background and blur.
     */
    ScreenSettings background(ResourceLocation texture);
}
