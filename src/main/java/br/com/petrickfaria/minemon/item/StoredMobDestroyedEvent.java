package br.com.petrickfaria.minemon.item;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/** Irreversible loss of a captured mob. No spawned entity or death drops accompany this event. */
public final class StoredMobDestroyedEvent extends Event {
    private final ServerLevel level;
    private final UUID entityId;

    public StoredMobDestroyedEvent(ServerLevel level, UUID entityId) {
        this.level = level;
        this.entityId = entityId;
    }

    public ServerLevel level() { return level; }
    public UUID entityId() { return entityId; }
}
