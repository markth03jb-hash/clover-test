package com.ironspellgrimoire.registry;

import com.ironspellgrimoire.server.grimoire.DarkFx;
import com.ironspellgrimoire.server.grimoire.WindFx;
import com.ironspellgrimoire.server.grimoire.MercuryFx;
import com.ironspellgrimoire.server.grimoire.FireFx;
import com.ironspellgrimoire.server.grimoire.LightningFx;
import com.ironspellgrimoire.server.grimoire.HellfireFx;
import com.ironspellgrimoire.server.grimoire.BoneFx;
import com.ironspellgrimoire.spells.BoneSpell;
import com.ironspellgrimoire.spells.HellfireSpell;
import com.ironspellgrimoire.spells.LightningSpell;
import com.ironspellgrimoire.spells.FireSpell;
import com.ironspellgrimoire.spells.MercurySpell;
import com.ironspellgrimoire.spells.WindSpell;
import com.ironspellgrimoire.server.grimoire.DevilFx;
import com.ironspellgrimoire.spells.DevilSpell;
import com.ironspellgrimoire.spells.GrimoireSpell.Need;
import com.ironspellgrimoire.server.grimoire.SteelFx;
import com.ironspellgrimoire.spells.SteelSpell;
import com.ironspellgrimoire.spells.AntiMagicSpell;
import com.ironspellgrimoire.spells.BorrowedSlashSpell;
import com.ironspellgrimoire.spells.DarkSpell;
import com.ironspellgrimoire.spells.DevilUnionSpell;
import com.ironspellgrimoire.spells.DwellerSlashSpell;
import com.ironspellgrimoire.spells.InstinctGuardSpell;
import com.ironspellgrimoire.spells.KiSenseSpell;
import com.ironspellgrimoire.spells.PiercingDashSpell;
import com.ironspellgrimoire.spells.SkySplitterSpell;
import com.ironspellgrimoire.spells.SummonGreatswordSpell;
import com.ironspellgrimoire.spells.ZettenSpell;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.SpellAnimations;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

public class AddonSpellRegistry {
    public static final DeferredRegister<AbstractSpell> SPELLS = DeferredRegister.create(SpellRegistry.SPELL_REGISTRY_KEY, "iron_spell_grimoire");

    // ------------------------------------------------------------------ Black Grimoire (Asta)
    public static final RegistryObject<AbstractSpell> SUMMON_GREATSWORD = registerSpell(new SummonGreatswordSpell());
    public static final RegistryObject<AbstractSpell> PIERCING_DASH = registerSpell(new PiercingDashSpell());
    public static final RegistryObject<AbstractSpell> ZETTEN = registerSpell(new ZettenSpell());
    public static final RegistryObject<AbstractSpell> SKY_SPLITTER = registerSpell(new SkySplitterSpell());
    public static final RegistryObject<AbstractSpell> ANTI_MAGIC = registerSpell(new AntiMagicSpell());
    public static final RegistryObject<AbstractSpell> KI_SENSE = registerSpell(new KiSenseSpell());
    public static final RegistryObject<AbstractSpell> INSTINCT_GUARD = registerSpell(new InstinctGuardSpell());
    public static final RegistryObject<AbstractSpell> DWELLER_SLASH = registerSpell(new DwellerSlashSpell());
    public static final RegistryObject<AbstractSpell> BORROWED_SLASH = registerSpell(new BorrowedSlashSpell());
    public static final RegistryObject<AbstractSpell> DEVIL_UNION = registerSpell(new DevilUnionSpell());

    // ------------------------------------------------------------------ Black Grimoire: Devil Union versions
    // These replace the normal spells inside the grimoire while Devil Union lasts (server/DevilBook).
    public static final RegistryObject<AbstractSpell> DEVIL_SUMMON = registerSpell(new SummonGreatswordSpell("devil_summon", true));
    public static final RegistryObject<AbstractSpell> DEVIL_PIERCING_DASH = registerSpell(new PiercingDashSpell("devil_piercing_dash", true));
    public static final RegistryObject<AbstractSpell> DEVIL_ZETTEN = registerSpell(new DevilSpell("devil_zetten", 6, 18, Need.ANY_MAIN, DevilFx::zetten));
    public static final RegistryObject<AbstractSpell> DEVIL_SKY_SPLITTER = registerSpell(new DevilSpell("devil_sky_splitter", 14, 26, Need.ANY_MAIN, DevilFx::skySplitter));
    public static final RegistryObject<AbstractSpell> DEVIL_ANTI_MAGIC = registerSpell(new DevilSpell("devil_anti_magic", 20, 14, Need.ANY_MAIN, DevilFx::antiMagic));
    public static final RegistryObject<AbstractSpell> DEVIL_KI_SENSE = registerSpell(new DevilSpell("devil_ki_sense", 25, 0, Need.NONE, DevilFx::kiSense));
    /** Devil Union: Black Meteorite - takes Ki Sense's slot during the union (cutscene move, see MeteorFx). */
    public static final RegistryObject<AbstractSpell> DEVIL_BLACK_METEORITE = registerSpell(new DevilSpell("devil_black_meteorite", 40, 45, Need.ANY_MAIN, com.ironspellgrimoire.server.grimoire.MeteorFx::cast));
    public static final RegistryObject<AbstractSpell> DEVIL_INSTINCT_GUARD = registerSpell(new DevilSpell("devil_instinct_guard", 12, 0, Need.NONE, DevilFx::instinct));
    /** Black Divider: takes Twin Rift's slot (Sky Splitter) during the union. */
    public static final RegistryObject<AbstractSpell> DEVIL_BLACK_DIVIDER = registerSpell(new DevilSpell("devil_black_divider", 10, 32, Need.ANY_MAIN, DevilFx::blackDivider));
    /** Black Hurricane: takes Devil Instinct's slot (Instinct Guard) during the union. */
    public static final RegistryObject<AbstractSpell> DEVIL_BLACK_HURRICANE = registerSpell(new DevilSpell("devil_black_hurricane", 16, 7, Need.ANY_MAIN, DevilFx::blackHurricane));
    public static final RegistryObject<AbstractSpell> DEVIL_UNION_RELEASE = registerSpell(new DevilSpell("devil_union_release", 5, 30, Need.NONE, DevilFx::release));
    public static final RegistryObject<AbstractSpell> DEVIL_DWELLER_SLASH = registerSpell(new DevilSpell("devil_dweller_slash", 7, 18, Need.DWELLER_ANY, DevilFx::dwellerSlash));
    public static final RegistryObject<AbstractSpell> DEVIL_BORROWED_SLASH = registerSpell(new DevilSpell("devil_borrowed_slash", 12, 18, Need.DWELLER_MAIN, DevilFx::borrowedSlash));

    /** Normal spell -> its Devil Union version, slot for slot. */
    private record DevilPair(RegistryObject<AbstractSpell> normal, RegistryObject<AbstractSpell> devil) {}
    private static final List<DevilPair> DEVIL_PAIRS = List.of(
            new DevilPair(SUMMON_GREATSWORD, DEVIL_SUMMON), new DevilPair(PIERCING_DASH, DEVIL_PIERCING_DASH),
            new DevilPair(ZETTEN, DEVIL_ZETTEN), new DevilPair(SKY_SPLITTER, DEVIL_BLACK_DIVIDER),
            new DevilPair(ANTI_MAGIC, DEVIL_ANTI_MAGIC), new DevilPair(KI_SENSE, DEVIL_BLACK_METEORITE),
            new DevilPair(INSTINCT_GUARD, DEVIL_BLACK_HURRICANE), new DevilPair(DEVIL_UNION, DEVIL_UNION_RELEASE),
            new DevilPair(DWELLER_SLASH, DEVIL_DWELLER_SLASH), new DevilPair(BORROWED_SLASH, DEVIL_BORROWED_SLASH));

    /** The devil version of a Black Grimoire spell, or null if it has none. */
    public static AbstractSpell devilVersionOf(AbstractSpell spell) {
        for (DevilPair pair : DEVIL_PAIRS) if (pair.normal().get() == spell) return pair.devil().get();
        return null;
    }

    /** The normal version of a devil spell, or null if it isn't one. */
    public static AbstractSpell normalVersionOf(AbstractSpell spell) {
        for (DevilPair pair : DEVIL_PAIRS) if (pair.devil().get() == spell) return pair.normal().get();
        // retired devil moves still sitting in a book from before the rework go back to their normal spell too
        if (spell == DEVIL_SKY_SPLITTER.get()) return SKY_SPLITTER.get();
        if (spell == DEVIL_INSTINCT_GUARD.get()) return INSTINCT_GUARD.get();
        return null;
    }

    // ------------------------------------------------------------------ Dark Grimoire (Yami Sukehiro's Dark Magic)
    // katana = needs the Dark Katana in the main hand.  animation = the player pose played when it's cast.
    //                                                                                   id                          cd mana power katana  animation
    public static final RegistryObject<AbstractSpell> BLACK_BLADE = registerSpell(new DarkSpell("black_blade", 30, 25, 0, true, DarkSpell.anim("iron_spell_grimoire:dark_black_blade"), DarkFx::blackBlade));
    public static final RegistryObject<AbstractSpell> DIMENSION_SLASH = registerSpell(new DarkSpell("dimension_slash", 12, 50, 26, true, DarkSpell.anim("iron_spell_grimoire:dark_dimension_slash"), DarkFx::dimensionSlash));
    public static final RegistryObject<AbstractSpell> AVIDYA_SLASH = registerSpell(new DarkSpell("avidya_slash", 8, 30, 18, true, DarkSpell.anim("iron_spell_grimoire:dark_avidya"), DarkFx::avidyaSlash));
    public static final RegistryObject<AbstractSpell> BLACK_COCOON = registerSpell(new DarkSpell("black_cocoon", 20, 50, 14, false, DarkSpell.anim("iron_spell_grimoire:dark_black_cocoon"), DarkFx::blackCocoon));
    public static final RegistryObject<AbstractSpell> DEATH_THRUST = registerSpell(new DarkSpell("death_thrust", 10, 40, 22, true, DarkSpell.anim("iron_spell_grimoire:dark_death_thrust"), DarkFx::deathThrust));
    public static final RegistryObject<AbstractSpell> BLACK_MOON = registerSpell(new DarkSpell("black_moon", 20, 45, 16, false, DarkSpell.anim("iron_spell_grimoire:dark_black_moon"), DarkFx::blackMoon));
    public static final RegistryObject<AbstractSpell> BLACK_HOLE = registerSpell(new DarkSpell("black_hole", 24, 65, 10, false, DarkSpell.anim("iron_spell_grimoire:dark_black_hole"), DarkFx::blackHole));
    public static final RegistryObject<AbstractSpell> MANA_ZONE_DIMENSION_SLASH = registerSpell(new DarkSpell("mana_zone_dimension_slash", 45, 100, 10, false, DarkSpell.anim("iron_spell_grimoire:dark_mana_zone"), DarkFx::manaZone));
    public static final RegistryObject<AbstractSpell> KI_FORESIGHT = registerSpell(new DarkSpell("ki_foresight", 18, 20, 0, false, DarkSpell.anim("iron_spell_grimoire:dark_ki_read"), DarkFx::foresight));
    public static final RegistryObject<AbstractSpell> EVENT_HORIZON = registerSpell(new DarkSpell("event_horizon", 90, 195, 60, true, DarkSpell.anim("iron_spell_grimoire:dark_event_horizon"), DarkFx::eventHorizon));

    // ------------------------------------------------------------------ Steel Grimoire (Klaus Lunettes' Steel Magic)
    //                                                                                          id                       cd mana power  animation
    public static final RegistryObject<AbstractSpell> VIOLENT_ROTATING_LANCE = registerSpell(new SteelSpell("violent_rotating_lance", 8, 30, 16, false, SteelSpell.anim("irons_spellbooks:instant_projectile"), SteelFx::violentLance));
    public static final RegistryObject<AbstractSpell> BLAZING_SPIRAL_LANCE = registerSpell(new SteelSpell("blazing_spiral_lance", 14, 45, 28, false, SteelSpell.anim("iron_spell_grimoire:klaus_lance_charge"), SteelFx::spiralLance));
    public static final RegistryObject<AbstractSpell> STEEL_CASTLE_WALL = registerSpell(new SteelSpell("steel_castle_wall", 16, 45, 14, false, SteelSpell.anim("irons_spellbooks:touch_ground"), SteelFx::armoredWall));
    public static final RegistryObject<AbstractSpell> WHITE_STEEL_HORSE_CART = registerSpell(new SteelSpell("white_steel_horse_cart", 16, 40, 14, false, SteelSpell.anim("iron_spell_grimoire:klaus_cart_ride"), SteelFx::horseCart));
    public static final RegistryObject<AbstractSpell> THUNDER_ARROW = registerSpell(new SteelSpell("thunder_arrow", 30, 80, 34, false, SteelSpell.anim("iron_spell_grimoire:klaus_railgun"), SteelFx::thunderArrow));
    public static final RegistryObject<AbstractSpell> ACIER_SILVA = registerSpell(new SteelSpell("acier_silva", 20, 65, 14, false, SteelSpell.anim("irons_spellbooks:stomp"), SteelFx::acierSilva));
    public static final RegistryObject<AbstractSpell> STEEL_PRISON = registerSpell(new SteelSpell("steel_prison", 22, 45, 18, false, SteelSpell.anim("iron_spell_grimoire:klaus_clench"), SteelFx::steelPrison));
    public static final RegistryObject<AbstractSpell> KNIGHTS_ARMOR = registerSpell(new SteelSpell("knights_armor", 120, 40, 0, false, SteelSpell.anim("iron_spell_grimoire:klaus_glasses_push"), SteelFx::knightsArmor));

