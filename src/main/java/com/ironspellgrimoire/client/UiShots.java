package com.ironspellgrimoire.client;

import com.ironspellgrimoire.network.FxPacket;
import com.ironspellgrimoire.server.world.Boards;
import com.ironspellgrimoire.server.test.UiShotsServer;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The automatic screenshot run - a tool, off unless the game is started with {@code -Disg.uishots=true} (the "UI
 * screenshots" workflow does that, in a window-less game on the build server). It makes a flat creative world, sets the
 * test player up (server/UiShotsServer: a grimoire, stars, a past hunt or two), then opens every one of the mod's menus
 * and pages and sets up the HUD trackers, one after another. Each is photographed at GUI scales 2 and 4 and run through
 * the layout checker (client/LayoutCheck) at every scale; the pictures go to screenshots/isg_*.png and the problems to
 * isg_uishots_report.txt. Then the game quits.
 */
@Mod.EventBusSubscriber(modid = "iron_spell_grimoire", value = Dist.CLIENT)
public final class UiShots {
    private UiShots() {}

    static final boolean TESTS = Boolean.getBoolean("isg.gametests");
    static final boolean ON = Boolean.getBoolean("isg.uishots") || TESTS;
    private static final int[] SHOT_SCALES = {2, 4};

    /** A Dungeon Rift's crack in space, set right in front of you (client/RiftCrackClient). */
    private static void riftCrack(double dist) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        var look = mc.player.getLookAngle().multiply(1, 0, 1).normalize();
        FxPacket k = new FxPacket();
        k.shape = 105; k.c = mc.player.position().add(look.scale(dist)); k.r = 4.6f; k.life = 400; k.a1 = 4242;
        RiftCrackClient.clear();
        RiftCrackClient.spawn(k);
    }

    private record Step(String name, Runnable action, int delay, boolean hud) {}

    /** First-person calibration: turn the held item's first-person transform on the live model (NaN puts it back). */
    private static org.joml.Vector3f fpWas;
    private static net.minecraft.client.renderer.block.model.ItemTransform fpT;
    private static void fpTurn(float x, float y, float z) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        var stack = mc.player.getMainHandItem();
        var model = mc.getItemRenderer().getModel(stack, mc.level, mc.player, 0);
        var used = model.applyTransform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, new com.mojang.blaze3d.vertex.PoseStack(), false);
        var t = used.getTransforms().firstPersonRightHand;
        if (Float.isNaN(x)) { if (fpT != null && fpWas != null) fpT.rotation.set(fpWas); fpT = null; fpWas = null; return; }
        if (fpT != t) { if (fpT != null && fpWas != null) fpT.rotation.set(fpWas); fpT = t; fpWas = new org.joml.Vector3f(t.rotation); }
        t.rotation.set(x, y, z);
    }
    private static final List<Step> steps = new ArrayList<>();
    private static final List<String> report = new ArrayList<>();
    private static int phase, wait, index, shot = -1, waitShot, ticks;
    private static boolean shotDue;

    // ------------------------------------------------------------------ the run
    private static void onServer(Consumer<ServerPlayer> c) {
        Minecraft mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) return;
        var uuid = mc.player.getUUID();
        server.execute(() -> { ServerPlayer p = server.getPlayerList().getPlayer(uuid); if (p != null) c.accept(p); });
    }

    private static void book(String part) {
        Minecraft mc = Minecraft.getInstance();
        var stack = net.minecraft.world.item.ItemStack.EMPTY;
        for (var s : mc.player.getInventory().items) if (com.ironspellgrimoire.server.progression.GrimoireMastery.bookOf(s) != null) { stack = s; break; }
        if (stack.isEmpty()) { report.add("book | no grimoire in the test player's inventory"); return; }
        GrimoireBookScreen b = new GrimoireBookScreen(stack);
        mc.setScreen(b);
        b.showPart(part);
    }

    /** A scene for the screenshots: Corvin's first words, or Sallow yielding (the vote). */
    private static net.minecraft.nbt.CompoundTag storyTalk(boolean vote) {
        var t = new net.minecraft.nbt.CompoundTag();
        t.putString("id", vote ? "sallow_yield" : "corvin_meet");
        var ls = new net.minecraft.nbt.ListTag();
        String[][] lines = vote ? new String[][]{{"sallow", "Enough - enough! Mercy. You understand mercy, don't you? I gave it to so many."}, {"corvin", "He's a butcher. But he isn't lying about knowing things. Your call."}}
                : new String[][]{{"corvin", "Corvin Hale. Once a knight. Now a man who follows falling stars - and gets there too late."}, {"narrator", "..."}};
        for (String[] l : lines) { var x = new net.minecraft.nbt.CompoundTag(); x.putString("s", l[0]); x.putString("t", l[1]); ls.add(x); }
        t.put("lines", ls);
        var cs = new net.minecraft.nbt.ListTag();
        if (vote) { cs.add(net.minecraft.nbt.StringTag.valueOf("Spare him")); cs.add(net.minecraft.nbt.StringTag.valueOf("End him")); }
        t.put("choices", cs);
        t.putInt("of", vote ? 3 : 1);
        return t;
    }

    /** The Journal's state for the screenshots: chapter 3 under way, a party of three, two pages found. */
    private static net.minecraft.nbt.CompoundTag storyState() {
        var t = new net.minecraft.nbt.CompoundTag();
        t.putBoolean("has", true); t.putBoolean("leader", true); t.putInt("arc", 1); t.putInt("ch", 2); t.putInt("brand", 1);
        t.putString("arcTitle", "ARC I - EMBERS"); t.putString("chTitle", "Chapter 3 - What Burns in You");
        t.putString("chText", "Sallow's people walk the roads, hunting anyone with the mark. Corvin says faith that ugly always writes itself down - take what they carry and read it.");
        var goals = new net.minecraft.nbt.ListTag();
        Object[][] gs = {{"Take Ashen Pages from Sallow's patrols", 3, 3}, {"Use the Brand in a fight (X)", 1, 3}};
        for (Object[] g : gs) { var x = new net.minecraft.nbt.CompoundTag(); x.putString("t", (String) g[0]); x.putInt("h", (Integer) g[1]); x.putInt("n", (Integer) g[2]); goals.add(x); }
        t.put("goals", goals);
        var ms = new net.minecraft.nbt.ListTag();
        String[] names = {"Dev", "Rook", "Ashwin"};
        for (int i = 0; i < 3; i++) { var x = new net.minecraft.nbt.CompoundTag(); x.putString("n", names[i]); x.putBoolean("on", i < 2); x.putBoolean("lead", i == 0); ms.add(x); }
        t.put("members", ms);
        var log = new net.minecraft.nbt.ListTag();
        for (String l : new String[]{"ARC I - EMBERS began.", "Sallow's Penitents took Ilsa.", "Corvin Hale came out of the smoke.", "Chapter 2: The Knight in the Ash.", "Chapter 3: What Burns in You.", "Found: The Litany of the Freed, I.", "Found: A Letter, Unsigned.", "The Brand woke: Brand I, Ember Surge."})
            log.add(net.minecraft.nbt.StringTag.valueOf(l));
        t.put("log", log);
        var ps = new net.minecraft.nbt.ListTag();
        String[][] pages = {{"0", "The Litany of the Freed, I", "The star is a wound in the sky, and the wound bleeds into the faithless. Those it marks are not chosen. They are infected.\n\nWe do not hate the marked. We pity them. We cut because we love."},
                {"2", "A Letter, Unsigned", "Father - we found two at Emberfall. The girl is in the lower cells. The other ran with the one-armed knight.\n\nThe girl's brand is larger than any you have taken. She will not stop praying to it. Send word what to do.\n\n- your Hand"}};
        for (String[] p : pages) { var x = new net.minecraft.nbt.CompoundTag(); x.putInt("i", Integer.parseInt(p[0])); x.putString("t", p[1]); x.putString("b", p[2]); ps.add(x); }
        t.put("pages", ps);
        var tg = new net.minecraft.nbt.CompoundTag();
        tg.putString("dim", "minecraft:overworld");
        var pl = Minecraft.getInstance().player;
        tg.putDouble("x", pl == null ? 300 : pl.getX() + 310); tg.putDouble("y", -1); tg.putDouble("z", pl == null ? -200 : pl.getZ() - 180);
        t.put("target", tg);
        return t;
    }

    private static FxPacket fx(int shape) { FxPacket p = new FxPacket(); p.shape = (byte) shape; return p; }

    private static void plan() {
        Minecraft mc = Minecraft.getInstance();
        steps.add(new Step("setup", () -> onServer(UiShotsServer::prepare), 40, false));
        steps.add(new Step("hud_empty", () -> { mc.setScreen(null); FirstStepsHud.set(0, 0, 0); }, 20, true));
        steps.add(new Step("first_steps", () -> FirstStepsHud.force(1 | 8, 300, -120), 10, true));
        steps.add(new Step("first_steps_codex", () -> FirstStepsHud.force(1 | 2 | 8, -40, 500), 10, true));
        steps.add(new Step("first_steps_done", () -> { FirstStepsHud.force(1 | 2 | 4 | 8, 0, 0); }, 10, true));
        steps.add(new Step("first_steps_off", () -> FirstStepsHud.set(0, 0, 0), 4, true));
        for (String part : new String[]{"spells:0", "spells:1", "spells:3", "path", "upgrades", "memories:0", "memories:1"})
            steps.add(new Step("book_" + part.replace(':', '_'), () -> book(part), 15, false));
        steps.add(new Step("board_bounty", () -> onServer(p -> UiShotsServer.board(p, Boards.BOUNTY)), 20, false));
        steps.add(new Step("board_bounty_record", () -> { if (mc.screen instanceof BoardScreen b) b.showRecord(true); }, 5, false));
        steps.add(new Step("board_quest", () -> onServer(p -> UiShotsServer.board(p, Boards.QUEST)), 20, false));
        steps.add(new Step("board_quest_record", () -> { if (mc.screen instanceof BoardScreen b) b.showRecord(true); }, 5, false));
        steps.add(new Step("star_forge", () -> onServer(UiShotsServer::forge), 20, false));
        steps.add(new Step("altar", () -> onServer(UiShotsServer::altar), 20, false));
        steps.add(new Step("waypoints", () -> onServer(UiShotsServer::waypoints), 20, false));
        steps.add(new Step("codex", () -> mc.setScreen(new CodexScreen(0)), 10, false));
        steps.add(new Step("codex_book", () -> mc.setScreen(new CodexScreen(CodexScreen.chapters() + 1)), 10, false));
        steps.add(new Step("codex_yours", () -> mc.setScreen(new CodexScreen(CodexScreen.chapter("Your Grimoire"))), 10, false));
        steps.add(new Step("codex_rules", () -> mc.setScreen(new CodexScreen(CodexScreen.chapters() - 1)), 10, false));
        steps.add(new Step("lad_board", () -> { onServer(p -> UiShotsServer.ladder(p, "setup")); onServer(p -> UiShotsServer.ladder(p, "board")); }, 24, false));
        steps.add(new Step("lad_codex", () -> mc.setScreen(new CodexScreen(CodexScreen.chapter("Bosses"))), 12, false));
        steps.add(new Step("lad_codex_log", () -> { if (mc.screen instanceof CodexScreen c) c.scrollPage(400); }, 6, false));
        steps.add(new Step("lad_clear", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.ladder(p, "clear")); }, 4, true));
        steps.add(new Step("folk_a", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.folk(p, "a")); }, 16, true));
        steps.add(new Step("folk_b", () -> onServer(p -> UiShotsServer.folk(p, "b")), 16, true));
        steps.add(new Step("folk_c", () -> onServer(p -> UiShotsServer.folk(p, "c")), 16, true));
        steps.add(new Step("folk_d", () -> onServer(p -> UiShotsServer.folk(p, "d")), 16, true));
        steps.add(new Step("twins", () -> onServer(p -> UiShotsServer.twins(p)), 30, true));
        steps.add(new Step("star", () -> onServer(p -> UiShotsServer.star(p)), 50, true));
        steps.add(new Step("sovereign_ashen", () -> onServer(p -> UiShotsServer.ashen(p)), 40, true));
        steps.add(new Step("folk_clear", () -> onServer(p -> UiShotsServer.folk(p, "clear")), 2, true));
        // ASHFALL: the cast, a scene, a vote, the Journal, the tracker, Emberfall, the chapel
        steps.add(new Step("story_cast", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> { UiShotsServer.story(p, "clear"); UiShotsServer.story(p, "cast"); }); }, 20, true));
        steps.add(new Step("story_dialogue", () -> mc.setScreen(new DialogueScreen(storyTalk(false))), 12, true));
        steps.add(new Step("story_vote", () -> { DialogueScreen d = new DialogueScreen(storyTalk(true)); mc.setScreen(d); d.showLine(99); }, 12, true));
        steps.add(new Step("story_journal", () -> { StoryClient.sync(storyState()); mc.setScreen(new JournalScreen(-1)); }, 10, false));
        steps.add(new Step("story_journal_party", () -> { if (mc.screen instanceof JournalScreen j) j.showTab(1); }, 5, false));
        steps.add(new Step("story_journal_page", () -> mc.setScreen(new JournalScreen(2)), 5, false));
        steps.add(new Step("story_tracker", () -> { mc.setScreen(null); mc.getToasts().clear(); }, 10, true));
        steps.add(new Step("story_ember", () -> onServer(p -> UiShotsServer.story(p, "ember")), 60, true));
        steps.add(new Step("story_ember_view", () -> mc.setScreen(null), 30, true));
        steps.add(new Step("story_chapel", () -> onServer(p -> UiShotsServer.story(p, "chapel")), 60, true));
        steps.add(new Step("story_chapel_view", () -> mc.setScreen(null), 30, true));
        steps.add(new Step("story2_cast", () -> { mc.setScreen(null); onServer(p -> { UiShotsServer.story(p, "clear"); UiShotsServer.story(p, "cast2"); }); }, 20, true));
        steps.add(new Step("story2_arena", () -> onServer(p -> UiShotsServer.story(p, "arena")), 60, true));
        steps.add(new Step("story2_arena_view", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.story(p, "arena_look")); }, 40, true));
        steps.add(new Step("story2_catacomb", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.story(p, "catacomb")); }, 40, true));
        steps.add(new Step("story2_vault", () -> onServer(p -> UiShotsServer.story(p, "vault")), 60, true));
        steps.add(new Step("story2_vault_view", () -> mc.setScreen(null), 30, true));
        steps.add(new Step("gw_parasite", () -> { mc.setScreen(null); mc.options.hideGui = false; onServer(p -> UiShotsServer.wear(p, "p")); GrimoireWheel.forceOpen = true; }, 16, true));
        steps.add(new Step("gw_hunger", () -> { mc.setScreen(null); mc.options.hideGui = false; onServer(p -> UiShotsServer.wear(p, "H")); GrimoireWheel.forceOpen = true; }, 16, true));
        steps.add(new Step("gw_architect", () -> { mc.setScreen(null); mc.options.hideGui = false; onServer(p -> UiShotsServer.wear(p, "A")); GrimoireWheel.forceOpen = true; }, 16, true));
        steps.add(new Step("gw_meridian", () -> { mc.setScreen(null); mc.options.hideGui = false; onServer(p -> UiShotsServer.wear(p, "M")); GrimoireWheel.forceOpen = true; }, 16, true));
        steps.add(new Step("gw_bound", () -> { mc.setScreen(null); mc.options.hideGui = false; onServer(p -> UiShotsServer.wear(p, "B")); GrimoireWheel.forceOpen = true; }, 16, true));
        steps.add(new Step("gw_vector", () -> { mc.setScreen(null); mc.options.hideGui = false; onServer(p -> UiShotsServer.wear(p, "X")); GrimoireWheel.forceOpen = true; }, 16, true));
        steps.add(new Step("gw_fuse", () -> { mc.setScreen(null); mc.options.hideGui = false; onServer(p -> UiShotsServer.wear(p, "Q")); GrimoireWheel.forceOpen = true; }, 16, true));
        steps.add(new Step("gw_foreseen", () -> { mc.setScreen(null); mc.options.hideGui = false; onServer(p -> UiShotsServer.wear(p, "F")); GrimoireWheel.forceOpen = true; }, 16, true));
        steps.add(new Step("gw_omen", () -> { mc.setScreen(null); mc.options.hideGui = false; onServer(p -> UiShotsServer.wear(p, "O")); GrimoireWheel.forceOpen = true; }, 16, true));
        steps.add(new Step("gw_twins", () -> { mc.setScreen(null); mc.options.hideGui = false; onServer(p -> UiShotsServer.wear(p, "T")); GrimoireWheel.forceOpen = true; }, 16, true));
        steps.add(new Step("stl_wheel", () -> { mc.setScreen(null); mc.options.hideGui = false; onServer(p -> UiShotsServer.stellar(p, "wheel")); GrimoireWheel.forceOpen = true; }, 20, true));
        steps.add(new Step("stl_book", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); onServer(p -> UiShotsServer.stellar(p, "book")); }, 20, true));
        steps.add(new Step("stl_double", () -> onServer(p -> UiShotsServer.stellar(p, "double")), 40, true));
        steps.add(new Step("stl_stars", () -> onServer(p -> UiShotsServer.stellar(p, "stars")), 50, true));
        steps.add(new Step("stl_link", () -> onServer(p -> UiShotsServer.stellar(p, "link")), 12, true));
        steps.add(new Step("stl_lance", () -> onServer(p -> UiShotsServer.stellar(p, "lance")), 4, true));
        steps.add(new Step("stl_collapse", () -> onServer(p -> UiShotsServer.stellar(p, "collapse")), 15, true));
        steps.add(new Step("stl_dive", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.stellar(p, "dive")); }, 50, true));
        steps.add(new Step("stl_done", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.stellar(p, "done")); }, 6, true));
        steps.add(new Step("sky_zephyr_fp", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.skyBlade(p, "zephyr")); }, 20, true));
        steps.add(new Step("sky_zephyr_tp", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT), 12, true));
        steps.add(new Step("sky_meridian_fp", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.skyBlade(p, "meridian")); }, 20, true));
        steps.add(new Step("sky_meridian_tp", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT), 12, true));
        steps.add(new Step("sky_twin_fp", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.skyBlade(p, "twin")); }, 20, true));
        steps.add(new Step("sky_twin_tp", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT), 12, true));
        steps.add(new Step("rfx_open", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.riftFix(p, "open")); }, 60, true));
        steps.add(new Step("rfx_bridge", () -> onServer(p -> UiShotsServer.riftFix(p, "bridge")), 120, true));
        steps.add(new Step("rfx_lanterns", () -> onServer(p -> UiShotsServer.riftFix(p, "lanterns")), 30, true));
        steps.add(new Step("rfx_marker", () -> onServer(p -> UiShotsServer.riftFix(p, "marker")), 40, true));
        steps.add(new Step("rfx_exit", () -> onServer(p -> UiShotsServer.riftFix(p, "exit")), 34, true));
        steps.add(new Step("rfx_exit_tp", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK), 3, true));
        steps.add(new Step("rfx_laser", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.riftFix(p, "laser")); }, 30, true));
        steps.add(new Step("rfx_boss0", () -> onServer(p -> UiShotsServer.riftFix(p, "boss0")), 50, true));
        steps.add(new Step("rfx_boss1", () -> onServer(p -> UiShotsServer.riftFix(p, "boss1")), 40, true));
        steps.add(new Step("rfx_boss2", () -> onServer(p -> UiShotsServer.riftFix(p, "boss2")), 40, true));
        steps.add(new Step("rpt_room2", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.riftFix(p, "room2")); }, 60, true));
        steps.add(new Step("rpt_crack", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.riftFix(p, "crack")); }, 60, true));
        steps.add(new Step("rpt_done", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.riftFix(p, "partydone")); }, 4, false));
        steps.add(new Step("rfx_done", () -> onServer(p -> UiShotsServer.riftFix(p, "done")), 10, true));
        steps.add(new Step("gale_form", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.gale(p, "form")); }, 40, true));
        steps.add(new Step("gale_sky", () -> onServer(p -> UiShotsServer.gale(p, "sky")), 40, true));
        steps.add(new Step("gale_arc", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.gale(p, "arc")); }, 40, true));
        steps.add(new Step("gale_done", () -> onServer(p -> UiShotsServer.gale(p, "done")), 4, true));
        steps.add(new Step("star_form", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.starForm(p, "form")); }, 30, true));
        steps.add(new Step("star_polar", () -> onServer(p -> UiShotsServer.starForm(p, "polar")), 32, true));
        steps.add(new Step("star_meridian", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.starForm(p, "meridian")); }, 9, true));
        steps.add(new Step("star_done", () -> onServer(p -> UiShotsServer.starForm(p, "done")), 4, true));
        steps.add(new Step("twin_form", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.twinSky(p, "form")); }, 30, true));
        steps.add(new Step("twin_gale", () -> onServer(p -> UiShotsServer.twinSky(p, "gale")), 20, true));
        steps.add(new Step("twin_blade", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.twinSky(p, "blade")); }, 34, true));
        steps.add(new Step("twin_done", () -> onServer(p -> UiShotsServer.twinSky(p, "done")), 4, true));
        steps.add(new Step("sky_done", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.skyBlade(p, "none")); }, 4, true));
        steps.add(new Step("gw_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); }, 4, true));
        steps.add(new Step("rift_crack", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); riftCrack(6); }, 40, true));
        steps.add(new Step("rift_crack_near", () -> riftCrack(3.2), 20, true));
        steps.add(new Step("hands_ours", () -> { mc.setScreen(null); RiftCrackClient.clear(); onServer(p -> UiShotsServer.hands(p, "ours")); }, 30, true));
        steps.add(new Step("hands_irons", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.hands(p, "irons")); }, 30, true));
        steps.add(new Step("hands_clear", () -> onServer(p -> UiShotsServer.hands(p, "clear")), 5, true));
        steps.add(new Step("rift_room", () -> { mc.setScreen(null); mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.rift(p, "enter")); }, 60, true));
        steps.add(new Step("rift_balcony", () -> onServer(p -> UiShotsServer.rift(p, "balcony")), 60, true));
        steps.add(new Step("rift_bridge", () -> onServer(p -> UiShotsServer.rift(p, "bridge")), 60, true));
        steps.add(new Step("rift_next", () -> onServer(p -> UiShotsServer.rift(p, "next")), 80, true));
        steps.add(new Step("rift_lords", () -> onServer(p -> UiShotsServer.rift(p, "lords")), 40, true));
        steps.add(new Step("rift_done", () -> onServer(p -> UiShotsServer.rift(p, "done")), 20, true));
        steps.add(new Step("story3_cast", () -> { mc.setScreen(null); onServer(p -> { UiShotsServer.story(p, "clear"); UiShotsServer.story(p, "cast3"); }); }, 20, true));
        steps.add(new Step("story3_mother", () -> onServer(p -> { UiShotsServer.story(p, "clear"); UiShotsServer.story(p, "mother"); }), 20, true));
        steps.add(new Step("story3_ashwick", () -> onServer(p -> UiShotsServer.story(p, "ashwick")), 60, true));
        steps.add(new Step("story3_ashwick_view", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.story(p, "ashwick_look")); }, 40, true));
        steps.add(new Step("story3_tunnels", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.story(p, "tunnels")); }, 50, true));
        steps.add(new Step("story3_deep", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.story(p, "deep")); }, 60, true));
        steps.add(new Step("story4_lantern", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.story(p, "fallen")); }, 60, true));
        steps.add(new Step("story4_lantern_view", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.story(p, "lantern_look")); }, 120, true));
        steps.add(new Step("story4_crater", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.story(p, "crater")); }, 160, true));
        steps.add(new Step("story4_choir", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.story(p, "choir")); }, 50, true));
        steps.add(new Step("story4_hill_view", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.story(p, "hill")); }, 160, true));
        steps.add(new Step("story4_ilsa", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.story(p, "ilsa")); }, 40, true));
        steps.add(new Step("story4_starborn", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.story(p, "starborn")); }, 40, true));
        steps.add(new Step("story4_starborn_back", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK), 6, true));
        steps.add(new Step("story4_starborn_turn", () -> onServer(p -> p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), 180, 10)), 6, true));
        steps.add(new Step("story4_falling_light", () -> onServer(p -> UiShotsServer.story(p, "move_fall")), 34, true));
        steps.add(new Step("story4_constellation", () -> onServer(p -> UiShotsServer.story(p, "move_const")), 14, true));
        steps.add(new Step("story4_supernova", () -> onServer(p -> UiShotsServer.story(p, "move_nova")), 32, true));
        steps.add(new Step("story4_brand_done0", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.story(p, "brand_done")); }, 4, false));
        steps.add(new Step("story4_hill_top", () -> onServer(p -> UiShotsServer.story(p, "hill_top")), 60, true));
        for (int k : new int[]{2, 3, 4, 5, 6, 7, 8, 9, 10}) {
            final int kk = k;
            String nm = new String[]{"", "", "asta", "yami", "yuno", "luck", "leona", "zenon", "crowned", "heaven", "suns"}[k];
            steps.add(new Step((k < 8 ? "res_" : "kin_") + nm, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.story(p, "look" + kk)); }, 24, true));
        }
        steps.add(new Step("res_done", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.story(p, "brand_done")); }, 4, false));
        steps.add(new Step("story5_ridge", () -> onServer(p -> UiShotsServer.story(p, "ridge")), 160, true));
        steps.add(new Step("story5_reachers", () -> onServer(p -> UiShotsServer.story(p, "reachers")), 40, true));
        steps.add(new Step("story6_heart", () -> onServer(p -> UiShotsServer.story(p, "heart")), 200, true));
        steps.add(new Step("story6_maw", () -> onServer(p -> UiShotsServer.story(p, "maw_close")), 30, true));
        steps.add(new Step("story6_hunger", () -> onServer(p -> UiShotsServer.story(p, "hunger")), 60, true));
        steps.add(new Step("story6_done", () -> onServer(p -> UiShotsServer.story(p, "heart_done")), 4, false));
        steps.add(new Step("story4_brand_done", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.story(p, "brand_done")); }, 4, false));
        steps.add(new Step("story_clear", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.story(p, "clear")); }, 30, true));
        steps.add(new Step("el_mobs", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.elites(p, "mobs")); }, 16, true));
        steps.add(new Step("el_codex", () -> mc.setScreen(new CodexScreen(CodexScreen.chapter("Elite Mobs"))), 10, false));
        steps.add(new Step("el_clear", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.elites(p, "clear")); }, 2, true));
        // the HUD with everything on it: a hunt, a quest, the world boss, the rift map, a raid's wave banner
        steps.add(new Step("take_hunt_and_quest", () -> { mc.setScreen(null); onServer(p -> { UiShotsServer.take(p, Boards.BOUNTY); UiShotsServer.take(p, Boards.QUEST); }); }, 30, false));
        steps.add(new Step("board_hunting", () -> onServer(p -> UiShotsServer.board(p, Boards.BOUNTY)), 20, false));
        steps.add(new Step("hud_full", () -> {
            mc.setScreen(null);
            TrackerMode.set(0);
            FxPacket w = fx(78); w.life = 1; w.sweep = 0; w.r = 6000; w.c = mc.player.position().add(900, 0, -400); WorldBossHud.set(w);
            FxPacket m = fx(79); m.life = 400; m.id = 7; m.sweep = 3;   // a seven-room rift, standing in the third
            int[][] rooms = {{0, 0, 0, 1, 1}, {1, 0, 1, 1, 1}, {2, 0, 2, 0, 1 | 4}, {2, 1, 1, 0, 4 | 8}, {2, 2, 3, 0, 1}, {3, 2, 4, 0, 0}, {1, 1, 5, 0, 0}};
            double[] v = new double[18];
            for (int i = 0; i < rooms.length; i++) { int[] r = rooms[i]; v[i] = ((r[0] + 16) & 31) | ((r[1] + 16) & 31) << 5 | r[2] << 10 | r[3] << 13 | r[4] << 15; }
            m.c = new Vec3(v[0], v[1], v[2]); m.d = new Vec3(v[3], v[4], v[5]); m.u = new Vec3(v[6], 0, 0);
            RiftMap.set(m);
            FxPacket rb = fx(76); rb.sweep = 2; rb.h = 2; rb.life = 400; RaidBanner.start(rb);
            FirstStepsHud.force(1 | 2 | 8, 300, -120);
        }, 20, true));
        steps.add(new Step("hud_compact", () -> TrackerMode.set(1), 10, true));
        // the Blood Grimoire: Scarlet Moon seen from the front and behind (third person), then two spells
        steps.add(new Step("blood_gauge", () -> {
            TrackerMode.set(2); mc.options.hideGui = false; mc.setScreen(null); FirstStepsHud.set(0, 0, 0);
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            onServer(p -> UiShotsServer.bloodSpell(p, "gauge"));
        }, 30, true));
        steps.add(new Step("blood_overflow", () -> onServer(p -> UiShotsServer.bloodSpell(p, "overflow")), 16, true));
        steps.add(new Step("blood_master", () -> onServer(p -> UiShotsServer.bloodSpell(p, "master")), 6, true));
        steps.add(new Step("blood_book", () -> {
            var bk = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(mc.player);
            GrimoireBookScreen b = new GrimoireBookScreen(bk);
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 12, false));
        steps.add(new Step("blood_book_ice", () -> { if (mc.screen instanceof GrimoireBookScreen b) b.iceView(true); }, 12, false));
        steps.add(new Step("blood_book_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("blood_edge", () -> {
            mc.options.hideGui = true;
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            mc.player.setXRot(22);
            onServer(p -> { p.setXRot(22); UiShotsServer.bloodSpell(p, "crimson_edge"); });
        }, 4, true));
        steps.add(new Step("blood_thorns", () -> onServer(p -> UiShotsServer.bloodSpell(p, "thorned_veins")), 9, true));
        steps.add(new Step("blood_tide", () -> onServer(p -> UiShotsServer.bloodSpell(p, "red_tide")), 7, true));
        steps.add(new Step("blood_pools", () -> {}, 30, true));
        steps.add(new Step("blood_drain", () -> onServer(p -> UiShotsServer.bloodSpell(p, "exsanguinate")), 9, true));
        steps.add(new Step("blood_drain_hit", () -> {}, 13, true));
        steps.add(new Step("blood_pact", () -> onServer(p -> UiShotsServer.bloodSpell(p, "blood_pact")), 8, true));
        steps.add(new Step("blood_wheel", () -> { mc.options.hideGui = false; GrimoireWheel.forceOpen = true; }, 12, true));
        steps.add(new Step("blood_wheel_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); mc.options.hideGui = true; }, 4, true));
        steps.add(new Step("blood_awaken", () -> {
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            mc.player.setXRot(10);
            onServer(p -> { p.setXRot(10); UiShotsServer.scarletMoon(p); });
        }, 22, true));
        steps.add(new Step("blood_burst", () -> {}, 14, true));
        steps.add(new Step("blood_moon_front", () -> {}, 30, true));
        steps.add(new Step("blood_moon_back", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK), 12, true));
        // under the Moon every spell is ice
        steps.add(new Step("ice_step", () -> { mc.player.setXRot(22); onServer(p -> { p.setXRot(22); UiShotsServer.bloodSpell(p, "crimson_edge"); }); }, 6, true));
        steps.add(new Step("ice_serpent", () -> onServer(p -> UiShotsServer.bloodSpell(p, "thorned_veins")), 16, true));
        steps.add(new Step("ice_nova", () -> onServer(p -> UiShotsServer.bloodSpell(p, "red_tide")), 22, true));
        steps.add(new Step("ice_wall", () -> onServer(p -> UiShotsServer.bloodSpell(p, "crimson_bulwark")), 14, true));
        steps.add(new Step("ice_sentries", () -> onServer(p -> UiShotsServer.bloodSpell(p, "sanguine_volley")), 24, true));
        steps.add(new Step("ice_veil", () -> onServer(p -> UiShotsServer.bloodSpell(p, "blood_pact")), 12, true));
        steps.add(new Step("ice_prison", () -> onServer(p -> UiShotsServer.bloodSpell(p, "prison")), 16, true));
        steps.add(new Step("ice_icicles", () -> onServer(p -> UiShotsServer.bloodSpell(p, "hemorrhage")), 18, true));
        steps.add(new Step("ice_zero", () -> onServer(p -> UiShotsServer.bloodSpell(p, "exsanguinate")), 10, true));   // the snowflake etching out, the air freezing
        steps.add(new Step("ice_zero_freeze", () -> {}, 6, true));                                                        // the dome and the crown of spears
        steps.add(new Step("ice_shatter", () -> {}, 20, true));
        steps.add(new Step("ice_moonfall", () -> onServer(p -> UiShotsServer.bloodSpell(p, "moonfall")), 11, true));     // the moon hanging, cracking
        steps.add(new Step("ice_moon_fall", () -> {}, 9, true));                                                          // falling
        steps.add(new Step("ice_impact", () -> {}, 9, true));
        steps.add(new Step("ice_throne", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.bloodSpell(p, "throne")); }, 24, true));
        steps.add(new Step("ice_throne_back", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK), 6, true));
        steps.add(new Step("ice_hud", () -> { mc.options.hideGui = false; }, 20, true));
        steps.add(new Step("ice_wheel", () -> GrimoireWheel.forceOpen = true, 12, true));
        steps.add(new Step("ice_wheel_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); }, 4, true));
        steps.add(new Step("ice_book", () -> {
            var bk = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(mc.player);
            GrimoireBookScreen b = new GrimoireBookScreen(bk == null ? new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.BLOOD_GRIMOIRE.get()) : bk);
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("ice_book_done", () -> mc.setScreen(null), 4, true));
        // the Gravity Grimoire
        steps.add(new Step("grav_bullet", () -> {
            BloodFxClient.clear(); IceFxClient.clear();   // the Scarlet Moon from the shots before
            mc.options.hideGui = true;
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            mc.player.setXRot(14);
            onServer(p -> { p.setXRot(14); UiShotsServer.element(p, "g:target"); UiShotsServer.element(p, "g:gravity_bullet"); });
        }, 7, true));
        steps.add(new Step("grav_well", () -> onServer(p -> UiShotsServer.element(p, "g:gravity_well")), 22, true));
        steps.add(new Step("grav_field", () -> onServer(p -> UiShotsServer.element(p, "g:crushing_field")), 26, true));
        steps.add(new Step("grav_lift", () -> onServer(p -> UiShotsServer.element(p, "g:gravity_lift")), 12, true));
        steps.add(new Step("grav_repulse", () -> onServer(p -> UiShotsServer.element(p, "g:repulse")), 4, true));
        steps.add(new Step("grav_orbit", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "g:orbiting_mass")); }, 14, true));
        steps.add(new Step("grav_domain", () -> onServer(p -> UiShotsServer.element(p, "g:mass_domain")), 22, true));
        steps.add(new Step("grav_star", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "g:starfall_collapse")); }, 24, true));
        steps.add(new Step("grav_implode", () -> {}, 9, true));
        steps.add(new Step("grav_wheel", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "g:end")); GrimoireWheel.forceOpen = true; }, 14, true));
        steps.add(new Step("grav_wheel_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); }, 4, true));
        steps.add(new Step("grav_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.GRAVITY_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("grav_book_done", () -> mc.setScreen(null), 4, true));
        // the Sound Grimoire
        steps.add(new Step("snd_pulse", () -> { mc.options.hideGui = true; onServer(p -> UiShotsServer.element(p, "s:sonic_pulse")); }, 7, true));
        steps.add(new Step("snd_strike", () -> onServer(p -> UiShotsServer.element(p, "s:tuning_strike")), 6, true));
        steps.add(new Step("snd_lance", () -> onServer(p -> UiShotsServer.element(p, "s:sonic_lance")), 5, true));
        steps.add(new Step("snd_silence", () -> onServer(p -> UiShotsServer.element(p, "s:silence_field")), 16, true));
        steps.add(new Step("snd_chamber", () -> onServer(p -> UiShotsServer.element(p, "s:echo_chamber")), 24, true));
        steps.add(new Step("snd_clap", () -> onServer(p -> UiShotsServer.element(p, "s:thunderclap")), 4, true));
        steps.add(new Step("snd_barrier", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "s:sound_barrier")); }, 14, true));
        steps.add(new Step("snd_crescendo", () -> onServer(p -> UiShotsServer.element(p, "s:crescendo")), 18, true));
        steps.add(new Step("snd_chord", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "s:final_chord")); }, 16, true));
        steps.add(new Step("snd_blast", () -> {}, 9, true));
        steps.add(new Step("snd_wheel", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "s:end")); GrimoireWheel.forceOpen = true; }, 14, true));
        steps.add(new Step("snd_wheel_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); }, 4, true));
        steps.add(new Step("snd_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.SOUND_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("snd_book_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("ink_target", () -> { mc.options.hideGui = true; onServer(p -> UiShotsServer.element(p, "i:target")); }, 3, true));
        steps.add(new Step("ink_stroke", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "i:brush_stroke")); }, 5, true));
        steps.add(new Step("ink_splash", () -> { onServer(p -> UiShotsServer.element(p, "i:ink_splash")); }, 14, true));
        steps.add(new Step("ink_serpent", () -> { onServer(p -> UiShotsServer.element(p, "i:ink_serpent")); }, 14, true));
        steps.add(new Step("ink_seal", () -> { onServer(p -> UiShotsServer.element(p, "i:seal_script")); }, 16, true));
        steps.add(new Step("ink_burst", () -> { }, 8, true));
        steps.add(new Step("ink_beasts", () -> { onServer(p -> UiShotsServer.element(p, "i:ink_beasts")); }, 12, true));
        steps.add(new Step("ink_wave", () -> { onServer(p -> UiShotsServer.element(p, "i:ink_wave")); }, 10, true));
        steps.add(new Step("ink_master", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "i:masterpiece")); }, 16, true));
        steps.add(new Step("ink_grand", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "i:grand_calligraphy")); }, 20, true));
        steps.add(new Step("ink_fall", () -> { }, 13, true));
        steps.add(new Step("ink_wheel", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "i:end")); GrimoireWheel.forceOpen = true; }, 14, true));
        steps.add(new Step("ink_wheel_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); mc.options.hideGui = true; }, 4, true));
        steps.add(new Step("ink_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.INK_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("ink_book_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("err_bolt", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "e:glitch_bolt")); }, 3, true));
        steps.add(new Step("err_threads", () -> { onServer(p -> UiShotsServer.element(p, "e:corrupted_threads")); }, 10, true));
        steps.add(new Step("err_lag", () -> { onServer(p -> UiShotsServer.element(p, "e:lag_spike")); }, 12, true));
        steps.add(new Step("err_zone", () -> { onServer(p -> UiShotsServer.element(p, "e:crash_zone")); }, 14, true));
        steps.add(new Step("err_windows", () -> { onServer(p -> UiShotsServer.element(p, "e:error_windows")); }, 12, true));
        steps.add(new Step("err_cube", () -> { onServer(p -> UiShotsServer.element(p, "e:blue_screen")); }, 14, true));
        steps.add(new Step("err_fatal", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "e:fatal_error")); }, 14, true));
        steps.add(new Step("err_crash", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "e:system_crash")); }, 20, true));
        steps.add(new Step("err_crashed", () -> { }, 10, true));
        steps.add(new Step("err_wheel", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "e:end")); GrimoireWheel.forceOpen = true; }, 14, true));
        steps.add(new Step("err_wheel_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); mc.options.hideGui = true; }, 4, true));
        steps.add(new Step("err_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.ERROR_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("err_book_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("tre_volley", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "t:vault_volley")); }, 8, true));
        steps.add(new Step("tre_spear", () -> { onServer(p -> UiShotsServer.element(p, "t:gilded_spear")); }, 8, true));
        steps.add(new Step("tre_chains", () -> { onServer(p -> UiShotsServer.element(p, "t:vault_chains")); }, 10, true));
        steps.add(new Step("tre_wall", () -> { onServer(p -> UiShotsServer.element(p, "t:blade_wall")); }, 14, true));
        steps.add(new Step("tre_wall_fire", () -> { }, 49, true));   // the line lets go
        steps.add(new Step("tre_rain", () -> { onServer(p -> UiShotsServer.element(p, "t:blade_rain")); }, 16, true));
        steps.add(new Step("tre_barrage", () -> { onServer(p -> UiShotsServer.element(p, "t:treasure_barrage")); }, 14, true));
        steps.add(new Step("tre_kings", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "t:kings_vault")); }, 16, true));
        steps.add(new Step("tre_breaker", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> { UiShotsServer.element(p, "t:end"); UiShotsServer.element(p, "t:vault_breaker"); }); }, 22, true));   // the key winding up
        steps.add(new Step("tre_torn", () -> { mc.player.setYRot(mc.player.getYRot() + 65); mc.player.setXRot(10); }, 11, true));     // the storm, seen from the side
        steps.add(new Step("tre_cracks", () -> { }, 24, true));   // the cracks it leaves
        steps.add(new Step("tre_wheel", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "t:end")); GrimoireWheel.forceOpen = true; }, 14, true));
        steps.add(new Step("tre_wheel_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); mc.options.hideGui = true; }, 4, true));
        steps.add(new Step("tre_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.TREASURE_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("tre_book_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("chn_target", () -> { mc.options.hideGui = true; onServer(p -> { p.setXRot(0); UiShotsServer.element(p, "c:target"); }); }, 3, true));
        steps.add(new Step("chn_chain_lash", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "c:chain_lash")); }, 12, true));
        steps.add(new Step("chn_binding_chain", () -> { onServer(p -> UiShotsServer.element(p, "c:binding_chain")); }, 12, true));
        steps.add(new Step("chn_judgment_chain", () -> { onServer(p -> UiShotsServer.element(p, "c:judgment_chain")); }, 12, true));
        steps.add(new Step("chn_chain_net", () -> { onServer(p -> UiShotsServer.element(p, "c:chain_net")); }, 12, true));
        steps.add(new Step("chn_anchor_chain", () -> { onServer(p -> UiShotsServer.element(p, "c:anchor_chain")); }, 12, true));
        steps.add(new Step("chn_restriction", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "c:restriction")); }, 16, true));
        steps.add(new Step("chn_thousand_chains", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "c:thousand_chains")); }, 22, true));
        steps.add(new Step("chn_after", () -> { }, 10, true));
        steps.add(new Step("chn_wheel", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "c:end")); GrimoireWheel.forceOpen = true; }, 14, true));
        steps.add(new Step("chn_wheel_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); mc.options.hideGui = true; }, 4, true));
        steps.add(new Step("chn_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.CHAIN_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("chn_book_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("hun_target", () -> { mc.options.hideGui = true; onServer(p -> { p.setXRot(0); UiShotsServer.element(p, "h:target"); }); }, 3, true));
        steps.add(new Step("hun_saw_cleave", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "h:saw_cleave")); }, 12, true));
        steps.add(new Step("hun_silver_shot", () -> { onServer(p -> UiShotsServer.element(p, "h:silver_shot")); }, 12, true));
        steps.add(new Step("hun_rending_spin", () -> { onServer(p -> UiShotsServer.element(p, "h:rending_spin")); }, 12, true));
        steps.add(new Step("hun_blood_volley", () -> { onServer(p -> UiShotsServer.element(p, "h:blood_volley")); }, 12, true));
        steps.add(new Step("hun_blood_moon_hunt", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "h:blood_moon_hunt")); }, 16, true));
        steps.add(new Step("hun_nightmare_cleave", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "h:nightmare_cleave")); }, 22, true));
        steps.add(new Step("hun_after", () -> { }, 10, true));
        steps.add(new Step("hun_wheel", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "h:end")); GrimoireWheel.forceOpen = true; }, 14, true));
        steps.add(new Step("hun_wheel_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); mc.options.hideGui = true; }, 4, true));
        steps.add(new Step("hun_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.HUNTER_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("hun_book_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("voi_target", () -> { mc.options.hideGui = true; onServer(p -> { p.setXRot(0); UiShotsServer.element(p, "v:target"); }); }, 3, true));
        steps.add(new Step("voi_erase", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "v:erase")); }, 12, true));
        steps.add(new Step("voi_nullify", () -> { onServer(p -> UiShotsServer.element(p, "v:nullify")); }, 12, true));
        steps.add(new Step("voi_seam", () -> { onServer(p -> UiShotsServer.element(p, "v:seam")); }, 12, true));
        steps.add(new Step("voi_void_lance", () -> { onServer(p -> UiShotsServer.element(p, "v:void_lance")); }, 12, true));
        steps.add(new Step("voi_delete", () -> { onServer(p -> UiShotsServer.element(p, "v:delete")); }, 12, true));
        steps.add(new Step("voi_emptiness", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "v:emptiness")); }, 16, true));
        steps.add(new Step("voi_origin_zero", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "v:origin_zero")); }, 22, true));
        steps.add(new Step("voi_after", () -> { }, 10, true));
        steps.add(new Step("voi_wheel", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "v:end")); GrimoireWheel.forceOpen = true; }, 14, true));
        steps.add(new Step("voi_wheel_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); mc.options.hideGui = true; }, 4, true));
        steps.add(new Step("voi_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.VOID_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("voi_book_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("gam_target", () -> { mc.options.hideGui = true; onServer(p -> { p.setXRot(0); UiShotsServer.element(p, "b:target"); }); }, 3, true));
        steps.add(new Step("gam_coin_toss", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "b:coin_toss")); }, 12, true));
        steps.add(new Step("gam_roulette", () -> { onServer(p -> UiShotsServer.element(p, "b:roulette")); }, 12, true));
        steps.add(new Step("gam_slot_machine", () -> { onServer(p -> UiShotsServer.element(p, "b:slot_machine")); }, 12, true));
        steps.add(new Step("gam_loaded_dice", () -> { onServer(p -> UiShotsServer.element(p, "b:loaded_dice")); }, 12, true));
        steps.add(new Step("gam_all_in", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "b:all_in")); }, 16, true));
        steps.add(new Step("gam_jackpot", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "b:jackpot")); }, 22, true));
        steps.add(new Step("gam_after", () -> { }, 10, true));
        steps.add(new Step("gam_wheel", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "b:end")); GrimoireWheel.forceOpen = true; }, 14, true));
        steps.add(new Step("gam_wheel_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); mc.options.hideGui = true; }, 4, true));
        steps.add(new Step("gam_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.GAMBLER_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("gam_book_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("tar_target", () -> { mc.options.hideGui = true; onServer(p -> { p.setXRot(0); UiShotsServer.element(p, "r:target"); }); }, 3, true));
        steps.add(new Step("tar_draw_card", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "r:draw_card")); }, 12, true));
        steps.add(new Step("tar_the_magician", () -> { onServer(p -> UiShotsServer.element(p, "r:the_magician")); }, 12, true));
        steps.add(new Step("tar_the_tower", () -> { onServer(p -> UiShotsServer.element(p, "r:the_tower")); }, 12, true));
        steps.add(new Step("tar_death_card", () -> { onServer(p -> UiShotsServer.element(p, "r:death_card")); }, 12, true));
        steps.add(new Step("tar_the_hanged_man", () -> { onServer(p -> UiShotsServer.element(p, "r:the_hanged_man")); }, 12, true));
        steps.add(new Step("tar_the_world", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "r:the_world")); }, 16, true));
        steps.add(new Step("tar_judgement", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "r:judgement")); }, 22, true));
        steps.add(new Step("tar_after", () -> { }, 10, true));
        steps.add(new Step("tar_wheel", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "r:end")); GrimoireWheel.forceOpen = true; }, 14, true));
        steps.add(new Step("tar_wheel_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); mc.options.hideGui = true; }, 4, true));
        steps.add(new Step("tar_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.TAROT_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("tar_book_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("aby_target", () -> { mc.options.hideGui = true; onServer(p -> { p.setXRot(0); UiShotsServer.element(p, "a:target"); }); }, 3, true));
        steps.add(new Step("aby_anglers_lure", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "a:anglers_lure")); }, 12, true));
        steps.add(new Step("aby_abyssal_grasp", () -> { onServer(p -> UiShotsServer.element(p, "a:abyssal_grasp")); }, 12, true));
        steps.add(new Step("aby_undertow", () -> { onServer(p -> UiShotsServer.element(p, "a:undertow")); }, 12, true));
        steps.add(new Step("aby_leviathan", () -> { onServer(p -> UiShotsServer.element(p, "a:leviathan")); }, 12, true));
        steps.add(new Step("aby_hadal_weight", () -> { onServer(p -> UiShotsServer.element(p, "a:hadal_weight")); }, 12, true));
        steps.add(new Step("aby_bioluminescence", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "a:bioluminescence")); }, 16, true));
        steps.add(new Step("aby_the_trench", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "a:the_trench")); }, 22, true));
        steps.add(new Step("aby_after", () -> { }, 10, true));
        steps.add(new Step("aby_wheel", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "a:end")); GrimoireWheel.forceOpen = true; }, 14, true));
        steps.add(new Step("aby_wheel_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); mc.options.hideGui = true; }, 4, true));
        steps.add(new Step("aby_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.ABYSS_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("aby_book_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("mec_target", () -> { mc.options.hideGui = true; onServer(p -> { p.setXRot(0); UiShotsServer.element(p, "m:target"); }); }, 3, true));
        steps.add(new Step("mec_rivet_barrage", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "m:rivet_barrage")); }, 12, true));
        steps.add(new Step("mec_rocket_fist", () -> { onServer(p -> UiShotsServer.element(p, "m:rocket_fist")); }, 5, true));   // in flight
        steps.add(new Step("mec_piston_stomp", () -> { onServer(p -> UiShotsServer.element(p, "m:piston_stomp")); }, 12, true));
        steps.add(new Step("mec_missile_swarm", () -> { onServer(p -> UiShotsServer.element(p, "m:missile_swarm")); }, 12, true));
        steps.add(new Step("mec_rail_cannon", () -> { onServer(p -> UiShotsServer.element(p, "m:rail_cannon")); }, 12, true));
        steps.add(new Step("mec_pilot", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> { for (String part : new String[]{"m:thruster_dash", "m:bulwark_plating", "m:overclock"}) UiShotsServer.element(p, part); UiShotsServer.element(p, "m:pilot"); }); }, 30, true));   // every part built first
        steps.add(new Step("mec_pilot_back", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK), 6, true));
        // the machine walking, frame by frame (put together into a clip afterwards): walk forward, watched from the front
        steps.add(new Step("mec_walk_0", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); mc.options.keyUp.setDown(true); }, 8, true));
        for (int i = 1; i < 8; i++) steps.add(new Step("mec_walk_" + i, () -> mc.options.keyUp.setDown(true), 2, true));
        steps.add(new Step("mec_walk_stop", () -> { mc.options.keyUp.setDown(false); onServer(p -> p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ() - 6, p.getYRot(), p.getXRot())); }, 6, true));
        steps.add(new Step("mec_pilot_punch", () -> mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND), 4, true));
        steps.add(new Step("mec_titan_buster", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> { UiShotsServer.element(p, "m:end"); p.setXRot(-15); UiShotsServer.element(p, "m:titan_buster"); }); }, 14, true));   // the fist coming down
        steps.add(new Step("mec_after", () -> { }, 10, true));
        steps.add(new Step("mec_wheel", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "m:end")); GrimoireWheel.forceOpen = true; }, 14, true));
        steps.add(new Step("mec_wheel_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); mc.options.hideGui = true; }, 4, true));
        steps.add(new Step("mec_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.MECH_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("mec_book_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("wea_target", () -> { mc.options.hideGui = true; onServer(p -> { p.setXRot(0); UiShotsServer.element(p, "w:target"); }); }, 3, true));
        steps.add(new Step("wea_sunbeam", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "w:sunbeam")); }, 12, true));
        steps.add(new Step("wea_downpour", () -> { onServer(p -> UiShotsServer.element(p, "w:downpour")); }, 12, true));
        steps.add(new Step("wea_thunder_strike", () -> { onServer(p -> UiShotsServer.element(p, "w:thunder_strike")); }, 12, true));
        steps.add(new Step("wea_hailstorm", () -> { onServer(p -> UiShotsServer.element(p, "w:hailstorm")); }, 12, true));
        steps.add(new Step("wea_cyclone", () -> { onServer(p -> UiShotsServer.element(p, "w:cyclone")); }, 12, true));
        steps.add(new Step("wea_rainbow", () -> { onServer(p -> UiShotsServer.element(p, "w:rainbow")); }, 12, true));
        steps.add(new Step("wea_eye_of_the_storm", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "w:eye_of_the_storm")); }, 16, true));
        steps.add(new Step("wea_cataclysm", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "w:cataclysm")); }, 22, true));
        steps.add(new Step("wea_after", () -> { }, 10, true));
        steps.add(new Step("wea_wheel", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "w:end")); GrimoireWheel.forceOpen = true; }, 14, true));
        steps.add(new Step("wea_wheel_done", () -> { GrimoireWheel.forceOpen = false; io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); mc.options.hideGui = true; }, 4, true));
        steps.add(new Step("wea_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.WEATHER_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("wea_book_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("ovd_draw_heartline", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "o:draw_heartline")); }, 14, true));
        steps.add(new Step("ovd_pulse_cut", () -> { onServer(p -> UiShotsServer.element(p, "o:pulse_cut")); }, 10, true));
        steps.add(new Step("ovd_adrenaline_rush", () -> { onServer(p -> UiShotsServer.element(p, "o:adrenaline_rush")); }, 10, true));
        steps.add(new Step("ovd_heartbeat", () -> { onServer(p -> UiShotsServer.element(p, "o:heartbeat")); }, 12, true));
        steps.add(new Step("ovd_flatline", () -> { onServer(p -> UiShotsServer.element(p, "o:flatline")); }, 12, true));
        steps.add(new Step("ovd_tachycardia", () -> { onServer(p -> UiShotsServer.element(p, "o:tachycardia")); }, 14, true));
        steps.add(new Step("ovd_second_wind", () -> { onServer(p -> UiShotsServer.element(p, "o:second_wind")); }, 12, true));
        steps.add(new Step("ovd_ribbon_bind", () -> { onServer(p -> UiShotsServer.element(p, "o:ribbon_bind")); }, 14, true));
        steps.add(new Step("ovd_heartline_held", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); }, 6, true));   // the sword in hand, from the front
        steps.add(new Step("ovd_heartline_side", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); mc.player.setYRot(mc.player.getYRot() + 90); }, 6, true));   // ...and from the side
        steps.add(new Step("ovd_heartline_fp", () -> { mc.player.setYRot(mc.player.getYRot() - 90); mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); }, 6, true));   // ...and in first person
        steps.add(new Step("ovd_redline", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "o:redline")); }, 16, true));
        steps.add(new Step("ovd_final_beat", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "o:final_beat")); }, 10, true));   // the silence
        steps.add(new Step("ovd_final_cut", () -> { }, 9, true));   // the cut
        steps.add(new Step("ovd_after", () -> { }, 10, true));
        steps.add(new Step("ovd_hud", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); }, 8, true));   // the heart monitor
        steps.add(new Step("ovd_wheel", () -> { onServer(p -> UiShotsServer.element(p, "o:end")); GrimoireWheel.forceOpen = true; }, 14, true));
        steps.add(new Step("ovd_wheel_done", () -> { GrimoireWheel.forceOpen = false; try { io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); } catch (RuntimeException ignored) { } mc.options.hideGui = true; }, 4, true));
        steps.add(new Step("ovd_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.OVERDRIVE_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("ovd_book_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("shd_target", () -> { mc.setScreen(null); mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "s:target")); }, 10, true));
        steps.add(new Step("shd_remnant", () -> { onServer(p -> UiShotsServer.element(p, "s:remnant")); }, 14, true));   // a remnant only you can see
        steps.add(new Step("shd_rise", () -> { onServer(p -> UiShotsServer.element(p, "s:rise")); }, 24, true));         // it climbs out as your shadow
        steps.add(new Step("shd_army", () -> { }, 30, true));                                                              // following at your side
        steps.add(new Step("shd_challenge_knight", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "s:challenge_knight")); }, 30, true));   // the knight's living form answers (boss bar)
        steps.add(new Step("shd_knight_beaten", () -> { mc.options.hideGui = true; onServer(p -> UiShotsServer.element(p, "s:beat")); }, 24, true));   // beaten: its remnant
        steps.add(new Step("shd_knight_arise", () -> { onServer(p -> UiShotsServer.element(p, "s:arise")); }, 40, true));   // raised as your shadow
        steps.add(new Step("shd_challenge_ravener", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "s:challenge_ravener")); }, 30, true));
        steps.add(new Step("shd_ravener_beaten", () -> { mc.options.hideGui = true; onServer(p -> UiShotsServer.element(p, "s:beat")); }, 24, true));
        steps.add(new Step("shd_ravener_arise", () -> { onServer(p -> UiShotsServer.element(p, "s:arise")); }, 40, true));
        steps.add(new Step("shd_ranks_of_shade", () -> { onServer(p -> UiShotsServer.element(p, "s:ranks_of_shade")); }, 44, true));   // the army closes round you
        steps.add(new Step("shd_rally_of_the_fallen", () -> { onServer(p -> UiShotsServer.element(p, "s:rally_of_the_fallen")); }, 14, true));
        steps.add(new Step("shd_mantle_of_shades", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "s:mantle_of_shades")); }, 50, true));   // worn
        steps.add(new Step("shd_dread_roar", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "s:dread_roar")); }, 8, true));
        steps.add(new Step("shd_sovereigns_grip", () -> { onServer(p -> UiShotsServer.element(p, "s:sovereigns_grip")); }, 20, true));   // a foe held aloft
        steps.add(new Step("shd_thousand_cuts", () -> { onServer(p -> UiShotsServer.element(p, "s:thousand_cuts")); }, 7, true));
        steps.add(new Step("shd_nightfang", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = false; }, 24, true));   // the dagger in hand
        steps.add(new Step("shd_knives", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "s:knives")); }, 20, true));   // the knives; ghost knives circling
        steps.add(new Step("shd_dragon_fang", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "s:dragon_fang")); }, 20, true));   // in hand, and in the hotbar
        steps.add(new Step("shd_vanilla_sword", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "s:vanilla_sword")); }, 20, true));   // the reference
        steps.add(new Step("shd_vanilla_sword_3p", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); }, 10, true));
        steps.add(new Step("shd_gilded_thorn", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "s:gilded_thorn")); }, 20, true));   // in hand, and in the hotbar
        steps.add(new Step("shd_gilded_thorn_3p", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); }, 10, true));   // held, from the front
        steps.add(new Step("shd_thornbite", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "s:thornbite")); }, 6, true));
        steps.add(new Step("shd_bloodrend", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "s:bloodrend")); }, 20, true));
        steps.add(new Step("shd_bloodrend_3p", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); }, 10, true));
        steps.add(new Step("shd_crimson_rend", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "s:crimson_rend")); }, 4, true));
        steps.add(new Step("shd_rosewrath", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "s:rosewrath")); }, 20, true));
        steps.add(new Step("shd_rosewrath_3p", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); }, 10, true));
        steps.add(new Step("shd_crimson_fracture", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "s:crimson_fracture")); }, 7, true));
        steps.add(new Step("shd_frostwing", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "s:frostwing")); }, 20, true));
        steps.add(new Step("shd_frostwing_3p", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); }, 10, true));
        steps.add(new Step("shd_verdict_charge", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "s:sovereigns_verdict")); }, 12, true));
        steps.add(new Step("shd_verdict_sweep", () -> {}, 12, true));   // the sweep, a few ticks after the charge
        steps.add(new Step("shd_wyrmfang_lunge", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "s:wyrmfang_lunge")); }, 8, true));
        steps.add(new Step("shd_status", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "s:status")); }, 14, false));   // the Status window
        steps.add(new Step("shd_status_job", () -> onServer(p -> UiShotsServer.element(p, "s:status_job")), 14, false));   // Status at level 40: the Job Change button
        steps.add(new Step("shd_status_adv", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.element(p, "s:status_adv")); }, 14, false));   // level 80 with a job: the Advance button
        steps.add(new Step("shd_status_advanced", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.element(p, "s:status_advanced")); }, 14, false));
        steps.add(new Step("shd_status_titles", () -> { mc.setScreen(null); StatusScreen.startTab = 1; onServer(p -> UiShotsServer.element(p, "s:status_advanced")); }, 14, false));
        steps.add(new Step("shd_status_guide", () -> { mc.setScreen(null); StatusScreen.startTab = 2; onServer(p -> UiShotsServer.element(p, "s:status_advanced")); }, 14, false));
        steps.add(new Step("shd_status_back", () -> { mc.setScreen(null); StatusScreen.startTab = 0; onServer(p -> UiShotsServer.element(p, "s:status_reset_job")); }, 4, true));
        steps.add(new Step("shd_job_choice", () -> onServer(p -> UiShotsServer.element(p, "s:job_choice")), 14, false));   // the choice
        steps.add(new Step("shd_job_trial", () -> { mc.setScreen(null); mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "s:job_trial")); }, 30, true));   // the trial begins
        steps.add(new Step("shd_market", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.element(p, "s:market")); }, 14, false));   // the Market
        steps.add(new Step("shd_market_done", () -> { mc.setScreen(null); mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); }, 4, true));
        steps.add(new Step("shd_umbral_step", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "s:umbral_step")); }, 6, true));
        steps.add(new Step("shd_unseen_hand", () -> { onServer(p -> UiShotsServer.element(p, "s:unseen_hand")); }, 8, true));
        steps.add(new Step("shd_command_hunt", () -> { onServer(p -> UiShotsServer.element(p, "s:command_hunt")); }, 10, true));
        steps.add(new Step("shd_veil", () -> { onServer(p -> UiShotsServer.element(p, "s:veil")); }, 10, true));
        steps.add(new Step("shd_sovereigns_domain", () -> { onServer(p -> UiShotsServer.element(p, "s:sovereigns_domain")); }, 16, true));
        steps.add(new Step("shd_night_legion", () -> { onServer(p -> UiShotsServer.element(p, "s:night_legion")); }, 24, true));
        steps.add(new Step("shd_gate_of_shade", () -> { onServer(p -> UiShotsServer.element(p, "s:gate_of_shade")); }, 16, true));
        steps.add(new Step("shd_menu", () -> { mc.options.hideGui = false; com.ironspellgrimoire.network.AddonNetwork.CHANNEL.sendToServer(new com.ironspellgrimoire.network.ShadowPackets.Act(0, 0, "")); }, 16, false));   // the army menu
        steps.add(new Step("shd_menu_challenges", () -> ShadowArmyScreen.showTab(1), 10, false));   // the Challenges tab
        steps.add(new Step("shd_menu_loadouts", () -> { ShadowArmyScreen.showTab(2); com.ironspellgrimoire.network.AddonNetwork.CHANNEL.sendToServer(new com.ironspellgrimoire.network.ShadowPackets.Act(16, 0, "")); }, 12, false));   // the Loadouts tab, one saved
        steps.add(new Step("shd_menu_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("shd_wheel", () -> { onServer(p -> UiShotsServer.element(p, "s:end")); GrimoireWheel.forceOpen = true; }, 14, true));
        steps.add(new Step("shd_wheel_done", () -> { GrimoireWheel.forceOpen = false; try { io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay.instance.close(); } catch (RuntimeException ignored) { } mc.options.hideGui = true; }, 4, true));
        steps.add(new Step("shd_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.SHADOW_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("shd_book_done", () -> mc.setScreen(null), 4, true));
        // the Parasite Grimoire: the G wheel (and the System Grimoire's shadow wheel), every arm form in first and
        // third person, the Bulwark, the Chitin Hide, the moves, the Evolution page, the frenzy
        steps.add(new Step("par_shadow_wheel", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "s:end")); ParasiteWheel.forceHover = 0; mc.setScreen(new ParasiteWheel(2)); }, 10, false));
        steps.add(new Step("par_setup", () -> { mc.setScreen(null); ParasiteWheel.forceHover = -1; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "p:setup")); }, 30, true));
        steps.add(new Step("par_wheel", () -> { ParasiteWheel.forceHover = 1; mc.setScreen(new ParasiteWheel(1)); }, 10, false));
        String[] forms = {"", "reaper_edge", "rending_talons", "spine_launcher", "titan_fist", "bone_lance", "whip_spear", "battering_ram"};
        for (int f = 1; f <= 7; f++) {
            final int ff = f;
            steps.add(new Step("par_" + forms[f], () -> { mc.setScreen(null); ParasiteWheel.forceHover = -1; mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "p:form" + ff)); }, 14, true));
            steps.add(new Step("par_" + forms[f] + "_swing", () -> { if (mc.player != null) mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND); }, 3, true));
            steps.add(new Step("par_" + forms[f] + "_3p", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); }, 8, true));
            steps.add(new Step("par_" + forms[f] + "_3p_side", () -> { onServer(p -> { p.setYRot(-90); p.setYHeadRot(-90); p.setYBodyRot(-90); p.connection.teleport(p.getX(), p.getY(), p.getZ(), -90, 0); }); }, 8, true));
        }
        steps.add(new Step("par_bulwark", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> { UiShotsServer.element(p, "p:form1"); UiShotsServer.element(p, "p:bulwark"); }); }, 14, true));
        steps.add(new Step("par_bulwark_3p", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); }, 8, true));
        steps.add(new Step("par_hide_3p", () -> onServer(p -> UiShotsServer.element(p, "p:hide")), 12, true));
        steps.add(new Step("par_hide_back", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK), 8, true));
        steps.add(new Step("par_consume", () -> onServer(p -> UiShotsServer.element(p, "p:consume")), 6, true));
        steps.add(new Step("par_spine_fire", () -> onServer(p -> UiShotsServer.element(p, "p:spine_fire")), 3, true));
        steps.add(new Step("par_marrow_barrage", () -> onServer(p -> UiShotsServer.element(p, "p:marrow_barrage")), 10, true));
        steps.add(new Step("par_grasping_field", () -> onServer(p -> UiShotsServer.element(p, "p:grasping_field")), 14, true));
        steps.add(new Step("par_spine_storm", () -> onServer(p -> UiShotsServer.element(p, "p:spine_storm")), 14, true));
        steps.add(new Step("par_slam", () -> onServer(p -> UiShotsServer.element(p, "p:slam")), 12, true));
        steps.add(new Step("par_hud", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); }, 30, true));
        steps.add(new Step("par_frenzy", () -> onServer(p -> UiShotsServer.element(p, "p:frenzy")), 16, true));
        steps.add(new Step("par_evolution", () -> onServer(p -> UiShotsServer.element(p, "p:evolution")), 14, false));
        steps.add(new Step("par_evolution_strain", () -> onServer(p -> UiShotsServer.element(p, "p:evolution_strain")), 10, false));
        // the upgrades: mutations, the awakened strain, the Final Form, the ultimates' paths, hunger
        steps.add(new Step("par_awaken", () -> { mc.setScreen(null); mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> { UiShotsServer.element(p, "p:awaken"); UiShotsServer.element(p, "p:form1"); }); }, 20, true));
        steps.add(new Step("par_final_form", () -> onServer(p -> UiShotsServer.element(p, "p:final")), 24, true));
        steps.add(new Step("par_final_form_back", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK), 10, true));
        steps.add(new Step("par_final_form_hud", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); }, 10, true));
        steps.add(new Step("par_final_consume", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "p:consume")); }, 8, true));
        steps.add(new Step("par_colossus", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> { UiShotsServer.element(p, "p:end"); UiShotsServer.element(p, "p:awaken"); UiShotsServer.element(p, "p:form4"); UiShotsServer.element(p, "p:colossus"); }); }, 24, true));
        steps.add(new Step("par_swarm", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "p:swarm")); }, 30, true));
        steps.add(new Step("par_apex", () -> onServer(p -> UiShotsServer.element(p, "p:apex")), 10, true));
        steps.add(new Step("par_whip_ram_wheel", () -> { mc.options.hideGui = false; ParasiteWheel.forceHover = 10; mc.setScreen(new ParasiteWheel(1)); }, 10, false));
        for (String u : new String[]{"tempest", "impaler", "maw", "vortex", "seeker", "bomb"}) {
            steps.add(new Step("par_" + u, () -> { mc.setScreen(null); ParasiteWheel.forceHover = -1; mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> { UiShotsServer.element(p, "p:end"); UiShotsServer.element(p, "p:setup"); UiShotsServer.element(p, "p:" + u); }); }, 16, true));
        }
        steps.add(new Step("par_starving", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "p:starve")); }, 30, true));
        steps.add(new Step("par_evo_tree", () -> { EvolutionScreen.startTab = 0; onServer(p -> { UiShotsServer.element(p, "p:awaken"); UiShotsServer.element(p, "p:evolution_strain"); }); }, 14, false));
        steps.add(new Step("par_evo_mutations", () -> EvolutionScreen.showTab(1), 6, false));
        steps.add(new Step("par_evo_organs", () -> EvolutionScreen.showTab(2), 6, false));
        steps.add(new Step("par_evo_strain", () -> EvolutionScreen.showTab(3), 6, false));
        steps.add(new Step("par_evo_strain_grafted", () -> onServer(p -> { com.ironspellgrimoire.server.grimoire.ParasiteFx.testSecond(p, com.ironspellgrimoire.server.grimoire.ParasiteFx.HUNTER); com.ironspellgrimoire.server.grimoire.ParasiteFx.testOrgans(p, 1, 2, 2); com.ironspellgrimoire.server.grimoire.ParasiteFx.evolution(p, 0); }), 8, false));
        steps.add(new Step("par_evo_organs_grown", () -> EvolutionScreen.showTab(2), 6, false));
        steps.add(new Step("par_evo_guide", () -> EvolutionScreen.showTab(4), 6, false));
        steps.add(new Step("par_evo_apex", () -> { onServer(p -> { com.ironspellgrimoire.server.grimoire.ParasiteFx.testEaten(p, 20000); com.ironspellgrimoire.server.grimoire.ParasiteFx.evolution(p, 0); }); EvolutionScreen.startTab = 5; EvolutionScreen.showTab(5); }, 10, false));
        steps.add(new Step("par_evo_apex_chosen", () -> onServer(p -> { com.ironspellgrimoire.server.grimoire.ParasiteExtras.testApex(p, 2); com.ironspellgrimoire.server.grimoire.ParasiteFx.evolution(p, 0); }), 10, false));
        steps.add(new Step("par_evo_done", () -> { mc.setScreen(null); EvolutionScreen.startTab = 0; }, 4, true));
        steps.add(new Step("par_quick_ring", () -> { mc.options.hideGui = false; ParasiteWheel.forceHover = 1; mc.setScreen(new ParasiteWheel(4)); }, 10, false));
        steps.add(new Step("par_armory", () -> { mc.setScreen(null); ParasiteWheel.forceHover = -1; mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            onServer(p -> { com.ironspellgrimoire.server.grimoire.ParasiteExtras.testApex(p, 2); com.ironspellgrimoire.server.grimoire.ParasiteFx.setForm(p, 1, true); com.ironspellgrimoire.server.grimoire.ParasiteFx.setForm(p, 4, true); }); }, 12, true));
        steps.add(new Step("par_armory_done", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> { com.ironspellgrimoire.server.grimoire.ParasiteFx.setForm(p, 0, true); com.ironspellgrimoire.server.grimoire.ParasiteExtras.testApex(p, 0); }); }, 4, true));
        // the movement: the tendril, the burrow and its eruption
        steps.add(new Step("par_grapple", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> { UiShotsServer.element(p, "p:end"); UiShotsServer.element(p, "p:setup"); UiShotsServer.element(p, "p:grapple"); }); }, 6, true));
        steps.add(new Step("par_burrow", () -> onServer(p -> UiShotsServer.element(p, "p:burrow")), 30, true));
        steps.add(new Step("par_erupt", () -> onServer(p -> UiShotsServer.element(p, "p:burrow")), 8, true));
        steps.add(new Step("par_nest", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "p:nest")); }, 20, true));
        steps.add(new Step("par_collapse_pull", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "p:collapse")); }, 30, true));
        steps.add(new Step("par_collapse_burst", () -> {}, 36, true));
        for (int k = 0; k <= 3; k++) {
            final int kk = k;
            steps.add(new Step("par_pack_" + k, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "p:pack" + kk)); }, 24, true));
        }
        steps.add(new Step("par_sight", () -> { mc.setScreen(null); mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "p:sight")); }, 16, true));
        steps.add(new Step("par_sight_done", () -> onServer(p -> UiShotsServer.element(p, "p:sight_off")), 4, true));
        steps.add(new Step("par_molt", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "p:molt")); }, 10, true));
        for (int k = 1; k <= 3; k++) { final int kk = k; steps.add(new Step("par_hide_look" + k, () -> onServer(p -> UiShotsServer.element(p, "p:look" + kk)), 10, true)); }
        steps.add(new Step("par_network", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> { UiShotsServer.element(p, "p:end"); UiShotsServer.element(p, "p:network"); }); }, 30, false));
        steps.add(new Step("par_network_done", () -> mc.setScreen(null), 4, true));
        steps.add(new Step("par_worn_hud", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.element(p, "p:worn")); }, 14, true));
        steps.add(new Step("par_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.PARASITE_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("par_done", () -> { mc.setScreen(null); mc.options.hideGui = true; onServer(p -> UiShotsServer.element(p, "p:end")); }, 4, true));
        // the Hunger Blade Grimoire: every sword held, first and third person; the moves; the wheel and The Blade page
        steps.add(new Step("hb_setup", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "H:setup")); }, 30, true));
        steps.add(new Step("hb_draw", () -> onServer(p -> UiShotsServer.element(p, "H:draw")), 10, true));
        String[] blades = {"fang", "gnaw", "maw", "bone_evo", "bone_ribcage", "bone_ossuary", "bone_spine", "bone_reaper", "crystal_evo", "crystal_rapier", "crystal_lance", "crystal_geode", "crystal_cluster", "shadow_evo", "shadow_sickle", "shadow_nightfall", "shadow_twin", "shadow_hydra", "flame_evo", "flame_flamberge", "flame_pyre", "flame_furnace", "flame_magma"};
        for (int f = 0; f < blades.length; f++) {
            final int ff = f;
            steps.add(new Step("hb_" + blades[f], () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "H:hold" + ff)); }, 10, true));
            steps.add(new Step("hb_" + blades[f] + "_3p", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); }, 6, true));
        }
        String[] hybrids = {"fossil", "grave", "cinder", "obsidian", "sunshard", "ashen"};
        for (int k = 0; k < 6; k++) {
            final int ff = 23 + k;
            steps.add(new Step("hb_hybrid_" + hybrids[k], () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "H:hold" + ff)); }, 10, true));
            steps.add(new Step("hb_hybrid_" + hybrids[k] + "_3p", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); }, 6, true));
        }
        steps.add(new Step("hb_hold_reaper", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "H:hold7")); }, 8, true));
        steps.add(new Step("hb_gnash", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:hold2"); UiShotsServer.element(p, "H:gnash"); }); }, 5, true));
        steps.add(new Step("hb_feast", () -> onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:hold4"); UiShotsServer.element(p, "H:feast"); }), 5, true));
        String[] lines = {"2", "5", "10", "15", "22"};
        String[] un = {"bite", "bone", "crystal", "shadow", "flame"};
        for (int k = 0; k < 5; k++) {
            final String hold = lines[k];
            steps.add(new Step("hb_unleash_" + un[k], () -> onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:hold" + hold); UiShotsServer.element(p, "H:unleash"); }), 12, true));
        }
        steps.add(new Step("hb_throw", () -> onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:hold17"); UiShotsServer.element(p, "H:throw"); }), 6, true));
        steps.add(new Step("hb_throw_back", () -> {}, 12, true));
        steps.add(new Step("hb_pact", () -> onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:hold15"); UiShotsServer.element(p, "H:pact"); }), 14, true));
        steps.add(new Step("hb_devour", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:hold13"); UiShotsServer.element(p, "H:devour"); }); }, 5, true));
        steps.add(new Step("hb_parry", () -> onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:hold4"); UiShotsServer.element(p, "H:parry"); }), 3, true));
        String[] chargeHold = {"2", "7", "9", "16", "21"};
        for (int k = 0; k < 5; k++) {
            final String hold = chargeHold[k];
            steps.add(new Step("hb_charge_" + un[k], () -> onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:hold" + hold); UiShotsServer.element(p, "H:charge"); }), 8, true));
        }
        steps.add(new Step("hb_twin", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:twin"); UiShotsServer.element(p, "H:hold19"); }); }, 30, true));
        steps.add(new Step("hb_twin_fp", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); }, 6, true));
        steps.add(new Step("hb_spirit", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:hold24"); UiShotsServer.element(p, "H:spirit"); }); }, 30, true));
        steps.add(new Step("hb_spirit_front", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT), 10, true));
        steps.add(new Step("hb_domain", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:hold15"); UiShotsServer.element(p, "H:domain"); }); }, 30, true));
        steps.add(new Step("hb_sheath", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:sheath"); }); }, 14, true));
        steps.add(new Step("hb_sheath_side", () -> onServer(p -> { p.setYRot(-90); p.setYHeadRot(-90); p.setYBodyRot(-90); p.connection.teleport(p.getX(), p.getY(), p.getZ(), -90, 0); }), 8, true));
        steps.add(new Step("hb_sulk", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:sulk"); }); }, 20, true));
        steps.add(new Step("hb_sulk_comes", () -> {}, 60, true));
        steps.add(new Step("hb_growth_bar", () -> onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:ready"); }), 12, true));
        String[] drawNames = {"bite", "bone", "crystal", "shadow", "flame"};
        for (int k = 0; k < 5; k++) {
            final int kk = k;
            steps.add(new Step("hb_draw_" + drawNames[k], () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:draw" + kk); }); }, 4, true));
        }
        steps.add(new Step("hb_lessons", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> { UiShotsServer.element(p, "H:setup"); UiShotsServer.element(p, "H:lesson"); }); }, 50, true));
        steps.add(new Step("hb_hud_fed", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "H:fed")); }, 10, true));
        steps.add(new Step("hb_hud_hungry", () -> onServer(p -> UiShotsServer.element(p, "H:hungry")), 10, true));
        steps.add(new Step("hb_hud_starved", () -> onServer(p -> UiShotsServer.element(p, "H:starved")), 10, true));
        steps.add(new Step("hb_wheel", () -> { onServer(p -> UiShotsServer.element(p, "H:fed")); ParasiteWheel.forceHover = 2; mc.setScreen(new ParasiteWheel(3)); }, 10, false));
        steps.add(new Step("hb_page", () -> { mc.setScreen(null); ParasiteWheel.forceHover = -1; BladeScreen.forceHover = 15; onServer(p -> UiShotsServer.element(p, "H:page")); }, 14, false));
        steps.add(new Step("hb_page_hybrid", () -> { mc.setScreen(null); BladeScreen.forceHover = 26; onServer(p -> UiShotsServer.element(p, "H:page")); }, 14, false));
        steps.add(new Step("hb_guide", () -> { mc.setScreen(null); BladeScreen.forceHover = -1; BladeScreen.startGuide = true; onServer(p -> UiShotsServer.element(p, "H:page")); }, 14, false));
        steps.add(new Step("hb_guide_young", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.element(p, "H:page_new")); }, 14, false));
        steps.add(new Step("hb_page_new", () -> BladeScreen.startGuide = false, 1, false));
        steps.add(new Step("hb_titles", () -> { mc.setScreen(null); BladeScreen.startTitles = true; onServer(p -> UiShotsServer.element(p, "H:titles")); }, 14, false));
        steps.add(new Step("hb_guide_deep", () -> { mc.setScreen(null); BladeScreen.startTitles = false; BladeScreen.startGuide = true; onServer(p -> UiShotsServer.element(p, "H:page")); }, 14, false));
        steps.add(new Step("hb_titles_done", () -> BladeScreen.startGuide = false, 1, false));
        steps.add(new Step("hb_page_new2", () -> { mc.setScreen(null); BladeScreen.forceHover = 13; onServer(p -> UiShotsServer.element(p, "H:page_new")); }, 14, false));
        steps.add(new Step("hb_book", () -> {
            BladeScreen.forceHover = -1;
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.HUNGER_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("hb_done", () -> { mc.setScreen(null); mc.options.hideGui = true; onServer(p -> UiShotsServer.element(p, "H:end")); }, 4, true));

        // the Masked Twins Grimoire: the masks worn (front, side, swapped, grown, fused), the arts, the wheel, every tab, the trial
        // the Architect of Ruin: the menu's tabs, the walkthrough, the tracker, Siege Mode and the Citadel
        steps.add(new Step("ar_setup", () -> { mc.setScreen(null); mc.options.hideGui = false; TrackerMode.set(0); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "A:setup")); }, 20, true));
        steps.add(new Step("ar_hud", () -> {}, 4, true));
        String[] arTabs = {"plan", "garrison", "spells", "guide"};
        for (int k = 0; k < 4; k++) {
            final int kk = k;
            steps.add(new Step("ar_menu_" + arTabs[k], () -> { mc.setScreen(null); FortressScreen.startTab = kk; FortressScreen.startCell = -1; FortressScreen.startTour = -1; mc.setScreen(new FortressScreen()); }, 8, false));
        }
        steps.add(new Step("ar_menu_room", () -> { mc.setScreen(null); FortressScreen.startTab = 0; FortressScreen.startCell = 6; mc.setScreen(new FortressScreen()); }, 8, false));
        steps.add(new Step("ar_menu_build", () -> { mc.setScreen(null); FortressScreen.startTab = 0; FortressScreen.startCell = 13; mc.setScreen(new FortressScreen()); }, 8, false));
        steps.add(new Step("ar_menu_rooms", () -> { mc.setScreen(null); FortressScreen.startTab = 3; FortressScreen.startCell = -1; FortressScreen.startTopic = FortressScreen.TOPICS.length - 1; mc.setScreen(new FortressScreen()); }, 8, false));
        for (int k : new int[]{6, 8, 11}) {   // the guide's shapes, orders and prestige pages
            final int kk = k;
            steps.add(new Step("ar_guide_" + k, () -> { mc.setScreen(null); FortressScreen.startTab = 3; FortressScreen.startTopic = kk; mc.setScreen(new FortressScreen()); }, 8, false));
        }
        steps.add(new Step("ar_menu_prestige", () -> { mc.setScreen(null); FortressScreen.startTab = 0; FortressScreen.startTopic = 0; FortressScreen.startConfirm = true; mc.setScreen(new FortressScreen()); }, 8, false));
        steps.add(new Step("ar_menu_prestige_done", () -> { FortressScreen.startConfirm = false; mc.setScreen(null); }, 2, true));
        for (int k = 0; k < 6; k++) {
            final int kk = k;
            steps.add(new Step("ar_tour_" + k, () -> { mc.setScreen(null); FortressScreen.startTab = 0; FortressScreen.startTopic = 0; FortressScreen.startTour = kk; mc.setScreen(new FortressScreen()); }, 8, false));
        }
        steps.add(new Step("ar_siege", () -> { mc.setScreen(null); FortressScreen.startTour = -1; FortressScreen.startTab = -1; FortressScreen.startCell = -1; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "A:siege")); }, 40, true));
        steps.add(new Step("ar_siege_front", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT), 8, true));
        steps.add(new Step("ar_wheel", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); FortressWheel.forceHover = 0; mc.setScreen(new FortressWheel()); }, 10, false));
        steps.add(new Step("ar_wheel_overcharge", () -> FortressWheel.forceHover = 3, 4, false));
        steps.add(new Step("ar_breach", () -> { mc.setScreen(null); FortressWheel.forceHover = -1; onServer(p -> UiShotsServer.element(p, "A:breach")); }, 8, true));
        steps.add(new Step("ar_line", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "A:line")); }, 40, true));
        steps.add(new Step("ar_horseshoe", () -> onServer(p -> UiShotsServer.element(p, "A:horseshoe")), 40, true));
        steps.add(new Step("ar_citadel", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "A:citadel")); }, 40, true));
        steps.add(new Step("ar_clear", () -> { TrackerMode.set(2); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "A:clear")); }, 8, true));
        steps.add(new Step("tw_setup", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "T:setup")); }, 30, true));
        steps.add(new Step("tw_worn", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); }, 12, true));
        steps.add(new Step("tw_worn_side", () -> onServer(p -> { p.setYRot(-90); p.setYHeadRot(-90); p.setYBodyRot(-90); p.connection.teleport(p.getX(), p.getY(), p.getZ(), -90, 0); }), 8, true));
        steps.add(new Step("tw_worn_back", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK), 6, true));
        steps.add(new Step("tw_swap", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "T:swap")); }, 4, true));
        steps.add(new Step("tw_swapped", () -> {}, 16, true));
        steps.add(new Step("tw_grown", () -> onServer(p -> UiShotsServer.element(p, "T:full")), 10, true));
        steps.add(new Step("tw_grown_nyx", () -> onServer(p -> UiShotsServer.element(p, "T:wearnyx")), 10, true));
        steps.add(new Step("tw_eclipse", () -> onServer(p -> UiShotsServer.element(p, "T:eclipse")), 16, true));
        steps.add(new Step("tw_eclipse_fp", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); }, 6, true));
        steps.add(new Step("tw_wheel_eclipse", () -> { TwinsWheel.forceHover = 10; mc.setScreen(new TwinsWheel()); }, 8, false));
        steps.add(new Step("tw_noeclipse", () -> { mc.setScreen(null); TwinsWheel.forceHover = -1; onServer(p -> { UiShotsServer.element(p, "T:noeclipse"); UiShotsServer.element(p, "T:setup"); }); }, 12, true));
        steps.add(new Step("tw_hud", () -> {}, 4, true));
        steps.add(new Step("tw_wheel", () -> { TwinsWheel.forceHover = 1; mc.setScreen(new TwinsWheel()); }, 8, false));
        steps.add(new Step("tw_wheel_centre", () -> { mc.setScreen(null); TwinsWheel.forceHover = -2; mc.setScreen(new TwinsWheel()); }, 8, false));
        steps.add(new Step("tw_wheel_nyx", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.element(p, "T:wearnyx")); TwinsWheel.forceHover = 3; mc.setScreen(new TwinsWheel()); }, 10, false));
        String[] tabs = {"sol", "nyx", "bond", "masks", "guide"};
        for (int k = 0; k < 5; k++) {
            final int kk = k;
            steps.add(new Step("tw_menu_" + tabs[k], () -> { mc.setScreen(null); TwinsWheel.forceHover = -1; TwinsScreen.startTab = kk; TwinsScreen.forceHover = kk < 2 ? 3 : -1; onServer(p -> UiShotsServer.element(p, "T:page")); }, 14, false));
        }
        steps.add(new Step("tw_menu_done", () -> { mc.setScreen(null); TwinsScreen.startTab = -1; TwinsScreen.forceHover = -1; }, 2, true));
        String[] sol = {"sunstrike", "flare", "lance", "helios", "corona", "leap", "dawnbreaker", "spears"}, nyx = {"moonstep", "needle", "fan", "double", "veil", "starfall", "tidelock", "rift"};
        for (int k = 0; k < 8; k++) {
            final int kk = k;
            steps.add(new Step("tw_sol_" + sol[k], () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> { UiShotsServer.element(p, "T:setup"); UiShotsServer.element(p, "T:full"); UiShotsServer.element(p, "T:sol" + kk); }); }, kk == 5 ? 20 : 8, true));
        }
        for (int k = 0; k < 8; k++) {
            final int kk = k;
            steps.add(new Step("tw_nyx_" + nyx[k], () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> { UiShotsServer.element(p, "T:setup"); UiShotsServer.element(p, "T:full"); UiShotsServer.element(p, "T:nyx" + kk); }); }, kk == 5 || kk == 6 || kk == 7 ? 16 : 8, true));
        }
        steps.add(new Step("tw_strike", () -> onServer(p -> { UiShotsServer.element(p, "T:setup"); UiShotsServer.element(p, "T:full"); UiShotsServer.element(p, "T:strike"); }), 5, true));
        steps.add(new Step("tw_echo", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> { UiShotsServer.element(p, "T:setup"); UiShotsServer.element(p, "T:full"); UiShotsServer.element(p, "T:echo"); }); }, 30, true));
        steps.add(new Step("tw_echo_back", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK), 12, true));
        steps.add(new Step("tw_noon", () -> onServer(p -> { UiShotsServer.element(p, "T:setup"); UiShotsServer.element(p, "T:noon"); }), 25, true));
        steps.add(new Step("tw_noon_hud", () -> { mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); }, 4, true));
        steps.add(new Step("tw_eventide", () -> { mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> { UiShotsServer.element(p, "T:setup"); UiShotsServer.element(p, "T:eventide"); }); }, 20, true));
        steps.add(new Step("tw_trial", () -> onServer(p -> { UiShotsServer.element(p, "T:setup"); UiShotsServer.element(p, "T:trial"); }), 40, true));
        steps.add(new Step("tw_trial_front", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT), 10, true));
        steps.add(new Step("tw_book", () -> {
            GrimoireBookScreen b = new GrimoireBookScreen(new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.TWINS_GRIMOIRE.get()));
            mc.setScreen(b);
            b.showPart("spells:0");
        }, 15, false));
        steps.add(new Step("tw_done", () -> { mc.setScreen(null); mc.options.hideGui = true; onServer(p -> UiShotsServer.element(p, "T:end")); }, 4, true));

        steps.add(new Step("camera_back", () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON), 4, true));
        // Dante's cloak: front, back, and flared (no HUD in these pictures)
        steps.add(new Step("dante_front", () -> { TrackerMode.set(2); mc.options.hideGui = true; mc.player.setXRot(8); onServer(p -> { p.setXRot(8); UiShotsServer.dante(p, false, false); }); }, 30, true));
        steps.add(new Step("dante_back", () -> onServer(p -> UiShotsServer.dante(p, true, false)), 30, true));
        steps.add(new Step("dante_flare", () -> onServer(p -> UiShotsServer.dante(p, true, true)), 26, true));
        // the Meridian Grimoire: Dayreaver in hand at noon (front and side), the Hearth Star and a flare, Zenith, the night, the sundial
        steps.add(new Step("mer_noon", () -> { mc.setScreen(null); mc.options.hideGui = false; TrackerMode.set(2); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); mc.player.setXRot(8); onServer(p -> { p.setXRot(8); UiShotsServer.element(p, "M:noon"); }); }, 30, true));
        steps.add(new Step("mer_side", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK), 8, true));
        steps.add(new Step("mer_star", () -> onServer(p -> UiShotsServer.element(p, "M:star")), 16, true));
        steps.add(new Step("mer_flare", () -> onServer(p -> UiShotsServer.element(p, "M:flare")), 21, true));
        steps.add(new Step("mer_zenith", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "M:zenith")); }, 40, true));
        steps.add(new Step("mer_night", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "M:night")); }, 12, true));
        steps.add(new Step("mer_hud", () -> MeridianClient.sample(mc.player.getId(), 1.12f, 1f, 7, 0, false), 4, true));
        steps.add(new Step("mer_clear", () -> onServer(p -> UiShotsServer.element(p, "M:clear")), 4, true));
        // the Grimoire of Ill Omen: marks over a zombie and a villager, the Afterimage walking off, The Law Itself
        // the Black and Dark Grimoires: their trees, wheels and living particles (server/EdgeTrees)
        steps.add(new Step("bk_tree", () -> { mc.setScreen(null); BookTreeScreen.forceHover = "b2"; onServer(p -> UiShotsServer.element(p, "K:tree")); }, 14, false));
        steps.add(new Step("bk_wheel", () -> { mc.setScreen(null); BookTreeScreen.forceHover = null; BookTreeWheel.forceHover = 0; mc.setScreen(new BookTreeWheel()); }, 8, false));
        steps.add(new Step("bk_fx", () -> { mc.setScreen(null); BookTreeWheel.forceHover = -1; mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "K:fx")); }, 5, true));
        steps.add(new Step("dk_tree", () -> { mc.setScreen(null); BookTreeScreen.forceHover = "c2"; onServer(p -> UiShotsServer.element(p, "N:tree")); }, 14, false));
        steps.add(new Step("dk_wheel", () -> { mc.setScreen(null); BookTreeScreen.forceHover = null; BookTreeWheel.forceHover = 2; mc.setScreen(new BookTreeWheel()); }, 8, false));
        steps.add(new Step("dk_fx", () -> { mc.setScreen(null); BookTreeWheel.forceHover = -1; onServer(p -> UiShotsServer.element(p, "N:fx")); }, 8, true));
        steps.add(new Step("dk_fx_clear", () -> onServer(p -> UiShotsServer.element(p, "N:clear")), 4, true));
        // the Wind and Meridian Grimoires: their trees and wheels (server/SkyTrees), and the reworked Spirit Storm
        steps.add(new Step("wd_tree", () -> { mc.setScreen(null); BookTreeScreen.forceHover = "g2"; onServer(p -> UiShotsServer.element(p, "Y:tree")); }, 14, false));
        steps.add(new Step("wd_wheel", () -> { mc.setScreen(null); BookTreeScreen.forceHover = null; BookTreeWheel.forceHover = 3; mc.setScreen(new BookTreeWheel()); }, 8, false));
        steps.add(new Step("wd_storm", () -> { mc.setScreen(null); BookTreeWheel.forceHover = -1; mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "Y:storm")); }, 32, true));
        steps.add(new Step("wd_storm_late", () -> {}, 14, true));
        steps.add(new Step("mr_tree", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); BookTreeScreen.forceHover = "d2"; onServer(p -> UiShotsServer.element(p, "M:tree")); }, 14, false));
        steps.add(new Step("mr_wheel", () -> { mc.setScreen(null); BookTreeScreen.forceHover = null; BookTreeWheel.forceHover = 0; mc.setScreen(new BookTreeWheel()); }, 8, false));
        steps.add(new Step("mr_wheel_done", () -> { mc.setScreen(null); BookTreeWheel.forceHover = -1; }, 4, true));
        // the Overdrive and Weather Grimoires: their trees and wheels (server/DriveTrees)
        steps.add(new Step("od_tree", () -> { mc.setScreen(null); BookTreeScreen.forceHover = "d2"; onServer(p -> UiShotsServer.element(p, "o:tree")); }, 14, false));
        steps.add(new Step("od_wheel", () -> { mc.setScreen(null); BookTreeScreen.forceHover = null; BookTreeWheel.forceHover = 3; mc.setScreen(new BookTreeWheel()); }, 8, false));
        steps.add(new Step("wx_tree", () -> { mc.setScreen(null); BookTreeWheel.forceHover = -1; BookTreeScreen.forceHover = "k2"; onServer(p -> UiShotsServer.element(p, "w:tree")); }, 14, false));
        steps.add(new Step("wx_wheel", () -> { mc.setScreen(null); BookTreeScreen.forceHover = null; BookTreeWheel.forceHover = 2; mc.setScreen(new BookTreeWheel()); }, 8, false));
        steps.add(new Step("wx_wheel_done", () -> { mc.setScreen(null); BookTreeWheel.forceHover = -1; }, 4, true));
        // the Treasure and Slash Grimoires: their trees and wheels (server/BladeTrees), and the reworked Slash pages (server/SlashFx)
        steps.add(new Step("bt_tr_tree", () -> { mc.setScreen(null); BookTreeScreen.forceHover = "a2"; onServer(p -> UiShotsServer.element(p, "t:tree")); }, 14, false));
        steps.add(new Step("bt_tr_wheel", () -> { mc.setScreen(null); BookTreeScreen.forceHover = null; BookTreeWheel.forceHover = 0; mc.setScreen(new BookTreeWheel()); }, 8, false));
        steps.add(new Step("bt_sl_tree", () -> { mc.setScreen(null); BookTreeWheel.forceHover = -1; BookTreeScreen.forceHover = "e2"; onServer(p -> UiShotsServer.element(p, "J:tree")); }, 14, false));
        steps.add(new Step("bt_sl_wheel", () -> { mc.setScreen(null); BookTreeScreen.forceHover = null; BookTreeWheel.forceHover = 2; mc.setScreen(new BookTreeWheel()); }, 8, false));
        steps.add(new Step("bt_sl_target", () -> { mc.setScreen(null); BookTreeWheel.forceHover = -1; mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> { p.setXRot(0); UiShotsServer.element(p, "J:target"); }); }, 4, true));
        steps.add(new Step("bt_sl_hairline", () -> onServer(p -> UiShotsServer.element(p, "J:phantom_slash")), 3, true));          // the line hanging...
        steps.add(new Step("bt_sl_hairline_split", () -> {}, 4, true));                                                            // ...and split
        steps.add(new Step("bt_sl_crescent", () -> onServer(p -> UiShotsServer.element(p, "J:crescent_cut")), 3, true));
        steps.add(new Step("bt_sl_sphere", () -> onServer(p -> UiShotsServer.element(p, "J:mincing_sphere")), 8, true));
        steps.add(new Step("bt_sl_cross", () -> onServer(p -> UiShotsServer.element(p, "J:cross_reaper")), 7, true));             // the X being drawn
        steps.add(new Step("bt_sl_cross_tear", () -> {}, 5, true));                                                                // ...torn
        steps.add(new Step("bt_sl_wounds", () -> onServer(p -> UiShotsServer.element(p, "J:bleeding_edge")), 20, true));
        steps.add(new Step("bt_sl_carnival", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); onServer(p -> UiShotsServer.element(p, "J:ripper_frenzy")); }, 12, true));
        steps.add(new Step("bt_sl_behind", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> { UiShotsServer.element(p, "J:end"); UiShotsServer.element(p, "J:shadow_step_slash"); }); }, 3, true));
        steps.add(new Step("bt_sl_harvest", () -> onServer(p -> { UiShotsServer.element(p, "J:target"); UiShotsServer.element(p, "J:bloody_massacre"); }), 8, true));
        steps.add(new Step("bt_sl_harvest_end", () -> {}, 8, true));
        steps.add(new Step("bt_tr_volley", () -> onServer(p -> { UiShotsServer.element(p, "J:end"); UiShotsServer.element(p, "t:target"); UiShotsServer.element(p, "t:vault_volley"); }), 8, true));
        steps.add(new Step("bt_tr_relic_tree", () -> { mc.setScreen(null); BookTreeScreen.forceHover = "r2"; onServer(p -> UiShotsServer.element(p, "t:relictree")); }, 14, false));
        steps.add(new Step("bt_tr_relic_panel", () -> { BookTreeScreen.forceHover = null; }, 6, false));
        steps.add(new Step("bt_tr_unbound", () -> { mc.setScreen(null); mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> { UiShotsServer.element(p, "t:end"); UiShotsServer.element(p, "t:relics"); UiShotsServer.element(p, "t:unbound"); }); }, 30, true));
        steps.add(new Step("bt_tr_unbound_storm", () -> {}, 30, true));
        steps.add(new Step("om_marks", () -> { mc.setScreen(null); mc.options.hideGui = false; TrackerMode.set(2); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); mc.player.setXRot(6); onServer(p -> { p.setXRot(6); UiShotsServer.element(p, "O:marks"); }); }, 30, true));
        steps.add(new Step("om_after", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "O:after")); }, 18, true));
        steps.add(new Step("om_law", () -> onServer(p -> UiShotsServer.element(p, "O:law")), 34, true));
        steps.add(new Step("om_tree", () -> { mc.setScreen(null); BookTreeScreen.forceHover = "c2"; onServer(p -> UiShotsServer.element(p, "O:tree")); }, 14, false));
        steps.add(new Step("om_tree_debt", () -> { mc.setScreen(null); BookTreeScreen.forceHover = "l3"; onServer(p -> UiShotsServer.element(p, "O:tree")); }, 10, false));
        steps.add(new Step("om_wheel", () -> { mc.setScreen(null); BookTreeScreen.forceHover = null; BookTreeWheel.forceHover = 2; mc.setScreen(new BookTreeWheel()); }, 8, false));
        steps.add(new Step("om_wheel_mid", () -> { mc.setScreen(null); BookTreeWheel.forceHover = -2; mc.setScreen(new BookTreeWheel()); }, 6, false));
        steps.add(new Step("om_clear", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "O:clear")); }, 4, true));
        // the Vector, Quiet Fuse and Foreseen grimoires: each tree (part-learned, a node pointed at), each G wheel, the False Future double
        String[] trioBooks = {"X", "Q", "F"}, trioKeys = {"vec", "fuse", "fore"}, trioHover = {"r4", "s4", "e2"};
        for (int k = 0; k < 3; k++) {
            final String bk = trioBooks[k], key = trioKeys[k], hv = trioHover[k];
            steps.add(new Step("tr_" + key + "_tree", () -> { mc.setScreen(null); BookTreeScreen.forceHover = hv; onServer(p -> UiShotsServer.element(p, bk + ":tree")); }, 14, false));
            steps.add(new Step("tr_" + key + "_tree_free", () -> { BookTreeScreen.forceHover = null; }, 6, false));
            steps.add(new Step("tr_" + key + "_wheel", () -> { mc.setScreen(null); BookTreeWheel.forceHover = 1; mc.setScreen(new BookTreeWheel()); }, 8, false));
            steps.add(new Step("tr_" + key + "_wheel_mid", () -> { mc.setScreen(null); BookTreeWheel.forceHover = -2; mc.setScreen(new BookTreeWheel()); }, 6, false));
        }
        steps.add(new Step("tr_double", () -> { mc.setScreen(null); BookTreeWheel.forceHover = -1; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "F:double")); }, 16, true));
        steps.add(new Step("tr_clear", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "F:clear")); }, 4, true));
        // the Grimoire of the Bound Demon: the Bond Tree (a node pointed at, then scrolled), its wheel, a takeover with the eye burning, the branched wing, the black pair
        steps.add(new Step("bd_tree", () -> { mc.setScreen(null); BookTreeScreen.forceHover = "d5"; onServer(p -> UiShotsServer.element(p, "B:tree")); }, 14, false));
        steps.add(new Step("bd_tree_salt", () -> { mc.setScreen(null); BookTreeScreen.forceHover = "s6"; onServer(p -> UiShotsServer.element(p, "B:tree")); }, 10, false));
        steps.add(new Step("bd_wheel", () -> { mc.setScreen(null); BookTreeScreen.forceHover = null; BookTreeWheel.forceHover = 0; mc.setScreen(new BookTreeWheel()); }, 8, false));
        steps.add(new Step("bd_takeover", () -> { mc.setScreen(null); BookTreeWheel.forceHover = -1; mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "B:takeover")); }, 30, true));
        steps.add(new Step("pose_katana_front", () -> { mc.setScreen(null); mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.poseBench(p, "katana:front")); }, 10, true));
        steps.add(new Step("pose_katana_side", () -> { onServer(p -> UiShotsServer.poseBench(p, "katana:side")); }, 10, true));
        steps.add(new Step("pose_katana_top", () -> { onServer(p -> UiShotsServer.poseBench(p, "katana:top")); }, 10, true));
        steps.add(new Step("pose_heart_front", () -> { onServer(p -> UiShotsServer.poseBench(p, "heart:front")); }, 10, true));
        steps.add(new Step("pose_heart_side", () -> { onServer(p -> UiShotsServer.poseBench(p, "heart:side")); }, 10, true));
        steps.add(new Step("pose_heart_top", () -> { onServer(p -> UiShotsServer.poseBench(p, "heart:top")); }, 10, true));
        steps.add(new Step("pose_clear", () -> { mc.options.hideGui = false; onServer(p -> UiShotsServer.poseBench(p, "clear")); }, 2, true));
        steps.add(new Step("bd_hold_fp", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "B:hold")); }, 10, true));   // the katana: in first person,
        steps.add(new Step("bd_hold_front", () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT), 6, true));   // ...from the front
        steps.add(new Step("bd_hold_side", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); mc.player.setYRot(mc.player.getYRot() + 90); }, 6, true));   // ...and the side
        steps.add(new Step("bd_hold_back", () -> mc.player.setYRot(mc.player.getYRot() - 90), 6, true));
        steps.add(new Step("bd_awake", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.element(p, "B:awake")); }, 16, true));
        steps.add(new Step("bd_black", () -> onServer(p -> UiShotsServer.element(p, "B:black")), 16, true));
        steps.add(new Step("bd_clear", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.element(p, "B:clear")); }, 4, true));
        // the rivals: a line-up front and back, mid-fight poses, Mira's offer, and their Codex page
        steps.add(new Step("rv_front", () -> { mc.setScreen(null); TrackerMode.set(2); mc.options.hideGui = true; mc.player.setXRot(6); onServer(p -> { p.setXRot(6); UiShotsServer.rivals(p, "front"); }); }, 30, true));
        steps.add(new Step("rv_back", () -> onServer(p -> UiShotsServer.rivals(p, "back")), 30, true));
        steps.add(new Step("rv_action", () -> onServer(p -> UiShotsServer.rivals(p, "action")), 30, true));
        steps.add(new Step("rv_deal", () -> { mc.options.hideGui = false; RivalClient.sample(); }, 8, true));
        steps.add(new Step("rv_codex", () -> {
            RivalClient.met = new int[]{3, 1, 2, 1}; RivalClient.wins = new int[]{2, 0, 1, 1}; RivalClient.losses = new int[]{1, 1, 0, 0};
            mc.setScreen(new CodexScreen(CodexScreen.chapter("Rivals")));
        }, 10, false));
        steps.add(new Step("rv_clear", () -> { mc.setScreen(null); onServer(p -> UiShotsServer.rivals(p, "clear")); }, 2, true));
        // the Architect's room spells, each cast at a husk in front of you (every one should be plainly visible)
        steps.add(new Step("arch_armoury", () -> { mc.setScreen(null); mc.options.hideGui = false; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.architect(p, 1)); }, 6, true));
        steps.add(new Step("arch_watchtower", () -> { onServer(p -> UiShotsServer.architect(p, 3)); }, 6, true));
        steps.add(new Step("arch_war_room", () -> { onServer(p -> UiShotsServer.architect(p, 5)); }, 6, true));
        steps.add(new Step("arch_observatory", () -> { onServer(p -> UiShotsServer.architect(p, 6)); }, 6, true));
        steps.add(new Step("arch_library", () -> { onServer(p -> UiShotsServer.architect(p, 7)); }, 6, true));
        steps.add(new Step("arch_arcanum", () -> { onServer(p -> UiShotsServer.architect(p, 8)); }, 6, true));
        steps.add(new Step("arch_scrying", () -> { onServer(p -> UiShotsServer.architect(p, 9)); }, 6, true));
        steps.add(new Step("arch_alchemy", () -> { onServer(p -> UiShotsServer.architect(p, 10)); }, 24, true));
        steps.add(new Step("arch_rune_vault", () -> { onServer(p -> UiShotsServer.architect(p, 11)); }, 6, true));
        steps.add(new Step("arch_chapel", () -> { onServer(p -> UiShotsServer.architect(p, 12)); }, 6, true));
        steps.add(new Step("arch_reliquary", () -> { onServer(p -> UiShotsServer.architect(p, 13)); }, 6, true));
        steps.add(new Step("arch_bell_tower", () -> { onServer(p -> UiShotsServer.architect(p, 15)); }, 6, true));
        steps.add(new Step("arch_garden", () -> { onServer(p -> UiShotsServer.architect(p, 16)); }, 6, true));
        steps.add(new Step("arch_hall", () -> { onServer(p -> UiShotsServer.architect(p, 17)); }, 6, true));
        steps.add(new Step("arch_forge", () -> { onServer(p -> UiShotsServer.architect(p, 18)); }, 24, true));
        steps.add(new Step("arch_foundry", () -> { onServer(p -> UiShotsServer.architect(p, 19)); }, 24, true));
        steps.add(new Step("arch_siege_yard", () -> { onServer(p -> UiShotsServer.architect(p, 21)); }, 24, true));
        steps.add(new Step("arch_cistern", () -> { onServer(p -> UiShotsServer.architect(p, 22)); }, 6, true));
        steps.add(new Step("arch_treasury", () -> { onServer(p -> UiShotsServer.architect(p, 23)); }, 6, true));
        steps.add(new Step("arch_herald", () -> { onServer(p -> UiShotsServer.architect(p, 24)); }, 6, true));
        steps.add(new Step("arch_map_room", () -> { onServer(p -> UiShotsServer.architect(p, 25)); }, 6, true));
        steps.add(new Step("arch_clear", () -> onServer(p -> UiShotsServer.architect(p, -1)), 4, true));
        steps.add(new Step("fxs_hit_overdrive", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "o:hit")); }, 3, true));
        steps.add(new Step("fxs_hit_dream", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "d:hit")); }, 3, true));
        steps.add(new Step("fxs_hit_shadow", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "s:hit")); }, 3, true));
        steps.add(new Step("fxs_hit_parasite", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "p:hit")); }, 3, true));
        steps.add(new Step("fxs_hit_hunger", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "H:hit")); }, 3, true));
        steps.add(new Step("fxs_hit_architect", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "A:hit")); }, 3, true));
        steps.add(new Step("fxs_hit_meridian", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "M:hit")); }, 3, true));
        steps.add(new Step("fxs_hit_bound", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "B:hit")); }, 3, true));
        steps.add(new Step("fxs_hit_vector", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "X:hit")); }, 3, true));
        steps.add(new Step("fxs_hit_fuse", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "Q:hit")); }, 3, true));
        steps.add(new Step("fxs_hit_foreseen", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "F:hit")); }, 3, true));
        steps.add(new Step("fxs_hit_omen", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:hit")); }, 3, true));
        steps.add(new Step("fxs_hit_twins", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "T:hit")); }, 3, true));
        steps.add(new Step("fxs_mer_star", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "M:star")); }, 20, true));
        steps.add(new Step("fxs_mer_star_tp", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "M:none")); }, 4, true));
        steps.add(new Step("fxs_mer_flare_swell", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "M:flare")); }, 12, true));
        steps.add(new Step("fxs_mer_flare_burst", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "M:none")); }, 12, true));
        steps.add(new Step("fxs_mer_wave", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "M:wave")); }, 6, true));
        steps.add(new Step("fxs_mer_wave_late", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "M:none")); }, 6, true));
        steps.add(new Step("fxs_mer_reaver", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "M:reaver")); }, 3, true));
        steps.add(new Step("fxs_mer_cleave", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "M:mcleave")); }, 3, true));
        steps.add(new Step("fxs_mer_lamp", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "M:lamp")); }, 3, true));
        steps.add(new Step("fxs_mer_warm", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "M:warm")); }, 10, true));
        steps.add(new Step("fxs_mer_coal", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "M:coal")); }, 20, true));
        steps.add(new Step("fxs_mer_zenith", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "M:zenith")); }, 16, true));
        steps.add(new Step("fxs_mer_zenith_fp", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "M:none")); }, 4, true));
        steps.add(new Step("fxs_mer_clear", () -> { mc.setScreen(null); onServer(p -> { UiShotsServer.showcase(p, "clear"); }); }, 4, true));
        steps.add(new Step("fxs_vec_step", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "X:step")); }, 3, true));
        steps.add(new Step("fxs_vec_return", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "X:return")); }, 14, true));
        steps.add(new Step("fxs_vec_redirect", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "X:redirect")); }, 4, true));
        steps.add(new Step("fxs_vec_gust", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "X:gust")); }, 4, true));
        steps.add(new Step("fxs_vec_plasma", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "X:plasma")); }, 30, true));
        steps.add(new Step("fxs_vec_plasma_burst", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "X:pburst")); }, 4, true));
        steps.add(new Step("fxs_vec_wind", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "X:wind")); }, 14, true));
        steps.add(new Step("fxs_vec_absolute", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "X:absolute")); }, 8, true));
        steps.add(new Step("fxs_vec_absolute_fp", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "X:none")); }, 4, true));
        steps.add(new Step("fxs_omen_bar", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:omen_bar")); }, 22, true));
        steps.add(new Step("fxs_omen_calamity", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:calamity")); }, 6, true));
        steps.add(new Step("fxs_omen_path", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:o_path")); }, 8, true));
        steps.add(new Step("fxs_omen_token", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:o_token")); }, 4, true));
        steps.add(new Step("fxs_omen_token_late", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:none")); }, 12, true));
        steps.add(new Step("fxs_omen_needles", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:o_needles")); }, 5, true));
        steps.add(new Step("fxs_omen_needles_stuck", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:none")); }, 8, true));
        steps.add(new Step("fxs_omen_domino", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:o_domino")); }, 4, true));
        steps.add(new Step("fxs_omen_still", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "O:o_still")); }, 4, true));
        steps.add(new Step("fxs_omen_ledger", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:o_ledger")); }, 8, true));
        steps.add(new Step("fxs_omen_ledger_slam", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:none")); }, 6, true));
        steps.add(new Step("fxs_omen_law", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "O:o_law")); }, 14, true));
        steps.add(new Step("fxs_omen_law_fp", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:none")); }, 4, true));
        steps.add(new Step("fxs_omen_cal_weight", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal0")); }, 5, true));
        steps.add(new Step("fxs_omen_cal_weight_hit", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal0")); }, 14, true));
        steps.add(new Step("fxs_omen_cal_hands", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal1")); }, 8, true));
        steps.add(new Step("fxs_omen_cal_vines", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal4")); }, 12, true));
        steps.add(new Step("fxs_omen_cal_fumble", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal5")); }, 8, true));
        steps.add(new Step("fxs_omen_cal_signpost", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal7")); }, 12, true));
        steps.add(new Step("fxs_omen_cal_cloud", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal11")); }, 10, true));
        steps.add(new Step("fxs_omen_cal_slab", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal12")); }, 3, true));
        steps.add(new Step("fxs_omen_cal_bell", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal14")); }, 14, true));
        steps.add(new Step("fxs_omen_cal_wind", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal15")); }, 5, true));
        steps.add(new Step("fxs_omen_cal_topple", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal16")); }, 5, true));
        steps.add(new Step("fxs_omen_cal_cat", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal17")); }, 12, true));
        steps.add(new Step("fxs_omen_cal_horseshoe", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal18")); }, 8, true));
        steps.add(new Step("fxs_omen_cal_snowball", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal19")); }, 5, true));
        steps.add(new Step("fxs_omen_cal_rebound", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal8")); }, 3, true));
        steps.add(new Step("fxs_omen_cal_straw", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:cal13")); }, 4, true));
        steps.add(new Step("fxs_omen_calamity_sign", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "O:calamity")); }, 8, true));
        steps.add(new Step("fxs_omen_clear", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "O:o_clear")); }, 4, true));
        steps.add(new Step("fxs_fuse_arm", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "Q:q_arm")); }, 8, true));
        steps.add(new Step("fxs_fuse_blast", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "Q:q_blast")); }, 3, true));
        steps.add(new Step("fxs_fuse_blast_smoke", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "Q:none")); }, 9, true));
        steps.add(new Step("fxs_fuse_seeker", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "Q:q_seeker")); }, 14, true));
        steps.add(new Step("fxs_fuse_bubble", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "Q:q_bubble")); }, 12, true));
        steps.add(new Step("fxs_fuse_contact", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "Q:q_contact")); }, 6, true));
        steps.add(new Step("fxs_fuse_contact_fp", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "Q:none")); }, 4, true));
        steps.add(new Step("fxs_fuse_chain", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "Q:q_chain")); }, 12, true));
        steps.add(new Step("fxs_fuse_tenant", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "Q:q_tenant")); }, 10, true));
        steps.add(new Step("fxs_fuse_loop", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "Q:q_loop")); }, 10, true));
        steps.add(new Step("fxs_fuse_burn", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "Q:q_burn")); }, 8, true));
        steps.add(new Step("fxs_fuse_clear", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "Q:q_clear")); }, 4, true));
        steps.add(new Step("fxs_fore_held", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "F:f_held")); }, 10, true));
        steps.add(new Step("fxs_fore_dodge", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "F:f_dodge")); }, 4, true));
        steps.add(new Step("fxs_fore_step", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "F:f_step")); }, 5, true));
        steps.add(new Step("fxs_fore_eye", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "F:f_eye")); }, 10, true));
        steps.add(new Step("fxs_fore_punish", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "F:f_punish")); }, 3, true));
        steps.add(new Step("fxs_fore_rewind", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "F:f_rewind")); }, 8, true));
        steps.add(new Step("fxs_fore_foretold", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "F:f_foretold")); }, 20, true));
        steps.add(new Step("fxs_fore_moment", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "F:f_moment")); }, 4, true));
        steps.add(new Step("fxs_fore_seen", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "F:f_seen")); }, 12, true));
        steps.add(new Step("fxs_fore_rewrite", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "F:f_rewrite")); }, 10, true));
        steps.add(new Step("fxs_fore_thread", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "F:f_thread")); }, 8, true));
        steps.add(new Step("fxs_fore_lunge", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "F:f_lunge")); }, 6, true));
        steps.add(new Step("fxs_fore_clear", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "F:f_clear")); }, 4, true));
        steps.add(new Step("fxs_bd_cut", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "B:b_cut")); }, 3, true));
        steps.add(new Step("fxs_bd_tear", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "B:b_tear")); }, 6, true));
        steps.add(new Step("fxs_bd_stir", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "B:b_stir")); }, 5, true));
        steps.add(new Step("fxs_bd_mark", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "B:b_mark")); }, 8, true));
        steps.add(new Step("fxs_bd_salt", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "B:b_salt")); }, 8, true));
        steps.add(new Step("fxs_bd_possessed", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "B:b_possessed")); }, 10, true));
        steps.add(new Step("fxs_bd_clear", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "B:b_clear")); }, 4, true));
        steps.add(new Step("fxs_ring_parasite", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); GrimoireFloatRenderer.openBook(mc.player.getId()); onServer(p -> UiShotsServer.showcase(p, "p:none")); }, 10, true));
        steps.add(new Step("fxs_ring_hunger", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); GrimoireFloatRenderer.openBook(mc.player.getId()); onServer(p -> UiShotsServer.showcase(p, "H:none")); }, 10, true));
        steps.add(new Step("fxs_ring_twins", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); GrimoireFloatRenderer.openBook(mc.player.getId()); onServer(p -> UiShotsServer.showcase(p, "T:none")); }, 10, true));
        steps.add(new Step("fxs_ring_architect", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); GrimoireFloatRenderer.openBook(mc.player.getId()); onServer(p -> UiShotsServer.showcase(p, "A:none")); }, 10, true));
        steps.add(new Step("fxs_ring_meridian", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); GrimoireFloatRenderer.openBook(mc.player.getId()); onServer(p -> UiShotsServer.showcase(p, "M:none")); }, 10, true));
        steps.add(new Step("fxs_ring_omen", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); GrimoireFloatRenderer.openBook(mc.player.getId()); onServer(p -> UiShotsServer.showcase(p, "O:none")); }, 10, true));
        steps.add(new Step("fxs_ring_bound", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); GrimoireFloatRenderer.openBook(mc.player.getId()); onServer(p -> UiShotsServer.showcase(p, "B:none")); }, 10, true));
        steps.add(new Step("fxs_ring_vector", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); GrimoireFloatRenderer.openBook(mc.player.getId()); onServer(p -> UiShotsServer.showcase(p, "X:none")); }, 10, true));
        steps.add(new Step("fxs_ring_fuse", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); GrimoireFloatRenderer.openBook(mc.player.getId()); onServer(p -> UiShotsServer.showcase(p, "Q:none")); }, 10, true));
        steps.add(new Step("fxs_ring_foreseen", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); GrimoireFloatRenderer.openBook(mc.player.getId()); onServer(p -> UiShotsServer.showcase(p, "F:none")); }, 10, true));
        steps.add(new Step("fxs_bd_flurry", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "B:flurry")); }, 8, true));
        steps.add(new Step("fxs_bd_flurry_end", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "B:none")); }, 12, true));
        steps.add(new Step("fxs_bd_reach", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "B:reach")); }, 4, true));
        steps.add(new Step("fxs_seraph", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "B:seraph")); }, 10, true));
        steps.add(new Step("fxs_seraph_feathers", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "B:feathers")); }, 8, true));
        steps.add(new Step("fxs_seraph_cleave", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "B:cleave")); }, 4, true));
        steps.add(new Step("fxs_seraph_lance", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "B:lance")); }, 6, true));
        steps.add(new Step("fxs_seraph_verdict", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "B:verdict")); }, 20, true));
        steps.add(new Step("fxs_seraph_descent", () -> { mc.setScreen(null); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); onServer(p -> UiShotsServer.showcase(p, "B:descent")); }, 16, true));
        steps.add(new Step("fxs_clear", () -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.showcase(p, "clear")); }, 4, true));
        steps.add(new Step("hud_hidden", () -> TrackerMode.set(2), 10, true));
        // the Grimoire Tower (tools/grimoire_tower.py): outside, the hall with its turning grimoires, the ladder, from above
        steps.add(new Step("twr_outside", () -> { mc.setScreen(null); mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); onServer(p -> UiShotsServer.tower(p, "place")); }, 40, true));
        steps.add(new Step("twr_hall", () -> onServer(p -> UiShotsServer.tower(p, "hall")), 30, true));
        steps.add(new Step("twr_hall_later", () -> {}, 20, true));   // the books have moved
        steps.add(new Step("twr_ladder", () -> onServer(p -> UiShotsServer.tower(p, "ladder")), 20, true));
        steps.add(new Step("twr_back", () -> onServer(p -> UiShotsServer.tower(p, "back")), 10, true));
    }

    private static void writeTests(String extra) {
        Minecraft mc = Minecraft.getInstance();
        List<String> res = new ArrayList<>(com.ironspellgrimoire.server.test.GameTests.results);
        if (extra != null) res.add(extra);
        long f = res.stream().filter(l -> l.startsWith("FAIL") || l.startsWith("CRASH")).count(), w = res.stream().filter(l -> l.startsWith("WARN")).count(),
                ps = res.stream().filter(l -> l.startsWith("PASS")).count();
        List<String> lines = new ArrayList<>();
        lines.add("Iron Spell Grimoire - game tests: " + ps + " passed, " + f + " failed, " + w + " warning(s)");
        lines.addAll(res);
        try { Files.write(mc.gameDirectory.toPath().resolve("isg_gametests_report.txt"), lines, StandardCharsets.UTF_8); } catch (IOException ignored) {}
        phase = 6;
        mc.stop();
    }

    // ------------------------------------------------------------------ skipping what hasn't changed (server/ClassKey)
    private static String stepKey;
    private static com.ironspellgrimoire.server.test.ClassKey.Cache cacheObj;
    private static final String HARNESS = com.ironspellgrimoire.server.test.ClassKey.single(UiShots.class) + com.ironspellgrimoire.server.test.ClassKey.single(LayoutCheck.class);
    private static com.ironspellgrimoire.server.test.ClassKey.Cache cache() {
        if (cacheObj == null) cacheObj = new com.ironspellgrimoire.server.test.ClassKey.Cache(Minecraft.getInstance().gameDirectory.toPath().resolve("isg_ui_cache.txt"));
        return cacheObj;
    }

    /** The code each picture depends on (null: always taken - the steps that set things up). */
    private static Class<?>[] rootsFor(String step) {
        if (step.equals("star_forge")) return new Class<?>[]{StarForgeScreen.class, com.ironspellgrimoire.server.progression.StarForge.class};
        if (step.startsWith("sky_")) return new Class<?>[]{SkyBladeFx.class, com.ironspellgrimoire.item.SkyBladeItem.class, com.ironspellgrimoire.server.grimoire.SkyBlades.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("stl_") || step.startsWith("gale_") || step.startsWith("twin_") || step.startsWith("star_"))
            return new Class<?>[]{StellarClient.class, StarFxClient.class, GaleFormClient.class, StarDoubleRenderer.class, com.ironspellgrimoire.server.stellar.Stars.class, com.ironspellgrimoire.server.stellar.StarForm.class, com.ironspellgrimoire.server.stellar.StarPages.class,
                    com.ironspellgrimoire.server.stellar.StellarSide.class, com.ironspellgrimoire.server.stellar.TwinSky.class, com.ironspellgrimoire.server.stellar.StellarCombos.class, com.ironspellgrimoire.server.grimoire.GaleForm.class, com.ironspellgrimoire.server.grimoire.WindFx.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("rfx_") || step.startsWith("rpt_") || (step.startsWith("rift_") && !step.startsWith("rift_crack")))
            return new Class<?>[]{RiftMap.class, RiftMarkerClient.class, RiftCrackClient.class, RiftAtmosphere.class, RiftLordRenderer.class, ExamBossRenderer.class, ExamBossFx.class,
                    com.ironspellgrimoire.server.rift.Rifts.class, com.ironspellgrimoire.server.rift.RiftBuilder.class, com.ironspellgrimoire.server.rift.RiftFx.class, com.ironspellgrimoire.server.boss.ExamBossAI.class, com.ironspellgrimoire.server.boss.RiftLordAI.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        for (String c : STORY4) if (step.startsWith(c))
            return new Class<?>[]{StoryClient.class, DialogueScreen.class, JournalScreen.class, RivalRenderer.class, StarbornClient.class, MawClient.class, com.ironspellgrimoire.server.story.Story.class,
                    com.ironspellgrimoire.server.story.StoryArc4.class, com.ironspellgrimoire.server.story.StoryStage.class, com.ironspellgrimoire.server.story.StoryStage4.class, com.ironspellgrimoire.server.story.Brand.class, com.ironspellgrimoire.server.story.StarBrand.class, com.ironspellgrimoire.server.story.StarResonance.class,
                    com.ironspellgrimoire.server.boss.MawAI.class, com.ironspellgrimoire.entity.StarlessMaw.class, com.ironspellgrimoire.entity.Reacher.class, com.ironspellgrimoire.entity.StoryNpc.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("par_")) return new Class<?>[]{ParasiteClient.class, ParasiteArms.class, ParasiteWheel.class, BeastFxClient.class, com.ironspellgrimoire.server.grimoire.ParasiteFx.class, com.ironspellgrimoire.server.grimoire.ParasiteMoves.class,
                com.ironspellgrimoire.server.grimoire.ParasiteExtras.class, com.ironspellgrimoire.server.grimoire.ParasiteNest.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("hb_")) return new Class<?>[]{HungerClient.class, BeastFxClient.class, BeastRenderer.class, com.ironspellgrimoire.server.grimoire.HungerFx.class, com.ironspellgrimoire.server.grimoire.BeastFx.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("tw_")) return new Class<?>[]{TwinsClient.class, TwinsMasks.class, TwinsScreen.class, TwinsWheel.class, com.ironspellgrimoire.server.grimoire.TwinsFx.class, com.ironspellgrimoire.server.grimoire.TwinsArts.class, com.ironspellgrimoire.server.grimoire.TwinsTrial.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("ar_")) return new Class<?>[]{FortressClient.class, FortressHud.class, FortressScreen.class, FortressWheel.class, FortressRenderers.class, FortressAmbience.class,
                com.ironspellgrimoire.server.world.FortressSpells.class, com.ironspellgrimoire.server.world.FortressFx.class, com.ironspellgrimoire.server.world.FortressSiege.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("book_")) return new Class<?>[]{GrimoireBookScreen.class};
        if (step.startsWith("board_")) return new Class<?>[]{BoardScreen.class, com.ironspellgrimoire.server.world.Boards.class};
        if (step.startsWith("hud_")) return new Class<?>[]{BountyHud.class, QuestHud.class, WorldBossHud.class, RiftMap.class, BroomHud.class, ModeHudOverlay.class, RaidBanner.class, TrackerMode.class};
        if (step.startsWith("ar_")) return new Class<?>[]{FortressScreen.class, FortressWheel.class, FortressHud.class, FortressClient.class, FortressRenderers.class, com.ironspellgrimoire.server.world.FortressFx.class, com.ironspellgrimoire.server.world.FortressSiege.class, com.ironspellgrimoire.server.world.FortressSpells.class};
        if (step.startsWith("dante_")) return new Class<?>[]{DanteCloakLayer.class, BossRenderer.class};
        if (step.startsWith("mer_")) return new Class<?>[]{MeridianClient.class, com.ironspellgrimoire.server.grimoire.MeridianFx.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("bd_")) return new Class<?>[]{BookTreeScreen.class, BookTreeWheel.class, BookTreeClient.class, Shapes.class, BoundClient.class, com.ironspellgrimoire.server.grimoire.BoundFx.class, com.ironspellgrimoire.server.progression.BookTree.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("tr_")) return new Class<?>[]{BookTreeScreen.class, BookTreeWheel.class, BookTreeClient.class, Shapes.class, ForeseenDoubleRenderer.class, com.ironspellgrimoire.server.progression.BookTree.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("om_")) return new Class<?>[]{OmenClient.class, OmenAfterimageRenderer.class, com.ironspellgrimoire.server.grimoire.OmenFx.class, com.ironspellgrimoire.entity.OmenAfterimage.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("rv_")) return new Class<?>[]{RivalRenderer.class, RivalClient.class, CodexScreen.class, com.ironspellgrimoire.server.world.Rivals.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        Class<?>[] shared = {GrimoireWheel.class, GrimoireBookScreen.class, ManaBarHud.class, ModeHudOverlay.class, FxBase.class, GravityFxClient.class, FxBooks.class, FxBookAuras.class, GrimoireFloatRenderer.class};
        String[][] books = {{"grav_", "Gravity"}, {"snd_", "Sound"}, {"ink_", "Ink"}, {"err_", "Error"}, {"tre_", "Treasure"}, {"chn_", "Chain"}, {"hun_", "Hunter"},
                {"voi_", "Void"}, {"gam_", "Gambler"}, {"tar_", "Tarot"}, {"aby_", "Abyss"}, {"mec_", "Mech"}, {"wea_", "Weather"}, {"ovd_", "Overdrive"}, {"shd_", "Shadow"}};
        for (String[] b : books) if (step.startsWith(b[0])) {   // each book's pictures depend on its own two classes and the shared drawing code
            try {
                Class<?>[] r = java.util.Arrays.copyOf(shared, shared.length + 2);
                r[shared.length] = Class.forName("com.ironspellgrimoire.server.grimoire." + b[1] + "Fx");
                r[shared.length + 1] = Class.forName("com.ironspellgrimoire.client." + b[1] + "FxClient");
                return r;
            } catch (ClassNotFoundException ex) { return null; }
        }
        if (step.startsWith("blood_") || step.startsWith("ice_")) return new Class<?>[]{com.ironspellgrimoire.server.grimoire.BloodFx.class, BloodFxClient.class, AuraOutlineLayer.class, IceFxClient.class, BloodHud.class, GrimoireWheel.class, GrimoireBookScreen.class, ManaBarHud.class, ModeHudOverlay.class};
        if (step.startsWith("fpcal_")) return null;
        if (step.startsWith("bk_") || step.startsWith("dk_")) return new Class<?>[]{BookTreeScreen.class, BookTreeWheel.class, BookTreeClient.class, EdgeParticles.class, com.ironspellgrimoire.server.progression.EdgeTrees.class, com.ironspellgrimoire.server.progression.BookTree.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("bt_")) return new Class<?>[]{BookTreeScreen.class, BookTreeWheel.class, BookTreeClient.class, SlashFxClient.class, TreasureFxClient.class, com.ironspellgrimoire.server.progression.BladeTrees.class, com.ironspellgrimoire.server.grimoire.SlashFx.class, com.ironspellgrimoire.server.grimoire.TreasureFx.class, com.ironspellgrimoire.server.progression.BookTree.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("od_") || step.startsWith("wx_")) return new Class<?>[]{BookTreeScreen.class, BookTreeWheel.class, BookTreeClient.class, EdgeParticles.class, com.ironspellgrimoire.server.progression.DriveTrees.class, com.ironspellgrimoire.server.progression.BookTree.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("wd_") || step.startsWith("mr_")) return new Class<?>[]{BookTreeScreen.class, BookTreeWheel.class, BookTreeClient.class, EdgeParticles.class, com.ironspellgrimoire.server.progression.SkyTrees.class, com.ironspellgrimoire.server.grimoire.WindFx.class, com.ironspellgrimoire.server.progression.BookTree.class, com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("gw_")) return new Class<?>[]{GrimoireWheel.class, ManaBarHud.class};
        if (step.startsWith("rift_crack")) return new Class<?>[]{RiftCrackClient.class, FxRenderer.class};
        if (step.startsWith("hands_")) return new Class<?>[]{com.ironspellgrimoire.server.test.UiShotsServer.class, RivalRenderer.class, BossRenderer.class, MageRenderer.class};
        if (step.startsWith("pose_")) return new Class<?>[]{com.ironspellgrimoire.server.test.UiShotsServer.class};
        if (step.startsWith("fxs_")) return new Class<?>[]{com.ironspellgrimoire.server.test.UiShotsServer.class, com.ironspellgrimoire.server.fx.HitFx.class, com.ironspellgrimoire.server.grimoire.VectorFx.class, com.ironspellgrimoire.server.grimoire.OmenFx.class,
                com.ironspellgrimoire.server.grimoire.BoundFx.class, com.ironspellgrimoire.server.grimoire.SeraphFx.class, OmenClient.class, BoundClient.class, FxRenderer.class, PixelFx.class,
                com.ironspellgrimoire.server.grimoire.MeridianFx.class, MeridianFxClient.class, VectorFxClient.class, OmenFxClient.class, CalamityScenes.class, FuseFxClient.class, com.ironspellgrimoire.server.grimoire.FuseFx.class, ForeseenFxClient.class, BoundFxClient.class, com.ironspellgrimoire.server.grimoire.ForeseenFx.class};
        if (step.startsWith("arch_")) return new Class<?>[]{com.ironspellgrimoire.server.world.FortressSpells.class, com.ironspellgrimoire.server.test.UiShotsServer.class, FxRenderer.class, PixelFx.class};
        if (step.startsWith("story3_")) return new Class<?>[]{StoryClient.class, DialogueScreen.class, JournalScreen.class, RivalRenderer.class, com.ironspellgrimoire.server.story.Story.class,
                com.ironspellgrimoire.server.story.StoryArc3.class, com.ironspellgrimoire.server.story.StoryStage.class, com.ironspellgrimoire.server.story.StoryStage3.class, com.ironspellgrimoire.entity.StoryNpc.class,
                com.ironspellgrimoire.entity.MotherBelow.class, com.ironspellgrimoire.server.boss.MotherAI.class, com.ironspellgrimoire.entity.Militia.class};
        if (step.startsWith("story2_")) return new Class<?>[]{StoryClient.class, DialogueScreen.class, RivalRenderer.class, com.ironspellgrimoire.server.story.Story.class,
                com.ironspellgrimoire.server.story.StoryArc2.class, com.ironspellgrimoire.server.story.StoryStage.class, com.ironspellgrimoire.server.story.StoryStage2.class, com.ironspellgrimoire.entity.StoryNpc.class};
        if (step.startsWith("story_")) return new Class<?>[]{StoryClient.class, DialogueScreen.class, JournalScreen.class, RivalRenderer.class, com.ironspellgrimoire.server.story.Story.class,
                com.ironspellgrimoire.server.story.StoryArc1.class, com.ironspellgrimoire.server.story.StoryStage.class, com.ironspellgrimoire.entity.StoryNpc.class};
        return switch (step) {
            case "star_forge" -> new Class<?>[]{StarForgeScreen.class, com.ironspellgrimoire.server.progression.StarForge.class};
            case "altar" -> new Class<?>[]{AltarScreen.class, com.ironspellgrimoire.server.core.AltarMenu.class};
            case "waypoints" -> new Class<?>[]{WaypointScreen.class, com.ironspellgrimoire.server.world.Waypoints.class};
            case "codex", "codex_book", "codex_rules", "codex_yours" -> new Class<?>[]{CodexScreen.class};
            case "lad_board", "lad_codex", "lad_codex_log", "lad_clear" -> new Class<?>[]{CodexScreen.class, BoardScreen.class, com.ironspellgrimoire.server.world.Boards.class, com.ironspellgrimoire.server.boss.BossLadder.class, BossLogClient.class};
            case "folk_a", "folk_b", "folk_c", "folk_d", "twins", "star", "sovereign_ashen", "folk_clear" -> new Class<?>[]{RivalRenderer.class, com.ironspellgrimoire.entity.WildFolk.class, com.ironspellgrimoire.server.boss.WildFolkAI.class};
            case "el_mobs", "el_codex", "el_clear" -> new Class<?>[]{EliteClient.class, EliteRenderers.class, CodexScreen.class, com.ironspellgrimoire.server.world.EliteMobs.class, com.ironspellgrimoire.server.world.EliteTraits.class};
            default -> null;
        };
    }

    /** Textures and models a book's pictures show besides its code (a change to them must re-take the pictures). */
    private static final String[][] ASSETS = {
            {"shd_", "geo/shadow_knight.geo.json", "textures/geo/shadow_knight.png", "animations/shadow_knight.animation.json", "textures/geo/shadow_knight_living.png",
                    "geo/shadow_ravener.geo.json", "textures/geo/shadow_ravener.png", "animations/shadow_ravener.animation.json", "textures/geo/shadow_ravener_living.png",
                    "geo/mantle_helm.geo.json", "geo/mantle_chest.geo.json", "geo/mantle_arm.geo.json", "geo/mantle_leg.geo.json", "textures/item/nightfang.png", "models/item/nightfang_3d.json",
                    "models/item/duskglass_kris.json", "geo/item/dragon_fang.geo.json", "textures/item/dragon_fang.png", "models/item/gilded_thorn.obj", "textures/item/gilded_thorn.png", "models/item/bloodrend.obj", "textures/item/bloodrend.png", "models/item/rosewrath.obj", "textures/item/rosewrath.png", "models/item/frostwing.obj", "textures/item/frostwing.png"},
            {"sky_", "models/item/zephyr_edge_3d.json", "models/item/meridian_spike_3d.json", "models/item/twin_sky_blade_3d.json",
                    "textures/item/zephyr_edge.png", "textures/item/meridian_spike.png", "textures/item/twin_sky_blade.png"},
            {"story4_", "textures/entity/story_ilsa.png", "textures/entity/story_ilsa_light.png", "textures/entity/story_corvin.png"},
            {"pose_", "models/item/demon_katana.obj", "models/item/demon_katana.json", "models/item/heartline_3d.json"},
            {"bd_", "textures/item/rivals.png", "models/item/demon_katana.obj", "models/item/demon_katana.json", "models/item/bound_wing.obj", "models/item/seraph_halo.obj"},
            {"ovd_", "textures/item/heartline.png", "textures/item/heartline_icon.png", "models/item/heartline.json", "models/item/heartline_3d.json"},
            // the gear the families, the Twins and ASHFALL's people hold is on the rivals' sheet; their skins are their own
            {"folk_", "textures/item/rivals.png", "models/item/rival_bog_club.obj", "models/item/rival_hooked_blade.obj"},
            {"twins", "textures/item/rivals.png", "models/item/rival_tower_shield.obj", "models/item/rival_iron_greatsword.obj"},
            {"story3_", "textures/item/rivals.png", "textures/entity/story_mother.png", "textures/entity/story_maren.png", "textures/entity/story_sedge.png", "textures/entity/story_militia.png",
                    "models/item/rival_mother_crown.obj", "models/item/rival_mother_limbs.obj", "models/item/rival_boar_spear.obj", "models/item/rival_pitchfork.obj"},
            {"story2_", "textures/item/rivals.png", "textures/entity/story_vey.png", "textures/entity/story_warden.png", "textures/entity/story_tamsin.png",
                    "models/item/rival_ledger_staff.obj", "models/item/rival_warden_halberd.obj", "models/item/rival_tamsin_wand.obj"},
            {"story_", "textures/item/rivals.png", "textures/entity/story_corvin.png", "textures/entity/story_sallow.png", "textures/entity/story_penitent.png", "textures/entity/story_ilsa.png",
                    "models/item/rival_knight_longsword.obj", "models/item/rival_brand_knife.obj", "models/item/rival_rust_sickle.obj", "models/item/rival_reliquary.obj"}};

    private static String assetsKey(String step) {
        long h = 1125899906842597L;
        for (String[] a : ASSETS) if (step.startsWith(a[0])) for (int i = 1; i < a.length; i++) {
            try (var in = UiShots.class.getResourceAsStream("/assets/iron_spell_grimoire/" + a[i])) {
                if (in == null) { h = 31 * h + i; continue; }
                for (byte x : in.readAllBytes()) h = 31 * h + x;
            } catch (IOException ex) { h = 31 * h - i; }
        }
        return Long.toHexString(h);
    }

    // ------------------------------------------------------------------ running less when less is needed
    /** Story chapters 4-6 and the Brand's looks are one chain: they run (or are skipped) together. */
    private static final String[] STORY4 = {"story4_", "res_", "kin_", "story5_", "story6_"};
    /** What a group of steps needs run before it (its setup): filtering or re-taking a group brings these along. */
    private static final String[][] DEPS = {{"story2_", "story_"}, {"story3_", "story_"}, {"story4_", "story_"}, {"res_", "story_", "story4_"}, {"kin_", "story_", "story4_"},
            {"story5_", "story_", "story4_"}, {"story6_", "story_", "story4_"}, {"rpt_", "rfx_"}};
    private static final java.util.Set<String> FORCED = new java.util.HashSet<>();
    private static boolean filtered;

    /** -Disg.only=prefix,prefix (tools/ci/check.sh ui <prefixes>): only those pictures (and what they need), always re-taken. */
    private static void only() {
        String o = System.getProperty("isg.only", "").trim();
        if (o.isEmpty()) return;
        List<String> pre = new ArrayList<>();
        for (String x : o.split(",")) if (!x.isBlank()) pre.add(x.trim());
        for (String x : new ArrayList<>(pre)) for (String[] d : DEPS) if (x.startsWith(d[0]) || d[0].startsWith(x)) for (int i = 1; i < d.length; i++) if (!pre.contains(d[i])) pre.add(d[i]);
        steps.removeIf(s -> !s.name().equals("setup") && pre.stream().noneMatch(x -> s.name().startsWith(x)));
        for (Step s : steps) FORCED.add(s.name());
        filtered = true;
        report.add("filter | NOTE | only " + String.join(", ", pre) + " (" + steps.size() + " steps)");
    }

    /** A group re-taken brings its setup groups along (so a later chapter never runs without the one that sets it up). */
    private static void decide() {
        java.util.Set<String> running = new java.util.HashSet<>();
        for (Step s : steps) if (!unchangedRaw(s.name())) for (String[] d : DEPS) if (s.name().startsWith(d[0])) running.add(d[0]);
        for (String[] chain : new String[][]{STORY4}) for (Step s : steps) for (String c : chain) if (s.name().startsWith(c) && !unchangedRaw(s.name())) running.addAll(java.util.List.of(chain));
        java.util.Set<String> need = new java.util.HashSet<>();
        for (String[] d : DEPS) if (running.contains(d[0])) for (int i = 1; i < d.length; i++) need.add(d[i]);
        need.addAll(running);
        for (Step s : steps) for (String n : need) if (s.name().startsWith(n)) FORCED.add(s.name());
    }

    private static boolean unchangedRaw(String name) {
        Class<?>[] roots = rootsFor(name);
        if (roots == null) return false;
        return cache().unchanged(name, com.ironspellgrimoire.server.test.ClassKey.of(name + "|" + HARNESS + "|" + assetsKey(name), roots));
    }

    /** Skipped this time: unchanged since it passed, and not needed by anything that runs. */
    private static boolean skip(String name) { return !FORCED.contains(name) && unchangedRaw(name); }

    /** A share of the pictures for this job ("i/n", -Disg.shard: the CI splits them over parallel jobs). Everything up to
     *  the first book's pictures goes together (it sets things up for what follows); after that each group of pictures
     *  (the steps sharing a name before the first "_") goes whole to one job. Groups are shared by how much of them will
     *  really be taken (unchanged ones are skipped), the biggest first, each to the job with the least so far. Every job
     *  also does "setup". */
    private static void shard() {
        String sh = System.getProperty("isg.shard", "");
        if (!sh.matches("\\d+/\\d+")) return;
        int si = Integer.parseInt(sh.split("/")[0]), sn = Math.max(1, Integer.parseInt(sh.split("/")[1]));
        if (sn <= 1) return;
        List<List<Step>> groups = new ArrayList<>();
        String last = null;
        boolean opening = true;
        for (Step s : steps) {
            String g = s.name().contains("_") ? s.name().substring(0, s.name().indexOf('_')) : s.name();
            if (s.name().equals("blood_gauge")) opening = false;
            if (groups.isEmpty() || (!opening && !g.equals(last))) groups.add(new ArrayList<>());
            groups.get(groups.size() - 1).add(s);
            last = g;
        }
        long[] cost = new long[groups.size()];
        for (int i = 0; i < groups.size(); i++) for (Step s : groups.get(i)) {
            cost[i] += skip(s.name()) ? 1 : s.delay() + 30;   // (+ the pictures at each scale)
        }
        Integer[] order = new Integer[groups.size()];
        for (int i = 0; i < order.length; i++) order[i] = i;
        java.util.Arrays.sort(order, (a, b) -> Long.compare(cost[b], cost[a]));
        long[] load = new long[sn];
        boolean[] mine = new boolean[groups.size()];
        for (int gi : order) {
            int best = 0;
            for (int j = 1; j < sn; j++) if (load[j] < load[best]) best = j;
            load[best] += cost[gi];
            mine[gi] = best == si;
        }
        Step setup = steps.get(0);
        steps.clear();
        if (!mine[0]) steps.add(setup);
        for (int i = 0; i < groups.size(); i++) if (mine[i]) steps.addAll(groups.get(i));
    }

    private static void finish() {
        Minecraft mc = Minecraft.getInstance();
        Path out = mc.gameDirectory.toPath().resolve("isg_uishots_report.txt");
        List<String> lines = new ArrayList<>();
        long problems = report.stream().filter(l -> !l.contains("| SKIP |") && !l.contains("| NOTE |")).count();   // a skipped picture isn't a problem
        lines.add("Iron Spell Grimoire - automatic UI check: " + steps.size() + " steps, " + problems + " problem(s)");
        lines.addAll(report);
        if (filtered) { java.util.Set<String> ran = new java.util.HashSet<>(); for (Step s : steps) ran.add(s.name()); cache().carry(ran); }
        cache().save();
        try { Files.write(out, lines, StandardCharsets.UTF_8); } catch (IOException ignored) {}
        mc.stop();
    }

    // ------------------------------------------------------------------ the clock
    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        if (!TESTS && ticks > 20 * 60 * 15) { report.add("run | gave up after 15 minutes at step " + index); finish(); return; }
        if (TESTS && ticks > 20 * 60 * 48 && phase < 6) { writeTests("CRASH | run | gave up after 48 minutes at test " + com.ironspellgrimoire.server.test.GameTests.progress()); return; }
        if (phase == 0) {   // wait for the title screen (or the first-launch screens), then make the world
            if (mc.getOverlay() != null || mc.screen == null || mc.level != null) return;
            if (!(mc.screen instanceof TitleScreen) && !mc.screen.getClass().getSimpleName().contains("Onboarding")) return;
            phase = 1;
            mc.options.onboardAccessibility = false;
            LevelSettings ls = new LevelSettings("isg_uishots_" + System.currentTimeMillis(), GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                    new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel(ls.levelName(), ls, new WorldOptions(1234L, false, false),
                    reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (phase == 1) {   // in the world: let it settle
            if (mc.player == null || mc.level == null || mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen)) {
                if (mc.player != null && mc.screen != null && ticks % 40 == 0) mc.setScreen(null);   // a leftover "loading" screen
                return;
            }
            if (++wait < 100) return;
            wait = 0;
            if (TESTS) { phase = 5; onServer(com.ironspellgrimoire.server.test.GameTests::start); return; }
            phase = 2; plan(); only(); decide(); shard();
            return;
        }
        if (phase == 5) {   // the game tests (server/GameTests) run on the server; wait for them
            var server = mc.getSingleplayerServer();
            if (ticks % 400 == 0) System.out.println("[isg game tests] " + com.ironspellgrimoire.server.test.GameTests.progress());
            if (server == null || !server.isRunning()) { writeTests("CRASH | run | the game's server stopped at test " + com.ironspellgrimoire.server.test.GameTests.progress() + " - see latest.log"); return; }
            if (com.ironspellgrimoire.server.test.GameTests.done) writeTests(null);
            return;
        }
        if (phase != 2) return;
        if (shot >= 0) {   // photographing the current step at each scale
            if (shotDue) return;
            if (--waitShot > 0) return;
            shotDue = true;
            return;
        }
        if (index >= steps.size()) { phase = 3; finish(); return; }
        Step s = steps.get(index);
        if (wait == 0) {
            Class<?>[] roots = rootsFor(s.name());   // passed before and nothing it shows has changed: keep the old pictures
            stepKey = roots == null ? null : com.ironspellgrimoire.server.test.ClassKey.of(s.name() + "|" + HARNESS + "|" + assetsKey(s.name()), roots);
            if (stepKey != null && skip(s.name())) {
                report.add(s.name() + " | SKIP | unchanged since it passed");
                cache().passed(s.name(), stepKey);
                index++;
                return;
            }
            try { s.action().run(); } catch (Throwable t) { report.add(s.name() + " | failed to set up: " + t); }
        }
        if (++wait < s.delay()) return;
        wait = 0;
        if (s.name().equals("setup") || s.name().equals("take_hunt_and_quest")) { index++; return; }
        Screen sc = mc.screen;
        if (!s.hud() && sc == null) { report.add(s.name() + " | the menu didn't open"); index++; return; }
        List<String> issues = LayoutCheck.audit(s.hud() ? null : sc);
        for (String issue : issues) report.add(s.name() + " | " + issue);
        if (issues.isEmpty() && stepKey != null) cache().passed(s.name(), stepKey);
        shot = 0; scale(SHOT_SCALES[0]); waitShot = 4;
    }

    private static void scale(int s) {
        Minecraft mc = Minecraft.getInstance();
        mc.options.guiScale().set(s);
        mc.resizeDisplay();
    }

    @SubscribeEvent
    public static void onRender(TickEvent.RenderTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END || !shotDue) return;
        shotDue = false;
        Minecraft mc = Minecraft.getInstance();
        Step s = steps.get(index);
        Screenshot.grab(mc.gameDirectory, "isg_" + s.name() + "_x" + SHOT_SCALES[shot] + ".png", mc.getMainRenderTarget(), c -> {});
        shot++;
        boolean worldOnly = mc.options.hideGui && mc.screen == null;   // nothing on screen changes with the GUI scale: one picture is enough
        if (shot < SHOT_SCALES.length && !worldOnly) { scale(SHOT_SCALES[shot]); waitShot = 4; }
        else { shot = -1; scale(2); index++; }
    }
}
