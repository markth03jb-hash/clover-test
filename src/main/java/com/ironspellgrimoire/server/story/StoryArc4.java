package com.ironspellgrimoire.server.story;

import com.ironspellgrimoire.server.boss.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.progression.*;
import com.ironspellgrimoire.server.stellar.*;

import static com.ironspellgrimoire.server.story.StoryArc1.give;
import static com.ironspellgrimoire.server.story.StoryArc1.tag;
import static com.ironspellgrimoire.server.story.StoryArc1.title;

import com.ironspellgrimoire.entity.Militia;
import com.ironspellgrimoire.entity.StoryNpc;
import com.ironspellgrimoire.entity.WildFolk;
import com.ironspellgrimoire.registry.AddonEntities;
import com.ironspellgrimoire.registry.AddonItemRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * ASHFALL, Arc IV: The Fallen Star. The star that fell on Emberfall has slept in Ilsa since she broke out of Sallow's
 * cage; now it stirs - and its stirring is what woke the dark under the world in Arc III.
 * <ol start="0">
 *   <li><b>Embers on the Wind:</b> Lanternmere, the village Ilsa saved, scorched in star shapes, cold white fires in the
 *       scorches. Three scorches to look at; the dark comes up at the last one. Corvin fears she's losing herself.</li>
 *   <li><b>The Crater:</b> the Fallen Star's crater beyond Emberfall. Two waves of Hollowfolk on the slopes, then the
 *       heart, with the Brand burning: a vision - the star fell fleeing something. Brand III, Star Spark.
 *       (Arc III: if the party went down for the Mirefolk, Old Sedge guides you here.)</li>
 *   <li><b>The Hunters:</b> back in Lanternmere, the Veiled Choir come for Ilsa - three waves, then their Precentor.
 *       Corvin is wounded. Flare Step. (Arc III: if the party held Ashwick, Reeve Maren's militia stand with you.)</li>
 *   <li><b>Ilsa</b> (ch4): the Broken Hill - share the star (Halo) or seal it in her (Star Seal). Brand IV.</li>
 *   <li><b>The Thing It Fled</b> (ch5): Emberfall Ridge - three waves of Reachers, then hold Ilsa's light for 60 s
 *       while the Maw tastes it.</li>
 *   <li><b>Last Light</b> (ch6): the heart-stone in the dark - the Starless Maw (MawAI). At 2/3 it puts every light
 *       out, and the star wakes: Brand V, Starborn. Its death, then the ending (Share: Ilsa lives with half a star;
 *       Seal: she sleeps under the stones, the star asleep in her).</li>
 * </ol>
 */
public final class StoryArc4 {
    private StoryArc4() {}

    public static final String ARC = "ARC IV - THE FALLEN STAR";
    public static final String[] TITLES = {"Embers on the Wind", "The Crater", "The Hunters", "Ilsa", "The Thing It Fled", "Last Light", "", "The Fallen Star"};
    public static final String[] TEXT = {
            "Word from Lanternmere: a village saved from the Hollowfolk by a girl made of light. The fires she left are still burning - white, and cold. Ilsa is there.",
            "Every fragment of the star that fell on Emberfall is rising out of its crater. Go to the heart of it, with the Brand burning, and see what it shows you.",
            "Someone has been buying the star-marked for years: the Choir. Now they have come for Ilsa themselves. Hold Lanternmere.",
            "On the Broken Hill above Lanternmere, Ilsa is turning to light. The star can't stay in her much longer as she is. Decide - together - what to do with it.",
            "The stars are going out over Emberfall Ridge, one by one, from the north. The thing the star fled has found it. Hold the ridge - and hold Ilsa's light while it reaches for her.",
            "The Maw has torn the crater's heart-stone out of the world and taken it into the dark, with Ilsa on it. Follow. Stand in the last light. End it.",
            "", "The Starless Maw is gone, and the stars it ate are back in the sky. ARC IV - THE FALLEN STAR - complete."};

    // ================================================================== the scenes
    public static List<String[]> scene(String id, Story.Party pt) {
        boolean down = pt.flag("arc3down"), hold = pt.flag("arc3hold");
        return switch (id) {
            case "lantern_arrive" -> Story.lines(
                    "narrator", "Lanternmere was meant to burn. The Hollowfolk came up under it three nights ago. It didn't burn.",
                    "narrator", "Every cottage stands. But the green is scorched in the shapes of stars - five-pointed burns, white as frost - and in the heart of each one a fire still flickers. It gives no heat at all.",
                    "corvin", "She did this. Ilsa. ...Look at the scorches - one at a time. I want to know what she's become before we find her.");
            case "scorch_1" -> Story.lines(
                    "narrator", "The cold fire leans toward your arm when you come near, the way a dog leans toward a hand.",
                    "corvin", "It knows the Brand. Of course it does. Same sky.");
            case "scorch_2" -> Story.lines(
                    "narrator", "Pressed into the white ash, small and bare: footprints. They walk into the scorch. None walk out.",
                    "corvin", "She was standing in the middle of it when it burned. And she walked away. Somehow.");
            case "scorch_3" -> Story.lines(
                    "narrator", "The third fire gutters - and the ground under it groans. Something underneath has smelt the light.",
                    "corvin", "Hollowfolk! They're following it - whatever she's carrying, they're following it up!");
            case "ilsa_found" -> Story.lines(
                    "ilsa", "...You came. I knew you'd come. I could feel the Brand from the road - like a second heartbeat.",
                    "ilsa", "They came up out of the ground, the Hollow things, and I just - opened. Like a door. All that light. I didn't decide to.",
                    "corvin", "Ilsa. Your hands.",
                    "narrator", "Her fingers are translucent to the second knuckle, lit from inside like a lantern.",
                    "ilsa", "It's the star. The one that fell on us. It's been sleeping in me since the cage. It's awake now. And it's frightened.",
                    "corvin", "(quietly, to you) I've seen this before. In knights who carried a mark too long. They stop being people one bright piece at a time.",
                    "ilsa", "Then help me understand it. It keeps showing me the crater. Home. Emberfall. It wants to go back.");
            case "crater_arrive" -> down ? Story.lines(
                    "narrator", "The crater beyond Emberfall is glowing. Pieces of the star hang over it like lanterns no one lit.",
                    "sedge", "The Fenwater clans remember who came down for them. When we heard where you were going, we came up to meet you.",
                    "sedge", "The Hollow are thick on the slopes - they smell the star too. Follow the reeds; my people have marked a way through them.",
                    "corvin", "Bless you, old man. To the heart, then.")
                    : Story.lines(
                    "narrator", "The crater beyond Emberfall is glowing. Pieces of the star hang over it like lanterns no one lit.",
                    "corvin", "The Hollow are thick on the slopes. They smell it too. Cut a way down to the heart.",
                    "ilsa", "Hurry. It's - it's pulling. Like the tide.");
            case "crater_clear" -> Story.lines(
                    "corvin", "That's the last of them on the slopes. Go down. Let the Brand burn when you stand in the heart.",
                    "ilsa", "It wants you to see. It's been trying to show me for days, and I can't hold it all.");
            case "vision" -> Story.lines(
                    "narrator", "The Brand catches. White fire runs up your arm - and the crater is gone.",
                    "star", "...dark. Before the dark, a sky. Before the sky, a hunger with no edge to it.",
                    "narrator", "You are falling. You are a star, and you are falling, and behind you something vast and lightless is swallowing the stars you fell from, one by one.",
                    "star", "We ran. We fell. We hid in the ash and in the girl. But it follows light the way water follows the low ground. It is already under your world.",
                    "narrator", "Under the world: the Mother Below, fleeing upward in Arc III. Not hunting. Running. From the same thing.",
                    "star", "Starless. Mouth. Maw. You have no word for it. Take a spark of us. You will need it.",
                    "narrator", "BRAND III - STAR SPARK. Your spells leave star marks on what they hit while the Brand burns.");
            case "vision_after" -> Story.lines(
                    "ilsa", "You saw it too. The thing behind it. Tell me you saw it.",
                    "corvin", "...I followed falling stars for twenty years. It never once crossed my mind to ask what they were falling from.");
            case "hunters_begin" -> hold ? Story.lines(
                    "narrator", "Dusk over Lanternmere. White veils between the trees - dozens of them.",
                    "maren", "You held my village. I'm returning the favour - my scouts saw them on the road two days ago. Every pike I have is with you tonight.",
                    "corvin", "The Choir. The ones who bought the star-marked from Vey. They've come for her themselves.",
                    "ilsa", "They're so quiet. They don't even breathe.")
                    : Story.lines(
                    "narrator", "Dusk over Lanternmere. White veils between the trees - dozens of them.",
                    "corvin", "The Choir. The ones who bought the star-marked from Vey. They've come for her themselves.",
                    "ilsa", "They're so quiet. They don't even breathe.");
            case "corvin_wounded" -> Story.lines(
                    "narrator", "A Cantor's thread of drained light finds Corvin's chest. He goes down on one knee, grey to the lips.",
                    "corvin", "I'm all right. I'm - it took the light out of me. Like a lamp blown out. Keep them off her. Don't you dare look at me - keep them OFF HER.");
            case "precentor_comes" -> Story.lines(
                    "precentor", "Child of the falling light. We have come so far for you. Your star is a wound in the sky, and we are the needle and the thread.",
                    "precentor", "Give her to us, little brand. We will close her gently. No one need be lit any longer.",
                    "ilsa", "No. Not again. Never again.");
            case "hunters_won" -> Story.lines(
                    "narrator", "The Precentor's veil falls empty to the ash. Under it there is nothing - only a little grey light that drains away into the ground.",
                    "corvin", "(breathing hard) ...Hollow. All of them. Empty as the Mother's children. Somebody made them.",
                    "ilsa", "The star knows that light. It's afraid of it. The thing it fled - they serve it. They're feeding it.",
                    "narrator", "Your arm flares, and for a heartbeat you are somewhere else - three steps away, with no road between. FLARE STEP: sneak and press the Brand key while it burns.",
                    "ilsa", "I'm going up the old hill road tonight. I need to hear it without anyone else in the way. ...Come in the morning. Please.");
            case "hill_arrive" -> Story.lines(
                    "narrator", "Morning. The hill above Lanternmere has split in two in the night, as if something tried to climb out of it. White fire burns in the crack.",
                    "corvin", "(leaning on a staff, grey still) She's at the top. In the stones. ...There are veils on the slope. The Choir didn't all leave.");
            case "hill_clear" -> Story.lines(
                    "corvin", "That's the last of them. Go up. I'll - I'll be a minute behind you.");
            case "ilsa_choice" -> Story.lines(
                    "narrator", "Ilsa sits in the broken ring of stones. Half of her is light now - her arm, her shoulder, the side of her face. Her eyes are gold.",
                    "ilsa", "It's not trying to hurt me. It's just... too big. It's a star. It wasn't meant to fit in a girl from Emberfall.",
                    "ilsa", "It says there are two ways. It can be shared - half of it goes into your Brand, and it speaks to both of us. Or the Brand can close round it - seal it in me, quiet, the way the Brand holds the fire.",
                    "corvin", "Shared, it spreads the weight - and it spreads the danger. Sealed, she keeps her own face, and carries it alone. There's no wrong answer. Just a different one.",
                    "ilsa", "...Decide with me. Please. I don't want to choose this by myself.");
            case "share_after" -> Story.lines(
                    "narrator", "You take her hand. The light runs out of her arm and into yours, along the Brand, and the Brand drinks it - half of a star.",
                    "star", "...Two of you. Good. Two can hold more than one. Listen, both of you: the Maw is close.",
                    "ilsa", "(her face her own again, nearly) I can breathe. It's lighter. You can hear it too, can't you?",
                    "narrator", "BRAND IV - HALO. While the Brand burns, a halo of light takes one blow for you every 8 seconds. In time, the star will wake fully in you: Starborn.");
            case "seal_after" -> Story.lines(
                    "narrator", "You lay your arm against hers. The Brand closes round the light in her like a hand round a candle - and holds.",
                    "ilsa", "(very quiet) ...It's still there. I can feel it, asleep. But it's mine to carry now. Mine.",
                    "corvin", "Then we'll carry you. That's how this works.",
                    "narrator", "BRAND IV - STAR SEAL. While the Brand burns, foes your star marks strike hit 30% softer for 3 s. Ilsa will fight beside you at the end.");
            case "ridge_arrive" -> Story.lines(
                    "narrator", "Dusk on Emberfall Ridge. Below, Lanternmere's watch-fires. Above - the stars are going out. Not setting. Going out, one by one, from the north.",
                    "ilsa", (share(pt) ? "We both feel it, don't we? " : "") + "It's here. It's been following the light the whole way down, and now it's found the end of the trail. Me.",
                    "corvin", "Then it can come through us. Hands out of the ground - there! Cut them down!");
            case "maw_tastes" -> Story.lines(
                    "narrator", "The last star over the ridge goes out. Something leans down out of the dark sky - not a face. A mouth, ringed in glass, as wide as the hill.",
                    "star", "IT TASTES US. HOLD THE LIGHT. HOLD HER.",
                    "ilsa", "It's pulling - it's pulling it out of me - don't let go of me!",
                    "corvin", "Stand round her! Whatever comes up out of the ground, cut it! Hold for as long as it takes!");
            case "maw_comes" -> Story.lines(
                    "narrator", "The mouth closes on nothing - and the ground under the ridge tears. The crater's heart-stone rises out of the world, Ilsa on it, up into the dark.",
                    "corvin", "ILSA! ...It's taken the stone. Taken her. The light's still on it - I can see it, way up. We can follow the light.",
                    "star", "WE ARE HERE. FOLLOW. THE LAST LIGHT IS STILL OURS.");
            case "heart_arrive" -> Story.lines(
                    "narrator", "No sky. No ground but this - a disc of pale stone hanging in the dark, eight white fires round it, and at its heart, Ilsa, burning.",
                    "ilsa", "You came. You came all the way up. ...It's right there. Behind the last stars. Don't look at it too long.",
                    "narrator", "The dark opens. The Starless Maw.");
            case "star_wakes" -> Story.lines(
                    "narrator", "Every light goes out. The fires, the stone, the Brand in your arm - cold. Dark. The Maw breathes in.",
                    "ilsa", share(pt) ? "No - no, it's half yours, it's ALWAYS been half yours - take it, take all of it!" : "I'm letting go of the seal. Take it. It was never meant to sleep. Wake up!",
                    "star", "WE ARE NOT ONLY A LIGHT. WE ARE A STAR. AND A STAR IS BORN, NOT GIVEN.",
                    "narrator", "BRAND V - STARBORN. Wings of light, a halo of stars, and the star moves on the Brand key while it burns. Light it - now.");
            case "ending_share" -> Story.lines(
                    "narrator", "The Maw gives the stars back as it dies. They go up out of it like sparks off a fire - and stay, all of them, where they belong.",
                    "narrator", "The heart-stone drifts down onto the Broken Hill as gently as a leaf. Ilsa walks off it on her own feet.",
                    "ilsa", "Half of it's still in me. Half's in you. ...It's quieter now. It's not running any more. Neither am I.",
                    "corvin", "Lanternmere's going to need a watch-light. I think it's got one.",
                    "narrator", "Ilsa stays in Lanternmere. On clear nights the cold white fires in its scorches burn a little warmer. ARC IV - THE FALLEN STAR - complete.");
            case "ending_seal" -> Story.lines(
                    "narrator", "The Maw gives the stars back as it dies. They go up out of it like sparks off a fire - and stay, all of them, where they belong.",
                    "narrator", "The heart-stone drifts down onto the Broken Hill. Ilsa is asleep on it, the seal closed again round the star, glowing softly under her skin.",
                    "corvin", "She'll wake. When it's ready to be carried and not hidden - she'll wake. And I'll be here.",
                    "narrator", "They raise the fallen stones on the hill round her. Corvin keeps the watch. Some nights the stones hum. ARC IV - THE FALLEN STAR - complete.");
            default -> Story.lines("narrator", "...");
        };
    }

    public static boolean share(Story.Party pt) { return !pt.flag("seal"); }

    public static void play(MinecraftServer s, Story.Party pt, String id, String... choices) { Story.talk(s, pt, id, scene(id, pt), choices); }
    public static Vec3 pos(Story.Party pt, int place, double[] a) { return StoryStage.at(pt.id, place, a[0], a[1], a[2]); }

    // ================================================================== chapters
    public static void begin(MinecraftServer s, Story.Party pt) {
        StoryArc1.clearScenes(s, pt);
        boolean down = pt.flag("down"), hold = pt.flag("hold");   // Arc III's choice, kept under its own names
        pt.arc = 4; pt.ch = 0; pt.step = 0; pt.n = new CompoundTag(); pt.talk = null; pt.target = false;
        if (down) pt.set("arc3down");
        if (hold) pt.set("arc3hold");
        pt.note("ARC IV - THE FALLEN STAR began.");
        for (ServerPlayer p : Story.online(s, pt)) {
            give(p, new ItemStack(AddonItemRegistry.STORY_JOURNAL.get()), AddonItemRegistry.STORY_JOURNAL.get());
            StoryStage.enter(p, pt, StoryStage.LANTERN, StoryStage.spawn(pt.id, StoryStage.LANTERN), 180);
            title(p, "THE FALLEN STAR", "Chapter 1 - " + TITLES[0]);
        }
        pt.dirty = true;
    }

    public static void toChapter(MinecraftServer s, Story.Party pt, int ch) {
        int was = pt.ch;
        StoryArc1.clearScenes(s, pt);
        pt.arc = 4; pt.ch = ch; pt.step = 0; pt.n = new CompoundTag(); pt.talk = null; pt.target = false;
        if (ch >= 1) Story.raiseBrand(s, pt, 2);
        if (ch >= 2) Story.raiseBrand(s, pt, 3);   // the vision in the crater: Star Spark
        if (ch >= 3) pt.set("flareStep");
        if (ch >= 4) Story.raiseBrand(s, pt, 4);   // the choice on the hill: Halo or Star Seal
        if (ch >= 7 || ch == 5 && pt.flag("starWoke")) Story.raiseBrand(s, pt, 5);   // Starborn: woken in the Maw fight
        if (ch != was && ch > 0) {
            for (ServerPlayer p : Story.online(s, pt)) title(p, ch >= 7 ? "ARC IV COMPLETE" : "Chapter " + (ch + 1), TITLES[ch]);
            pt.note(ch >= 7 ? ARC + " - complete." : "Chapter " + (ch + 1) + ": " + TITLES[ch] + ".");
        }
        pt.dirty = true;
    }

    public static void restartChapter(MinecraftServer s, Story.Party pt) {
        StoryArc1.clearScenes(s, pt);
        pt.step = 0; pt.n = new CompoundTag(); pt.talk = null;
        pt.dirty = true;
    }

    /** Where the chapter is. */
    public static int place(Story.Party pt) { return pt.ch == 1 ? StoryStage.CRATER : pt.ch == 3 ? StoryStage.HILL : pt.ch == 4 ? StoryStage.RIDGE : pt.ch == 5 ? StoryStage.HEART : StoryStage.LANTERN; }

    // ================================================================== the tick
    public static void tick(MinecraftServer s, Story.Party pt, List<ServerPlayer> on) {
        if (pt.ch < 0 || pt.ch >= 6) return;
        ServerLevel sl = StoryStage.rift(s);
        if (sl == null) return;
        long now = s.overworld().getGameTime();
        int place = place(pt);
        List<ServerPlayer> in = StoryStage.inside(s, pt, place);
        if (in.isEmpty()) {
            pt.add("away", 1);
            if (pt.count("away") > 30) { abandon(sl, pt); pt.n.putInt("away", 0); }
            return;
        }
        pt.n.putInt("away", 0);
        people(sl, pt, place);
        coldFires(sl, pt, now);
        if (place == StoryStage.HILL && now % 20 == 0) {   // light rising out of the split like steam
            ThreadLocalRandom r = ThreadLocalRandom.current();
            for (int k = 0; k < 3; k++) {
                int dz = -18 + r.nextInt(34);
                Vec3 at = StoryStage.at(pt.id, StoryStage.HILL, -Math.sin(dz * 0.35) * 1.5, StoryStage4.hillH((int) Math.round(-Math.sin(dz * 0.35) * 1.5), dz) - 3, dz);
                Kit.orb(sl, Fx.SILVER, at, new Vec3(0, 0.06, 0), 0.5f, 30);
            }
        }
        if (Story.talking(pt)) return;
        switch (pt.ch) {
            case 0 -> embers(s, sl, pt, in);
            case 1 -> craterCh(s, sl, pt, in);
            case 2 -> hunters(s, sl, pt, in, now);
            case 3 -> hill(s, sl, pt, in);
            case 4 -> ridgeCh(s, sl, pt, in, now);
            case 5 -> heartCh(s, sl, pt, in);
            default -> {}
        }
    }

    // ---- chapter 5: Emberfall Ridge
    public static final int TASTE = 1200;   // hold her light 60 s

    public static void ridgeCh(MinecraftServer s, ServerLevel sl, Story.Party pt, List<ServerPlayer> in, long now) {
        Vec3 ilsa = pos(pt, StoryStage.RIDGE, StoryStage4.RIDGE_ILSA);
        if (now % 40 == 0) {   // the stars going out over the ridge, from the north
            ThreadLocalRandom r = ThreadLocalRandom.current();
            Vec3 at = ilsa.add(r.nextDouble(-40, 40), 26 + r.nextDouble(12), -r.nextDouble(10, 40));
            Stars.show(sl, at, 30, false);
            AstaFx.later(30, () -> Kit.orb(sl, Fx.VOID, at, Vec3.ZERO, 1.4f, 12));
        }
        switch (pt.step) {
            case 0 -> { pt.step = 1; play(s, pt, "ridge_arrive"); }
            case 1 -> {
                if (!foes(sl, pt).isEmpty()) return;
                int wave = pt.count("wave");
                if (wave >= 3) { pt.step = 2; pt.n.putLong("tasteAt", now); play(s, pt, "maw_tastes"); return; }
                pt.add("wave", 1);
                int n = 3 + wave + (in.size() - 1);
                for (int i = 0; i < n; i++) {
                    double a = ThreadLocalRandom.current().nextDouble(Math.PI * 2), rr = 5 + ThreadLocalRandom.current().nextDouble(9);
                    MawAI.spawnReacher(sl, pt, StoryStage.RIDGE, ilsa.add(Math.cos(a) * rr, 2, Math.sin(a) * rr));
                }
                for (int i = 0; i < 1 + wave; i++) {
                    double a = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
                    Vec3 at = ilsa.add(Math.cos(a) * 16, 4, Math.sin(a) * 16);
                    spawnFoe(sl, pt, StoryStage.RIDGE, new Vec3(at.x, groundY(sl, at), at.z), WildFolk.Kind.HOLLOW_CRAWLER);
                }
                Story.tellAll(s, pt, Component.literal("Hands reach up out of the ground (" + (wave + 1) + "/3).").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            }
            case 2 -> {   // hold her light while it tastes it
                long held = now - pt.n.getLong("tasteAt");
                if (now % 20 == 0) {
                    FxSend.beam(sl, Fx.VOID, ilsa.add(0, 30, -10), ilsa.add(0, 1.2, 0), 0.5f, 22);
                    FxSend.ring(sl, Fx.SILVER, ilsa.add(0, 0.1, 0), 0.3f, 2.4f, 0.6f, 20);
                }
                if (now % 160 == 0 && sl.getEntitiesOfClass(com.ironspellgrimoire.entity.Reacher.class, new AABB(ilsa, ilsa).inflate(30, 12, 30)).size() < 6)
                    for (int i = 0; i < 2; i++) {
                        double a = ThreadLocalRandom.current().nextDouble(Math.PI * 2), rr = 4 + ThreadLocalRandom.current().nextDouble(8);
                        MawAI.spawnReacher(sl, pt, StoryStage.RIDGE, ilsa.add(Math.cos(a) * rr, 2, Math.sin(a) * rr));
                    }
                pt.n.putInt("held", (int) Math.min(TASTE, held));
                if (held >= TASTE) { pt.step = 3; for (net.minecraft.world.entity.Mob m : foes(sl, pt)) m.discard(); play(s, pt, "maw_comes"); }
                pt.dirty = true;
            }
            default -> {}
        }
    }

    // ---- chapter 6: the Last Light
    public static void heartCh(MinecraftServer s, ServerLevel sl, Story.Party pt, List<ServerPlayer> in) {
        switch (pt.step) {
            case 0 -> { pt.step = 1; play(s, pt, "heart_arrive"); }
            case 2 -> { if (maw(sl, pt).isEmpty() && !pt.n.getBoolean("fell")) spawnMaw(sl, pt, in.size()); }
            default -> {}
        }
    }

    public static List<com.ironspellgrimoire.entity.StarlessMaw> maw(ServerLevel sl, Story.Party pt) {
        Vec3 c = StoryStage.centre(pt.id, StoryStage.HEART);
        return sl.getEntitiesOfClass(com.ironspellgrimoire.entity.StarlessMaw.class, new AABB(c, c).inflate(60, 30, 60), b -> b.isAlive() && b.party == pt.id && !b.isDeadOrDying());
    }

    public static void spawnMaw(ServerLevel sl, Story.Party pt, int players) {
        com.ironspellgrimoire.entity.StarlessMaw b = AddonEntities.STARLESS_MAW.get().create(sl);
        if (b == null) return;
        Vec3 at = pos(pt, StoryStage.HEART, StoryStage4.MAW);
        b.moveTo(at.x, at.y, at.z, 0, 0);
        b.party = pt.id;
        StoryArc2.scale(b, players);
        if (pt.flag("starWoke")) { b.setPhase(2); b.setHealth(b.getMaxHealth() * 2f / 3f); }   // came back after leaving: the star is already awake
        tag(b, pt, StoryStage.HEART);
        b.getPersistentData().putInt("isg_bout", pt.id);
        sl.addFreshEntity(b);
        FxSend.ring(sl, Fx.VOID, at, 0.5f, 12f, 1f, 24);
        FxSend.shake(sl, at, 0.8f, 30, 60);
    }

    /** The Maw put every light out (phase 2): the star wakes - Brand V, Starborn. */
    public static void starWakes(MinecraftServer s, Story.Party pt) {
        if (pt.arc != 4 || pt.ch != 5 || pt.flag("starWoke")) return;
        play(s, pt, "star_wakes");
    }

    /** The Maw is dead: the ending, as the party chose on the hill. */
    public static void mawFell(MinecraftServer s, Story.Party pt) {
        if (pt.arc != 4 || pt.ch != 5 || pt.n.getBoolean("fell")) return;
        pt.n.putBoolean("fell", true);
        ServerLevel sl = StoryStage.rift(s);
        if (sl != null) for (net.minecraft.world.entity.Mob m : foes(sl, pt)) m.discard();
        pt.note(share(pt) ? "The Starless Maw died in the dark over Emberfall. Ilsa lives, with half a star." : "The Starless Maw died in the dark over Emberfall. Ilsa sleeps under the stones of the Broken Hill, the star asleep in her.");
        play(s, pt, share(pt) ? "ending_share" : "ending_seal");
        pt.dirty = true;
    }

    public static void finish(MinecraftServer s, Story.Party pt) {
        boolean share = share(pt);
        for (ServerPlayer p : StoryStage.inside(s, pt, StoryStage.HEART)) {
            GrimoireMastery.bountyXp(p, 6000);
            give(p, BossRules.core(3), null);
            p.sendSystemMessage(Component.literal("ARC IV COMPLETE  ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.literal("+6000 mastery, a tier III Mana Core, and Brand V - Starborn - is yours to keep.").withStyle(ChatFormatting.YELLOW)));
            StoryStage.leave(p);
        }
        toChapter(s, pt, 7);
        pt.set(share ? "share" : "seal");
        pt.set("starWoke");
    }

    // ---- chapter 4: the Broken Hill
    public static void hill(MinecraftServer s, ServerLevel sl, Story.Party pt, List<ServerPlayer> in) {
        switch (pt.step) {
            case 0 -> {
                pt.step = 1;
                play(s, pt, "hill_arrive");
                for (int i = 0; i < 3 + in.size(); i++) {   // what's left of the Choir, on the slope
                    double a = -Math.PI / 2 + (i - 2) * 0.5;
                    Vec3 at = pos(pt, StoryStage.HILL, new double[]{Math.cos(a) * 14, 0, Math.sin(a) * 14 + 10});
                    spawnFoe(sl, pt, StoryStage.HILL, new Vec3(at.x, groundY(sl, at.add(0, 10, 0)), at.z), i == 0 ? WildFolk.Kind.CHOIR_CANTOR : WildFolk.Kind.CHOIR_VEILER);
                }
            }
            case 1 -> { if (foes(sl, pt).isEmpty()) { pt.step = 2; play(s, pt, "hill_clear"); } }
            case 2 -> {
                Vec3 top = pos(pt, StoryStage.HILL, StoryStage4.HILL_ILSA);
                for (ServerPlayer p : in) if (p.position().distanceTo(top) < 4.5) { pt.step = 3; play(s, pt, "ilsa_choice", "Share it - take half", "Seal it - lock it in her"); return; }
            }
            default -> {}
        }
    }

    /** The cold white fires in Lanternmere's scorches: they flicker, giving no heat. */
    public static void coldFires(ServerLevel sl, Story.Party pt, long now) {
        if (now % 30 != 0) return;
        for (int[] c : StoryStage4.SCORCHES) {
            Vec3 at = StoryStage.at(pt.id, StoryStage.LANTERN, c[0], 0.2, c[1]);
            FxSend.ring(sl, Fx.SILVER, at, 0.2f, 0.9f, 0.6f, 30);
            Kit.orb(sl, Fx.SILVER, at.add(0, 0.6, 0), new Vec3(0, 0.04, 0), 0.35f, 30);
        }
    }

    public static void abandon(ServerLevel sl, Story.Party pt) {
        for (int place : new int[]{StoryStage.LANTERN, StoryStage.CRATER, StoryStage.HILL, StoryStage.RIDGE, StoryStage.HEART}) {
            Vec3 c = StoryStage.centre(pt.id, place);
            for (Entity e : sl.getEntitiesOfClass(Entity.class, new AABB(c, c).inflate(60, 30, 60), e -> e.getPersistentData().getInt("isg_bout") == pt.id)) e.discard();
        }
        switch (pt.ch) {
            case 0 -> { if (pt.step == 4) pt.step = 3; }
            case 1 -> { if (pt.step == 1) pt.n.putInt("wave", 0); }
            case 2 -> { if (pt.step >= 1) { pt.step = 1; pt.n.putInt("wave", 0); } }
            case 3 -> { if (pt.step == 1) pt.step = 0; }
            case 4 -> { if (pt.step == 1) pt.n.putInt("wave", Math.max(0, pt.count("wave") - 1)); if (pt.step == 2) pt.n.putLong("tasteAt", sl.getGameTime()); }
            default -> {}   // ch6: the Maw is gone; step 2 brings it back (at 2/3 if the star already woke)
        }
        pt.dirty = true;
    }

    /** Who stands where. */
    public static void people(ServerLevel sl, Story.Party pt, int place) {
        if (place == StoryStage.RIDGE) {
            StoryArc1.ensureNpc(sl, pt, AddonEntities.STORY_CORVIN.get(), place, StoryStage4.RIDGE_CORVIN, 180);
            StoryArc1.ensureNpc(sl, pt, AddonEntities.STORY_ILSA_LIGHT.get(), place, StoryStage4.RIDGE_ILSA, 0);
            return;
        }
        if (place == StoryStage.HEART) {
            StoryArc1.ensureNpc(sl, pt, AddonEntities.STORY_CORVIN.get(), place, StoryStage4.HEART_CORVIN, 180);
            StoryArc1.ensureNpc(sl, pt, AddonEntities.STORY_ILSA_LIGHT.get(), place, StoryStage4.HEART_ILSA, 180);
            return;
        }
        if (place == StoryStage.HILL) {
            StoryArc1.ensureNpc(sl, pt, AddonEntities.STORY_CORVIN.get(), place, StoryStage4.HILL_CORVIN, 180);
            StoryArc1.ensureNpc(sl, pt, AddonEntities.STORY_ILSA_LIGHT.get(), place, StoryStage4.HILL_ILSA, 0);
            return;
        }
        if (place == StoryStage.LANTERN) {
            StoryArc1.ensureNpc(sl, pt, AddonEntities.STORY_CORVIN.get(), place, StoryStage4.CORVIN, 180);
            if (pt.ch >= 1 || pt.step >= 5) StoryArc1.ensureNpc(sl, pt, AddonEntities.STORY_ILSA.get(), place, StoryStage4.ILSA, 180);
            if (pt.ch == 2 && pt.flag("arc3hold")) StoryArc1.ensureNpc(sl, pt, AddonEntities.STORY_MAREN.get(), place, StoryStage4.MAREN, 180);
        } else {
            StoryArc1.ensureNpc(sl, pt, AddonEntities.STORY_CORVIN.get(), place, new double[]{2, 0, 31}, 180);
            StoryArc1.ensureNpc(sl, pt, AddonEntities.STORY_ILSA.get(), place, new double[]{0, 0, 31}, 180);
            if (pt.flag("arc3down")) StoryArc1.ensureNpc(sl, pt, AddonEntities.STORY_SEDGE.get(), place, StoryStage4.SEDGE, 180);
        }
    }

    public static WildFolk spawnFoe(ServerLevel sl, Story.Party pt, int place, Vec3 at, WildFolk.Kind k) {
        WildFolk m = WildFolkAI.type(k).create(sl);
        if (m == null) return null;
        m.moveTo(at.x, at.y, at.z, ThreadLocalRandom.current().nextFloat() * 360, 0);
        m.setPersistenceRequired();
        m.getPersistentData().putBoolean("isg_folk_band", true);   // no band of its own: the story sends whom it sends
        tag(m, pt, place);
        m.getPersistentData().putInt("isg_bout", pt.id);
        sl.addFreshEntity(m);
        FxSend.ring(sl, k.family == WildFolk.Family.CHOIR ? Fx.SILVER : Fx.VOID, at.add(0, 0.1, 0), 0.2f, 1.3f, 0.05f, 10);
        return m;
    }

    public static List<Mob> foes(ServerLevel sl, Story.Party pt) {
        List<Mob> out = new ArrayList<>();
        for (int place : new int[]{StoryStage.LANTERN, StoryStage.CRATER, StoryStage.HILL, StoryStage.RIDGE, StoryStage.HEART}) {
            Vec3 c = StoryStage.centre(pt.id, place);
            out.addAll(sl.getEntitiesOfClass(Mob.class, new AABB(c, c).inflate(60, 30, 60), m -> m.isAlive() && m.getPersistentData().getInt("isg_bout") == pt.id && !(m instanceof Militia) && !(m instanceof com.ironspellgrimoire.entity.StarlessMaw)));
        }
        return out;
    }

    // ---- chapter 1: the scorches
    public static void embers(MinecraftServer s, ServerLevel sl, Story.Party pt, List<ServerPlayer> in) {
        switch (pt.step) {
            case 0 -> { pt.step = 1; play(s, pt, "lantern_arrive"); }
            case 1, 2, 3 -> {   // looking at each scorch in turn (any order): stand in its heart
                for (int i = 0; i < StoryStage4.SCORCHES.length; i++) {
                    if (pt.n.getBoolean("seen" + i)) continue;
                    Vec3 c = StoryStage.at(pt.id, StoryStage.LANTERN, StoryStage4.SCORCHES[i][0], 0, StoryStage4.SCORCHES[i][1]);
                    for (ServerPlayer p : in) if (p.position().distanceTo(c) < 3.2) {
                        pt.n.putBoolean("seen" + i, true);
                        int n = pt.count("seen") + 1;
                        pt.n.putInt("seen", n);
                        play(s, pt, "scorch_" + n);
                        if (n >= 3) {   // the dark comes up after the light
                            pt.step = 4;
                            for (int j = 0; j < 4 + (in.size() - 1); j++) {
                                double a = j * 1.7;
                                spawnFoe(sl, pt, StoryStage.LANTERN, c.add(Math.cos(a) * 5, 0, Math.sin(a) * 5), j == 0 ? WildFolk.Kind.HOLLOW_SINGER : WildFolk.Kind.HOLLOW_CRAWLER);
                            }
                        }
                        pt.dirty = true;
                        return;
                    }
                }
            }
            case 4 -> { if (foes(sl, pt).isEmpty()) { pt.step = 5; play(s, pt, "ilsa_found"); } }
            default -> {}
        }
    }

    // ---- chapter 2: the crater
    public static void craterCh(MinecraftServer s, ServerLevel sl, Story.Party pt, List<ServerPlayer> in) {
        switch (pt.step) {
            case 0 -> { pt.step = 1; play(s, pt, "crater_arrive"); }
            case 1 -> {
                if (!foes(sl, pt).isEmpty()) return;
                int wave = pt.count("wave");
                if (wave >= 2) { pt.step = 2; play(s, pt, "crater_clear"); return; }
                pt.add("wave", 1);
                int n = (wave == 0 ? 4 : 5) + (in.size() - 1);
                ThreadLocalRandom r = ThreadLocalRandom.current();
                for (int i = 0; i < n; i++) {
                    double a = r.nextDouble(Math.PI * 2), rr = 9 + r.nextDouble(9);
                    Vec3 at = pos(pt, StoryStage.CRATER, new double[]{Math.cos(a) * rr, 0, Math.sin(a) * rr});
                    at = new Vec3(at.x, groundY(sl, at), at.z);
                    spawnFoe(sl, pt, StoryStage.CRATER, at, wave == 1 && i < 2 ? WildFolk.Kind.HOLLOW_SINGER : i == 0 && wave == 1 ? WildFolk.Kind.DEEPWARDEN : WildFolk.Kind.HOLLOW_CRAWLER);
                }
            }
            case 2 -> {   // the heart, with the Brand burning
                Vec3 h = StoryStage.at(pt.id, StoryStage.CRATER, 0, 0, 0);
                for (ServerPlayer p : in) {
                    if (Math.hypot(p.getX() - h.x, p.getZ() - h.z) > 3) continue;
                    if (!Brand.burning(p)) {
                        if (s.getTickCount() % 40 == 0) p.displayClientMessage(Component.literal("Let the Brand burn here, in the heart.").withStyle(ChatFormatting.GOLD), true);
                        continue;
                    }
                    pt.step = 3;
                    FxSend.beam(sl, Fx.SILVER, p.position(), p.position().add(0, 24, 0), 1.2f, 30);
                    Stars.burst(sl, p.position().add(0, 1.2, 0), 3f);
                    play(s, pt, "vision");
                    return;
                }
            }
            default -> {}
        }
    }

    public static double groundY(ServerLevel sl, Vec3 at) {
        Vec3 g = FxLib.ground(sl, at.x, at.y + 2, at.z, 12);
        return g != null ? g.y : at.y;
    }

    // ---- chapter 3: the hunters
    public static void hunters(MinecraftServer s, ServerLevel sl, Story.Party pt, List<ServerPlayer> in, long now) {
        switch (pt.step) {
            case 0 -> { pt.step = 1; play(s, pt, "hunters_begin"); }
            case 1 -> {
                if (pt.flag("arc3hold")) militia(sl, pt, 4);
                if (!foes(sl, pt).isEmpty()) return;
                int wave = pt.count("wave");
                if (wave == 2 && !pt.n.getBoolean("wounded")) { pt.n.putBoolean("wounded", true); play(s, pt, "corvin_wounded"); return; }
                if (wave >= 3) { pt.step = 2; play(s, pt, "precentor_comes"); return; }
                pt.add("wave", 1);
                int n = 3 + wave + (in.size() - 1);
                for (int i = 0; i < n; i++) {
                    double a = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
                    Vec3 at = pos(pt, StoryStage.LANTERN, new double[]{Math.cos(a) * 20, 0, Math.sin(a) * 20 - 4});
                    spawnFoe(sl, pt, StoryStage.LANTERN, at, i % 3 == 2 ? WildFolk.Kind.CHOIR_CANTOR : WildFolk.Kind.CHOIR_VEILER);
                }
                Story.tellAll(s, pt, Component.literal("White veils come out of the dusk (" + (wave + 1) + "/3).").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            }
            case 3 -> {
                if (pt.flag("arc3hold")) militia(sl, pt, 4);
                if (!foes(sl, pt).isEmpty()) return;
                pt.step = 4;
                play(s, pt, "hunters_won");
            }
            default -> {}
        }
    }

    /** Reeve Maren's militia (Arc III: Ashwick held) - topped back up while the Choir come. */
    public static void militia(ServerLevel sl, Story.Party pt, int n) {
        Vec3 c = StoryStage.centre(pt.id, StoryStage.LANTERN);
        int have = sl.getEntitiesOfClass(Militia.class, new AABB(c, c).inflate(60, 20, 60), m -> m.isAlive() && m.getPersistentData().getInt("isg_story") == pt.id).size();
        for (int i = have; i < n; i++) {
            Militia m = AddonEntities.MILITIA.get().create(sl);
            if (m == null) return;
            Vec3 at = pos(pt, StoryStage.LANTERN, new double[]{(i - 1.5) * 3, 0, 6});
            m.moveTo(at.x, at.y, at.z, 180, 0);
            tag(m, pt, StoryStage.LANTERN);
            m.getPersistentData().putInt("isg_bout", pt.id);
            sl.addFreshEntity(m);
        }
    }

    public static void precentor(ServerLevel sl, Story.Party pt, int players) {
        Vec3 at = pos(pt, StoryStage.LANTERN, new double[]{0, 0, -18});
        spawnFoe(sl, pt, StoryStage.LANTERN, at, WildFolk.Kind.CHOIR_PRECENTOR);
        for (int i = 0; i < 2 + players; i++)
            spawnFoe(sl, pt, StoryStage.LANTERN, at.add((i - 1) * 3, 0, 2), i == 0 ? WildFolk.Kind.CHOIR_CANTOR : WildFolk.Kind.CHOIR_VEILER);
    }

    // ================================================================== scenes ended
    public static void onTalkDone(MinecraftServer s, Story.Party pt, String id, int choice) {
        ServerLevel sl = StoryStage.rift(s);
        switch (id) {
            case "ilsa_found" -> {
                if (pt.ch != 0) return;
                pt.note("You found Ilsa in Lanternmere - the star in her is awake.");
                List<ServerPlayer> in = StoryStage.inside(s, pt, StoryStage.LANTERN);
                toChapter(s, pt, 1);
                for (ServerPlayer p : in) StoryStage.enter(p, pt, StoryStage.CRATER, StoryStage.spawn(pt.id, StoryStage.CRATER), 180);
            }
            case "vision" -> { if (pt.ch == 1) { Story.raiseBrand(s, pt, 3); for (ServerPlayer p : Story.online(s, pt)) title(p, "BRAND III", "Star Spark"); play(s, pt, "vision_after"); } }
            case "vision_after" -> {
                if (pt.ch != 1) return;
                pt.note("In the crater's heart you saw what the star fled. Brand III: Star Spark.");
                List<ServerPlayer> in = StoryStage.inside(s, pt, StoryStage.CRATER);
                toChapter(s, pt, 2);
                for (ServerPlayer p : in) StoryStage.enter(p, pt, StoryStage.LANTERN, StoryStage.spawn(pt.id, StoryStage.LANTERN), 180);
            }
            case "precentor_comes" -> { if (pt.ch == 2 && pt.step == 2 && sl != null) { pt.step = 3; precentor(sl, pt, StoryStage.inside(s, pt, StoryStage.LANTERN).size()); } }
            case "ilsa_choice" -> {
                if (pt.ch != 3 || pt.flag("share") || pt.flag("seal")) return;
                boolean share = choice == 0;
                pt.set(share ? "share" : "seal");
                pt.note(share ? "On the Broken Hill the party chose to share the star: half of it went into the Brand." : "On the Broken Hill the party chose to seal the star in Ilsa.");
                Story.raiseBrand(s, pt, 4);
                for (ServerPlayer p : Story.online(s, pt)) title(p, "BRAND IV", share ? "Halo" : "Star Seal");
                play(s, pt, share ? "share_after" : "seal_after");
            }
            case "maw_comes" -> {
                if (pt.ch != 4) return;
                pt.note("On Emberfall Ridge the party held Ilsa's light while the Maw tasted it. It took the heart-stone, and her, into the dark.");
                for (ServerPlayer p : StoryStage.inside(s, pt, StoryStage.RIDGE)) GrimoireMastery.bountyXp(p, 2000);
                List<ServerPlayer> in = StoryStage.inside(s, pt, StoryStage.RIDGE);
                toChapter(s, pt, 5);
                for (ServerPlayer p : in) StoryStage.enter(p, pt, StoryStage.HEART, StoryStage.spawn(pt.id, StoryStage.HEART), 180);
            }
            case "heart_arrive" -> { if (pt.ch == 5 && pt.step == 1) pt.step = 2; }
            case "star_wakes" -> {
                if (pt.ch != 5 || pt.flag("starWoke")) return;
                pt.set("starWoke");
                Story.raiseBrand(s, pt, 5);
                for (ServerPlayer p : Story.online(s, pt)) {
                    title(p, "BRAND V", "Starborn");
                    Brand.rekindle(p);
                }
                pt.note("In the dark, the star woke in the Brand: Brand V, Starborn.");
            }
            case "ending_share", "ending_seal" -> { if (pt.ch == 5) finish(s, pt); }
            case "share_after", "seal_after" -> {
                if (pt.ch != 3) return;
                List<ServerPlayer> in = StoryStage.inside(s, pt, StoryStage.HILL);
                for (ServerPlayer p : in) GrimoireMastery.bountyXp(p, 2000);
                toChapter(s, pt, 4);
                for (ServerPlayer p : in) StoryStage.enter(p, pt, StoryStage.RIDGE, StoryStage.spawn(pt.id, StoryStage.RIDGE), 180);
            }
            case "hunters_won" -> {
                if (pt.ch != 2) return;
                pt.note("The Veiled Choir came for Ilsa and were driven off. Corvin was wounded. Flare Step woke in the Brand.");
                for (ServerPlayer p : StoryStage.inside(s, pt, StoryStage.LANTERN)) {
                    GrimoireMastery.bountyXp(p, 1500);
                    title(p, "FLARE STEP", "Sneak + Brand key while it burns");
                }
                List<ServerPlayer> in = StoryStage.inside(s, pt, StoryStage.LANTERN);
                toChapter(s, pt, 3);
                for (ServerPlayer p : in) StoryStage.enter(p, pt, StoryStage.HILL, StoryStage.spawn(pt.id, StoryStage.HILL), 180);
            }
            default -> {}
        }
        pt.dirty = true;
    }

    // ================================================================== the people
    public static void talkTo(ServerPlayer p, Story.Party pt, StoryNpc npc) {
        String line = switch (npc.who) {
            case "ilsa" -> pt.ch == 4 ? "Stay close. Please. It's so cold when it pulls." : pt.ch == 5 ? "It's behind the last stars. Don't let it have them." : pt.ch >= 7 ? (share(pt) ? "Quieter now. Both of us." : "...") : pt.ch == 3 ? "Up here. In the stones. ...Hurry, please." : pt.ch >= 4 ? (pt.flag("share") ? "I can hear it in you too. That's... less lonely." : "It's asleep. I'm keeping it asleep.") : pt.ch == 0 ? "...It's so loud. Can you hear it? No. No, of course not." : pt.ch == 1 ? "Down. It wants us to go down, to the middle." : pt.ch == 2 ? "They're here for me. I'm sorry. I'm so sorry." : "The hill. Come in the morning.";
            case "maren" -> "Ashwick owes you a village. Tonight, Lanternmere gets its pikes.";
            case "sedge" -> "Follow the reeds. My people have marked the way.";
            default -> switch (pt.ch) {
                case 0 -> "Look at the scorches. All three. Then we find her.";
                case 1 -> "Clear the slopes. Then the heart - with the Brand burning.";
                case 2 -> "Keep them off her. Whatever it costs.";
                default -> "...Go to her. I'll be along. Slowly.";
            };
        };
        String who = switch (npc.who) { case "ilsa" -> "Ilsa"; case "maren" -> "Reeve Maren"; case "sedge" -> "Old Sedge"; default -> "Corvin"; };
        ChatFormatting col = switch (npc.who) { case "ilsa" -> ChatFormatting.GOLD; case "maren" -> ChatFormatting.RED; case "sedge" -> ChatFormatting.GREEN; default -> ChatFormatting.AQUA; };
        p.sendSystemMessage(Component.literal(who + ": ").withStyle(col).append(Component.literal(line).withStyle(ChatFormatting.WHITE)));
    }

    public static void enterRequest(MinecraftServer s, Story.Party pt, ServerPlayer p) {
        if (StoryStage.inStage(p) || pt.ch >= 6) return;
        int place = place(pt);
        StoryStage.enter(p, pt, place, StoryStage.spawn(pt.id, place), 180);
    }

    // ================================================================== the Journal
    public static void journal(MinecraftServer s, Story.Party pt, CompoundTag t) {
        t.putString("arcTitle", ARC);
        int ch = pt.ch >= 7 ? 7 : Math.max(0, Math.min(5, pt.ch));
        t.putString("chTitle", ch >= 7 ? "Arc IV complete" : "Chapter " + (ch + 1) + " - " + TITLES[ch]);
        t.putString("chText", TEXT[ch]);
        ListTag goals = new ListTag();
        for (Object[] g : goals(pt)) {
            CompoundTag x = new CompoundTag();
            x.putString("t", (String) g[0]); x.putInt("h", (Integer) g[1]); x.putInt("n", (Integer) g[2]);
            goals.add(x);
        }
        t.put("goals", goals);
        ListTag pages = new ListTag();
        for (int i = 0; i < StoryArc1.PAGES.length; i++) if (pt.flag("page" + i)) {
            CompoundTag x = new CompoundTag();
            x.putInt("i", i); x.putString("t", StoryArc1.PAGE_TITLES[i]); x.putString("b", StoryArc1.PAGES[i]);
            pages.add(x);
        }
        t.put("pages", pages);
        if (ch < 6) t.putString("enter", "Return to " + StoryStage.NAMES[place(pt)]);
        if (pt.talk != null && pt.talk.choices.length > 0) t.putString("voting", pt.talk.id);
    }

    public static List<Object[]> goals(Story.Party pt) {
        List<Object[]> g = new ArrayList<>();
        switch (pt.ch) {
            case 0 -> {
                g.add(new Object[]{"Look at the star scorches in Lanternmere", Math.min(3, pt.count("seen")), 3});
                if (pt.step >= 4) g.add(new Object[]{"Drive off what came up out of the ground", pt.step >= 5 ? 1 : 0, 1});
            }
            case 1 -> {
                g.add(new Object[]{"Clear the crater's slopes", pt.step >= 2 ? 2 : Math.max(0, pt.count("wave") - 1), 2});
                g.add(new Object[]{"Stand in the heart with the Brand burning", pt.step >= 3 ? 1 : 0, 1});
            }
            case 2 -> {
                g.add(new Object[]{"Hold Lanternmere against the Choir", pt.step >= 2 ? 3 : Math.max(0, pt.count("wave") - 1), 3});
                g.add(new Object[]{"Defeat the Precentor", pt.step >= 4 ? 1 : 0, 1});
            }
            case 3 -> {
                g.add(new Object[]{"Clear the Choir from the hill", pt.step >= 2 ? 1 : 0, 1});
                g.add(new Object[]{"Go up to Ilsa, in the stones", pt.step >= 3 ? 1 : 0, 1});
                g.add(new Object[]{"Choose: share the star, or seal it", pt.flag("share") || pt.flag("seal") ? 1 : 0, 1});
            }
            case 4 -> {
                g.add(new Object[]{"Cut down the Reachers on the ridge", pt.step >= 2 ? 3 : Math.max(0, pt.count("wave") - 1), 3});
                g.add(new Object[]{"Hold Ilsa's light (60 s)", pt.step >= 3 ? 60 : pt.step == 2 ? pt.count("held") / 20 : 0, 60});
            }
            case 5 -> {
                g.add(new Object[]{"Face the Starless Maw", pt.step >= 2 ? 1 : 0, 1});
                g.add(new Object[]{"Wake the star (Brand V)", pt.flag("starWoke") ? 1 : 0, 1});
                g.add(new Object[]{"End the Maw", pt.n.getBoolean("fell") ? 1 : 0, 1});
            }
            default -> g.add(new Object[]{"Arc IV is complete", 1, 1});
        }
        return g;
    }

    /** Test hooks. */
    public static void testWave(Story.Party pt, ServerLevel sl) { precentor(sl, pt, 1); }
}