    /** The eight Steel Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> STEEL_SPELLS = List.of(
            VIOLENT_ROTATING_LANCE, BLAZING_SPIRAL_LANCE, STEEL_CASTLE_WALL, WHITE_STEEL_HORSE_CART,
            THUNDER_ARROW, ACIER_SILVA, STEEL_PRISON, KNIGHTS_ARMOR);

    // ------------------------------------------------------------------ Wind Grimoire (Yuno Grinberryall's Wind Magic)
    //                                                                                id                       cd mana power  animation
    public static final RegistryObject<AbstractSpell> WIND_BLADE_SHOWER = registerSpell(new WindSpell("wind_blade_shower", 6, 25, 9, WindSpell.anim("iron_spell_grimoire:wind_blade_shower"), WindFx::windBladeShower));
    public static final RegistryObject<AbstractSpell> TORNADO_FANG = registerSpell(new WindSpell("tornado_fang", 14, 45, 14, WindSpell.anim("iron_spell_grimoire:wind_tornado_fang"), WindFx::tornadoFang));
    public static final RegistryObject<AbstractSpell> SYLPHS_BREATH = registerSpell(new WindSpell("sylphs_breath", 8, 25, 8, WindSpell.anim("iron_spell_grimoire:wind_sylphs_breath"), WindFx::sylphsBreath));
    public static final RegistryObject<AbstractSpell> GALE_WHITE_BOW = registerSpell(new WindSpell("gale_white_bow", 7, 30, 14, WindSpell.anim("iron_spell_grimoire:wind_gale_bow"), WindFx::galeWhiteBow));
    public static final RegistryObject<AbstractSpell> HUSHED_DANCE = registerSpell(new WindSpell("hushed_dance", 18, 20, 0, WindSpell.anim("iron_spell_grimoire:wind_hushed_dance"), WindFx::hushedDance));
    public static final RegistryObject<AbstractSpell> SPIRIT_OF_ZEPHYR = registerSpell(new WindSpell("spirit_of_zephyr", 10, 40, 20, WindSpell.anim("iron_spell_grimoire:wind_zephyr"), WindFx::spiritOfZephyr));
    public static final RegistryObject<AbstractSpell> SPIRIT_OF_BOREAS = registerSpell(new WindSpell("spirit_of_boreas", 14, 45, 16, WindSpell.anim("iron_spell_grimoire:wind_boreas"), WindFx::spiritOfBoreas));
    public static final RegistryObject<AbstractSpell> SPIRIT_OF_EUROS = registerSpell(new WindSpell("spirit_of_euros", 20, 60, 34, WindSpell.anim("iron_spell_grimoire:wind_euros"), WindFx::spiritOfEuros));
    public static final RegistryObject<AbstractSpell> SPIRIT_DIVE = registerSpell(new WindSpell("spirit_dive", 90, 100, 0, WindSpell.anim("iron_spell_grimoire:wind_spirit_dive"), WindFx::spiritDive));
    public static final RegistryObject<AbstractSpell> MANA_ZONE = registerSpell(new WindSpell("mana_zone", 40, 90, 14, WindSpell.anim("iron_spell_grimoire:dark_mana_zone"), WindFx::manaZone));
    public static final RegistryObject<AbstractSpell> SPIRIT_STORM = registerSpell(new WindSpell("spirit_storm", 60, 130, 40, WindSpell.anim("iron_spell_grimoire:wind_spirit_storm"), WindFx::spiritStorm));

    /** The ten Wind Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> WIND_SPELLS = List.of(
            WIND_BLADE_SHOWER, TORNADO_FANG, SYLPHS_BREATH, GALE_WHITE_BOW, HUSHED_DANCE,
            SPIRIT_OF_ZEPHYR, SPIRIT_OF_BOREAS, SPIRIT_OF_EUROS, MANA_ZONE, SPIRIT_DIVE, SPIRIT_STORM);

    // ------------------------------------------------------------------ the Wind Grimoire's Stellar Half (server/StarPages, server/StellarSide)
    //   power is the page's base: Star Seed's darts are half of it (2.5), Fixed Star's shots all of it (4), each Star Lance
    //   all of it (5), Linked Sky's line half of it (3), Collapse Point 8 + 7 a star (8 = power, 7 = power x 0.875)
    //                                                                                id                cd mana power  animation
    public static final RegistryObject<AbstractSpell> STAR_SEED = registerSpell(new WindSpell("star_seed", 8, 30, 5, WindSpell.anim("iron_spell_grimoire:wind_blade_shower"), com.ironspellgrimoire.server.stellar.StarPages::starSeed));
    public static final RegistryObject<AbstractSpell> FIXED_STAR = registerSpell(new WindSpell("fixed_star", 25, 40, 4, WindSpell.anim("iron_spell_grimoire:wind_spirit_storm"), com.ironspellgrimoire.server.stellar.StarPages::fixedStar));
    public static final RegistryObject<AbstractSpell> STAR_LANCE = registerSpell(new WindSpell("star_lance", 9, 30, 5, WindSpell.anim("iron_spell_grimoire:wind_gale_bow"), com.ironspellgrimoire.server.stellar.StarPages::starLance));
    public static final RegistryObject<AbstractSpell> LINKED_SKY = registerSpell(new WindSpell("linked_sky", 20, 45, 6, WindSpell.anim("iron_spell_grimoire:wind_hushed_dance"), com.ironspellgrimoire.server.stellar.StarPages::linkedSky));
    public static final RegistryObject<AbstractSpell> STAR_STEP = registerSpell(new WindSpell("star_step", 4, 15, 0, WindSpell.anim("iron_spell_grimoire:wind_zephyr"), com.ironspellgrimoire.server.stellar.StarPages::starStep));
    public static final RegistryObject<AbstractSpell> COLLAPSE_POINT = registerSpell(new WindSpell("collapse_point", 60, 120, 8, WindSpell.anim("iron_spell_grimoire:wind_spirit_storm"), com.ironspellgrimoire.server.stellar.StarPages::collapsePoint));

    /** The six Star pages, the order they fill the book's Stellar side. */
    public static final RegistryObject<AbstractSpell> STELLAR_CROWN = registerSpell(new WindSpell("stellar_crown", 90, 100, 0, WindSpell.anim("iron_spell_grimoire:wind_spirit_dive"), com.ironspellgrimoire.server.stellar.StarForm::crown));
    public static final List<RegistryObject<AbstractSpell>> STELLAR_SPELLS = List.of(STAR_SEED, FIXED_STAR, STAR_LANCE, LINKED_SKY, STAR_STEP, COLLAPSE_POINT, STELLAR_CROWN);

    // ------------------------------------------------------------------ Mercury Grimoire (Nozel Silva's Mercury Magic)
    //                                                                                id                          cd mana power  animation
    public static final RegistryObject<AbstractSpell> MERCURY_BULLETS = registerSpell(new MercurySpell("mercury_bullets", 5, 20, 10, MercurySpell.anim("iron_spell_grimoire:mercury_bullets"), MercuryFx::mercuryBullets));
    public static final RegistryObject<AbstractSpell> MERCURY_SPEARS = registerSpell(new MercurySpell("mercury_spears", 9, 30, 16, MercurySpell.anim("iron_spell_grimoire:mercury_spears"), MercuryFx::mercurySpears));
    public static final RegistryObject<AbstractSpell> SILVER_RAIN = registerSpell(new MercurySpell("silver_rain", 16, 45, 14, MercurySpell.anim("iron_spell_grimoire:mercury_silver_rain"), MercuryFx::silverRain));
    public static final RegistryObject<AbstractSpell> STORM_OF_BLADES = registerSpell(new MercurySpell("storm_of_blades", 12, 40, 18, MercurySpell.anim("iron_spell_grimoire:mercury_storm_of_blades"), MercuryFx::stormOfBlades));
    public static final RegistryObject<AbstractSpell> MERCURY_EAGLE = registerSpell(new MercurySpell("mercury_eagle", 14, 40, 24, MercurySpell.anim("iron_spell_grimoire:mercury_eagle"), MercuryFx::mercuryEagle));
    public static final RegistryObject<AbstractSpell> SILVER_MIRROR = registerSpell(new MercurySpell("silver_mirror", 16, 25, 0, MercurySpell.anim("iron_spell_grimoire:mercury_mirror"), MercuryFx::silverMirror));
    public static final RegistryObject<AbstractSpell> MERCURY_SPHERE = registerSpell(new MercurySpell("mercury_sphere", 24, 45, 0, MercurySpell.anim("iron_spell_grimoire:mercury_sphere"), MercuryFx::mercurySphere));
    public static final RegistryObject<AbstractSpell> REGAL_SPEAR = registerSpell(new MercurySpell("regal_spear", 22, 65, 34, MercurySpell.anim("iron_spell_grimoire:mercury_regal_spear"), MercuryFx::regalSpear));
    public static final RegistryObject<AbstractSpell> SILVER_GUARDIAN = registerSpell(new MercurySpell("silver_guardian", 60, 60, 0, MercurySpell.anim("iron_spell_grimoire:mercury_guardian"), MercuryFx::silverGuardian));
    public static final RegistryObject<AbstractSpell> MERCURY_CAGE = registerSpell(new MercurySpell("mercury_cage", 40, 90, 30, MercurySpell.anim("iron_spell_grimoire:klaus_clench"), MercuryFx::mercuryCage));

