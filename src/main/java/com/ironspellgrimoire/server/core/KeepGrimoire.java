package com.ironspellgrimoire.server.core;


import com.ironspellgrimoire.IronSpellGrimoire;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * A grimoire stays with its mage through death. When a player dies (and keepInventory is off), every grimoire of this
 * addon they carry - in the spellbook slot or anywhere in their inventory - is taken out before the drops are made, and
 * put back when they respawn: the one that was worn goes back into the spellbook slot, the rest into the inventory.
 * The Grimoire Codex, the Magic Broom and the story journal are kept the same way. Nothing else is kept: Iron's own spellbooks, other mods' books, scrolls, armour and everything else drop as usual.
 * The kept books wait in the player's persisted data (copied across the respawn by Forge), so a logout on the death
 * screen loses nothing; and as they never reach the ground, they can't be duplicated.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class KeepGrimoire {
    private KeepGrimoire() {}

    public static final String KEY = "isg_kept_grimoires";

    /** One of this addon's grimoires (a spellbook item registered by this mod). */
    public static boolean ours(ItemStack s) {
        if (s.isEmpty() || !(s.getItem() instanceof io.redspace.ironsspellbooks.item.SpellBook)) return false;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        return id != null && IronSpellGrimoire.MODID.equals(id.getNamespace());
    }

    private static CompoundTag persisted(Player p) {
        CompoundTag all = p.getPersistentData();
        if (!all.contains(Player.PERSISTED_NBT_TAG)) all.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return all.getCompound(Player.PERSISTED_NBT_TAG);
    }

    /** Last of all death handlers (a cancelled death - a totem, Second Wind - never reaches here): lift the grimoires out. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (!com.ironspellgrimoire.AddonConfig.keepGrimoire() || p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        ListTag kept = persisted(p).getList(KEY, Tag.TAG_COMPOUND);
        CuriosApi.getCuriosInventory(p).ifPresent(h -> h.getStacksHandler("spellbook").ifPresent(sh -> {
            var st = sh.getStacks();
            for (int i = 0; i < st.getSlots(); i++) {
                ItemStack s = st.getStackInSlot(i);
                if (!ours(s)) continue;
                CompoundTag t = s.save(new CompoundTag());
                t.putBoolean("isg_worn", true);
                kept.add(t);
                st.setStackInSlot(i, ItemStack.EMPTY);
            }
        }));
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!ours(s) && !keptToo(s)) continue;   // (the Codex, the broom and the story journal stay with you too)
            kept.add(s.save(new CompoundTag()));
            inv.setItem(i, ItemStack.EMPTY);
        }
        if (!kept.isEmpty()) persisted(p).put(KEY, kept);
    }

    /** Kept alongside the grimoires: the Codex, the Magic Broom and the story journal. */
    public static boolean keptToo(ItemStack s) {
        return s.is(com.ironspellgrimoire.registry.AddonItemRegistry.GRIMOIRE_CODEX.get()) || s.is(com.ironspellgrimoire.registry.AddonItemRegistry.MAGIC_BROOM.get())
                || s.is(com.ironspellgrimoire.registry.AddonItemRegistry.STORY_JOURNAL.get());
    }

    /** Back on their feet: the books come home. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.isEndConquered() || !(e.getEntity() instanceof ServerPlayer p)) return;
        restore(p);
    }

    /** Hands the kept grimoires back (also a test hook). */
    public static int restore(ServerPlayer p) {
        CompoundTag per = persisted(p);
        if (!per.contains(KEY)) return 0;
        ListTag kept = per.getList(KEY, Tag.TAG_COMPOUND);
        per.remove(KEY);
        int n = 0;
        for (int i = 0; i < kept.size(); i++) {
            CompoundTag t = kept.getCompound(i);
            ItemStack s = ItemStack.of(t);
            if (s.isEmpty()) continue;
            if (ours(s)) n++;
            boolean worn = t.getBoolean("isg_worn");
            final ItemStack book = s;
            boolean[] placed = {false};
            if (worn) CuriosApi.getCuriosInventory(p).ifPresent(h -> h.getStacksHandler("spellbook").ifPresent(sh -> {
                var st = sh.getStacks();
                for (int k = 0; k < st.getSlots() && !placed[0]; k++) if (st.getStackInSlot(k).isEmpty()) { st.setStackInSlot(k, book); placed[0] = true; }
            }));
            if (!placed[0] && !p.getInventory().add(book)) p.drop(book, false);   // (a full inventory: at your feet)
        }
        if (n > 0) p.displayClientMessage(Component.literal(n == 1 ? "Your grimoire stayed with you." : "Your grimoires stayed with you.").withStyle(ChatFormatting.GOLD), true);
        return n;
    }
}
