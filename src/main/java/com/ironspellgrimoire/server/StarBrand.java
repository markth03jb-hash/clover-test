package com.ironspellgrimoire.server;

import static com.ironspellgrimoire.server.FxUtil.*;
import com.ironspellgrimoire.IronSpellGrimoire;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The star in the Brand (ASHFALL Arc IV). With Brand III burning:
 * <ul>
 *   <li><b>Star Spark</b>: a spell hit sets a star mark over what it hit (one on each foe at a time). 2 s later it bursts
 *       for 3 (4 once Starborn wakes).</li>
 *   <li><b>Flare Step</b> (from Arc IV ch3): sneak and press X - you blink 8 blocks where you look, leaving a streak of
 *       white fire. 6 s between.</li>
 * </ul>
 * Both work with every grimoire: nothing here touches a spell list.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class StarBrand {
    private StarBrand() {}

    public static final int MARK_DELAY = 40, STEP_CD = 120;
    public static final float MARK_DMG = 3f, MARK_DMG_V = 4f;
    public static final double STEP = 8;

    private static final Map<UUID, Long> MARKED = new HashMap<>();   // foe -> when its mark bursts
    private static final Map<UUID, Long> STEPPED = new HashMap<>();

    /** Flare Step is the party's from chapter 3 of Arc IV (or any later arc). */
    static boolean hasStep(ServerPlayer p) {
        Story.Party pt = Story.partyOf(p);
        return Story.brand(p) >= 4 || pt != null && pt.flag("flareStep");
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p || !(e.getSource() instanceof io.redspace.ironsspellbooks.damage.SpellDamageSource)) return;
        if (Story.brand(p) < 3 || !Brand.burning(p)) return;
        mark(p, e.getEntity());
    }

    /** A star mark on t (if it hasn't one already); it bursts in 2 s. */
    static boolean mark(ServerPlayer p, LivingEntity t) {
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        Long until = MARKED.get(t.getUUID());
        if (until != null && until > now) return false;
        MARKED.put(t.getUUID(), now + MARK_DELAY);
        Stars.show(sl, t.position().add(0, t.getBbHeight() + 0.5, 0), MARK_DELAY, false);
        final float dmg = Story.brand(p) >= 5 ? MARK_DMG_V : MARK_DMG;
        AstaFx.later(MARK_DELAY, () -> {
            MARKED.remove(t.getUUID());
            if (!t.isAlive() || !alive(p)) return;
            Vec3 c = t.position().add(0, t.getBbHeight() * 0.6, 0);
            Stars.burst(sl, c, 0.8f);
            FxSend.ring(sl, Fx.FIRE, c, 0.2f, 1.2f, 0.05f, 8);
            t.invulnerableTime = 0;
            t.hurt(p.damageSources().indirectMagic(p, p), dmg);
        });
        return true;
    }

    static void flareStep(ServerPlayer p) {
        if (!hasStep(p)) { p.displayClientMessage(Component.literal("The star in your arm stirs - but won't carry you yet.").withStyle(ChatFormatting.GRAY), true); return; }
        ServerLevel sl = p.serverLevel();
        long now = sl.getGameTime();
        long ready = STEPPED.getOrDefault(p.getUUID(), 0L);
        if (now < ready) { p.displayClientMessage(Component.literal("Flare Step: " + (ready - now + 19) / 20 + " s").withStyle(ChatFormatting.GRAY), true); return; }
        Vec3 eye = p.getEyePosition();
        Vec3 hit = clip(sl, p, eye, eye.add(p.getLookAngle().scale(STEP)));
        Vec3 to = hit.subtract(p.getLookAngle().scale(0.6)).add(0, -p.getEyeHeight(), 0);
        Vec3 safe = SpaceFx.safe(sl, to, p);
        if (safe == null) safe = to;
        STEPPED.put(p.getUUID(), now + STEP_CD);
        Vec3 from = p.position();
        FxSend.trail(sl, Fx.FIRE, from.add(0, 1, 0), safe.add(0, 1, 0), 0.25f, 8);
        Stars.step(sl, from, safe);
        p.teleportTo(sl, safe.x, safe.y, safe.z, p.getYRot(), p.getXRot());
        p.resetFallDistance();
        Stars.burst(sl, safe.add(0, 1, 0), 0.8f);
        sl.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.8f);
    }

    /** Test hooks. */
    static void testReset(ServerPlayer p) { STEPPED.remove(p.getUUID()); }
    static boolean testMarked(LivingEntity t) { return MARKED.containsKey(t.getUUID()); }
}
