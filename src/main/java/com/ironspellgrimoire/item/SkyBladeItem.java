package com.ironspellgrimoire.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The Wind Grimoire's summoned swords (Stellar Half addon): the Zephyr Edge (Gale side, 7 damage, 1.8 speed), the
 * Meridian Spike (Stellar side, 10, 1.2) and the Twin Sky Blade (Twin Sky, 9, 1.6). Conjured, not made: like the
 * Heartline, each fades the moment it leaves your hand. Models: tools/sky_blades.py.
 */
public class SkyBladeItem extends SwordItem {
    private final String key;

    /** {@code bonus}: added to netherite's 1 + 4 base; {@code speed}: added to 4.0. */
    public SkyBladeItem(String key, int bonus, float speed) {
        super(Tiers.NETHERITE, bonus, speed, new Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
        this.key = key;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (!selected && !level.isClientSide) stack.setCount(0);
    }

    // the Meridian Spike's charged right-click: hold 0.6 s, let go - a spear of starlight (server/SkyBlades.spear)
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack st = p.getItemInHand(hand);
        if (!"meridian_spike".equals(key) || hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(st);
        p.startUsingItem(hand);
        return InteractionResultHolder.consume(st);
    }
    @Override public int getUseDuration(ItemStack st) { return "meridian_spike".equals(key) ? 72000 : 0; }
    @Override public UseAnim getUseAnimation(ItemStack st) { return "meridian_spike".equals(key) ? UseAnim.SPEAR : UseAnim.NONE; }
    @Override
    public void releaseUsing(ItemStack st, Level level, LivingEntity e, int left) {
        if (level.isClientSide || !(e instanceof net.minecraft.server.level.ServerPlayer p)) return;
        if (getUseDuration(st) - left >= com.ironspellgrimoire.server.grimoire.SkyBlades.SPEAR_CHARGE) com.ironspellgrimoire.server.grimoire.SkyBlades.spear(p);
    }

    @Override public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) { entity.discard(); return true; }
    @Override public boolean isDamageable(ItemStack stack) { return false; }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tip, flag);
        tip.add(Component.translatable("tooltip.iron_spell_grimoire." + key).withStyle(ChatFormatting.GREEN));
        tip.add(Component.translatable("tooltip.iron_spell_grimoire.sky_blade_fades").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
