package com.ironspellgrimoire.server.test;

import com.ironspellgrimoire.server.boss.*;
import com.ironspellgrimoire.server.core.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.progression.*;
import com.ironspellgrimoire.server.rift.*;
import com.ironspellgrimoire.server.stellar.*;
import com.ironspellgrimoire.server.story.*;
import com.ironspellgrimoire.server.world.*;

import com.ironspellgrimoire.entity.BeastOfDespair;
import com.ironspellgrimoire.network.AddonNetwork;
import com.ironspellgrimoire.registry.AddonEntities;
import com.ironspellgrimoire.registry.AddonSpellRegistry;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static com.ironspellgrimoire.server.test.GameTests.*;
import static com.ironspellgrimoire.server.test.StoryCases.*;
import static com.ironspellgrimoire.server.test.StellarCases.*;
import static com.ironspellgrimoire.server.test.RiftBossCases.*;
import static com.ironspellgrimoire.server.test.WorldCases.*;
import static com.ironspellgrimoire.server.test.GrimoireCases.*;

/**
 * The game tests themselves (server/GameTests runs them): every spell, the grimoires' own systems, the bosses, the
 * boards, saving. Kept apart from the runner so that adding or changing one test only reruns that test.
 */
public final class GameTestCases {
    private GameTestCases() {}

