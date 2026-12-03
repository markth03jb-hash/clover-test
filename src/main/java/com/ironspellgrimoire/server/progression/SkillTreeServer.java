package com.ironspellgrimoire.server.progression;

import com.ironspellgrimoire.server.grimoire.*;

import com.ironspellgrimoire.network.FxPacket;
import com.ironspellgrimoire.registry.AddonBlocks;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * What's left of the old Mana Tree's server side: the grimoire screen's packet (network/TreePackets) now only carries
 * a Blood Grimoire spell's path choice (actions 11 and 12, server/BloodPaths). The Mana Tree itself is gone; any book
 * still holding its old nodes and stat bonuses is cleaned on sight (strip).
 */
public final class SkillTreeServer {
    private SkillTreeServer() {}

    /** The grimoire the book screen is about: the equipped one, else the one in hand, else the first in the inventory. */
    public static ItemStack findBook(ServerPlayer p) { return findBook(p, -1); }

    /** ... of grimoire {@code want} (GrimoireMastery.BOOKS index; -1 = any). */
    public static ItemStack findBook(ServerPlayer p, int want) {
        ItemStack eq = Utils.getPlayerSpellbookStack(p);
        if (ok(eq, want)) return eq;
        for (ItemStack s : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) if (ok(s, want)) return s;
        for (ItemStack s : p.getInventory().items) if (ok(s, want)) return s;
        return ItemStack.EMPTY;
    }

    private static boolean ok(ItemStack s, int want) {
        if (s == null || s.isEmpty()) return false;
        GrimoireMastery.Book b = GrimoireMastery.bookOf(s);
        int i = b == null ? -1 : GrimoireMastery.BOOKS.indexOf(b);
        return i >= 0 && (want < 0 || i == want);
    }

    public static void act(ServerPlayer p, int action, String id) {
        int at = id.lastIndexOf('@');   // "id@book": which grimoire the screen was showing
        if (at >= 0) id = id.substring(0, at);
        if (action == 11 || action == 12) BloodPaths.choose(p, id, action - 10);   // a Blood Grimoire spell's path
    }

    private static final java.util.Set<java.util.UUID> OLD_TREE = new java.util.HashSet<>();
    static { for (int i = 1; i <= 9; i++) OLD_TREE.add(java.util.UUID.fromString(String.format("5e1d7700-0000-4000-8000-%012x", i))); }

    /** The old Mana Tree's leavings on a book - its learned nodes and the stat bonuses they put on it - taken off. */
    public static void strip(ItemStack book) {
        if (book == null || !book.hasTag()) return;
        var tag = book.getTag();
        tag.remove("Tree");
        tag.remove("TreeResets");
        if (tag.contains("CurioAttributeModifiers", net.minecraft.nbt.Tag.TAG_LIST))
            tag.getList("CurioAttributeModifiers", net.minecraft.nbt.Tag.TAG_COMPOUND).removeIf(t -> t instanceof net.minecraft.nbt.CompoundTag ct && ct.hasUUID("UUID") && OLD_TREE.contains(ct.getUUID("UUID")));
    }
}