    /** The ten Mercury Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> MERCURY_SPELLS = List.of(
            MERCURY_BULLETS, MERCURY_SPEARS, SILVER_RAIN, STORM_OF_BLADES, MERCURY_EAGLE,
            SILVER_MIRROR, MERCURY_SPHERE, REGAL_SPEAR, SILVER_GUARDIAN, MERCURY_CAGE);

    // ------------------------------------------------------------------ Fire Grimoire (Magna Swing's Flame Magic)
    //                                                                                id                        cd mana power  animation
    public static final RegistryObject<AbstractSpell> EXPLODING_FIREBALL = registerSpell(new FireSpell("exploding_fireball", 4, 20, 12, FireSpell.anim("iron_spell_grimoire:fire_fireball"), FireFx::explodingFireball));
    public static final RegistryObject<AbstractSpell> EXPLOSIVE_SCATTERSHOT = registerSpell(new FireSpell("explosive_scattershot", 9, 35, 14, FireSpell.anim("iron_spell_grimoire:fire_scattershot"), FireFx::scattershot));
    public static final RegistryObject<AbstractSpell> MAGNA_SPECIAL = registerSpell(new FireSpell("magna_special", 14, 45, 26, FireSpell.anim("iron_spell_grimoire:fire_magna_special"), FireFx::magnaSpecial));
    public static final RegistryObject<AbstractSpell> FLAMING_BAT = registerSpell(new FireSpell("flaming_bat", 8, 30, 22, FireSpell.anim("iron_spell_grimoire:fire_bat_combo"), FireFx::flamingBat));
    public static final RegistryObject<AbstractSpell> FLAME_KNUCKLES = registerSpell(new FireSpell("flame_knuckles", 30, 30, 0, FireSpell.anim("iron_spell_grimoire:fire_knuckles"), FireFx::flameKnuckles));
    public static final RegistryObject<AbstractSpell> RING_OF_FIRE = registerSpell(new FireSpell("ring_of_fire", 18, 40, 10, FireSpell.anim("irons_spellbooks:stomp"), FireFx::ringOfFire));
    public static final RegistryObject<AbstractSpell> FIREBALL_BARRAGE = registerSpell(new FireSpell("fireball_barrage", 12, 45, 14, FireSpell.anim("iron_spell_grimoire:fire_barrage"), FireFx::fireballBarrage));
    public static final RegistryObject<AbstractSpell> FIREBALL_RAIN = registerSpell(new FireSpell("fireball_rain", 22, 60, 16, FireSpell.anim("iron_spell_grimoire:fire_rain"), FireFx::fireballRain));
    public static final RegistryObject<AbstractSpell> SOUL_CHAIN = registerSpell(new FireSpell("soul_chain", 45, 65, 8, FireSpell.anim("iron_spell_grimoire:fire_soul_chain"), FireFx::soulChain));
    public static final RegistryObject<AbstractSpell> FIRE_CANNON = registerSpell(new FireSpell("fire_cannon", 60, 115, 40, FireSpell.anim("iron_spell_grimoire:fire_cannon"), FireFx::fireCannon));

    /** The ten Fire Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> FIRE_SPELLS = List.of(
            EXPLODING_FIREBALL, EXPLOSIVE_SCATTERSHOT, MAGNA_SPECIAL, FLAMING_BAT, FLAME_KNUCKLES,
            RING_OF_FIRE, FIREBALL_BARRAGE, FIREBALL_RAIN, SOUL_CHAIN, FIRE_CANNON);

    // ------------------------------------------------------------------ Lightning Grimoire (Luck Voltia's Lightning Magic)
    //                                                                                id                       cd mana power  animation
    public static final RegistryObject<AbstractSpell> THUNDER_FIST = registerSpell(new LightningSpell("thunder_fist", 5, 25, 14, LightningSpell.anim("iron_spell_grimoire:lightning_fist"), LightningFx::thunderFist));
    public static final RegistryObject<AbstractSpell> THUNDER_KICK = registerSpell(new LightningSpell("thunder_kick", 8, 30, 20, LightningSpell.anim("iron_spell_grimoire:lightning_kicks"), LightningFx::thunderKick));
    public static final RegistryObject<AbstractSpell> THUNDER_ORB = registerSpell(new LightningSpell("thunder_orb", 10, 30, 14, LightningSpell.anim("iron_spell_grimoire:lightning_orb"), LightningFx::thunderOrb));
    public static final RegistryObject<AbstractSpell> LIGHTNING_STEP = registerSpell(new LightningSpell("lightning_step", 4, 15, 8, LightningSpell.anim("irons_spellbooks:instant_self"), LightningFx::lightningStep));
    public static final RegistryObject<AbstractSpell> CHAIN_LIGHTNING = registerSpell(new LightningSpell("chain_lightning", 10, 35, 14, LightningSpell.anim("iron_spell_grimoire:lightning_chain"), LightningFx::chainLightning));
    public static final RegistryObject<AbstractSpell> THUNDER_GLOVES = registerSpell(new LightningSpell("thunder_gloves", 30, 30, 0, LightningSpell.anim("iron_spell_grimoire:fire_knuckles"), LightningFx::thunderGloves));
    public static final RegistryObject<AbstractSpell> MANA_SENSE = registerSpell(new LightningSpell("mana_sense", 20, 15, 0, LightningSpell.anim("iron_spell_grimoire:dark_ki_read"), LightningFx::manaSense));
    public static final RegistryObject<AbstractSpell> THUNDERFALL = registerSpell(new LightningSpell("thunderfall", 20, 60, 16, LightningSpell.anim("iron_spell_grimoire:fire_rain"), LightningFx::thunderfall));
    public static final RegistryObject<AbstractSpell> THUNDER_GOD_MODE = registerSpell(new LightningSpell("thunder_god_mode", 90, 100, 0, LightningSpell.anim("iron_spell_grimoire:lightning_mode"), LightningFx::thunderMode));
    public static final RegistryObject<AbstractSpell> THUNDER_RAMPAGE = registerSpell(new LightningSpell("thunder_rampage", 60, 115, 30, LightningSpell.anim("iron_spell_grimoire:lightning_rampage"), LightningFx::rampage));

    /** The ten Lightning Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> LIGHTNING_SPELLS = List.of(
            THUNDER_FIST, THUNDER_KICK, THUNDER_ORB, LIGHTNING_STEP, CHAIN_LIGHTNING,
            THUNDER_GLOVES, MANA_SENSE, THUNDERFALL, THUNDER_GOD_MODE, THUNDER_RAMPAGE);

    // ------------------------------------------------------------------ Hellfire Grimoire (Mereoleona Vermillion's Flame Magic)
    //                                                                                  id                          cd mana power  animation
    public static final RegistryObject<AbstractSpell> CALIDOS_BRACHIUM = registerSpell(new HellfireSpell("calidos_brachium", 5, 25, 16, HellfireSpell.anim("iron_spell_grimoire:lion_punch"), HellfireFx::calidosBrachium));
    public static final RegistryObject<AbstractSpell> BRACHIUM_BARRAGE = registerSpell(new HellfireSpell("calidos_brachium_barrage", 14, 50, 30, HellfireSpell.anim("iron_spell_grimoire:lion_barrage"), HellfireFx::barrage));
    public static final RegistryObject<AbstractSpell> FLAME_LION_PAWS = registerSpell(new HellfireSpell("flame_lion_paws", 16, 45, 24, HellfireSpell.anim("iron_spell_grimoire:klaus_clench"), HellfireFx::lionPaws));
    public static final RegistryObject<AbstractSpell> LIONESS_CHARGE = registerSpell(new HellfireSpell("lioness_charge", 7, 25, 18, HellfireSpell.anim("iron_spell_grimoire:lightning_fist"), HellfireFx::lionessCharge));
    public static final RegistryObject<AbstractSpell> HELL_MANA_SKIN = registerSpell(new HellfireSpell("mana_skin", 40, 40, 0, HellfireSpell.anim("iron_spell_grimoire:mercury_guardian"), HellfireFx::manaSkin));
    public static final RegistryObject<AbstractSpell> HELL_MANA_ZONE = registerSpell(new HellfireSpell("lion_mana_zone", 60, 90, 0, HellfireSpell.anim("iron_spell_grimoire:dark_mana_zone"), HellfireFx::manaZone));
    public static final RegistryObject<AbstractSpell> GROUND_PUNCH = registerSpell(new HellfireSpell("ground_punch", 12, 40, 18, HellfireSpell.anim("iron_spell_grimoire:lion_ground_punch"), HellfireFx::groundPunch));
    public static final RegistryObject<AbstractSpell> BURNING_GUARD = registerSpell(new HellfireSpell("burning_guard", 14, 30, 18, HellfireSpell.anim("iron_spell_grimoire:lion_ignis"), HellfireFx::ignisColumna));
    public static final RegistryObject<AbstractSpell> HELLFIRE_INCARNATE = registerSpell(new HellfireSpell("hellfire_incarnate", 120, 105, 0, HellfireSpell.anim("iron_spell_grimoire:lightning_mode"), HellfireFx::hellfire));
    public static final RegistryObject<AbstractSpell> BRACHIUM_PURGATORY = registerSpell(new HellfireSpell("calidos_brachium_purgatory", 120, 65, 55, HellfireSpell.anim("iron_spell_grimoire:lion_purgatory"), HellfireFx::purgatory));

    /** The ten Hellfire Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> HELLFIRE_SPELLS = List.of(
            CALIDOS_BRACHIUM, BRACHIUM_BARRAGE, FLAME_LION_PAWS, LIONESS_CHARGE, HELL_MANA_SKIN,
            HELL_MANA_ZONE, GROUND_PUNCH, BURNING_GUARD, HELLFIRE_INCARNATE, BRACHIUM_PURGATORY);

    // ------------------------------------------------------------------ Bone Grimoire (Zenon Zogratis' Bone Magic)
    //                                                                             id                       cd mana power  animation
    public static final RegistryObject<AbstractSpell> BONE_SPEAR_VOLLEY = registerSpell(new BoneSpell("bone_spear_volley", 6, 25, 14, BoneSpell.anim("iron_spell_grimoire:bone_volley"), BoneFx::spearVolley));
    public static final RegistryObject<AbstractSpell> BONE_SPIKE_ERUPTION = registerSpell(new BoneSpell("bone_spike_eruption", 10, 35, 14, BoneSpell.anim("irons_spellbooks:stomp"), BoneFx::spikeEruption));
    public static final RegistryObject<AbstractSpell> BONE_SWORD = registerSpell(new BoneSpell("bone_sword", 8, 25, 22, BoneSpell.anim("iron_spell_grimoire:bone_claws"), BoneFx::boneSword));
    public static final RegistryObject<AbstractSpell> BONE_WHIPS = registerSpell(new BoneSpell("bone_whips", 14, 45, 22, BoneSpell.anim("iron_spell_grimoire:mana_bone_whips"), BoneFx::boneWhips));
    public static final RegistryObject<AbstractSpell> RIBCAGE_PRISON = registerSpell(new BoneSpell("ribcage_prison", 20, 45, 20, BoneSpell.anim("iron_spell_grimoire:klaus_clench"), BoneFx::ribcage));
    public static final RegistryObject<AbstractSpell> MARROW_REGENERATION = registerSpell(new BoneSpell("marrow_regeneration", 40, 40, 0, BoneSpell.anim("iron_spell_grimoire:mercury_guardian"), BoneFx::regeneration));
    public static final RegistryObject<AbstractSpell> BONE_THICKET = registerSpell(new BoneSpell("bone_thicket", 22, 60, 14, BoneSpell.anim("irons_spellbooks:touch_ground"), BoneFx::thicket));
    public static final RegistryObject<AbstractSpell> SPATIAL_CUBE = registerSpell(new BoneSpell("spatial_cube", 26, 60, 26, BoneSpell.anim("iron_spell_grimoire:lightning_chain"), BoneFx::spatialCube));
    public static final RegistryObject<AbstractSpell> BEELZEBUB_UNION = registerSpell(new BoneSpell("beelzebub_union", 100, 100, 0, BoneSpell.anim("iron_spell_grimoire:devil_union_awaken"), BoneFx::devilUnion));
    public static final RegistryObject<AbstractSpell> BONE_SPEAR_STORM = registerSpell(new BoneSpell("bone_spear_storm", 60, 115, 30, BoneSpell.anim("iron_spell_grimoire:fire_rain"), BoneFx::spearStorm));

    /** The ten Bone Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> BONE_SPELLS = List.of(
            BONE_SPEAR_VOLLEY, BONE_SPIKE_ERUPTION, BONE_SWORD, BONE_WHIPS, RIBCAGE_PRISON,
            MARROW_REGENERATION, BONE_THICKET, SPATIAL_CUBE, BEELZEBUB_UNION, BONE_SPEAR_STORM);

    /** The ten Dark Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> DARK_SPELLS = List.of(
            BLACK_BLADE, DIMENSION_SLASH, AVIDYA_SLASH, BLACK_COCOON, DEATH_THRUST,
            BLACK_MOON, BLACK_HOLE, MANA_ZONE_DIMENSION_SLASH, KI_FORESIGHT, EVENT_HORIZON);

    // ------------------------------------------------------------------ Thread Grimoire (Vanessa Enoteca's Thread Magic)
    private static com.ironspellgrimoire.spells.BookSpell thread(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.EVOCATION_RESOURCE,
                com.ironspellgrimoire.item.ThreadGrimoireItem.class, "ui.iron_spell_grimoire.string_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> BINDING_THREADS = registerSpell(thread("binding_threads", 8, 30, 8, "iron_spell_grimoire:lightning_chain", com.ironspellgrimoire.server.grimoire.ThreadFx::bindingThreads));
    public static final RegistryObject<AbstractSpell> PUPPET_STRINGS = registerSpell(thread("puppet_strings", 12, 40, 18, "iron_spell_grimoire:klaus_clench", com.ironspellgrimoire.server.grimoire.ThreadFx::puppetStrings));
    public static final RegistryObject<AbstractSpell> THREAD_NET = registerSpell(thread("thread_net", 16, 40, 0, "iron_spell_grimoire:mercury_mirror", com.ironspellgrimoire.server.grimoire.ThreadFx::threadNet));
    public static final RegistryObject<AbstractSpell> THREAD_COCOON = registerSpell(thread("thread_cocoon", 24, 45, 10, "iron_spell_grimoire:mercury_guardian", com.ironspellgrimoire.server.grimoire.ThreadFx::cocoon));
    public static final RegistryObject<AbstractSpell> STITCHING = registerSpell(thread("stitching", 30, 50, 10, "iron_spell_grimoire:dark_ki_read", com.ironspellgrimoire.server.grimoire.ThreadFx::stitching));
    public static final RegistryObject<AbstractSpell> BATTLE_DRESS = registerSpell(thread("battle_dress", 45, 50, 0, "iron_spell_grimoire:mercury_guardian", com.ironspellgrimoire.server.grimoire.ThreadFx::battleDress));
    public static final RegistryObject<AbstractSpell> THREAD_CAGE = registerSpell(thread("thread_cage", 28, 65, 16, "iron_spell_grimoire:fire_rain", com.ironspellgrimoire.server.grimoire.ThreadFx::threadCage));
    public static final RegistryObject<AbstractSpell> RED_THREAD_OF_FATE = registerSpell(thread("red_thread_of_fate", 90, 110, 0, "iron_spell_grimoire:dark_mana_zone", com.ironspellgrimoire.server.grimoire.ThreadFx::redThreadOfFate));

    /** The eight Thread Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> THREAD_SPELLS = List.of(
            BINDING_THREADS, PUPPET_STRINGS, THREAD_NET, THREAD_COCOON, STITCHING, BATTLE_DRESS, THREAD_CAGE, RED_THREAD_OF_FATE);

    // ------------------------------------------------------------------ Space Grimoire (Finral Roulacase's Spatial Magic)
    private static com.ironspellgrimoire.spells.BookSpell space(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.ENDER_RESOURCE,
                com.ironspellgrimoire.item.SpaceGrimoireItem.class, "ui.iron_spell_grimoire.spatial_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> SPATIAL_GATE = registerSpell(space("spatial_gate", 20, 50, 0, "iron_spell_grimoire:mercury_mirror", com.ironspellgrimoire.server.grimoire.SpaceFx::spatialGate));
    public static final RegistryObject<AbstractSpell> SHORT_HOP = registerSpell(space("short_hop", 5, 20, 0, "irons_spellbooks:instant_self", com.ironspellgrimoire.server.grimoire.SpaceFx::shortHop));
    public static final RegistryObject<AbstractSpell> ESCORT_GATE = registerSpell(space("escort_gate", 40, 70, 0, "iron_spell_grimoire:mercury_mirror", com.ironspellgrimoire.server.grimoire.SpaceFx::escortGate));
    public static final RegistryObject<AbstractSpell> WAYPOINT = registerSpell(space("waypoint", 3, 25, 0, "irons_spellbooks:instant_self", com.ironspellgrimoire.server.grimoire.SpaceFx::waypoint));
    public static final RegistryObject<AbstractSpell> SKY_DROP = registerSpell(space("sky_drop", 14, 45, 10, "iron_spell_grimoire:klaus_clench", com.ironspellgrimoire.server.grimoire.SpaceFx::skyDrop));
    public static final RegistryObject<AbstractSpell> REDIRECT_GATE = registerSpell(space("redirect_gate", 18, 40, 0, "iron_spell_grimoire:mercury_mirror", com.ironspellgrimoire.server.grimoire.SpaceFx::redirectGate));
    public static final RegistryObject<AbstractSpell> EVASION_GATE = registerSpell(space("evasion_gate", 25, 40, 0, "iron_spell_grimoire:dark_ki_read", com.ironspellgrimoire.server.grimoire.SpaceFx::evasionGate));
    public static final RegistryObject<AbstractSpell> SPACE_DELETION = registerSpell(space("space_deletion", 75, 110, 28, "iron_spell_grimoire:dark_black_hole", com.ironspellgrimoire.server.grimoire.SpaceFx::spaceDeletion));

    /** The eight Space Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> SPACE_SPELLS = List.of(
            SPATIAL_GATE, SHORT_HOP, ESCORT_GATE, WAYPOINT, SKY_DROP, REDIRECT_GATE, EVASION_GATE, SPACE_DELETION);


    // ------------------------------------------------------------------ Water Grimoire (Noelle Silva's Water Magic)
    private static com.ironspellgrimoire.spells.BookSpell water(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.EVOCATION_RESOURCE,
                com.ironspellgrimoire.item.WaterGrimoireItem.class, "ui.iron_spell_grimoire.water_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> WATER_BALL = registerSpell(water("water_ball", 4, 20, 9, "iron_spell_grimoire:fire_fireball", com.ironspellgrimoire.server.grimoire.WaterFx::waterBall));
    public static final RegistryObject<AbstractSpell> TORRENT_LANCE = registerSpell(water("torrent_lance", 8, 30, 12, "iron_spell_grimoire:mercury_regal_spear", com.ironspellgrimoire.server.grimoire.WaterFx::torrentLance));
    public static final RegistryObject<AbstractSpell> SEA_DRAGONS_NEST = registerSpell(water("sea_dragons_nest", 18, 55, 14, "iron_spell_grimoire:mercury_sphere", com.ironspellgrimoire.server.grimoire.WaterFx::seaDragonsNest));
    public static final RegistryObject<AbstractSpell> AQUA_BARRAGE = registerSpell(water("aqua_barrage", 10, 40, 10, "iron_spell_grimoire:fire_barrage", com.ironspellgrimoire.server.grimoire.WaterFx::aquaBarrage));
    public static final RegistryObject<AbstractSpell> TIDAL_WAVE = registerSpell(water("tidal_wave", 20, 60, 14, "iron_spell_grimoire:klaus_clench", com.ironspellgrimoire.server.grimoire.WaterFx::tidalWave));
    public static final RegistryObject<AbstractSpell> SEA_SERPENT = registerSpell(water("sea_serpent", 16, 55, 14, "iron_spell_grimoire:lightning_chain", com.ironspellgrimoire.server.grimoire.WaterFx::seaSerpent));
    public static final RegistryObject<AbstractSpell> VALKYRIE_DRESS = registerSpell(water("valkyrie_dress", 60, 80, 0, "iron_spell_grimoire:mercury_guardian", com.ironspellgrimoire.server.grimoire.WaterFx::valkyrieDress));
    public static final RegistryObject<AbstractSpell> SEA_DRAGONS_WRATH = registerSpell(water("sea_dragons_wrath", 80, 120, 30, "iron_spell_grimoire:fire_cannon", com.ironspellgrimoire.server.grimoire.WaterFx::seaDragonsWrath));

    /** The eight Water Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> WATER_SPELLS = List.of(
            WATER_BALL, TORRENT_LANCE, SEA_DRAGONS_NEST, AQUA_BARRAGE, TIDAL_WAVE, SEA_SERPENT, VALKYRIE_DRESS, SEA_DRAGONS_WRATH);

    // ------------------------------------------------------------------ Mirror Grimoire (Gauche Adlai's Mirror Magic)
    private static com.ironspellgrimoire.spells.BookSpell mirror(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.ENDER_RESOURCE,
                com.ironspellgrimoire.item.MirrorGrimoireItem.class, "ui.iron_spell_grimoire.mirror_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> MIRROR_SHARD = registerSpell(mirror("mirror_shard", 4, 20, 9, "iron_spell_grimoire:mercury_bullets", com.ironspellgrimoire.server.grimoire.MirrorFx::mirrorShard));
    public static final RegistryObject<AbstractSpell> MIRROR_STEP = registerSpell(mirror("mirror_step", 6, 25, 0, "irons_spellbooks:instant_self", com.ironspellgrimoire.server.grimoire.MirrorFx::mirrorStep));
    public static final RegistryObject<AbstractSpell> REFLECT_GUARD = registerSpell(mirror("reflect_guard", 22, 45, 0, "iron_spell_grimoire:mercury_mirror", com.ironspellgrimoire.server.grimoire.MirrorFx::reflectGuard));
    public static final RegistryObject<AbstractSpell> PRISM_BEAM = registerSpell(mirror("prism_beam", 12, 40, 12, "iron_spell_grimoire:klaus_railgun", com.ironspellgrimoire.server.grimoire.MirrorFx::prismBeam));
    public static final RegistryObject<AbstractSpell> MIRROR_CAGE = registerSpell(mirror("mirror_cage", 20, 55, 14, "iron_spell_grimoire:mercury_mirror", com.ironspellgrimoire.server.grimoire.MirrorFx::mirrorCage));
    public static final RegistryObject<AbstractSpell> MIRROR_BARRAGE = registerSpell(mirror("mirror_barrage", 24, 60, 14, "iron_spell_grimoire:mercury_silver_rain", com.ironspellgrimoire.server.grimoire.MirrorFx::mirrorBarrage));
    public static final RegistryObject<AbstractSpell> MIRROR_DOUBLE = registerSpell(mirror("mirror_double", 14, 45, 14, "iron_spell_grimoire:dark_death_thrust", com.ironspellgrimoire.server.grimoire.MirrorFx::mirrorDouble));
    public static final RegistryObject<AbstractSpell> HALL_OF_MIRRORS = registerSpell(mirror("hall_of_mirrors", 80, 120, 28, "iron_spell_grimoire:dark_mana_zone", com.ironspellgrimoire.server.grimoire.MirrorFx::hallOfMirrors));

    /** The eight Mirror Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> MIRROR_SPELLS = List.of(
            MIRROR_SHARD, MIRROR_STEP, REFLECT_GUARD, PRISM_BEAM, MIRROR_CAGE, MIRROR_BARRAGE, MIRROR_DOUBLE, HALL_OF_MIRRORS);

    // ------------------------------------------------------------------ Rift Grimoire (Langris Vaude's Spatial Magic)
    private static com.ironspellgrimoire.spells.BookSpell rift(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.ENDER_RESOURCE,
                com.ironspellgrimoire.item.RiftGrimoireItem.class, "ui.iron_spell_grimoire.rift_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> SPATIAL_CUT = registerSpell(rift("spatial_cut", 4, 20, 10, "iron_spell_grimoire:dark_dimension_slash", com.ironspellgrimoire.server.rift.RiftFx::spatialCut));
    public static final RegistryObject<AbstractSpell> RIFT_BLADES = registerSpell(rift("rift_blades", 8, 30, 10, "iron_spell_grimoire:mercury_spears", com.ironspellgrimoire.server.rift.RiftFx::riftBlades));
    public static final RegistryObject<AbstractSpell> BLINK_STRIKE = registerSpell(rift("blink_strike", 12, 40, 14, "iron_spell_grimoire:dark_death_thrust", com.ironspellgrimoire.server.rift.RiftFx::blinkStrike));
    public static final RegistryObject<AbstractSpell> SEVERING_LINE = registerSpell(rift("severing_line", 14, 45, 14, "iron_spell_grimoire:dark_avidya", com.ironspellgrimoire.server.rift.RiftFx::severingLine));
    public static final RegistryObject<AbstractSpell> GATE_BARRAGE = registerSpell(rift("gate_barrage", 18, 55, 12, "iron_spell_grimoire:mercury_mirror", com.ironspellgrimoire.server.rift.RiftFx::gateBarrage));
    public static final RegistryObject<AbstractSpell> SPACE_COLLAPSE = registerSpell(rift("space_collapse", 22, 65, 16, "iron_spell_grimoire:dark_black_hole", com.ironspellgrimoire.server.rift.RiftFx::spaceCollapse));
    public static final RegistryObject<AbstractSpell> CONVERGENCE = registerSpell(rift("convergence", 24, 70, 14, "iron_spell_grimoire:klaus_clench", com.ironspellgrimoire.server.rift.RiftFx::convergence));
    public static final RegistryObject<AbstractSpell> DIMENSIONAL_SEVERANCE = registerSpell(rift("dimensional_severance", 90, 130, 34, "iron_spell_grimoire:rift_severance", com.ironspellgrimoire.server.rift.RiftFx::dimensionalSeverance));

    /** The eight Rift Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> RIFT_SPELLS = List.of(
            SPATIAL_CUT, RIFT_BLADES, BLINK_STRIKE, SEVERING_LINE, GATE_BARRAGE, SPACE_COLLAPSE, CONVERGENCE, DIMENSIONAL_SEVERANCE);


    // ------------------------------------------------------------------ Flame Spirit Grimoire (Fuegoleon Vermillion)
    private static com.ironspellgrimoire.spells.BookSpell flame_spirit(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.FIRE_RESOURCE,
                com.ironspellgrimoire.item.FlameSpiritGrimoireItem.class, "ui.iron_spell_grimoire.flame_spirit_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> SALAMANDER_FLARE = registerSpell(flame_spirit("salamander_flare", 4, 20, 9, "iron_spell_grimoire:fire_fireball", com.ironspellgrimoire.server.grimoire.FlameSpiritFx::salamanderFlare));
    public static final RegistryObject<AbstractSpell> SPIRIT_LANCE = registerSpell(flame_spirit("spirit_lance", 8, 30, 12, "iron_spell_grimoire:mercury_regal_spear", com.ironspellgrimoire.server.grimoire.FlameSpiritFx::spiritLance));
    public static final RegistryObject<AbstractSpell> FLAME_AEGIS = registerSpell(flame_spirit("flame_aegis", 22, 45, 10, "iron_spell_grimoire:mercury_guardian", com.ironspellgrimoire.server.grimoire.FlameSpiritFx::flameAegis));
    public static final RegistryObject<AbstractSpell> SALAMANDER_COIL = registerSpell(flame_spirit("salamander_coil", 16, 55, 13, "iron_spell_grimoire:lightning_chain", com.ironspellgrimoire.server.grimoire.FlameSpiritFx::salamanderCoil));
    public static final RegistryObject<AbstractSpell> FLARE_VOLLEY = registerSpell(flame_spirit("flare_volley", 20, 60, 12, "iron_spell_grimoire:fire_rain", com.ironspellgrimoire.server.grimoire.FlameSpiritFx::flareVolley));
    public static final RegistryObject<AbstractSpell> SALAMANDER_RUSH = registerSpell(flame_spirit("salamander_rush", 14, 45, 14, "iron_spell_grimoire:klaus_lance_charge", com.ironspellgrimoire.server.grimoire.FlameSpiritFx::salamanderRush));
    public static final RegistryObject<AbstractSpell> SALAMANDER_SPIRIT = registerSpell(flame_spirit("salamander_spirit", 60, 90, 8, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.FlameSpiritFx::salamanderSpirit));
    public static final RegistryObject<AbstractSpell> GREAT_SALAMANDER = registerSpell(flame_spirit("great_salamander", 80, 125, 30, "iron_spell_grimoire:fire_cannon", com.ironspellgrimoire.server.grimoire.FlameSpiritFx::greatSalamander));

    /** The eight Flame Spirit Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> FLAME_SPIRIT_SPELLS = List.of(
            SALAMANDER_FLARE, SPIRIT_LANCE, FLAME_AEGIS, SALAMANDER_COIL, FLARE_VOLLEY, SALAMANDER_RUSH, SALAMANDER_SPIRIT, GREAT_SALAMANDER);

    // ------------------------------------------------------------------ Lion's Flame Grimoire (Leopold Vermillion)
    private static com.ironspellgrimoire.spells.BookSpell lion_flame(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.FIRE_RESOURCE,
                com.ironspellgrimoire.item.LionFlameGrimoireItem.class, "ui.iron_spell_grimoire.lions_flame_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> EMBER_FIST = registerSpell(lion_flame("ember_fist", 3, 15, 9, "iron_spell_grimoire:lion_punch", com.ironspellgrimoire.server.grimoire.LionFlameFx::emberFist));
    public static final RegistryObject<AbstractSpell> LION_CLAW = registerSpell(lion_flame("lion_claw", 6, 25, 10, "iron_spell_grimoire:fire_knuckles", com.ironspellgrimoire.server.grimoire.LionFlameFx::lionClaw));
    public static final RegistryObject<AbstractSpell> FLAME_LEAP = registerSpell(lion_flame("flame_leap", 12, 40, 14, "iron_spell_grimoire:lion_ground_punch", com.ironspellgrimoire.server.grimoire.LionFlameFx::flameLeap));
    public static final RegistryObject<AbstractSpell> ROARING_BURST = registerSpell(lion_flame("roaring_burst", 14, 45, 12, "iron_spell_grimoire:lion_ignis", com.ironspellgrimoire.server.grimoire.LionFlameFx::roaringBurst));
    public static final RegistryObject<AbstractSpell> PRIDE_BARRAGE = registerSpell(lion_flame("pride_barrage", 14, 50, 10, "iron_spell_grimoire:lion_barrage", com.ironspellgrimoire.server.grimoire.LionFlameFx::prideBarrage));
    public static final RegistryObject<AbstractSpell> PROWL_DASH = registerSpell(lion_flame("prowl_dash", 9, 35, 11, "iron_spell_grimoire:fire_knuckles", com.ironspellgrimoire.server.grimoire.LionFlameFx::prowlDash));
    public static final RegistryObject<AbstractSpell> MANE_BLAZE = registerSpell(lion_flame("mane_blaze", 60, 90, 8, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.LionFlameFx::maneBlaze));
    public static final RegistryObject<AbstractSpell> KING_LION_ROAR = registerSpell(lion_flame("king_lion_roar", 80, 125, 30, "iron_spell_grimoire:fire_cannon", com.ironspellgrimoire.server.grimoire.LionFlameFx::kingLionRoar));

    /** The eight Lion's Flame Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> LION_FLAME_SPELLS = List.of(
            EMBER_FIST, LION_CLAW, FLAME_LEAP, ROARING_BURST, PRIDE_BARRAGE, PROWL_DASH, MANE_BLAZE, KING_LION_ROAR);

    // ------------------------------------------------------------------ Slash Grimoire (Jack the Ripper)
    private static com.ironspellgrimoire.spells.BookSpell slash(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.BLOOD_RESOURCE,
                com.ironspellgrimoire.item.SlashGrimoireItem.class, "ui.iron_spell_grimoire.slash_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> PHANTOM_SLASH = registerSpell(slash("phantom_slash", 3, 15, 9, "iron_spell_grimoire:dark_dimension_slash", com.ironspellgrimoire.server.grimoire.SlashFx::phantomSlash));
    public static final RegistryObject<AbstractSpell> CRESCENT_CUT = registerSpell(slash("crescent_cut", 6, 25, 12, "iron_spell_grimoire:dark_avidya", com.ironspellgrimoire.server.grimoire.SlashFx::crescentCut));
    public static final RegistryObject<AbstractSpell> SHADOW_STEP_SLASH = registerSpell(slash("shadow_step_slash", 8, 30, 14, "iron_spell_grimoire:dark_death_thrust", com.ironspellgrimoire.server.grimoire.SlashFx::shadowStepSlash));
    public static final RegistryObject<AbstractSpell> THOUSAND_CUTS = registerSpell(slash("thousand_cuts", 12, 40, 3, "iron_spell_grimoire:mercury_bullets", com.ironspellgrimoire.server.grimoire.SlashFx::thousandCuts));
    public static final RegistryObject<AbstractSpell> CROSS_REAPER = registerSpell(slash("cross_reaper", 14, 50, 20, "iron_spell_grimoire:dark_avidya", com.ironspellgrimoire.server.grimoire.SlashFx::crossReaper));
    public static final RegistryObject<AbstractSpell> BLEEDING_EDGE = registerSpell(slash("bleeding_edge", 16, 45, 8, "iron_spell_grimoire:dark_death_thrust", com.ironspellgrimoire.server.grimoire.SlashFx::bleedingEdge));
    public static final RegistryObject<AbstractSpell> RIPPER_FRENZY = registerSpell(slash("ripper_frenzy", 45, 80, 6, "iron_spell_grimoire:ripper_frenzy", com.ironspellgrimoire.server.grimoire.SlashFx::ripperFrenzy));
    public static final RegistryObject<AbstractSpell> BLOODY_MASSACRE = registerSpell(slash("bloody_massacre", 75, 120, 18, "iron_spell_grimoire:dark_event_horizon", com.ironspellgrimoire.server.grimoire.SlashFx::bloodyMassacre));

    /** The eight Slash Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> SLASH_SPELLS = List.of(
            PHANTOM_SLASH, CRESCENT_CUT, SHADOW_STEP_SLASH, THOUSAND_CUTS, CROSS_REAPER, BLEEDING_EDGE, RIPPER_FRENZY, BLOODY_MASSACRE);

    // ------------------------------------------------------------------ Earth Grimoire (Sol Marron)

    // ------------------------------------------------------------------ Time Grimoire (Julius Novachrono)
    private static com.ironspellgrimoire.spells.BookSpell time(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.ENDER_RESOURCE,
                com.ironspellgrimoire.item.TimeGrimoireItem.class, "ui.iron_spell_grimoire.time_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> CLOCK_HAND_BOLT = registerSpell(time("clock_hand_bolt", 3, 20, 9, "iron_spell_grimoire:julius_hand_bolt", com.ironspellgrimoire.server.grimoire.TimeFx::clockHandBolt));
    public static final RegistryObject<AbstractSpell> TIME_STOP_POINT = registerSpell(time("time_stop_point", 14, 45, 6, "iron_spell_grimoire:julius_stop_point", com.ironspellgrimoire.server.grimoire.TimeFx::timeStopPoint));
    public static final RegistryObject<AbstractSpell> TIME_SKIP = registerSpell(time("time_skip", 6, 25, 0, "iron_spell_grimoire:julius_time_skip", com.ironspellgrimoire.server.grimoire.TimeFx::timeSkip));
    public static final RegistryObject<AbstractSpell> TIME_RECOVERY = registerSpell(time("time_recovery", 35, 80, 0, "iron_spell_grimoire:julius_time_recovery", com.ironspellgrimoire.server.grimoire.TimeFx::timeRecovery));
    public static final RegistryObject<AbstractSpell> CHRONO_ACCELERATION = registerSpell(time("chrono_acceleration", 28, 55, 0, "iron_spell_grimoire:julius_acceleration", com.ironspellgrimoire.server.grimoire.TimeFx::chronoAcceleration));
    public static final RegistryObject<AbstractSpell> TICKING_SNARE = registerSpell(time("ticking_snare", 12, 40, 10, "iron_spell_grimoire:julius_ticking_snare", com.ironspellgrimoire.server.grimoire.TimeFx::tickingSnare));
    public static final RegistryObject<AbstractSpell> TIME_THEFT = registerSpell(time("time_theft", 16, 55, 10, "iron_spell_grimoire:julius_time_theft", com.ironspellgrimoire.server.grimoire.TimeFx::timeTheft));
    public static final RegistryObject<AbstractSpell> HOURGLASS_BARRAGE = registerSpell(time("hourglass_barrage", 18, 65, 7, "iron_spell_grimoire:julius_hourglass_barrage", com.ironspellgrimoire.server.grimoire.TimeFx::hourglassBarrage));
    public static final RegistryObject<AbstractSpell> REWIND_WARD = registerSpell(time("rewind_ward", 24, 50, 0, "iron_spell_grimoire:julius_rewind_ward", com.ironspellgrimoire.server.grimoire.TimeFx::rewindWard));
    public static final RegistryObject<AbstractSpell> ECHO_OF_THE_PAST = registerSpell(time("echo_of_the_past", 20, 45, 0, "iron_spell_grimoire:julius_echo", com.ironspellgrimoire.server.grimoire.TimeFx::echoOfThePast));
    public static final RegistryObject<AbstractSpell> CHRONOSTASIS_FIELD = registerSpell(time("chronostasis_field", 60, 100, 6, "iron_spell_grimoire:julius_chronostasis", com.ironspellgrimoire.server.grimoire.TimeFx::chronostasisField));
    public static final RegistryObject<AbstractSpell> ZENITH_HOUR = registerSpell(time("zenith_hour", 90, 150, 32, "iron_spell_grimoire:julius_zenith_hour", com.ironspellgrimoire.server.grimoire.TimeFx::zenithHour));

    /** The twelve Time Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> TIME_SPELLS = List.of(
            CLOCK_HAND_BOLT, TIME_STOP_POINT, TIME_SKIP, TIME_RECOVERY, CHRONO_ACCELERATION, TICKING_SNARE, TIME_THEFT, HOURGLASS_BARRAGE, REWIND_WARD, ECHO_OF_THE_PAST, CHRONOSTASIS_FIELD, ZENITH_HOUR);

    // ---- Light Grimoire (Patolli)
    private static com.ironspellgrimoire.spells.BookSpell light(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.HOLY_RESOURCE,
                com.ironspellgrimoire.item.LightGrimoireItem.class, "ui.iron_spell_grimoire.light_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> LIGHT_SWORD = registerSpell(light("light_sword", 2, 15, 9, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.LightFx::lightSword));
    public static final RegistryObject<AbstractSpell> LIGHT_SPEED_STEP = registerSpell(light("light_speed_step", 6, 20, 8, "iron_spell_grimoire:light_step", com.ironspellgrimoire.server.grimoire.LightFx::lightSpeedStep));
    public static final RegistryObject<AbstractSpell> ARROWS_OF_JUDGMENT = registerSpell(light("arrows_of_judgment", 9, 35, 9, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.LightFx::arrowsOfJudgment));
    public static final RegistryObject<AbstractSpell> BRIGHT_JUDGMENT_WHIP = registerSpell(light("bright_judgment_whip", 8, 30, 10, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.LightFx::brightJudgmentWhip));
    public static final RegistryObject<AbstractSpell> HEALING_RAY = registerSpell(light("healing_ray", 14, 40, 8, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.LightFx::healingRay));
    public static final RegistryObject<AbstractSpell> BLINDING_FLASH = registerSpell(light("blinding_flash", 16, 35, 6, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.LightFx::blindingFlash));
    public static final RegistryObject<AbstractSpell> LIGHT_SWORDS_OF_JUDGMENT = registerSpell(light("light_swords_of_judgment", 20, 70, 12, "iron_spell_grimoire:light_swords_judgment", com.ironspellgrimoire.server.grimoire.LightFx::lightSwordsOfJudgment));
    public static final RegistryObject<AbstractSpell> LIGHT_SHAFT = registerSpell(light("light_shaft", 18, 60, 14, "iron_spell_grimoire:light_shaft", com.ironspellgrimoire.server.grimoire.LightFx::lightShaft));
    public static final RegistryObject<AbstractSpell> DEMON_LIGHT = registerSpell(light("demon_light", 60, 80, 0, "iron_spell_grimoire:light_demon", com.ironspellgrimoire.server.grimoire.LightFx::demonLight));
    public static final RegistryObject<AbstractSpell> IMPERIAL_SWORDS_OF_CONVICTION = registerSpell(light("imperial_swords_of_conviction", 45, 120, 16, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.LightFx::imperialSwords));
    public static final List<RegistryObject<AbstractSpell>> LIGHT_SPELLS = List.of(
            LIGHT_SWORD, LIGHT_SPEED_STEP, ARROWS_OF_JUDGMENT, BRIGHT_JUDGMENT_WHIP, HEALING_RAY, BLINDING_FLASH, LIGHT_SWORDS_OF_JUDGMENT, LIGHT_SHAFT, DEMON_LIGHT, IMPERIAL_SWORDS_OF_CONVICTION);

    // ------------------------------------------------------------------ Blood Grimoire (an original grimoire: BloodFx)
    private static com.ironspellgrimoire.spells.BookSpell blood(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.BLOOD_RESOURCE,
                com.ironspellgrimoire.item.BloodGrimoireItem.class, "ui.iron_spell_grimoire.blood_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> CRIMSON_EDGE = registerSpell(blood("crimson_edge", 2, 15, 9, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.BloodFx::crimsonEdge));
    public static final RegistryObject<AbstractSpell> HEMORRHAGE = registerSpell(blood("hemorrhage", 8, 20, 8, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.BloodFx::hemorrhage));
    public static final RegistryObject<AbstractSpell> SANGUINE_VOLLEY = registerSpell(blood("sanguine_volley", 6, 25, 9, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.BloodFx::sanguineVolley));
    public static final RegistryObject<AbstractSpell> TRANSFUSION = registerSpell(blood("transfusion", 12, 30, 8, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.BloodFx::transfusion));
    public static final RegistryObject<AbstractSpell> BLOOD_PACT = registerSpell(blood("blood_pact", 20, 10, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.BloodFx::bloodPact));
    public static final RegistryObject<AbstractSpell> RED_TIDE = registerSpell(blood("red_tide", 12, 40, 11, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.BloodFx::redTide));
    public static final RegistryObject<AbstractSpell> THORNED_VEINS = registerSpell(blood("thorned_veins", 14, 45, 12, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.BloodFx::thornedVeins));
    public static final RegistryObject<AbstractSpell> CRIMSON_BULWARK = registerSpell(blood("crimson_bulwark", 24, 40, 8, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.BloodFx::crimsonBulwark));
    public static final RegistryObject<AbstractSpell> EXSANGUINATE = registerSpell(blood("exsanguinate", 22, 60, 12, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.BloodFx::exsanguinate));
    public static final RegistryObject<AbstractSpell> SCARLET_MOON = registerSpell(blood("scarlet_moon", 3, 100, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.BloodFx::scarletMoon));
    /** The ten Blood Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> BLOOD_SPELLS = List.of(
            CRIMSON_EDGE, HEMORRHAGE, SANGUINE_VOLLEY, TRANSFUSION, BLOOD_PACT, RED_TIDE, THORNED_VEINS, CRIMSON_BULWARK, EXSANGUINATE, SCARLET_MOON);

    // ------------------------------------------------------------------ Gravity Grimoire (an original grimoire: GravityFx)
    private static com.ironspellgrimoire.spells.BookSpell gravity(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.ENDER_RESOURCE,
                com.ironspellgrimoire.item.GravityGrimoireItem.class, "ui.iron_spell_grimoire.gravity_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> GRAVITY_BULLET = registerSpell(gravity("gravity_bullet", 3, 15, 9, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.GravityFx::gravityBullet));
    public static final RegistryObject<AbstractSpell> WEIGHTLESS_STEP = registerSpell(gravity("weightless_step", 7, 20, 8, "iron_spell_grimoire:light_step", com.ironspellgrimoire.server.grimoire.GravityFx::weightlessStep));
    public static final RegistryObject<AbstractSpell> CRUSHING_FIELD = registerSpell(gravity("crushing_field", 12, 35, 10, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.GravityFx::crushingField));
    public static final RegistryObject<AbstractSpell> REPULSE = registerSpell(gravity("repulse", 10, 30, 9, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.GravityFx::repulse));
    public static final RegistryObject<AbstractSpell> GRAVITY_WELL = registerSpell(gravity("gravity_well", 16, 45, 11, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.GravityFx::gravityWell));
    public static final RegistryObject<AbstractSpell> GRAVITY_LIFT = registerSpell(gravity("gravity_lift", 14, 40, 11, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.GravityFx::gravityLift));
    public static final RegistryObject<AbstractSpell> ORBITING_MASS = registerSpell(gravity("orbiting_mass", 18, 45, 10, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.GravityFx::orbitingMass));
    public static final RegistryObject<AbstractSpell> HEAVY_DESCENT = registerSpell(gravity("heavy_descent", 14, 40, 12, "iron_spell_grimoire:light_step", com.ironspellgrimoire.server.grimoire.GravityFx::heavyDescent));
    public static final RegistryObject<AbstractSpell> MASS_DOMAIN = registerSpell(gravity("mass_domain", 60, 80, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.GravityFx::massDomain));
    public static final RegistryObject<AbstractSpell> STARFALL_COLLAPSE = registerSpell(gravity("starfall_collapse", 45, 120, 16, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.GravityFx::starfallCollapse));
    /** The ten Gravity Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> GRAVITY_SPELLS = List.of(
            GRAVITY_BULLET, WEIGHTLESS_STEP, CRUSHING_FIELD, REPULSE, GRAVITY_WELL, GRAVITY_LIFT, ORBITING_MASS, HEAVY_DESCENT, MASS_DOMAIN, STARFALL_COLLAPSE);

    // ------------------------------------------------------------------ Sound Grimoire (an original grimoire: SoundFx)
    private static com.ironspellgrimoire.spells.BookSpell sound(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.EVOCATION_RESOURCE,
                com.ironspellgrimoire.item.SoundGrimoireItem.class, "ui.iron_spell_grimoire.sound_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> SONIC_PULSE = registerSpell(sound("sonic_pulse", 3, 15, 9, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.SoundFx::sonicPulse));
    public static final RegistryObject<AbstractSpell> ECHO_STEP = registerSpell(sound("echo_step", 6, 20, 8, "iron_spell_grimoire:light_step", com.ironspellgrimoire.server.grimoire.SoundFx::echoStep));
    public static final RegistryObject<AbstractSpell> TUNING_STRIKE = registerSpell(sound("tuning_strike", 5, 20, 9, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.SoundFx::tuningStrike));
    public static final RegistryObject<AbstractSpell> SOUND_BARRIER = registerSpell(sound("sound_barrier", 24, 40, 8, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.SoundFx::soundBarrier));
    public static final RegistryObject<AbstractSpell> SILENCE_FIELD = registerSpell(sound("silence_field", 18, 40, 9, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.SoundFx::silenceField));
    public static final RegistryObject<AbstractSpell> THUNDERCLAP = registerSpell(sound("thunderclap", 10, 30, 11, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.SoundFx::thunderclap));
    public static final RegistryObject<AbstractSpell> SONIC_LANCE = registerSpell(sound("sonic_lance", 12, 40, 12, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.SoundFx::sonicLance));
    public static final RegistryObject<AbstractSpell> ECHO_CHAMBER = registerSpell(sound("echo_chamber", 18, 50, 11, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.SoundFx::echoChamber));
    public static final RegistryObject<AbstractSpell> CRESCENDO = registerSpell(sound("crescendo", 60, 80, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.SoundFx::crescendoMode));
    public static final RegistryObject<AbstractSpell> FINAL_CHORD = registerSpell(sound("final_chord", 45, 120, 16, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.SoundFx::finalChord));
    /** The ten Sound Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> SOUND_SPELLS = List.of(
            SONIC_PULSE, ECHO_STEP, TUNING_STRIKE, SOUND_BARRIER, SILENCE_FIELD, THUNDERCLAP, SONIC_LANCE, ECHO_CHAMBER, CRESCENDO, FINAL_CHORD);

    // ------------------------------------------------------------------ Ink Grimoire (an original grimoire: InkFx)
    private static com.ironspellgrimoire.spells.BookSpell ink(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.EVOCATION_RESOURCE,
                com.ironspellgrimoire.item.InkGrimoireItem.class, "ui.iron_spell_grimoire.ink_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> BRUSH_STROKE = registerSpell(ink("brush_stroke", 3, 15, 10, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.InkFx::brushStroke));
    public static final RegistryObject<AbstractSpell> INK_SPLASH = registerSpell(ink("ink_splash", 5, 20, 9, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.InkFx::inkSplash));
    public static final RegistryObject<AbstractSpell> INK_SERPENT = registerSpell(ink("ink_serpent", 9, 30, 10, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.InkFx::inkSerpent));
    public static final RegistryObject<AbstractSpell> INK_BLOT = registerSpell(ink("ink_blot", 14, 35, 9, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.InkFx::inkBlot));
    public static final RegistryObject<AbstractSpell> SEAL_SCRIPT = registerSpell(ink("seal_script", 12, 35, 11, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.InkFx::sealScript));
    public static final RegistryObject<AbstractSpell> INK_BEASTS = registerSpell(ink("ink_beasts", 14, 40, 10, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.InkFx::inkBeasts));
    public static final RegistryObject<AbstractSpell> INK_RAIN = registerSpell(ink("ink_rain", 16, 45, 10, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.InkFx::inkRain));
    public static final RegistryObject<AbstractSpell> INK_WAVE = registerSpell(ink("ink_wave", 14, 45, 11, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.InkFx::inkWave));
    public static final RegistryObject<AbstractSpell> MASTERPIECE = registerSpell(ink("masterpiece", 60, 80, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.InkFx::masterpieceMode));
    public static final RegistryObject<AbstractSpell> GRAND_CALLIGRAPHY = registerSpell(ink("grand_calligraphy", 45, 120, 16, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.InkFx::grandCalligraphy));
    /** The ten Ink Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> INK_SPELLS = List.of(
            BRUSH_STROKE, INK_SPLASH, INK_SERPENT, INK_BLOT, SEAL_SCRIPT, INK_BEASTS, INK_RAIN, INK_WAVE, MASTERPIECE, GRAND_CALLIGRAPHY);

    // ------------------------------------------------------------------ Error Grimoire (an original grimoire: ErrorFx)
    private static com.ironspellgrimoire.spells.BookSpell error(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.ENDER_RESOURCE,
                com.ironspellgrimoire.item.ErrorGrimoireItem.class, "ui.iron_spell_grimoire.error_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> GLITCH_BOLT = registerSpell(error("glitch_bolt", 3, 15, 9, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.ErrorFx::glitchBolt));
    public static final RegistryObject<AbstractSpell> FRAME_SKIP = registerSpell(error("frame_skip", 7, 20, 8, "iron_spell_grimoire:light_step", com.ironspellgrimoire.server.grimoire.ErrorFx::frameSkip));
    public static final RegistryObject<AbstractSpell> CORRUPTED_THREADS = registerSpell(error("corrupted_threads", 12, 35, 10, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.ErrorFx::corruptedThreads));
    public static final RegistryObject<AbstractSpell> LAG_SPIKE = registerSpell(error("lag_spike", 12, 35, 10, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.ErrorFx::lagSpike));
    public static final RegistryObject<AbstractSpell> COPY_PASTE = registerSpell(error("copy_paste", 10, 30, 10, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.ErrorFx::copyPaste));
    public static final RegistryObject<AbstractSpell> CRASH_ZONE = registerSpell(error("crash_zone", 16, 40, 10, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.ErrorFx::crashZone));
    public static final RegistryObject<AbstractSpell> ERROR_WINDOWS = registerSpell(error("error_windows", 14, 40, 11, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.ErrorFx::errorWindows));
    public static final RegistryObject<AbstractSpell> BLUE_SCREEN = registerSpell(error("blue_screen", 18, 50, 12, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.ErrorFx::blueScreen));
    public static final RegistryObject<AbstractSpell> FATAL_ERROR = registerSpell(error("fatal_error", 60, 80, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.ErrorFx::fatalError));
    public static final RegistryObject<AbstractSpell> SYSTEM_CRASH = registerSpell(error("system_crash", 45, 120, 16, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.ErrorFx::systemCrash));
    /** The ten Error Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> ERROR_SPELLS = List.of(
            GLITCH_BOLT, FRAME_SKIP, CORRUPTED_THREADS, LAG_SPIKE, COPY_PASTE, CRASH_ZONE, ERROR_WINDOWS, BLUE_SCREEN, FATAL_ERROR, SYSTEM_CRASH);

    // ------------------------------------------------------------------ Treasure Grimoire (an original grimoire: TreasureFx)
    private static com.ironspellgrimoire.spells.BookSpell treasure(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.HOLY_RESOURCE,
                com.ironspellgrimoire.item.TreasureGrimoireItem.class, "ui.iron_spell_grimoire.treasure_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> VAULT_VOLLEY = registerSpell(treasure("vault_volley", 3, 15, 10, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.TreasureFx::vaultVolley));
    public static final RegistryObject<AbstractSpell> GILDED_SPEAR = registerSpell(treasure("gilded_spear", 6, 25, 11, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.TreasureFx::gildedSpear));
    public static final RegistryObject<AbstractSpell> VAULT_CHAINS = registerSpell(treasure("vault_chains", 14, 35, 9, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.TreasureFx::vaultChains));
    public static final RegistryObject<AbstractSpell> BLADE_WALL = registerSpell(treasure("blade_wall", 18, 40, 9, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.TreasureFx::bladeWall));
    public static final RegistryObject<AbstractSpell> BLADE_RAIN = registerSpell(treasure("blade_rain", 14, 40, 10, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.TreasureFx::bladeRain));
    public static final RegistryObject<AbstractSpell> SEEKING_BLADES = registerSpell(treasure("seeking_blades", 12, 40, 10, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.TreasureFx::seekingBlades));
    public static final RegistryObject<AbstractSpell> TREASURE_BARRAGE = registerSpell(treasure("treasure_barrage", 16, 50, 11, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.TreasureFx::treasureBarrage));
    public static final RegistryObject<AbstractSpell> VAULT_AEGIS = registerSpell(treasure("vault_aegis", 24, 45, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.TreasureFx::vaultAegis));
    public static final RegistryObject<AbstractSpell> KINGS_VAULT = registerSpell(treasure("kings_vault", 60, 80, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.TreasureFx::kingsVault));
    public static final RegistryObject<AbstractSpell> VAULT_BREAKER = registerSpell(treasure("vault_breaker", 45, 120, 16, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.TreasureFx::vaultBreaker));
    /** The ten Treasure Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> TREASURE_SPELLS = List.of(
            VAULT_VOLLEY, GILDED_SPEAR, VAULT_CHAINS, BLADE_WALL, BLADE_RAIN, SEEKING_BLADES, TREASURE_BARRAGE, VAULT_AEGIS, KINGS_VAULT, VAULT_BREAKER);

    // ------------------------------------------------------------------ Chain Grimoire (an original grimoire: ChainFx)
    private static com.ironspellgrimoire.spells.BookSpell chain(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.HOLY_RESOURCE,
                com.ironspellgrimoire.item.ChainGrimoireItem.class, "ui.iron_spell_grimoire.chain_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> CHAIN_LASH = registerSpell(chain("chain_lash", 3, 15, 10, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.ChainFx::chainLash));
    public static final RegistryObject<AbstractSpell> BINDING_CHAIN = registerSpell(chain("binding_chain", 10, 30, 8, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.ChainFx::bindingChain));
    public static final RegistryObject<AbstractSpell> DOWSING_CHAIN = registerSpell(chain("dowsing_chain", 16, 30, 7, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.ChainFx::dowsingChain));
    public static final RegistryObject<AbstractSpell> HEALING_CHAIN = registerSpell(chain("healing_chain", 14, 35, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.ChainFx::healingChain));
    public static final RegistryObject<AbstractSpell> JUDGMENT_CHAIN = registerSpell(chain("judgment_chain", 14, 40, 11, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.ChainFx::judgmentChain));
    public static final RegistryObject<AbstractSpell> STEALING_CHAIN = registerSpell(chain("stealing_chain", 12, 35, 10, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.ChainFx::stealingChain));
    public static final RegistryObject<AbstractSpell> CHAIN_NET = registerSpell(chain("chain_net", 16, 45, 10, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.ChainFx::chainNet));
    public static final RegistryObject<AbstractSpell> ANCHOR_CHAIN = registerSpell(chain("anchor_chain", 10, 30, 10, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.ChainFx::anchorChain));
    public static final RegistryObject<AbstractSpell> CHAIN_RESTRICTION = registerSpell(chain("restriction", 60, 80, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.ChainFx::restriction));
    public static final RegistryObject<AbstractSpell> THOUSAND_CHAINS = registerSpell(chain("thousand_chains", 45, 120, 16, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.ChainFx::thousandChains));
    /** The ten Chain Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> CHAIN_SPELLS = List.of(
            CHAIN_LASH, BINDING_CHAIN, DOWSING_CHAIN, HEALING_CHAIN, JUDGMENT_CHAIN, STEALING_CHAIN, CHAIN_NET, ANCHOR_CHAIN, CHAIN_RESTRICTION, THOUSAND_CHAINS);

    // ------------------------------------------------------------------ Hunter Grimoire (an original grimoire: HunterFx)
    private static com.ironspellgrimoire.spells.BookSpell hunter(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.BLOOD_RESOURCE,
                com.ironspellgrimoire.item.HunterGrimoireItem.class, "ui.iron_spell_grimoire.hunter_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> SAW_CLEAVE = registerSpell(hunter("saw_cleave", 3, 15, 10, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.HunterFx::sawCleave));
    public static final RegistryObject<AbstractSpell> TRICK_SWITCH = registerSpell(hunter("trick_switch", 6, 20, 10, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.HunterFx::trickSwitch));
    public static final RegistryObject<AbstractSpell> SILVER_SHOT = registerSpell(hunter("silver_shot", 5, 20, 9, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.HunterFx::silverShot));
    public static final RegistryObject<AbstractSpell> HUNTER_QUICKSTEP = registerSpell(hunter("quickstep", 5, 15, 0, "iron_spell_grimoire:light_step", com.ironspellgrimoire.server.grimoire.HunterFx::quickstep));
    public static final RegistryObject<AbstractSpell> VISCERAL_STRIKE = registerSpell(hunter("visceral_strike", 12, 35, 11, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.HunterFx::visceralStrike));
    public static final RegistryObject<AbstractSpell> HUNTERS_MARK = registerSpell(hunter("hunters_mark", 14, 30, 8, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.HunterFx::huntersMark));
    public static final RegistryObject<AbstractSpell> RENDING_SPIN = registerSpell(hunter("rending_spin", 12, 40, 10, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.HunterFx::rendingSpin));
    public static final RegistryObject<AbstractSpell> BLOOD_VOLLEY = registerSpell(hunter("blood_volley", 14, 30, 11, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.HunterFx::bloodVolley));
    public static final RegistryObject<AbstractSpell> BLOOD_MOON_HUNT = registerSpell(hunter("blood_moon_hunt", 60, 80, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.HunterFx::bloodMoonHunt));
    public static final RegistryObject<AbstractSpell> NIGHTMARE_CLEAVE = registerSpell(hunter("nightmare_cleave", 45, 120, 16, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.HunterFx::nightmareCleave));
    /** The ten Hunter Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> HUNTER_SPELLS = List.of(
            SAW_CLEAVE, TRICK_SWITCH, SILVER_SHOT, HUNTER_QUICKSTEP, VISCERAL_STRIKE, HUNTERS_MARK, RENDING_SPIN, BLOOD_VOLLEY, BLOOD_MOON_HUNT, NIGHTMARE_CLEAVE);

    // ------------------------------------------------------------------ Void Grimoire (an original grimoire: VoidFx)
    private static com.ironspellgrimoire.spells.BookSpell voidBook(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.ENDER_RESOURCE,
                com.ironspellgrimoire.item.VoidGrimoireItem.class, "ui.iron_spell_grimoire.void_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> VOID_ERASE = registerSpell(voidBook("erase", 3, 15, 10, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.VoidFx::erase));
    public static final RegistryObject<AbstractSpell> NULL_STEP = registerSpell(voidBook("null_step", 7, 20, 8, "iron_spell_grimoire:light_step", com.ironspellgrimoire.server.grimoire.VoidFx::nullStep));
    public static final RegistryObject<AbstractSpell> VOID_UNMAKE = registerSpell(voidBook("unmake", 12, 35, 9, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.VoidFx::unmakeSpell));
    public static final RegistryObject<AbstractSpell> VOID_NULLIFY = registerSpell(voidBook("nullify", 14, 35, 9, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.VoidFx::nullify));
    public static final RegistryObject<AbstractSpell> VOID_SEAM = registerSpell(voidBook("seam", 12, 35, 10, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.VoidFx::seamSpell));
    public static final RegistryObject<AbstractSpell> VOID_ABSENCE = registerSpell(voidBook("absence", 20, 45, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.VoidFx::absenceSpell));
    public static final RegistryObject<AbstractSpell> VOID_LANCE = registerSpell(voidBook("void_lance", 14, 45, 11, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.VoidFx::voidLance));
    public static final RegistryObject<AbstractSpell> VOID_DELETE = registerSpell(voidBook("delete", 18, 50, 12, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.VoidFx::deleteSpell));
    public static final RegistryObject<AbstractSpell> VOID_EMPTINESS = registerSpell(voidBook("emptiness", 60, 80, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.VoidFx::emptinessMode));
    public static final RegistryObject<AbstractSpell> ORIGIN_ZERO = registerSpell(voidBook("origin_zero", 45, 120, 16, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.VoidFx::originZero));
    /** The ten Void Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> VOID_SPELLS = List.of(
            VOID_ERASE, NULL_STEP, VOID_UNMAKE, VOID_NULLIFY, VOID_SEAM, VOID_ABSENCE, VOID_LANCE, VOID_DELETE, VOID_EMPTINESS, ORIGIN_ZERO);

    // ------------------------------------------------------------------ Gambler Grimoire (an original grimoire: GamblerFx)
    private static com.ironspellgrimoire.spells.BookSpell gambler(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.EVOCATION_RESOURCE,
                com.ironspellgrimoire.item.GamblerGrimoireItem.class, "ui.iron_spell_grimoire.gambler_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> COIN_TOSS = registerSpell(gambler("coin_toss", 3, 15, 10, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.GamblerFx::coinToss));
    public static final RegistryObject<AbstractSpell> DOUBLE_OR_NOTHING = registerSpell(gambler("double_or_nothing", 10, 20, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.GamblerFx::doubleOrNothing));
    public static final RegistryObject<AbstractSpell> GAMBLER_ROULETTE = registerSpell(gambler("roulette", 12, 35, 10, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.GamblerFx::roulette));
    public static final RegistryObject<AbstractSpell> CHIP_SHOT = registerSpell(gambler("chip_shot", 6, 25, 9, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.GamblerFx::chipShot));
    public static final RegistryObject<AbstractSpell> LUCKY_SEVEN = registerSpell(gambler("lucky_seven", 14, 40, 10, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.GamblerFx::luckySeven));
    public static final RegistryObject<AbstractSpell> SLOT_MACHINE = registerSpell(gambler("slot_machine", 16, 45, 11, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.GamblerFx::slotMachine));
    public static final RegistryObject<AbstractSpell> LOADED_DICE = registerSpell(gambler("loaded_dice", 10, 30, 10, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.GamblerFx::loadedDice));
    public static final RegistryObject<AbstractSpell> GAMBLER_INSURANCE = registerSpell(gambler("insurance", 24, 45, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.GamblerFx::insurance));
    public static final RegistryObject<AbstractSpell> ALL_IN = registerSpell(gambler("all_in", 60, 80, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.GamblerFx::allInMode));
    public static final RegistryObject<AbstractSpell> GAMBLER_JACKPOT = registerSpell(gambler("jackpot", 45, 120, 16, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.GamblerFx::jackpot));
    /** The ten Gambler Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> GAMBLER_SPELLS = List.of(
            COIN_TOSS, DOUBLE_OR_NOTHING, GAMBLER_ROULETTE, CHIP_SHOT, LUCKY_SEVEN, SLOT_MACHINE, LOADED_DICE, GAMBLER_INSURANCE, ALL_IN, GAMBLER_JACKPOT);

    // ------------------------------------------------------------------ Tarot Grimoire (an original grimoire: TarotFx)
    private static com.ironspellgrimoire.spells.BookSpell tarot(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.NATURE_RESOURCE,
                com.ironspellgrimoire.item.TarotGrimoireItem.class, "ui.iron_spell_grimoire.tarot_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> DRAW_CARD = registerSpell(tarot("draw_card", 4, 20, 10, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.TarotFx::drawCard));
    public static final RegistryObject<AbstractSpell> THE_MAGICIAN = registerSpell(tarot("the_magician", 6, 25, 10, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.TarotFx::magicianCard));
    public static final RegistryObject<AbstractSpell> THE_TOWER = registerSpell(tarot("the_tower", 14, 40, 11, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.TarotFx::towerCard));
    public static final RegistryObject<AbstractSpell> THE_STAR = registerSpell(tarot("the_star", 18, 40, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.TarotFx::starCard));
    public static final RegistryObject<AbstractSpell> DEATH_CARD = registerSpell(tarot("death_card", 12, 35, 10, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.TarotFx::deathCard));
    public static final RegistryObject<AbstractSpell> WHEEL_OF_FORTUNE = registerSpell(tarot("wheel_of_fortune", 20, 40, 6, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.TarotFx::wheelCard));
    public static final RegistryObject<AbstractSpell> THE_HANGED_MAN = registerSpell(tarot("the_hanged_man", 14, 35, 9, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.TarotFx::hangedCard));
    public static final RegistryObject<AbstractSpell> THREE_CARD_SPREAD = registerSpell(tarot("three_card_spread", 16, 50, 10, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.TarotFx::threeCardSpread));
    public static final RegistryObject<AbstractSpell> THE_WORLD = registerSpell(tarot("the_world", 60, 80, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.TarotFx::worldMode));
    public static final RegistryObject<AbstractSpell> TAROT_JUDGEMENT = registerSpell(tarot("judgement", 45, 120, 16, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.TarotFx::judgementCard));
    /** The ten Tarot Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> TAROT_SPELLS = List.of(
            DRAW_CARD, THE_MAGICIAN, THE_TOWER, THE_STAR, DEATH_CARD, WHEEL_OF_FORTUNE, THE_HANGED_MAN, THREE_CARD_SPREAD, THE_WORLD, TAROT_JUDGEMENT);

    // ------------------------------------------------------------------ Abyss Grimoire (an original grimoire: AbyssFx)
    private static com.ironspellgrimoire.spells.BookSpell abyss(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.ICE_RESOURCE,
                com.ironspellgrimoire.item.AbyssGrimoireItem.class, "ui.iron_spell_grimoire.abyss_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> CRUSHING_PRESSURE = registerSpell(abyss("crushing_pressure", 4, 18, 10, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.AbyssFx::crushingPressure));
    public static final RegistryObject<AbstractSpell> ANGLERS_LURE = registerSpell(abyss("anglers_lure", 10, 30, 10, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.AbyssFx::anglersLure));
    public static final RegistryObject<AbstractSpell> ABYSSAL_GRASP = registerSpell(abyss("abyssal_grasp", 12, 35, 9, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.AbyssFx::abyssalGrasp));
    public static final RegistryObject<AbstractSpell> ABYSS_UNDERTOW = registerSpell(abyss("undertow", 10, 30, 10, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.AbyssFx::undertowSpell));
    public static final RegistryObject<AbstractSpell> ABYSSAL_DIVE = registerSpell(abyss("abyssal_dive", 8, 25, 9, "iron_spell_grimoire:light_step", com.ironspellgrimoire.server.grimoire.AbyssFx::abyssalDive));
    public static final RegistryObject<AbstractSpell> DEPTH_CHARGE = registerSpell(abyss("depth_charge", 12, 40, 11, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.AbyssFx::depthCharge));
    public static final RegistryObject<AbstractSpell> ABYSS_LEVIATHAN = registerSpell(abyss("leviathan", 16, 50, 11, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.AbyssFx::leviathanSpell));
    public static final RegistryObject<AbstractSpell> HADAL_WEIGHT = registerSpell(abyss("hadal_weight", 14, 35, 9, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.AbyssFx::hadalWeight));
    public static final RegistryObject<AbstractSpell> BIOLUMINESCENCE = registerSpell(abyss("bioluminescence", 60, 80, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.AbyssFx::bioluminescence));
    public static final RegistryObject<AbstractSpell> THE_TRENCH = registerSpell(abyss("the_trench", 45, 120, 16, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.AbyssFx::theTrench));
    /** The ten Abyss Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> ABYSS_SPELLS = List.of(
            CRUSHING_PRESSURE, ANGLERS_LURE, ABYSSAL_GRASP, ABYSS_UNDERTOW, ABYSSAL_DIVE, DEPTH_CHARGE, ABYSS_LEVIATHAN, HADAL_WEIGHT, BIOLUMINESCENCE, THE_TRENCH);

    // ------------------------------------------------------------------ Mech Grimoire (an original grimoire: MechFx)
    private static com.ironspellgrimoire.spells.BookSpell mech(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.FIRE_RESOURCE,
                com.ironspellgrimoire.item.MechGrimoireItem.class, "ui.iron_spell_grimoire.mech_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> RIVET_BARRAGE = registerSpell(mech("rivet_barrage", 3, 15, 10, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.MechFx::rivetBarrage));
    public static final RegistryObject<AbstractSpell> THRUSTER_DASH = registerSpell(mech("thruster_dash", 7, 20, 9, "iron_spell_grimoire:light_step", com.ironspellgrimoire.server.grimoire.MechFx::thrusterDash));
    public static final RegistryObject<AbstractSpell> ROCKET_FIST = registerSpell(mech("rocket_fist", 8, 30, 10, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.MechFx::rocketFist));
    public static final RegistryObject<AbstractSpell> PISTON_STOMP = registerSpell(mech("piston_stomp", 10, 30, 10, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.MechFx::pistonStomp));
    public static final RegistryObject<AbstractSpell> BULWARK_PLATING = registerSpell(mech("bulwark_plating", 20, 40, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.MechFx::bulwarkPlating));
    public static final RegistryObject<AbstractSpell> MISSILE_SWARM = registerSpell(mech("missile_swarm", 14, 45, 10, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.MechFx::missileSwarm));
    public static final RegistryObject<AbstractSpell> MECH_OVERCLOCK = registerSpell(mech("overclock", 20, 40, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.MechFx::overclockSpell));
    public static final RegistryObject<AbstractSpell> RAIL_CANNON = registerSpell(mech("rail_cannon", 16, 50, 12, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.MechFx::railCannon));
    public static final RegistryObject<AbstractSpell> MECH_PILOT = registerSpell(mech("pilot", 60, 80, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.MechFx::pilotMode));
    public static final RegistryObject<AbstractSpell> TITAN_BUSTER = registerSpell(mech("titan_buster", 45, 120, 16, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.MechFx::titanBuster));
    /** The ten Mech Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> MECH_SPELLS = List.of(
            RIVET_BARRAGE, THRUSTER_DASH, ROCKET_FIST, PISTON_STOMP, BULWARK_PLATING, MISSILE_SWARM, MECH_OVERCLOCK, RAIL_CANNON, MECH_PILOT, TITAN_BUSTER);

    // ------------------------------------------------------------------ Weather Grimoire (an original grimoire: WeatherFx)
    private static com.ironspellgrimoire.spells.BookSpell weather(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.LIGHTNING_RESOURCE,
                com.ironspellgrimoire.item.WeatherGrimoireItem.class, "ui.iron_spell_grimoire.weather_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> WEATHER_SUNBEAM = registerSpell(weather("sunbeam", 5, 20, 10, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.WeatherFx::sunbeamSpell));
    public static final RegistryObject<AbstractSpell> WEATHER_DOWNPOUR = registerSpell(weather("downpour", 12, 35, 9, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.WeatherFx::downpour));
    public static final RegistryObject<AbstractSpell> THUNDER_STRIKE = registerSpell(weather("thunder_strike", 8, 30, 11, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.WeatherFx::thunderclap));
    public static final RegistryObject<AbstractSpell> WEATHER_HAILSTORM = registerSpell(weather("hailstorm", 12, 40, 10, "iron_spell_grimoire:light_arrows", com.ironspellgrimoire.server.grimoire.WeatherFx::hailstorm));
    public static final RegistryObject<AbstractSpell> WEATHER_GALE = registerSpell(weather("gale", 8, 25, 9, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.WeatherFx::galeSpell));
    public static final RegistryObject<AbstractSpell> FOG_BANK = registerSpell(weather("fog_bank", 20, 40, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.WeatherFx::fogBank));
    public static final RegistryObject<AbstractSpell> WEATHER_CYCLONE = registerSpell(weather("cyclone", 14, 45, 10, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.WeatherFx::cycloneSpell));
    public static final RegistryObject<AbstractSpell> WEATHER_RAINBOW = registerSpell(weather("rainbow", 18, 40, 6, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.WeatherFx::rainbowSpell));
    public static final RegistryObject<AbstractSpell> EYE_OF_THE_STORM = registerSpell(weather("eye_of_the_storm", 60, 80, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.WeatherFx::eyeOfTheStorm));
    public static final RegistryObject<AbstractSpell> WEATHER_CATACLYSM = registerSpell(weather("cataclysm", 45, 120, 16, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.WeatherFx::cataclysmSpell));
    /** The ten Weather Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> WEATHER_SPELLS = List.of(
            WEATHER_SUNBEAM, WEATHER_DOWNPOUR, THUNDER_STRIKE, WEATHER_HAILSTORM, WEATHER_GALE, FOG_BANK, WEATHER_CYCLONE, WEATHER_RAINBOW, EYE_OF_THE_STORM, WEATHER_CATACLYSM);

    // ------------------------------------------------------------------ Overdrive Grimoire (an original grimoire: OverdriveFx)
    private static com.ironspellgrimoire.spells.BookSpell overdrive(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx, boolean sword) {
        com.ironspellgrimoire.spells.BookSpell s = new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.LIGHTNING_RESOURCE,   // not eldritch: that school must be learned first
                com.ironspellgrimoire.item.OverdriveGrimoireItem.class, "ui.iron_spell_grimoire.overdrive_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
        return sword ? s.gate(com.ironspellgrimoire.server.grimoire.OverdriveFx::holding, "Needs the Heartline in your hand - draw it first") : s;   // sword-only pages
    }
    public static final RegistryObject<AbstractSpell> OVERDRIVE_DRAW_HEARTLINE = registerSpell(overdrive("draw_heartline", 2, 10, 0, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.OverdriveFx::drawHeartline, false));
    public static final RegistryObject<AbstractSpell> OVERDRIVE_PULSE_CUT = registerSpell(overdrive("pulse_cut", 3, 15, 10, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.OverdriveFx::thunderDraw, true));
    public static final RegistryObject<AbstractSpell> OVERDRIVE_ADRENALINE_RUSH = registerSpell(overdrive("adrenaline_rush", 6, 20, 9, "iron_spell_grimoire:light_step", com.ironspellgrimoire.server.grimoire.OverdriveFx::adrenalineRush, true));
    public static final RegistryObject<AbstractSpell> OVERDRIVE_HEARTBEAT = registerSpell(overdrive("heartbeat", 10, 30, 9, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.OverdriveFx::readPulse, true));
    public static final RegistryObject<AbstractSpell> OVERDRIVE_FLATLINE = registerSpell(overdrive("flatline", 10, 30, 11, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.OverdriveFx::flatlineThrust, true));
    public static final RegistryObject<AbstractSpell> OVERDRIVE_TACHYCARDIA = registerSpell(overdrive("tachycardia", 14, 40, 10, "iron_spell_grimoire:light_sword", com.ironspellgrimoire.server.grimoire.OverdriveFx::tachycardia, true));
    public static final RegistryObject<AbstractSpell> OVERDRIVE_SECOND_WIND = registerSpell(overdrive("second_wind", 20, 30, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.OverdriveFx::secondWind, true));
    public static final RegistryObject<AbstractSpell> OVERDRIVE_RIBBON_BIND = registerSpell(overdrive("ribbon_bind", 10, 25, 9, "iron_spell_grimoire:light_whip", com.ironspellgrimoire.server.grimoire.OverdriveFx::ribbonBind, true));
    public static final RegistryObject<AbstractSpell> OVERDRIVE_REDLINE = registerSpell(overdrive("redline", 150, 90, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.OverdriveFx::lastMinute, true));
    public static final RegistryObject<AbstractSpell> OVERDRIVE_FINAL_BEAT = registerSpell(overdrive("final_beat", 45, 120, 16, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.OverdriveFx::finalBeat, true)
            .gate(com.ironspellgrimoire.server.grimoire.OverdriveFx::finalReady, "Only in your Last Minute - with the Heartline in hand"));
    /** The ten Overdrive Grimoire spells, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> OVERDRIVE_SPELLS = List.of(
            OVERDRIVE_DRAW_HEARTLINE, OVERDRIVE_PULSE_CUT, OVERDRIVE_ADRENALINE_RUSH, OVERDRIVE_HEARTBEAT, OVERDRIVE_FLATLINE, OVERDRIVE_TACHYCARDIA, OVERDRIVE_SECOND_WIND, OVERDRIVE_RIBBON_BIND, OVERDRIVE_REDLINE, OVERDRIVE_FINAL_BEAT);

    // ------------------------------------------------------------------ Shadow Grimoire (raise the slain as your shadows: ShadowFx, ShadowArmy)
    private static com.ironspellgrimoire.spells.BookSpell shadow(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.ENDER_RESOURCE,
                com.ironspellgrimoire.item.ShadowGrimoireItem.class, "ui.iron_spell_grimoire.shadow_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> SHADOW_RISE = registerSpell(shadow("rise", 2, 20, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.ShadowFx::rise));
    public static final RegistryObject<AbstractSpell> SHADOW_EXCHANGE = registerSpell(shadow("shadow_exchange", 6, 15, 0, "iron_spell_grimoire:light_step", com.ironspellgrimoire.server.grimoire.ShadowFx::shadowExchange));
    public static final RegistryObject<AbstractSpell> SHADOW_STEP = registerSpell(shadow("umbral_step", 5, 20, 9, "iron_spell_grimoire:light_step", com.ironspellgrimoire.server.grimoire.ShadowFx::umbralStep));
    public static final RegistryObject<AbstractSpell> SHADOW_HAND = registerSpell(shadow("unseen_hand", 10, 30, 10, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.ShadowFx::unseenHand));
    public static final RegistryObject<AbstractSpell> SHADOW_GATE = registerSpell(shadow("gate_of_shade", 4, 10, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.ShadowFx::gateOfShade));
    public static final RegistryObject<AbstractSpell> SHADOW_HUNT = registerSpell(shadow("command_hunt", 8, 25, 6, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.ShadowFx::commandHunt));
    public static final RegistryObject<AbstractSpell> SHADOW_VEIL = registerSpell(shadow("veil", 14, 25, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.ShadowFx::veil));
    public static final RegistryObject<AbstractSpell> SHADOW_STATUS = registerSpell(shadow("status", 1, 0, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.HunterAscension::openStatus));
    public static final RegistryObject<AbstractSpell> SHADOW_MARKET = registerSpell(shadow("market", 1, 0, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.HunterAscension::openMarket));
    public static final RegistryObject<AbstractSpell> SHADOW_GRIP = registerSpell(shadow("sovereigns_grip", 12, 35, 12, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.ShadowFx::sovereignsGrip));
    public static final RegistryObject<AbstractSpell> SHADOW_STEP_TO = registerSpell(shadow("shadow_step", 8, 25, 0, "iron_spell_grimoire:light_step", com.ironspellgrimoire.server.grimoire.ShadowFx::shadowStep));
    public static final RegistryObject<AbstractSpell> SHADOW_ROAR = registerSpell(shadow("dread_roar", 30, 45, 0, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.ShadowFx::dreadRoar));
    public static final RegistryObject<AbstractSpell> SHADOW_MANTLE = registerSpell(shadow("mantle_of_shades", 60, 60, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.ShadowFx::mantleOfShades));
    public static final RegistryObject<AbstractSpell> SHADOW_RANKS = registerSpell(shadow("ranks_of_shade", 25, 45, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.ShadowFx::ranksOfShade));
    public static final RegistryObject<AbstractSpell> SHADOW_RALLY = registerSpell(shadow("rally_of_the_fallen", 60, 70, 0, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.ShadowFx::rallyOfTheFallen));
    public static final RegistryObject<AbstractSpell> SHADOW_DOMAIN = registerSpell(shadow("sovereigns_domain", 120, 90, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.ShadowFx::sovereignsDomain));
    public static final RegistryObject<AbstractSpell> SHADOW_LEGION = registerSpell(shadow("night_legion", 50, 120, 14, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.ShadowFx::nightLegion));
    /** The fifteen Shadow Grimoire spells, in the order they fill the book (Status and Market are on the G wheel now; the
     *  two spells stay registered so books that already hold those pages keep working). */
    public static final List<RegistryObject<AbstractSpell>> SHADOW_SPELLS = List.of(
            SHADOW_RISE, SHADOW_EXCHANGE, SHADOW_STEP, SHADOW_GRIP, SHADOW_HAND, SHADOW_GATE, SHADOW_STEP_TO,
            SHADOW_HUNT, SHADOW_VEIL, SHADOW_ROAR, SHADOW_RANKS, SHADOW_RALLY, SHADOW_MANTLE, SHADOW_DOMAIN, SHADOW_LEGION);

