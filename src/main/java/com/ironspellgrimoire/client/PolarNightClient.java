package com.ironspellgrimoire.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Polar Night (server/StarForm): near the ring the sky turns to a deep night-blue - the sky is fogged to that colour,
 * fading in over 1 s and out over the last 1 s. Set by StarFxClient (shape 111 kind 11).
 */
@Mod.EventBusSubscriber(modid = com.ironspellgrimoire.IronSpellGrimoire.MODID, value = Dist.CLIENT)
public final class PolarNightClient {
    private PolarNightClient() {}

    static Vec3 at;
    static double from, until;
    static final double NEAR = 40;

    static void start(Vec3 c, int life) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        at = c; from = mc.level.getGameTime(); until = from + life;
    }

    /** 0..1: how dark it is here now. */
    static float dark(float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (at == null || mc.level == null || mc.player == null) return 0;
        double t = mc.level.getGameTime() + pt;
        if (t > until) { at = null; return 0; }
        double d = mc.player.position().distanceTo(at);
        if (d > NEAR + 20) return 0;
        float k = (float) (Mth.clamp((t - from) / 20, 0, 1) * Mth.clamp((until - t) / 20, 0, 1));
        return k * (float) Mth.clamp((NEAR + 20 - d) / 20, 0, 1);
    }

    @SubscribeEvent
    public static void colour(ViewportEvent.ComputeFogColor e) {
        float k = dark((float) e.getPartialTick());
        if (k <= 0 || e.getCamera().getFluidInCamera() != FogType.NONE) return;
        e.setRed(Mth.lerp(k, e.getRed(), 0.03F));
        e.setGreen(Mth.lerp(k, e.getGreen(), 0.04F));
        e.setBlue(Mth.lerp(k, e.getBlue(), 0.12F));
    }

    @SubscribeEvent
    public static void distance(ViewportEvent.RenderFog e) {
        float k = dark((float) e.getPartialTick());
        if (k <= 0 || e.getCamera().getFluidInCamera() != FogType.NONE) return;
        if (e.getMode() == FogRenderer.FogMode.FOG_SKY) {   // the sky itself: all fog, i.e. night-blue
            e.setNearPlaneDistance(0F);
            e.setFarPlaneDistance(Mth.lerp(k, e.getFarPlaneDistance(), 1F));
        } else {
            e.setNearPlaneDistance(Mth.lerp(k, e.getNearPlaneDistance(), 8F));
            e.setFarPlaneDistance(Mth.lerp(k, e.getFarPlaneDistance(), 70F));
        }
        e.setCanceled(true);
    }
}
