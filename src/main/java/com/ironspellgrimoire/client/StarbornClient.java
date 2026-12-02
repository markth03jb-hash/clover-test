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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The Star Brand's forms (server/StarBrand.form, FxPacket shape 113), drawn as energy on the player:
 * kind 0 = Starborn (Brand V) - two fans of seven white-gold feathers of light from the shoulder blades, slowly beating,
 * a halo of eight star points over the head, and star motes drifting off; kind 1 = Brand IV's Halo (just the halo).
 * Additive glow only - no model, no vanilla particles.
 */
@Mod.EventBusSubscriber(modid = "iron_spell_grimoire", value = Dist.CLIENT)
public final class StarbornClient {
    private StarbornClient() {}

    public static final byte SHAPE = 113;
    private record Form(int kind, double until) {}
    private static final Map<Integer, Form> FORMS = new HashMap<>();   // entity id -> its form

    public static void spawn(FxPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (p.life <= 0) FORMS.remove(p.id);
        else FORMS.put(p.id, new Form((int) p.h, mc.level.getGameTime() + p.life));
    }

    static void clear() { FORMS.clear(); }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || FORMS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { FORMS.clear(); return; }
        float pt = e.getPartialTick();
        double t = mc.level.getGameTime() + pt;
        Vec3 cam = e.getCamera().getPosition();
        Vector3f lv = e.getCamera().getLeftVector(), uv = e.getCamera().getUpVector();
        Vec3 left = new Vec3(lv.x(), lv.y(), lv.z()), up = new Vec3(uv.x(), uv.y(), uv.z());
        Matrix4f m = e.getPoseStack().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        for (Iterator<Map.Entry<Integer, Form>> it = FORMS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Form> en = it.next();
            Entity ent = mc.level.getEntity(en.getKey());
            Form f = en.getValue();
            if (t > f.until() || ent == null || !ent.isAlive()) { it.remove(); continue; }
            Vec3 at = new Vec3(Mth.lerp(pt, ent.xo, ent.getX()), Mth.lerp(pt, ent.yo, ent.getY()), Mth.lerp(pt, ent.zo, ent.getZ())).subtract(cam);
            float yaw = ent instanceof LivingEntity le ? Mth.rotLerp(pt, le.yBodyRotO, le.yBodyRot) : ent.getYRot();
            double yr = Math.toRadians(yaw);
            Vec3 fwd = new Vec3(-Math.sin(yr), 0, Math.cos(yr)), side = new Vec3(Math.cos(yr), 0, Math.sin(yr));
            float fade = (float) Mth.clamp((f.until() - t) / 20.0, 0, 1);   // fades over its last second
            double h = ent.getBbHeight();
            boolean me = ent == mc.getCameraEntity() && firstPerson;
            halo(bb, m, at.add(0, h + 0.32 + Math.sin(t * 0.1) * 0.03, 0), t, left, up, fade);
            if (f.kind() != 0 || me) continue;
            Vec3 root = at.add(0, h * 0.74, 0).subtract(fwd.scale(0.22));
            double beat = Math.sin(t * 0.11) * 0.12;
            for (int s = -1; s <= 1; s += 2) wing(bb, m, root.add(side.scale(0.12 * s)), side.scale(s), fwd, beat, fade);
            for (int k = 0; k < 12; k++) {   // star motes drifting off
                double ph = (t * 0.012 + k * 0.6180339) % 1.0, a = k * 2.399;
                double r = 0.5 + ph * 1.6, y = h * 0.3 + Math.sin(k * 1.7) * 0.6 + ph * 1.2;
                Vec3 c = at.add(Math.cos(a) * r, y, Math.sin(a) * r);
                spark(bb, m, c, left, up, 0.05 + 0.03 * Math.sin(t * 0.3 + k), 1F, 0.93F, 0.7F, 0.9F * fade * (float) (1 - ph));
            }
        }
        BufferUploader.drawWithShader(bb.end());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    /** One wing: seven feathers fanned out from the root, from up-and-out to down-and-out, swept a little back. */
    private static void wing(BufferBuilder bb, Matrix4f m, Vec3 root, Vec3 out, Vec3 fwd, double beat, float fade) {
        for (int i = 0; i < 7; i++) {
            double a = Math.toRadians(52 - i * 15) + beat * (1 - i / 7.0);
            double len = 1.65 - Math.abs(i - 2) * 0.16;
            Vec3 dir = out.scale(Math.cos(a)).add(0, Math.sin(a), 0).subtract(fwd.scale(0.35)).normalize();
            Vec3 tip = root.add(dir.scale(len));
            Vec3 w = dir.cross(fwd).normalize();   // the feather's broad side, in the wing's plane
            feather(bb, m, root.add(dir.scale(0.1)), tip, w, 0.17, 1F, 0.86F, 0.5F, 0.32F * fade);   // soft gold glow
            feather(bb, m, root.add(dir.scale(0.15)), tip.subtract(dir.scale(0.05)), w, 0.08, 1F, 0.97F, 0.86F, 0.7F * fade);   // white core
        }
    }

