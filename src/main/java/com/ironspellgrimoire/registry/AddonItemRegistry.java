package com.ironspellgrimoire.registry;

import com.ironspellgrimoire.item.BlackGrimoireItem;
import com.ironspellgrimoire.item.DarkGrimoireItem;
import com.ironspellgrimoire.item.DarkKatanaItem;
import com.ironspellgrimoire.item.WindGrimoireItem;
import com.ironspellgrimoire.item.MercuryGrimoireItem;
import com.ironspellgrimoire.item.FireGrimoireItem;
import com.ironspellgrimoire.item.LightningGrimoireItem;
import com.ironspellgrimoire.item.HellfireGrimoireItem;
import com.ironspellgrimoire.item.BoneGrimoireItem;
import com.ironspellgrimoire.item.SteelGrimoireItem;
import com.ironspellgrimoire.item.DemonDwellerSwordItem;
import com.ironspellgrimoire.item.DemonSlayerSwordItem;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.IPresetSpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class AddonItemRegistry {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "iron_spell_grimoire");
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "iron_spell_grimoire");

    public static final RegistryObject<Item> BLACK_GRIMOIRE = ITEMS.register("black_grimoire", BlackGrimoireItem::new);
    public static final RegistryObject<Item> DEMON_SLAYER_SWORD = ITEMS.register("demon_slayer_sword", DemonSlayerSwordItem::new);
    public static final RegistryObject<Item> DEMON_DWELLER_SWORD = ITEMS.register("demon_dweller_sword", DemonDwellerSwordItem::new);
    public static final RegistryObject<Item> GRIMOIRE_PAGE = ITEMS.register("grimoire_page", () -> new Item(new Item.Properties()));

    // ------------------------------------------------------------------ Yami Sukehiro's Dark Magic
    public static final RegistryObject<Item> DARK_GRIMOIRE = ITEMS.register("dark_grimoire", DarkGrimoireItem::new);
    public static final RegistryObject<Item> DARK_KATANA = ITEMS.register("dark_katana", DarkKatanaItem::new);

    // ------------------------------------------------------------------ Yuno Grinberryall's Wind Magic
    public static final RegistryObject<Item> WIND_GRIMOIRE = ITEMS.register("wind_grimoire", WindGrimoireItem::new);

    // ------------------------------------------------------------------ Nozel Silva's Mercury Magic
    public static final RegistryObject<Item> MERCURY_GRIMOIRE = ITEMS.register("mercury_grimoire", MercuryGrimoireItem::new);

    // ------------------------------------------------------------------ Magna Swing's Flame Magic
    public static final RegistryObject<Item> FIRE_GRIMOIRE = ITEMS.register("fire_grimoire", FireGrimoireItem::new);

    // ------------------------------------------------------------------ Luck Voltia's Lightning Magic
    public static final RegistryObject<Item> LIGHTNING_GRIMOIRE = ITEMS.register("lightning_grimoire", LightningGrimoireItem::new);

    // ------------------------------------------------------------------ Mereoleona Vermillion's Flame Magic
    public static final RegistryObject<Item> HELLFIRE_GRIMOIRE = ITEMS.register("hellfire_grimoire", HellfireGrimoireItem::new);

    // ------------------------------------------------------------------ Zenon Zogratis' Bone Magic
    public static final RegistryObject<Item> BONE_GRIMOIRE = ITEMS.register("bone_grimoire", BoneGrimoireItem::new);

    // ------------------------------------------------------------------ Klaus Lunettes' Steel Magic
    public static final RegistryObject<Item> STEEL_GRIMOIRE = ITEMS.register("steel_grimoire", SteelGrimoireItem::new);

    // ------------------------------------------------------------------ Vanessa Enoteca's Thread Magic
    public static final RegistryObject<Item> THREAD_GRIMOIRE = ITEMS.register("string_grimoire", com.ironspellgrimoire.item.ThreadGrimoireItem::new);

    // ------------------------------------------------------------------ Finral Roulacase's Spatial Magic
    public static final RegistryObject<Item> SPACE_GRIMOIRE = ITEMS.register("spatial_grimoire", com.ironspellgrimoire.item.SpaceGrimoireItem::new);

    // ------------------------------------------------------------------ Noelle Silva's Water Magic
    public static final RegistryObject<Item> WATER_GRIMOIRE = ITEMS.register("water_grimoire", com.ironspellgrimoire.item.WaterGrimoireItem::new);

    // ------------------------------------------------------------------ Gauche Adlai's Mirror Magic
    public static final RegistryObject<Item> MIRROR_GRIMOIRE = ITEMS.register("mirror_grimoire", com.ironspellgrimoire.item.MirrorGrimoireItem::new);

    // ------------------------------------------------------------------ Langris Vaude's Rift (offensive spatial) Magic
    public static final RegistryObject<Item> RIFT_GRIMOIRE = ITEMS.register("rift_grimoire", com.ironspellgrimoire.item.RiftGrimoireItem::new);

    // ------------------------------------------------------------------ Fuegoleon Vermillion: Flame Spirit Grimoire
    public static final RegistryObject<Item> FLAME_SPIRIT_GRIMOIRE = ITEMS.register("flame_spirit_grimoire", com.ironspellgrimoire.item.FlameSpiritGrimoireItem::new);

    // ------------------------------------------------------------------ Leopold Vermillion: Lion's Flame Grimoire
    public static final RegistryObject<Item> LION_FLAME_GRIMOIRE = ITEMS.register("lions_flame_grimoire", com.ironspellgrimoire.item.LionFlameGrimoireItem::new);

    // ------------------------------------------------------------------ William Vangeance: World Tree Grimoire

    // ------------------------------------------------------------------ Jack the Ripper: Slash Grimoire
    public static final RegistryObject<Item> SLASH_GRIMOIRE = ITEMS.register("slash_grimoire", com.ironspellgrimoire.item.SlashGrimoireItem::new);

    // ------------------------------------------------------------------ Sol Marron: Earth Grimoire

    // ------------------------------------------------------------------ BeastOfDespair: Beast Grimoire

    // ------------------------------------------------------------------ Charmy Pappitson: Cotton Grimoire

    // ------------------------------------------------------------------ Julius Novachrono: Time Grimoire
    public static final RegistryObject<Item> TIME_GRIMOIRE = ITEMS.register("time_grimoire", com.ironspellgrimoire.item.TimeGrimoireItem::new);

    // ------------------------------------------------------------------ Patolli: Light Grimoire
    public static final RegistryObject<Item> LIGHT_GRIMOIRE = ITEMS.register("light_grimoire", com.ironspellgrimoire.item.LightGrimoireItem::new);
    public static final RegistryObject<Item> BLOOD_GRIMOIRE = ITEMS.register("blood_grimoire", com.ironspellgrimoire.item.BloodGrimoireItem::new);
    public static final RegistryObject<Item> GRAVITY_GRIMOIRE = ITEMS.register("gravity_grimoire", com.ironspellgrimoire.item.GravityGrimoireItem::new);
    public static final RegistryObject<Item> SOUND_GRIMOIRE = ITEMS.register("sound_grimoire", com.ironspellgrimoire.item.SoundGrimoireItem::new);
    public static final RegistryObject<Item> INK_GRIMOIRE = ITEMS.register("ink_grimoire", com.ironspellgrimoire.item.InkGrimoireItem::new);
    public static final RegistryObject<Item> ERROR_GRIMOIRE = ITEMS.register("error_grimoire", com.ironspellgrimoire.item.ErrorGrimoireItem::new);
    public static final RegistryObject<Item> TREASURE_GRIMOIRE = ITEMS.register("treasure_grimoire", com.ironspellgrimoire.item.TreasureGrimoireItem::new);
    public static final RegistryObject<Item> CHAIN_GRIMOIRE = ITEMS.register("chain_grimoire", com.ironspellgrimoire.item.ChainGrimoireItem::new);
    public static final RegistryObject<Item> HUNTER_GRIMOIRE = ITEMS.register("hunter_grimoire", com.ironspellgrimoire.item.HunterGrimoireItem::new);
    public static final RegistryObject<Item> VOID_GRIMOIRE = ITEMS.register("void_grimoire", com.ironspellgrimoire.item.VoidGrimoireItem::new);
    public static final RegistryObject<Item> GAMBLER_GRIMOIRE = ITEMS.register("gambler_grimoire", com.ironspellgrimoire.item.GamblerGrimoireItem::new);
    public static final RegistryObject<Item> TAROT_GRIMOIRE = ITEMS.register("tarot_grimoire", com.ironspellgrimoire.item.TarotGrimoireItem::new);
    public static final RegistryObject<Item> ABYSS_GRIMOIRE = ITEMS.register("abyss_grimoire", com.ironspellgrimoire.item.AbyssGrimoireItem::new);
    public static final RegistryObject<Item> MECH_GRIMOIRE = ITEMS.register("mech_grimoire", com.ironspellgrimoire.item.MechGrimoireItem::new);
    public static final RegistryObject<Item> WEATHER_GRIMOIRE = ITEMS.register("weather_grimoire", com.ironspellgrimoire.item.WeatherGrimoireItem::new);
    public static final RegistryObject<Item> OVERDRIVE_GRIMOIRE = ITEMS.register("overdrive_grimoire", com.ironspellgrimoire.item.OverdriveGrimoireItem::new);
    public static final RegistryObject<Item> SHADOW_GRIMOIRE = ITEMS.register("shadow_grimoire", com.ironspellgrimoire.item.ShadowGrimoireItem::new);
    public static final RegistryObject<Item> PARASITE_GRIMOIRE = ITEMS.register("parasite_grimoire", com.ironspellgrimoire.item.ParasiteGrimoireItem::new);
    public static final RegistryObject<Item> HUNGER_GRIMOIRE = ITEMS.register("hunger_grimoire", com.ironspellgrimoire.item.HungerGrimoireItem::new);
    /** The Hunger Blade itself: drawn from its grimoire into the hand, never kept (server/HungerFx). */
    public static final RegistryObject<Item> HUNGER_BLADE = ITEMS.register("hunger_blade", com.ironspellgrimoire.item.HungerBladeItem::new);
    /** The Masked Twins Grimoire: Sol and Nyx, two masks sharing one soul (server/TwinsFx). */
    public static final RegistryObject<Item> TWINS_GRIMOIRE = ITEMS.register("twins_grimoire", com.ironspellgrimoire.item.TwinsGrimoireItem::new);
    public static final RegistryObject<Item> ARCHITECT_GRIMOIRE = ITEMS.register("architect_grimoire", com.ironspellgrimoire.item.ArchitectGrimoireItem::new);
    /** The Meridian Grimoire (power that follows the sun: server/MeridianFx) and its great sun-axe. */
    public static final RegistryObject<Item> MERIDIAN_GRIMOIRE = ITEMS.register("meridian_grimoire", com.ironspellgrimoire.item.MeridianGrimoireItem::new);
    public static final RegistryObject<Item> BOUND_GRIMOIRE = ITEMS.register("bound_grimoire", com.ironspellgrimoire.item.BoundGrimoireItem::new);
    public static final RegistryObject<Item> DEMON_KATANA = ITEMS.register("demon_katana", com.ironspellgrimoire.item.DemonKatanaItem::new);
    public static final RegistryObject<Item> BOUND_WING = ITEMS.register("bound_wing", com.ironspellgrimoire.item.BoundWingItem::new);
    public static final RegistryObject<Item> BOUND_WING_BLACK = ITEMS.register("bound_wing_black", com.ironspellgrimoire.item.BoundWingItem::new);
    public static final RegistryObject<Item> SERAPH_HALO = ITEMS.register("seraph_halo", com.ironspellgrimoire.item.BoundWingItem::new);
    public static final RegistryObject<Item> VECTOR_GRIMOIRE = ITEMS.register("vector_grimoire", com.ironspellgrimoire.item.VectorGrimoireItem::new);
    public static final RegistryObject<Item> FUSE_GRIMOIRE = ITEMS.register("fuse_grimoire", com.ironspellgrimoire.item.FuseGrimoireItem::new);
    public static final RegistryObject<Item> FORESEEN_GRIMOIRE = ITEMS.register("foreseen_grimoire", com.ironspellgrimoire.item.ForeseenGrimoireItem::new);
    public static final RegistryObject<Item> OMEN_GRIMOIRE = ITEMS.register("omen_grimoire", com.ironspellgrimoire.item.OmenGrimoireItem::new);
    public static final RegistryObject<Item> DAYREAVER = ITEMS.register("dayreaver", com.ironspellgrimoire.item.DayreaverItem::new);
    /** The twins' masks (and the Twin Wardens) as models only: worn on the face, hung at the hip, drawn in the menus. */
    public static final RegistryObject<Item> TWIN_MASK = ITEMS.register("twin_mask", com.ironspellgrimoire.item.TwinMaskItem::new);
    public static final RegistryObject<Item> HEARTLINE = ITEMS.register("heartline", com.ironspellgrimoire.item.HeartlineItem::new);
    /** The Wind Grimoire's summoned swords (Stellar Half addon; tools/sky_blades.py). */
    public static final RegistryObject<Item> ZEPHYR_EDGE = ITEMS.register("zephyr_edge", () -> new com.ironspellgrimoire.item.SkyBladeItem("zephyr_edge", 2, -2.2F));
    public static final RegistryObject<Item> MERIDIAN_SPIKE = ITEMS.register("meridian_spike", () -> new com.ironspellgrimoire.item.SkyBladeItem("meridian_spike", 5, -2.8F));
    public static final RegistryObject<Item> TWIN_SKY_BLADE = ITEMS.register("twin_sky_blade", () -> new com.ironspellgrimoire.item.SkyBladeItem("twin_sky_blade", 4, -2.4F));
    /** The Shadow Grimoire's Market wares (server/HunterAscension). */
    public static final RegistryObject<Item> NIGHTFANG = ITEMS.register("nightfang", com.ironspellgrimoire.item.NightfangItem::new);
    public static final RegistryObject<Item> MANA_TONIC = ITEMS.register("mana_tonic", () -> new com.ironspellgrimoire.item.ShadowTonicItem(false));
    public static final RegistryObject<Item> SHADE_SALVE = ITEMS.register("shade_salve", () -> new com.ironspellgrimoire.item.ShadowTonicItem(true));
    public static final RegistryObject<Item> DRAGON_FANG = ITEMS.register("dragon_fang", com.ironspellgrimoire.item.DragonFangItem::new);
    public static final RegistryObject<Item> DUSKGLASS_KRIS = ITEMS.register("duskglass_kris", com.ironspellgrimoire.item.ShadowKnifeItem::new);
    // the Market's Blender-built blades (item/MarketBladeItem): name, damage over diamond, speed, cooldown, tooltip colour, move
    public static final RegistryObject<Item> GILDED_THORN = ITEMS.register("gilded_thorn", () -> new com.ironspellgrimoire.item.MarketBladeItem(
            "gilded_thorn", 3, -2.3F, 240, net.minecraft.ChatFormatting.GOLD, com.ironspellgrimoire.server.grimoire.ShadowFx::thornbite));
    public static final RegistryObject<Item> BLOODREND = ITEMS.register("bloodrend", () -> new com.ironspellgrimoire.item.MarketBladeItem(
            "bloodrend", 4, -2.4F, 240, net.minecraft.ChatFormatting.DARK_RED, com.ironspellgrimoire.server.grimoire.ShadowFx::crimsonRend));
    public static final RegistryObject<Item> ROSEWRATH = ITEMS.register("rosewrath", () -> new com.ironspellgrimoire.item.MarketBladeItem(
            "rosewrath", 4, -2.3F, 240, net.minecraft.ChatFormatting.RED, com.ironspellgrimoire.server.grimoire.ShadowFx::crimsonFracture));
    public static final RegistryObject<Item> FROSTWING = ITEMS.register("frostwing", () -> new com.ironspellgrimoire.item.MarketBladeItem(
            "frostwing", 6, -3.0F, 400, net.minecraft.ChatFormatting.AQUA, com.ironspellgrimoire.server.grimoire.ShadowFx::sovereignsVerdict));

    /** Zenon's drops. */
    public static final RegistryObject<Item> PHYLACTERY = ITEMS.register("zenon_phylactery", com.ironspellgrimoire.item.PhylacteryItem::new);
    public static final RegistryObject<Item> DEVIL_SHARD = ITEMS.register("devil_shard", com.ironspellgrimoire.item.DevilShardItem::new);
    /** Every boss drops one (server/BossCores); the Star Forge spends it to mutate a spell. */
    public static final RegistryObject<Item> MANA_CORE = ITEMS.register("mana_core", com.ironspellgrimoire.item.ManaCoreItem::new);
    /** One per player, given the first time they hold a grimoire (server/BroomFlight). */
    public static final RegistryObject<Item> MAGIC_BROOM = ITEMS.register("magic_broom", com.ironspellgrimoire.item.MagicBroomItem::new);
    /** Every new player's way to the Grimoire Tower (server/TowerCompass). */
    public static final RegistryObject<Item> TOWER_COMPASS = ITEMS.register("tower_compass", com.ironspellgrimoire.item.TowerCompassItem::new);
    /** The mod's guide book (client/CodexScreen). */
    public static final RegistryObject<Item> GRIMOIRE_CODEX = ITEMS.register("grimoire_codex", com.ironspellgrimoire.item.CodexItem::new);
    /** Grimoire upgrades (server/GrimoireUpgrades): each boss's own, and the crafted and found ones. */
    public static final RegistryObject<Item> DESPAIR_FANG = ITEMS.register("despair_fang", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("despair_fang", true));
    public static final RegistryObject<Item> COPIED_SIGIL = ITEMS.register("copied_sigil", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("copied_sigil", true));
    public static final RegistryObject<Item> ELVEN_BLADE_SHARD = ITEMS.register("elven_blade_shard", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("elven_blade_shard", true));
    public static final RegistryObject<Item> GRAVE_EMBER = ITEMS.register("grave_ember", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("grave_ember", true));
    public static final RegistryObject<Item> CURSE_THREAD = ITEMS.register("curse_thread", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("curse_thread", true));
    public static final RegistryObject<Item> MIRROR_SHARD = ITEMS.register("mirror_shard", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("mirror_shard", true));
    public static final RegistryObject<Item> MANA_CRYSTAL_BINDING = ITEMS.register("mana_crystal_binding", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("mana_crystal_binding", false));
    public static final RegistryObject<Item> SILVER_CLASP = ITEMS.register("silver_clasp", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("silver_clasp", false));
    public static final RegistryObject<Item> SWIFT_BOOKMARK = ITEMS.register("swift_bookmark", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("swift_bookmark", false));
    public static final RegistryObject<Item> RUNED_SPINE = ITEMS.register("runed_spine", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("runed_spine", false));
    public static final RegistryObject<Item> PHOENIX_RIBBON = ITEMS.register("phoenix_ribbon", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("phoenix_ribbon", false));
    public static final RegistryObject<Item> WIND_FEATHER = ITEMS.register("wind_feather", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("wind_feather", false));
    public static final RegistryObject<Item> BLOODSTONE = ITEMS.register("bloodstone", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("bloodstone", false));
    public static final RegistryObject<Item> WARDING_GLYPH = ITEMS.register("warding_glyph", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("warding_glyph", false));
    public static final RegistryObject<Item> STARLIT_SEAL = ITEMS.register("starlit_seal", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("starlit_seal", false));
    /** Elf Raid exclusives (server/ElfRaids). */
    public static final RegistryObject<Item> ELF_KINGS_LEAF = ITEMS.register("elf_kings_leaf", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("elf_kings_leaf", true));
    public static final RegistryObject<Item> WORLD_TREE_LEAF = ITEMS.register("world_tree_leaf", () -> new com.ironspellgrimoire.item.RelicItem(
            "Slowly mends you: one health every four seconds.", "Plucked from the tree the elves remember."));
    // the Treasure Grimoire's vault relics (server/VaultRelics)
    public static final RegistryObject<Item> RELIC_TWIN_HEAD = ITEMS.register("relic_twin_head", () -> new com.ironspellgrimoire.item.VaultRelicItem("relic_twin_head"));
    public static final RegistryObject<Item> RELIC_DRAG_HOOK = ITEMS.register("relic_drag_hook", () -> new com.ironspellgrimoire.item.VaultRelicItem("relic_drag_hook"));
    public static final RegistryObject<Item> RELIC_MIRROR_PLATE = ITEMS.register("relic_mirror_plate", () -> new com.ironspellgrimoire.item.VaultRelicItem("relic_mirror_plate"));
    public static final RegistryObject<Item> RELIC_HUNTING_NEEDLE = ITEMS.register("relic_hunting_needle", () -> new com.ironspellgrimoire.item.VaultRelicItem("relic_hunting_needle"));
    public static final RegistryObject<Item> RELIC_STORM_DIADEM = ITEMS.register("relic_storm_diadem", () -> new com.ironspellgrimoire.item.VaultRelicItem("relic_storm_diadem"));
    public static final RegistryObject<Item> RELIC_KEY_SPLINTER = ITEMS.register("relic_key_splinter", () -> new com.ironspellgrimoire.item.VaultRelicItem("relic_key_splinter"));
    public static final RegistryObject<Item> ELVEN_WIND_CHARM = ITEMS.register("elven_wind_charm", () -> new com.ironspellgrimoire.item.RelicItem(
            "Your Magic Broom flies 40% faster, on half the mana.", "Elven wind, braided into a charm."));
    public static final RegistryObject<Item> MEMORY_PAGE = ITEMS.register("memory_page", com.ironspellgrimoire.item.MemoryPageItem::new);
    public static final RegistryObject<Item> BINDERS_QUILL = ITEMS.register("binders_quill", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("binders_quill", true));
    public static final RegistryObject<Item> WARDENS_KEY = ITEMS.register("wardens_key", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("wardens_key", true));
    public static final RegistryObject<Item> SOVEREIGN_EMBER = ITEMS.register("sovereign_ember", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("sovereign_ember", true));
    public static final RegistryObject<Item> BINDERS_PEN = ITEMS.register("binders_pen", () -> new com.ironspellgrimoire.item.GrimoireUpgradeItem("binders_pen", true));
    public static final java.util.List<RegistryObject<Item>> UPGRADES = java.util.List.of(DESPAIR_FANG, COPIED_SIGIL, ELVEN_BLADE_SHARD, GRAVE_EMBER, CURSE_THREAD, MIRROR_SHARD, MANA_CRYSTAL_BINDING, SILVER_CLASP, SWIFT_BOOKMARK, RUNED_SPINE, PHOENIX_RIBBON, WIND_FEATHER, BLOODSTONE, WARDING_GLYPH, STARLIT_SEAL, ELF_KINGS_LEAF, BINDERS_QUILL, WARDENS_KEY, BINDERS_PEN, SOVEREIGN_EMBER);

    /** Spawns Zenon (the three-phase bone boss). */
    public static final RegistryObject<Item> ZENON_SPAWN_EGG = ITEMS.register("zenon_spawn_egg",
            () -> new net.minecraftforge.common.ForgeSpawnEggItem(com.ironspellgrimoire.registry.AddonEntities.ZENON, 0x1A1418, 0xE8DCC4, new Item.Properties()));
    /** Spawns BeastOfDespair, Beast of Despair. */
    public static final RegistryObject<Item> BEAST_OF_DESPAIR_SPAWN_EGG = ITEMS.register("beast_of_despair_spawn_egg",
            () -> new net.minecraftforge.common.ForgeSpawnEggItem(com.ironspellgrimoire.registry.AddonEntities.BEAST_OF_DESPAIR, 0x1E3A30, 0x5CE0B0, new Item.Properties()));
    /** A Wanted Poster: a bounty on a boss, handed out by village bells (server/Bounties). */
    public static final RegistryObject<Item> WANTED_POSTER = ITEMS.register("wanted_poster", com.ironspellgrimoire.item.WantedPosterItem::new);
    /** Dungeon Rifts (server/Rifts): the compass, the ink and the relics. */
    public static final RegistryObject<Item> RIFT_COMPASS = ITEMS.register("rift_compass", com.ironspellgrimoire.item.RiftCompassItem::new);
    public static final RegistryObject<Item> RIFT_INK = ITEMS.register("rift_ink", com.ironspellgrimoire.item.RiftInkItem::new);
    public static final RegistryObject<Item> CRACKED_LENS = ITEMS.register("cracked_lens", () -> new com.ironspellgrimoire.item.RelicItem(
            "Your spells sometimes land 50% harder.", "A lens split by the rift: through it, every weak point shows."));
    public static final RegistryObject<Item> RIFT_HEART = ITEMS.register("rift_heart", () -> new com.ironspellgrimoire.item.RelicItem(
            "A blow that takes a third of your health tears a rift and throws you clear (once a minute).", "It still beats with the rift it came from."));
    public static final RegistryObject<Item> HOLLOW_BELL = ITEMS.register("hollow_bell", () -> new com.ironspellgrimoire.item.RelicItem(
            "Every tenth spell you cast costs no mana.", "It rings only for magic."));
    public static final RegistryObject<Item> SHADE_LANTERN = ITEMS.register("shade_lantern", () -> new com.ironspellgrimoire.item.RelicItem(
            "Below half health, foes near you slow down.", "Its light is darker than the dark around it."));
    public static final java.util.List<RegistryObject<Item>> RELICS = java.util.List.of(CRACKED_LENS, RIFT_HEART, HOLLOW_BELL, SHADE_LANTERN);
    /** The rivals' keepsakes (server/Rivals, server/RivalKeepsakes) - charms, each given for the first win over its rival - and the token that calls one. */
    public static final RegistryObject<Item> PRISM_RIBBON = ITEMS.register("prism_ribbon", () -> new com.ironspellgrimoire.item.RelicItem(
            "Once every 12 seconds, a blow aimed at you strikes a reflection instead.", "Seren Vale's. It never quite holds one colour.", "Rival's Keepsake  -  charm slot"));
    public static final RegistryObject<Item> WARLORDS_STANDARD = ITEMS.register("warlords_standard", () -> new com.ironspellgrimoire.item.RelicItem(
            "Your summons within 8 blocks of you hit 10% harder.", "Brannoch Tor's. The Legion still salutes it.", "Rival's Keepsake  -  charm slot"));
    public static final RegistryObject<Item> LAST_BELL = ITEMS.register("last_bell", () -> new com.ironspellgrimoire.item.RelicItem(
            "Fall below half health and it rings: you and every ally within 8 blocks gain a 6-point shield (once every 30 s).", "The Bellmars'. Half red, half blue.", "Rival's Keepsake  -  charm slot"));
    public static final RegistryObject<Item> LEDGER_COIN = ITEMS.register("ledger_coin", () -> new com.ironspellgrimoire.item.RelicItem(
            "Once a minute, a spell you cast below a quarter of your mana costs nothing.", "Mira Hollowell's. She wants it back.", "Rival's Keepsake  -  charm slot"));
    public static final RegistryObject<Item> RIVAL_TOKEN = ITEMS.register("rival_token", com.ironspellgrimoire.item.RivalTokenItem::new);
    /** The bounty bosses' signature drops (server/BossRules, server/BossRelics), in Bounties.BOSSES order. */
    public static final RegistryObject<Item> MARROW_PLATE = ITEMS.register("marrow_plate", () -> new com.ironspellgrimoire.item.SignatureItem("The Ossuarch",
            "The first hit you take in a fight is 60% softer (a fight: 10 s since you were last hit).", "The first hit is 80% softer.", "A plate of bone that knows where the blow will land.", null));
    public static final RegistryObject<Item> HOPELESS_CLAW = ITEMS.register("hopeless_claw", () -> new com.ironspellgrimoire.item.SignatureItem("The Beast of Despair",
            "Your hits on foes below 30% health do 25% more.", "40% more.", "It still aches for the end of things.", null));
    public static final RegistryObject<Item> TURNCOAT_SIGIL = ITEMS.register("turncoat_sigil", () -> new com.ironspellgrimoire.item.SignatureItem("Rhya the Disloyal",
            "An elite you kill has a 20% chance to rise as a shadow that fights for you for 20 s.", "35% chance, for 30 s.", "Loyalty, Rhya said, is only a price not yet named.", null));
    public static final RegistryObject<Item> LICHS_PAGE = ITEMS.register("lichs_page", () -> new com.ironspellgrimoire.item.SignatureItem("Licht",
            "Written into a grimoire with its own tree: +3 tree points.", "+5 tree points.", "A page from a book that was never finished.", "LichPage"));
    public static final RegistryObject<Item> GRAVE_KNOT = ITEMS.register("grave_knot", () -> new com.ironspellgrimoire.item.SignatureItem("The Revenant",
            "Once every 5 minutes, a killing blow leaves you at 1 health and gives back 30% of your mana.", "Every 3 minutes, and 50% of your mana.", "Tied by someone who refused to stay buried.", null));
    public static final RegistryObject<Item> HEXBOUND_INK = ITEMS.register("hexbound_ink", () -> new com.ironspellgrimoire.item.SignatureItem("The Curse Witch",
            "Written into a grimoire: cast the same spell three times in a row and the third costs no mana.", "The fourth in a row costs half, too.", "It writes itself a little further each night.", "Hexbound"));
    public static final RegistryObject<Item> UNBOUND_SEAL = ITEMS.register("unbound_seal", () -> new com.ironspellgrimoire.item.SignatureItem("Licht, the Unbound",
            "Written into an Ascended grimoire: its ultimate holds a second charge (it recharges every 3 minutes).", "The second charge recharges every 2 minutes.", "Whatever it held shut is open now.", "UnboundSeal"));
    public static final RegistryObject<Item> IRONBOUND_VOW = ITEMS.register("ironbound_vow", () -> new com.ironspellgrimoire.item.SignatureItem("The Ironbound Twins",
            "While another mage stands within 8 blocks of you, you both take 10% less damage.", "15% less, within 12 blocks.", "Two oaths, one chain.", null));
    public static final java.util.List<RegistryObject<Item>> SIGNATURES = java.util.List.of(MARROW_PLATE, HOPELESS_CLAW, TURNCOAT_SIGIL, LICHS_PAGE, GRAVE_KNOT, HEXBOUND_INK, UNBOUND_SEAL, IRONBOUND_VOW);
    /** The wild leaders' charms (server/FolkCharms), rare drops. */
    public static final RegistryObject<Item> MOSS_KNOT = ITEMS.register("moss_knot", () -> new com.ironspellgrimoire.item.SignatureItem("The Fen Matron",
            "After 8 s without being hit, you heal 2 health every 4 s.", "", "Wet, warm, and still growing.", null));
    public static final RegistryObject<Item> SLATE_RING = ITEMS.register("slate_ring", () -> new com.ironspellgrimoire.item.SignatureItem("The Peak Warden",
            "+2 armour and 15% knockback resistance.", "", "Heavy as the mountain's patience.", null));
    public static final RegistryObject<Item> SUN_SHARD = ITEMS.register("sun_shard", () -> new com.ironspellgrimoire.item.SignatureItem("The Sun Herald",
            "Your spells do 8% more under the open daytime sky.", "", "Still warm, long after sunset.", null));
    public static final RegistryObject<Item> RIME_PIN = ITEMS.register("rime_pin", () -> new com.ironspellgrimoire.item.SignatureItem("The Hoarfrost Jarl",
            "Your melee hits slow the foe by 20% for 2 s.", "", "It never quite thaws.", null));
    public static final RegistryObject<Item> LANTERN_EYE = ITEMS.register("lantern_eye", () -> new com.ironspellgrimoire.item.SignatureItem("The Deepwarden",
            "You do 15% more damage while you stand in the dark.", "", "It sees what the dark keeps.", null));
    /** A fallen star's heart (server/FallingStars): crack it open for a Mana Core of tier II or III. */
    public static final RegistryObject<Item> STAR_CORE = ITEMS.register("star_core", () -> new com.ironspellgrimoire.item.StarCoreItem());
    /** ASHFALL (server/Story): the Journal, the pages Sallow's people carry, and what the party takes from Father Sallow. */
    public static final RegistryObject<Item> STORY_JOURNAL = ITEMS.register("story_journal", () -> new com.ironspellgrimoire.item.StoryJournalItem());
    public static final RegistryObject<Item> ASHEN_PAGE = ITEMS.register("ashen_page", () -> new com.ironspellgrimoire.item.AshenPageItem());
    public static final RegistryObject<Item> SALLOW_HOOK = ITEMS.register("sallow_hook", () -> new com.ironspellgrimoire.item.SignatureItem("Father Sallow",
            "Your hits on a foe below 30% health do 15% more.", "", "Taken from his hand. It's still sharp.", null));
    public static final RegistryObject<Item> SALLOW_ROSARY = ITEMS.register("sallow_rosary", () -> new com.ironspellgrimoire.item.SignatureItem("Father Sallow",
            "A blow that would kill you leaves you at 1 health instead - once every 2 minutes.", "", "He gave it for his life. One bead still burns.", null));

    /** ASHFALL, Arc II: what the party takes out of the vault - the Magistrate's seal (won the final) or the city's token (threw it). */
    public static final RegistryObject<Item> VEY_SEAL = ITEMS.register("vey_seal", () -> new com.ironspellgrimoire.item.SignatureItem("Magistrate Vey",
            "Each hit on the same foe within 4 s does 3% more than the last, up to 15% more.", "", "Every blow, written down. Every debt, collected.", null));
    public static final RegistryObject<Item> CINDER_TOKEN = ITEMS.register("cinder_token", () -> new com.ironspellgrimoire.item.SignatureItem("The crowd of Cindermarch",
            "Below 40% health, you take 15% less damage.", "", "Thrown down to you from the stands, still warm from someone's hand.", null));
    /** ASHFALL, Arc III: what the party is left with - Sedge's reed (held Ashwick) or the Mirefolk's beads (went down for them). */
    public static final RegistryObject<Item> SEDGE_REED = ITEMS.register("sedge_reed", () -> new com.ironspellgrimoire.item.SignatureItem("Old Sedge",
            "Stand your ground: after 1 s without moving, you take 12% less damage.", "", "Pressed into the Reeve's hand by someone going down into the dark.", null));
    public static final RegistryObject<Item> FENWATER_BEADS = ITEMS.register("fenwater_beads", () -> new com.ironspellgrimoire.item.SignatureItem("The Fenwater clans",
            "Each foe you kill heals you 2 health (at most once every 2 s).", "", "Forty strings of them, from forty people who came up alive. This is one.", null));
    public static final RegistryObject<Item> LICHT_SPAWN_EGG = ITEMS.register("licht_spawn_egg",
            () -> new net.minecraftforge.common.ForgeSpawnEggItem(com.ironspellgrimoire.registry.AddonEntities.LICHT, 0xF0EEE0, 0xE8C860, new Item.Properties()));
    public static final RegistryObject<Item> REVENANT_SPAWN_EGG = ITEMS.register("revenant_spawn_egg",
            () -> new net.minecraftforge.common.ForgeSpawnEggItem(com.ironspellgrimoire.registry.AddonEntities.REVENANT, 0x2A3A2A, 0x7AB060, new Item.Properties()));
    public static final RegistryObject<Item> DANTE_SPAWN_EGG = ITEMS.register("dante_spawn_egg",
            () -> new net.minecraftforge.common.ForgeSpawnEggItem(com.ironspellgrimoire.registry.AddonEntities.DANTE, 0x3C3C40, 0x9A9AA0, new Item.Properties()));
    public static final RegistryObject<Item> CURSE_WITCH_SPAWN_EGG = ITEMS.register("curse_witch_spawn_egg",
            () -> new net.minecraftforge.common.ForgeSpawnEggItem(com.ironspellgrimoire.registry.AddonEntities.CURSE_WITCH, 0x3A1E4A, 0x8AE060, new Item.Properties()));
    /** Licht's white swords (only he holds them; they look like Asta's, in white). */
    public static final RegistryObject<Item> LICHT_SLAYER_SWORD = ITEMS.register("licht_slayer_sword", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> LICHT_DWELLER_SWORD = ITEMS.register("licht_dweller_sword", () -> new Item(new Item.Properties().stacksTo(1)));
    /** Spawns Rhya the Disloyal. */
    public static final RegistryObject<Item> RHYA_SPAWN_EGG = ITEMS.register("rhya_spawn_egg",
            () -> new net.minecraftforge.common.ForgeSpawnEggItem(com.ironspellgrimoire.registry.AddonEntities.RHYA, 0xD8D0C0, 0x7A5CD0, new Item.Properties()));


    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("iron_spell_grimoire", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.iron_spell_grimoire"))
            .icon(() -> BLACK_GRIMOIRE.get().getDefaultInstance())
            .displayItems((params, out) -> {
                ItemStack book = new ItemStack(BLACK_GRIMOIRE.get());
                ((IPresetSpellContainer) BLACK_GRIMOIRE.get()).initializeSpellContainer(book);
                out.accept(book);
                ItemStack dark = new ItemStack(DARK_GRIMOIRE.get());
                ((IPresetSpellContainer) DARK_GRIMOIRE.get()).initializeSpellContainer(dark);
                out.accept(dark);
                out.accept(DARK_KATANA.get());
                ItemStack wind = new ItemStack(WIND_GRIMOIRE.get());
                ((IPresetSpellContainer) WIND_GRIMOIRE.get()).initializeSpellContainer(wind);
                out.accept(wind);
                ItemStack mercury = new ItemStack(MERCURY_GRIMOIRE.get());
                ((IPresetSpellContainer) MERCURY_GRIMOIRE.get()).initializeSpellContainer(mercury);
                out.accept(mercury);
                ItemStack fire = new ItemStack(FIRE_GRIMOIRE.get());
                ((IPresetSpellContainer) FIRE_GRIMOIRE.get()).initializeSpellContainer(fire);
                out.accept(fire);
                ItemStack lightning = new ItemStack(LIGHTNING_GRIMOIRE.get());
                ((IPresetSpellContainer) LIGHTNING_GRIMOIRE.get()).initializeSpellContainer(lightning);
                out.accept(lightning);
                ItemStack hellfire = new ItemStack(HELLFIRE_GRIMOIRE.get());
                ((IPresetSpellContainer) HELLFIRE_GRIMOIRE.get()).initializeSpellContainer(hellfire);
                out.accept(hellfire);
                ItemStack bone = new ItemStack(BONE_GRIMOIRE.get());
                ((IPresetSpellContainer) BONE_GRIMOIRE.get()).initializeSpellContainer(bone);
                out.accept(bone);
                ItemStack steel = new ItemStack(STEEL_GRIMOIRE.get());
                ((IPresetSpellContainer) STEEL_GRIMOIRE.get()).initializeSpellContainer(steel);
                out.accept(steel);
                ItemStack thread = new ItemStack(THREAD_GRIMOIRE.get());
                ((IPresetSpellContainer) THREAD_GRIMOIRE.get()).initializeSpellContainer(thread);
                out.accept(thread);
                ItemStack space = new ItemStack(SPACE_GRIMOIRE.get());
                ((IPresetSpellContainer) SPACE_GRIMOIRE.get()).initializeSpellContainer(space);
                out.accept(space);
                for (var g : java.util.List.of(WATER_GRIMOIRE, MIRROR_GRIMOIRE, RIFT_GRIMOIRE, FLAME_SPIRIT_GRIMOIRE, LION_FLAME_GRIMOIRE, SLASH_GRIMOIRE, TIME_GRIMOIRE, LIGHT_GRIMOIRE, BLOOD_GRIMOIRE, GRAVITY_GRIMOIRE, SOUND_GRIMOIRE, INK_GRIMOIRE, ERROR_GRIMOIRE, TREASURE_GRIMOIRE, CHAIN_GRIMOIRE, HUNTER_GRIMOIRE, VOID_GRIMOIRE, GAMBLER_GRIMOIRE, TAROT_GRIMOIRE, ABYSS_GRIMOIRE, MECH_GRIMOIRE, WEATHER_GRIMOIRE, OVERDRIVE_GRIMOIRE, SHADOW_GRIMOIRE, PARASITE_GRIMOIRE, HUNGER_GRIMOIRE, TWINS_GRIMOIRE, ARCHITECT_GRIMOIRE, MERIDIAN_GRIMOIRE, OMEN_GRIMOIRE, VECTOR_GRIMOIRE, FUSE_GRIMOIRE, FORESEEN_GRIMOIRE, BOUND_GRIMOIRE)) {
                    ItemStack st = new ItemStack(g.get());
                    ((IPresetSpellContainer) g.get()).initializeSpellContainer(st);
                    out.accept(st);
                }
                out.accept(new ItemStack(ZENON_SPAWN_EGG.get()));
                out.accept(new ItemStack(BEAST_OF_DESPAIR_SPAWN_EGG.get()));
                out.accept(new ItemStack(RHYA_SPAWN_EGG.get()));
                out.accept(new ItemStack(LICHT_SPAWN_EGG.get()));
                out.accept(new ItemStack(REVENANT_SPAWN_EGG.get()));
                out.accept(new ItemStack(CURSE_WITCH_SPAWN_EGG.get()));
                out.accept(new ItemStack(DANTE_SPAWN_EGG.get()));
                out.accept(new ItemStack(RIFT_COMPASS.get()));
                for (var r : RELICS) out.accept(new ItemStack(r.get()));
                out.accept(new ItemStack(WORLD_TREE_LEAF.get()));
                out.accept(new ItemStack(ELVEN_WIND_CHARM.get()));
                out.accept(new ItemStack(RELIC_TWIN_HEAD.get()));
                out.accept(new ItemStack(RELIC_DRAG_HOOK.get()));
                out.accept(new ItemStack(RELIC_MIRROR_PLATE.get()));
                out.accept(new ItemStack(RELIC_HUNTING_NEEDLE.get()));
                out.accept(new ItemStack(RELIC_STORM_DIADEM.get()));
                out.accept(new ItemStack(RELIC_KEY_SPLINTER.get()));
                for (var r : java.util.List.of(PRISM_RIBBON, WARLORDS_STANDARD, LAST_BELL, LEDGER_COIN, RIVAL_TOKEN)) out.accept(new ItemStack(r.get()));
                for (var r : SIGNATURES) out.accept(new ItemStack(r.get()));
                for (var r : java.util.List.of(MOSS_KNOT, SLATE_RING, SUN_SHARD, RIME_PIN, LANTERN_EYE, STAR_CORE, STORY_JOURNAL, SALLOW_HOOK, SALLOW_ROSARY, VEY_SEAL, CINDER_TOKEN, SEDGE_REED, FENWATER_BEADS)) out.accept(new ItemStack(r.get()));
                out.accept(new ItemStack(PHYLACTERY.get()));
                out.accept(new ItemStack(DEVIL_SHARD.get()));
                out.accept(new ItemStack(MANA_CORE.get()));
                out.accept(new ItemStack(GRIMOIRE_CODEX.get()));
                out.accept(new ItemStack(MAGIC_BROOM.get()));
                for (var u : UPGRADES) out.accept(new ItemStack(u.get()));
                out.accept(AddonBlocks.GRIMOIRE_ALTAR_ITEM.get());
                out.accept(AddonBlocks.POSTER_BOARD_ITEM.get());
                out.accept(AddonBlocks.QUEST_BOARD_ITEM.get());
            })
            .build());
}
