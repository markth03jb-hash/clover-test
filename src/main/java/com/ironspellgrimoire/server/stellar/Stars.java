package com.ironspellgrimoire.server.stellar;

import com.ironspellgrimoire.server.fx.*;

import com.ironspellgrimoire.IronSpellGrimoire;
import com.ironspellgrimoire.network.FxPacket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Stars (the Wind Grimoire's Stellar Half): small white-gold points of light that Star pages place in the world and then
 * use. Each belongs to someone (a player, or the Star Double), lasts a while, and goes out on its own; placing one past
 * the owner's limit puts out their oldest. Kept here on the server; drawn by client/StarFxClient (FxPacket shape 111).
 * <p>Packets (shape 111, kind in h): 0 a star (c, r size, life, id; a0 1 = a big one), 1 a star goes out (id), 2 a
 * constellation line (c to d, r width, life), 3 a lance (c to d), 4 a small shot of light (c to d), 5 a burst (c, r),
 * 6 a star glides to d over life ticks (id), 7 a star-step flash (c to d).
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class Stars {
    private Stars() {}

    public static final byte SHAPE = 111;

    public static final class Star {
        public final int id;
        public Vec3 pos;
        public long until, born;
        public final boolean big;
        public float power = 1f;   // its own shots' strength
        public boolean boost;   // its next shot x1.5 (the flip combo)
        public long nextShot;
        public final ServerLevel sl;
        public Star(int id, ServerLevel sl, Vec3 pos, long born, long until, boolean big) { this.id = id; this.sl = sl; this.pos = pos; this.born = born; this.until = until; this.big = big; }
        public ServerLevel level() { return sl; }
    }

    private static final Map<UUID, List<Star>> OUT = new HashMap<>();
    private static int nextId = 1;

    /** The owner's stars that are still out (oldest first). */
    public static List<Star> of(UUID owner) {
        List<Star> l = OUT.get(owner);
        return l == null ? List.of() : l;
    }

    public static int count(UUID owner) { return of(owner).size(); }

    /** Places a star; past {@code max} the oldest goes out first. */
    public static Star place(ServerLevel sl, UUID owner, Vec3 at, int life, boolean big, int max) {
        List<Star> l = OUT.computeIfAbsent(owner, k -> new ArrayList<>());
        while (l.size() >= Math.max(1, max)) out(l.remove(0));
        long now = sl.getGameTime();
        Star s = new Star(nextId++, sl, at, now, now + life, big);
        l.add(s);
        FxPacket k = pk(0);
        k.c = at; k.r = big ? 0.9f : 0.45f; k.life = life; k.id = s.id; k.a0 = big ? 1 : 0;
        FxSend.sendNear(sl, at, k);
        return s;
    }

    /** Puts one star out (it fades). */
    /** A star to look at only (not anyone's - nothing can use it): Polar Night's ring. */
    public static void show(ServerLevel sl, Vec3 at, int life, boolean big) {
        FxPacket k = pk(0);
        k.c = at; k.r = big ? 0.9f : 0.45f; k.life = life; k.id = nextId++; k.a0 = big ? 1 : 0;
        FxSend.sendNear(sl, at, k);
    }

    public static void remove(UUID owner, Star s) {
        List<Star> l = OUT.get(owner);
        if (l != null && l.remove(s)) out(s);
    }

    /** Puts all of the owner's stars out. */
    public static void clear(UUID owner) {
        List<Star> l = OUT.remove(owner);
        if (l != null) for (Star s : l) out(s);
    }

    /** Moves a star (it glides there over {@code ticks}). */
    public static void move(Star s, Vec3 to, int ticks) {
        FxPacket k = pk(6);
        k.id = s.id; k.c = s.pos; k.d = to; k.life = Math.max(1, ticks);
        FxSend.sendNear(s.sl, to, k);
        s.pos = to;
    }

    private static void out(Star s) {
        FxPacket k = pk(1);
        k.id = s.id; k.c = s.pos;
        FxSend.sendNear(s.sl, s.pos, k);
    }

    public static FxPacket pk(int kind) {
        FxPacket k = new FxPacket();
        k.shape = SHAPE;
        k.h = kind;
        return k;
    }

    /** A line of pale light between two points (a constellation line). */
    public static void line(ServerLevel sl, Vec3 a, Vec3 b, float width, int life) {
        FxPacket k = pk(2); k.c = a; k.d = b; k.r = width; k.life = life;
        FxSend.sendNear(sl, a, k);
    }

    /** A star lance flying from a to b. */
    public static void lance(ServerLevel sl, Vec3 a, Vec3 b) {
        FxPacket k = pk(3); k.c = a; k.d = b; k.life = 10;
        FxSend.sendNear(sl, a, k);
    }

    /** A small shot of starlight from a to b. */
    public static void shot(ServerLevel sl, Vec3 a, Vec3 b) {
        FxPacket k = pk(4); k.c = a; k.d = b; k.life = 7;
        FxSend.sendNear(sl, a, k);
    }

    /** A burst of starlight. */
    public static void burst(ServerLevel sl, Vec3 c, float r) {
        FxPacket k = pk(5); k.c = c; k.r = r; k.life = 18;
        FxSend.sendNear(sl, c, k);
    }

    /** A star-step: a streak from where you were to where you are. */
    public static void step(ServerLevel sl, Vec3 a, Vec3 b) {
        FxPacket k = pk(7); k.c = a; k.d = b; k.life = 12;
        FxSend.sendNear(sl, a, k);
    }

    /** Stars go out when their time is up (or when their world is gone). */
    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || OUT.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, List<Star>>> it = OUT.entrySet().iterator(); it.hasNext(); ) {
            List<Star> l = it.next().getValue();
            for (Iterator<Star> si = l.iterator(); si.hasNext(); ) {
                Star s = si.next();
                if (s.sl.getGameTime() >= s.until) { si.remove(); out(s); }
            }
            if (l.isEmpty()) it.remove();
        }
    }

    @SubscribeEvent
    public static void onStop(ServerStoppingEvent e) { OUT.clear(); }

    /** Test hook. */
    public static void testClear() { OUT.clear(); }
}
