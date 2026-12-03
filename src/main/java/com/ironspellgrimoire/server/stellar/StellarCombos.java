package com.ironspellgrimoire.server.stellar;

import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.progression.*;

import static com.ironspellgrimoire.server.fx.FxUtil.*;
import com.ironspellgrimoire.IronSpellGrimoire;
import com.ironspellgrimoire.network.FxPacket;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Wind + Star: what the Wind Grimoire's two sides do together.
 * <ul>
 *   <li>Star wind: a Wind Blade Shower blade that passes a star carries it off - it bursts into three star blades
 *       (each half the blade's harm) at whatever is nearest.</li>
 *   <li>Gale Constellation: Wind's Mana Zone with four or more stars out - each blade it sends also flies from every star.</li>
 *   <li>Stellar Spirit Dive: once the Stellar Half is open, Spirit Dive's wings shed star dust and leave a star behind
 *       every 2 s you fly - a constellation drawn by moving.</li>
 *   <li>Flip combo: a Gale page, a flip, and Star Seed within 2 s - its stars shoot at once, the first shot x1.5.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class StellarCombos {
    private StellarCombos() {}

    public static final int FLIP_WINDOW = 40, DIVE_STAR_EVERY = 40;
    /** player -> {last Gale page cast, last flip} (game time). */
    private static final Map<UUID, long[]> LAST = new HashMap<>();

    public static long[] last(ServerPlayer p) { return LAST.computeIfAbsent(p.getUUID(), k -> new long[]{-999, -999}); }

    /** A Wind page was cast (spells/WindSpell). */
    public static void cast(ServerPlayer p, String id) {
        if (SkyTrees.WIND_PAGES.contains(id) && !isStar(id)) last(p)[0] = p.level().getGameTime();
    }

    public static boolean isStar(String id) { return id.startsWith("star_") || id.equals("fixed_star") || id.equals("linked_sky") || id.equals("collapse_point") || id.equals("stellar_crown"); }

    /** The book was turned over (StellarSide). */
    public static void flipped(ServerPlayer p) { last(p)[1] = p.level().getGameTime(); }

    /** A Gale page, a flip, and now a Star page - all inside 2 s. Spent when it answers yes. */
    public static boolean flipCombo(ServerPlayer p) {
        long[] l = last(p);
        long now = p.level().getGameTime();
        boolean yes = l[1] >= l[0] && l[1] - l[0] <= FLIP_WINDOW && now - l[1] <= FLIP_WINDOW;
        if (yes) { l[0] = -999; Stars.burst(p.serverLevel(), p.position().add(0, 1.4, 0), 1.4f); }
        return yes;
    }

    /** Star wind: a blade at {@code pos} passing one of its caster's stars splits there into three star blades. True if it did. */
    public static boolean starBlade(ServerPlayer p, ServerLevel sl, Vec3 pos, Vec3 dir, LivingEntity mark, float dmg) {
        for (Stars.Star s : Stars.of(p.getUUID())) {
            if (s.pos.distanceTo(pos) > 1.5) continue;
            Vec3 rt = rightOf(dir);
            Vec3 aim = mark != null && mark.isAlive() ? mid(mark) : s.pos.add(dir.scale(12));
            Stars.burst(sl, s.pos, 0.9f);
            for (int k = -1; k <= 1; k++) StarPages.lance(p, sl, s.pos, aim.add(rt.scale(k * 2.0)), dmg * 0.5f, "wind_blade_shower");
            return true;
        }
        return false;
    }

    /** Gale Constellation: with 4+ stars out, a Mana Zone blade at {@code t} also flies from every star. */
    public static boolean galeConstellation(ServerPlayer p) { return Stars.count(p.getUUID()) >= 4; }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !WindFx.diving(p)) return;
        ItemStack b = StellarSide.book(p);
        if (b == null || !StellarSide.open(b)) return;
        ServerLevel sl = p.serverLevel();
        if (p.tickCount % 3 == 0) {   // star dust shimmering off the wings
            FxPacket k = Stars.pk(8);
            k.c = p.position().add(0, 1.3, 0); k.d = p.getLookAngle(); k.life = 1;
            FxSend.sendNear(sl, k.c, k);
        }
        if (!p.onGround() && p.tickCount % DIVE_STAR_EVERY == 0)
            Stars.place(sl, p.getUUID(), p.position().add(0, 0.9, 0).subtract(p.getLookAngle().scale(0.8)), StarPages.life(p), false, StarPages.max(p)).power = 2.5f;
    }

    /** Test hooks. */
    public static void testClear(ServerPlayer p) { LAST.remove(p.getUUID()); }
}
