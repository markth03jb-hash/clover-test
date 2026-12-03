package com.ironspellgrimoire.server.story;

import com.ironspellgrimoire.server.progression.*;

import com.ironspellgrimoire.IronSpellGrimoire;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * A story place's foes can't strand a quest: one stuck in a wall, up on a roof the party can't reach, or left far behind
 * for long, is brought back down beside the nearest player (an ember puff marks it), so every fight can be finished.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class StoryUnstick {
    private StoryUnstick() {}

    public static final String KEY = "isg_stuck";

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent e) {
        if (!(e.getEntity() instanceof Mob m) || !(m instanceof net.minecraft.world.entity.monster.Enemy) || !(m.level() instanceof ServerLevel sl) || m.tickCount % 20 != 3 || !m.isAlive()) return;
        if (m.getPersistentData().getInt("isg_story") <= 0 || !sl.dimension().equals(StoryStage.DIM)) return;
        Player near = sl.getNearestPlayer(m, 96);
        if (near == null || near.isSpectator()) return;
        double dy = m.getY() - near.getY(), dh = Math.sqrt(m.distanceToSqr(near.getX(), m.getY(), near.getZ()));
        boolean stuck = m.isInWall() || (dy > 3.5 && dh < 40 && !m.isNoGravity());   // (a flyer may hover; a walker that high is on a roof)
        int n = stuck ? m.getPersistentData().getInt(KEY) + 1 : 0;
        m.getPersistentData().putInt(KEY, n);
        if (n < (m.isInWall() ? 2 : 5)) return;   // a wall at once; up on a roof after 5 s
        m.getPersistentData().putInt(KEY, 0);
        bringBack(sl, m, near);
    }

    /** Down beside the player: the first clear spot round them, 3-5 blocks off. */
    public static boolean bringBack(ServerLevel sl, Mob m, Player near) {
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6, r = 3 + (i % 3);
            BlockPos at = BlockPos.containing(near.getX() + Math.cos(a) * r, near.getY(), near.getZ() + Math.sin(a) * r);
            if (!sl.getBlockState(at).isAir() || !sl.getBlockState(at.above()).isAir() || sl.getBlockState(at.below()).isAir()) continue;
            if (!sl.noCollision(m, m.getType().getDimensions().makeBoundingBox(at.getX() + 0.5, at.getY(), at.getZ() + 0.5))) continue;
            EdgeTrees.fx(sl, 24, m.position().add(0, 1, 0), net.minecraft.world.phys.Vec3.ZERO, 0.6f, 20, -1);
            m.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            m.getNavigation().stop();
            m.setTarget(near);
            m.fallDistance = 0;
            return true;
        }
        return false;
    }
}
