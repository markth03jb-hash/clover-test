package com.ironspellgrimoire.client;

import com.ironspellgrimoire.registry.AddonItemRegistry;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The Wind Grimoire's summoned swords, alive in the hand (besides their animated textures, tools/sky_blades.py): wind
 * streaming off the Zephyr Edge, stars sparking off the Meridian Spike and its tip star glinting, both off the Twin Sky
 * Blade. The mod's own living particles (DarkSmoke), for anyone holding one near you.
 */
@Mod.EventBusSubscriber(modid = "iron_spell_grimoire", value = Dist.CLIENT)
public final class SkyBladeFx {
    private SkyBladeFx() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        for (Player p : mc.level.players()) {
            if (p.distanceToSqr(mc.player) > 40 * 40) continue;
            ItemStack s = p.getMainHandItem();
            int kind = s.is(AddonItemRegistry.ZEPHYR_EDGE.get()) ? 0 : s.is(AddonItemRegistry.MERIDIAN_SPIKE.get()) ? 1 : s.is(AddonItemRegistry.TWIN_SKY_BLADE.get()) ? 2 : -1;
            if (kind < 0) continue;
            if (p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;   // your own, seen in first person: the animated texture (particles in the world wouldn't sit on the blade)
            emit(p, kind, false);
        }
    }

    /** Roughly where the blade is: from the right hand, up and a little forward (in first person, in front of your view). */
    private static void emit(Player p, int kind, boolean firstPerson) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        float yaw = (firstPerson ? p.getYRot() : p.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 fwd = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), right = new Vec3(-fwd.z, 0, fwd.x);
        Vec3 hand, along;
        if (firstPerson) {
            Vec3 look = p.getLookAngle();
            hand = p.getEyePosition().add(look.scale(0.9)).add(right.scale(0.45)).add(0, -0.45, 0);
            along = new Vec3(0, 1, 0).add(look.scale(0.25)).add(right.scale(0.15)).normalize();
        } else {
            hand = p.position().add(0, 0.75, 0).add(right.scale(0.38)).add(fwd.scale(0.15));
            along = new Vec3(0, 1, 0).add(fwd.scale(0.1)).normalize();
        }
        double len = kind == 1 ? 1.15 : 1.3;
        Vec3 tip = hand.add(along.scale(len));
        if (kind == 0 || kind == 2) {   // wind streaming off the blade toward the tip and away
            if (r.nextInt(kind == 0 ? 1 : 2) == 0) {
                Vec3 at = hand.add(along.scale(r.nextDouble(0.25, len)));
                DarkSmoke.streakTinted(at, along.scale(0.05).add(r.nextDouble(-0.015, 0.015), 0, r.nextDouble(-0.015, 0.015)), 0.025F, r.nextInt(8, 14), 0.75F, 1F, 0.86F);
            }
            if (r.nextInt(6) == 0) DarkSmoke.streakTinted(tip, along.scale(0.07).add(right.scale(r.nextDouble(-0.03, 0.03))), 0.02F, 10, 0.85F, 1F, 0.92F);
        }
        if (kind == 1 || kind == 2) {   // stars sparking off the blade, the tip star glinting
            if (r.nextInt(kind == 1 ? 3 : 5) == 0) {
                Vec3 at = hand.add(along.scale(r.nextDouble(0.3, len)));
                boolean gold = r.nextBoolean();
                DarkSmoke.moteTinted(at, new Vec3(r.nextDouble(-0.01, 0.01), r.nextDouble(0.004, 0.015), r.nextDouble(-0.01, 0.01)), 0.03F, r.nextInt(14, 24),
                        gold ? 1F : 0.75F, gold ? 0.86F : 0.82F, gold ? 0.5F : 1F, true);
            }
            if (r.nextInt(8) == 0) DarkSmoke.moteTinted(tip, Vec3.ZERO, 0.06F, 8, 1F, 0.95F, 0.8F, true);   // the glint
        }
    }
}
