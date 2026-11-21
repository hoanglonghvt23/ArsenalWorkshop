package me.model.arsenalWorkshop.weapon.data;

import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;
import org.bukkit.entity.Player;

import java.util.Objects;

public final class FireContext {
    private final Player player;
    private final WeaponRuntime runtime;
    private final WeaponTemplate template;

    public FireContext(Player player, WeaponRuntime runtime) {
        this.player = Objects.requireNonNull(player, "player");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.template = runtime.getTemplate();
    }
    public Player getPlayer() {
        return player;
    }
    public WeaponRuntime getRuntime() {
        return runtime;
    }
    public WeaponTemplate getTemplate() {
        return template;
    }
}