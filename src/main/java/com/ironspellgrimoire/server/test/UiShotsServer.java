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

import com.ironspellgrimoire.registry.AddonItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * The server half of the automatic screenshot run (client/UiShots): sets the test player up with a grimoire and some
 * progress, and opens each of the mod's menus for real, so the screens get real data. Only ever called by that run.
 */
public final class UiShotsServer {
    private UiShotsServer() {}

    /** A grimoire equipped (the one with the most spells), merit stars, Mana Cores, a few past hunts and quests. */
    public static void prepare(ServerPlayer p) {
        GrimoireMastery.Book best = null;
        for (GrimoireMastery.Book b : GrimoireMastery.BOOKS) if (best == null || b.unlocks().size() > best.unlocks().size()) best = b;
        if (best != null) {
            ItemStack book = new ItemStack(best.item().get());
            CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, book));
            p.getInventory().add(book.copy());
        }
        Bounties.addStars(p, 37);
        p.getInventory().add(new ItemStack(AddonItemRegistry.MANA_CORE.get(), 3));
        p.getInventory().add(new ItemStack(AddonItemRegistry.DEVIL_SHARD.get(), 2));
        Boards.log(p, Boards.BOUNTY, Boards.DONE, Bounties.NAMES[0], 7);
        Boards.log(p, Boards.BOUNTY, Boards.GAVE_UP, Bounties.NAMES[1], 0);
        Boards.log(p, Boards.BOUNTY, Boards.EXPIRED, Bounties.NAMES[Math.min(2, Bounties.NAMES.length - 1)], 0);
        Boards.log(p, Boards.QUEST, Boards.DONE, "Daily: " + Quests.TITLES[0], 2);
        Boards.log(p, Boards.QUEST, Boards.DONE, Quests.TITLES[1], 1);
    }

    public static void board(ServerPlayer p, int kind) { Boards.open(p, kind, p.blockPosition()); }
    /** Takes the first note on a board (so the HUD has a hunt and a quest to track). */
    public static void take(ServerPlayer p, int kind) { Boards.open(p, kind, p.blockPosition()); Boards.pick(p, kind, 0); }
    public static void forge(ServerPlayer p) { StarForge.open(p); }
    /** The boss ladder for the pictures: a mage two tiers up with the Gate on offer, a streak, a few kills and best times. */
    public static void ladder(ServerPlayer p, String what) {
        if (what.equals("setup")) {
            BossLadder.testReset(p);
            BossLadder.testKill(p, 4, 2460, 2); BossLadder.testKill(p, 4, 1980, 2); BossLadder.testKill(p, 4, 1700, 1);
            BossLadder.testKill(p, 5, 3300, 3); BossLadder.testKill(p, 0, 4100, 1);
            BossLadder.data(p).putInt("streak", 3);
            BossLadder.fell(p, 0);
            p.getPersistentData().remove(Boards.KEY[Boards.BOUNTY]);
            p.getPersistentData().remove("isg_bounty"); p.getPersistentData().remove("isg_bounty_next");
            BossLadder.sync(p);
        } else if (what.equals("board")) {
            Boards.open(p, Boards.BOUNTY, p.blockPosition());
        } else {
            BossLadder.testReset(p);
            p.getPersistentData().remove(Boards.KEY[Boards.BOUNTY]);
            BossLadder.sync(p);
        }
    }
    public static void altar(ServerPlayer p) { AltarMenu.open(p, p.blockPosition()); }
    public static void waypoints(ServerPlayer p) { Waypoints.open(p); }
    public static ItemStack book(ServerPlayer p) {
        for (ItemStack s : p.getInventory().items) if (GrimoireMastery.bookOf(s) != null) return s;
        return ItemStack.EMPTY;
    }
    public static BlockPos at(ServerPlayer p) { return p.blockPosition(); }

    /** The Blood Grimoire's Scarlet Moon, on the test player (for the third-person pictures). */
    public static void scarletMoon(ServerPlayer p) {
        ItemStack book = new ItemStack(AddonItemRegistry.BLOOD_GRIMOIRE.get());
        CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, book));
        BloodFx.showGauge(p, BloodFx.MAX);
        BloodFx.scarletMoon(p, 10f);
    }
    /** The Gravity or Sound Grimoire equipped, and one of its spells cast where the player looks ("target" puts a still husk 6 ahead). */
    /** The shadow shots face the player the way the camera looks (+Z), so what the spells raise lands in view. */
    private static net.minecraft.world.phys.Vec3 beatenAt;

    /** For the screenshots: the exclusive shadow is not yet won, so it can be challenged again. */
    private static void freshChallenge(ServerPlayer p, int i) {
        ShadowArmy.list(p).removeIf(t -> ShadowArmy.EXCLUSIVES[i].equals(((net.minecraft.nbt.CompoundTag) t).getString("type")));
        ShadowArmy.root(p).remove("isg_shadow_beaten_" + i);
        ShadowArmy.recallAll(p);
    }

    private static void faceForward(ServerPlayer p) {
        p.setYRot(0); p.setYHeadRot(0); p.setYBodyRot(0); p.setXRot(0);
        p.connection.teleport(p.getX(), p.getY(), p.getZ(), 0, 0);
    }

    /** Elite mobs for the screenshots: a row of them in front of the player (no AI, so they hold still), a cursed chest
     *  and a rift; "clear" takes them away. */
    /** The wild families in a row, five at a time (a = the Mirefolk and Stonefolk's first two, b = the rest), facing the camera. */
    /** The Ironbound Twins side by side, facing the camera, the chain drawn taut between them. */
    public static void twins(ServerPlayer p) {
        folk(p, "none");
        ServerLevel sl = p.serverLevel();
        var h = com.ironspellgrimoire.registry.AddonEntities.TWIN_HALDRIC.get().create(sl); var o = com.ironspellgrimoire.registry.AddonEntities.TWIN_OSWIN.get().create(sl);
        if (h == null || o == null) return;
        h.moveTo(p.getX() - 5, p.getY(), p.getZ() + 9, 180, 0); o.moveTo(p.getX() + 5, p.getY(), p.getZ() + 9, 180, 0);
        for (var t : new com.ironspellgrimoire.entity.IronboundTwin[]{h, o}) { t.setYBodyRot(180); t.setYHeadRot(180); t.setNoAi(true); }
        h.partner = o.getUUID(); o.partner = h.getUUID();
        sl.addFreshEntity(h); sl.addFreshEntity(o);
        for (int i = 0; i < 6; i++) AstaFx.later(1 + i * 4, () -> BossFx.beam(sl, Fx.STEEL, h.position().add(0, 1.6, 0), o.position().add(0, 1.6, 0), 0.25f, 6));
    }

    /** A star coming down in front of the camera; it lands and its guardians gather. */
    public static void star(ServerPlayer p) {
        folk(p, "none");
        ServerLevel sl = p.serverLevel();
        var s = FallingStars.callDown(sl, p.position().add(0, 0, 10), false);
        if (s != null) s.setPos(s.getX(), s.groundY + 10, s.getZ());
    }

    /** The Cinder Sovereign in its second form's last stage (the Ashen Crown), standing still, a way off. */
    public static void ashen(ServerPlayer p) {
        folk(p, "none");
        ServerLevel sl = p.serverLevel();
        var b = com.ironspellgrimoire.registry.AddonEntities.CINDER_SOVEREIGN.get().create(sl);
        if (b == null) return;
        b.setAshen(true);
        b.setPhase(4);
        b.moveTo(p.getX(), p.getY(), p.getZ() + 30, 180, 0);
        b.setYBodyRot(180); b.setYHeadRot(180);
        b.setNoAi(true);
        sl.addFreshEntity(b);
    }

    /** ASHFALL: the Arc I cast standing in a row; Emberfall and the chapel (each party's own, in the Rift dimension); clearing up. */
    public static void story(ServerPlayer p, String what) {
        ServerLevel sl = p.serverLevel();
        switch (what) {
            case "cast" -> {
                folk(p, "none");
                p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
                faceForward(p);
                var types = java.util.List.of(com.ironspellgrimoire.registry.AddonEntities.STORY_CORVIN.get(), com.ironspellgrimoire.registry.AddonEntities.FATHER_SALLOW.get(),
                        com.ironspellgrimoire.registry.AddonEntities.PENITENT.get(), com.ironspellgrimoire.registry.AddonEntities.STORY_ILSA.get());
                double[] xs = {-4.8, -1.6, 1.6, 4.6};
                for (int i = 0; i < types.size(); i++) {
                    var m = (net.minecraft.world.entity.Mob) types.get(i).create(sl);
                    if (m == null) continue;
                    m.moveTo(p.getX() + xs[i], p.getY(), p.getZ() + 7, 180, 0);
                    m.setYBodyRot(180); m.setYHeadRot(180);
                    m.setNoAi(true);
                    m.getPersistentData().putBoolean("isg_ui_story", true);
                    sl.addFreshEntity(m);
                }
            }
            case "ember" -> {
                story(p, "clear");
                Story.testClear(p.server);
                Story.begin(p);
            }
            case "chapel" -> {
                Story.Party pt = Story.ensure(p);
                StoryArc1.toChapter(p.server, pt, 3);
                StoryArc1.enterChapel(p.server, pt, p);
                ServerLevel rift = StoryStage.rift(p.server);
                if (rift == null) return;
                StoryArc1.ensureNpc(rift, pt, com.ironspellgrimoire.registry.AddonEntities.STORY_CORVIN.get(), StoryStage.CHAPEL, StoryArc1.CORVIN_DOOR, 180);
                StoryArc1.ensureNpc(rift, pt, com.ironspellgrimoire.registry.AddonEntities.STORY_ILSA.get(), StoryStage.CHAPEL, new double[]{StoryStage.CAGES[0][0], 0, StoryStage.CAGES[0][1]}, 90);
                var b = com.ironspellgrimoire.registry.AddonEntities.FATHER_SALLOW.get().create(rift);
                if (b != null) {
                    var at = StoryStage.at(pt.id, StoryStage.CHAPEL, 0, 0, 30);
                    b.moveTo(at.x, at.y, at.z, 180, 0); b.setYBodyRot(180); b.setYHeadRot(180); b.setNoAi(true);
                    StoryArc1.tag(b, pt, StoryStage.CHAPEL);
                    rift.addFreshEntity(b);
                }
                p.teleportTo(rift, p.getX(), p.getY(), p.getZ() + 6, 0, 0);
            }
            case "cast2" -> {
                folk(p, "none");
                faceForward(p);
                var types = java.util.List.of(com.ironspellgrimoire.registry.AddonEntities.STORY_TAMSIN.get(), com.ironspellgrimoire.registry.AddonEntities.STORY_VEY.get(),
                        com.ironspellgrimoire.registry.AddonEntities.WARDEN.get());
                double[] xs = {-3.2, 0, 3.2};
                for (int i = 0; i < types.size(); i++) {
                    var m = (net.minecraft.world.entity.Mob) types.get(i).create(sl);
                    if (m == null) continue;
                    m.moveTo(p.getX() + xs[i], p.getY(), p.getZ() + 7, 180, 0);
                    m.setYBodyRot(180); m.setYHeadRot(180);
                    m.setNoAi(true);
                    m.getPersistentData().putBoolean("isg_ui_story", true);
                    sl.addFreshEntity(m);
                }
            }
            case "cast3", "mother" -> {
                folk(p, "none");
                faceForward(p);
                boolean mother = what.equals("mother");
                var types = mother ? java.util.List.<net.minecraft.world.entity.EntityType<?>>of(com.ironspellgrimoire.registry.AddonEntities.MOTHER_BELOW.get())
                        : java.util.List.<net.minecraft.world.entity.EntityType<?>>of(com.ironspellgrimoire.registry.AddonEntities.STORY_MAREN.get(), com.ironspellgrimoire.registry.AddonEntities.STORY_SEDGE.get(),
                        com.ironspellgrimoire.registry.AddonEntities.MILITIA.get(), com.ironspellgrimoire.registry.AddonEntities.STORY_REFUGEE.get());
                double[] xs = mother ? new double[]{0} : new double[]{-4.2, -1.4, 1.4, 4.2};
                for (int i = 0; i < types.size(); i++) {
                    var m = (net.minecraft.world.entity.Mob) types.get(i).create(sl);
                    if (m == null) continue;
                    m.moveTo(p.getX() + xs[i], p.getY(), p.getZ() + (mother ? 9 : 7), 180, 0);
                    m.setYBodyRot(180); m.setYHeadRot(180);
                    m.setNoAi(true);
                    m.getPersistentData().putBoolean("isg_ui_story", true);
                    sl.addFreshEntity(m);
                }
            }
            case "ashwick" -> {   // Arc III begins: the road to Ashwick
                story(p, "clear");
                Story.testClear(p.server);
                Story.Party pt = Story.ensure(p);
                StoryArc1.toChapter(p.server, pt, 5);
                Story.begin(p);
                StoryArc2.toChapter(p.server, pt, 7);
                Story.setBrand(p, 2); pt.brand = 2;
                Story.begin(p);
            }
            case "ashwick_look" -> {   // from the south gate, in over the village to the well
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                var at = StoryStage.at(pt.id, StoryStage.ASHWICK, 0, 1, 19);
                p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 180, 4);
            }
            case "fallen" -> {   // Arc IV begins: Lanternmere
                story(p, "clear");
                Story.testClear(p.server);
                Story.Party pt = Story.ensure(p);
                StoryArc1.toChapter(p.server, pt, 5);
                Story.begin(p);
                StoryArc2.toChapter(p.server, pt, 7);
                Story.begin(p);
                StoryArc3.toChapter(p.server, pt, 7);
                pt.set("hold");
                Story.setBrand(p, 2); pt.brand = 2;
                Story.begin(p);
            }
            case "lantern_look" -> {   // over the green to the scorches
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                var at = StoryStage.at(pt.id, StoryStage.LANTERN, 0, 14, 22);
                p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();   // held up there for the picture
                p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 180, 40);
            }
            case "crater" -> {
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                StoryArc4.toChapter(p.server, pt, 1);
                pt.step = 9;   // no waves, no scenes while the picture is taken
                var at = StoryStage.at(pt.id, StoryStage.CRATER, 8, 14, 30);
                StoryStage.enter(p, pt, StoryStage.CRATER, at, 165);
                p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
                p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 165, 28);
            }
            case "hill" -> {   // chapter 4: the Broken Hill from the south, up the path to the split top
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                StoryArc4.toChapter(p.server, pt, 3);
                pt.step = 9;   // no foes, no scenes while the pictures are taken
                var at = StoryStage.at(pt.id, StoryStage.HILL, 0, 12, 44);
                StoryStage.enter(p, pt, StoryStage.HILL, at, 180);
                p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
                p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 180, 14);
            }
            case "ilsa" -> {   // Ilsa, half made of light, on the hilltop
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                var at = StoryStage.at(pt.id, StoryStage.HILL, StoryStage4.HILL_ILSA[0] - 0.5, StoryStage4.HILL_ILSA[1] + 0.6, StoryStage4.HILL_ILSA[2] + 3.6);
                p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 180, 8);
                for (var n : StoryArc1.npcs(StoryStage.rift(p.server), pt, com.ironspellgrimoire.registry.AddonEntities.STORY_ILSA_LIGHT.get())) {   // she turns to you
                    n.setNoAi(true); n.setYRot(0); n.setYBodyRot(0); n.setYHeadRot(0);
                }
            }
            case "starborn" -> {   // Brand V lit on the hilltop: wings and halo; three foes to show the star moves on
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                if (!p.isCreative()) { p.getAbilities().mayfly = false; p.getAbilities().flying = false; p.onUpdateAbilities(); }
                pt.set("share");
                Story.setBrand(p, 5); pt.brand = 5;
                Brand.testReset(p); StarBrand.testReset(p);
                var at = StoryStage.at(pt.id, StoryStage.HILL, -6, 6, 12);   // off the crack
                var g = FxLib.ground(StoryStage.rift(p.server), at.x, at.y + 4, at.z, 16);
                if (g != null) at = g;
                p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 0, 10);   // facing down the hill for the front shot
                Brand.use(p);
                var rift = StoryStage.rift(p.server);
                for (int i = 0; i < 3; i++) {
                    var h = net.minecraft.world.entity.EntityType.HUSK.create(rift);
                    if (h == null) continue;
                    var ht = at.add((i - 1) * 3, 0, -5 - Math.abs(i - 1));
                    var hg = FxLib.ground(rift, ht.x, ht.y + 4, ht.z, 12);
                    if (hg != null) ht = hg;
                    h.moveTo(ht.x, ht.y, ht.z, 0, 0); h.setNoAi(true); h.setInvulnerable(true);
                    rift.addFreshEntity(h);
                }
            }
            case "move_fall" -> { p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), 180, 22); Brand.use(p); }
            case "move_const" -> { p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), 180, 10); Brand.use(p); }
            case "move_nova" -> Brand.use(p);
            case "hill_top" -> {   // the reworked hilltop: menhirs, lintels, the split, the scorched star
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                var at = StoryStage.at(pt.id, StoryStage.HILL, 9, 13, 14);
                p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
                p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 145, 28);
            }
            case "look2", "look3", "look4", "look5", "look6", "look7", "look8", "look9", "look10" -> {   // Resonance and Kindred Light, on the hill
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                int k = Integer.parseInt(what.substring(4));
                if (!p.isCreative()) { p.getAbilities().mayfly = false; p.getAbilities().flying = false; p.onUpdateAbilities(); }
                Story.setBrand(p, 5); pt.brand = 5;
                var at = StoryStage.at(pt.id, StoryStage.HILL, -6, 6, 12);
                var g = FxLib.ground(StoryStage.rift(p.server), at.x, at.y + 4, at.z, 16);
                if (g != null) at = g;
                p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 200, 5);
                if (StarForm.in(p)) StarForm.end(p, "");
                TwinsFx.root(p).putLong("eclipse", 0);
                StarResonance.testForce(p, -1);
                if (!Brand.burning(p)) { Brand.testReset(p); Brand.use(p); }
                if (k == StarResonance.CROWNED) StarForm.crown(p, 1f);
                else if (k == StarResonance.SUNS) TwinsFx.root(p).putLong("eclipse", p.serverLevel().getGameTime() + 400);
                else StarResonance.testForce(p, k);
                StarResonance.tick(p);
            }
            case "ridge" -> {   // chapter 5: Emberfall Ridge from the road, Ilsa at the watch-post
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                StarResonance.testReset(p); if (StarForm.in(p)) StarForm.end(p, ""); TwinsFx.root(p).putLong("eclipse", 0);
                StoryArc4.toChapter(p.server, pt, 4);
                pt.step = 9;
                var at = StoryStage.at(pt.id, StoryStage.RIDGE, 6, 9, 26);
                StoryStage.enter(p, pt, StoryStage.RIDGE, at, 180);
                p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
                p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 165, 12);
            }
            case "reachers" -> {   // the Maw's hands rising round Ilsa
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                var rift = StoryStage.rift(p.server);
                var c = StoryStage.at(pt.id, StoryStage.RIDGE, StoryStage4.RIDGE_ILSA[0], StoryStage4.RIDGE_ILSA[1], StoryStage4.RIDGE_ILSA[2]);
                for (int i = 0; i < 4; i++) { double a = i * 1.6 + 0.4; MawAI.spawnReacher(rift, pt, StoryStage.RIDGE, c.add(Math.cos(a) * 4, 2, Math.sin(a) * 4 + 2)); }
                var at = c.add(1, 2.5, 9);
                p.teleportTo(rift, at.x, at.y, at.z, 175, 14);
            }
            case "heart" -> {   // chapter 6: the Last Light, and the Maw
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                var rift = StoryStage.rift(p.server);
                for (var r : rift.getEntitiesOfClass(com.ironspellgrimoire.entity.Reacher.class, p.getBoundingBox().inflate(80))) r.discard();
                StoryArc4.toChapter(p.server, pt, 5);
                pt.step = 9;
                var at = StoryStage.at(pt.id, StoryStage.HEART, 3, 3, 20);
                StoryStage.enter(p, pt, StoryStage.HEART, at, 180);
                p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
                p.teleportTo(rift, at.x, at.y, at.z, 175, 2);
                StoryArc4.spawnMaw(rift, pt, 1);
                for (var b : StoryArc4.maw(rift, pt)) b.setNoAi(true);   // still, for the pictures
            }
            case "maw_close" -> {
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                var at = StoryStage.at(pt.id, StoryStage.HEART, -4, 5, -5);
                p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 160, 5);
            }
            case "hunger" -> {   // phase 3: the edge eaten (the Maw's own tick, so its AI runs for this one)
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                var rift = StoryStage.rift(p.server);
                for (var b : StoryArc4.maw(rift, pt)) { b.setNoAi(false); b.setPhase(3); b.hungerAt = rift.getGameTime() - 300; b.swallowCd = 9999; b.boltCd = 9999; b.rainCd = 9999; b.reachCd = 9999; }
                var at = StoryStage.at(pt.id, StoryStage.HEART, 0, 16, 26);
                p.teleportTo(rift, at.x, at.y, at.z, 180, 38);
            }
            case "heart_done" -> {
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                for (var b : StoryArc4.maw(StoryStage.rift(p.server), pt)) b.discard();
            }
            case "brand_done" -> {
                for (var h : StoryStage.rift(p.server).getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, p.getBoundingBox().inflate(40))) h.discard();
                Brand.testReset(p); StarBrand.testReset(p);
            }
            case "choir" -> {   // the Choir in Lanternmere's dusk: a Veiler, a Cantor, the Precentor
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
                if (!p.isCreative()) { p.getAbilities().mayfly = false; p.getAbilities().flying = false; p.onUpdateAbilities(); }
                StoryArc4.toChapter(p.server, pt, 2);
                pt.step = 9;   // no waves of its own while the picture is taken
                var at = StoryStage.at(pt.id, StoryStage.LANTERN, 0, 0, 12);
                StoryStage.enter(p, pt, StoryStage.LANTERN, at, 180);
                p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 180, 6);
                var kinds = new com.ironspellgrimoire.entity.WildFolk.Kind[]{com.ironspellgrimoire.entity.WildFolk.Kind.CHOIR_VEILER, com.ironspellgrimoire.entity.WildFolk.Kind.CHOIR_PRECENTOR, com.ironspellgrimoire.entity.WildFolk.Kind.CHOIR_CANTOR};
                for (int i = 0; i < 3; i++) {
                    var m = WildFolkAI.type(kinds[i]).create(StoryStage.rift(p.server));
                    if (m == null) continue;
                    var mt = StoryStage.at(pt.id, StoryStage.LANTERN, (i - 1) * 2.2, 0, 7);
                    m.moveTo(mt.x, mt.y, mt.z, 0, 0); m.setYBodyRot(0); m.setYHeadRot(0);
                    m.setNoAi(true); m.getPersistentData().putBoolean("isg_folk_band", true);
                    StoryArc1.tag(m, pt, StoryStage.LANTERN);
                    StoryStage.rift(p.server).addFreshEntity(m);
                }
            }
            case "tunnels" -> {   // a hive, before it's burnt
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                StoryArc3.toChapter(p.server, pt, 2);
                int[] h = StoryStage3.HIVES[0];
                var at = StoryStage.at(pt.id, StoryStage.TUNNELS, h[0] + 5, 0, h[1]);
                StoryStage.enter(p, pt, StoryStage.TUNNELS, at, 90);
                p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 90, 8);
            }
            case "deep" -> {
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                StoryArc3.toChapter(p.server, pt, 4);
                pt.step = 1;   // past her waking words: she's there
                StoryStage.enter(p, pt, StoryStage.DEEP, StoryStage.spawn(pt.id, StoryStage.DEEP), 180);
            }
            case "arena" -> {
                story(p, "clear");
                Story.testClear(p.server);
                Story.Party pt = Story.ensure(p);
                StoryArc1.toChapter(p.server, pt, 5);
                Story.begin(p);
            }
            case "arena_look" -> {   // from the gate, out over the sand to the balcony
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                var at = StoryStage.at(pt.id, StoryStage.ARENA, 0, 1, 15);
                p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, 180, -8);
            }
            case "catacomb" -> {
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                var at = StoryStage.at(pt.id, StoryStage.ARENA, 9, StoryStage2.CY, 0);
                p.teleportTo(StoryStage.rift(p.server), at.x, at.y, at.z, -90, 5);
            }
            case "vault" -> {
                Story.Party pt = Story.partyOf(p);
                if (pt == null) return;
                StoryArc2.toChapter(p.server, pt, 6);
                StoryStage.enter(p, pt, StoryStage.VAULT, StoryStage.spawn(pt.id, StoryStage.VAULT), 0);
            }
            default -> {   // clear
                for (var e : sl.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, p.getBoundingBox().inflate(48), x -> x.getPersistentData().getBoolean("isg_ui_story"))) e.discard();
                Story.Party pt = Story.partyOf(p);
                if (StoryStage.inStage(p)) StoryStage.leave(p);
                if (pt != null) StoryArc1.dissolve(p.server, pt);
                Story.testClear(p.server);
                Story.sync(p, null);
            }
        }
    }

    /** A row of humanoid mobs seen side-on, empty-handed - to check their arms hang loose when they hold nothing. */
    /** The rift's rooms (bigger since 1.134.0), the entrance's way out, and the Rift Lords. */
    public static Rifts.Rift shotRift;
    public static void rift(ServerPlayer p, String what) {
        ServerLevel sl = p.serverLevel();
        switch (what) {
            case "enter" -> {
                shotRift = Rifts.open(p, p.position().add(30, 0, 0), 3);
                Rifts.enter(p, shotRift);
                Vec3 c = shotRift.centre(shotRift.rooms.get(0)), e = RiftBuilder.exitSpot(shotRift, shotRift.rooms.get(0));
                Vec3 d = c.subtract(e).normalize();
                Vec3 at = c.add(d.scale(Rifts.HALF - 3));
                p.teleportTo(p.serverLevel(), at.x, Rifts.Y, at.z, (float) Math.toDegrees(Math.atan2(d.x, -d.z)), 15f);   // from the far wall, looking at the way out
            }
            case "balcony", "bridge", "next" -> {   // the grand rooms (1.135.0): from the balcony, on a bridge, in the next room
                if (shotRift == null) return;
                ServerLevel rl = p.server.getLevel(Rifts.RIFT);
                Rifts.Room r0 = shotRift.rooms.get(0);
                Vec3 c = shotRift.centre(r0);
                int door = r0.doors.isEmpty() ? 0 : r0.doors.iterator().next();
                Vec3 ax = new Vec3(door == 0 ? 1 : door == 1 ? -1 : 0, 0, door == 2 ? 1 : door == 3 ? -1 : 0);
                if (what.equals("balcony")) p.teleportTo(rl, c.x + 10, Rifts.Y + RiftBuilder.BAL + 1, c.z + Rifts.HALF - 2, 160f, 22f);
                else if (what.equals("bridge")) {
                    Vec3 at = c.add(ax.scale(Rifts.HALF + 2));
                    p.teleportTo(rl, at.x, Rifts.Y, at.z, yaw(ax), -6f);
                } else {
                    Rifts.Room r1 = shotRift.rooms.size() > 1 ? shotRift.rooms.get(1) : r0;
                    Vec3 c1 = shotRift.centre(r1), f = c1.subtract(c).normalize();
                    Vec3 at = c1.subtract(f.scale(Rifts.HALF - 4));
                    p.teleportTo(rl, at.x, Rifts.Y, at.z, yaw(f), 4f);
                }
            }
            case "lords" -> {
                if (shotRift == null) return;
                ServerLevel rl = p.server.getLevel(Rifts.RIFT);
                Vec3 c = shotRift.centre(shotRift.rooms.get(0));
                p.teleportTo(rl, c.x, Rifts.Y, c.z - 7, 0f, 5f);
                for (int k = 0; k < 3; k++) {
                    com.ironspellgrimoire.entity.RiftLord m = com.ironspellgrimoire.registry.AddonEntities.RIFT_LORD.get().create(rl);
                    if (m == null) continue;
                    m.moveTo(c.x - 3.5 + k * 3.5, Rifts.Y, c.z, 180, 0);
                    m.setYBodyRot(180); m.setYHeadRot(180);
                    m.setup(k, 3, 1);
                    m.setNoAi(true);
                    m.getPersistentData().putBoolean("isg_ui_story", true);
                    rl.addFreshEntity(m);
                }
            }
            default -> {
                ServerLevel rl = p.server.getLevel(Rifts.RIFT);
                if (rl != null) for (var e : rl.getEntitiesOfClass(com.ironspellgrimoire.entity.RiftLord.class, p.getBoundingBox().inflate(40))) e.discard();
                if (p.level().dimension().equals(Rifts.RIFT)) Rifts.leave(p);
                if (shotRift != null) Rifts.close(p.server, shotRift);
                shotRift = null;
            }
        }
    }

    /** The yaw that faces along {@code f}. */
    public static float yaw(Vec3 f) { return (float) Math.toDegrees(Math.atan2(-f.x, f.z)); }

    /** The Wind Grimoire's Stellar Half: its wheel, the book with its Stellar side up, and the Star Double with its stars. */
    public static void stellar(ServerPlayer p, String what) {
        ServerLevel sl = p.serverLevel();
        switch (what) {
            case "wheel", "book" -> {
                equip(p, 'Y');
                ItemStack b = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
                if (b == null) return;
                if (b.getItem() instanceof com.ironspellgrimoire.item.WindGrimoireItem w) w.initializeSpellContainer(b);
                StellarSide.testOpen(b, true);
                StellarSide.setSide(b, true);
                if (what.equals("book")) { faceForward(p); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, b.copy()); }
            }
            case "double" -> {
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                faceForward(p);
                Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
                Vec3 at = p.position().add(look.scale(6));
                var m = com.ironspellgrimoire.registry.AddonEntities.STAR_DOUBLE.get().create(sl);
                if (m == null) return;
                m.moveTo(at.x, p.getY(), at.z, (float) Math.toDegrees(Math.atan2(look.x, -look.z)), 0);
                m.setYBodyRot(m.getYRot()); m.setYHeadRot(m.getYRot());
                m.setOwner(p.getUUID());
                m.setNoAi(true);
                m.getPersistentData().putBoolean("isg_ui_story", true);
                sl.addFreshEntity(m);
                Vec3 side = new Vec3(-look.z, 0, look.x);
                Vec3[] pts = {at.add(side.scale(-4)).add(0, 3.2, 0), at.add(side.scale(-1.5)).add(0, 4.4, 0), at.add(side.scale(1.8)).add(0, 3.8, 0), at.add(side.scale(4)).add(0, 2.8, 0)};
                for (Vec3 v : pts) Stars.place(sl, m.getUUID(), v, 200, false, 8);
                for (int i = 0; i + 1 < pts.length; i++) Stars.line(sl, pts[i], pts[i + 1], 0.04f, 40);
            }
            case "stars" -> {   // Star Seed twice, a Fixed Star, a husk to shoot at
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                for (var e : sl.getEntitiesOfClass(com.ironspellgrimoire.entity.StarDouble.class, p.getBoundingBox().inflate(32))) e.discard();
                Stars.clear(p.getUUID());
                faceForward(p);
                p.setXRot(8f);
                Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
                var h = net.minecraft.world.entity.EntityType.HUSK.create(sl);
                if (h != null) { Vec3 at = p.position().add(look.scale(11)); h.moveTo(at.x, p.getY(), at.z, 0, 0); h.setNoAi(true); h.getPersistentData().putBoolean("isg_hands", true); h.setInvulnerable(true); sl.addFreshEntity(h); }
                StarPages.starSeed(p, 5f);
                AstaFx.later(10, () -> { p.setYRot(p.getYRot() + 25); StarPages.starSeed(p, 5f); });
                AstaFx.later(20, () -> { p.setYRot(p.getYRot() - 25); StarPages.fixedStar(p, 4f); });
            }
            case "link" -> StarPages.linkedSky(p, 6f);
            case "lance" -> StarPages.starLance(p, 5f);
            case "collapse" -> StarPages.collapsePoint(p, 8f);
            case "dive" -> {   // Stellar Spirit Dive: up in the air, wings shedding star dust, stars left behind
                StarPages.testClear(p);
                for (var e : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(32), x -> x.getPersistentData().getBoolean("isg_hands"))) e.discard();
                WindFx.spiritDive(p, 0f);
                p.getAbilities().flying = true; p.onUpdateAbilities();
                p.teleportTo(sl, p.getX(), p.getY() + 3, p.getZ(), p.getYRot(), 10f);
                Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
                for (int i = 0; i < 4; i++) {   // as if it had flown here: the stars it left behind
                    final int ii = i;
                    AstaFx.later(16 + i * 4, () -> Stars.place(sl, p.getUUID(), p.position().add(look.scale(3 + ii * 2.5)).add(new Vec3(-look.z, 0, look.x).scale(ii % 2 == 0 ? 1.5 : -1.5)).add(0, 1 + ii * 0.4, 0), 400, false, 8));
                }
            }
            default -> {
                WindFx.testEndDive(p);
                if (!p.isCreative()) { p.getAbilities().flying = false; p.onUpdateAbilities(); }
                StarPages.testClear(p);
                for (var e : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(32), x -> x.getPersistentData().getBoolean("isg_hands"))) e.discard();
                for (var e : sl.getEntitiesOfClass(com.ironspellgrimoire.entity.StarDouble.class, p.getBoundingBox().inflate(32))) e.discard();
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                ItemStack b = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
                if (StellarSide.isWind(b)) StellarSide.testOpen(b, false);
            }
        }
    }

    /** Twin Sky (batch 3): the joined form, Heaven's Gale, the Twin Sky Blade's swing. */
    public static void twinSky(ServerPlayer p, String what) {
        ServerLevel sl = p.serverLevel();
        switch (what) {
            case "form" -> {
                equip(p, 'Y');
                ItemStack b = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
                if (b == null || !StellarSide.isWind(b)) return;
                StellarSide.testOpen(b, true);
                b.getOrCreateTag().putBoolean(TwinSky.WON, true);
                faceForward(p);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(AddonItemRegistry.ZEPHYR_EDGE.get()));
                WindFx.testDive(p, 1200);
                TwinSky.start(p, b);
                p.teleportTo(sl, p.getX(), p.getY() + 1.5, p.getZ(), p.getYRot(), 10f);
                Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
                for (int i = 0; i < 4; i++) {
                    var h = net.minecraft.world.entity.EntityType.HUSK.create(sl);
                    if (h == null) continue;
                    Vec3 at = p.position().add(look.scale(5 + i * 1.5)).add(new Vec3(-look.z, 0, look.x).scale((i - 1.5) * 3));
                    h.moveTo(at.x, p.getY() - 1.5, at.z, 0, 0); h.setNoAi(true); h.getPersistentData().putBoolean("isg_hands", true); h.setInvulnerable(true); sl.addFreshEntity(h);
                }
            }
            case "gale" -> TwinSky.cast(p, "spirit_dive");
            case "blade" -> {
                AstaFx.later(30, () -> { p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true); SkyBlades.testReset(p); SkyBlades.airSwing(p); });
            }
            default -> {
                TwinSky.testReset(p);
                WindFx.testEndDive(p);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                for (var e : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(32), x -> x.getPersistentData().getBoolean("isg_hands"))) e.discard();
                ItemStack b = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
                if (StellarSide.isWind(b)) StellarSide.testOpen(b, false);
            }
        }
    }

    /** Star Form (batch 2): the form, Polar Night, the Meridian Spike's mark and spear. */
    public static void starForm(ServerPlayer p, String what) {
        ServerLevel sl = p.serverLevel();
        switch (what) {
            case "form" -> {
                equip(p, 'Y');
                ItemStack b = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
                if (b != null && StellarSide.isWind(b)) { StellarSide.testOpen(b, true); StellarSide.setSide(b, true); }
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                faceForward(p);
                StarForm.testReset(p); StarPages.testClear(p);
                StarForm.crown(p, 0f);
                Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
                for (int i = 0; i < 3; i++) {   // three husks in front, for the ring and the lances
                    var h = net.minecraft.world.entity.EntityType.HUSK.create(sl);
                    if (h == null) continue;
                    Vec3 at = p.position().add(look.scale(4 + i * 2)).add(new Vec3(-look.z, 0, look.x).scale((i - 1) * 3));
                    h.moveTo(at.x, p.getY(), at.z, 0, 0); h.setNoAi(true); h.getPersistentData().putBoolean("isg_hands", true); h.setInvulnerable(true); sl.addFreshEntity(h);
                }
            }
            case "polar" -> StarForm.crown(p, 0f);
            case "meridian" -> {
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(AddonItemRegistry.MERIDIAN_SPIKE.get()));
                p.getCooldowns().removeCooldown(AddonItemRegistry.MERIDIAN_SPIKE.get());
                faceForward(p);
                for (var h : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(16), x -> x.getPersistentData().getBoolean("isg_hands"))) SkyBlades.meridianHit(p, h);
                AstaFx.later(6, () -> { p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true); SkyBlades.spear(p); });
            }
            default -> {
                StarForm.testReset(p); StarPages.testClear(p);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                for (var e : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(32), x -> x.getPersistentData().getBoolean("isg_hands"))) e.discard();
                ItemStack b = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
                if (StellarSide.isWind(b)) StellarSide.testOpen(b, false);
            }
        }
    }

    /** The Rift fixes (1.137.0): a bridge, the lanterns, the last-foes marker, the way out, a trap laser, the Exam's bosses. */
    private static Rifts.Rift uiRift;
    public static void riftFix(ServerPlayer p, String what) {
        ServerLevel rl = p.server.getLevel(Rifts.RIFT);
        switch (what) {
            case "room2" -> {   // a 2-player combat room: the wave as it comes for two (2 more foes, +30% health)
                if (uiRift == null || rl == null) return;
                for (int i = 0; i < uiRift.rooms.size(); i++) {
                    Rifts.Room room = uiRift.rooms.get(i);
                    if (room.type != Rifts.COMBAT) continue;
                    RiftBuilder.finish(rl, uiRift, room);
                    room.active = true;
                    Vec3 c = uiRift.centre(room);
                    p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
                    p.teleportTo(rl, c.x + 14, Rifts.Y + 6, c.z + 14, 135, 24);
                    Rifts.wave(rl, uiRift, i, room, 2);
                    for (java.util.UUID u : uiRift.mobs.getOrDefault(i, java.util.List.of())) if (rl.getEntity(u) instanceof net.minecraft.world.entity.Mob m) { m.setNoAi(true); m.setInvulnerable(true); }
                    p.sendSystemMessage(net.minecraft.network.chat.Component.literal("2-player wave: " + uiRift.mobs.getOrDefault(i, java.util.List.of()).size() + " foes (1 player: " + Rifts.waveSize(uiRift.rank, 1) + ")"));
                    return;
                }
            }
            case "crack" -> {   // back out in the world: the crack still open behind you for your party
                if (uiRift == null) return;
                if (p.level().dimension().equals(Rifts.RIFT)) Rifts.leave(p);
                p.getPersistentData().remove(Rifts.LOCK);
                ServerLevel w = p.server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, new net.minecraft.resources.ResourceLocation(uiRift.dim)));
                if (w == null) w = p.server.overworld();
                uiRift.relicTaken = false;
                uiRift.until = Math.max(uiRift.until, p.server.overworld().getGameTime() + 4000);
                p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
                p.teleportTo(w, uiRift.x, uiRift.y + 0.2, uiRift.z + 4, 0, 4);
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal("crack: " + uiRift.dim + " " + (int) uiRift.x + "," + (int) uiRift.y + "," + (int) uiRift.z + " open=" + Rifts.crackOpen(uiRift, p.server.overworld().getGameTime()) + " closed=" + uiRift.closed));
            }
            case "partydone" -> {
                if (uiRift != null) { Rifts.close(p.server, uiRift); uiRift = null; }
            }
            case "open" -> {
                p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
                p.getPersistentData().remove(Rifts.LOCK);
                uiRift = Rifts.open(p, p.position().add(30, 0, 0), 3);
                Rifts.enter(p, uiRift);
            }
            case "bridge" -> {
                if (uiRift == null || rl == null) return;
                Rifts.Room room = uiRift.rooms.get(0);
                int d = room.doors.isEmpty() ? 0 : room.doors.iterator().next();
                int ax = d == 0 ? 1 : d == 1 ? -1 : 0, az = d == 2 ? 1 : d == 3 ? -1 : 0;
                Vec3 c = uiRift.centre(room);
                int sx = az != 0 ? 1 : 0, sz = ax != 0 ? 1 : 0;   // off to the side of the bridge, out over the void, looking at it
                Vec3 mid = c.add(ax * (Rifts.HALF + 4), 0, az * (Rifts.HALF + 4));
                Vec3 at = mid.add(sx * 9, 5, sz * 9);
                Vec3 look = mid.subtract(at);
                float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
                p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
                p.teleportTo(rl, at.x, at.y, at.z, yaw, 22);
            }
            case "lanterns" -> {
                if (uiRift == null || rl == null) return;
                Vec3 c = uiRift.centre(uiRift.rooms.get(0));
                p.teleportTo(rl, c.x + 6, Rifts.Y + 2, c.z + 6, 135, -38);
            }
            case "marker" -> {   // two foes left behind a pillar: their beams show through it
                if (uiRift == null || rl == null) return;
                Rifts.Room room = uiRift.rooms.get(0);
                Vec3 c = uiRift.centre(room);
                room.active = true;
                for (int i = 0; i < 2; i++) {
                    var h = net.minecraft.world.entity.EntityType.HUSK.create(rl);
                    if (h == null) continue;
                    h.moveTo(c.x - 17 - i * 2, Rifts.Y, c.z - 17 + i * 3, 0, 0); h.setNoAi(true); h.setInvulnerable(true);
                    rl.addFreshEntity(h);
                    uiRift.mobs.computeIfAbsent(0, k -> new java.util.ArrayList<>()).add(h.getUUID());
                }
                p.teleportTo(rl, c.x + 4, Rifts.Y, c.z + 4, 135, -4);
            }
            case "exit" -> {
                if (uiRift == null || rl == null) return;
                Rifts.Room room = uiRift.rooms.get(0);
                java.util.List<java.util.UUID> l = uiRift.mobs.remove(0);
                if (l != null) for (java.util.UUID u : l) { var e = rl.getEntity(u); if (e != null) e.discard(); }
                room.active = false;
                Vec3 ex = RiftBuilder.exitSpot(uiRift, room);
                p.getAbilities().flying = false; p.onUpdateAbilities();
                p.teleportTo(rl, ex.x, Rifts.Y, ex.z, 0, 30);
            }
            case "laser" -> {
                if (uiRift == null || rl == null) return;
                Vec3 c = uiRift.centre(uiRift.rooms.get(0));
                uiRift.padTicks.clear();
                p.teleportTo(rl, c.x + 10, Rifts.Y, c.z + 10, 135, 10);
                var k = new com.ironspellgrimoire.network.FxPacket();
                k.shape = 112; k.h = 1; k.id = 9999; k.c = c.add(0, 1.0, 0); k.r = Rifts.HALF - 1; k.a0 = 0.04f; k.life = 30;
                com.ironspellgrimoire.network.AddonNetwork.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> p), k);
            }
            case "boss0", "boss1", "boss2" -> {
                if (uiRift == null || rl == null) return;
                for (var e : rl.getEntitiesOfClass(com.ironspellgrimoire.entity.ExamBoss.class, p.getBoundingBox().inflate(60))) e.discard();
                for (var e : rl.getEntitiesOfClass(com.ironspellgrimoire.entity.ExamMark.class, p.getBoundingBox().inflate(60))) e.discard();
                int n = what.charAt(4) - '0';
                Vec3 c = uiRift.centre(uiRift.rooms.get(0));
                var b = com.ironspellgrimoire.registry.AddonEntities.EXAM_BOSS.get().create(rl);
                if (b == null) return;
                b.moveTo(c.x, Rifts.Y, c.z - 3, 0, 0); b.setYBodyRot(0); b.setYHeadRot(0);
                b.setup(n, 1, 1);
                b.home = new Vec3(c.x, Rifts.Y, c.z);
                b.setNoAi(true);
                rl.addFreshEntity(b);
                if (n == 0) { b.setExtra(1); ExamBossAI.spawnMarks(b, rl, com.ironspellgrimoire.entity.ExamMark.PILLAR, 4, 9); }
                if (n == 1) ExamBossAI.spawnMarks(b, rl, com.ironspellgrimoire.entity.ExamMark.TOME, 3, 4);
                p.teleportTo(rl, c.x, Rifts.Y + 0.5, c.z + 2.5, 180, 2);
            }
            default -> {
                if (rl != null) {
                    for (var e : rl.getEntitiesOfClass(com.ironspellgrimoire.entity.ExamBoss.class, p.getBoundingBox().inflate(60))) e.discard();
                    for (var e : rl.getEntitiesOfClass(com.ironspellgrimoire.entity.ExamMark.class, p.getBoundingBox().inflate(60))) e.discard();
                }
                if (p.level().dimension().equals(Rifts.RIFT)) Rifts.leave(p);
                if (uiRift != null) Rifts.close(p.server, uiRift);
                uiRift = null;
                if (!p.isCreative()) { p.getAbilities().mayfly = false; p.getAbilities().flying = false; p.onUpdateAbilities(); }
            }
        }
    }

    /** Gale Form (batch 1): the form from behind, Skybreaker's tornado, the Zephyr Edge's wind arc. */
    public static void gale(ServerPlayer p, String what) {
        ServerLevel sl = p.serverLevel();
        switch (what) {
            case "form" -> {
                equip(p, 'Y');
                ItemStack b = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
                if (b != null && StellarSide.isWind(b)) StellarSide.setSide(b, false);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                faceForward(p);
                WindFx.testDive(p, 1200);
                p.getAbilities().flying = true; p.onUpdateAbilities();
                p.teleportTo(sl, p.getX(), p.getY() + 1.5, p.getZ(), p.getYRot(), 10f);
            }
            case "sky" -> {   // Skybreaker: a husk ahead, the dive onto it
                faceForward(p);
                Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
                var h = net.minecraft.world.entity.EntityType.HUSK.create(sl);
                Vec3 at = p.position().add(look.scale(9));
                if (h != null) { h.moveTo(at.x, p.getY() - 1.5, at.z, 0, 0); h.setNoAi(true); h.getPersistentData().putBoolean("isg_hands", true); h.setInvulnerable(true); sl.addFreshEntity(h); }
                Vec3 land = new Vec3(at.x, p.getY() - 1.5, at.z);
                GaleForm.skybreaker(p, land);
                AstaFx.later(14, () -> p.teleportTo(sl, land.x - look.x * 8, land.y + 1, land.z - look.z * 8, p.getYRot(), 20f));
            }
            case "arc" -> {
                WindFx.testEndDive(p);
                if (!p.isCreative()) { p.getAbilities().flying = false; p.onUpdateAbilities(); }
                faceForward(p);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(AddonItemRegistry.ZEPHYR_EDGE.get()));
                SkyBlades.testReset(p);
                AstaFx.later(36, () -> { p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true); SkyBlades.airSwing(p); });   // after the tornado has gone
            }
            default -> {
                WindFx.testEndDive(p);
                if (!p.isCreative()) { p.getAbilities().flying = false; p.onUpdateAbilities(); }
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                for (var e : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(32), x -> x.getPersistentData().getBoolean("isg_hands"))) e.discard();
            }
        }
    }

    /** The Wind Grimoire's summoned swords, held (first and third person - the client step picks the camera). */
    public static void skyBlade(ServerPlayer p, String which) {
        faceForward(p);
        p.setXRot(10f);
        var item = switch (which) {
            case "zephyr" -> AddonItemRegistry.ZEPHYR_EDGE.get();
            case "meridian" -> AddonItemRegistry.MERIDIAN_SPIKE.get();
            case "twin" -> AddonItemRegistry.TWIN_SKY_BLADE.get();
            default -> null;
        };
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, item == null ? ItemStack.EMPTY : new ItemStack(item));
    }

    public static void hands(ServerPlayer p, String what) {
        ServerLevel sl = p.serverLevel();
        for (var e : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(32), x -> x.getPersistentData().getBoolean("isg_hands"))) e.discard();
        if (what.equals("clear")) return;
        p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        faceForward(p);
        String[] ids = what.equals("ours")
                ? new String[]{"iron_spell_grimoire:hooded_mage", "iron_spell_grimoire:twin_oswin", "iron_spell_grimoire:twin_haldric", "iron_spell_grimoire:story_ilsa", "iron_spell_grimoire:ashwick_militia", "iron_spell_grimoire:story_refugee", "iron_spell_grimoire:licht", "iron_spell_grimoire:wren_bellmar"}
                : new String[]{"irons_spellbooks:pyromancer", "irons_spellbooks:cryomancer", "irons_spellbooks:necromancer", "irons_spellbooks:archevoker", "irons_spellbooks:priest", "irons_spellbooks:apothecarist", "irons_spellbooks:cultist", "irons_spellbooks:magehunter_vindicator"};
        for (int i = 0; i < ids.length; i++) {
            var t = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(new net.minecraft.resources.ResourceLocation(ids[i]));
            if (t == null) continue;
            var en = t.create(sl);
            if (!(en instanceof net.minecraft.world.entity.Mob m)) continue;
            for (var slot : new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.entity.EquipmentSlot.OFFHAND}) m.setItemSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
            m.getPersistentData().putBoolean("isg_hands", true);
            m.moveTo(p.getX() + (i - 3.5) * 1.5, p.getY(), p.getZ() + 5, 90, 0);   // side-on: facing along the row
            m.setYBodyRot(90); m.setYHeadRot(90);
            m.setNoAi(true);
            m.setInvulnerable(true);
            sl.addFreshEntity(m);
        }
    }

    public static void folk(ServerPlayer p, String what) {
        ServerLevel sl = p.serverLevel();
        for (var e : sl.getEntitiesOfClass(com.ironspellgrimoire.entity.WildFolk.class, p.getBoundingBox().inflate(24))) e.discard();
        for (var e : sl.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, p.getBoundingBox().inflate(48),
                x -> x instanceof com.ironspellgrimoire.entity.IronboundTwin || x instanceof com.ironspellgrimoire.entity.FallingStar || x instanceof com.ironspellgrimoire.entity.CinderSovereign
                        || x.getPersistentData().contains(EliteMobs.TAG))) e.discard();
        if (what.equals("clear") || what.equals("none")) return;
        p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        faceForward(p);
        var kinds = com.ironspellgrimoire.entity.WildFolk.Kind.values();
        int from = what.equals("a") ? 0 : what.equals("b") ? 5 : what.equals("c") ? 10 : 15;
        for (int i = 0; i < 5 && from + i < kinds.length; i++) {
            var k = kinds[from + i];
            var m = WildFolkAI.type(k).create(sl);
            if (m == null) continue;
            m.getPersistentData().putBoolean("isg_folk_band", true);
            m.moveTo(p.getX() + (i - 2) * 2.2, p.getY(), p.getZ() + 7, 180, 0);
            m.setYBodyRot(180); m.setYHeadRot(180);
            m.setNoAi(true);
            sl.addFreshEntity(m);
        }
    }

    public static void elites(ServerPlayer p, String what) {
        ServerLevel sl = p.serverLevel();
        var box = p.getBoundingBox().inflate(16);
        for (var e : sl.getEntities((net.minecraft.world.entity.Entity) null, box, e -> EliteMobs.marked(e) || e instanceof com.ironspellgrimoire.entity.CursedChest || e instanceof com.ironspellgrimoire.entity.EliteRift)) e.discard();
        if (what.equals("clear") || what.equals("none")) return;
        p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);   // Peaceful would delete them at once
        faceForward(p);
        p.getPersistentData().putInt(EliteMobs.SEEN, (1 << EliteMobs.COUNT) - 1);
        EliteMobs.testThreat(p, 4);
        EliteMobs.sendSeen(p);
        Object[][] row = {
                {net.minecraft.world.entity.EntityType.VINDICATOR, 0.0, 1, 1 << EliteMobs.BULWARK | 1 << EliteMobs.IRONHIDE},
                {net.minecraft.world.entity.EntityType.SKELETON, -3.0, 2, 1 << EliteMobs.REFLECTOR | 1 << EliteMobs.VOLLEY},
                {net.minecraft.world.entity.EntityType.PILLAGER, 3.0, 5, 1 << EliteMobs.MIRROR_TWIN | 1 << EliteMobs.LEECH},
                {net.minecraft.world.entity.EntityType.VINDICATOR, 6.5, 3, 1 << EliteMobs.TETHER | 1 << EliteMobs.HUNTER | 1 << EliteMobs.SPRINTER}};
        for (Object[] r : row) {
            @SuppressWarnings("unchecked") var type = (net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob>) r[0];
            var m = type.create(sl);
            if (m == null) continue;
            m.moveTo(p.getX() + (double) r[1], p.getY(), p.getZ() + 6, 180, 0);
            m.setYBodyRot(180); m.setYHeadRot(180);
            m.setNoAi(true);
            if (type == net.minecraft.world.entity.EntityType.SKELETON) m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(net.minecraft.world.item.Items.BOW));
            sl.addFreshEntity(m);
            EliteMobs.testMake(m, (int) r[2], (int) r[3]);
            if (EliteMobs.has(m, EliteMobs.REFLECTOR)) {
                EliteMobs.data(m).putInt("phase", (int) ((EliteTraits.SHELL_CYCLE - sl.getGameTime() % EliteTraits.SHELL_CYCLE - 5 + EliteTraits.SHELL_CYCLE) % EliteTraits.SHELL_CYCLE));
                EliteMobs.sync(m);
            }
            if (EliteMobs.has(m, EliteMobs.TETHER)) EliteTraits.testChain(m, p, 200);
            if (EliteMobs.has(m, EliteMobs.MIRROR_TWIN) && EliteMobs.data(m).hasUUID("tw") && sl.getEntity(EliteMobs.data(m).getUUID("tw")) instanceof net.minecraft.world.entity.Mob sh) {
                sh.setNoAi(true);
                sh.moveTo(p.getX() + 4.8, p.getY(), p.getZ() + 8, 180, 0);
                sh.setYBodyRot(180); sh.setYHeadRot(180);
            }
        }
        var half = net.minecraft.world.entity.EntityType.VINDICATOR.create(sl);   // a Splitter's copy
        if (half != null) {
            half.moveTo(p.getX() - 1.8, p.getY(), p.getZ() + 3.5, 160, 0); half.setYBodyRot(160); half.setNoAi(true);
            net.minecraft.nbt.CompoundTag d = new net.minecraft.nbt.CompoundTag(); d.putInt("r", 2); d.putBoolean("child", true);
            half.getPersistentData().put(EliteMobs.TAG, d);
            half.refreshDimensions();
            sl.addFreshEntity(half);
            EliteMobs.testMake(half, 2, 0);
            EliteMobs.data(half).putBoolean("child", true);
            half.refreshDimensions();
            EliteMobs.sync(half);
        }
        var chest = com.ironspellgrimoire.registry.AddonEntities.CURSED_CHEST.get().create(sl);
        if (chest != null) { chest.setup(java.util.List.of(), 2); chest.moveTo(p.getX() + 1, p.getY(), p.getZ() + 3, 200, 0); sl.addFreshEntity(chest); }
        var rift = com.ironspellgrimoire.registry.AddonEntities.ELITE_RIFT.get().create(sl);
        if (rift != null) { rift.setup("minecraft:zombie", 0); rift.moveTo(p.getX() + 3.5, p.getY(), p.getZ() + 3.5, 0, 0); sl.addFreshEntity(rift); }
    }

    /** The Meridian Grimoire's pictures: Dayreaver held at noon, the star and a flare, Zenith, the night (and back to noon). */
    public static void meridian(ServerPlayer p, String w) {
        ServerLevel sl = p.serverLevel();
        switch (w) {
            case "noon" -> {
                for (var m : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(40))) m.discard();   // what earlier pictures left
                sl.setDayTime(6000); MeridianFx.testReset(p); MeridianFx.callDayreaver(p, 10);
            }
            case "star" -> MeridianFx.hearthStar(p, 10);
            case "flare" -> MeridianFx.haughtyFlare(p, 26);
            case "zenith" -> MeridianFx.zenithUnbound(p, 0);
            case "night" -> { sl.setDayTime(18000); MeridianFx.lamplight(p, 7); MeridianFx.lastCoal(p, 0); }
            default -> { sl.setDayTime(6000); MeridianFx.testReset(p); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); }
        }
        MeridianFx.sync(p);
    }

    /** The Grimoire of Ill Omen's pictures: marks over a zombie and a villager that pursue, the Afterimage walking off,
     *  The Law Itself coming down on both. */
    public static void omen(ServerPlayer p, String w) {
        ServerLevel sl = p.serverLevel();
        switch (w) {
            case "marks" -> {
                for (var m : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(40))) m.discard();
                sl.setDayTime(6000); OmenFx.testReset(p);
                var look = p.getLookAngle().multiply(1, 0, 1).normalize();
                var side = new net.minecraft.world.phys.Vec3(-look.z, 0, look.x);
                var z = net.minecraft.world.entity.EntityType.HUSK.create(sl);   // a husk: a zombie would burn in the noon sun
                var v = net.minecraft.world.entity.EntityType.VILLAGER.create(sl);
                int i = 0;
                for (var m : new net.minecraft.world.entity.Mob[]{z, v}) {
                    if (m == null) continue;
                    var at = p.position().add(look.scale(6)).add(side.scale(i++ == 0 ? -1.6 : 1.6));
                    m.moveTo(at.x, p.getY(), at.z, p.getYRot() + 180, 0); m.setNoAi(true); m.setYHeadRot(p.getYRot() + 180);
                    m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000); m.setHealth(1000);
                    sl.addFreshEntity(m);
                }
                if (z != null) { z.setTarget(p); OmenFx.testSet(z, 45, 0); }
                if (v != null) { OmenFx.testStruck(v, p); OmenFx.testSet(v, 88, 4); }   // a villager that struck you is a pursuer too
            }
            case "after" -> {
                OmenFx.afterimage(p, 0);
                var look = p.getLookAngle().multiply(1, 0, 1).normalize();
                for (var a : sl.getEntitiesOfClass(com.ironspellgrimoire.entity.OmenAfterimage.class, p.getBoundingBox().inflate(4))) a.heading = new net.minecraft.world.phys.Vec3(-look.z, 0, look.x);
            }
            case "law" -> OmenFx.theLawItself(p, 0);
            default -> {
                for (var m : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(40))) m.discard();
                OmenFx.testReset(p);
            }
        }
    }

    /** The Vector, Quiet Fuse and Foreseen pictures: each tree part-learned and open, the wheel, the False Future double. */
    public static void trio(ServerPlayer p, String w) {
        ItemStack b = BookTree.book(p);
        int k = BookTree.kind(b);
        switch (w) {
            case "tree" -> {
                BookTree.testXp(b, 1500);
                String[][] picks = {{"r1:3", "r2:1", "r4:1", "m1:2", "m3:1", "f1:1", "f2:1", "w1:1", "p1:1"},
                        {"p1:2", "p2:1", "p3:1", "s1:1", "s4:1", "a1:2", "a2:1", "b1:1", "w1:1", "w3:1"},
                        {"s1:2", "s3:1", "e1:2", "e2:1", "e3:1", "c1:1", "c2:1", "t1:1", "w2:1"}};
                for (String s : picks[Math.max(0, k)]) { String[] q = s.split(":"); BookTree.testSet(b, q[0], Integer.parseInt(q[1])); }
                BookTree.sync(p, true);
            }
            case "sync" -> BookTree.sync(p, false);
            case "double" -> {
                for (var m : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(40))) m.discard();
                p.serverLevel().setDayTime(6000);
                var look = p.getLookAngle().multiply(1, 0, 1).normalize();
                ForeseenFx.spawnDouble(p, p.position().add(look.scale(3)).add(-look.z * 2.2, 0, look.x * 2.2), 200);   // to one side, where the camera sees it
            }
            default -> {
                for (var m : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(40))) m.discard();
                BookTree.testClearCd(p);
            }
        }
    }

    /** The Grimoire of the Bound Demon's pictures: the Bond Tree part-learned, a takeover (the eye burning), the branched
     *  wing, the black pair. */
    public static void bound(ServerPlayer p, String w) {
        ItemStack b = BookTree.book(p);
        ServerLevel sl = p.serverLevel();
        switch (w) {
            case "tree" -> {
                BookTree.testXp(b, 1500);
                for (String s : new String[]{"d1", "d3", "d5", "k1", "k2", "k4", "b1", "b2", "s1", "s2", "w1"}) BookTree.testSet(b, s, 1);
                BookTree.sync(p, true);
            }
            case "takeover" -> {
                for (var m : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(40))) m.discard();
                sl.setDayTime(6000);
                BoundFx.testReset(p);
                var look = p.getLookAngle().multiply(1, 0, 1).normalize();
                var h = net.minecraft.world.entity.EntityType.HUSK.create(sl);
                if (h != null) { var at = p.position().add(look.scale(5)); h.moveTo(at.x, p.getY(), at.z, p.getYRot() + 180, 0); h.setNoAi(true);
                    h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(140); h.setHealth(140); sl.addFreshEntity(h); }
                BoundFx.testFeed(p, 100f);
                BookTree.sync(p, false);
            }
            case "hold" -> {
                for (var m : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(40))) m.discard();
                BoundFx.testReset(p);
                BoundFx.draw(p, false);
                p.setXRot(0);
            }
            case "awake" -> {
                for (var m : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(40))) m.discard();
                BoundFx.testReset(p);
                BookTree.testSet(b, "K4", 0);
                BoundFx.draw(p, false);
                BoundFx.awaken(p, false);
                BookTree.sync(p, false);
            }
            case "black" -> {
                BoundFx.endAwake(p);
                BookTree.testSet(b, "K4", 1);
                BoundFx.awaken(p, false);
                BookTree.sync(p, false);
            }
            default -> {
                for (var m : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(40))) m.discard();
                BoundFx.testReset(p);
                BookTree.testSet(b, "K4", 0);
                BoundFx.broadcast(p);
                BookTree.testClearCd(p);
            }
        }
    }

    public static void element(ServerPlayer p, String which) {
        Moves.ends(p, BloodFx.MODE);
        String w = which.substring(2);
        equip(p, which.charAt(0));
        elementCast(p, which, w);
    }

    /** (the spell wheel pictures, client/UiShots gw_*) */
    public static void wear(ServerPlayer p, String c) { equip(p, c.charAt(0)); }

    /** Wear the grimoire a picture's letter stands for (mastered), with mana to spare. */
    public static void equip(ServerPlayer p, char c) {
        ItemStack book = new ItemStack(switch (c) {
            case 'g' -> AddonItemRegistry.GRAVITY_GRIMOIRE.get();
            case 'i' -> AddonItemRegistry.INK_GRIMOIRE.get();
            case 'e' -> AddonItemRegistry.ERROR_GRIMOIRE.get();
            case 't' -> AddonItemRegistry.TREASURE_GRIMOIRE.get();
            case 'c' -> AddonItemRegistry.CHAIN_GRIMOIRE.get();
            case 'h' -> AddonItemRegistry.HUNTER_GRIMOIRE.get();
            case 'v' -> AddonItemRegistry.VOID_GRIMOIRE.get();
            case 'b' -> AddonItemRegistry.GAMBLER_GRIMOIRE.get();
            case 'r' -> AddonItemRegistry.TAROT_GRIMOIRE.get();
            case 'a' -> AddonItemRegistry.ABYSS_GRIMOIRE.get();
            case 'm' -> AddonItemRegistry.MECH_GRIMOIRE.get();
            case 'w' -> AddonItemRegistry.WEATHER_GRIMOIRE.get();
            case 'o' -> AddonItemRegistry.OVERDRIVE_GRIMOIRE.get();
            case 's' -> AddonItemRegistry.SHADOW_GRIMOIRE.get();
            case 'p' -> AddonItemRegistry.PARASITE_GRIMOIRE.get();
            case 'H' -> AddonItemRegistry.HUNGER_GRIMOIRE.get();
            case 'T' -> AddonItemRegistry.TWINS_GRIMOIRE.get();
            case 'A' -> AddonItemRegistry.ARCHITECT_GRIMOIRE.get();
            case 'M' -> AddonItemRegistry.MERIDIAN_GRIMOIRE.get();
            case 'O' -> AddonItemRegistry.OMEN_GRIMOIRE.get();
            case 'X' -> AddonItemRegistry.VECTOR_GRIMOIRE.get();
            case 'Q' -> AddonItemRegistry.FUSE_GRIMOIRE.get();
            case 'F' -> AddonItemRegistry.FORESEEN_GRIMOIRE.get();
            case 'B' -> AddonItemRegistry.BOUND_GRIMOIRE.get();
            case 'K' -> AddonItemRegistry.BLACK_GRIMOIRE.get();
            case 'N' -> AddonItemRegistry.DARK_GRIMOIRE.get();
            case 'Y' -> AddonItemRegistry.WIND_GRIMOIRE.get();
            case 'J' -> AddonItemRegistry.SLASH_GRIMOIRE.get();
            default -> AddonItemRegistry.SOUND_GRIMOIRE.get();
        });
        net.minecraft.nbt.CompoundTag mt = new net.minecraft.nbt.CompoundTag(); mt.putInt("xp", 10_000_000);
        book.getOrCreateTag().put(GrimoireMastery.masteryTag(), mt);
        ItemStack cur = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
        if (cur == null || !cur.is(book.getItem())) CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, book));
        io.redspace.ironsspellbooks.api.magic.MagicData.getPlayerMagicData(p).setMana(2000);
    }

    /** The Black (K) and Dark (N) Grimoires' trees and their living particles (server/EdgeTrees). */
    /** The Wind (w) and Meridian (M) Grimoires' trees (server/SkyTrees). */
    /** The Overdrive (o) and Weather (w) Grimoires' trees (server/DriveTrees). */
    public static void drive(ServerPlayer p, boolean od) {
        ItemStack b = BookTree.book(p);
        BookTree.testXp(b, 1500);
        for (String s : od ? new String[]{"d1", "d2", "d4", "p1", "p2", "s1", "s2", "w1"} : new String[]{"k1", "k2", "k4", "f1", "f2", "c1", "c2", "w1"}) BookTree.testSet(b, s, 1);
        BookTree.sync(p, true);
    }

    public static void sky(ServerPlayer p, boolean wind) {
        ItemStack b = BookTree.book(p);
        BookTree.testXp(b, 1500);
        for (String s : wind ? new String[]{"g1", "g2", "g4", "s1", "s2", "a1", "a2", "w1"} : new String[]{"d1", "d2", "d4", "h1", "h2", "n1", "n2", "w1"}) BookTree.testSet(b, s, 1);
        BookTree.sync(p, true);
    }

    public static void edge(ServerPlayer p, boolean black, String w) {
        ServerLevel sl = p.serverLevel();
        ItemStack b = BookTree.book(p);
        var look = p.getLookAngle().multiply(1, 0, 1).normalize();
        switch (w) {
            case "tree" -> {
                BookTree.testXp(b, 1500);
                for (String s : black ? new String[]{"b1", "b2", "b4", "a1", "a2", "i1", "i2", "w1"} : new String[]{"c1", "c2", "c4", "d1", "d3", "s1", "s2", "w2"}) BookTree.testSet(b, s, 1);
                BookTree.sync(p, true);
            }
            case "fx" -> {   // a husk ahead struck by the pages: flakes or the void, a slam or a tear
                for (var old : sl.getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, p.getBoundingBox().inflate(40))) old.discard();
                var z = net.minecraft.world.entity.EntityType.HUSK.create(sl);
                if (z == null) return;
                var at = p.position().add(look.scale(4.5));
                z.moveTo(at.x, p.getY(), at.z, p.getYRot() + 180, 0); z.setNoAi(true); z.setInvulnerable(true);
                sl.addFreshEntity(z);
                AstaFx.damage(p, z, 0.5f, black ? "zetten" : "black_blade");
                if (black) { EdgeTrees.fx(sl, 1, at.add(look.scale(1.5)), look, 3f, 4); EdgeTrees.fx(sl, 4, at.add(-1.2, 1.6, 0), at.add(1.2, 0.4, 0), 1f, 6); EdgeTrees.fx(sl, 3, p.position().add(look.scale(2)).add(0, 1, 0), net.minecraft.world.phys.Vec3.ZERO, 2f, 20); }
                else { var side = new net.minecraft.world.phys.Vec3(-look.z, 0, look.x); EdgeTrees.fx(sl, 10, at.add(side.scale(2)).add(0, 2.2, 0), at.subtract(side.scale(2)).add(0, 0.6, 0), 1.4f, 40); EdgeTrees.fx(sl, 11, p.position().add(look.scale(2)), net.minecraft.world.phys.Vec3.ZERO, 1.2f, 60); EdgeTrees.fx(sl, 14, at.add(look.scale(3)).add(0, 1.5, 0), net.minecraft.world.phys.Vec3.ZERO, 3f, 60); }
            }
            case "clear" -> { for (var old : sl.getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, p.getBoundingBox().inflate(40))) old.discard(); }
            default -> {}
        }
    }

    /** The Grimoire Tower, placed far out from the pictures' spot, and looked at (client/UiShots twr_*). */
    private static net.minecraft.world.phys.Vec3 towerBack;
    private static net.minecraft.core.BlockPos towerAt;
    public static void tower(ServerPlayer p, String w) {
        ServerLevel sl = p.serverLevel();
        switch (w) {
            case "place" -> {
                towerBack = p.position();
                int gy = p.getBlockY() - 1;
                towerAt = new net.minecraft.core.BlockPos(p.getBlockX() + 300, gy - 6, p.getBlockZ());
                var t = sl.getStructureManager().get(new net.minecraft.resources.ResourceLocation(com.ironspellgrimoire.IronSpellGrimoire.MODID, "grimoire_tower")).orElse(null);
                if (t != null) t.placeInWorld(sl, towerAt, towerAt, new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(), sl.random, 2);
                look(p, towerAt.getX() + 16.5, gy + 9, towerAt.getZ() + 16.5 + 40, 180, -12);
            }
            case "hall" -> look(p, towerAt.getX() + 16.5, towerAt.getY() + 7, towerAt.getZ() + 16.5 + 8, 180, -18);
            case "ladder" -> look(p, towerAt.getX() + 16.5 - 4, towerAt.getY() + 7, towerAt.getZ() + 16.5, 90, -20);
            case "top" -> look(p, towerAt.getX() + 16.5 + 3, towerAt.getY() + 35, towerAt.getZ() + 16.5 + 3, 135, 45);
            default -> { if (towerBack != null) look(p, towerBack.x, towerBack.y, towerBack.z, 0, 0); }
        }
    }

    private static void look(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
        p.setYRot(yaw); p.setYHeadRot(yaw); p.setYBodyRot(yaw); p.setXRot(pitch);
        p.connection.teleport(x, y, z, yaw, pitch);
    }

    public static void elementCast(ServerPlayer p, String which, String w) {
        if (which.charAt(0) == 'p') { parasite(p, w); return; }
        if (which.charAt(0) == 'H') { hunger(p, w); return; }
        if (which.charAt(0) == 'T') { twins(p, w); return; }
        if (which.charAt(0) == 'A') { architect(p, w); return; }
        if ((which.charAt(0) == 'Y' || which.charAt(0) == 'M') && w.equals("tree")) { sky(p, which.charAt(0) == 'Y'); return; }
        if ((which.charAt(0) == 'o' || which.charAt(0) == 'w') && w.equals("tree")) { drive(p, which.charAt(0) == 'o'); return; }
        if (which.charAt(0) == 't' && w.equals("relictree")) {   // the Vault with its Relics branch open and two relics set
            ItemStack b = BookTree.book(p);
            BookTree.testXp(b, 1500);
            for (String s : new String[]{"a1", "a2", "a4", "a6", "c1", "c2", "c4", "c6", "v1", "v2", "v4", "v6", "r1", "r2", "r3"}) BookTree.testSet(b, s, 1);
            VaultRelics.testPut(b, VaultRelics.TWIN_HEAD, VaultRelics.STORM_DIADEM);
            BookTree.sync(p, true);
            return;
        }
        if (which.charAt(0) == 't' && w.equals("unbound")) {   // tree level 30: the Sundering Key unbound
            BookTree.testXp(BookTree.book(p), 6000);
            TreasureFx.vaultBreaker(p, 10f);
            return;
        }
        if (which.charAt(0) == 't' && w.equals("relics")) {   // the six relics in the hotbar
            for (int i = 0; i < VaultRelics.ALL.length; i++) p.getInventory().setItem(i + 1, new ItemStack(VaultRelics.item(VaultRelics.ALL[i])));
            return;
        }
        if ((which.charAt(0) == 't' || which.charAt(0) == 'J') && w.equals("tree")) {   // the Vault / the Edge part-learned, open (server/BladeTrees)
            ItemStack b = BookTree.book(p);
            BookTree.testXp(b, 1500);
            for (String s : which.charAt(0) == 't' ? new String[]{"a1", "a2", "a4", "c1", "c2", "v1", "v2", "w1"} : new String[]{"e1", "e2", "e4", "b1", "b2", "s1", "s2", "w1"}) BookTree.testSet(b, s, 1);
            BookTree.sync(p, true);
            return;
        }
        if (which.charAt(0) == 'M') { meridian(p, w); return; }
        if (which.charAt(0) == 'O' && w.equals("tree")) {   // the Ledger of Ill Luck part-learned, open
            ItemStack b = BookTree.book(p);
            BookTree.testXp(b, 1500);
            for (String s : new String[]{"p1", "p2", "t1", "t3", "c1", "c2", "a1", "a3", "n1", "s1", "l1", "l3", "w2"}) BookTree.testSet(b, s, 1);
            BookTree.sync(p, true);
            return;
        }
        if (which.charAt(0) == 'O') { omen(p, w); return; }
        if (which.charAt(0) == 'K' || which.charAt(0) == 'N') { edge(p, which.charAt(0) == 'K', w); return; }
        if (which.charAt(0) == 'Y' && w.equals("storm")) {
            faceForward(p); WindFx.spiritStorm(p, 10f);
            // turn away so the shot sees the storm from the side, not end-on down its own axis
            AstaFx.later(23, () -> {   // after the release (WindFx.STORM_RELEASE = 21)
                p.setYRot(-70); p.setYHeadRot(-70); p.setYBodyRot(-70); p.setXRot(10);
                p.connection.teleport(p.getX() - 4, p.getY(), p.getZ() + 2, -70, 10);
            });
            return;
        }
        if ("XQF".indexOf(which.charAt(0)) >= 0) { trio(p, w); return; }
        if (which.charAt(0) == 'B') { bound(p, w); return; }
        switch (w) {
            case "target" -> {
                for (var old : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, p.getBoundingBox().inflate(40))) old.discard();
                var look = p.getLookAngle().multiply(1, 0, 1).normalize();
                var z = net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
                if (z != null) {
                    var at = p.position().add(look.scale(7));
                    z.moveTo(at.x, p.getY(), at.z, 0, 0); z.setNoAi(true);
                    z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000); z.setHealth(1000);
                    p.serverLevel().addFreshEntity(z);
                }
            }
            case "gravity_bullet" -> GravityFx.gravityBullet(p, 10f);
            case "crushing_field" -> GravityFx.crushingField(p, 10f);
            case "gravity_well" -> GravityFx.gravityWell(p, 10f);
            case "gravity_lift" -> GravityFx.gravityLift(p, 10f);
            case "orbiting_mass" -> GravityFx.orbitingMass(p, 10f);
            case "repulse" -> GravityFx.repulse(p, 10f);
            case "mass_domain" -> GravityFx.massDomain(p, 10f);
            case "starfall_collapse" -> GravityFx.starfallCollapse(p, 10f);
            case "sonic_pulse" -> SoundFx.sonicPulse(p, 10f);
            case "sonic_lance" -> SoundFx.sonicLance(p, 10f);
            case "sound_barrier" -> SoundFx.soundBarrier(p, 10f);
            case "silence_field" -> SoundFx.silenceField(p, 10f);
            case "echo_chamber" -> SoundFx.echoChamber(p, 10f);
            case "tuning_strike" -> SoundFx.tuningStrike(p, 10f);
            case "thunderclap" -> SoundFx.thunderclap(p, 10f);
            case "crescendo" -> SoundFx.crescendoMode(p, 10f);
            case "final_chord" -> SoundFx.finalChord(p, 10f);
            case "brush_stroke" -> InkFx.brushStroke(p, 10f);
            case "ink_splash" -> InkFx.inkSplash(p, 10f);
            case "ink_serpent" -> InkFx.inkSerpent(p, 10f);
            case "seal_script" -> InkFx.sealScript(p, 10f);
            case "ink_beasts" -> InkFx.inkBeasts(p, 10f);
            case "ink_wave" -> InkFx.inkWave(p, 10f);
            case "masterpiece" -> InkFx.masterpieceMode(p, 10f);
            case "grand_calligraphy" -> InkFx.grandCalligraphy(p, 10f);
            case "glitch_bolt" -> ErrorFx.glitchBolt(p, 10f);
            case "corrupted_threads" -> ErrorFx.corruptedThreads(p, 10f);
            case "lag_spike" -> ErrorFx.lagSpike(p, 10f);
            case "crash_zone" -> ErrorFx.crashZone(p, 10f);
            case "error_windows" -> ErrorFx.errorWindows(p, 10f);
            case "blue_screen" -> ErrorFx.blueScreen(p, 10f);
            case "fatal_error" -> ErrorFx.fatalError(p, 10f);
            case "system_crash" -> ErrorFx.systemCrash(p, 10f);
            case "vault_volley" -> TreasureFx.vaultVolley(p, 10f);
            case "gilded_spear" -> TreasureFx.gildedSpear(p, 10f);
            case "vault_chains" -> TreasureFx.vaultChains(p, 10f);
            case "blade_wall" -> TreasureFx.bladeWall(p, 10f);
            case "blade_rain" -> TreasureFx.bladeRain(p, 10f);
            case "treasure_barrage" -> TreasureFx.treasureBarrage(p, 10f);
            case "kings_vault" -> TreasureFx.kingsVault(p, 10f);
            case "vault_breaker" -> TreasureFx.vaultBreaker(p, 10f);
            case "chain_lash" -> ChainFx.chainLash(p, 10f);
            case "binding_chain" -> ChainFx.bindingChain(p, 10f);
            case "dowsing_chain" -> ChainFx.dowsingChain(p, 10f);
            case "healing_chain" -> ChainFx.healingChain(p, 10f);
            case "judgment_chain" -> ChainFx.judgmentChain(p, 10f);
            case "stealing_chain" -> ChainFx.stealingChain(p, 10f);
            case "chain_net" -> ChainFx.chainNet(p, 10f);
            case "anchor_chain" -> ChainFx.anchorChain(p, 10f);
            case "restriction" -> ChainFx.restriction(p, 10f);
            case "thousand_chains" -> ChainFx.thousandChains(p, 10f);
            case "saw_cleave" -> HunterFx.sawCleave(p, 10f);
            case "trick_switch" -> HunterFx.trickSwitch(p, 10f);
            case "silver_shot" -> HunterFx.silverShot(p, 10f);
            case "quickstep" -> HunterFx.quickstep(p, 10f);
            case "visceral_strike" -> HunterFx.visceralStrike(p, 10f);
            case "hunters_mark" -> HunterFx.huntersMark(p, 10f);
            case "rending_spin" -> HunterFx.rendingSpin(p, 10f);
            case "blood_volley" -> HunterFx.bloodVolley(p, 10f);
            case "blood_moon_hunt" -> HunterFx.bloodMoonHunt(p, 10f);
            case "nightmare_cleave" -> HunterFx.nightmareCleave(p, 10f);
            case "erase" -> VoidFx.erase(p, 10f);
            case "null_step" -> VoidFx.nullStep(p, 10f);
            case "unmake" -> VoidFx.unmakeSpell(p, 10f);
            case "nullify" -> VoidFx.nullify(p, 10f);
            case "seam" -> VoidFx.seamSpell(p, 10f);
            case "absence" -> VoidFx.absenceSpell(p, 10f);
            case "void_lance" -> VoidFx.voidLance(p, 10f);
            case "delete" -> VoidFx.deleteSpell(p, 10f);
            case "emptiness" -> VoidFx.emptinessMode(p, 10f);
            case "origin_zero" -> VoidFx.originZero(p, 10f);
            case "coin_toss" -> GamblerFx.coinToss(p, 10f);
            case "double_or_nothing" -> GamblerFx.doubleOrNothing(p, 10f);
            case "roulette" -> GamblerFx.roulette(p, 10f);
            case "chip_shot" -> GamblerFx.chipShot(p, 10f);
            case "lucky_seven" -> GamblerFx.luckySeven(p, 10f);
            case "slot_machine" -> GamblerFx.slotMachine(p, 10f);
            case "loaded_dice" -> GamblerFx.loadedDice(p, 10f);
            case "insurance" -> GamblerFx.insurance(p, 10f);
            case "all_in" -> GamblerFx.allInMode(p, 10f);
            case "jackpot" -> GamblerFx.jackpot(p, 10f);
            case "draw_card" -> TarotFx.drawCard(p, 10f);
            case "the_magician" -> TarotFx.magicianCard(p, 10f);
            case "the_tower" -> TarotFx.towerCard(p, 10f);
            case "the_star" -> TarotFx.starCard(p, 10f);
            case "death_card" -> TarotFx.deathCard(p, 10f);
            case "wheel_of_fortune" -> TarotFx.wheelCard(p, 10f);
            case "the_hanged_man" -> TarotFx.hangedCard(p, 10f);
            case "three_card_spread" -> TarotFx.threeCardSpread(p, 10f);
            case "the_world" -> TarotFx.worldMode(p, 10f);
            case "judgement" -> TarotFx.judgementCard(p, 10f);
            case "crushing_pressure" -> AbyssFx.crushingPressure(p, 10f);
            case "anglers_lure" -> AbyssFx.anglersLure(p, 10f);
            case "abyssal_grasp" -> AbyssFx.abyssalGrasp(p, 10f);
            case "undertow" -> AbyssFx.undertowSpell(p, 10f);
            case "abyssal_dive" -> AbyssFx.abyssalDive(p, 10f);
            case "depth_charge" -> AbyssFx.depthCharge(p, 10f);
            case "leviathan" -> AbyssFx.leviathanSpell(p, 10f);
            case "hadal_weight" -> AbyssFx.hadalWeight(p, 10f);
            case "bioluminescence" -> AbyssFx.bioluminescence(p, 10f);
            case "the_trench" -> AbyssFx.theTrench(p, 10f);
            case "rivet_barrage" -> MechFx.rivetBarrage(p, 10f);
            case "thruster_dash" -> MechFx.thrusterDash(p, 10f);
            case "rocket_fist" -> MechFx.rocketFist(p, 10f);
            case "piston_stomp" -> MechFx.pistonStomp(p, 10f);
            case "bulwark_plating" -> MechFx.bulwarkPlating(p, 10f);
            case "missile_swarm" -> MechFx.missileSwarm(p, 10f);
            case "overclock" -> MechFx.overclockSpell(p, 10f);
            case "rail_cannon" -> MechFx.railCannon(p, 10f);
            case "pilot" -> MechFx.pilotMode(p, 10f);
            case "titan_buster" -> MechFx.titanBuster(p, 10f);
            case "sunbeam" -> WeatherFx.sunbeamSpell(p, 10f);
            case "phantom_slash" -> SlashFx.phantomSlash(p, 10f);
            case "crescent_cut" -> SlashFx.crescentCut(p, 10f);
            case "shadow_step_slash" -> SlashFx.shadowStepSlash(p, 10f);
            case "mincing_sphere" -> SlashFx.thousandCuts(p, 10f);   // (thousand_cuts: the Shadow Grimoire's Nightfang has that name here)
            case "cross_reaper" -> SlashFx.crossReaper(p, 10f);
            case "bleeding_edge" -> SlashFx.bleedingEdge(p, 10f);
            case "ripper_frenzy" -> SlashFx.ripperFrenzy(p, 10f);
            case "bloody_massacre" -> SlashFx.bloodyMassacre(p, 10f);
            case "downpour" -> WeatherFx.downpour(p, 10f);
            case "thunder_strike" -> WeatherFx.thunderclap(p, 10f);
            case "hailstorm" -> WeatherFx.hailstorm(p, 10f);
            case "gale" -> WeatherFx.galeSpell(p, 10f);
            case "fog_bank" -> WeatherFx.fogBank(p, 10f);
            case "cyclone" -> WeatherFx.cycloneSpell(p, 10f);
            case "rainbow" -> WeatherFx.rainbowSpell(p, 10f);
            case "eye_of_the_storm" -> WeatherFx.eyeOfTheStorm(p, 10f);
            case "cataclysm" -> WeatherFx.cataclysmSpell(p, 10f);
            case "draw_heartline" -> OverdriveFx.drawHeartline(p, 10f);
            case "pulse_cut" -> OverdriveFx.thunderDraw(p, 10f);
            case "adrenaline_rush" -> OverdriveFx.adrenalineRush(p, 10f);
            case "heartbeat" -> OverdriveFx.readPulse(p, 10f);
            case "flatline" -> OverdriveFx.flatlineThrust(p, 10f);
            case "tachycardia" -> OverdriveFx.tachycardia(p, 10f);
            case "second_wind" -> OverdriveFx.secondWind(p, 10f);
            case "ribbon_bind" -> OverdriveFx.ribbonBind(p, 10f);
            case "redline" -> OverdriveFx.lastMinute(p, 10f);
            case "final_beat" -> OverdriveFx.finalBeat(p, 10f);
            case "remnant" -> { faceForward(p); ShadowFx.testRemnant(p, p.position().add(0.6, 0, 4.5)); }   // in front of the camera
            case "rise" -> { faceForward(p); ShadowFx.rise(p, 10f); }
            case "umbral_step" -> { faceForward(p); ShadowFx.umbralStep(p, 10f); }
            case "unseen_hand" -> { faceForward(p); ShadowFx.unseenHand(p, 10f); }
            case "command_hunt" -> { faceForward(p); ShadowFx.commandHunt(p, 10f); }
            case "veil" -> ShadowFx.veil(p, 10f);
            case "challenge_knight" -> { faceForward(p); freshChallenge(p, 0); ShadowArmy.challenge(p, 0); }
            case "challenge_ravener" -> {   // the knight (now in the army) steps aside so the Ravener stands alone
                faceForward(p); freshChallenge(p, 1);
                for (var t : ShadowArmy.list(p)) ((net.minecraft.nbt.CompoundTag) t).putBoolean("eq", false);
                ShadowArmy.recallAll(p);
                ShadowArmy.challenge(p, 1);
            }
            case "beat" -> {   // the living form falls (as if beaten) - its remnant waits
                for (var s : p.serverLevel().getEntitiesOfClass(com.ironspellgrimoire.entity.ShadowSoldier.class, p.getBoundingBox().inflate(32), com.ironspellgrimoire.entity.ShadowSoldier::living)) {
                    beatenAt = s.position();
                    s.kill();
                }
            }
            case "arise" -> {   // look at its remnant, then Rise
                if (beatenAt != null) {
                    double dx = beatenAt.x - p.getX(), dz = beatenAt.z - p.getZ(), dy = beatenAt.y + 0.6 - p.getEyeY();
                    float yaw = (float) (Math.atan2(-dx, dz) * 180 / Math.PI), pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180 / Math.PI);
                    p.setYRot(yaw); p.setYHeadRot(yaw); p.setXRot(pitch);
                    p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, pitch);
                }
                ShadowFx.rise(p, 10f);
            }
            case "ranks_of_shade" -> { for (var t : ShadowArmy.list(p)) ((net.minecraft.nbt.CompoundTag) t).putBoolean("eq", true); ShadowArmy.keep(p); AstaFx.later(30, () -> ShadowFx.ranksOfShade(p, 10f)); }
            case "rally_of_the_fallen" -> ShadowFx.rallyOfTheFallen(p, 10f);
            case "status" -> { HunterAscension.testGrant(p, 6, 950); HunterAscension.openStatus(p, 0); }
            case "status_adv" -> { HunterAscension.testGrant(p, Math.max(0, HunterAscension.ADV_LEVEL - HunterAscension.level(p)), 0); HunterAscension.testJob(p, 1, false); HunterAscension.openStatus(p, 0); }
            case "status_advanced" -> { HunterAscension.testJob(p, 1, true); HunterAscension.testTitles(p, 0b10111011, 4); HunterAscension.openStatus(p, 0); }
            case "status_reset_job" -> { HunterAscension.testJob(p, 0, false); HunterAscension.testTitles(p, 0, -1); }
            case "status_job" -> { HunterAscension.testGrant(p, Math.max(0, HunterAscension.JOB_LEVEL - HunterAscension.level(p)), 0); HunterAscension.openStatus(p, 0); }   // the Job Change button
            case "job_choice" -> { HunterAscension.testJobReady(p); }   // the trial passed: the choice
            case "job_trial" -> {   // the trial begins (then ends, so it doesn't crowd the later shots)
                faceForward(p);
                HunterAscension.testJobReset(p);
                HunterAscension.handle(p, 14, 0);
                AstaFx.later(40, () -> HunterAscension.testEndReckoning(p, false));
            }
            case "market" -> HunterAscension.openMarket(p, 0);
            case "sovereigns_grip" -> { faceForward(p); ShadowFx.sovereignsGrip(p, 10f); }
            case "dread_roar" -> ShadowFx.dreadRoar(p, 10f);
            case "mantle_of_shades" -> { for (var t : ShadowArmy.list(p)) ((net.minecraft.nbt.CompoundTag) t).putBoolean("eq", true); ShadowArmy.keep(p); AstaFx.later(30, () -> ShadowFx.mantleOfShades(p, 10f)); }
            case "thousand_cuts" -> {
                faceForward(p);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.NIGHTFANG.get()));
                ShadowFx.thousandCuts(p);
            }
            case "shadow_step" -> { faceForward(p); ShadowFx.shadowStep(p, 10f); }
            case "knives" -> {   // the four knives laid out in the hotbar, the Duskglass Kris in hand with its ghost knives out
                var inv = p.getInventory();
                inv.setItem(1, new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.NIGHTFANG.get()));
                inv.setItem(2, new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.DRAGON_FANG.get()));
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.DUSKGLASS_KRIS.get()));
                ShadowFx.phantomEdges(p);
            }
            case "dragon_fang" -> {   // the Dragon Fang in hand, then its lunge
                faceForward(p);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.DRAGON_FANG.get()));
            }
            case "wyrmfang_lunge" -> { faceForward(p); ShadowFx.wyrmfangLunge(p); }
            case "vanilla_sword" -> {   // a plain diamond sword in hand: the reference the new blades are held to match
                faceForward(p);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD));
            }
            case "gilded_thorn" -> {   // the Gilded Thorn in hand (first person), in the hotbar beside the others
                faceForward(p);
                var inv = p.getInventory();
                inv.setItem(1, new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.NIGHTFANG.get()));
                inv.setItem(2, new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.DRAGON_FANG.get()));
                inv.setItem(3, new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.GILDED_THORN.get()));
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.GILDED_THORN.get()));
            }
            case "thornbite" -> { faceForward(p); ShadowFx.thornbite(p); }
            case "bloodrend" -> {   // Bloodrend in hand (first person), in the hotbar beside the others
                faceForward(p);
                p.getInventory().setItem(4, new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.BLOODREND.get()));
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.BLOODREND.get()));
            }
            case "rosewrath" -> {   // Rosewrath in hand (first person), in the hotbar beside the others
                faceForward(p);
                p.getInventory().setItem(5, new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.ROSEWRATH.get()));
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.ROSEWRATH.get()));
            }
            case "frostwing" -> {   // the Frostwing greatsword in hand (first person), in the hotbar beside the others
                faceForward(p);
                p.getInventory().setItem(6, new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.FROSTWING.get()));
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.ironspellgrimoire.registry.AddonItemRegistry.FROSTWING.get()));
            }
            case "sovereigns_verdict" -> { faceForward(p); ShadowFx.sovereignsVerdict(p); }
            case "crimson_fracture" -> { faceForward(p); ShadowFx.crimsonFracture(p); }
            case "crimson_rend" -> { faceForward(p); p.setHealth(p.getMaxHealth() * 0.3f); ShadowFx.crimsonRend(p); }
            case "sovereigns_domain" -> ShadowFx.sovereignsDomain(p, 10f);
            case "night_legion" -> { faceForward(p); ShadowFx.nightLegion(p, 10f); }
            case "gate_of_shade" -> ShadowFx.gateOfShade(p, 10f);
            case "end" -> { Moves.ends(p, GravityFx.MODE); Moves.ends(p, SoundFx.MODE); Moves.ends(p, SoundFx.BARRIER); Moves.ends(p, InkFx.MODE); Moves.ends(p, ErrorFx.MODE); Moves.ends(p, TreasureFx.MODE); Moves.ends(p, ChainFx.MODE); Moves.ends(p, HunterFx.MODE); Moves.ends(p, VoidFx.MODE); Moves.ends(p, VoidFx.ABSENCE); Moves.ends(p, GamblerFx.MODE); Moves.ends(p, GamblerFx.INSURED); Moves.ends(p, TarotFx.MODE); Moves.ends(p, TarotFx.READ); Moves.ends(p, AbyssFx.MODE); Moves.ends(p, MechFx.MODE); Moves.ends(p, MechFx.PLATING); Moves.ends(p, WeatherFx.MODE); Moves.ends(p, WeatherFx.FOG_BANK); Moves.ends(p, OverdriveFx.MODE); Moves.ends(p, ShadowFx.MODE); Moves.ends(p, SlashFx.CARNIVAL); ShadowArmy.recallAll(p); }
            default -> {}
        }
    }

    /** The Hunger Blade Grimoire's shots: every sword held (first and third person), its moves, the wheel and The Blade page. */
    private static void hunger(ServerPlayer p, String w) {
        if (w.startsWith("hold")) {   // hold<form>: that sword in the hand
            faceForward(p);
            int f = Integer.parseInt(w.substring(4));
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            HungerFx.testHold(p, f);
            return;
        }
        switch (w) {
            case "setup" -> {   // every sword grown, four carried, a target ahead
                faceForward(p);
                HungerFx.testReset(p);
                HungerFx.testUnlockAll(p);
                HungerFx.testGrowth(p, 260);
                HungerFx.testLoad(p, 7, 10, 25, 28);
                HungerFx.testHunger(p, 82);
                HungerFx.testBond(p, 140);
                HungerFx.testCalm(p);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
                for (var old : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, p.getBoundingBox().inflate(40))) old.discard();
                for (var old : p.serverLevel().getEntitiesOfClass(com.ironspellgrimoire.entity.BladeSpirit.class, p.getBoundingBox().inflate(40))) old.discard();
                for (var old : p.serverLevel().getEntitiesOfClass(com.ironspellgrimoire.entity.ThrownHungerBlade.class, p.getBoundingBox().inflate(40))) old.discard();
                for (int k = -1; k <= 1; k++) {
                    var z = net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
                    if (z == null) continue;
                    var at = p.position().add(k * 2.2, 0, 5 + Math.abs(k));
                    z.moveTo(at.x, p.getY(), at.z, 180, 0); z.setNoAi(true);
                    z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000); z.setHealth(1000);
                    p.serverLevel().addFreshEntity(z);
                }
                HungerFx.sync(p, false);
            }
            case "draw0", "draw1", "draw2", "draw3", "draw4" -> {   // each path's way of coming out
                faceForward(p);
                int f = new int[]{2, 5, 10, 15, 20}[w.charAt(4) - '0'];
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                HungerFx.testLoad(p, f, 7, 10, 25); HungerFx.testSelect(p, 0);
                HungerFx.draw(p, 10f);
            }
            case "lesson" -> { HungerFx.testReset(p); HungerFx.testUnlockAll(p); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.draw(p, 10f); HungerFx.testHunger(p, 20); }
            case "draw" -> { faceForward(p); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.draw(p, 10f); }
            case "gnash" -> { faceForward(p); HungerFx.gnash(p, 10f); }
            case "throw" -> { faceForward(p); HungerFx.testBond(p, 140); p.setShiftKeyDown(true); HungerFx.gnash(p, 10f); p.setShiftKeyDown(false); }
            case "feast" -> { faceForward(p); HungerFx.feast(p, 10f); }
            case "unleash" -> { faceForward(p); HungerFx.unleash(p, 10f); }
            case "pact" -> { faceForward(p); HungerFx.testBond(p, 230); HungerFx.unleash(p, 10f); }
            case "hungry" -> { HungerFx.testHunger(p, 20); HungerFx.sync(p, false); }
            case "starved" -> { HungerFx.testHunger(p, 4); HungerFx.sync(p, false); }
            case "fed" -> { HungerFx.testHunger(p, 82); HungerFx.sync(p, false); }
            case "page" -> { HungerFx.testHunger(p, 55); HungerFx.theBlade(p, 10f); }
            case "titles" -> { HungerFx.testBond(p, 1000); HungerFx.testDevours(p, 50); HungerFx.testTitles(p); HungerFx.handle(p, 4, 0); HungerFx.theBlade(p, 10f); }
            case "devour" -> {   // a husk near death in front, sneak-struck
                faceForward(p);
                var hs = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, p.getBoundingBox().inflate(8));
                if (!hs.isEmpty()) {
                    var z = hs.stream().min(java.util.Comparator.comparingDouble(x -> x.distanceToSqr(p))).get();
                    z.setHealth(z.getMaxHealth() * 0.1f);
                    p.setShiftKeyDown(true);
                    z.hurt(p.damageSources().playerAttack(p), 2f);
                    p.setShiftKeyDown(false);
                }
            }
            case "parry" -> {   // a husk strikes as the jaw guard catches it
                faceForward(p);
                HungerFx.testParry(p);
                var hs = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, p.getBoundingBox().inflate(8));
                if (!hs.isEmpty()) p.hurt(p.damageSources().mobAttack(hs.get(0)), 4f);
            }
            case "charge" -> { faceForward(p); HungerFx.testCharge(p); }
            case "twin" -> { HungerFx.testBond(p, 140); }
            case "sulk" -> { p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testHunger(p, 3); HungerFx.testStarvedFor(p, 70); HungerFx.draw(p, 10f); HungerFx.sync(p, false); }
            case "spirit" -> { faceForward(p); HungerFx.testBond(p, 230); HungerFx.unleash(p, 10f); }
            case "sheath" -> { p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY); }
            case "domain" -> { faceForward(p); HungerFx.hungerDomain(p, 10f); }
            case "ready" -> { HungerFx.testReset(p); root3(p); HungerFx.testGrowth(p, 50); HungerFx.sync(p, false); }
            case "page_new" -> { HungerFx.testReset(p); HungerFx.testGrowth(p, 45); root3(p); HungerFx.theBlade(p, 10f); }
            case "end" -> { p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); HungerFx.testReset(p); }
            default -> {}
        }
    }

    /** The Masked Twins Grimoire's shots: the masks worn (third person), the swap, the arts, the wheel, the menu, the trial. */
    private static void twins(ServerPlayer p, String w) {
        if ((w.startsWith("sol") || w.startsWith("nyx")) && w.length() == 4 && Character.isDigit(w.charAt(3))) {   // sol<n> / nyx<n>: that twin worn, its art n cast at the husks ahead
            faceForward(p);
            int twin = w.startsWith("sol") ? TwinsFx.SOL : TwinsFx.NYX, art = w.charAt(3) - '0';
            TwinsFx.testCooldowns(p); TwinsFx.testActive(p, twin); TwinsFx.testLoad(p, twin, art, -1, -1, -1);
            TwinsArts.cast(p, twin, art);
            return;
        }
        switch (w) {
            case "setup" -> {   // a pair well on its way: Sol 32 (two stones), Nyx 27 (one), a target ahead
                faceForward(p);
                TwinsFx.testReset(p);
                TwinsFx.testLevels(p, 32, 27);
                TwinsFx.testLoad(p, TwinsFx.SOL, 0, 2, 3, 5); TwinsFx.testLoad(p, TwinsFx.NYX, 0, 1, 2, 5);
                TwinsFx.testStones(p, 2, 1); TwinsFx.testSockets(p, 3, 1); TwinsFx.testTitles(p, 1 | 2); TwinsFx.testRes(p, 64);
                TwinsFx.testXp(p, TwinsFx.SOL, 60);
                TwinsFx.testUses(p, TwinsFx.SOL, 0, 120); TwinsFx.testUses(p, TwinsFx.SOL, 2, 260); TwinsFx.testUses(p, TwinsFx.SOL, 3, 45);
                TwinsFx.testUses(p, TwinsFx.NYX, 1, 260); TwinsFx.testUses(p, TwinsFx.NYX, 2, 70);
                TwinsFx.root(p).putIntArray("cut0", new int[]{0, 2, 0}); TwinsFx.root(p).putIntArray("cut1", new int[]{1, 0, 0});
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                for (var old : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, p.getBoundingBox().inflate(40))) old.discard();
                for (int k = -1; k <= 1; k++) {
                    var z = net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
                    if (z == null) continue;
                    var at = p.position().add(k * 2.2, 0, 6 + Math.abs(k));
                    z.moveTo(at.x, p.getY(), at.z, 180, 0); z.setNoAi(true);
                    z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000); z.setHealth(1000);
                    p.serverLevel().addFreshEntity(z);
                }
                TwinsFx.root(p).putLong("combat", p.serverLevel().getGameTime());
                TwinsFx.sync(p, false);
            }
            case "swap" -> { faceForward(p); TwinsFx.testCooldowns(p); TwinsFx.testRes(p, 100); TwinsFx.swap(p); }
            case "full" -> { TwinsFx.testSockets(p, 7, 7); TwinsFx.testLevels(p, 50, 50); TwinsFx.testActive(p, TwinsFx.SOL); TwinsFx.sync(p, false); }
            case "wearnyx" -> { TwinsFx.testActive(p, TwinsFx.NYX); TwinsFx.testCooldowns(p); TwinsFx.sync(p, false); }
            case "strike" -> { faceForward(p); TwinsArts.twinStrike(p, 10f); }
            case "eclipse" -> { faceForward(p); TwinsFx.testLevels(p, 50, 50); TwinsFx.testTrialWon(p); TwinsFx.testSockets(p, 7, 7); TwinsArts.eclipseUnion(p, 10f); }
            case "noeclipse" -> { TwinsFx.testEndEclipse(p); TwinsFx.sync(p, false); }
            case "trial" -> { faceForward(p); TwinsFx.testLevels(p, 40, 40); TwinsFx.handle(p, 6, 0); }
            case "page" -> TwinsFx.theMasks(p, 10f);
            case "echo" -> { faceForward(p); TwinsFx.testCombat(p); TwinsFx.testEcho(p); }
            case "noon" -> { faceForward(p); TwinsFx.testLevels(p, 50, 50); TwinsFx.testActive(p, TwinsFx.SOL); TwinsFx.highNoon(p, 10f); }
            case "eventide" -> { faceForward(p); TwinsFx.testLevels(p, 50, 50); TwinsFx.testActive(p, TwinsFx.NYX); TwinsFx.eventide(p, 10f); }
            case "end" -> TwinsFx.testReset(p);
            default -> {}
        }
    }

    /** A young blade: the three base stages grown. */
    private static void root3(ServerPlayer p) { HungerFx.testGrow(p, 1); HungerFx.testGrow(p, 2); HungerFx.testGrow(p, 3); }

    /** The Parasite Grimoire's shots: its arm forms (first and third person), its moves and its pages. */
    private static void parasite(ServerPlayer p, String w) {
        switch (w) {
            case "setup" -> {   // everything evolved, a full gut, empty hands, and a target ahead
                faceForward(p);
                ParasiteFx.testReset(p);
                ParasiteFx.testFill(p);
                ParasiteFx.testUnlockAll(p);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
                for (var old : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, p.getBoundingBox().inflate(40))) old.discard();
                var z = net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
                if (z != null) {
                    var at = p.position().add(0, 0, 6);
                    z.moveTo(at.x, p.getY(), at.z, 180, 0); z.setNoAi(true);
                    z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000); z.setHealth(1000);
                    p.serverLevel().addFreshEntity(z);
                }
            }
            case "form1", "form2", "form3", "form4", "form5", "form6", "form7" -> { faceForward(p); if (ParasiteFx.bulwark(p)) ParasiteFx.toggleBulwark(p); ParasiteFx.setForm(p, w.charAt(4) - '0', true); }
            case "bulwark" -> { if (ParasiteFx.form(p) != 0) ParasiteFx.setForm(p, 0, true); if (!ParasiteFx.bulwark(p)) ParasiteFx.toggleBulwark(p); }
            case "hide" -> { if (!ParasiteFx.hide(p)) ParasiteFx.toggleHide(p); ParasiteFx.setForm(p, ParasiteFx.TITAN, true); }
            case "swing" -> p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
            case "consume" -> { faceForward(p); ParasiteFx.consume(p, 10f); }
            case "marrow_barrage" -> { faceForward(p); ParasiteFx.testFill(p); ParasiteFx.marrowBarrage(p, 10f); }
            case "grasping_field" -> { faceForward(p); ParasiteFx.testFill(p); ParasiteFx.graspingField(p, 10f); }
            case "spine_storm" -> { faceForward(p); ParasiteFx.testFill(p); ParasiteFx.spineStorm(p, 10f); }
            case "spine_fire" -> { faceForward(p); ParasiteFx.setForm(p, ParasiteFx.SPINE, true); if (ParasiteFx.form(p) != ParasiteFx.SPINE) ParasiteFx.setForm(p, ParasiteFx.SPINE, true); ParasiteFx.handle(p, 4, 0); }
            case "slam" -> { faceForward(p); p.connection.teleport(p.getX(), p.getY() + 6, p.getZ(), 0, 0); AstaFx.later(2, () -> { ParasiteFx.handle(p, 5, 60); p.setDeltaMovement(0, -2, 0); p.hurtMarked = true; }); }
            case "evolution" -> { ParasiteFx.testSpent(p, 6); ParasiteFx.testStrain(p, 0); ParasiteFx.evolution(p, 0); }
            case "evolution_strain" -> { ParasiteFx.testStrain(p, ParasiteFx.HIVE); ParasiteFx.evolution(p, 0); }
            case "frenzy" -> ParasiteFx.testFrenzy(p);
            case "awaken" -> {   // everything evolved, every mutation found (three worn), the Brute strain awakened
                ParasiteFx.testUnlockAll(p); ParasiteFx.testMutations(p); ParasiteFx.testStrain(p, ParasiteFx.BRUTE); ParasiteFx.testFill(p); ParasiteFx.testCooldowns(p);
                for (int m : new int[]{ParasiteFx.TWIN, ParasiteFx.BARBED, ParasiteFx.KEEN}) if (!ParasiteFx.wears(p, m)) ParasiteFx.handle(p, 10, m);
            }
                        case "colossus" -> { ParasiteFx.testStrain(p, ParasiteFx.BRUTE); ParasiteFx.testCooldowns(p); ParasiteMoves.strainArt(p); }
            case "swarm" -> { ParasiteFx.testStrain(p, ParasiteFx.HIVE); ParasiteFx.testCooldowns(p); ParasiteMoves.strainArt(p); }
            case "apex" -> { faceForward(p); ParasiteFx.testStrain(p, ParasiteFx.HUNTER); ParasiteFx.testCooldowns(p); ParasiteMoves.strainArt(p); }
            case "final" -> { faceForward(p); ParasiteFx.testFill(p); ParasiteFx.testCooldowns(p); ParasiteMoves.finalFormStart(p); }
            case "tempest", "impaler" -> { faceForward(p); ParasiteFx.testPath(p, ParasiteFx.U_STORM, w.equals("tempest") ? 1 : 2); ParasiteFx.testFill(p); ParasiteFx.spineStorm(p, 10f); }
            case "maw", "vortex" -> { faceForward(p); ParasiteFx.testPath(p, ParasiteFx.U_FIELD, w.equals("maw") ? 1 : 2); ParasiteFx.testFill(p); ParasiteFx.graspingField(p, 10f); }
            case "seeker", "bomb" -> { faceForward(p); ParasiteFx.testPath(p, ParasiteFx.U_BARRAGE, w.equals("seeker") ? 1 : 2); ParasiteFx.testFill(p); ParasiteFx.marrowBarrage(p, 10f); }
            case "starve" -> ParasiteFx.testStarve(p);
            case "grapple" -> { faceForward(p); ParasiteMoves.grapple(p); }
            case "burrow" -> ParasiteMoves.burrow(p);
            case "collapse" -> { faceForward(p); ParasiteFx.testFill(p); ParasiteMoves.collapseCore(p, 10f); }
            case "pack" -> {}
            case "pack0", "pack1", "pack2", "pack3" -> {
                faceForward(p); ParasiteFx.testFill(p); ParasiteFx.testStrain(p, w.charAt(4) - '0'); ParasiteMoves.packCall(p, 0f);
                for (int k : new int[]{1, 10, 20}) AstaFx.later(k, () -> com.mojang.logging.LogUtils.getLogger().info("UISHOTS pack: {} brutes near after {} ticks (biomass {})",
                        p.serverLevel().getEntitiesOfClass(com.ironspellgrimoire.entity.InfectedBrute.class, p.getBoundingBox().inflate(16)).size(), k, ParasiteFx.biomass(p)));
            }
            case "sight" -> { ParasiteFx.testUnlockAll(p); ParasiteFx.testFill(p); if (!ParasiteFx.sight(p)) ParasiteFx.handle(p, 27, 0); }
            case "sight_off" -> { if (ParasiteFx.sight(p)) ParasiteFx.handle(p, 27, 0); }
            case "molt" -> { faceForward(p); ParasiteFx.testUnlockAll(p); p.setHealth(p.getMaxHealth()); p.invulnerableTime = 0; p.hurt(p.damageSources().magic(), p.getMaxHealth() * 0.8f); }
            case "network" -> {   // two nests: one a little way off, one here - then the travel menu
                ParasiteFx.testUnlockAll(p); ParasiteFx.testFill(p);
                p.connection.teleport(p.getX() + 6, p.getY(), p.getZ(), p.getYRot(), p.getXRot());
                AstaFx.later(4, () -> { ParasiteFx.handle(p, 19, 0); p.connection.teleport(p.getX() - 6, p.getY(), p.getZ(), p.getYRot(), p.getXRot());
                    AstaFx.later(4, () -> { ParasiteFx.testFill(p); ParasiteFx.handle(p, 19, 0); AstaFx.later(4, () -> ParasiteNest.sendNests(p)); }); });
            }
            case "look1", "look2", "look3" -> { ParasiteFx.testUnlockAll(p); ParasiteFx.testFill(p); if (!ParasiteFx.hide(p)) ParasiteFx.toggleHide(p); ParasiteFx.handle(p, 29, w.charAt(4) - '0'); }
            case "nest" -> { faceForward(p); ParasiteFx.testFill(p); ParasiteFx.handle(p, 19, 0); p.connection.teleport(p.getX() - 3, p.getY(), p.getZ() - 3, -45, 20); }
            case "worn" -> { ParasiteFx.testUnlockAll(p); if (!ParasiteFx.bulwark(p)) ParasiteFx.toggleBulwark(p); ParasiteFx.root(p).putFloat("limb", 18f); ParasiteFx.testEaten(p, 1600); }
            case "end" -> { ParasiteFx.testReset(p); }
            default -> {}
        }
    }

    /** One Blood spell, cast where the player looks. */
    public static void bloodSpell(ServerPlayer p, String which) {
        switch (which) {
            case "thorned_veins" -> BloodFx.thornedVeins(p, 10f);
            case "red_tide" -> BloodFx.redTide(p, 10f);
            case "blood_pact" -> BloodFx.bloodPact(p, 10f);
            case "gauge" -> {
                ItemStack book = new ItemStack(AddonItemRegistry.BLOOD_GRIMOIRE.get());
                CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("spellbook", 0, book));
                BloodFx.showGauge(p, 68f);
            }
            case "moonfall" -> { p.setXRot(5); BloodFx.scarletMoon(p, 10f); }
            case "overflow" -> BloodFx.showGauge(p, 132f);
            case "throne" -> IceFx.iceThrone(p, 10f);
            case "hemorrhage" -> BloodFx.hemorrhage(p, 10f);
            case "sanguine_volley" -> BloodFx.sanguineVolley(p, 10f);
            case "crimson_bulwark" -> BloodFx.crimsonBulwark(p, 10f);
            case "prison" -> {   // a still zombie straight ahead to hold
                var look = p.getLookAngle().multiply(1, 0, 1).normalize();
                var z = net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
                if (z != null) {
                    var at = p.position().add(look.scale(6));
                    z.moveTo(at.x, p.getY(), at.z, 0, 0); z.setNoAi(true);
                    p.serverLevel().addFreshEntity(z);
                    p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, z.position().add(0, 1, 0));
                }
                BloodFx.transfusion(p, 10f);
            }
            case "master" -> {   // the equipped Blood Grimoire mastered, with a path or two chosen (the book pictures)
                ItemStack bk = io.redspace.ironsspellbooks.api.util.Utils.getPlayerSpellbookStack(p);
                if (bk == null) return;
                net.minecraft.nbt.CompoundTag mt = new net.minecraft.nbt.CompoundTag(); mt.putInt("xp", 10_000_000);
                bk.getOrCreateTag().put(GrimoireMastery.masteryTag(), mt);
                BloodPaths.choose(p, "crimson_edge", 1);
                BloodFx.setMoonCount(p, 25);   // and an awakened Moon for the mode pictures
            }
            case "exsanguinate" -> {   // two still zombies to draw from
                p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
                var look = p.getLookAngle().multiply(1, 0, 1).normalize();
                var right = new net.minecraft.world.phys.Vec3(-look.z, 0, look.x);
                for (int i = -1; i <= 1; i += 2) {
                    var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(p.serverLevel());
                    if (z == null) continue;
                    var at = p.position().add(look.scale(3.5)).add(right.scale(i * 1.6));
                    z.moveTo(at.x, p.getY(), at.z, 0, 0);
                    z.setNoAi(true);
                    z.setHealth(z.getMaxHealth());
                    p.serverLevel().addFreshEntity(z);
                }
                BloodFx.exsanguinate(p, 4f);
            }
            default -> BloodFx.crimsonEdge(p, 10f);
        }
    }

    /** Dante, standing four blocks in front of the camera (facing it, or turned away), for a look at his cloak. */
    public static void dante(ServerPlayer p, boolean back, boolean flare) {
        p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);   // Peaceful would delete him at once
        for (var e : p.serverLevel().getEntitiesOfClass(com.ironspellgrimoire.entity.Dante.class, p.getBoundingBox().inflate(30))) e.discard();
        var d = com.ironspellgrimoire.registry.AddonEntities.DANTE.get().create(p.serverLevel());
        if (d == null) return;
        var look = p.getLookAngle().multiply(1, 0, 1).normalize();
        var at = p.position().add(look.scale(4.2));
        float face = (float) Math.toDegrees(Math.atan2(look.x, -look.z)) + (back ? 180 : 0);
        d.moveTo(at.x, p.getY(), at.z, face, 0);
        d.setYHeadRot(face); d.yBodyRot = face;
        d.setNoAi(true);
        p.serverLevel().addFreshEntity(d);
        if (flare) d.setPose(BossKit.P_RAISE);
    }

    /**
     * The rivals' pictures: all five (and a Legionnaire) in a row in front of the camera - facing it, turned away, or
     * mid-fight (Seren's parry, Brannoch's horn, Alder kneeling as he yields, Wren casting, Mira foreclosing, the
     * standard-bearer) - or cleared away.
     */
    public static void rivals(ServerPlayer p, String what) {
        p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);   // Peaceful would delete them at once
        var sl = p.serverLevel();
        for (var e : sl.getEntitiesOfClass(com.ironspellgrimoire.entity.Rival.class, p.getBoundingBox().inflate(40))) e.discard();
        for (var e : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(40))) e.discard();   // and whatever earlier pictures left
        if (what.equals("clear")) return;
        boolean back = what.equals("back"), act = what.equals("action");
        java.util.List<net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob>> types = java.util.List.of(
                com.ironspellgrimoire.registry.AddonEntities.SEREN_VALE.get(), com.ironspellgrimoire.registry.AddonEntities.BRANNOCH_TOR.get(),
                com.ironspellgrimoire.registry.AddonEntities.TOR_LEGIONNAIRE.get(), com.ironspellgrimoire.registry.AddonEntities.ALDER_BELLMAR.get(),
                com.ironspellgrimoire.registry.AddonEntities.WREN_BELLMAR.get(), com.ironspellgrimoire.registry.AddonEntities.MIRA_HOLLOWELL.get());
        var look = p.getLookAngle().multiply(1, 0, 1).normalize();
        var side = new net.minecraft.world.phys.Vec3(-look.z, 0, look.x);
        float face = (float) Math.toDegrees(Math.atan2(look.x, -look.z)) + (back ? 180 : 0);
        for (int i = 0; i < types.size(); i++) {
            var m = types.get(i).create(sl);
            if (m == null) continue;
            var at = p.position().add(look.scale(6.5)).add(side.scale((i - 2.5) * 2.1));
            m.moveTo(at.x, p.getY(), at.z, face, 0);
            m.setYHeadRot(face); m.yBodyRot = face; m.yBodyRotO = face; m.yHeadRotO = face;
            m.setNoAi(true);
            sl.addFreshEntity(m);
            if (!act) continue;
            if (m instanceof com.ironspellgrimoire.entity.SerenVale r) r.setFlag(SerenAI.PARRY);
            if (m instanceof com.ironspellgrimoire.entity.BrannochTor r) r.setPose(BossKit.P_RAISE);
            if (m instanceof com.ironspellgrimoire.entity.TorLegionnaire l) l.setBearer(true);
            if (m instanceof com.ironspellgrimoire.entity.AlderBellmar r) r.setFlag(com.ironspellgrimoire.entity.Rival.YIELDED);
            if (m instanceof com.ironspellgrimoire.entity.WrenBellmar r) r.setPose(BossKit.P_CAST);
            if (m instanceof com.ironspellgrimoire.entity.MiraHollowell r) r.setFlag(MiraAI.FORECLOSE);
        }
    }

    /** The Architect of Ruin's pictures: a fortress well on its way, Siege Mode, the Citadel. */
    public static void architect(ServerPlayer p, String w) {
        switch (w) {
            case "setup" -> {   // book level 6 (4x4 plan), eleven rooms with three pairs, a garrison of four, two banners waiting
                faceForward(p);
                FortressFx.testReset(p);
                FortressFx.testLevel(p, 6);
                FortressFx.testUnlockAll(p);
                FortressFx.testStone(p, 100000);
                int[][] plan = {{FortressFx.BARRACKS, 0}, {FortressFx.CHAPEL, 1}, {FortressFx.WATCHTOWER, 2}, {FortressFx.OBSERVATORY, 3},
                        {FortressFx.ARMOURY, 5}, {FortressFx.FORGE, 6}, {FortressFx.ARCANUM, 7}, {FortressFx.GATEHOUSE, 10}, {FortressFx.WAR_ROOM, 11},
                        {FortressFx.WORKSHOP, 12}, {FortressFx.LIBRARY, 15}};
                for (int[] r : plan) FortressFx.handle(p, 1, r[0] * 100 + r[1]);
                for (int k = 0; k < 3; k++) FortressFx.handle(p, 1, FortressFx.BARRACKS * 100);
                for (int k = 0; k < 2; k++) FortressFx.handle(p, 1, FortressFx.FORGE * 100);
                FortressFx.handle(p, 1, FortressFx.WATCHTOWER * 100);
                FortressFx.handle(p, 3, 0 * 100 + FortressFx.FORGE + 1); FortressFx.handle(p, 3, 1 * 100 + FortressFx.ARMOURY + 1);
                FortressFx.handle(p, 3, 2 * 100 + FortressFx.ARCANUM + 1); FortressFx.handle(p, 3, 3 * 100 + FortressFx.CHAPEL + 1);
                for (String b : new String[]{"minecraft:zombie", "minecraft:skeleton", "minecraft:witch", "minecraft:ravager"}) { FortressSiege.testBanner(p, b); FortressFx.handle(p, 4, 0); }
                FortressSiege.testKills(p, 1, 90); FortressSiege.testKills(p, 2, 30); FortressSiege.testKills(p, 4, 210);
                FortressFx.handle(p, 6, 1 * 100 + FortressFx.FORGE + 1);
                FortressSiege.testBanner(p, "minecraft:pillager"); FortressSiege.testBanner(p, "minecraft:spider");
                FortressFx.testRoot(p).putInt("stone", 236);
                FortressFx.testRoot(p).putFloat("xp", FortressFx.need(6) * 0.6f);
                FortressFx.testRoot(p).putBoolean("toured", true);
                FortressFx.testClearCds(p);
                FortressFx.sync(p, false);
            }
            case "siege" -> { FortressFx.testClearCds(p); FortressFx.siegePage(p, 10f); }
            case "breach" -> {   // Hold the Gate, then a wall on the left broken by a foe
                FortressFx.handle(p, 12, FortressSiege.HOLD);
                var wall = FortressSiege.testWallList(p).stream().filter(x -> x.isAlive() && x.kind() == com.ironspellgrimoire.entity.FortressWall.WALL && x.getX() > p.getX() + 3).findFirst().orElse(null);
                var foe = net.minecraft.world.entity.EntityType.ZOMBIE.create(p.serverLevel());
                if (wall != null && foe != null) { foe.moveTo(wall.getX(), wall.getY(), wall.getZ()); wall.hurt(foe.damageSources().mobAttack(foe), 100000); }
            }
            case "line", "horseshoe" -> {
                FortressSiege.endAll(p, false);
                faceForward(p);
                FortressFx.handle(p, 10, w.equals("line") ? FortressFx.LINE : FortressFx.HORSESHOE);
                FortressFx.testClearCds(p);
                FortressFx.siegePage(p, 10f);
            }
            case "citadel" -> { FortressSiege.endAll(p, false); FortressFx.handle(p, 10, FortressFx.RING); FortressFx.testLevel(p, 10); FortressFx.testClearCds(p); FortressFx.citadelPage(p, 10f); }
            case "clear" -> { FortressFx.testReset(p); FortressFx.sync(p, false); }
            case "page" -> FortressFx.sync(p, true);
            default -> {}
        }
    }

    /** The Architect's room spells for the pictures: a husk 7 blocks ahead (made once), the room's spell cast at it. */
    public static void architect(ServerPlayer p, int room) {
        ServerLevel sl = p.serverLevel();
        var tag = "isg_ui_arch";
        var old = sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(30), m -> m.getPersistentData().getBoolean(tag));
        if (room < 0) { for (var m : old) m.discard(); return; }
        boolean place = room == 99;
        faceForward(p);
        net.minecraft.world.entity.Mob h = old.isEmpty() ? null : old.get(0);
        if (h == null) {
            for (var m : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(30))) m.discard();
            h = net.minecraft.world.entity.EntityType.HUSK.create(sl);
            if (h == null) return;
            var look = p.getLookAngle().multiply(1, 0, 1).normalize();
            var at = p.position().add(look.scale(7));
            h.moveTo(at.x, p.getY(), at.z, p.getYRot() + 180, 0);
            h.setNoAi(true);
            h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500); h.setHealth(500);
            h.getPersistentData().putBoolean(tag, true);
            sl.addFreshEntity(h);
        }
        h.setHealth(500);
        if (!place) FortressSpells.cast(p, room, h.position().add(0, 0.1, 0), false);
    }

    /** The reworked effects for the pictures: a husk 7 blocks ahead (the Architect's), the right grimoire, then the move. */
    public static void showcase(ServerPlayer p, String what) {
        ServerLevel sl = p.serverLevel();
        String[] w = what.split(":");
        if (w[0].equals("clear")) { architect(p, -1); BoundFx.testReset(p); VectorFx.testReset(p); OmenFx.testReset(p); MeridianFx.testReset(p); sl.setDayTime(6000); sl.getServer().setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true); return; }
        equip(p, w[0].charAt(0));
        if (sl.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) { sl.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true); sl.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, sl.getServer()); }   // a husk vanishes the moment it spawns in Peaceful (and no slimes wandering in)
        var old = sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(30), m -> m.getPersistentData().getBoolean("isg_ui_arch"));
        if (old.isEmpty()) { architect(p, 99); old = sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(30), m -> m.getPersistentData().getBoolean("isg_ui_arch")); }
        if (old.isEmpty()) return;
        var h = old.get(0);
        { var mh = h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);   // a dummy that lives through every blast aimed at it
          java.util.UUID id = java.util.UUID.fromString("7a1e0000-0000-4000-8000-0000000000aa");
          if (mh != null && mh.getModifier(id) == null) mh.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(id, "UI dummy", 2000, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION)); }
        h.setHealth(h.getMaxHealth()); h.invulnerableTime = 0;
        faceForward(p);
        { var look = p.getLookAngle().multiply(1, 0, 1).normalize(); var at = p.position().add(look.scale(7)); h.teleportTo(at.x, p.getY(), at.z); h.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO); }
        h.setInvulnerable(w[1].length() > 2 && w[1].charAt(1) == '_');   // the effect pictures: the dummy must outlive the blasts and seekers aimed at it
        if (w[1].startsWith("o_")) { OmenFx.showcase(p, h, w[1].substring(2)); return; }
        if (w[1].startsWith("cal") && w[1].length() > 3 && Character.isDigit(w[1].charAt(3))) { OmenFx.testForce = Integer.parseInt(w[1].substring(3)); OmenFx.calamity(p, h, false); return; }
        if (w[1].startsWith("q_")) { FuseFx.showcase(p, h, w[1].substring(2)); return; }
        if (w[1].startsWith("f_")) { ForeseenFx.showcase(p, h, w[1].substring(2)); return; }
        if (w[1].startsWith("b_")) { BoundFx.showcase(p, h, w[1].substring(2)); return; }
        switch (w[1]) {
            case "hit" -> AstaFx.damage(p, h, 12f, "ui_hit");
            case "star" -> { sl.setDayTime(6000); MeridianFx.testReset(p); MeridianFx.hearthStar(p, 10f); }
            case "flare" -> MeridianFx.haughtyFlare(p, 10f);
            case "wave" -> { sl.setDayTime(6000); MeridianFx.noonwave(p, 10f); }
            case "reaver" -> { MeridianFx.callDayreaver(p, 10f); }
            case "mcleave" -> MeridianFx.cleave(p, h, 4f);
            case "lamp" -> { sl.setDayTime(18000); MeridianFx.lamplight(p, 10f); }
            case "warm" -> MeridianFx.warmHands(p, 10f);
            case "coal" -> MeridianFx.lastCoal(p, 10f);
            case "zenith" -> { sl.setDayTime(6000); MeridianFx.testReset(p); MeridianFx.zenithUnbound(p, 10f); }
            case "step" -> VectorFx.recoilStep(p, 10f);
            case "pburst" -> VectorFx.burstPlasma(p, h.position().add(0, 2.5, 0).subtract(p.getLookAngle().multiply(1, 0, 1).normalize().scale(2)), 1f);
            case "return" -> VectorFx.returnToSender(p, 10f);
            case "redirect" -> VectorFx.redirect(p, 10f);
            case "gust" -> VectorFx.pressureGust(p, 10f);
            case "plasma" -> VectorFx.plasmaPoint(p, 10f);
            case "wind" -> VectorFx.windVector(p, 10f);
            case "absolute" -> VectorFx.vectorAbsolute(p, 10f);
            case "omen_bar" -> { OmenFx.testSet(h, 70f, 0f); }
            case "calamity" -> { OmenFx.testForce = 0; OmenFx.calamity(p, h, false); }
            case "flurry" -> { BoundFx.draw(p, false); BoundFx.demonFlurry(p, 10f); }
            case "reach" -> BoundFx.demonsReach(p, 10f);
            case "seraph" -> { BoundFx.testReset(p); BoundFx.awaken(p, false); }
            case "feathers" -> SeraphFx.feathers(p, 10f);
            case "cleave" -> SeraphFx.wingCleave(p, 10f);
            case "lance" -> SeraphFx.saltLance(p, 10f);
            case "verdict" -> SeraphFx.verdict(p, 10f);
            case "descent" -> SeraphFx.fallOfHeaven(p, 10f);
            default -> {}
        }
    }

    /** A pose bench for checking how a weapon is held: an armour stand (arms showing) holding it, seen from the front,
     *  from its right side and from above. which = "katana|heart:front|side|top"; "clear" takes the stand away. */
    public static void poseBench(ServerPlayer p, String which) {
        ServerLevel sl = p.serverLevel();
        for (var a : sl.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, p.getBoundingBox().inflate(40), x -> x.getPersistentData().getBoolean("isg_ui_pose"))) a.discard();
        if (which.equals("clear")) return;
        String[] w = which.split(":");
        net.minecraft.world.phys.Vec3 c = new net.minecraft.world.phys.Vec3(Math.floor(p.getX()) + 0.5, p.getY(), Math.floor(p.getZ()) + 30.5);
        var st = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(sl);
        if (st == null) return;
        st.moveTo(c.x, c.y, c.z, 0, 0);   // facing +Z (south)
        st.setShowArms(true); st.setNoBasePlate(true); st.setNoGravity(true);
        st.getPersistentData().putBoolean("isg_ui_pose", true);
        st.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(w[0].equals("katana") ? AddonItemRegistry.DEMON_KATANA.get() : AddonItemRegistry.HEARTLINE.get()));
        sl.addFreshEntity(st);
        switch (w[1]) {
            case "front" -> p.teleportTo(sl, c.x, c.y, c.z + 3.2, 180, 8);
            case "side" -> p.teleportTo(sl, c.x - 3.2, c.y, c.z, -90, 8);   // on its right hand side (it faces +Z, so its right is -X)
            default -> p.teleportTo(sl, c.x, c.y + 4.2, c.z + 0.2, 180, 89);
        }
    }

    /** The sword in hand, looking straight ahead (for the first-person calibration shots). */
    public static void hold(ServerPlayer p, String which) {
        for (var a : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(30))) a.discard();
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(which.equals("katana") ? AddonItemRegistry.DEMON_KATANA.get() : AddonItemRegistry.HEARTLINE.get()));
        p.setXRot(0);
    }
}
