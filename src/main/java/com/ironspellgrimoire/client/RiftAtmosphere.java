package com.ironspellgrimoire.client;

import com.ironspellgrimoire.registry.AddonSounds;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * How the Rift feels from inside (1.135.0): its own sky - a deep violet void with a great crack of light across it and
 * far, faint stars - fog that thickens with distance so the floating islands fade into haze, tinted by the room you
 * stand in (ember red where you fight, sickly yellow in traps, cool green-blue at rest, gold in relic chambers) and
 * blending to the next room's colour as you walk in; ash and embers drifting up through the air, thicker while a room
 * is sealed; and a low hum under it all that swells while the doors are shut (self-made: tools/sfx_rift.py).
 * The room comes from the rift map (client/RiftMap, sent by server/Rifts.map).
 */
public final class RiftAtmosphere {
    private RiftAtmosphere() {}

    public static final ResourceLocation EFFECTS = new ResourceLocation("iron_spell_grimoire", "rift");
    private static final ResourceLocation DIM = new ResourceLocation("iron_spell_grimoire", "rift");

    // START, COMBAT, TRAP, REST, ELITE, RELIC, EXAM, MIRROR: the haze of each kind of room
    static final float[][] TINT = {
            {0.17F, 0.10F, 0.28F}, {0.32F, 0.10F, 0.06F}, {0.27F, 0.23F, 0.06F}, {0.06F, 0.20F, 0.23F},
            {0.30F, 0.05F, 0.09F}, {0.32F, 0.23F, 0.08F}, {0.30F, 0.23F, 0.10F}, {0.22F, 0.24F, 0.31F}};
    // and the colour of its motes
    static final float[][] MOTE = {
            {0.75F, 0.5F, 1F}, {1F, 0.45F, 0.15F}, {0.95F, 0.85F, 0.3F}, {0.5F, 0.95F, 0.85F},
            {1F, 0.3F, 0.3F}, {1F, 0.82F, 0.35F}, {1F, 0.85F, 0.45F}, {0.85F, 0.9F, 1F}};

    static final float[] tint = TINT[0].clone();
    static float fight;   // 0..1, eased: how sealed-for-a-fight the room you're in is
    private static int kind;
    private static Hum hum, war;