    /** Every test, in the order they run. */
    public static void build(List<Test> queue) {
        queue.add(saving());
        queue.add(boards());
        for (var e : AddonSpellRegistry.SPELLS.getEntries()) queue.add(new SpellTest(e.get()));
        queue.add(new IceTest());
        queue.add(new PathTest());
        queue.add(new BookMovesTest("gravity", com.ironspellgrimoire.registry.AddonItemRegistry.GRAVITY_GRIMOIRE::get, GravityFx.class,
                "gravity_bullet", (java.util.function.BiConsumer<ServerPlayer, Float>) GravityFx::gravityBullet, "",
                "weightless_step", (java.util.function.BiConsumer<ServerPlayer, Float>) GravityFx::weightlessStep, "c",
                "crushing_field", (java.util.function.BiConsumer<ServerPlayer, Float>) GravityFx::crushingField, "",
                "repulse", (java.util.function.BiConsumer<ServerPlayer, Float>) GravityFx::repulse, "c",
                "gravity_well", (java.util.function.BiConsumer<ServerPlayer, Float>) GravityFx::gravityWell, "",
                "gravity_lift", (java.util.function.BiConsumer<ServerPlayer, Float>) GravityFx::gravityLift, "",
                "orbiting_mass", (java.util.function.BiConsumer<ServerPlayer, Float>) GravityFx::orbitingMass, "",
                "heavy_descent", (java.util.function.BiConsumer<ServerPlayer, Float>) GravityFx::heavyDescent, "",
                "mass_domain", (java.util.function.BiConsumer<ServerPlayer, Float>) GravityFx::massDomain, "q",
                "starfall_collapse", (java.util.function.BiConsumer<ServerPlayer, Float>) GravityFx::starfallCollapse, ""));
        queue.add(new BookMovesTest("sound", com.ironspellgrimoire.registry.AddonItemRegistry.SOUND_GRIMOIRE::get, SoundFx.class,
                "sonic_pulse", (java.util.function.BiConsumer<ServerPlayer, Float>) SoundFx::sonicPulse, "",
                "echo_step", (java.util.function.BiConsumer<ServerPlayer, Float>) SoundFx::echoStep, "",
                "tuning_strike", (java.util.function.BiConsumer<ServerPlayer, Float>) SoundFx::tuningStrike, "",
                "sound_barrier", (java.util.function.BiConsumer<ServerPlayer, Float>) SoundFx::soundBarrier, "c",
                "silence_field", (java.util.function.BiConsumer<ServerPlayer, Float>) SoundFx::silenceField, "",
                "thunderclap", (java.util.function.BiConsumer<ServerPlayer, Float>) SoundFx::thunderclap, "c",
                "sonic_lance", (java.util.function.BiConsumer<ServerPlayer, Float>) SoundFx::sonicLance, "",
                "echo_chamber", (java.util.function.BiConsumer<ServerPlayer, Float>) SoundFx::echoChamber, "",
                "crescendo", (java.util.function.BiConsumer<ServerPlayer, Float>) SoundFx::crescendoMode, "q",
                "final_chord", (java.util.function.BiConsumer<ServerPlayer, Float>) SoundFx::finalChord, ""));
        queue.add(new BookMovesTest("ink", com.ironspellgrimoire.registry.AddonItemRegistry.INK_GRIMOIRE::get, InkFx.class,
                "brush_stroke", (java.util.function.BiConsumer<ServerPlayer, Float>) InkFx::brushStroke, "c",
                "ink_splash", (java.util.function.BiConsumer<ServerPlayer, Float>) InkFx::inkSplash, "",
                "ink_serpent", (java.util.function.BiConsumer<ServerPlayer, Float>) InkFx::inkSerpent, "",
                "ink_blot", (java.util.function.BiConsumer<ServerPlayer, Float>) InkFx::inkBlot, "",
                "seal_script", (java.util.function.BiConsumer<ServerPlayer, Float>) InkFx::sealScript, "",
                "ink_beasts", (java.util.function.BiConsumer<ServerPlayer, Float>) InkFx::inkBeasts, "",
                "ink_rain", (java.util.function.BiConsumer<ServerPlayer, Float>) InkFx::inkRain, "",
                "ink_wave", (java.util.function.BiConsumer<ServerPlayer, Float>) InkFx::inkWave, "",
                "masterpiece", (java.util.function.BiConsumer<ServerPlayer, Float>) InkFx::masterpieceMode, "q",
                "grand_calligraphy", (java.util.function.BiConsumer<ServerPlayer, Float>) InkFx::grandCalligraphy, ""));
        queue.add(new BookMovesTest("error", com.ironspellgrimoire.registry.AddonItemRegistry.ERROR_GRIMOIRE::get, ErrorFx.class,
                "glitch_bolt", (java.util.function.BiConsumer<ServerPlayer, Float>) ErrorFx::glitchBolt, "",
                "frame_skip", (java.util.function.BiConsumer<ServerPlayer, Float>) ErrorFx::frameSkip, "",
                "corrupted_threads", (java.util.function.BiConsumer<ServerPlayer, Float>) ErrorFx::corruptedThreads, "",
                "lag_spike", (java.util.function.BiConsumer<ServerPlayer, Float>) ErrorFx::lagSpike, "",
                "copy_paste", (java.util.function.BiConsumer<ServerPlayer, Float>) ErrorFx::copyPaste, "",
                "crash_zone", (java.util.function.BiConsumer<ServerPlayer, Float>) ErrorFx::crashZone, "",
                "error_windows", (java.util.function.BiConsumer<ServerPlayer, Float>) ErrorFx::errorWindows, "",
                "blue_screen", (java.util.function.BiConsumer<ServerPlayer, Float>) ErrorFx::blueScreen, "",
                "fatal_error", (java.util.function.BiConsumer<ServerPlayer, Float>) ErrorFx::fatalError, "q",
                "system_crash", (java.util.function.BiConsumer<ServerPlayer, Float>) ErrorFx::systemCrash, ""));
        queue.add(new BookMovesTest("treasure", com.ironspellgrimoire.registry.AddonItemRegistry.TREASURE_GRIMOIRE::get, TreasureFx.class,
                "vault_volley", (java.util.function.BiConsumer<ServerPlayer, Float>) TreasureFx::vaultVolley, "",
                "gilded_spear", (java.util.function.BiConsumer<ServerPlayer, Float>) TreasureFx::gildedSpear, "",
                "vault_chains", (java.util.function.BiConsumer<ServerPlayer, Float>) TreasureFx::vaultChains, "",
                "blade_wall", (java.util.function.BiConsumer<ServerPlayer, Float>) TreasureFx::bladeWall, "c",
                "blade_rain", (java.util.function.BiConsumer<ServerPlayer, Float>) TreasureFx::bladeRain, "",
                "seeking_blades", (java.util.function.BiConsumer<ServerPlayer, Float>) TreasureFx::seekingBlades, "",
                "treasure_barrage", (java.util.function.BiConsumer<ServerPlayer, Float>) TreasureFx::treasureBarrage, "",
                "vault_aegis", (java.util.function.BiConsumer<ServerPlayer, Float>) TreasureFx::vaultAegis, "q",
                "kings_vault", (java.util.function.BiConsumer<ServerPlayer, Float>) TreasureFx::kingsVault, "",
                "vault_breaker", (java.util.function.BiConsumer<ServerPlayer, Float>) TreasureFx::vaultBreaker, ""));
        queue.add(new BookMovesTest("chain", com.ironspellgrimoire.registry.AddonItemRegistry.CHAIN_GRIMOIRE::get, ChainFx.class,
                "chain_lash", (java.util.function.BiConsumer<ServerPlayer, Float>) ChainFx::chainLash, "",
                "binding_chain", (java.util.function.BiConsumer<ServerPlayer, Float>) ChainFx::bindingChain, "",
                "dowsing_chain", (java.util.function.BiConsumer<ServerPlayer, Float>) ChainFx::dowsingChain, "",
                "healing_chain", (java.util.function.BiConsumer<ServerPlayer, Float>) ChainFx::healingChain, "q",
                "judgment_chain", (java.util.function.BiConsumer<ServerPlayer, Float>) ChainFx::judgmentChain, "",
                "stealing_chain", (java.util.function.BiConsumer<ServerPlayer, Float>) ChainFx::stealingChain, "",
                "chain_net", (java.util.function.BiConsumer<ServerPlayer, Float>) ChainFx::chainNet, "",
                "anchor_chain", (java.util.function.BiConsumer<ServerPlayer, Float>) ChainFx::anchorChain, "",
                "restriction", (java.util.function.BiConsumer<ServerPlayer, Float>) ChainFx::restriction, "q",
                "thousand_chains", (java.util.function.BiConsumer<ServerPlayer, Float>) ChainFx::thousandChains, ""));
        queue.add(new BookMovesTest("hunter", com.ironspellgrimoire.registry.AddonItemRegistry.HUNTER_GRIMOIRE::get, HunterFx.class,
                "saw_cleave", (java.util.function.BiConsumer<ServerPlayer, Float>) HunterFx::sawCleave, "c",
                "trick_switch", (java.util.function.BiConsumer<ServerPlayer, Float>) HunterFx::trickSwitch, "c",
                "silver_shot", (java.util.function.BiConsumer<ServerPlayer, Float>) HunterFx::silverShot, "",
                "quickstep", (java.util.function.BiConsumer<ServerPlayer, Float>) HunterFx::quickstep, "q",
                "visceral_strike", (java.util.function.BiConsumer<ServerPlayer, Float>) HunterFx::visceralStrike, "c",
                "hunters_mark", (java.util.function.BiConsumer<ServerPlayer, Float>) HunterFx::huntersMark, "",
                "rending_spin", (java.util.function.BiConsumer<ServerPlayer, Float>) HunterFx::rendingSpin, "c",
                "blood_volley", (java.util.function.BiConsumer<ServerPlayer, Float>) HunterFx::bloodVolley, "",
                "blood_moon_hunt", (java.util.function.BiConsumer<ServerPlayer, Float>) HunterFx::bloodMoonHunt, "q",
                "nightmare_cleave", (java.util.function.BiConsumer<ServerPlayer, Float>) HunterFx::nightmareCleave, ""));
        queue.add(new BookMovesTest("void", com.ironspellgrimoire.registry.AddonItemRegistry.VOID_GRIMOIRE::get, VoidFx.class,
                "erase", (java.util.function.BiConsumer<ServerPlayer, Float>) VoidFx::erase, "",
                "null_step", (java.util.function.BiConsumer<ServerPlayer, Float>) VoidFx::nullStep, "",
                "unmake", (java.util.function.BiConsumer<ServerPlayer, Float>) VoidFx::unmakeSpell, "",
                "nullify", (java.util.function.BiConsumer<ServerPlayer, Float>) VoidFx::nullify, "c",
                "seam", (java.util.function.BiConsumer<ServerPlayer, Float>) VoidFx::seamSpell, "",
                "absence", (java.util.function.BiConsumer<ServerPlayer, Float>) VoidFx::absenceSpell, "q",
                "void_lance", (java.util.function.BiConsumer<ServerPlayer, Float>) VoidFx::voidLance, "",
                "delete", (java.util.function.BiConsumer<ServerPlayer, Float>) VoidFx::deleteSpell, "",
                "emptiness", (java.util.function.BiConsumer<ServerPlayer, Float>) VoidFx::emptinessMode, "q",
                "origin_zero", (java.util.function.BiConsumer<ServerPlayer, Float>) VoidFx::originZero, ""));
        queue.add(new BookMovesTest("gambler", com.ironspellgrimoire.registry.AddonItemRegistry.GAMBLER_GRIMOIRE::get, GamblerFx.class,
                "coin_toss", (java.util.function.BiConsumer<ServerPlayer, Float>) GamblerFx::coinToss, "",
                "double_or_nothing", (java.util.function.BiConsumer<ServerPlayer, Float>) GamblerFx::doubleOrNothing, "q",
                "roulette", (java.util.function.BiConsumer<ServerPlayer, Float>) GamblerFx::roulette, "",
                "chip_shot", (java.util.function.BiConsumer<ServerPlayer, Float>) GamblerFx::chipShot, "",
                "lucky_seven", (java.util.function.BiConsumer<ServerPlayer, Float>) GamblerFx::luckySeven, "",
                "slot_machine", (java.util.function.BiConsumer<ServerPlayer, Float>) GamblerFx::slotMachine, "",
                "loaded_dice", (java.util.function.BiConsumer<ServerPlayer, Float>) GamblerFx::loadedDice, "",
                "insurance", (java.util.function.BiConsumer<ServerPlayer, Float>) GamblerFx::insurance, "q",
                "all_in", (java.util.function.BiConsumer<ServerPlayer, Float>) GamblerFx::allInMode, "q",
                "jackpot", (java.util.function.BiConsumer<ServerPlayer, Float>) GamblerFx::jackpot, ""));
        queue.add(new BookMovesTest("tarot", com.ironspellgrimoire.registry.AddonItemRegistry.TAROT_GRIMOIRE::get, TarotFx.class,
                "draw_card", (java.util.function.BiConsumer<ServerPlayer, Float>) TarotFx::drawCard, "q",
                "the_magician", (java.util.function.BiConsumer<ServerPlayer, Float>) TarotFx::magicianCard, "",
                "the_tower", (java.util.function.BiConsumer<ServerPlayer, Float>) TarotFx::towerCard, "",
                "the_star", (java.util.function.BiConsumer<ServerPlayer, Float>) TarotFx::starCard, "q",
                "death_card", (java.util.function.BiConsumer<ServerPlayer, Float>) TarotFx::deathCard, "c",
                "wheel_of_fortune", (java.util.function.BiConsumer<ServerPlayer, Float>) TarotFx::wheelCard, "cq",
                "the_hanged_man", (java.util.function.BiConsumer<ServerPlayer, Float>) TarotFx::hangedCard, "",
                "three_card_spread", (java.util.function.BiConsumer<ServerPlayer, Float>) TarotFx::threeCardSpread, "q",
                "the_world", (java.util.function.BiConsumer<ServerPlayer, Float>) TarotFx::worldMode, "q",
                "judgement", (java.util.function.BiConsumer<ServerPlayer, Float>) TarotFx::judgementCard, ""));
        queue.add(new BookMovesTest("abyss", com.ironspellgrimoire.registry.AddonItemRegistry.ABYSS_GRIMOIRE::get, AbyssFx.class,
                "crushing_pressure", (java.util.function.BiConsumer<ServerPlayer, Float>) AbyssFx::crushingPressure, "",
                "anglers_lure", (java.util.function.BiConsumer<ServerPlayer, Float>) AbyssFx::anglersLure, "",
                "abyssal_grasp", (java.util.function.BiConsumer<ServerPlayer, Float>) AbyssFx::abyssalGrasp, "",
                "undertow", (java.util.function.BiConsumer<ServerPlayer, Float>) AbyssFx::undertowSpell, "",
                "abyssal_dive", (java.util.function.BiConsumer<ServerPlayer, Float>) AbyssFx::abyssalDive, "",
                "depth_charge", (java.util.function.BiConsumer<ServerPlayer, Float>) AbyssFx::depthCharge, "",
                "leviathan", (java.util.function.BiConsumer<ServerPlayer, Float>) AbyssFx::leviathanSpell, "",
                "hadal_weight", (java.util.function.BiConsumer<ServerPlayer, Float>) AbyssFx::hadalWeight, "",
                "bioluminescence", (java.util.function.BiConsumer<ServerPlayer, Float>) AbyssFx::bioluminescence, "q",
                "the_trench", (java.util.function.BiConsumer<ServerPlayer, Float>) AbyssFx::theTrench, ""));
        queue.add(new BookMovesTest("mech", com.ironspellgrimoire.registry.AddonItemRegistry.MECH_GRIMOIRE::get, MechFx.class,
                "rivet_barrage", (java.util.function.BiConsumer<ServerPlayer, Float>) MechFx::rivetBarrage, "",
                "thruster_dash", (java.util.function.BiConsumer<ServerPlayer, Float>) MechFx::thrusterDash, "",
                "rocket_fist", (java.util.function.BiConsumer<ServerPlayer, Float>) MechFx::rocketFist, "",
                "piston_stomp", (java.util.function.BiConsumer<ServerPlayer, Float>) MechFx::pistonStomp, "c",
                "bulwark_plating", (java.util.function.BiConsumer<ServerPlayer, Float>) MechFx::bulwarkPlating, "q",
                "missile_swarm", (java.util.function.BiConsumer<ServerPlayer, Float>) MechFx::missileSwarm, "",
                "overclock", (java.util.function.BiConsumer<ServerPlayer, Float>) MechFx::overclockSpell, "q",
                "rail_cannon", (java.util.function.BiConsumer<ServerPlayer, Float>) MechFx::railCannon, "",
                "pilot", (java.util.function.BiConsumer<ServerPlayer, Float>) MechFx::pilotMode, "q",
                "titan_buster", (java.util.function.BiConsumer<ServerPlayer, Float>) MechFx::titanBuster, ""));
        queue.add(new BookMovesTest("slash", com.ironspellgrimoire.registry.AddonItemRegistry.SLASH_GRIMOIRE::get, SlashFx.class,
                "phantom_slash", (java.util.function.BiConsumer<ServerPlayer, Float>) SlashFx::phantomSlash, "",
                "crescent_cut", (java.util.function.BiConsumer<ServerPlayer, Float>) SlashFx::crescentCut, "",
                "shadow_step_slash", (java.util.function.BiConsumer<ServerPlayer, Float>) SlashFx::shadowStepSlash, "",
                "thousand_cuts", (java.util.function.BiConsumer<ServerPlayer, Float>) SlashFx::thousandCuts, "",
                "cross_reaper", (java.util.function.BiConsumer<ServerPlayer, Float>) SlashFx::crossReaper, "",
                "bleeding_edge", (java.util.function.BiConsumer<ServerPlayer, Float>) SlashFx::bleedingEdge, "",
                "ripper_frenzy", (java.util.function.BiConsumer<ServerPlayer, Float>) SlashFx::ripperFrenzy, "c",
                "bloody_massacre", (java.util.function.BiConsumer<ServerPlayer, Float>) SlashFx::bloodyMassacre, ""));
        queue.add(new BookMovesTest("weather", com.ironspellgrimoire.registry.AddonItemRegistry.WEATHER_GRIMOIRE::get, WeatherFx.class,
                "sunbeam", (java.util.function.BiConsumer<ServerPlayer, Float>) WeatherFx::sunbeamSpell, "",
                "downpour", (java.util.function.BiConsumer<ServerPlayer, Float>) WeatherFx::downpour, "",
                "thunder_strike", (java.util.function.BiConsumer<ServerPlayer, Float>) WeatherFx::thunderclap, "",
                "hailstorm", (java.util.function.BiConsumer<ServerPlayer, Float>) WeatherFx::hailstorm, "",
                "gale", (java.util.function.BiConsumer<ServerPlayer, Float>) WeatherFx::galeSpell, "",
                "fog_bank", (java.util.function.BiConsumer<ServerPlayer, Float>) WeatherFx::fogBank, "q",
                "cyclone", (java.util.function.BiConsumer<ServerPlayer, Float>) WeatherFx::cycloneSpell, "",
                "rainbow", (java.util.function.BiConsumer<ServerPlayer, Float>) WeatherFx::rainbowSpell, "",
                "eye_of_the_storm", (java.util.function.BiConsumer<ServerPlayer, Float>) WeatherFx::eyeOfTheStorm, "q",
                "cataclysm", (java.util.function.BiConsumer<ServerPlayer, Float>) WeatherFx::cataclysmSpell, ""));
        queue.add(new BookMovesTest("overdrive", com.ironspellgrimoire.registry.AddonItemRegistry.OVERDRIVE_GRIMOIRE::get, OverdriveFx.class,
                "draw_heartline", (java.util.function.BiConsumer<ServerPlayer, Float>) OverdriveFx::drawHeartline, "q",
                "pulse_cut", (java.util.function.BiConsumer<ServerPlayer, Float>) OverdriveFx::thunderDraw, "",
                "adrenaline_rush", (java.util.function.BiConsumer<ServerPlayer, Float>) OverdriveFx::adrenalineRush, "",
                "heartbeat", (java.util.function.BiConsumer<ServerPlayer, Float>) OverdriveFx::readPulse, "q",
                "flatline", (java.util.function.BiConsumer<ServerPlayer, Float>) OverdriveFx::flatlineThrust, "",
                "tachycardia", (java.util.function.BiConsumer<ServerPlayer, Float>) OverdriveFx::tachycardia, "",
                "second_wind", (java.util.function.BiConsumer<ServerPlayer, Float>) OverdriveFx::secondWind, "q",
                "ribbon_bind", (java.util.function.BiConsumer<ServerPlayer, Float>) OverdriveFx::ribbonBind, "",
                "redline", (java.util.function.BiConsumer<ServerPlayer, Float>) OverdriveFx::lastMinute, "q",
                "final_beat", (java.util.function.BiConsumer<ServerPlayer, Float>) OverdriveFx::finalBeat, ""));
        queue.add(new BookMovesTest("shadow", com.ironspellgrimoire.registry.AddonItemRegistry.SHADOW_GRIMOIRE::get, ShadowFx.class,
                "rise", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { ShadowFx.testRemnant(pl, pl.position().add(0, 0, 3)); ShadowFx.rise(pl, pw); }, "q",
                "umbral_step", (java.util.function.BiConsumer<ServerPlayer, Float>) ShadowFx::umbralStep, "",
                "unseen_hand", (java.util.function.BiConsumer<ServerPlayer, Float>) ShadowFx::unseenHand, "",
                "shadow_exchange", (java.util.function.BiConsumer<ServerPlayer, Float>) ShadowFx::shadowExchange, "q",
                "gate_of_shade", (java.util.function.BiConsumer<ServerPlayer, Float>) ShadowFx::gateOfShade, "q",
                "command_hunt", (java.util.function.BiConsumer<ServerPlayer, Float>) ShadowFx::commandHunt, "",
                "veil", (java.util.function.BiConsumer<ServerPlayer, Float>) ShadowFx::veil, "q",
                "ranks_of_shade", (java.util.function.BiConsumer<ServerPlayer, Float>) ShadowFx::ranksOfShade, "q",
                "status", (java.util.function.BiConsumer<ServerPlayer, Float>) HunterAscension::openStatus, "q",
                "market", (java.util.function.BiConsumer<ServerPlayer, Float>) HunterAscension::openMarket, "q",
                "sovereigns_grip", (java.util.function.BiConsumer<ServerPlayer, Float>) ShadowFx::sovereignsGrip, "",
                "shadow_step", (java.util.function.BiConsumer<ServerPlayer, Float>) ShadowFx::shadowStep, "q",
                "dread_roar", (java.util.function.BiConsumer<ServerPlayer, Float>) ShadowFx::dreadRoar, "q",
                "mantle_of_shades", (java.util.function.BiConsumer<ServerPlayer, Float>) ShadowFx::mantleOfShades, "q",
                "rally_of_the_fallen", (java.util.function.BiConsumer<ServerPlayer, Float>) ShadowFx::rallyOfTheFallen, "q",
                "sovereigns_domain", (java.util.function.BiConsumer<ServerPlayer, Float>) ShadowFx::sovereignsDomain, "q",
                "night_legion", (java.util.function.BiConsumer<ServerPlayer, Float>) ShadowFx::nightLegion, ""));
        queue.add(new HunterTest());
        queue.add(new BookMovesTest("parasite", com.ironspellgrimoire.registry.AddonItemRegistry.PARASITE_GRIMOIRE::get, ParasiteFx.class,
                "consume", (java.util.function.BiConsumer<ServerPlayer, Float>) ParasiteFx::consume, "c",
                "evolution", (java.util.function.BiConsumer<ServerPlayer, Float>) ParasiteFx::evolution, "q",
                "marrow_barrage", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { ParasiteFx.testFill(pl); ParasiteFx.marrowBarrage(pl, pw); }, "",
                "grasping_field", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { ParasiteFx.testFill(pl); ParasiteFx.graspingField(pl, pw); }, "",
                "spine_storm", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { ParasiteFx.testFill(pl); ParasiteFx.spineStorm(pl, pw); }, "c",
                "spine_storm: tempest", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { ParasiteFx.testPath(pl, ParasiteFx.U_STORM, 1); ParasiteFx.testFill(pl); ParasiteFx.spineStorm(pl, pw); }, "c",
                "spine_storm: impaler", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { ParasiteFx.testPath(pl, ParasiteFx.U_STORM, 2); ParasiteFx.testFill(pl); ParasiteFx.spineStorm(pl, pw); }, "",
                "grasping_field: maw", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { ParasiteFx.testPath(pl, ParasiteFx.U_FIELD, 1); ParasiteFx.testFill(pl); ParasiteFx.graspingField(pl, pw); }, "",
                "grasping_field: vortex", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { ParasiteFx.testPath(pl, ParasiteFx.U_FIELD, 2); ParasiteFx.testFill(pl); ParasiteFx.graspingField(pl, pw); }, "",
                "marrow_barrage: seeker", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { ParasiteFx.testPath(pl, ParasiteFx.U_BARRAGE, 1); ParasiteFx.testFill(pl); ParasiteFx.marrowBarrage(pl, pw); }, "",
                "marrow_barrage: bomb", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { ParasiteFx.testPath(pl, ParasiteFx.U_BARRAGE, 2); ParasiteFx.testFill(pl); ParasiteFx.marrowBarrage(pl, pw); }, "",
                "collapse_core", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { ParasiteFx.testFill(pl); ParasiteMoves.collapseCore(pl, pw); }, "",
                "pack_call", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { ParasiteFx.testFill(pl); ParasiteMoves.packCall(pl, pw); }, "q",
                "final form consume", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> {
                    ParasiteFx.testUnlockAll(pl); ParasiteFx.testStrain(pl, ParasiteFx.BRUTE); ParasiteFx.testFill(pl); ParasiteFx.testCooldowns(pl);
                    ParasiteMoves.finalFormStart(pl); ParasiteFx.consume(pl, pw); }, "c"));
        queue.add(new ParasiteTest());
        queue.add(new BookMovesTest("hunger", com.ironspellgrimoire.registry.AddonItemRegistry.HUNGER_GRIMOIRE::get, HungerFx.class,
                "draw_blade", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.draw(pl, pw); }, "q",
                "gnash", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 2); HungerFx.gnash(pl, pw); }, "c",
                "feast", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 4); HungerFx.feast(pl, pw); }, "c",
                "unleash: devouring bite", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 2); HungerFx.unleash(pl, pw); }, "c",
                "unleash: ossuary eruption", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 5); HungerFx.unleash(pl, pw); }, "c",
                "unleash: shard nova", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 10); HungerFx.unleash(pl, pw); }, "c",
                "unleash: umbral rend", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 15); HungerFx.unleash(pl, pw); }, "c",
                "unleash: pyre sweep", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 22); HungerFx.unleash(pl, pw); }, "c",
                "gnash: thrown", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 17); HungerFx.testBond(pl, 140); pl.setShiftKeyDown(true); HungerFx.gnash(pl, pw); pl.setShiftKeyDown(false); }, "c",
                "unleash: awakened pact", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 7); HungerFx.testBond(pl, 230); HungerFx.unleash(pl, pw); }, "c",
                "charge: bite", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 2); HungerFx.testCharge(pl); }, "c",
                "charge: bone walls", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 7); HungerFx.testCharge(pl); }, "c",
                "charge: crystal lunge", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 9); HungerFx.testCharge(pl); }, "c",
                "charge: shadow blink", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 16); HungerFx.testCharge(pl); }, "c",
                "charge: fire wheel", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 21); HungerFx.testCharge(pl); }, "c",
                "unleash: fossil prism (two paths)", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 23); HungerFx.unleash(pl, pw); }, "c",
                "unleash: ashen eclipse (two paths)", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 28); HungerFx.unleash(pl, pw); }, "c",
                "hunger_domain", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { HungerFx.testReset(pl); HungerFx.testUnlockAll(pl); pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHold(pl, 5); HungerFx.hungerDomain(pl, pw); HungerFx.feast(pl, pw); }, "c",
                "the_blade", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> HungerFx.theBlade(pl, pw), "q"));
        queue.add(new HungerTest());
        queue.add(new BookMovesTest("twins", com.ironspellgrimoire.registry.AddonItemRegistry.TWINS_GRIMOIRE::get, TwinsFx.class,
                "sol: sunstrike", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 0); TwinsFx.testLoad(pl, 0, 0, -1, -1, -1); TwinsArts.cast(pl, 0, 0); }, "c",
                "sol: flare shot", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 0); TwinsFx.testLoad(pl, 0, 1, -1, -1, -1); TwinsArts.cast(pl, 0, 1); }, "",
                "sol: solar lance", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 0); TwinsFx.testLoad(pl, 0, 2, -1, -1, -1); TwinsArts.cast(pl, 0, 2); }, "",
                "sol: helios wheel", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 0); TwinsFx.testLoad(pl, 0, 3, -1, -1, -1); TwinsArts.cast(pl, 0, 3); }, "",
                "sol: corona", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 0); TwinsFx.testLoad(pl, 0, 4, -1, -1, -1); TwinsArts.cast(pl, 0, 4); }, "c",
                "sol: zenith leap", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 0); TwinsFx.testLoad(pl, 0, 5, -1, -1, -1); TwinsArts.cast(pl, 0, 5); }, "c",
                "sol: dawnbreaker", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 0); TwinsFx.testLoad(pl, 0, 6, -1, -1, -1); TwinsArts.cast(pl, 0, 6); }, "c",
                "sol: sunspear barrage", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 0); TwinsFx.testLoad(pl, 0, 7, -1, -1, -1); TwinsArts.cast(pl, 0, 7); }, "",
                "nyx: moonstep", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 1); TwinsFx.testLoad(pl, 1, 0, -1, -1, -1); TwinsArts.cast(pl, 1, 0); }, "q",
                "nyx: frost needle", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 1); TwinsFx.testLoad(pl, 1, 1, -1, -1, -1); TwinsArts.cast(pl, 1, 1); }, "",
                "nyx: crescent fan", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 1); TwinsFx.testLoad(pl, 1, 2, -1, -1, -1); TwinsArts.cast(pl, 1, 2); }, "",
                "nyx: mirror double", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 1); TwinsFx.testLoad(pl, 1, 3, -1, -1, -1); TwinsArts.cast(pl, 1, 3); }, "q",
                "nyx: lunar veil", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 1); TwinsFx.testLoad(pl, 1, 4, -1, -1, -1); TwinsArts.cast(pl, 1, 4); }, "q",
                "nyx: starfall rain", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 1); TwinsFx.testLoad(pl, 1, 5, -1, -1, -1); TwinsArts.cast(pl, 1, 5); }, "",
                "nyx: tidelock", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 1); TwinsFx.testLoad(pl, 1, 6, -1, -1, -1); TwinsArts.cast(pl, 1, 6); }, "",
                "nyx: void rift", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 1); TwinsFx.testLoad(pl, 1, 7, -1, -1, -1); TwinsArts.cast(pl, 1, 7); }, "",
                "swap: sun flare", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 1); TwinsFx.testRes(pl, 100); TwinsFx.swap(pl); }, "c",
                "swap: crescent wave", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testActive(pl, 0); TwinsFx.testRes(pl, 100); TwinsFx.swap(pl); }, "",
                "twin_strike", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsArts.twinStrike(pl, pw); }, "c",
                "eclipse_union", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testCooldowns(pl); TwinsFx.testTrialWon(pl); TwinsArts.eclipseUnion(pl, pw); TwinsArts.cast(pl, 0, 6); TwinsArts.cast(pl, 1, 1); TwinsFx.testEndEclipse(pl); }, "c",
                "the_masks", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.theMasks(pl, pw); }, "q",
                "high_noon", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testActive(pl, 0); TwinsFx.highNoon(pl, pw); }, "c",
                "eventide", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testActive(pl, 1); TwinsFx.eventide(pl, pw); }, "q",
                "sol: helios wheel (perfected)", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testActive(pl, 0); TwinsFx.testLoad(pl, 0, 3, -1, -1, -1); TwinsFx.testUses(pl, 0, 3, 250); TwinsArts.cast(pl, 0, 3); }, "",
                "nyx: void rift (perfected)", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testActive(pl, 1); TwinsFx.testLoad(pl, 1, 7, -1, -1, -1); TwinsFx.testUses(pl, 1, 7, 250); TwinsArts.cast(pl, 1, 7); }, "",
                "echo shot", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { TwinsFx.testReset(pl); TwinsFx.testLevels(pl, 50, 50); TwinsFx.testActive(pl, 0); TwinsFx.testCombat(pl); TwinsFx.testEcho(pl); }, "c"));
        queue.add(new TwinsTest());
        queue.add(new BookMovesTest("architect", com.ironspellgrimoire.registry.AddonItemRegistry.ARCHITECT_GRIMOIRE::get, FortressFx.class,
                "barracks", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 0), "",
                "armoury", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 1), "",
                "training yard", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 2), "",
                "watchtower", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 3), "",
                "gatehouse", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 4), "c",
                "war room", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 5), "q",
                "observatory", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 6), "q",
                "library", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 7), "q",
                "arcanum", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 8), "",
                "scrying pool", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 9), "q",
                "alchemy lab", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 10), "",
                "rune vault", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 11), "q",
                "chapel", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 12), "q",
                "reliquary", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 13), "q",
                "crypt", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 14), "q",
                "bell tower", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 15), "c",
                "garden", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 16), "q",
                "hall of banners", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 17), "q",
                "forge", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 18), "",
                "foundry", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 19), "",
                "workshop", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 20), "",
                "siege yard", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 21), "",
                "cistern", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 22), "",
                "treasury", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 23), "q",
                "herald's gate", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 24), "q",
                "map room", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> archMove(pl, 25), "q",
                "throne room", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { archMove(pl, 0); FortressFx.testStars(pl, 5); FortressFx.handle(pl, 1, 26 * 100 + 1); FortressFx.castRoom(pl, 26); }, "q",
                "rampart", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { archSetup(pl); FortressFx.rampartPage(pl, pw); }, "q",
                "siege mode", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { archSetup(pl); FortressFx.handle(pl, 1, FortressFx.WATCHTOWER * 100); FortressFx.siegePage(pl, pw); }, "",
                "citadel", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { archSetup(pl); FortressFx.testLevel(pl, 10); for (int r = 0; r < 24; r++) FortressFx.handle(pl, 1, r * 100 + r); FortressFx.citadelPage(pl, pw); }, "",
                "the fortress", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> FortressFx.fortressPage(pl, pw), "q"));
        queue.add(new ArchitectTest());
        queue.add(new ArchitectCommandTest());
        queue.add(new EliteTest());
        queue.add(new BossTest("Ossuarch", AddonEntities.ZENON));
        queue.add(new BossTest("Beast of Despair", AddonEntities.BEAST_OF_DESPAIR));
        queue.add(new BossTest("Rhya", AddonEntities.RHYA));
        queue.add(new BossTest("Licht", AddonEntities.LICHT));
        queue.add(new BossTest("Revenant", AddonEntities.REVENANT));
        queue.add(new BossTest("Curse Witch", AddonEntities.CURSE_WITCH));
        queue.add(new BossTest("Cinder Sovereign", AddonEntities.CINDER_SOVEREIGN));
        queue.add(new BossTest("Memory Guardian", AddonEntities.MEMORY_GUARDIAN));
        queue.add(new BossTest("Dante", AddonEntities.DANTE));
        queue.add(new BossTest("Rift Lord", AddonEntities.RIFT_LORD));
        queue.add(new RivalTest());
        queue.add(new BookMovesTest("meridian", com.ironspellgrimoire.registry.AddonItemRegistry.MERIDIAN_GRIMOIRE::get, MeridianFx.class,
                "hearth star", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { pl.serverLevel().setDayTime(6000); MeridianFx.hearthStar(pl, pw); }, "",
                "haughty flare", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { pl.serverLevel().setDayTime(6000); MeridianFx.hearthStar(pl, pw); MeridianFx.haughtyFlare(pl, pw); }, "",
                "noonwave", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { pl.serverLevel().setDayTime(6000); MeridianFx.noonwave(pl, pw); }, "c",
                "call dayreaver", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { pl.serverLevel().setDayTime(6000); MeridianFx.callDayreaver(pl, pw); }, "q",
                "lamplight", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { pl.serverLevel().setDayTime(18000); MeridianFx.lamplight(pl, pw); }, "",
                "warm hands", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { pl.serverLevel().setDayTime(18000); MeridianFx.warmHands(pl, pw); }, "q",
                "last coal", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { pl.serverLevel().setDayTime(18000); MeridianFx.lastCoal(pl, pw); }, "q",
                "zenith unbound", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { pl.serverLevel().setDayTime(6000); MeridianFx.testReset(pl); MeridianFx.zenithUnbound(pl, pw); }, "q"));
        queue.add(new MeridianTest());
        queue.add(new BookMovesTest("omen", com.ironspellgrimoire.registry.AddonItemRegistry.OMEN_GRIMOIRE::get, OmenFx.class,
                "ill-fated path", (java.util.function.BiConsumer<ServerPlayer, Float>) OmenFx::illFatedPath, "q",
                "laden token", (java.util.function.BiConsumer<ServerPlayer, Float>) OmenFx::ladenToken, "q",
                "afterimage", (java.util.function.BiConsumer<ServerPlayer, Float>) OmenFx::afterimage, "q",
                "needle rain", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { for (var m : pl.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, pl.getBoundingBox().inflate(28))) m.setTarget(pl); OmenFx.needleRain(pl, pw); }, "",
                "domino", (java.util.function.BiConsumer<ServerPlayer, Float>) OmenFx::domino, "q",
                "stillness", (java.util.function.BiConsumer<ServerPlayer, Float>) OmenFx::stillness, "q",
                "karma's ledger", (java.util.function.BiConsumer<ServerPlayer, Float>) OmenFx::karmasLedger, "",
                "the law itself", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { for (var m : pl.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, pl.getBoundingBox().inflate(28))) m.setTarget(pl); OmenFx.theLawItself(pl, pw); }, ""));
        queue.add(new OmenTest());
        queue.add(new BookMovesTest("vector", com.ironspellgrimoire.registry.AddonItemRegistry.VECTOR_GRIMOIRE::get, VectorFx.class,
                "redirect", (java.util.function.BiConsumer<ServerPlayer, Float>) VectorFx::redirect, "", "recoil step", (java.util.function.BiConsumer<ServerPlayer, Float>) VectorFx::recoilStep, "q", "return to sender", (java.util.function.BiConsumer<ServerPlayer, Float>) VectorFx::returnToSender, "q",
                "pressure gust", (java.util.function.BiConsumer<ServerPlayer, Float>) VectorFx::pressureGust, "", "pulse touch", (java.util.function.BiConsumer<ServerPlayer, Float>) VectorFx::pulseTouch, "q", "wind vector", (java.util.function.BiConsumer<ServerPlayer, Float>) VectorFx::windVector, "q",
                "plasma point", (java.util.function.BiConsumer<ServerPlayer, Float>) VectorFx::plasmaPoint, "q", "vector absolute", (java.util.function.BiConsumer<ServerPlayer, Float>) VectorFx::vectorAbsolute, "q"));
        queue.add(new BookMovesTest("quiet fuse", com.ironspellgrimoire.registry.AddonItemRegistry.FUSE_GRIMOIRE::get, FuseFx.class,
                "prime item", (java.util.function.BiConsumer<ServerPlayer, Float>) FuseFx::primeItem, "q",
                "detonate", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { for (var m : pl.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, pl.getBoundingBox().inflate(28))) FuseFx.arm(pl, m, true); FuseFx.detonate(pl, pw); }, "", "heat seeker", (java.util.function.BiConsumer<ServerPlayer, Float>) FuseFx::heatSeeker, "q",
                "air bubble", (java.util.function.BiConsumer<ServerPlayer, Float>) FuseFx::airBubble, "q", "contact charge", (java.util.function.BiConsumer<ServerPlayer, Float>) FuseFx::contactCharge, "q", "chain fuse", (java.util.function.BiConsumer<ServerPlayer, Float>) FuseFx::chainFuse, "q",
                "hidden tenant", (java.util.function.BiConsumer<ServerPlayer, Float>) FuseFx::hiddenTenant, "q", "loop of ruin", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { for (var m : pl.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, pl.getBoundingBox().inflate(28))) FuseFx.arm(pl, m, true); FuseFx.loopOfRuin(pl, pw); }, ""));
        queue.add(new BookMovesTest("foreseen", com.ironspellgrimoire.registry.AddonItemRegistry.FORESEEN_GRIMOIRE::get, ForeseenFx.class,
                "step through", (java.util.function.BiConsumer<ServerPlayer, Float>) ForeseenFx::stepThrough, "q", "read intent", (java.util.function.BiConsumer<ServerPlayer, Float>) ForeseenFx::readIntent, "q", "punish", (java.util.function.BiConsumer<ServerPlayer, Float>) ForeseenFx::punish, "c",
                "false future", (java.util.function.BiConsumer<ServerPlayer, Float>) ForeseenFx::falseFuture, "q", "snap back", (java.util.function.BiConsumer<ServerPlayer, Float>) ForeseenFx::snapBack, "q", "inevitable", (java.util.function.BiConsumer<ServerPlayer, Float>) ForeseenFx::inevitable, "",
                "seen it before", (java.util.function.BiConsumer<ServerPlayer, Float>) ForeseenFx::seenItBefore, "q", "rewrite", (java.util.function.BiConsumer<ServerPlayer, Float>) ForeseenFx::rewrite, "q"));
        queue.add(new TrioTest(BookTree.VECTOR));
        queue.add(new TrioTest(BookTree.FUSE));
        queue.add(new TrioTest(BookTree.FORESEEN));
        queue.add(new BookMovesTest("bound demon", com.ironspellgrimoire.registry.AddonItemRegistry.BOUND_GRIMOIRE::get, BoundFx.class,
                "demon draw", (java.util.function.BiConsumer<ServerPlayer, Float>) BoundFx::demonDraw, "q", "cursed edge", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { BoundFx.draw(pl, false); BoundFx.cursedEdge(pl, pw); }, "", "demon's whisper", (java.util.function.BiConsumer<ServerPlayer, Float>) BoundFx::demonsWhisper, "q",
                "bond guard", (java.util.function.BiConsumer<ServerPlayer, Float>) BoundFx::bondGuard, "q", "demon flurry", (java.util.function.BiConsumer<ServerPlayer, Float>) BoundFx::demonFlurry, "c", "sinner's mark", (java.util.function.BiConsumer<ServerPlayer, Float>) BoundFx::sinnersMark, "q",
                "demon's reach", (java.util.function.BiConsumer<ServerPlayer, Float>) BoundFx::demonsReach, "", "the last seraph", (java.util.function.BiConsumer<ServerPlayer, Float>) BoundFx::lastSeraph, "q",
                "seraph: judgment feathers", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { BoundFx.awaken(pl, false); SeraphFx.feathers(pl, pw); }, "",
                "seraph: wing cleave", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { BoundFx.awaken(pl, false); SeraphFx.wingCleave(pl, pw); }, "c",
                "seraph: salt lance", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { BoundFx.awaken(pl, false); SeraphFx.saltLance(pl, pw); }, "",
                "seraph: verdict", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { BoundFx.awaken(pl, false); SeraphFx.verdict(pl, pw); }, "",
                "seraph: fall of heaven", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { BoundFx.awaken(pl, false); SeraphFx.fallOfHeaven(pl, pw); }, "",
                "seraph: fold the wing", (java.util.function.BiConsumer<ServerPlayer, Float>) (pl, pw) -> { BoundFx.awaken(pl, false); SeraphFx.foldWing(pl, pw); if (BoundFx.testAwake(pl)) throw new IllegalStateException("the wing didn't fold"); }, "q"));
        queue.add(new TrioTest(BookTree.BOUND));
        queue.add(new TrioTest(BookTree.OMEN));
        queue.add(new TrioTest(BookTree.BLACK));
        queue.add(new TrioTest(BookTree.DARK));
        queue.add(new TrioTest(BookTree.WIND));
        queue.add(new TrioTest(BookTree.MERIDIAN));
        queue.add(new TrioTest(BookTree.OVERDRIVE));
        queue.add(new TrioTest(BookTree.WEATHER));
        queue.add(new TrioTest(BookTree.TREASURE));
        queue.add(new TrioTest(BookTree.SLASH));
        queue.add(new KeepGrimoireTest());
        queue.add(new LadderTest());
        queue.add(new BossFightTest());
        queue.add(new LairTest());
        queue.add(new GateTest());
        queue.add(new RoomResetTest());
        queue.add(new RiftLockTest());
        queue.add(new StellarFlipTest());
        queue.add(new StellarChapterTest());
        queue.add(new StarRulesTest());
        queue.add(new StellarCombosTest());
        queue.add(new GaleFormTest());
        queue.add(new ZephyrEdgeTest());
        queue.add(new StarFormTest());
        queue.add(new MeridianSpikeTest());
        queue.add(new TwinSkyTest());
        queue.add(new PvpDamageTest());
        queue.add(new RiftGrandTest());
        queue.add(new RiftFixesTest());
        queue.add(new SecondShowerTest());
        queue.add(new ExamBossTest());
        queue.add(check("party: allies can't hurt each other", () -> {
            ServerPlayer o = net.minecraftforge.common.util.FakePlayerFactory.get(sl(), new com.mojang.authlib.GameProfile(java.util.UUID.fromString("0c0ffee0-0000-4000-8000-00000000a11e"), "isg_party_test"));
            List<String> bad = new ArrayList<>();
            if (GrimoireParty.allies(p, o)) bad.add("allies before joining a party");
            GrimoireParty.testJoin(p, o);
            if (!GrimoireParty.allies(p, o)) bad.add("not allies in one party");
            if (com.ironspellgrimoire.AddonConfig.mayHurt(p, o)) bad.add("a spell may still hurt a party member");
            if (OmenFx.hostile(p, o) || OmenFx.pursues(o, p)) bad.add("Ill Omen still marks a party member");
            GrimoireParty.testClear(p); GrimoireParty.testClear(o);
            if (GrimoireParty.allies(p, o)) bad.add("still allies after leaving");
            if (bad.isEmpty()) pass("party: allies can't hurt each other", "allies only in a party; spells and marks pass them by");
            else fail("party: allies can't hurt each other", String.join("; ", bad));
        }, GrimoireParty.class));
        queue.add(check("modes last twice as long", () -> {
            List<String> bad = new ArrayList<>();
            if (ModeTime.ZONE != 800) bad.add("a Mana Zone lasts " + ModeTime.ZONE + " ticks");
            if (TwinsFx.ECLIPSE != 800) bad.add("Eclipse Union lasts " + TwinsFx.ECLIPSE);
            if (!ModeTime.MODES.contains("devil_union") || !ModeTime.MODES.contains("mana_zone")) bad.add("a mode is missing from the longer cooldown");
            if (bad.isEmpty()) pass("modes last twice as long", "zones 40 s, the modes doubled, their cooldowns x1.5");
            else fail("modes last twice as long", String.join("; ", bad));
        }, ModeTime.class));
        queue.add(new MobProgressTest());
        queue.add(new RelicTest());
        queue.add(new FolkTest());
        queue.add(new IronTwinsTest());
        queue.add(new StarTest());
        queue.add(new WorldEventsTest());
        queue.add(new StoryFlowTest());
        queue.add(new StoryPartsTest());
        queue.add(new SallowTest());
        queue.add(new ProvingTest(false));
        queue.add(new ProvingTest(true));
        queue.add(new HollowWarTest(true));
        queue.add(new HollowWarTest(false));
        queue.add(new FallenStarTest(true));
        queue.add(new FallenStarTest(false));
        queue.add(new StarBrandTest());
        queue.add(new StarbornTest(false));
        queue.add(new StarbornTest(true));
        queue.add(new StarMovesTest());
        queue.add(new ResonanceTest());
        queue.add(new KindredLightTest());
        queue.add(new MawFightTest());
        queue.add(new CommonMobXpTest());
        queue.add(new RiftPartyTest());
        queue.add(new RiftScalingTest());
        queue.add(new MultiplayerTest());
        queue.add(new StressTest());
        queue.add(new BossTest("Seren Vale", AddonEntities.SEREN_VALE));
        queue.add(new BossTest("Brannoch Tor", AddonEntities.BRANNOCH_TOR));
        queue.add(new BossTest("Alder Bellmar", AddonEntities.ALDER_BELLMAR));
        queue.add(new BossTest("Wren Bellmar", AddonEntities.WREN_BELLMAR));
        queue.add(new BossTest("Mira Hollowell", AddonEntities.MIRA_HOLLOWELL));
        queue.add(exam());
        queue.add(raid());
    }

    /** Equip a mastered grimoire (for the tests below). */
    public static void wear(net.minecraft.world.item.Item item) {
        ItemStack bk = new ItemStack(item);
        CompoundTag mt = new CompoundTag(); mt.putInt("xp", 10_000_000);
        bk.getOrCreateTag().put(GrimoireMastery.masteryTag(), mt);
        top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, bk));
    }

    public static ItemStack windBook(ServerPlayer p, boolean mastered) {
        ItemStack book = new ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.WIND_GRIMOIRE.get());
        ((com.ironspellgrimoire.item.WindGrimoireItem) book.getItem()).initializeSpellContainer(book);
        if (mastered) { net.minecraft.nbt.CompoundTag mt = new net.minecraft.nbt.CompoundTag(); mt.putInt("xp", 10_000_000); book.getOrCreateTag().put(GrimoireMastery.masteryTag(), mt); book.getOrCreateTag().putBoolean("Ascended", true); }   // (past the exam: mastery 7)
        top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, book));
        return io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
    }

    public static java.util.Set<String> pages(ItemStack b) {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (var sl : io.redspace.ironsspellbooks.api.spells.ISpellContainer.get(b).getAllSpells()) if (sl != null && sl.getSpell() != null) out.add(sl.getSpell().getSpellResource().getPath());
        return out;
    }

    /** A test that's just a check, run at once. */
    static Test check(String name, Runnable r, Class<?>... roots) {
        return new Test(name) {
            @Override public Class<?>[] roots() { return roots.length == 0 ? null : roots; }
            @Override public void start() {}
            @Override public boolean tick(int t) {
                try { r.run(); } catch (Throwable x) { fail(name, "threw: " + x); }
                return true;
            }
        };
    }

    static Test boards() {
        return check("boards", () -> {
            resetPlayer(false);
            BlockPos at = p.blockPosition();
            p.getPersistentData().remove("isg_bounty_offers"); p.getPersistentData().remove("isg_quest_offers");
            Boards.open(p, Boards.BOUNTY, at);
            int stars = Bounties.stars(p);
            if (stars < Boards.REROLL_COST) Bounties.addStars(p, Boards.REROLL_COST);
            stars = Bounties.stars(p);
            Boards.pick(p, Boards.BOUNTY, -2);
            if (Bounties.stars(p) == stars - Boards.REROLL_COST) pass("boards: new notes", "cost " + Boards.REROLL_COST + " stars"); else fail("boards: new notes", "stars " + stars + " -> " + Bounties.stars(p));
            if (Bounties.hunting(p)) Bounties.cancel(p);
            p.getPersistentData().remove("isg_bounty_next");
            Boards.open(p, Boards.BOUNTY, at);
            Boards.pick(p, Boards.BOUNTY, 0);
            if (Bounties.hunting(p)) pass("boards: take a bounty", Bounties.huntingName(p)); else fail("boards: take a bounty", "no hunt after taking a note (maybe the board is waiting: next at " + Bounties.nextAt(p) + ")");
            Boards.pick(p, Boards.BOUNTY, -1);
            if (!Bounties.hunting(p)) pass("boards: give up a bounty", ""); else fail("boards: give up a bounty", "still hunting");
            Boards.open(p, Boards.QUEST, at);
            Boards.pick(p, Boards.QUEST, 0);
            if (Quests.questing(p)) pass("boards: take a quest", Quests.questTitle(p)); else fail("boards: take a quest", "no quest after taking a note");
            Boards.pick(p, Boards.QUEST, -1);
            if (!Quests.questing(p)) pass("boards: give up a quest", ""); else fail("boards: give up a quest", "still on it");
        }, Boards.class, Bounties.class, Quests.class);
    }

    static Test exam() {
        return new Test("rift: Magic Knight Exam") {
            @Override public Class<?>[] roots() { return new Class<?>[]{Rifts.class}; }
            @Override public void start() { clearArea(); resetPlayer(false); Rifts.startExam(p); }
            @Override public boolean tick(int t) {
                if (t == 60) {
                    boolean in = p.level().dimension().equals(Rifts.RIFT);   // (the exam is a real rift, not a story place)
                    Rifts.Rift r = Rifts.riftOf(p);
                    if (in && r != null) pass(name, "inside, " + r.rooms.size() + " rooms"); else fail(name, "not inside the rift after 3 s (" + p.level().dimension().location() + ")");
                    Rifts.leave(p);
                }
                if (t < 100) return false;
                if (p.level().dimension().equals(Level.OVERWORLD)) pass("rift: leaving", "back in the overworld"); else fail("rift: leaving", "still in " + p.level().dimension().location());
                resetPlayer(false);
                return true;
            }
        };
    }

    static Test raid() {
        return new Test("elf raid") {
            @Override public Class<?>[] roots() { return new Class<?>[]{ElfRaids.class}; }
            int waves; boolean elvesSeen;
            @Override public void start() { clearArea(); resetPlayer(false); ElfRaids.start(p, home, true); }
            @Override public boolean tick(int t) {
                p.setHealth(p.getMaxHealth());
                if (t % 20 == 0) {   // the defenders win every fight at once
                    boolean any = false;
                    for (Entity e : sl().getEntities((Entity) null, new AABB(home, home).inflate(60), e -> e instanceof Mob)) {
                        boolean elf = e.getCustomName() != null && e.getCustomName().getString().contains("Elf");
                        if (elf || e.getPersistentData().getBoolean("isg_raid_leader")) { any = true; e.kill(); }
                    }
                    if (any && !elvesSeen) waves++;
                    p.teleportTo(home.x, home.y, home.z);
                    elvesSeen = any;
                }
                if (t % 40 == 0) {
                    BlockPos c = BlockPos.containing(home);
                    for (BlockPos q : BlockPos.betweenClosed(c.offset(-12, -3, -12), c.offset(12, 4, 12))) {
                        BlockEntity be = sl().getBlockEntity(q);
                        if (be instanceof ChestBlockEntity ch && ch.getCustomName() != null && ch.getCustomName().getString().contains("Spoils")) {
                            if (waves >= 4) pass(name, waves + " wave(s) beaten, spoils chest at " + q.getX() + "," + q.getY() + "," + q.getZ());
                            else fail(name, "the spoils chest came after only " + waves + " wave(s) of elves were seen (did they spawn?)");
                            sl().removeBlock(q, false);
                            return true;
                        }
                    }
                }
                if (t > 20 * 150) { fail(name, "no spoils chest after 150 s (" + waves + " wave(s) seen)"); return true; }
                return false;
            }
        };
    }

    static Test saving() {
        return check("saving and loading", () -> {
            CompoundTag a = p.saveWithoutId(new CompoundTag());
            CompoundTag b = roundTrip(a);
            if (a.equals(b)) pass("save: player data", a.getAllKeys().size() + " keys"); else fail("save: player data", "changed by writing and reading it back");
            CompoundTag r1 = Rifts.saveForTest(p.server);
            CompoundTag r2 = Rifts.saveForTest(Rifts.loadForTest(roundTrip(r1)));
            if (r1.equals(r2)) pass("save: rifts", r1.getList("Rifts", 10).size() + " rift(s)"); else fail("save: rifts", "the rifts aren't the same after saving and loading");
        }, Rifts.class, GrimoireMastery.class, Bounties.class, Quests.class);
    }

    static CompoundTag roundTrip(CompoundTag t) {
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            NbtIo.write(t, new DataOutputStream(bo));
            return NbtIo.read(new DataInputStream(new ByteArrayInputStream(bo.toByteArray())));
        } catch (Exception e) { throw new RuntimeException(e); }
    }


    // ================================================================== ASHFALL
    public static final Class<?>[] STORY_ROOTS = {Story.class, StoryArc1.class, StoryStage.class, Brand.class, SallowAI.class, com.ironspellgrimoire.entity.StoryNpc.class,
            com.ironspellgrimoire.entity.Penitent.class, com.ironspellgrimoire.entity.FatherSallow.class};

    /** Out of the story's places and back at the test spot, in the overworld. */
    public static void storyHome() {
        StoryStage.leaveIfInside(p);
        ServerLevel ow = p.server.overworld();
        if (p.level() != ow) p.teleportTo(ow, home.x, home.y, home.z, 0f, 0f);
        Story.Party pt = Story.partyOf(p);
        if (pt != null) StoryArc1.dissolve(p.server, pt);
        Story.testClear(p.server);
        Brand.testReset(p);
    }

}
