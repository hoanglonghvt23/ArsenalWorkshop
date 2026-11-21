package me.model.arsenalWorkshop.explosive.processor;

import me.model.arsenalWorkshop.explosive.ActivePersistentEffectRegistry;
import me.model.arsenalWorkshop.explosive.ExplosiveEffectDispatcher;
import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectContext;
import me.model.arsenalWorkshop.explosive.data.ExplosiveEffectTemplate;
import me.model.arsenalWorkshop.explosive.data.ExplosiveRuntime;
import me.model.arsenalWorkshop.explosive.data.ExplosiveTemplate;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;

import java.util.Objects;
import java.util.UUID;

public final class ExplosiveDetonationProcessor {
    private final Server server;
    private final ExplosiveEffectDispatcher effectDispatcher;
    private final ActivePersistentEffectRegistry persistentEffectRegistry;

    public ExplosiveDetonationProcessor(
            Server server,
            ExplosiveEffectDispatcher effectDispatcher,
            ActivePersistentEffectRegistry persistentEffectRegistry
    ) {
        this.server = Objects.requireNonNull(server, "server");
        this.effectDispatcher = Objects.requireNonNull(effectDispatcher, "effectDispatcher");
        this.persistentEffectRegistry = Objects.requireNonNull(persistentEffectRegistry, "persistentEffectRegistry");
    }

    public void detonate(ExplosiveRuntime runtime) {
        Objects.requireNonNull(runtime, "runtime");

        if (!runtime.isActive()) return;

        World world = server.getWorld(runtime.getWorldId());

        if (world == null) {
            runtime.cancel();
            return;
        }

        runtime.beginDetonation();

        Location origin = new Location(world, runtime.getX(), runtime.getY(), runtime.getZ());
        applyEffects(runtime.getTemplate(), origin, runtime.getOwnerId());

        runtime.markDetonated();
    }

    /**
     * Applies the effects of a template at a location without a thrown-explosive runtime,
     * for projectiles such as rockets that detonate on impact.
     */
    public void detonateAt(ExplosiveTemplate template, Location origin, UUID ownerId) {
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(origin, "origin");

        if (origin.getWorld() == null) return;

        applyEffects(template, origin, ownerId);
    }

    private void applyEffects(ExplosiveTemplate template, Location origin, UUID ownerId) {
        ExplosiveEffectContext context = new ExplosiveEffectContext(server, origin.getWorld(), origin, ownerId, persistentEffectRegistry);

        for (ExplosiveEffectTemplate effect : template.getEffects()) effectDispatcher.process(context, effect);
    }
}