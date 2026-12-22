package com.panda.createnavigated.event;

import com.panda.createnavigated.ModBlocks;
import com.panda.createnavigated.blockentity.NuclearCoreBlockEntity;
import com.panda.createnavigated.route.nav.SablePoseHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import java.util.Iterator;

/**
 * Triggers nearby Nuclear Core blocks when a TNT-class explosion detonates,
 * removing them from the triggering blast's affected blocks so their fuse completes.
 */
public final class NuclearCoreExplosionHandler {

    private NuclearCoreExplosionHandler() {}

    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        float radius = event.getExplosion().radius();
        if (radius < 2.0F) {
            return;
        }

        int triggerRadius = Math.clamp((int) Math.ceil(radius * 0.25F), 6, 30);
        double triggerRadiusSqr = triggerRadius * (double) triggerRadius;
        Vec3 center = event.getExplosion().center();
        BlockPos centerPos = BlockPos.containing(center);

        event.getAffectedBlocks().removeIf(pos -> {
            if (level.getBlockState(pos).is(ModBlocks.NUCLEAR_CORE.get())) {
                if (level.getBlockEntity(pos) instanceof NuclearCoreBlockEntity core) {
                    core.triggerCritical();
                }
                return true;
            }
            return false;
        });

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -triggerRadius; dx <= triggerRadius; dx++) {
            for (int dy = -triggerRadius; dy <= triggerRadius; dy++) {
                for (int dz = -triggerRadius; dz <= triggerRadius; dz++) {
                    cursor.set(centerPos.getX() + dx, centerPos.getY() + dy, centerPos.getZ() + dz);
                    if (!level.isLoaded(cursor)) continue;
                    if (!level.getBlockState(cursor).is(ModBlocks.NUCLEAR_CORE.get())) continue;

                    if (SablePoseHelper.distanceSquared(level, center, cursor) <= triggerRadiusSqr) {
                        if (level.getBlockEntity(cursor) instanceof NuclearCoreBlockEntity core) {
                            core.triggerCritical();
                        }
                    }
                }
            }
        }

    }
}
