package dev.thebluetaco.hostileskies.mixin;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.thebluetaco.hostileskies.raid.RaidDebris;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** When a sub-level splits into two or more debris, Sable records the parent here
 *  and clears it before I can get to it, so I'll tag the piece now. */
@Mixin(SubLevelAssemblyHelper.class)
public class SubLevelAssemblyMixin {

    @Inject(method = "assembleBlocks", at = @At("RETURN"), remap = false)
    private static void hostileSkies$tagRaidDebris(ServerLevel level, BlockPos anchor, Iterable<BlockPos> blocks,
                                                   BoundingBox3ic bounds, CallbackInfoReturnable<ServerSubLevel> cir) {
        RaidDebris.onAssembled(cir.getReturnValue());
    }
}
