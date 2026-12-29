package com.supermartijn642.papyrus.core;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Stacks for showing an item in a screen.
 */
public final class ItemIcons {

    private ItemIcons(){
    }

    /**
     * One of the item. The game only knows items' default components once a world's data is loaded, so before that,
     * such as at the title screen, the stack gets just the model and name, which is what drawing it needs.
     */
    public static ItemStack of(Item item){
        if(BuiltInRegistries.ITEM.wrapAsHolder(item).areComponentsBound())
            return new ItemStack(item);
        DataComponentMap components = DataComponentMap.builder()
            .set(DataComponents.ITEM_MODEL, BuiltInRegistries.ITEM.getKey(item))
            .set(DataComponents.ITEM_NAME, Component.translatable(item.getDescriptionId()))
            .build();
        return new ItemStack(Holder.direct(item, components), 1);
    }

    /**
     * The icon of the item with this id, empty when there is none.
     */
    public static ItemStack of(Identifier item){
        return of(BuiltInRegistries.ITEM.getValue(item));
    }
}
