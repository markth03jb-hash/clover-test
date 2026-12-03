package com.ironspellgrimoire.client;

import com.ironspellgrimoire.network.FxPacket;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * The Rift's last-foes marker (server/Rifts.markLast, FxPacket shape 112): with two or fewer foes left in a room, a
 * pale violet beam of light stands over each, seen through walls - a bright white core in a wider soft glow, a small
 * diamond over the head, rising 14 blocks. Drawn with the mod's own glow; no vanilla glowing effect.
 * <p>Kind 1 (h = 1): a trap room's sweeping lasers - two beams across the room turning with the server's own sweep
 * (same angle from the game time), each a solid white-hot core inside a magenta glow, with a flare where it meets the
 * wall. These keep the depth test: a wall hides them.
 */
@Mod.EventBusSubscriber(modid = "iron_spell_grimoire", value = Dist.CLIENT)
public final class RiftMarkerClient {
    private RiftMarkerClient() {}

    public static final byte SHAPE = 112;
    private static final Map<Integer, Double> MARKED = new HashMap<>();   // entity id -> until
    private record Laser(Vec3 c, double r, double speed, double until, int beams) {}
    private static final Map<Integer, Laser> LASERS = new HashMap<>();   // room key -> its lasers

    public static void spawn(FxPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if ((int) p.h == 1) {
            if (p.life <= 0) LASERS.remove(p.id);
            else LASERS.put(p.id, new Laser(p.c, p.r, p.a0, mc.level.getGameTime() + p.life, p.a1 >= 2 ? (int) p.a1 : 2));
            return;
        }
        if (p.life <= 0) MARKED.remove(p.id);
        else MARKED.put(p.id, (double) mc.level.getGameTime() + p.life);
    }

    static void clear() { MARKED.clear(); LASERS.clear(); }

