package com.supermartijn642.papyrus.neoforge.client.screen;

import com.supermartijn642.papyrus.core.screen.widget.Icons;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/**
 * The square button with the Papyrus icon that opens the mod list from the game's menus. The icon is drawn from its
 * bitmap, since Papyrus has no icon textures.
 */
final class PapyrusMenuButton extends Button {

    private static final int ICON_AREA = 16;

    PapyrusMenuButton(int size, Component title, OnPress onPress){
        super(0, 0, size, size, title, onPress, DEFAULT_NARRATION);
        this.setTooltip(Tooltip.create(title));
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick){
        this.extractDefaultSprite(graphics);
        int colour = this.active ? 0xFFFFFFFF : Theme.TEXT_DISABLED;
        int x = this.getX() + (this.getWidth() - ICON_AREA) / 2, y = this.getY() + (this.getHeight() - ICON_AREA) / 2;
        Icons.drawBitmap(
            (fillX, fillY, width, height, fillColour) -> graphics.fill(fillX, fillY, fillX + width, fillY + height, fillColour),
            Theme.PAPYRUS_ICON, x, y, ICON_AREA, colour
        );
    }
}