    // ------------------------------------------------------------------ Parasite Grimoire (a living strain: ParasiteFx)
    private static com.ironspellgrimoire.spells.BookSpell parasite(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.BLOOD_RESOURCE,
                com.ironspellgrimoire.item.ParasiteGrimoireItem.class, "ui.iron_spell_grimoire.parasite_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> PARASITE_CONSUME = registerSpell(parasite("consume", 3, 15, 8, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.ParasiteFx::consume));
    public static final RegistryObject<AbstractSpell> PARASITE_EVOLUTION = registerSpell(parasite("evolution", 1, 0, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.ParasiteFx::evolution));
    public static final RegistryObject<AbstractSpell> PARASITE_BARRAGE = registerSpell(parasite("marrow_barrage", 18, 45, 7, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.ParasiteFx::marrowBarrage)
            .gate(com.ironspellgrimoire.server.grimoire.ParasiteFx::canBarrage, "Needs more biomass"));
    public static final RegistryObject<AbstractSpell> PARASITE_FIELD = registerSpell(parasite("grasping_field", 25, 50, 6, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.ParasiteFx::graspingField)
            .gate(com.ironspellgrimoire.server.grimoire.ParasiteFx::canField, "Needs more biomass"));
    public static final RegistryObject<AbstractSpell> PARASITE_STORM = registerSpell(parasite("spine_storm", 30, 60, 10, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.ParasiteFx::spineStorm)
            .gate(com.ironspellgrimoire.server.grimoire.ParasiteFx::canStorm, "Needs more biomass"));
    public static final RegistryObject<AbstractSpell> PARASITE_COLLAPSE = registerSpell(parasite("collapse_core", 30, 55, 9, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.ParasiteMoves::collapseCore)
            .gate(com.ironspellgrimoire.server.grimoire.ParasiteFx::canCollapse, "Needs more biomass"));
    public static final RegistryObject<AbstractSpell> PARASITE_PACK = registerSpell(parasite("pack_call", 60, 40, 0, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.ParasiteMoves::packCall)
            .gate(com.ironspellgrimoire.server.grimoire.ParasiteFx::canPack, "Needs more biomass"));
    /** The seven Parasite Grimoire pages, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> PARASITE_SPELLS = List.of(
            PARASITE_CONSUME, PARASITE_EVOLUTION, PARASITE_BARRAGE, PARASITE_FIELD, PARASITE_PACK, PARASITE_STORM, PARASITE_COLLAPSE);

    // ------------------------------------------------------------------ Hunger Blade Grimoire (a living sword: HungerFx)
    private static com.ironspellgrimoire.spells.BookSpell hunger(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.BLOOD_RESOURCE,
                com.ironspellgrimoire.item.HungerGrimoireItem.class, "ui.iron_spell_grimoire.hunger_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> HUNGER_DRAW = registerSpell(hunger("draw_blade", 1, 0, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.HungerFx::draw));
    public static final RegistryObject<AbstractSpell> HUNGER_GNASH = registerSpell(hunger("gnash", 4, 15, 10, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.HungerFx::gnash)
            .gate(com.ironspellgrimoire.server.grimoire.HungerFx::canStrike, "Draw the blade first"));
    public static final RegistryObject<AbstractSpell> HUNGER_FEAST = registerSpell(hunger("feast", 10, 30, 10, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.HungerFx::feast)
            .gate(com.ironspellgrimoire.server.grimoire.HungerFx::canStrike, "Draw the blade first"));
    public static final RegistryObject<AbstractSpell> HUNGER_UNLEASH = registerSpell(hunger("unleash", 35, 70, 10, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.HungerFx::unleash)
            .gate(com.ironspellgrimoire.server.grimoire.HungerFx::canStrike, "Draw the blade first"));
    public static final RegistryObject<AbstractSpell> HUNGER_BLADE_PAGE = registerSpell(hunger("the_blade", 1, 0, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.HungerFx::theBlade));
    public static final RegistryObject<AbstractSpell> HUNGER_DOMAIN = registerSpell(hunger("hunger_domain", 90, 120, 10, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.HungerFx::hungerDomain)
            .gate(com.ironspellgrimoire.server.grimoire.HungerFx::canDomain, "Needs the blade drawn and a stage 6 sword grown"));
    /** The six Hunger Blade Grimoire pages, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> HUNGER_SPELLS = List.of(HUNGER_DRAW, HUNGER_GNASH, HUNGER_FEAST, HUNGER_UNLEASH, HUNGER_BLADE_PAGE, HUNGER_DOMAIN);

    // ------------------------------------------------------------------ Masked Twins Grimoire (two masks, one soul: TwinsFx)
    private static com.ironspellgrimoire.spells.BookSpell twins(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.HOLY_RESOURCE,
                com.ironspellgrimoire.item.TwinsGrimoireItem.class, "ui.iron_spell_grimoire.twins_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> TWINS_SWAP = registerSpell(twins("twin_swap", 1, 0, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.TwinsFx::swapPage));
    public static final RegistryObject<AbstractSpell> TWINS_ARTS = registerSpell(twins("twin_arts", 1, 0, 10, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.TwinsFx::artsPage));
    public static final RegistryObject<AbstractSpell> TWINS_STRIKE = registerSpell(twins("twin_strike", 12, 40, 10, "iron_spell_grimoire:light_conviction", com.ironspellgrimoire.server.grimoire.TwinsArts::twinStrike)
            .gate(com.ironspellgrimoire.server.grimoire.TwinsFx::canStrike, "Both twins must reach level 10"));
    public static final RegistryObject<AbstractSpell> TWINS_ECLIPSE = registerSpell(twins("eclipse_union", 300, 150, 10, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.TwinsArts::eclipseUnion)
            .gate(com.ironspellgrimoire.server.grimoire.TwinsFx::canEclipse, "Both twins at level 40, and the Twin Wardens beaten"));
    public static final RegistryObject<AbstractSpell> TWINS_MASKS = registerSpell(twins("the_masks", 1, 0, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.TwinsFx::theMasks));
    public static final RegistryObject<AbstractSpell> TWINS_NOON = registerSpell(twins("high_noon", 180, 120, 10, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.TwinsFx::highNoon)
            .gate(com.ironspellgrimoire.server.grimoire.TwinsFx::canNoon, "Wear Sol's mask, at level 40"));
    public static final RegistryObject<AbstractSpell> TWINS_EVENTIDE = registerSpell(twins("eventide", 180, 120, 10, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.TwinsFx::eventide)
            .gate(com.ironspellgrimoire.server.grimoire.TwinsFx::canEventide, "Wear Nyx's mask, at level 40"));
    // ---- the Architect of Ruin Grimoire (server/FortressFx): the pages keep their own cooldowns and mana
    private static com.ironspellgrimoire.spells.BookSpell architect(String id, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.EVOCATION_RESOURCE,
                com.ironspellgrimoire.item.ArchitectGrimoireItem.class, "ui.iron_spell_grimoire.architect_grimoire_only", 1, 0, 10,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> ARCH_RAMPART = registerSpell(architect("fortress_rampart", "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.world.FortressFx::rampartPage));
    public static final RegistryObject<AbstractSpell> ARCH_SIEGE = registerSpell(architect("siege_mode", "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.world.FortressFx::siegePage));
    public static final RegistryObject<AbstractSpell> ARCH_ROOM1 = registerSpell(architect("fortress_room_1", "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.world.FortressFx::room1));
    public static final RegistryObject<AbstractSpell> ARCH_ROOM2 = registerSpell(architect("fortress_room_2", "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.world.FortressFx::room2));
    public static final RegistryObject<AbstractSpell> ARCH_ROOM3 = registerSpell(architect("fortress_room_3", "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.world.FortressFx::room3));
    public static final RegistryObject<AbstractSpell> ARCH_ROOM4 = registerSpell(architect("fortress_room_4", "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.world.FortressFx::room4));
    public static final RegistryObject<AbstractSpell> ARCH_FORTRESS = registerSpell(architect("the_fortress", "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.world.FortressFx::fortressPage));
    public static final RegistryObject<AbstractSpell> ARCH_CITADEL = registerSpell(architect("citadel", "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.world.FortressFx::citadelPage)
            .gate(com.ironspellgrimoire.server.world.FortressFx::canCitadel, "Book level 10, and the grimoire mastered"));
    /** The eight Architect of Ruin pages, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> ARCHITECT_SPELLS = List.of(ARCH_RAMPART, ARCH_SIEGE, ARCH_ROOM1, ARCH_ROOM2, ARCH_ROOM3, ARCH_ROOM4, ARCH_FORTRESS, ARCH_CITADEL);

    // ---- the Meridian Grimoire (server/MeridianFx): day pages while the sun is up, night pages while it's down
    private static com.ironspellgrimoire.spells.BookSpell meridian(String id, boolean day, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, day ? io.redspace.ironsspellbooks.api.registry.SchoolRegistry.FIRE_RESOURCE : io.redspace.ironsspellbooks.api.registry.SchoolRegistry.HOLY_RESOURCE,
                com.ironspellgrimoire.item.MeridianGrimoireItem.class, "ui.iron_spell_grimoire.meridian_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> MER_STAR = registerSpell(meridian("hearth_star", true, 6, 30, 8, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.MeridianFx::hearthStar)
            .gate(com.ironspellgrimoire.server.grimoire.MeridianFx::canDay, "The sun is down - the day's pages wait for dawn"));
    public static final RegistryObject<AbstractSpell> MER_FLARE = registerSpell(meridian("haughty_flare", true, 18, 60, 26, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.MeridianFx::haughtyFlare)
            .gate(com.ironspellgrimoire.server.grimoire.MeridianFx::canDay, "The sun is down - the day's pages wait for dawn"));
    public static final RegistryObject<AbstractSpell> MER_REAVER = registerSpell(meridian("call_dayreaver", true, 2, 10, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.MeridianFx::callDayreaver)
            .gate(com.ironspellgrimoire.server.grimoire.MeridianFx::canDay, "The sun is down - the day's pages wait for dawn"));
    public static final RegistryObject<AbstractSpell> MER_WAVE = registerSpell(meridian("noonwave", true, 10, 45, 14, "iron_spell_grimoire:lion_ignis", com.ironspellgrimoire.server.grimoire.MeridianFx::noonwave)
            .gate(com.ironspellgrimoire.server.grimoire.MeridianFx::canDay, "The sun is down - the day's pages wait for dawn"));
    public static final RegistryObject<AbstractSpell> MER_LAMP = registerSpell(meridian("lamplight", false, 2, 10, 7, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.MeridianFx::lamplight)
            .gate(com.ironspellgrimoire.server.grimoire.MeridianFx::canNight, "The sun is too high - the night's pages wait for dusk"));
    public static final RegistryObject<AbstractSpell> MER_WARM = registerSpell(meridian("warm_hands", false, 12, 35, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.MeridianFx::warmHands)
            .gate(com.ironspellgrimoire.server.grimoire.MeridianFx::canNight, "The sun is too high - the night's pages wait for dusk"));
    public static final RegistryObject<AbstractSpell> MER_COAL = registerSpell(meridian("last_coal", false, 25, 40, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.MeridianFx::lastCoal)
            .gate(com.ironspellgrimoire.server.grimoire.MeridianFx::canNight, "The sun is too high - the night's pages wait for dusk"));
    public static final RegistryObject<AbstractSpell> MER_ZENITH = registerSpell(meridian("zenith_unbound", true, 30, 120, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.MeridianFx::zenithUnbound)
            .gate(com.ironspellgrimoire.server.grimoire.MeridianFx::canZenith, "Only near noon under open sky - or, once a day, by borrowing it"));
    /** The eight Meridian pages, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> MERIDIAN_SPELLS = List.of(MER_STAR, MER_REAVER, MER_WAVE, MER_FLARE, MER_LAMP, MER_WARM, MER_COAL, MER_ZENITH);

    // ---- the Grimoire of Ill Omen (server/OmenFx): misfortune on whatever pursues you
    private static com.ironspellgrimoire.spells.BookSpell omen(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.ENDER_RESOURCE,   // not eldritch: that school must be learned first
                com.ironspellgrimoire.item.OmenGrimoireItem.class, "ui.iron_spell_grimoire.omen_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> OMEN_PATH = registerSpell(omen("ill_fated_path", 14, 30, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.OmenFx::illFatedPath));
    public static final RegistryObject<AbstractSpell> OMEN_TOKEN = registerSpell(omen("laden_token", 8, 25, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.OmenFx::ladenToken));
    public static final RegistryObject<AbstractSpell> OMEN_AFTER = registerSpell(omen("afterimage", 20, 40, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.OmenFx::afterimage));
    public static final RegistryObject<AbstractSpell> OMEN_RAIN = registerSpell(omen("needle_rain", 16, 45, 3, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.OmenFx::needleRain));
    public static final RegistryObject<AbstractSpell> OMEN_DOMINO = registerSpell(omen("domino", 25, 40, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.OmenFx::domino));
    public static final RegistryObject<AbstractSpell> OMEN_STILL = registerSpell(omen("stillness", 18, 35, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.OmenFx::stillness));
    public static final RegistryObject<AbstractSpell> OMEN_LEDGER = registerSpell(omen("karmas_ledger", 22, 60, 8, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.OmenFx::karmasLedger));
    public static final RegistryObject<AbstractSpell> OMEN_LAW = registerSpell(omen("the_law_itself", 90, 140, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.OmenFx::theLawItself));
    /** The eight Ill Omen pages, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> OMEN_SPELLS = List.of(OMEN_PATH, OMEN_TOKEN, OMEN_AFTER, OMEN_RAIN, OMEN_DOMINO, OMEN_STILL, OMEN_LEDGER, OMEN_LAW);

    // ---- the Vector grimoire (server/VectorFx): its own tree in server/BookTree
    private static com.ironspellgrimoire.spells.BookSpell vector(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.EVOCATION_RESOURCE,
                com.ironspellgrimoire.item.VectorGrimoireItem.class, "ui.iron_spell_grimoire.vector_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> VEC_REDIRECT = registerSpell(vector("redirect", 6, 30, 5, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.VectorFx::redirect));
    public static final RegistryObject<AbstractSpell> VEC_STEP = registerSpell(vector("recoil_step", 1, 15, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.VectorFx::recoilStep));
    public static final RegistryObject<AbstractSpell> VEC_RETURN = registerSpell(vector("return_to_sender", 14, 40, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.VectorFx::returnToSender));
    public static final RegistryObject<AbstractSpell> VEC_GUST = registerSpell(vector("pressure_gust", 8, 40, 5, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.VectorFx::pressureGust));
    public static final RegistryObject<AbstractSpell> VEC_PULSE = registerSpell(vector("pulse_touch", 10, 30, 6, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.VectorFx::pulseTouch));
    public static final RegistryObject<AbstractSpell> VEC_WIND = registerSpell(vector("wind_vector", 16, 55, 2, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.VectorFx::windVector));
    public static final RegistryObject<AbstractSpell> VEC_PLASMA = registerSpell(vector("plasma_point", 14, 60, 12, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.VectorFx::plasmaPoint));
    public static final RegistryObject<AbstractSpell> VEC_ABSOLUTE = registerSpell(vector("vector_absolute", 90, 150, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.VectorFx::vectorAbsolute));
    public static final List<RegistryObject<AbstractSpell>> VECTOR_SPELLS = List.of(VEC_REDIRECT, VEC_STEP, VEC_RETURN, VEC_GUST, VEC_PULSE, VEC_WIND, VEC_PLASMA, VEC_ABSOLUTE);

    // ---- the Fuse grimoire (server/FuseFx): its own tree in server/BookTree
    private static com.ironspellgrimoire.spells.BookSpell fuse(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.FIRE_RESOURCE,
                com.ironspellgrimoire.item.FuseGrimoireItem.class, "ui.iron_spell_grimoire.fuse_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> FUSE_DETONATE = registerSpell(fuse("detonate", 2, 20, 6, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.FuseFx::detonate));
    public static final RegistryObject<AbstractSpell> FUSE_ITEM = registerSpell(fuse("prime_item", 6, 20, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.FuseFx::primeItem));
    public static final RegistryObject<AbstractSpell> FUSE_SEEKER = registerSpell(fuse("heat_seeker", 12, 45, 7, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.FuseFx::heatSeeker));
    public static final RegistryObject<AbstractSpell> FUSE_BUBBLE = registerSpell(fuse("air_bubble", 12, 45, 4, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.FuseFx::airBubble));
    public static final RegistryObject<AbstractSpell> FUSE_CONTACT = registerSpell(fuse("contact_charge", 10, 25, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.FuseFx::contactCharge));
    public static final RegistryObject<AbstractSpell> FUSE_CHAIN = registerSpell(fuse("chain_fuse", 20, 50, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.FuseFx::chainFuse));
    public static final RegistryObject<AbstractSpell> FUSE_TENANT = registerSpell(fuse("hidden_tenant", 20, 40, 9, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.FuseFx::hiddenTenant));
    public static final RegistryObject<AbstractSpell> FUSE_LOOP = registerSpell(fuse("loop_of_ruin", 90, 140, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.FuseFx::loopOfRuin));
    public static final List<RegistryObject<AbstractSpell>> FUSE_SPELLS = List.of(FUSE_DETONATE, FUSE_ITEM, FUSE_SEEKER, FUSE_BUBBLE, FUSE_CONTACT, FUSE_CHAIN, FUSE_TENANT, FUSE_LOOP);

    // ---- the Foreseen grimoire (server/ForeseenFx): its own tree in server/BookTree
    private static com.ironspellgrimoire.spells.BookSpell foreseen(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.HOLY_RESOURCE,
                com.ironspellgrimoire.item.ForeseenGrimoireItem.class, "ui.iron_spell_grimoire.foreseen_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> FORE_STEP = registerSpell(foreseen("step_through", 3, 25, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.ForeseenFx::stepThrough));
    public static final RegistryObject<AbstractSpell> FORE_READ = registerSpell(foreseen("read_intent", 10, 30, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.ForeseenFx::readIntent));
    public static final RegistryObject<AbstractSpell> FORE_PUNISH = registerSpell(foreseen("punish", 4, 25, 7, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.ForeseenFx::punish));
    public static final RegistryObject<AbstractSpell> FORE_DOUBLE = registerSpell(foreseen("false_future", 16, 45, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.ForeseenFx::falseFuture));
    public static final RegistryObject<AbstractSpell> FORE_SNAP = registerSpell(foreseen("snap_back", 20, 50, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.ForeseenFx::snapBack));
    public static final RegistryObject<AbstractSpell> FORE_INEV = registerSpell(foreseen("inevitable", 10, 45, 9, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.ForeseenFx::inevitable));
    public static final RegistryObject<AbstractSpell> FORE_SEEN = registerSpell(foreseen("seen_it_before", 30, 70, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.ForeseenFx::seenItBefore));
    public static final RegistryObject<AbstractSpell> FORE_REWRITE = registerSpell(foreseen("rewrite", 80, 140, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.ForeseenFx::rewrite));
    public static final List<RegistryObject<AbstractSpell>> FORESEEN_SPELLS = List.of(FORE_STEP, FORE_READ, FORE_PUNISH, FORE_DOUBLE, FORE_SNAP, FORE_INEV, FORE_SEEN, FORE_REWRITE);

    // ---- the Grimoire of the Bound Demon (server/BoundFx): its Bond Tree in server/BookTree
    private static com.ironspellgrimoire.spells.BookSpell bound(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, io.redspace.ironsspellbooks.api.registry.SchoolRegistry.BLOOD_RESOURCE,
                com.ironspellgrimoire.item.BoundGrimoireItem.class, "ui.iron_spell_grimoire.bound_grimoire_only", cd, mana, power,
                com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> BD_DRAW = registerSpell(bound("demon_draw", 3, 15, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.BoundFx::demonDraw));
    public static final RegistryObject<AbstractSpell> BD_EDGE = registerSpell(bound("cursed_edge", 5, 35, 8, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.BoundFx::cursedEdge));
    public static final RegistryObject<AbstractSpell> BD_WHISPER = registerSpell(bound("demons_whisper", 14, 30, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.BoundFx::demonsWhisper));
    public static final RegistryObject<AbstractSpell> BD_BOND = registerSpell(bound("bond_guard", 12, 35, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.BoundFx::bondGuard));
    public static final RegistryObject<AbstractSpell> BD_FLURRY = registerSpell(bound("demon_flurry", 10, 45, 3, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.BoundFx::demonFlurry));
    public static final RegistryObject<AbstractSpell> BD_MARK = registerSpell(bound("sinners_mark", 8, 25, 0, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.BoundFx::sinnersMark));
    public static final RegistryObject<AbstractSpell> BD_REACH = registerSpell(bound("demons_reach", 8, 35, 7, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.BoundFx::demonsReach));
    // the Last Seraph's own moves: in the book only while the seraph is awake (server/SeraphFx swaps them in and out)
    private static com.ironspellgrimoire.spells.BookSpell seraph(String id, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return bound(id, cd, mana, power, anim, fx).gate(com.ironspellgrimoire.server.grimoire.SeraphFx::ready, "Only while the seraph is awake");
    }
    public static final RegistryObject<AbstractSpell> SR_FEATHERS = registerSpell(seraph("seraph_feathers", 4, 25, 3, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.SeraphFx::feathers));
    public static final RegistryObject<AbstractSpell> SR_CLEAVE = registerSpell(seraph("seraph_wing_cleave", 6, 35, 10, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.SeraphFx::wingCleave));
    public static final RegistryObject<AbstractSpell> BD_SALT = registerSpell(seraph("salt_lance", 8, 40, 6, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.SeraphFx::saltLance));
    public static final RegistryObject<AbstractSpell> SR_VERDICT = registerSpell(seraph("seraph_verdict", 10, 50, 8, "iron_spell_grimoire:light_flash", com.ironspellgrimoire.server.grimoire.SeraphFx::verdict));
    public static final RegistryObject<AbstractSpell> SR_DESCENT = registerSpell(seraph("seraph_descent", 14, 60, 14, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.SeraphFx::fallOfHeaven));
    public static final RegistryObject<AbstractSpell> SR_FOLD = registerSpell(seraph("fold_wing", 2, 0, 0, "iron_spell_grimoire:light_heal", com.ironspellgrimoire.server.grimoire.SeraphFx::foldWing));
    public static final RegistryObject<AbstractSpell> BD_SERAPH = registerSpell(bound("last_seraph", 120, 180, 0, "iron_spell_grimoire:lightning_mode", com.ironspellgrimoire.server.grimoire.BoundFx::lastSeraph));
    public static final List<RegistryObject<AbstractSpell>> BOUND_SPELLS = List.of(BD_DRAW, BD_EDGE, BD_WHISPER, BD_BOND, BD_FLURRY, BD_MARK, BD_REACH, BD_SERAPH);
    /** The demon's page -> the seraph's page in its slot while the Last Seraph lasts. */
    private static java.util.List<RegistryObject<AbstractSpell>[]> seraphPairs() {
        @SuppressWarnings("unchecked") RegistryObject<AbstractSpell>[][] a = new RegistryObject[][]{{BD_DRAW, SR_FEATHERS}, {BD_EDGE, SR_CLEAVE}, {BD_REACH, BD_SALT}, {BD_FLURRY, SR_VERDICT}, {BD_MARK, SR_DESCENT}, {BD_SERAPH, SR_FOLD}};
        return java.util.Arrays.asList(a);
    }
    public static AbstractSpell seraphVersionOf(AbstractSpell spell) {
        for (var pr : seraphPairs()) if (pr[0].get() == spell) return pr[1].get();
        return null;
    }
    /** Back to the demon's page (Salt Lance - an old book's base page before the rework - becomes Demon's Reach too). */
    public static AbstractSpell demonVersionOf(AbstractSpell spell) {
        for (var pr : seraphPairs()) if (pr[1].get() == spell) return pr[0].get();
        return null;
    }

    /** The seven Masked Twins Grimoire pages, in the order they fill the book. */
    public static final List<RegistryObject<AbstractSpell>> TWINS_SPELLS = List.of(TWINS_SWAP, TWINS_ARTS, TWINS_STRIKE, TWINS_ECLIPSE, TWINS_MASKS, TWINS_NOON, TWINS_EVENTIDE);

    // ---- Awakened spells: the page each grimoire writes when it awakens (server/Awakening, server/AwakenedSpells)
    private static com.ironspellgrimoire.spells.BookSpell awakened(String id, net.minecraft.resources.ResourceLocation school, Class<? extends net.minecraft.world.item.Item> book,
                                                                   String only, int cd, int mana, float power, String anim, com.ironspellgrimoire.spells.BookSpell.Effect fx) {
        return new com.ironspellgrimoire.spells.BookSpell(id, school, book, only, cd, mana, power, com.ironspellgrimoire.spells.BookSpell.anim(anim), fx);
    }
    public static final RegistryObject<AbstractSpell> ABSOLUTE_ZETTEN = registerSpell(awakened("absolute_zetten", io.redspace.ironsspellbooks.api.registry.SchoolRegistry.EVOCATION_RESOURCE,
            com.ironspellgrimoire.item.BlackGrimoireItem.class, "ui.iron_spell_grimoire.grimoire_only", 40, 0, 40, "iron_spell_grimoire:awakened_zetten", com.ironspellgrimoire.server.progression.AwakenedSpells::absoluteZetten));
    public static final RegistryObject<AbstractSpell> MOON_SEVERING_IAI = registerSpell(awakened("moon_severing_iai", io.redspace.ironsspellbooks.api.registry.SchoolRegistry.ENDER_RESOURCE,
            com.ironspellgrimoire.item.DarkGrimoireItem.class, "ui.iron_spell_grimoire.dark_grimoire_only", 50, 150, 38, "iron_spell_grimoire:awakened_iai", com.ironspellgrimoire.server.progression.AwakenedSpells::moonSeveringIai));
    public static final RegistryObject<AbstractSpell> NEVER_NEVER_LAND = registerSpell(awakened("never_never_land", io.redspace.ironsspellbooks.api.registry.SchoolRegistry.EVOCATION_RESOURCE,
            com.ironspellgrimoire.item.WindGrimoireItem.class, "ui.iron_spell_grimoire.wind_grimoire_only", 60, 160, 10, "iron_spell_grimoire:awakened_star", com.ironspellgrimoire.server.progression.AwakenedSpells::neverNeverLand));
    public static final RegistryObject<AbstractSpell> LAMP_OF_AVIOR = registerSpell(awakened("lamp_of_avior", io.redspace.ironsspellbooks.api.registry.SchoolRegistry.HOLY_RESOURCE,
            com.ironspellgrimoire.item.LightGrimoireItem.class, "ui.iron_spell_grimoire.light_grimoire_only", 45, 140, 42, "iron_spell_grimoire:awakened_lamp", com.ironspellgrimoire.server.progression.AwakenedSpells::lampOfAvior));

    public static final RegistryObject<AbstractSpell> CHRONO_ANASTASIS = registerSpell(awakened("chrono_anastasis", io.redspace.ironsspellbooks.api.registry.SchoolRegistry.ENDER_RESOURCE,
            com.ironspellgrimoire.item.TimeGrimoireItem.class, "ui.iron_spell_grimoire.time_grimoire_only", 90, 180, 36, "iron_spell_grimoire:awakened_rewind", com.ironspellgrimoire.server.progression.AwakenedSpells::chronoAnastasis));

    private static RegistryObject<AbstractSpell> registerSpell(AbstractSpell spell) {
        return SPELLS.register(spell.getSpellName(), () -> spell);
    }
}
