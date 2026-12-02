package com.ironspellgrimoire.client;

import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * The Wind Grimoire's Stellar side on this side (server/StellarSide): which way up the book is - the item property
 * "iron_spell_grimoire:stellar" picks its Stellar model (models/item/stellar_grimoire*.json), and the spell wheel and
 * book screen wear the Stellar theme (client/GrimoireWheel STELLAR).
 */
public final class StellarClient {
    private StellarClient() {}

    static boolean stellar(ItemStack s) {
        return s != null && !s.isEmpty() && s.getTag() != null && s.getTag().getInt("isg_stellar") == 1 && s.getTag().getInt("isg_side") == 1
                && s.is(com.ironspellgrimoire.registry.AddonItemRegistry.WIND_GRIMOIRE.get());
    }

    /** Whether the equipped Wind Grimoire has its Stellar side up. */
    static boolean up() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        try { return stellar(Utils.getPlayerSpellbookStack(mc.player)); } catch (Throwable t) { return false; }
    }

    @Mod.EventBusSubscriber(modid = "iron_spell_grimoire", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent e) {
            e.enqueueWork(() -> net.minecraft.client.renderer.item.ItemProperties.register(com.ironspellgrimoire.registry.AddonItemRegistry.WIND_GRIMOIRE.get(),
                    new ResourceLocation("iron_spell_grimoire", "stellar"), (stack, level, entity, seed) -> stellar(stack) ? 1F : 0F));
        }
    }
}
