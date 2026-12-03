package com.ironspellgrimoire.server.grimoire;

import com.ironspellgrimoire.server.fx.*;

import com.ironspellgrimoire.network.FxPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The Parasite and Hunger Blade Grimoires' own looks (client/BeastFxClient): living flesh, bone and ichor for the
 * Parasite (FxPacket shape 108), a starving, living sword for the Hunger Blade (shape 109). Looks only - every number
 * stays in ParasiteFx / HungerFx.
 */
public final class BeastFx {
    private BeastFx() {}

    public static final int P_TENDRIL = 0, P_GORE = 1, P_SPINE = 2, P_ERUPT = 3, P_CUT = 4, P_SHOCK = 5, P_FRENZY = 6, P_PUFF = 7, P_SPARKS = 8;
    public static final int H_DRAW = 0, H_BITE = 1, H_WISP = 2, H_BURST = 3, H_MOOD = 4, H_TRAIL = 5;

    private static FxPacket pk(int shape, int kind, Vec3 c, int life) {
        FxPacket p = new FxPacket();
        p.shape = (byte) shape; p.id = FxSend.nextId(); p.h = kind; p.c = c; p.life = life; p.v = new Vec3(-1, 0, 0);
        p.a1 = (float) (Math.random() * 1000);
        return p;
    }
    private static void send(ServerLevel sl, FxPacket p) { FxSend.sendNear(sl, p.c, p); }

    // ================================================================== the Parasite (shape 108)
    /** A writhing tendril of red flesh from a to b, a bone hook at its tip. */
    public static void tendril(ServerLevel sl, Vec3 a, Vec3 b, int life) { FxPacket p = pk(108, P_TENDRIL, a, life); p.u = b; send(sl, p); }
    /** Ichor sprayed and bone chipped out of what was torn (r = how big). */
    public static void gore(ServerLevel sl, Vec3 c, float r) { FxPacket p = pk(108, P_GORE, c, 6); p.r = r; send(sl, p); }
    /** A bone spine's flight from a to b (life = ticks in the air): chalk dust behind it, splinters where it lands. */
    public static void spine(ServerLevel sl, Vec3 a, Vec3 b, int life) { FxPacket p = pk(108, P_SPINE, a, Math.max(1, life) + 2); p.u = b; send(sl, p); }
    /** Flesh and spines breaking up out of the ground at c over r (n tendrils). */
    public static void erupt(ServerLevel sl, Vec3 c, float r, int n, int life) { FxPacket p = pk(108, P_ERUPT, c, life); p.r = r; p.a0 = n; send(sl, p); }
    /** A cut along d at c: red streaks and a fleck of ichor. */
    public static void cut(ServerLevel sl, Vec3 c, Vec3 d, float size) { FxPacket p = pk(108, P_CUT, c, 6); p.d = d; p.r = size; send(sl, p); }
    /** A crushing blow on the ground at c: dust thrown out in a ring, chips of stone. */
    public static void shock(ServerLevel sl, Vec3 c, float r) { FxPacket p = pk(108, P_SHOCK, c, 8); p.r = r; send(sl, p); }
    /** The Frenzy on a player: veins of red light, steam, ichor dripping. */
    public static void frenzy(ServerLevel sl, Entity e, int life) { FxPacket p = pk(108, P_FRENZY, e.position(), life); p.v = new Vec3(e.getId(), 0, 0); send(sl, p); }
    /** A puff of bone dust out of the Spine Launcher's barrel. */
    public static void puff(ServerLevel sl, Vec3 c, Vec3 d) { FxPacket p = pk(108, P_PUFF, c, 4); p.d = d; send(sl, p); }
    /** Sparks and bone flecks off the Bulwark. */
    public static void sparks(ServerLevel sl, Vec3 c) { FxPacket p = pk(108, P_SPARKS, c, 4); send(sl, p); }

    // ================================================================== the Hunger Blade (shape 109); path 0 jaw, 1 bone, 2 crystal, 3 shadow, 4 flame
    /** The blade tearing out of the book (out) or sinking back into it, on a player. */
    public static void draw(ServerLevel sl, Entity e, int path, boolean out) { FxPacket p = pk(109, H_DRAW, e.position(), out ? 14 : 8); p.v = new Vec3(e.getId(), 0, 0); p.a0 = path; p.r = out ? 1 : 0.5f; send(sl, p); }
    /** A bite: two jaws of light closing on c, facing d (r = size). */
    public static void bite(ServerLevel sl, Vec3 c, Vec3 d, float r, int path) { FxPacket p = pk(109, H_BITE, c, 8); p.d = d; p.r = r; p.a0 = path; send(sl, p); }
    /** What the blade feeds on: red wisps drawn out of c into an entity. */
    public static void wisp(ServerLevel sl, Vec3 c, Entity to, int path) { FxPacket p = pk(109, H_WISP, c, 14); p.v = new Vec3(to.getId(), 0, 0); p.a0 = path; send(sl, p); }
    /** A burst in the path's own stuff at c (r = size, d = facing). */
    public static void burst(ServerLevel sl, Vec3 c, Vec3 d, float r, int path) { FxPacket p = pk(109, H_BURST, c, 8); p.d = d; p.r = r; p.a0 = path; send(sl, p); }
    /** The blade's hunger, on the player's hand for a second: 0 starved, 1 hungry, 2-3 fed. */
    public static void mood(ServerLevel sl, Entity e, int mood, int path) { FxPacket p = pk(109, H_MOOD, e.position(), 21); p.v = new Vec3(e.getId(), 0, 0); p.a0 = mood; p.r = path; send(sl, p); }
    /** Dark wisps behind a thrown blade (an entity). */
    public static void trail(ServerLevel sl, Entity e, int path, int life) { FxPacket p = pk(109, H_TRAIL, e.position(), life); p.v = new Vec3(e.getId(), 0, 0); p.a0 = path; send(sl, p); }
}
