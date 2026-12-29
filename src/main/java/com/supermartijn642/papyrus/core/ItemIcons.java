package com.supermartijn642.papyrus.core;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Item stacks to draw icons with, which work on the title screen without a world.
 */
public final class ItemIcons {

    private ItemIcons(){
    }

    public static ItemStack of(Item item){
        return new ItemStack(item);
    }

    /**
     * The icon of the item with this id, empty when there is none.
     */
    public static ItemStack of(ResourceLocation item){
        return of(BuiltInRegistries.ITEM.getValue(item));
    }
}
