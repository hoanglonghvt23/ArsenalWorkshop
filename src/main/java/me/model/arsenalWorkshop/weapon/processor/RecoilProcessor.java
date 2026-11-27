package me.model.arsenalWorkshop.weapon.processor;

import me.model.arsenalWorkshop.weapon.data.FireContext;
import me.model.arsenalWorkshop.weapon.data.WeaponRuntime;
import me.model.arsenalWorkshop.weapon.template.RecoilTemplate;
import me.model.arsenalWorkshop.weapon.template.ScopeTemplate;
import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.bukkit.Bukkit;
import net.minecraft.network.protocol.game.ClientboundPlayerRotationPacket;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.craftbukkit.v1_21_R7.entity.CraftPlayer;

public final class RecoilProcessor {

    /** Recoil is sent as a relative camera kick, so without recovery every shot would start from the previous kick. */
    private static final long RECOVERY_DELAY_MILLIS = 120L;
    private static final double RECOVERY_RATE = 0.4;
    private static final double MIN_STEP_DEGREES = 0.05;
    private static final double MAX_ACCUMULATED_DEGREES = 20.0;

    private final Random random = new Random();
    private final Map<UUID, Kick> kicks = new HashMap<>();

    private static final class Kick {
        double yaw;
        double pitch;
        long lastShotTime;
    }

    public void process(FireContext context) {
        Player player = context.getPlayer();
        WeaponRuntime runtime = context.getRuntime();
        WeaponTemplate template = context.getTemplate();

        RecoilTemplate recoil = template.getRecoil();
        if (recoil == null) return;

        double horizontal = recoil.getHorizontal();
        double vertical = recoil.getVertical();

        ScopeTemplate scope = template.getScope();

        if (runtime.isScoped() && scope != null && scope.isEnabled()) {
            horizontal *= scope.getRecoilMultiplier();
            vertical *= scope.getRecoilMultiplier();
        }

        float deltaYaw = (float) ((random.nextDouble() * 2.0 - 1.0) * horizontal);
        float deltaPitch = -(float) vertical;

        sendRecoil(player, deltaYaw, deltaPitch);

        Kick kick = kicks.computeIfAbsent(player.getUniqueId(), id -> new Kick());
        kick.yaw = clamp(kick.yaw + deltaYaw);
        kick.pitch = clamp(kick.pitch + deltaPitch);
        kick.lastShotTime = System.currentTimeMillis();
    }

    /** Called every tick: once the player stops shooting, eases the camera back to where it was aimed before the kicks. */
    public void recover() {
        if (kicks.isEmpty()) return;
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Kick>> iterator = kicks.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<UUID, Kick> entry = iterator.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            Kick kick = entry.getValue();

            if (player == null || !player.isOnline()) {
                iterator.remove();
                continue;
            }
            if (now - kick.lastShotTime < RECOVERY_DELAY_MILLIS) continue;

            float stepYaw = step(kick.yaw);
            float stepPitch = step(kick.pitch);
            kick.yaw -= stepYaw;
            kick.pitch -= stepPitch;
            sendRecoil(player, -stepYaw, -stepPitch);

            if (Math.abs(kick.yaw) < 1.0e-3 && Math.abs(kick.pitch) < 1.0e-3) iterator.remove();
        }
    }

    public void clear() {
        kicks.clear();
    }

    private float step(double remaining) {
        double step = remaining * RECOVERY_RATE;
        if (Math.abs(remaining) <= MIN_STEP_DEGREES) return (float) remaining;
        if (Math.abs(step) < MIN_STEP_DEGREES) step = Math.copySign(MIN_STEP_DEGREES, remaining);
        return (float) step;
    }

    private double clamp(double value) {
        return Math.max(-MAX_ACCUMULATED_DEGREES, Math.min(MAX_ACCUMULATED_DEGREES, value));
    }

    private void sendRecoil(Player player, float deltaYaw, float deltaPitch) {
        ServerPlayer serverPlayer = ((CraftPlayer) player).getHandle();
        ClientboundPlayerRotationPacket packet = new ClientboundPlayerRotationPacket(deltaYaw, true, deltaPitch, true);
        serverPlayer.connection.send(packet);
    }
}
