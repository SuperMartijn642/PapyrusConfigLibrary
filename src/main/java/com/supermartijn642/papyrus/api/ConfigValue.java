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

    /**
     * Sets the value and saves it to the config file, for a mod's own screens, keys and commands. To set several values
     * together, use {@link Papyrus#edit()}.
     * <p>
     * A value with {@link ApplyTiming#LIVE} takes effect right away: {@link #get()} returns the new value when this method
     * returns, and the change listeners have run. Values with another timing can take effect later, see
     * {@link #getPending()}, and a value whose condition isn't met keeps its fallback until it is. When this is called from
     * a change listener, the listeners are called for the new change after all of them got the current one. The file is
     * written about a second after the last change, or when the world or the game closes, so this can be called for every
     * step of a slider.
     * <p>
     * A value that isn't valid is corrected when there is a nearest valid one, such as the end of a range, and refused
     * otherwise; the result tells which. A value the server decides is refused while the player is on that server. When the
     * open world has its own value, that one is set.
     * <p>
     * Call this on the thread the value belongs to: the client thread for client configs, the server thread for common and
     * server configs while a server runs in this game. From another thread, and while mods are still loading, the value is
     * set a moment later on the right one. The caller decides who may change the value: on a dedicated server, check the
     * player's permissions first.
     */
    EditResult set(T value);

    /**
     * Sets the value to its default ({@link #getDefault()}), see {@link #set}.
     */
    EditResult reset();

    String getModid();

    /**
     * The path in the config, with categories separated by dots, such as {@code chunks.radius}.
     */
    String getPath();

    ConfigSide getSide();

    ApplyTiming getTiming();

    ValueType<T> getType();
}
