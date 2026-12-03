package com.ironspellgrimoire.server.grimoire;

import com.ironspellgrimoire.server.progression.*;
import com.ironspellgrimoire.server.rift.*;

import com.ironspellgrimoire.IronSpellGrimoire;
import com.ironspellgrimoire.registry.AddonItemRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The Treasure Grimoire's relics: six named treasures, each changing one page, set into the book's relic slots (the
 * Vault tree's Relics branch opens up to three). They're rare: a boss you fell with the Treasure Grimoire worn has a 25%
 * chance to drop one, a chest you open in the Rift 5% (twice that with Collector's Eye, which also makes a dropped relic
 * glitter so you see it). Right-click a relic with the book worn to set it; click it in the tree's side panel to take it
 * back. A book that loses slots (Unlearn All) hands back the relics it no longer has room for.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class VaultRelics {
    private VaultRelics() {}

    public static final String TWIN_HEAD = "relic_twin_head", DRAG_HOOK = "relic_drag_hook", MIRROR_PLATE = "relic_mirror_plate",
            HUNTING_NEEDLE = "relic_hunting_needle", STORM_DIADEM = "relic_storm_diadem", KEY_SPLINTER = "relic_key_splinter";
    public static final String[] ALL = {TWIN_HEAD, DRAG_HOOK, MIRROR_PLATE, HUNTING_NEEDLE, STORM_DIADEM, KEY_SPLINTER};
    public static final String TAG = "VaultRelics";

    public static Item item(String id) {
        return switch (id) {
            case TWIN_HEAD -> AddonItemRegistry.RELIC_TWIN_HEAD.get();
            case DRAG_HOOK -> AddonItemRegistry.RELIC_DRAG_HOOK.get();
            case MIRROR_PLATE -> AddonItemRegistry.RELIC_MIRROR_PLATE.get();
            case HUNTING_NEEDLE -> AddonItemRegistry.RELIC_HUNTING_NEEDLE.get();
            case STORM_DIADEM -> AddonItemRegistry.RELIC_STORM_DIADEM.get();
            default -> AddonItemRegistry.RELIC_KEY_SPLINTER.get();
        };
    }

    /** The relics set in this player's worn Treasure Grimoire. */
    public static List<String> set(ServerPlayer p) {
        ItemStack b = BookTree.book(p);
        List<String> out = new ArrayList<>();
        if (BookTree.kind(b) != BookTree.TREASURE || !b.hasTag()) return out;
        ListTag l = b.getTag().getList(TAG, Tag.TAG_STRING);
        for (int i = 0; i < l.size(); i++) out.add(l.getString(i));
        return out;
    }

    public static boolean has(ServerPlayer p, String id) { return set(p).contains(id); }

    /** How many slots the Relics branch has opened (0-3). */
    public static int slots(ServerPlayer p) {
        if (BookTree.kind(p) != BookTree.TREASURE) return 0;
        return (BookTree.rank(p, "r1") > 0 ? 1 : 0) + (BookTree.rank(p, "r3") > 0 ? 1 : 0) + (BookTree.rank(p, "r4") > 0 ? 1 : 0);
    }

    private static void save(ServerPlayer p, List<String> ids) {
        ItemStack b = BookTree.book(p);
        ListTag l = new ListTag();
        for (String s : ids) l.add(StringTag.valueOf(s));
        b.getOrCreateTag().put(TAG, l);
    }

    /** Right-clicked with a relic in hand: set it in a free slot. */
    public static boolean setIn(ServerPlayer p, ItemStack relic, String id) {
        if (BookTree.kind(p) != BookTree.TREASURE) { p.displayClientMessage(Component.literal("Wear the Treasure Grimoire to set a relic in it.").withStyle(ChatFormatting.GRAY), true); return false; }
        List<String> ids = set(p);
        if (ids.contains(id)) { p.displayClientMessage(Component.literal("That relic is already set in your grimoire.").withStyle(ChatFormatting.GRAY), true); return false; }
        if (ids.size() >= slots(p)) {
            p.displayClientMessage(Component.literal(slots(p) == 0 ? "Your grimoire has no relic slots yet - the Vault tree's Relics branch opens them." : "Every relic slot is full - take one out in the Vault tree.").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        ids.add(id);
        save(p, ids);
        relic.shrink(1);
        ServerLevel sl = p.serverLevel();
        TreasureFx.portal(sl, p.position().add(0, 1.2, 0), p.getLookAngle(), 0.7f, 14);
        sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 0.8f);
        p.displayClientMessage(Component.literal("The vault takes the " + new ItemStack(item(id)).getHoverName().getString() + ".").withStyle(ChatFormatting.GOLD), true);
        BookTree.sync(p, false);
        return true;
    }

    /** Clicked in the tree's side panel: take the relic in that slot back out. */
    public static void takeOut(ServerPlayer p, int slot) {
        List<String> ids = set(p);
        if (slot < 0 || slot >= ids.size()) return;
        String id = ids.remove(slot);
        save(p, ids);
        give(p, id);
        BookTree.sync(p, true);
    }

    private static void give(ServerPlayer p, String id) {
        ItemStack s = new ItemStack(item(id));
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    /** What the side panel shows: slots open, then each set relic's index in ALL (-1 none). */
    public static int[] panel(ServerPlayer p) {
        List<String> ids = set(p);
        int[] out = new int[4];
        out[0] = slots(p);
        for (int i = 0; i < 3; i++) out[i + 1] = i < ids.size() ? java.util.Arrays.asList(ALL).indexOf(ids.get(i)) : -1;
        return out;
    }

    // ================================================================== finding them
    private static float chance(ServerPlayer p, float base) { return base * (BookTree.rank(p, "r2") > 0 ? 2f : 1f); }

    private static void drop(ServerPlayer p, ServerLevel sl, Vec3 at) {
        String id = ALL[sl.random.nextInt(ALL.length)];
        ItemEntity e = new ItemEntity(sl, at.x, at.y, at.z, new ItemStack(item(id)));
        e.setDefaultPickUpDelay();
        sl.addFreshEntity(e);
        if (BookTree.rank(p, "r2") > 0) EdgeTrees.fx(sl, 24, at, Vec3.ZERO, 0.8f, 600, e.getId());   // Collector's Eye: it glitters
        p.displayClientMessage(Component.literal("A relic of the vault!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
        sl.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1.2f);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || BookTree.kind(p) != BookTree.TREASURE) return;
        LivingEntity t = e.getEntity();
        if (t == p || !IceFx.boss(t)) return;
        if (p.getRandom().nextFloat() < chance(p, 0.25f)) drop(p, p.serverLevel(), t.position().add(0, 0.5, 0));
    }

    /** A chest in the Rift, opened the first time by someone wearing the Treasure Grimoire. */
    @SubscribeEvent
    public static void onChest(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level().dimension() != Rifts.RIFT || BookTree.kind(p) != BookTree.TREASURE) return;
        if (!(p.level().getBlockEntity(e.getPos()) instanceof ChestBlockEntity chest)) return;
        if (chest.getPersistentData().getBoolean("isg_relic_rolled")) return;
        chest.getPersistentData().putBoolean("isg_relic_rolled", true);
        chest.setChanged();
        if (p.getRandom().nextFloat() >= chance(p, 0.05f)) return;
        String id = ALL[p.getRandom().nextInt(ALL.length)];
        for (int i = 0; i < chest.getContainerSize(); i++) {
            if (chest.getItem(i).isEmpty()) {
                chest.setItem(i, new ItemStack(item(id)));
                p.displayClientMessage(Component.literal("Something in this chest answers your grimoire...").withStyle(ChatFormatting.GOLD), true);
                return;
            }
        }
    }

    /** A book that lost slots (Unlearn All) hands back the relics it has no room for. */
    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 40 != 7) return;
        List<String> ids = set(p);
        int room = slots(p);
        if (ids.size() <= room || BookTree.kind(p) != BookTree.TREASURE) return;
        while (ids.size() > room) give(p, ids.remove(ids.size() - 1));
        save(p, ids);
        p.displayClientMessage(Component.literal("Your grimoire has fewer relic slots now - it gave the rest back.").withStyle(ChatFormatting.GRAY), true);
    }

    /** Test hook: set these relics in the book directly. */
    public static void testPut(ItemStack b, String... ids) {
        ListTag l = new ListTag();
        for (String s : ids) l.add(StringTag.valueOf(s));
        b.getOrCreateTag().put(TAG, l);
    }

    /** Hoarder's Curse / Travelling Light count these. */
    public static int count(ServerPlayer p) { return set(p).size(); }
}
