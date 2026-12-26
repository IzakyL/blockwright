package dev.blockwright.agent;

import dev.blockwright.api.Hooks;
import dev.blockwright.api.SoundPlayed;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** Client hook sources that are not mixins: the sound listener. */
final class ClientHooks {
    private static boolean attached;

    private ClientHooks() {
    }

    /** Attaches the sound listener once the sound manager exists. Client thread. */
    static void attach() {
        if (attached) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getSoundManager() == null) {
            return;
        }
        attached = true;
        SoundEventListener listener = ClientHooks::played;
        minecraft.getSoundManager().addListener(listener);
    }

    // Minecraft 1.20.1 does not pass the attenuation range to its listener.
    private static void played(SoundInstance sound, WeighedSoundEvents events) {
        publish(sound, events, Float.NaN, true);
    }

    private static void played(SoundInstance sound, WeighedSoundEvents events, float range) {
        publish(sound, events, range, false);
    }

    private static void played(SoundInstance sound, WeighedSoundEvents events, float range, boolean ignored) {
        publish(sound, events, range, false);
    }

    private static void publish(SoundInstance sound, WeighedSoundEvents events, float range, boolean inferRange) {
        if (!Hooks.SOUND_PLAYED.active()) {
            return;
        }
        SoundPlayed event;
        try {
            // Match SoundEngine.play before category volume is applied.
            if (inferRange && sound.getAttenuation() != SoundInstance.Attenuation.NONE && sound.getSound() != null) {
                range = Math.max(sound.getVolume(), 1.0F) * sound.getSound().getAttenuationDistance();
            }
            Component subtitle = events == null ? null : events.getSubtitle();
            event = new SoundPlayed(
                sound, events,
                String.valueOf(sound.getIdentifier()),
                sound.getSound() == null ? null : String.valueOf(sound.getSound().getLocation()),
                sound.getSource().getName(),
                subtitle == null || subtitle.getString().isEmpty() ? null : subtitle.getString(),
                sound.getVolume(), sound.getPitch(),
                sound.getX(), sound.getY(), sound.getZ(),
                sound.isLooping(), sound.isRelative(),
                String.valueOf(sound.getAttenuation()).toLowerCase(Locale.ROOT),
                Float.isFinite(range) ? range : Float.NaN);
        } catch (RuntimeException unresolved) {
            // A sound that has not been resolved yet has no volume to read; it is not a played sound.
            return;
        }
        Hooks.SOUND_PLAYED.publish(event);
    }
}
