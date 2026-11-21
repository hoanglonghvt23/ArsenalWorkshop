package me.model.arsenalWorkshop.weapon.processor;

import me.model.arsenalWorkshop.weapon.data.FireContext;
import me.model.arsenalWorkshop.weapon.data.WeaponRuntime;
import me.model.arsenalWorkshop.weapon.template.RecoilTemplate;
import me.model.arsenalWorkshop.weapon.template.ScopeTemplate;
import me.model.arsenalWorkshop.weapon.template.WeaponTemplate;
import org.bukkit.entity.Player;

import java.util.Random;
import net.minecraft.network.protocol.game.ClientboundPlayerRotationPacket;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.craftbukkit.v1_21_R7.entity.CraftPlayer;

public final class RecoilProcessor {

    private final Random random = new Random();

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
    }

    private void sendRecoil(Player player, float deltaYaw, float deltaPitch) {
        ServerPlayer serverPlayer = ((CraftPlayer) player).getHandle();
        ClientboundPlayerRotationPacket packet = new ClientboundPlayerRotationPacket(deltaYaw, true, deltaPitch, true);
        serverPlayer.connection.send(packet);
    }
}
