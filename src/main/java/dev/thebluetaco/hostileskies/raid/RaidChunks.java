package dev.thebluetaco.hostileskies.raid;

import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import org.joml.Vector3dc;

import java.util.UUID;

/**
 * Keeps the world chunks a raid needs loaded with timed chunk tickets. The raid renews them while it flies.
 */
public final class RaidChunks {

    /** Ticks between renewals. */
    public static final int LEASE_INTERVAL = 10;
    /** Ticks a ticket lasts after its last renewal. */
    private static final int LEASE_TIMEOUT = 40;

    /** Entity-ticking under the hull, and the ring around it block-ticking, which is what Sable needs to keep a ship live. */
    private static final TicketType<UUID> HULL = TicketType.create("hostile_skies:hull", UUID::compareTo, LEASE_TIMEOUT);
    private static final int HULL_DISTANCE = 2;
    /** Loaded but not ticking, so the navigator can read terrain. */
    private static final TicketType<UUID> SCOUT = TicketType.create("hostile_skies:scout", UUID::compareTo, LEASE_TIMEOUT);
    private static final int SCOUT_DISTANCE = 0;

    private RaidChunks() {}

    /** Leases every chunk under the box plus 1 block, the same area Sable checks before it keeps a sub-level live. */
    public static void leaseHull(ServerLevel level, UUID raidId, BoundingBox3dc box) {
        leaseArea(level, raidId, box.minX() - 1, box.minZ() - 1, box.maxX() + 1, box.maxZ() + 1);
    }

    /** Leases the area a ship that isn't loaded yet will occupy, so Sable can restore it. */
    public static void leaseHullAround(ServerLevel level, UUID raidId, Vector3dc pos, double radius) {
        leaseArea(level, raidId, pos.x() - radius, pos.z() - radius, pos.x() + radius, pos.z() + radius);
    }

    /** Leases chunks (packed ChunkPos longs) the navigator wants to read. */
    public static void leaseScout(ServerLevel level, UUID raidId, LongSet chunks) {
        ServerChunkCache cache = level.getChunkSource();
        LongIterator it = chunks.iterator();
        while (it.hasNext()) {
            cache.addRegionTicket(SCOUT, new ChunkPos(it.nextLong()), SCOUT_DISTANCE, raidId);
        }
    }

    private static void leaseArea(ServerLevel level, UUID raidId, double minX, double minZ, double maxX, double maxZ) {
        ServerChunkCache cache = level.getChunkSource();
        int minCX = Mth.floor(minX) >> 4, maxCX = Mth.floor(maxX) >> 4;
        int minCZ = Mth.floor(minZ) >> 4, maxCZ = Mth.floor(maxZ) >> 4;
        for (int cx = minCX; cx <= maxCX; cx++) {
            for (int cz = minCZ; cz <= maxCZ; cz++) {
                cache.addRegionTicket(HULL, new ChunkPos(cx, cz), HULL_DISTANCE, raidId);
            }
        }
    }
}
