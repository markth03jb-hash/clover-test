package com.ironspellgrimoire.server.core;


import com.ironspellgrimoire.AddonConfig;
import com.ironspellgrimoire.IronSpellGrimoire;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import io.redspace.ironsspellbooks.api.util.Utils;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * A grimoire chooses its mage. The first player to wear one of this addon's grimoires in the spellbook slot is written
 * into it as its owner. From then on:
 * <ul>
 *   <li>anyone else who wears it can't cast from it ("it answers only to ..."); creative players are let through;</li>
 *   <li>lost on the ground for a minute, it returns to its owner if they're online;</li>
 *   <li>carried by another player for a minute (worn or in the pack), it slips away back to its owner.</li>
 * </ul>
 * A returning book goes into the owner's empty spellbook slot, else their inventory, else at their feet. Off with the
 * soulbound_grimoires setting.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class Soulbound {
    private Soulbound() {}

    public static final String OWNER = "isg_owner", OWNER_NAME = "isg_owner_name", AWAY = "isg_away_since";
    public static final int RETURN_TICKS = 1200;   // a minute

    public static UUID owner(ItemStack s) {
        CompoundTag t = s.getTag();
        return t != null && t.hasUUID(OWNER) ? t.getUUID(OWNER) : null;
    }

    public static void bind(ItemStack s, ServerPlayer p) {
        s.getOrCreateTag().putUUID(OWNER, p.getUUID());
        s.getOrCreateTag().putString(OWNER_NAME, p.getGameProfile().getName());
    }

    /** Whether p may use this book: unbound, theirs, or they're in creative. */
    public static boolean mayUse(ServerPlayer p, ItemStack s) {
        UUID o = owner(s);
        return o == null || o.equals(p.getUUID()) || p.isCreative() || !AddonConfig.soulbound();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPreCast(SpellPreCastEvent e) {
        if (!AddonConfig.soulbound() || !(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack b = Utils.getPlayerSpellbookStack(p);
        if (b == null || !KeepGrimoire.ours(b) || mayUse(p, b)) return;
        e.setCanceled(true);
        p.displayClientMessage(Component.literal("This grimoire answers only to " + b.getOrCreateTag().getString(OWNER_NAME) + ".").withStyle(ChatFormatting.DARK_PURPLE), true);
    }

    // ------------------------------------------------------------------ binding, and books carried off by others
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 40 != 0 || !AddonConfig.soulbound()) return;
        long now = p.level().getGameTime();
        CuriosApi.getCuriosInventory(p).ifPresent(h -> h.getStacksHandler("spellbook").ifPresent(sh -> {
            var st = sh.getStacks();
            for (int i = 0; i < st.getSlots(); i++) {
                ItemStack s = st.getStackInSlot(i);
                if (!KeepGrimoire.ours(s)) continue;
                if (owner(s) == null) { bind(s, p); continue; }   // the first to wear it
                if (stolen(p, s, now)) st.setStackInSlot(i, ItemStack.EMPTY);
            }
        }));
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (KeepGrimoire.ours(s) && owner(s) != null && stolen(p, s, now)) inv.setItem(i, ItemStack.EMPTY);
        }
    }

    /** p carries someone else's book: start (or check) its clock; true when it has gone home (so take it from p). */
    private static boolean stolen(ServerPlayer p, ItemStack s, long now) {
        UUID o = owner(s);
        CompoundTag t = s.getOrCreateTag();
        if (o.equals(p.getUUID()) || p.isCreative()) { t.remove(AWAY); return false; }
        if (!t.contains(AWAY)) { t.putLong(AWAY, now); return false; }
        if (now - t.getLong(AWAY) < RETURN_TICKS) return false;
        ServerPlayer home = p.server.getPlayerList().getPlayer(o);
        if (home == null || home.isDeadOrDying()) return false;   // its mage isn't here: it waits
        p.displayClientMessage(Component.literal("The grimoire slips from you and is gone - back to " + t.getString(OWNER_NAME) + ".").withStyle(ChatFormatting.DARK_PURPLE), true);
        giveHome(home, s.copy());
        return true;
    }

    // ------------------------------------------------------------------ books lying lost on the ground
    private static final List<ItemEntity> LOST = new ArrayList<>();

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof ItemEntity it)) return;
        if (KeepGrimoire.ours(it.getItem()) && owner(it.getItem()) != null) LOST.add(it);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || LOST.isEmpty()) return;
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.getTickCount() % 20 != 0) return;
        LOST.removeIf(it -> {
            if (it.isRemoved()) return true;                              // picked up (or gone some other way)
            if (!AddonConfig.soulbound() || it.getAge() < RETURN_TICKS) return false;
            ItemStack s = it.getItem();
            UUID o = owner(s);
            ServerPlayer home = o == null ? null : server.getPlayerList().getPlayer(o);
            if (home == null || home.isDeadOrDying()) return false;
            if (it.level() instanceof ServerLevel sl) sl.playSound(null, it.getX(), it.getY(), it.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6f, 1.4f);
            giveHome(home, s.copy());
            it.discard();
            return true;
        });
    }

    /** Back to its mage: the empty spellbook slot, else the pack, else at their feet. */
    public static void giveHome(ServerPlayer home, ItemStack s) {
        s.getOrCreateTag().remove(AWAY);
        boolean[] placed = {false};
        CuriosApi.getCuriosInventory(home).ifPresent(h -> h.getStacksHandler("spellbook").ifPresent(sh -> {
            var st = sh.getStacks();
            for (int k = 0; k < st.getSlots() && !placed[0]; k++) if (st.getStackInSlot(k).isEmpty()) { st.setStackInSlot(k, s); placed[0] = true; }
        }));
        if (!placed[0] && !home.getInventory().add(s)) home.drop(s, false);
        home.displayClientMessage(Component.literal("Your grimoire found its way back to you.").withStyle(ChatFormatting.GOLD), true);
        home.serverLevel().playSound(null, home.getX(), home.getY(), home.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.8f);
    }

    // ------------------------------------------------------------------ test hooks
    public static void testBind(ItemStack s, ServerPlayer p) { bind(s, p); }
    public static void testOwner(ItemStack s, UUID o, String name) { s.getOrCreateTag().putUUID(OWNER, o); s.getOrCreateTag().putString(OWNER_NAME, name); }
}
