package com.supermartijn642.papyrus.api;

import com.supermartijn642.papyrus.api.type.ValueType;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * One value in a config. {@link #get()} returns the value that's in effect now; read it each time it's used rather
 * than caching it, so changes reach the mod.
 *
 * @param <T> the type of the value
 */
public interface ConfigValue<T> extends Supplier<T> {

    /**
     * The value in effect. That is the fallback while the value's condition isn't met, the server's value on a client
     * connected to a server that sent it, and otherwise the value from the files (or the default).
     */
    @Override
    T get();

    /**
     * For client values sent to the server: the given player's value, or the default when the player didn't send one.
     * For all other values the same as {@link #get()}.
     */
    T get(Player player);

    /**
     * The default: the mod's default, or the modpack's default when the pack sets one.
     */
    T getDefault();

    /**
     * Where the value in effect comes from.
     */
    ValueLayer getSource();

    /**
     * A changed value that applies later (when the player rejoins or restarts the game), or empty when there is none.
     */
    Optional<T> getPending();

    /**
     * Whether the value's conditions (and those of its category and config) are met.
     */
    boolean isActive();

    /**
     * Adds a listener that's called on the main thread after the value in effect changed.
     */
    ConfigValue<T> onChange(ChangeListener<? super T> listener);

    String getModid();

    /**
     * The path in the config, with categories separated by dots, such as {@code chunks.radius}.
     */
    String getPath();

    ConfigSide getSide();

    ApplyTiming getTiming();

    ValueType<T> getType();
}
