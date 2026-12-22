package com.supermartijn642.papyrus.core.screen;

import net.minecraft.resources.ResourceLocation;

/**
 * A mod's logo as a loaded texture, with its size in pixels.
 */
public record ModLogo(ResourceLocation texture, int width, int height) {
}
