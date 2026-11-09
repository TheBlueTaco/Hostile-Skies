package dev.thebluetaco.hostileskies.raid;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.thebluetaco.hostileskies.HostileSkies;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;

/**
 * Sable force-load ticket that keeps ships loaded with no player nearby.
 * RAID must exist before any world opens (see register()).
 */
public final class RaidTickets {

    public static final SubLevelLoadingTicketType<Unit> RAID = SubLevelLoadingTicketType.create(
            ResourceLocation.fromNamespaceAndPath(HostileSkies.MODID, "raid"), Unit.CODEC);

    private RaidTickets() {}

    public static void register() {}

    static void hold(ServerSubLevel sl) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(sl.getLevel());
        if (container != null && container.addForceLoadTicket(sl, RAID, Unit.INSTANCE)) {
            HostileSkies.debug("Force-load ticket added for {}", sl.getUniqueId());
        }
    }

    static void release(ServerSubLevel sl) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(sl.getLevel());
        if (container != null && container.removeForceLoadTicket(sl, RAID, Unit.INSTANCE)) {
            HostileSkies.debug("Force-load ticket released for {}", sl.getUniqueId());
        }
    }
}
