package com.ironspellgrimoire.server.stellar;

import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.progression.*;
import com.ironspellgrimoire.server.rift.*;

import com.ironspellgrimoire.IronSpellGrimoire;
import com.ironspellgrimoire.registry.AddonEntities;
import com.ironspellgrimoire.registry.AddonItemRegistry;
import com.ironspellgrimoire.registry.AddonSpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellSlot;
import io.redspace.ironsspellbooks.api.util.Utils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

/**
 * The Wind Grimoire's Stellar Half: its second side, of star magic.
 * <ul>
 *   <li>At Wind mastery 6 the book shows sealed pages (a line in chat, the tooltip, the Codex). Tap G twice with it and
 *       the pages pull you into the Rift (Rifts.startStellar), where your Star Double waits in the Hall of Mirrors.
 *       Beat it and the Stellar side opens.</li>
 *   <li>Then a tap of G flips the book: Gale (the wind pages) to Stellar (the six Star pages) and back - like the Masked
 *       Twins' swap. Flip cooldown 3 s; each side's pages keep their own cooldowns. Holding G is still the tree wheel.</li>
 * </ul>
 * Book NBT: "isg_stellar" 1 = the Stellar side is open; "isg_side" 1 = the Stellar side is up (the book's model and
 * the wheel's theme follow it: client/StellarClient).
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class StellarSide {
    private StellarSide() {}

    public static final String OPEN = "isg_stellar", SIDE = "isg_side", HINT = "isg_stellar_hint";
    public static final int UNSEAL_LEVEL = 6, FLIP_CD = 60;
    private static final Map<UUID, Long> FLIP = new HashMap<>(), CALL = new HashMap<>();

    public static boolean isWind(ItemStack s) { return s != null && !s.isEmpty() && s.is(AddonItemRegistry.WIND_GRIMOIRE.get()); }
    public static boolean open(ItemStack s) { return isWind(s) && s.getTag() != null && s.getTag().getInt(OPEN) == 1; }
    public static boolean stellar(ItemStack s) { return open(s) && s.getTag().getInt(SIDE) == 1; }

    public static ItemStack book(ServerPlayer p) {
        ItemStack s = Utils.getPlayerSpellbookStack(p);
        return isWind(s) ? s : null;
    }

    /** Whether {@code p} has the Stellar side up right now. */
    public static boolean stellar(ServerPlayer p) { ItemStack b = book(p); return b != null && stellar(b); }

    /**
     * A tap of G with the Wind Grimoire. Returns true when it was for the Stellar Half (a flip, or the sealed pages
     * calling), false when the tap should do what it always did (open the tree).
     */
    public static boolean tap(ServerPlayer p) {
        ItemStack b = book(p);
        if (b == null) return false;
        if (open(b)) {
            if (TwinSky.in(p)) { p.displayClientMessage(Component.literal("Both skies are open - the book won't turn now").withStyle(ChatFormatting.GRAY), true); return true; }
            if (!TwinSky.tap(p, b)) flip(p, b);
            return true;
        }
        if (GrimoireMastery.level(b) < UNSEAL_LEVEL) return false;
        long now = p.level().getGameTime();
        Long armed = CALL.get(p.getUUID());
        if (armed != null && now - armed <= 60) {
            CALL.remove(p.getUUID());
            Rifts.startStellar(p);
            return true;
        }
        CALL.put(p.getUUID(), now);
        p.displayClientMessage(Component.literal("The sealed pages stir... tap G again to follow them into the Rift.").withStyle(ChatFormatting.GOLD), true);
        Stars.burst(p.serverLevel(), p.position().add(0, 1.4, 0), 0.8f);
        return true;
    }

    /** Turns the book over: Gale <-> Stellar. */
    public static void flip(ServerPlayer p, ItemStack b) {
        long now = p.level().getGameTime();
        long ready = FLIP.getOrDefault(p.getUUID(), 0L);
        if (now < ready) {
            p.displayClientMessage(Component.literal("The book turns again in " + (ready - now + 19) / 20 + " s").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        FLIP.put(p.getUUID(), now + FLIP_CD);
        StellarCombos.flipped(p);
        boolean toStellar = !stellar(b);
        setSide(b, toStellar);
        SkyBlades.flipped(p, toStellar);
        ServerLevel sl = p.serverLevel();
        Vec3 c = p.position().add(0, 1.1, 0);
        if (toStellar) {
            Stars.burst(sl, c, 1.6f);
            FxSend.ring(sl, Fx.GOLD, p.position().add(0, 0.1, 0), 0.3f, 2.6f, 0.06f, 12);
            sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.4f, 1.4f);
        } else {
            FxSend.ring(sl, Fx.WIND, p.position().add(0, 0.1, 0), 0.3f, 2.6f, 0.06f, 12);
            sl.playSound(null, p.blockPosition(), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.5f, 1.8f);
        }
        p.displayClientMessage(Component.literal(toStellar ? "Stellar side" : "Gale side").withStyle(toStellar ? ChatFormatting.GOLD : ChatFormatting.GREEN), true);
    }

    /** Sets the side up and swaps the pages: each side's own pages, and any page that is neither (an Awakening's) on both. */
    public static void setSide(ItemStack b, boolean toStellar) {
        b.getOrCreateTag().putInt(SIDE, toStellar ? 1 : 0);
        if (!ISpellContainer.isSpellContainer(b)) return;
        try {
            ISpellContainer c = ISpellContainer.get(b);
            Set<ResourceLocation> wind = ids(AddonSpellRegistry.WIND_SPELLS), star = ids(AddonSpellRegistry.STELLAR_SPELLS);
            List<SpellSlot> extra = new ArrayList<>();
            for (SpellSlot sl : c.getAllSpells()) {
                if (sl == null || sl.getSpell() == null) continue;
                ResourceLocation id = sl.getSpell().getSpellResource();
                if (!wind.contains(id) && !star.contains(id) && !"none".equals(id.getPath())) extra.add(sl);
            }
            List<RegistryObject<AbstractSpell>> want = toStellar ? AddonSpellRegistry.STELLAR_SPELLS : AddonSpellRegistry.WIND_SPELLS;
            ISpellContainer fresh = ISpellContainer.create(Math.max(c.getMaxSpellCount(), want.size() + extra.size()), c.isSpellWheel(), c.mustEquip());
            for (RegistryObject<AbstractSpell> ro : want) fresh.addSpell(ro.get(), 1, true, b);
            for (SpellSlot sl : extra) fresh.addSpell(sl.getSpell(), sl.getLevel(), sl.isLocked(), b);
            fresh.save(b);
        } catch (Throwable ignored) { }
    }

    private static Set<ResourceLocation> ids(List<RegistryObject<AbstractSpell>> l) {
        Set<ResourceLocation> s = new HashSet<>();
        for (RegistryObject<AbstractSpell> ro : l) s.add(ro.get().getSpellResource());
        return s;
    }

    /** The Star Double fell: the Stellar side opens. */
    public static void unlock(ServerPlayer p) {
        ItemStack b = book(p);
        if (b == null) for (ItemStack s : p.getInventory().items) if (isWind(s)) { b = s; break; }
        if (b == null) return;
        b.getOrCreateTag().putInt(OPEN, 1);
        ServerLevel sl = p.serverLevel();
        Stars.burst(sl, p.position().add(0, 1.4, 0), 4f);
        FxSend.impactFrame(sl, p.position().add(0, 1.4, 0), 4, FxSend.FRAME_GOLD, 30);
        sl.playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1.2f);
        p.sendSystemMessage(Component.literal("THE STELLAR HALF OPENS").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        p.sendSystemMessage(Component.literal("  Tap G to turn the Wind Grimoire over: Gale by day, Stellar by night - six Star pages wait on its other side.").withStyle(ChatFormatting.GRAY));
    }

    /** The chapter's foe: the Star Double, in the Hall of Mirrors. */
    public static void spawnDouble(ServerLevel sl, Rifts.Rift r, int idx, Rifts.Room room) {
        Vec3 c = r.centre(room);
        var m = AddonEntities.STAR_DOUBLE.get().create(sl);
        if (m == null) return;
        m.moveTo(c.x, Rifts.Y, c.z + 6, 180, 0);
        try {
            UUID o = UUID.fromString(r.owner);
            m.setOwner(o);
            ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(o);
            if (owner != null) m.setBarName(Component.literal(owner.getGameProfile().getName() + "'s Star Double"));
        } catch (IllegalArgumentException ignored) {}
        sl.addFreshEntity(m);
        r.mobs.computeIfAbsent(idx, k -> new ArrayList<>()).add(m.getUUID());
        Stars.burst(sl, m.position().add(0, 1.4, 0), 3f);
        FxSend.impactFrame(sl, m.position().add(0, 1.5, 0), 4, FxSend.FRAME_GOLD, 30);
        sl.playSound(null, m.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 1.6f, 0.8f);
    }

    /** At Wind mastery 6 the sealed pages make themselves known (once). */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 100 != 37) return;
        ItemStack b = book(p);
        if (b == null || open(b) || b.getOrCreateTag().getBoolean(HINT) || GrimoireMastery.level(b) < UNSEAL_LEVEL) return;
        b.getOrCreateTag().putBoolean(HINT, true);
        p.sendSystemMessage(Component.literal("Your Wind Grimoire's back cover is cold, and full of stars. There are pages behind it - sealed.").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        p.sendSystemMessage(Component.literal("  Tap G twice with it to follow them.").withStyle(ChatFormatting.GRAY));
    }

    /** Test hooks. */
    public static void testOpen(ItemStack b, boolean open) { b.getOrCreateTag().putInt(OPEN, open ? 1 : 0); if (!open) setSide(b, false); }
    public static void testClearCd(ServerPlayer p) { FLIP.remove(p.getUUID()); CALL.remove(p.getUUID()); }
}
