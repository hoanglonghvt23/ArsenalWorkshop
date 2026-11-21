package me.model.arsenalWorkshop.player.skin;

import me.model.arsenalWorkshop.database.repository.PlayerSkinRepository;
import me.model.arsenalWorkshop.database.repository.SkinInsertResult;

import java.util.Collection;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class PlayerSkinService {
    private final PlayerSkinRepository repository;
    private final PlayerSkinCache cache;

    private final AtomicLong loadSequence = new AtomicLong();
    private final ConcurrentHashMap<UUID, Long> loadGenerations = new ConcurrentHashMap<>();

    public PlayerSkinService(PlayerSkinRepository repository, PlayerSkinCache cache) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.cache = Objects.requireNonNull(cache, "cache");
    }

    public CompletableFuture<Integer> load(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");

        long generation = loadSequence.incrementAndGet();
        loadGenerations.put(playerId, generation);

        return repository.loadSkins(playerId).thenApply(skins -> {
            Long currentGeneration = loadGenerations.get(playerId);

            if (currentGeneration != null && currentGeneration == generation) {
                cache.load(playerId, skins);
            }

            return skins.size();
        });
    }

    public boolean isLoaded(UUID playerId) {
        return cache.isLoaded(playerId);
    }

    public boolean ownsUnlockedSkin(UUID playerId, String itemId) {
        return cache.owns(playerId, itemId);
    }

    public Collection<OwnedWeaponSkin> getOwnedSkins(UUID playerId) {
        return cache.getAll(playerId);
    }

    public CompletableFuture<SkinOperationResult> unlockSkin(UUID playerId, String itemId) {
        Objects.requireNonNull(playerId, "playerId");
        validateItemId(itemId);

        if (!repository.isEnabled()) return CompletableFuture.completedFuture(SkinOperationResult.DATABASE_DISABLED);
        if (!cache.isLoaded(playerId)) return CompletableFuture.completedFuture(SkinOperationResult.NOT_LOADED);
        if (cache.owns(playerId, itemId)) return CompletableFuture.completedFuture(SkinOperationResult.ALREADY_OWNED);

        return repository.insertSkin(playerId, itemId).thenApply(result -> handleInsertResult(playerId, result));
    }

    public CompletableFuture<SkinOperationResult> removeSkin(UUID playerId, String itemId) {
        Objects.requireNonNull(playerId, "playerId");
        validateItemId(itemId);

        if (!repository.isEnabled()) return CompletableFuture.completedFuture(SkinOperationResult.DATABASE_DISABLED);
        if (!cache.isLoaded(playerId)) return CompletableFuture.completedFuture(SkinOperationResult.NOT_LOADED);
        if (!cache.owns(playerId, itemId)) return CompletableFuture.completedFuture(SkinOperationResult.NOT_OWNED);

        return repository.deleteSkin(playerId, itemId).thenApply(removed -> {
            if (!removed) return SkinOperationResult.NOT_OWNED;

            if (cache.isLoaded(playerId)) cache.remove(playerId, itemId);

            return SkinOperationResult.SUCCESS;
        });
    }

    public void unload(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");

        loadGenerations.remove(playerId);
        cache.unload(playerId);
    }

    public void clear() {
        loadGenerations.clear();
        cache.clear();
    }

    private SkinOperationResult handleInsertResult(UUID playerId, SkinInsertResult result) {
        if (cache.isLoaded(playerId)) cache.add(playerId, result.skin());

        return result.inserted()
                ? SkinOperationResult.SUCCESS
                : SkinOperationResult.ALREADY_OWNED;
    }

    private void validateItemId(String itemId) {
        Objects.requireNonNull(itemId, "itemId");

        if (itemId.isBlank()) throw new IllegalArgumentException("Skin item ID cannot be blank.");
    }
}