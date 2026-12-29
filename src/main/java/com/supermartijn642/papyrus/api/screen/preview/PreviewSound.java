package com.supermartijn642.papyrus.api.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.Objects;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * A sound a preview can play, see {@link Previews#sound(PreviewSound...)}.
 * <p>
 * Which sound it is, its volume and its pitch can each follow the values as edited, unsaved changes included: give
 * suppliers that read the preview's context. They are asked when the button is pressed.
 *
 * <pre>{@code
 * context -> Previews.sound(PreviewSound.of(Message.translatable("mymod.preview.switch", "Switch"),
 *     () -> context.get(ELECTRONIC_SOUNDS) ? ModSounds.BLIP : SoundEvents.LEVER_CLICK, SoundSource.BLOCKS))
 * }</pre>
 */
public final class PreviewSound {

    /**
     * A button that always plays the same sound.
     *
     * @param name     what the button says
     * @param category the player's volume setting it follows, together with the master volume
     */
    public static PreviewSound of(Message name, SoundEvent sound, SoundSource category){
        Objects.requireNonNull(sound);
        return of(name, () -> sound, category);
    }

    /**
     * A button whose sound is chosen when it's pressed.
     *
     * @param sound the sound to play; null when there is none to play right now
     * @see #of(Message, SoundEvent, SoundSource)
     */
    public static PreviewSound of(Message name, Supplier<SoundEvent> sound, SoundSource category){
        return new PreviewSound(name, sound, category, () -> 1, () -> 1);
    }

    private final Message name;
    private final Supplier<SoundEvent> sound;
    private final SoundSource category;
    private final DoubleSupplier volume, pitch;

    private PreviewSound(Message name, Supplier<SoundEvent> sound, SoundSource category, DoubleSupplier volume, DoubleSupplier pitch){
        this.name = Objects.requireNonNull(name);
        this.sound = Objects.requireNonNull(sound);
        this.category = Objects.requireNonNull(category);
        this.volume = Objects.requireNonNull(volume);
        this.pitch = Objects.requireNonNull(pitch);
    }

    /**
     * The same sound at this volume, 1 being the sound's own. Asked when the button is pressed.
     */
    public PreviewSound volume(DoubleSupplier volume){
        return new PreviewSound(this.name, this.sound, this.category, volume, this.pitch);
    }

    /**
     * The same sound at this pitch, from 0.5 to 2 as the game allows. Asked when the button is pressed.
     */
    public PreviewSound pitch(DoubleSupplier pitch){
        return new PreviewSound(this.name, this.sound, this.category, this.volume, pitch);
    }

    public Message getName(){
        return this.name;
    }

    public Supplier<SoundEvent> getSound(){
        return this.sound;
    }

    public SoundSource getCategory(){
        return this.category;
    }

    public DoubleSupplier getVolume(){
        return this.volume;
    }

    public DoubleSupplier getPitch(){
        return this.pitch;
    }
}