    public static boolean inRift() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.dimension().location().equals(DIM);
    }

    // ------------------------------------------------------------------ registration (mod bus)
    @Mod.EventBusSubscriber(modid = "iron_spell_grimoire", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        private Setup() {}
        @SubscribeEvent
        public static void effects(RegisterDimensionSpecialEffectsEvent e) { e.register(EFFECTS, new Sky()); }
    }

    // ------------------------------------------------------------------ each tick: the tint, the motes, the hum
    @Mod.EventBusSubscriber(modid = "iron_spell_grimoire", value = Dist.CLIENT)
    public static final class Ticks {
        private Ticks() {}

        @SubscribeEvent
        public static void onTick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            boolean in = inRift() && mc.player != null;
            if (in) {
                int t = RiftMap.hereType();
                if (t >= 0 && t < TINT.length) kind = t;   // in a bridge: keep the last room's
                for (int i = 0; i < 3; i++) tint[i] += (TINT[kind][i] - tint[i]) * 0.06F;   // about a second to blend
                fight += ((RiftMap.hereActive() ? 1F : 0F) - fight) * 0.04F;
                if (!mc.isPaused()) motes(mc);
            } else fight = 0;
            float vol = in ? 0.45F : 0F;
            hum = keep(mc, hum, "rift_amb_drone", vol);
            war = keep(mc, war, "rift_amb_sealed", in ? vol * fight : 0F);
        }
    }

    private static Hum keep(Minecraft mc, Hum h, String key, float target) {
        if (target > 0.01F && (h == null || h.isStopped())) { h = new Hum(key); mc.getSoundManager().play(h); }
        if (h != null) { h.target = target; if (h.isStopped()) h = null; }
        return h;
    }

    /** Ash and embers drifting up round you, thicker in a fight. */
    private static void motes(Minecraft mc) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vec3 p = mc.player.position();
        float[] c = MOTE[kind];
        int n = 1 + (int) (fight * 3) + (r.nextFloat() < 0.5F ? 1 : 0);
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble(Math.PI * 2), d = r.nextDouble(2, 16);
            Vec3 at = p.add(Math.cos(a) * d, r.nextDouble(-1.5, 9), Math.sin(a) * d);
            Vec3 v = new Vec3(r.nextDouble(-0.012, 0.012), r.nextDouble(0.008, 0.028) + fight * 0.015, r.nextDouble(-0.012, 0.012));
            if (r.nextInt(3) == 0) DarkSmoke.moteTinted(at, v, (float) r.nextDouble(0.03, 0.06), r.nextInt(50, 90), c[0], c[1], c[2], true);   // an ember
            else DarkSmoke.moteTinted(at, v.scale(0.6), (float) r.nextDouble(0.04, 0.08), r.nextInt(60, 110), 0.32F + c[0] * 0.15F, 0.3F + c[1] * 0.12F, 0.34F + c[2] * 0.15F, false);   // ash
        }
    }

    // ------------------------------------------------------------------ fog
    @Mod.EventBusSubscriber(modid = "iron_spell_grimoire", value = Dist.CLIENT)
    public static final class Fog {
        private Fog() {}

        @SubscribeEvent
        public static void colour(ViewportEvent.ComputeFogColor e) {
            if (!inRift() || e.getCamera().getFluidInCamera() != FogType.NONE) return;
            e.setRed(tint[0]); e.setGreen(tint[1]); e.setBlue(tint[2]);
        }

        @SubscribeEvent
        public static void distance(ViewportEvent.RenderFog e) {
            if (!inRift() || e.getCamera().getFluidInCamera() != FogType.NONE || e.getMode() != FogRenderer.FogMode.FOG_TERRAIN) return;
            float far = Math.min(e.getFarPlaneDistance(), Mth.lerp(fight, 118F, 80F));
            e.setNearPlaneDistance(2F);
            e.setFarPlaneDistance(far);
            e.setCanceled(true);
        }
    }

    // ------------------------------------------------------------------ the sky
    static final class Sky extends DimensionSpecialEffects {
        Sky() { super(Float.NaN, false, DimensionSpecialEffects.SkyType.NONE, false, false); }

        @Override public Vec3 getBrightnessDependentFogColor(Vec3 c, float brightness) { return c; }
        @Override public boolean isFoggyAt(int x, int z) { return false; }

        @Override
        public boolean renderSky(ClientLevel level, int ticks, float partialTick, PoseStack ps, Camera camera, Matrix4f projection, boolean isFoggy, Runnable setupFog) {
            if (camera.getFluidInCamera() != FogType.NONE) return false;
            double now = ticks + partialTick;
            Matrix4f m = ps.last().pose();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferBuilder bb = Tesselator.getInstance().getBuilder();
            // the dome: a deep violet void, the room's haze at the horizon, near black below
            bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            float[] zen = {0.025F, 0.008F, 0.06F}, low = {0.012F, 0.0F, 0.025F};
            int LON = 32;
            double[] lats = {-90, -40, -12, -3, 4, 14, 30, 55, 90};
            for (int i = 0; i + 1 < lats.length; i++) for (int j = 0; j < LON; j++) {
                double a0 = Math.toRadians(lats[i]), a1 = Math.toRadians(lats[i + 1]);
                double b0 = j * Math.PI * 2 / LON, b1 = (j + 1) * Math.PI * 2 / LON;
                float[] c0 = skyAt(lats[i], zen, low), c1 = skyAt(lats[i + 1], zen, low);
                v(bb, m, a0, b0, c0, 1F); v(bb, m, a0, b1, c0, 1F); v(bb, m, a1, b1, c1, 1F); v(bb, m, a1, b0, c1, 1F);
                v(bb, m, a1, b0, c1, 1F); v(bb, m, a1, b1, c1, 1F); v(bb, m, a0, b1, c0, 1F); v(bb, m, a0, b0, c0, 1F);
            }
            BufferUploader.drawWithShader(bb.end());
            // light on top of it, added: far stars and the great crack
            RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA, com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
            bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            RandomSource rs = RandomSource.create(5150L);
            for (int i = 0; i < 360; i++) {
                double el = Math.asin(rs.nextDouble() * 1.9 - 0.9), az = rs.nextDouble() * Math.PI * 2;
                float tw = (float) (0.35 + 0.65 * Math.abs(Math.sin(now * (0.02 + rs.nextDouble() * 0.05) + i)));
                float s = 0.12F + rs.nextFloat() * 0.25F;
                float[] col = rs.nextInt(4) == 0 ? new float[]{0.8F, 0.6F, 1F} : new float[]{0.85F, 0.85F, 1F};
                star(bb, m, el, az, s, col, tw * (el < 0 ? 0.25F : 0.8F));
            }
            crack(bb, m, now);
            BufferUploader.drawWithShader(bb.end());
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            return true;
        }

        private static float[] skyAt(double lat, float[] zen, float[] low) {
            if (lat <= -12) return low;
            if (lat < 4) { float t = (float) ((lat + 12) / 16); return mix(low, tint, t * t); }
            float t = (float) Math.min(1, (lat - 4) / 60);
            return mix(tint, zen, (float) Math.sqrt(t));
        }

        private static float[] mix(float[] a, float[] b, float t) { return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t}; }

        private static Vec3 dir(double lat, double lon) { return new Vec3(Math.cos(lat) * Math.cos(lon), Math.sin(lat), Math.cos(lat) * Math.sin(lon)); }

        private static void v(BufferBuilder bb, Matrix4f m, double lat, double lon, float[] c, float a) {
            Vec3 d = dir(lat, lon).scale(100);
            bb.vertex(m, (float) d.x, (float) d.y, (float) d.z).color(c[0], c[1], c[2], a).endVertex();
        }

        private static void quad(BufferBuilder bb, Matrix4f m, Vec3 c, Vec3 u, Vec3 w, float[] col, float a) {
            Vec3 p0 = c.subtract(u).subtract(w), p1 = c.add(u).subtract(w), p2 = c.add(u).add(w), p3 = c.subtract(u).add(w);
            for (Vec3 p : new Vec3[]{p0, p1, p2, p3}) bb.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(col[0], col[1], col[2], a).endVertex();
            for (Vec3 p : new Vec3[]{p3, p2, p1, p0}) bb.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(col[0], col[1], col[2], a).endVertex();
        }

        private static void star(BufferBuilder bb, Matrix4f m, double el, double az, float s, float[] col, float a) {
            Vec3 d = dir(el, az), c = d.scale(95);
            Vec3 u = d.cross(new Vec3(0, 1, 0));
            if (u.lengthSqr() < 1e-4) u = new Vec3(1, 0, 0);
            u = u.normalize().scale(s);
            Vec3 w = d.cross(u).normalize().scale(s);
            quad(bb, m, c, u, w, col, a);
        }

        /** The great crack: a jagged split of light across the sky, breathing, with a violet halo and hairline branches. */
        private static void crack(BufferBuilder bb, Matrix4f m, double now) {
            int N = 64;
            Vec3[] pts = new Vec3[N];
            RandomSource rs = RandomSource.create(9001L);
            double tilt = Math.toRadians(24);
            for (int i = 0; i < N; i++) {
                double u = i / (N - 1.0), lon = Math.toRadians(-70 + u * 220);
                double lat = Math.toRadians(38 + 22 * Math.sin(u * Math.PI)) + (rs.nextDouble() - 0.5) * 0.06 + Math.sin(u * 17) * 0.02;
                Vec3 d = dir(lat, lon);
                pts[i] = new Vec3(d.x, d.y * Math.cos(tilt) - d.z * Math.sin(tilt), d.y * Math.sin(tilt) + d.z * Math.cos(tilt)).scale(90);
            }
            float breathe = (float) (0.75 + 0.2 * Math.sin(now * 0.035) + 0.05 * Math.sin(now * 0.21));
            for (int i = 0; i + 1 < N; i++) {
                double u = i / (N - 1.0), taper = Math.pow(Math.sin(Math.PI * u), 0.7);
                Vec3 a = pts[i], b = pts[i + 1], mid = a.add(b).scale(0.5), along = b.subtract(a).scale(0.5);
                Vec3 side = along.cross(mid).normalize();
                quad(bb, m, mid, along, side.scale(5.5 * taper), new float[]{0.45F, 0.12F, 0.8F}, 0.16F * breathe);   // the halo
                quad(bb, m, mid, along, side.scale(2.0 * taper), new float[]{0.7F, 0.35F, 1F}, 0.35F * breathe);
                quad(bb, m, mid, along, side.scale(0.55 * taper + 0.08), new float[]{0.95F, 0.88F, 1F}, 0.9F * breathe);   // the burning lip
                if (i % 7 == 3) {   // a hairline branch
                    Vec3 dirB = side.scale(rs.nextBoolean() ? 1 : -1).add(along.normalize().scale(rs.nextDouble() - 0.5)).normalize();
                    Vec3 e = mid.add(dirB.scale(6 + rs.nextDouble() * 10));
                    Vec3 bm = mid.add(e).scale(0.5), bal = e.subtract(mid).scale(0.5), bs = bal.cross(bm).normalize();
                    quad(bb, m, bm, bal, bs.scale(0.25), new float[]{0.85F, 0.7F, 1F}, 0.45F * breathe);
                }
            }
        }
    }

    // ------------------------------------------------------------------ the hum
    static final class Hum extends AbstractTickableSoundInstance {
        float target;

        Hum(String key) {
            super(AddonSounds.get(key), SoundSource.AMBIENT, RandomSource.create());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.001F;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override public void tick() {
            float step = 0.01F;
            if (volume < target) volume = Math.min(target, volume + step);
            else if (volume > target) volume = Math.max(target, volume - step);
            if (target <= 0 && volume <= 0.002F) stop();
        }

        @Override public boolean canStartSilent() { return true; }
    }
}
