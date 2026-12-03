package com.ironspellgrimoire.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A relic of the Treasure Grimoire's vault (server/VaultRelics): right-click it while wearing the book to set it in a free relic slot. */
public class VaultRelicItem extends Item {
    private final String id;

    public VaultRelicItem(String id) {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
        this.id = id;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer sp) com.ironspellgrimoire.server.grimoire.VaultRelics.setIn(sp, s, id);
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide());
    }

    @Override
    public boolean isFoil(ItemStack stack) { return true; }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.iron_spell_grimoire." + id + ".desc").withStyle(ChatFormatting.GOLD));
        tip.add(Component.literal("Right-click while wearing the Treasure Grimoire to set it in a relic slot.").withStyle(ChatFormatting.GRAY));
    }
}
