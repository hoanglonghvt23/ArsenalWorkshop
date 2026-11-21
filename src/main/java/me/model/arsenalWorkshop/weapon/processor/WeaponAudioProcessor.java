package me.model.arsenalWorkshop.weapon.processor;

import me.model.arsenalWorkshop.weapon.template.AudioTemplate;
import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

public final class WeaponAudioProcessor {

    public void playFire(Player player, WeaponTemplate template) {
        AudioTemplate audio = template.getAudio();
        if (audio == null) return;
        play(player, audio.getFire(), audio);
    }

    public void playReload(Player player, WeaponTemplate template) {
        AudioTemplate audio = template.getAudio();
        if (audio == null) return;
        play(player, audio.getReload(), audio);
    }

    public void playDryFire(Player player, WeaponTemplate template) {
        AudioTemplate audio = template.getAudio();
        if (audio == null) return;
        play(player, audio.getDryFire(), audio);
    }

    public void playJam(Player player, WeaponTemplate template) {
        AudioTemplate audio = template.getAudio();
        if (audio == null) return;
        play(player, audio.getJam(), audio);
    }

    public void playUnjam(Player player, WeaponTemplate template) {
        AudioTemplate audio = template.getAudio();
        if (audio == null) return;
        play(player, audio.getUnjam(), audio);
    }

    private void play(Player player, String sound, AudioTemplate audio) {
        if (sound == null || sound.isBlank()) return;
        player.getWorld().playSound(player.getLocation(), sound, SoundCategory.PLAYERS, audio.getVolume(), audio.getPitch());
    }
}