    /** A long diamond: narrow at the root and tip, widest two-thirds along. */
    private static void feather(BufferBuilder bb, Matrix4f m, Vec3 a, Vec3 b, Vec3 w, double width, float r, float g, float bl, float al) {
        Vec3 mid = a.lerp(b, 0.62), s = w.scale(width);
        v(bb, m, a, r, g, bl, al * 0.6F);
        v(bb, m, mid.add(s), r, g, bl, al);
        v(bb, m, b, r, g, bl, al * 0.2F);
        v(bb, m, mid.subtract(s), r, g, bl, al);
    }

    /** The halo: a thin ring with eight four-pointed stars on it, turning slowly. */
    private static void halo(BufferBuilder bb, Matrix4f m, Vec3 c, double t, Vec3 left, Vec3 up, float fade) {
        double R = 0.38, turn = t * 0.03;
        int seg = 32;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            for (int pass = 0; pass < 2; pass++) {
                double w = pass == 0 ? 0.06 : 0.022;
                float al = (pass == 0 ? 0.35F : 0.9F) * fade;
                Vec3 p0 = c.add(Math.cos(a0) * R, 0, Math.sin(a0) * R), p1 = c.add(Math.cos(a1) * R, 0, Math.sin(a1) * R);
                v(bb, m, p0.add(0, -w, 0), 1F, 0.95F, 0.75F, al); v(bb, m, p1.add(0, -w, 0), 1F, 0.95F, 0.75F, al);
                v(bb, m, p1.add(0, w, 0), 1F, 0.95F, 0.75F, al); v(bb, m, p0.add(0, w, 0), 1F, 0.95F, 0.75F, al);
            }
        }
        for (int k = 0; k < 8; k++) {
            double a = turn + k * Math.PI / 4;
            Vec3 p = c.add(Math.cos(a) * R, 0, Math.sin(a) * R);
            double tw = 0.085 + 0.02 * Math.sin(t * 0.25 + k);
            star(bb, m, p, left, up, tw * 1.8, 1F, 0.8F, 0.4F, 0.35F * fade);
            star(bb, m, p, left, up, tw, 1F, 0.97F, 0.85F, 0.95F * fade);
        }
    }

    /** A four-pointed star facing the camera. */
    private static void star(BufferBuilder bb, Matrix4f m, Vec3 c, Vec3 left, Vec3 up, double s, float r, float g, float b, float al) {
        Vec3 l = left.scale(s), u = up.scale(s), l2 = left.scale(s * 0.22), u2 = up.scale(s * 0.22);
        v(bb, m, c.add(u), r, g, b, al); v(bb, m, c.add(l2), r, g, b, al); v(bb, m, c.subtract(u), r, g, b, al); v(bb, m, c.subtract(l2), r, g, b, al);
        v(bb, m, c.add(l), r, g, b, al); v(bb, m, c.add(u2), r, g, b, al); v(bb, m, c.subtract(l), r, g, b, al); v(bb, m, c.subtract(u2), r, g, b, al);
    }

    private static void spark(BufferBuilder bb, Matrix4f m, Vec3 c, Vec3 left, Vec3 up, double s, float r, float g, float b, float al) {
        Vec3 l = left.scale(s), u = up.scale(s);
        v(bb, m, c.add(l).add(u), r, g, b, al); v(bb, m, c.subtract(l).add(u), r, g, b, al);
        v(bb, m, c.subtract(l).subtract(u), r, g, b, al); v(bb, m, c.add(l).subtract(u), r, g, b, al);
    }

    private static void v(BufferBuilder bb, Matrix4f m, Vec3 p, float r, float g, float b, float a) {
        bb.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(r, g, b, a).endVertex();
    }
}
