package com.ironspellgrimoire.server.core;

import com.ironspellgrimoire.server.progression.*;

import com.ironspellgrimoire.IronSpellGrimoire;
import com.ironspellgrimoire.network.AddonNetwork;
import com.ironspellgrimoire.network.FxPacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * The grimoires a mage has come across, for the Codex (client/CodexScreen shows only these - the rest are "???"): any
 * grimoire they've worn or carried, the one that chose them, and any they've seen another mage wear close by. Kept in
 * the player's persisted data ("isg_seen_books", one bit per GrimoireMastery.BOOKS index) and sent to the client as
 * FxPacket shape 107 (id = the low 32 bits, life = the high 32).
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class CodexSeen {
    private CodexSeen() {}

    public static final String KEY = "isg_seen_books";

    private static CompoundTag persisted(Player p) {
        CompoundTag all = p.getPersistentData();
        if (!all.contains(Player.PERSISTED_NBT_TAG)) all.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return all.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static long seen(Player p) { return persisted(p).getLong(KEY); }

    private static long bit(ItemStack s) {
        if (s == null || s.isEmpty()) return 0;
        GrimoireMastery.Book b = GrimoireMastery.bookOf(s);
        int i = b == null ? -1 : GrimoireMastery.BOOKS.indexOf(b);
        return i >= 0 && i < 64 ? 1L << i : 0;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 40 != 13) return;
        long was = seen(p), now = was;
        now |= bit(io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p));
        for (ItemStack s : p.getInventory().items) now |= bit(s);
        now |= bit(p.getOffhandItem());
        int chosen = GrimoireCeremony.chosen(p);
        if (chosen >= 0 && chosen < 64) now |= 1L << chosen;
        for (ServerPlayer o : p.serverLevel().players())
            if (o != p && o.distanceToSqr(p) < 16 * 16) now |= bit(io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(o));
        if (now != was) { persisted(p).putLong(KEY, now); sync(p); }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) sync(p); }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone e) {
        long old = e.getOriginal().getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getLong(KEY);
        if (old != 0) persisted(e.getEntity()).putLong(KEY, old | seen(e.getEntity()));
    }

    public static void sync(ServerPlayer p) {
        long m = seen(p);
        FxPacket k = new FxPacket();
        k.shape = 107; k.id = (int) m; k.life = (int) (m >>> 32);
        AddonNetwork.send(PacketDistributor.PLAYER.with(() -> p), k);
    }

    /** Test / screenshot hook. */
    public static void testSet(ServerPlayer p, long mask) { persisted(p).putLong(KEY, mask); sync(p); }
}
