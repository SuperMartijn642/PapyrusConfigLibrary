package com.supermartijn642.papyrus.core.screen;

import net.minecraft.resources.Identifier;

/**
 * A mod's logo as a loaded texture, with its size in pixels.
 */
public record ModLogo(Identifier texture, int width, int height) {
}
