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

    /** The book's model follows its side: the Wind Grimoire's model is wrapped so a Stellar-side book resolves to the Stellar model. */
    @Mod.EventBusSubscriber(modid = "iron_spell_grimoire", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Models {
        static final ResourceLocation STELLAR_MODEL = new ResourceLocation("iron_spell_grimoire", "item/stellar_grimoire");

        @SubscribeEvent
        public static void extra(net.minecraftforge.client.event.ModelEvent.RegisterAdditional e) { e.register(STELLAR_MODEL); }

        @SubscribeEvent
        public static void bake(net.minecraftforge.client.event.ModelEvent.ModifyBakingResult e) {
            var models = e.getModels();
            var key = new net.minecraft.client.resources.model.ModelResourceLocation(new ResourceLocation("iron_spell_grimoire", "wind_grimoire"), "inventory");
            net.minecraft.client.resources.model.BakedModel gale = models.get(key), star = models.get(STELLAR_MODEL);
            if (gale == null || star == null) return;
            net.minecraft.client.renderer.block.model.ItemOverrides base = gale.getOverrides();
            net.minecraft.client.renderer.block.model.ItemOverrides swap = new net.minecraft.client.renderer.block.model.ItemOverrides() {
                @Override
                public net.minecraft.client.resources.model.BakedModel resolve(net.minecraft.client.resources.model.BakedModel model, ItemStack stack,
                        net.minecraft.client.multiplayer.ClientLevel level, net.minecraft.world.entity.LivingEntity entity, int seed) {
                    return stellar(stack) ? star : base.resolve(model, stack, level, entity, seed);
                }
            };
            models.put(key, new net.minecraftforge.client.model.BakedModelWrapper<net.minecraft.client.resources.model.BakedModel>(gale) {
                @Override public net.minecraft.client.renderer.block.model.ItemOverrides getOverrides() { return swap; }
            });
        }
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
