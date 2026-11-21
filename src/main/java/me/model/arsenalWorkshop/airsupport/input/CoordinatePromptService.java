package me.model.arsenalWorkshop.airsupport.input;

import me.model.arsenalWorkshop.airsupport.data.AirSupportType;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks players who are expected to type "X Y Z" in chat. The map is concurrent because chat is read
 * on an async thread; entries are removed on completion, on quit, on timeout and on shutdown.
 */
public final class CoordinatePromptService {

    public record Session(AirSupportType type, UUID worldId, long expiresAtMillis) {
    }

    /** @return null when the text is not three finite numbers. Decimals are floored to block coordinates. */
    public static int[] parseCoordinates(String text) {
        String[] parts = text.trim().replace(',', ' ').split("\\s+");

        if (parts.length != 3) return null;

        int[] result = new int[3];

        for (int i = 0; i < 3; i++) {
            try {
                double value = Double.parseDouble(parts[i]);

                if (!Double.isFinite(value) || Math.abs(value) > Integer.MAX_VALUE / 2.0) return null;

                result[i] = (int) Math.floor(value);
            } catch (NumberFormatException exception) {
                return null;
            }
        }

        return result;
    }

    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    public void begin(UUID playerId, AirSupportType type, UUID worldId, int timeoutSeconds) {
        Objects.requireNonNull(playerId, "playerId");

        sessions.put(playerId, new Session(type, worldId, System.currentTimeMillis() + timeoutSeconds * 1000L));
    }

    public Session get(UUID playerId) {
        Session session = sessions.get(playerId);

        if (session != null && session.expiresAtMillis() <= System.currentTimeMillis()) {
            sessions.remove(playerId, session);
            return null;
        }

        return session;
    }

    public boolean isPrompting(UUID playerId) {
        return get(playerId) != null;
    }

    public void end(UUID playerId) {
        sessions.remove(playerId);
    }

    public void purgeExpired() {
        long now = System.currentTimeMillis();
        sessions.values().removeIf(session -> session.expiresAtMillis() <= now);
    }

    public void clear() {
        sessions.clear();
    }
}
