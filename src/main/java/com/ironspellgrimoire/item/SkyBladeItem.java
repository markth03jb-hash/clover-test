package com.ironspellgrimoire.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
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

    @Override public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) { entity.discard(); return true; }
    @Override public boolean isDamageable(ItemStack stack) { return false; }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tip, flag);
        tip.add(Component.translatable("tooltip.iron_spell_grimoire." + key).withStyle(ChatFormatting.GREEN));
        tip.add(Component.translatable("tooltip.iron_spell_grimoire.sky_blade_fades").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
