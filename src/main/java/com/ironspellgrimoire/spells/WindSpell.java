package com.ironspellgrimoire.spells;

import com.ironspellgrimoire.item.WindGrimoireItem;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastResult;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * One spell of the Wind Grimoire (Yuno Grinberryall's Wind Magic). They cost mana, belong to the Evocation school
 * (Iron's own wind spells live there), and can only be cast from the Wind Grimoire.
 * The effect itself is a method in {@link com.ironspellgrimoire.server.grimoire.WindFx}.
 */
public class WindSpell extends AbstractSpell {
    @FunctionalInterface
    public interface Effect { void perform(ServerPlayer caster, float power); }

    private final ResourceLocation spellId;
    private final DefaultConfig config;
    private final Effect effect;
    private final boolean showDamage;
    private final AnimationHolder animation;

    /** Shorthand for an Iron's/addon player animation id such as "irons_spellbooks:katana_upslash". */
    public static AnimationHolder anim(String id) { return com.ironspellgrimoire.spells.AnimNames.holder(id); }

    public WindSpell(String id, int cooldownSeconds, int mana, float power, AnimationHolder animation, Effect effect) {
        this.spellId = ResourceLocation.fromNamespaceAndPath("iron_spell_grimoire", id);
        this.config = new DefaultConfig()
                .setMinRarity(SpellRarity.LEGENDARY)
                .setSchoolResource(SchoolRegistry.EVOCATION_RESOURCE)
                .setMaxLevel(1)
                .setCooldownSeconds(cooldownSeconds)
                .setAllowCrafting(false)
                .build();
        this.effect = effect;
        this.animation = animation;
        this.showDamage = power > 0;
        this.baseManaCost = mana;
        this.manaCostPerLevel = 0;
        this.baseSpellPower = Math.max(1, (int) power);
        this.spellPowerPerLevel = 0;
        this.castTime = 0;
    }

    @Override public ResourceLocation getSpellResource() { return spellId; }
    @Override public DefaultConfig getDefaultConfig() { return config; }
    @Override public CastType getCastType() { return CastType.INSTANT; }
    @Override public AnimationHolder getCastStartAnimation() { return animation; }
    @Override public boolean allowLooting() { return false; }
    @Override public boolean canBeCraftedBy(Player player) { return false; }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return showDamage
                ? List.of(Component.translatable("ui.irons_spellbooks.damage", Utils.stringTruncation(getSpellPower(spellLevel, caster), 1)))
                : List.of();
    }

    @Override
    public CastResult canBeCastedBy(int spellLevel, CastSource source, MagicData magicData, Player player) {
        CastResult base = super.canBeCastedBy(spellLevel, source, magicData, player);
        if (!base.isSuccess()) return base;
        ItemStack book = Utils.getPlayerSpellbookStack(player);
        if (book == null || !(book.getItem() instanceof WindGrimoireItem)) {
            return new CastResult(CastResult.Type.FAILURE, Component.translatable("ui.iron_spell_grimoire.wind_grimoire_only").withStyle(ChatFormatting.GREEN));
        }
        return base;
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource castSource, MagicData playerMagicData) {
        if (!level.isClientSide && caster instanceof ServerPlayer sp) { com.ironspellgrimoire.server.core.CastSync.cast(sp, getCastStartAnimation()); com.ironspellgrimoire.server.stellar.StellarCombos.cast(sp, spellId.getPath());
            String id = spellId.getPath();
            float pw = getSpellPower(spellLevel, caster) * com.ironspellgrimoire.server.grimoire.SkyBlades.empower(sp, id);
            if (com.ironspellgrimoire.server.stellar.TwinSky.cast(sp, id)) { }   // Heaven's Gale (the echoes from the halo go with any wind page)
            else if (id.equals("spirit_dive") && com.ironspellgrimoire.server.grimoire.GaleForm.in(sp)) com.ironspellgrimoire.server.grimoire.GaleForm.skybreaker(sp);
            else effect.perform(sp, pw);
            if (com.ironspellgrimoire.server.grimoire.GaleForm.third(sp, id)) { final float echo = pw * com.ironspellgrimoire.server.grimoire.GaleForm.ECHO;
                com.ironspellgrimoire.server.grimoire.AstaFx.later(8, () -> { if (sp.isAlive()) effect.perform(sp, echo); }); } }
        super.onCast(level, spellLevel, caster, castSource, playerMagicData);
    }
}
