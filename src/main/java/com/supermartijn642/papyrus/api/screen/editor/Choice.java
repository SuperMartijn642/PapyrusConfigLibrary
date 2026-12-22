package com.supermartijn642.papyrus.api.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/**
 * One option of a picker or a cycle button.
 *
 * @param value the value it stands for
 * @param name  the name shown and searched
 * @param icon  an item icon shown beside the name, or null
 */
public record Choice<T>(T value, Message name, ItemStack icon) {

    public Choice{
        Objects.requireNonNull(value);
        Objects.requireNonNull(name);
    }

    public Choice(T value, Message name){
        this(value, name, null);
    }
}