    /** The trap lasers: solid, with a bright core, behind walls like anything else. */
    @SubscribeEvent
    public static void onRenderLasers(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || LASERS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { LASERS.clear(); return; }
        double t = mc.level.getGameTime() + e.getPartialTick();
        LASERS.values().removeIf(l -> t > l.until());
        if (LASERS.isEmpty()) return;
        Vec3 cam = e.getCamera().getPosition();
        Matrix4f m = e.getPoseStack().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        for (int pass = 0; pass < 2; pass++) {   // 0: the glow (additive), 1: the solid core (over it)
            if (pass == 0) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            else RenderSystem.defaultBlendFunc();
            BufferBuilder bb = Tesselator.getInstance().getBuilder();
            bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (Laser l : LASERS.values()) {
                double ang = t * l.speed();
                for (int b = 0; b < l.beams(); b++) {   // 2, one more for each extra party member (server/rift/Rifts.beams)
                    double a = ang + b * Math.PI / l.beams();
                    Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a)).scale(l.r());
                    Vec3 p0 = l.c().subtract(d).subtract(cam), p1 = l.c().add(d).subtract(cam);
                    float flick = 0.85F + 0.15F * (float) Math.sin(t * 1.7 + b);
                    if (pass == 0) {
                        beam(bb, m, p0, p1, 0.55, 1F, 0.15F, 0.55F, 0.28F * flick);
                        beam(bb, m, p0, p1, 0.26, 1F, 0.35F, 0.75F, 0.55F * flick);
                        for (Vec3 end : new Vec3[]{p0, p1}) beam(bb, m, end.add(0, -0.9, 0), end.add(0, 0.9, 0), 0.5, 1F, 0.5F, 0.85F, 0.5F * flick);   // a flare on the wall
                    } else {
                        beam(bb, m, p0, p1, 0.09, 1F, 0.92F, 0.98F, 1F);   // the solid white-hot core
                    }
                }
            }
            BufferUploader.drawWithShader(bb.end());
        }
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    /** A straight beam: two crossed quads along it, so it reads as solid from any side. */
    private static void beam(BufferBuilder bb, Matrix4f m, Vec3 a, Vec3 b, double w, float r, float g, float bl, float al) {
        Vec3 d = b.subtract(a).normalize();
        Vec3 s1 = d.cross(Math.abs(d.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize().scale(w), s2 = d.cross(s1).normalize().scale(w);
        for (Vec3 s : new Vec3[]{s1, s2}) {
            v(bb, m, a.x - s.x, a.y - s.y, a.z - s.z, r, g, bl, al); v(bb, m, a.x + s.x, a.y + s.y, a.z + s.z, r, g, bl, al);
            v(bb, m, b.x + s.x, b.y + s.y, b.z + s.z, r, g, bl, al); v(bb, m, b.x - s.x, b.y - s.y, b.z - s.z, r, g, bl, al);
        }
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || MARKED.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { MARKED.clear(); return; }
        float pt = e.getPartialTick();
        double t = mc.level.getGameTime() + pt;
        Vec3 cam = e.getCamera().getPosition();
        Matrix4f m = e.getPoseStack().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableDepthTest();   // seen through walls
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (Iterator<Map.Entry<Integer, Double>> it = MARKED.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Double> en = it.next();
            Entity ent = mc.level.getEntity(en.getKey());
            if (t > en.getValue() || ent == null || !ent.isAlive()) { it.remove(); continue; }
            Vec3 at = new Vec3(Mth.lerp(pt, ent.xo, ent.getX()), Mth.lerp(pt, ent.yo, ent.getY()), Mth.lerp(pt, ent.zo, ent.getZ())).subtract(cam);
            double top = ent.getBbHeight() + 0.5, pulse = 0.8 + 0.2 * Math.sin(t * 0.25);
            float fade = (float) Mth.clamp((en.getValue() - t) / 6.0, 0.4, 1.0);
            Vec3 b0 = at.add(0, top, 0), b1 = at.add(0, top + 14, 0);
            column(bb, m, b0, b1, 0.42 * pulse, 0.62F, 0.42F, 1F, 0.22F * fade);   // the soft glow
            column(bb, m, b0, b1, 0.16, 0.85F, 0.75F, 1F, 0.55F * fade);
            column(bb, m, b0, b1, 0.05, 1F, 1F, 1F, 0.95F * fade);                  // the bright core
            diamond(bb, m, at.add(0, top + 0.15 + Math.sin(t * 0.15) * 0.08, 0), 0.28, t, fade);
        }
        BufferUploader.drawWithShader(bb.end());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    /** A vertical column: four quads round it (it reads from every side), bright at the foot, fading upward. */
    private static void column(BufferBuilder bb, Matrix4f m, Vec3 a, Vec3 b, double w, float r, float g, float bl, float al) {
        for (int k = 0; k < 4; k++) {
            double ang = k * Math.PI / 4;
            double sx = Math.cos(ang) * w, sz = Math.sin(ang) * w;
            v(bb, m, a.x - sx, a.y, a.z - sz, r, g, bl, al);
            v(bb, m, a.x + sx, a.y, a.z + sz, r, g, bl, al);
            v(bb, m, b.x + sx, b.y, b.z + sz, r, g, bl, 0F);
            v(bb, m, b.x - sx, b.y, b.z - sz, r, g, bl, 0F);
        }
    }

    /** A small turning diamond over the head. */
    private static void diamond(BufferBuilder bb, Matrix4f m, Vec3 c, double s, double t, float fade) {
        double a = t * 0.08;
        for (int k = 0; k < 2; k++) {
            double ang = a + k * Math.PI / 2, dx = Math.cos(ang) * s * 0.6, dz = Math.sin(ang) * s * 0.6;
            v(bb, m, c.x, c.y + s, c.z, 1F, 1F, 1F, 0.9F * fade);
            v(bb, m, c.x + dx, c.y, c.z + dz, 0.8F, 0.7F, 1F, 0.8F * fade);
            v(bb, m, c.x, c.y - s, c.z, 1F, 1F, 1F, 0.9F * fade);
            v(bb, m, c.x - dx, c.y, c.z - dz, 0.8F, 0.7F, 1F, 0.8F * fade);
        }
    }

    private static void v(BufferBuilder bb, Matrix4f m, double x, double y, double z, float r, float g, float b, float a) {
        bb.vertex(m, (float) x, (float) y, (float) z).color(r, g, b, a).endVertex();
    }
}
