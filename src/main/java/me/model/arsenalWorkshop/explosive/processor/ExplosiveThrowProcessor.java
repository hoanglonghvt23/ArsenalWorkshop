package me.model.arsenalWorkshop.explosive.processor;

import me.model.arsenalWorkshop.explosive.data.ExplosiveRuntime;
import me.model.arsenalWorkshop.explosive.data.ExplosiveTemplate;
import me.model.arsenalWorkshop.explosive.data.ExplosiveThrowTemplate;
import me.model.arsenalWorkshop.explosive.type.ExplosiveThrowMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.Objects;
import java.util.UUID;

public final class ExplosiveThrowProcessor {

    private static final double SHORT_THROW_MULTIPLIER = 0.45;

    public ExplosiveRuntime create(
            Player player,
            ItemStack sourceItem,
            ExplosiveTemplate template,
            ExplosiveThrowMode throwMode
    ) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(sourceItem, "sourceItem");
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(throwMode, "throwMode");

        World world = player.getWorld();
        Location eye = player.getEyeLocation();

        Vector direction = eye.getDirection().normalize();
        ExplosiveThrowTemplate throwTemplate = template.getThrowTemplate();

        double multiplier = throwMode == ExplosiveThrowMode.SHORT ? SHORT_THROW_MULTIPLIER : 1.0;

        Vector velocity = direction.multiply(throwTemplate.velocity() * multiplier);
        velocity.setY(velocity.getY() + throwTemplate.upwardVelocity() * multiplier);

        Location spawnLocation = eye.clone().add(direction.clone().normalize().multiply(0.6));

        ItemStack visualItem = sourceItem.clone();
        visualItem.setAmount(1);

        return spawnRuntime(player.getUniqueId(), template, world, spawnLocation, visualItem, velocity);
    }

    public ExplosiveRuntime createAt(
            UUID ownerId,
            ExplosiveTemplate template,
            Location location,
            ItemStack visualItem,
            Vector velocity
    ) {
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(location, "location");
        Objects.requireNonNull(visualItem, "visualItem");
        Objects.requireNonNull(velocity, "velocity");

        World world = Objects.requireNonNull(location.getWorld(), "location world");

        ItemStack visual = visualItem.clone();
        visual.setAmount(1);

        return spawnRuntime(ownerId, template, world, location, visual, velocity);
    }

    private ExplosiveRuntime spawnRuntime(
            UUID ownerId,
            ExplosiveTemplate template,
            World world,
            Location spawnLocation,
            ItemStack visualItem,
            Vector velocity
    ) {
        ItemDisplay display = world.spawn(spawnLocation, ItemDisplay.class);
        display.setItemStack(visualItem);
        display.setPersistent(false);
        display.setInvulnerable(true);
        display.setGravity(false);
        display.setTeleportDuration(1);

        ExplosiveRuntime runtime = new ExplosiveRuntime(
                ownerId,
                template,
                world.getUID(),
                display.getUniqueId(),
                spawnLocation.getX(),
                spawnLocation.getY(),
                spawnLocation.getZ(),
                velocity.getX(),
                velocity.getY(),
                velocity.getZ()
        );

        runtime.activate();

        return runtime;
    }
}