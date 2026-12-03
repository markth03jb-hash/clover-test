package com.ironspellgrimoire.server.core;

import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.progression.*;
import com.ironspellgrimoire.server.rift.*;

import com.ironspellgrimoire.IronSpellGrimoire;
import com.ironspellgrimoire.entity.BroomEntity;
import com.ironspellgrimoire.network.FxPacket;
import com.ironspellgrimoire.registry.AddonItemRegistry;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Brooms: every player gets one Magic Broom, once ever ("isg_broom_given"), the first time they hold a grimoire from
 * this mod. While riding, the broom draws on your mana (3 a second flying, 1 hovering), your mana recovers at only 20%,
 * and it trails your grimoire's
 * colour; with no mana left it can only glide down.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class BroomFlight {
    private BroomFlight() {}

    private static final java.util.UUID RIDING = java.util.UUID.fromString("5c7e0000-0000-4000-8000-000000000301");

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (p.tickCount % 100 == 13 && !given(p) && holdsGrimoire(p)) give(p);
        if (!(p.getVehicle() instanceof BroomEntity b)) return;
        if (p.tickCount % 10 == 0 && grounded(p)) {   // no flying over a boss fight, the Rift or the story's places
            p.stopRiding();
            b.discard();
            p.displayClientMessage(Component.literal(noFlyReason(p)).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        double sp = b.getDeltaMovement().length();
        if (p.tickCount % 20 == 0) {   // its bands in the rider's grimoire colours
            GrimoireMastery.Book bk0 = GrimoireMastery.bookOf(Utils.getPlayerSpellbookStack(p));
            int bi = bk0 == null ? -1 : GrimoireMastery.BOOKS.indexOf(bk0);
            if (b.book() != bi) b.setBook(bi);
        }
        if (p.tickCount % 2 == 0 && sp > 0.3) {   // the trail, in the grimoire's colours
            GrimoireMastery.Book bk = GrimoireMastery.bookOf(Utils.getPlayerSpellbookStack(p));
            int pal = bk == null ? Fx.SILVER : bk.palette();
            Vec3 back = b.position().add(0, 0.3, 0).subtract(b.getDeltaMovement().normalize().scale(1.2));
            FxSend.trail(p.serverLevel(), pal | FxPacket.KEEP_SHAPE, back, back.subtract(b.getDeltaMovement().scale(2)), 0.12f, 8);
        }
        if (p.tickCount % 10 == 0) TimedModifiers.apply(p, io.redspace.ironsspellbooks.api.registry.AttributeRegistry.MANA_REGEN.get(), RIDING,
                "Riding a broom", -0.8, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL, 15);   // flying eats your mana's recovery: 20% while you ride
        if (p.tickCount % 20 == 0 && !p.isCreative()) {
            MagicData md = MagicData.getPlayerMagicData(p);
            float cost = sp > 0.95 ? 5f : sp > 0.1 ? 3f : 1f;   // boosting burns more
            if (RiftRewards.wears(p, AddonItemRegistry.ELVEN_WIND_CHARM.get())) cost *= 0.5f;   // the Elven Wind Charm
            if (md.getMana() >= cost) { md.setMana(md.getMana() - cost); b.setNoMana(false); }
            else {
                if (!b.noMana()) p.displayClientMessage(Component.literal("Your broom is out of mana - it can only glide down.").withStyle(ChatFormatting.GRAY), true);
                b.setNoMana(true);
            }
        }
    }

    /** Where a broom won't fly: in the Rift and the story's places (fights are on foot there), and near a boss. */
    public static boolean grounded(Player p) {
        if (Rifts.guarded(p.level().dimension())) return true;
        for (net.minecraft.world.entity.LivingEntity e : p.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, p.getBoundingBox().inflate(40),
                x -> x.isAlive() && !(x instanceof Player) && x instanceof net.minecraft.world.entity.Mob && IceFx.boss(x))) return true;
        return false;
    }

    public static String noFlyReason(Player p) {
        return Rifts.guarded(p.level().dimension()) ? "Your broom won't fly here - this fight is on foot." : "Your broom won't fly with a boss this close.";
    }

    private static boolean holdsGrimoire(ServerPlayer p) {
        ItemStack s = Utils.getPlayerSpellbookStack(p);
        if (s != null && !s.isEmpty() && IronSpellGrimoire.MODID.equals(BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace())) return true;
        for (ItemStack i : p.getInventory().items) if (GrimoireMastery.bookOf(i) != null) return true;
        return false;
    }

    /** Kept across deaths (the player's persisted tag - plain persistent data is lost on respawn, which gave a second broom). */
    public static boolean given(Player p) {
        return p.getPersistentData().getBoolean("isg_broom_given") || p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean("isg_broom_given");
    }

    private static void give(ServerPlayer p) {
        p.getPersistentData().putBoolean("isg_broom_given", true);
        CompoundTag per = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        per.putBoolean("isg_broom_given", true);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, per);
        ItemStack broom = new ItemStack(AddonItemRegistry.MAGIC_BROOM.get());
        if (!p.getInventory().add(broom)) p.drop(broom, false);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1.4f);
        p.sendSystemMessage(Component.literal("A Magic Broom for a new mage. ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("Use it to fly - it runs on your mana. You only get one, so keep it safe.").withStyle(ChatFormatting.YELLOW)));
    }
}
