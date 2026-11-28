package dev.thebluetaco.hostileskies.raid;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.thebluetaco.hostileskies.HostileSkies;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sub-levels that break off a raid ship naturally or pieces that were shot/mined out by players.
 * Each piece carries its raid's id in Sable's saved user data, so it is never confused with a player's
 * sub-level, and survives restarts. A piece is removed when its raid no longer exists, or when its debris
 * timer runs out. Capturing the ship releases its pieces.
 */
public final class RaidDebris implements SubLevelObserver {

    private static final String DATA_KEY = "hostile_skies";
    private static final String RAID_KEY = "raid";
    private static final String EXPIRES_KEY = "expires";
    private static final long NEVER = Long.MAX_VALUE;

    private static final RaidDebris OBSERVER = new RaidDebris();

    private record Piece(ServerSubLevel subLevel, UUID raidId, long expires) {}

    /** Loaded pieces by sub-level id. */
    private static final Map<UUID, Piece> loaded = new HashMap<>();
    /** Sub-levels added since the last tick*/
    private static final List<ServerSubLevel> added = new ArrayList<>();

    private RaidDebris() {}

    public static void observe(ServerSubLevelContainer container) {
        container.addObserver(OBSERVER);
    }

    /** Called when any sub-level is assembled. Tags it if it came out of a raid ship or one of its pieces. */
    public static void onAssembled(ServerSubLevel piece) {
        UUID parentId = piece.getSplitFromSubLevel();
        if (parentId == null) return;

        UUID raidId;
        if (RaidManager.isRaidShip(parentId)) {
            raidId = parentId;
        } else {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(piece.getLevel());
            SubLevel parent = container != null ? container.getSubLevel(parentId) : null;
            Piece parentPiece = parent instanceof ServerSubLevel p ? read(p) : null;
            if (parentPiece == null) return;
            raidId = parentPiece.raidId;
        }

        long expires = RaidManager.isSelfDestructing(raidId)
                ? piece.getLevel().getGameTime() + RaidConfig.debrisLifetimeSeconds.get() * 20L
                : NEVER;
        CompoundTag data = new CompoundTag();
        data.putUUID(RAID_KEY, raidId);
        if (expires != NEVER) data.putLong(EXPIRES_KEY, expires);
        userData(piece).put(DATA_KEY, data);
    }

    /** Gives up a captured raid's loaded pieces */
    public static void release(UUID raidId) {
        loaded.values().removeIf(piece -> {
            if (!piece.raidId.equals(raidId)) return false;
            userData(piece.subLevel).remove(DATA_KEY);
            return true;
        });
    }

    public static void tick(MinecraftServer server) {
        if (!added.isEmpty()) {
            for (ServerSubLevel sl : added) {
                Piece piece = read(sl);
                if (piece != null && !sl.isRemoved()) loaded.put(sl.getUniqueId(), piece);
            }
            added.clear();
        }

        if (loaded.isEmpty() || !RaidManager.isRestoreComplete()) return;

        long now = server.overworld().getGameTime();
        List<ServerSubLevel> expired = new ArrayList<>();
        for (Piece piece : loaded.values()) {
            if (piece.expires <= now || !RaidManager.isRaidShip(piece.raidId)) expired.add(piece.subLevel);
        }
        // Removal calls back into onSubLevelRemoved, so remove outside the loop
        for (ServerSubLevel sl : expired) {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(sl.getLevel());
            if (container != null && !sl.isRemoved()) container.removeSubLevel(sl, SubLevelRemovalReason.REMOVED);
        }
        if (!expired.isEmpty()) HostileSkies.debug("Removed {} raid debris sub-level(s)", expired.size());
    }

    public static void clear() {
        loaded.clear();
        added.clear();
    }

    @Override
    public void onSubLevelAdded(SubLevel subLevel) {
        if (subLevel instanceof ServerSubLevel sl) added.add(sl);
    }

    @Override
    public void onSubLevelRemoved(SubLevel subLevel, SubLevelRemovalReason reason) {
        loaded.remove(subLevel.getUniqueId());
        added.remove(subLevel);
    }

    private static Piece read(ServerSubLevel sl) {
        CompoundTag userData = sl.getUserDataTag();
        if (userData == null || !userData.contains(DATA_KEY, Tag.TAG_COMPOUND)) return null;
        CompoundTag data = userData.getCompound(DATA_KEY);
        if (!data.hasUUID(RAID_KEY)) return null;
        return new Piece(sl, data.getUUID(RAID_KEY), data.contains(EXPIRES_KEY) ? data.getLong(EXPIRES_KEY) : NEVER);
    }

    /** Sable's saved user data for the sub-level. */
    private static CompoundTag userData(ServerSubLevel sl) {
        CompoundTag userData = sl.getUserDataTag();
        if (userData == null) {
            userData = new CompoundTag();
            sl.setUserDataTag(userData);
        }
        return userData;
    }
}
