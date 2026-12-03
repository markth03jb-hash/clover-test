package com.ironspellgrimoire.server.progression;

import com.ironspellgrimoire.server.boss.*;
import com.ironspellgrimoire.server.fx.*;
import com.ironspellgrimoire.server.grimoire.*;
import com.ironspellgrimoire.server.stellar.*;
import com.ironspellgrimoire.server.world.*;

import com.ironspellgrimoire.network.AddonNetwork;
import com.ironspellgrimoire.network.BookTreePackets;
import com.ironspellgrimoire.registry.AddonItemRegistry;
import io.redspace.ironsspellbooks.api.util.Utils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.PacketDistributor;

/**
 * The exclusive trees of the grimoires that have one - the Vector Field (Vector Grimoire), the Fuse Board (Grimoire of
 * the Quiet Fuse), the Sightlines (Foreseen), the Bond Tree (Bound Demon), the Ledger of Ill Luck (Ill Omen), the
 * Anti-Magic Edge (Black Grimoire) and the Night Path (Dark Grimoire); the last two run in server/EdgeTrees. Each is its own, apart from the shared Mana Tree, and grows its
 * own way:
 * <ul>
 *   <li>Growth: each book counts what it does best (force redirected, foes caught in blasts, blows dodged) as growth;
 *       growth makes levels (up to 30), and each level - and each mastery level, twice - is a point.</li>
 *   <li>Nodes: small stats with several ranks, new passives, skill upgrades that change a page, wheel nodes that unlock
 *       an ability on the G wheel, and keystones that come in pairs - take one, never both. There is more to learn
 *       than points to learn it with, so every mage's tree is their own.</li>
 *   <li>Unlearning is free, once every five minutes.</li>
 * </ul>
 * Kept on the book ("BT": "r" ranks, "xp" growth). Shared by both sides (the screen reads the nodes).
 */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = com.ironspellgrimoire.IronSpellGrimoire.MODID)
public final class BookTree {
    private BookTree() {}

    private static final Map<UUID, Integer> LAST_KIND = new HashMap<>();

    /** Keep the client's copy fresh: once a second while one of the three is worn, and once when it comes off. */
    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void onTick(net.minecraftforge.event.TickEvent.PlayerTickEvent e) {
        if (e.phase != net.minecraftforge.event.TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        int k = kind(p);
        Integer last = LAST_KIND.get(p.getUUID());
        if (last == null || last != k) { LAST_KIND.put(p.getUUID(), k); sync(p, false); }
        else if (k >= 0 && p.tickCount % 20 == 0) sync(p, false);
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void onLogout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) { LAST_KIND.remove(e.getEntity().getUUID()); WHEEL_CD.remove(e.getEntity().getUUID()); }

    /** A real blow - a fist, a weapon, a mob's strike - not a spell, a blast or a thorn. */
    public static boolean melee(net.minecraft.world.damagesource.DamageSource s) {
        return s.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK) || s.is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK)
                || s.is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK_NO_AGGRO);
    }

    public static final int VECTOR = 0, FUSE = 1, FORESEEN = 2, BOUND = 3, OMEN = 4, BLACK = 5, DARK = 6, WIND = 7, MERIDIAN = 8, OVERDRIVE = 9, WEATHER = 10, TREASURE = 11, SLASH = 12;
    public static final int STAT = 0, PASSIVE = 1, SKILL = 2, WHEEL = 3, KEY = 4, ROOT = 5;
    public static final int MAX_LEVEL = 30, RESPEC_TICKS = 6000;
    public static final String[] TREE = {"The Vector Field", "The Fuse Board", "The Sightlines", "The Bond Tree", "The Ledger of Ill Luck", "The Anti-Magic Edge", "The Night Path", "The Gale Road", "The Sun's Arc", "The Heartbeat Path", "The Forecast", "The Vault", "The Edge"};
    public static final String[] GROWTH = {"Force redirected", "Foes caught in blasts", "Blows dodged", "Battles fought for others", "Calamities called", "Harm cut into the world", "Harm dealt from the dark", "Harm carried on the wind", "Harm dealt by the sun", "Harm dealt at speed", "Harm dealt by your sky", "Harm dealt from the vault", "Harm cut into the world"};

    /** One node: where it sits on the board (x 0-8, y 0-7), what it needs (any one of), its ranks and cost a rank,
     *  what kind it is, its words, its icon (a spell icon, or "" for a drawn glyph), and the keystone it excludes. */
    public record Node(String id, int x, int y, String[] req, int ranks, int cost, int kind, String name, String desc, String icon, String excl) {}

    private static Node n(String id, int x, int y, String req, int ranks, int cost, int kind, String name, String desc, String icon) {
        return new Node(id, x, y, req == null ? new String[0] : req.split("\\|"), ranks, cost, kind, name, desc, icon, null);
    }
    private static Node k(String id, int x, int y, String req, String excl, String name, String desc) {
        return new Node(id, x, y, req.split("\\|"), 1, 3, KEY, name, desc, "", excl);
    }

    private static final String[] ICON_KEYS = {"vector", "fuse", "foreseen", "bound", "omen", "black", "dark", "wind", "meridian", "overdrive", "weather", "treasure", "slash"};
    public static final List<List<Node>> TREES = withIcons(List.of(vector(), fuse(), foreseen(), bound(), omen(), black(), dark(), wind(), meridian(), overdrive(), weather(), treasure(), slash()));

    /** Every node its own picture: one that names none (or a root that would only repeat a page's) gets "tn_<tree>_<id>",
     *  drawn by tools/tree_node_icons.py (which reads this file the same way). */
    private static List<List<Node>> withIcons(List<List<Node>> trees) {
        List<List<Node>> out = new ArrayList<>();
        for (int t = 0; t < trees.size(); t++) {
            java.util.Set<String> pages = new java.util.HashSet<>();
            for (Node n : trees.get(t)) if ((n.kind() == SKILL || n.kind() == WHEEL) && !n.icon().isEmpty()) pages.add(n.icon());
            List<Node> l = new ArrayList<>();
            for (Node n : trees.get(t)) {
                boolean mine = n.icon().isEmpty() || n.kind() == ROOT && pages.contains(n.icon());
                l.add(mine ? new Node(n.id(), n.x(), n.y(), n.req(), n.ranks(), n.cost(), n.kind(), n.name(), n.desc(),
                        "tn_" + ICON_KEYS[t] + "_" + n.id().toLowerCase(java.util.Locale.ROOT), n.excl()) : n);
            }
            out.add(List.copyOf(l));
        }
        return List.copyOf(out);
    }

    // ------------------------------------------------------------------ the Vector Field
    private static List<Node> vector() {
        List<Node> l = new ArrayList<>();
        l.add(n("root", 4, 0, null, 1, 0, ROOT, "Redirection", "Some of every projectile that strikes you is turned back at its sender, and some of every blow's force goes back to the striker. Both grow with your Vector level.", "redirect"));
        // Reflection
        l.add(n("r1", 1, 1, "root", 3, 1, STAT, "Deflection Angle", "+5% chance to reflect a projectile, per rank.", ""));
        l.add(n("r2", 1, 2, "r1", 3, 1, STAT, "Kinetic Return", "+5% of a blow's force returned to the striker, per rank.", ""));
        l.add(n("r3", 0, 3, "r1", 1, 2, PASSIVE, "Sharpened Return", "Arrows you reflect strike 30% harder.", ""));
        l.add(n("r4", 2, 3, "r2", 1, 2, PASSIVE, "Recoil Plating", "Each reflect or return gives +1 armour for 6 s, stacking to +5.", ""));
        l.add(n("r5", 1, 4, "r3|r4", 1, 2, SKILL, "Perfect Angle", "Return to Sender lasts 5 s instead of 3, and what it returns flies 50% faster.", "return_to_sender"));
        // Momentum
        l.add(n("m1", 3, 1, "root", 3, 1, STAT, "Mass Transfer", "Redirect throws 15% harder and hits 10% harder, per rank.", ""));
        l.add(n("m2", 3, 2, "m1", 1, 2, PASSIVE, "Impact Vector", "A creature you throw that slams into another deals 6 to both.", ""));
        l.add(n("m3", 4, 2, "m1", 1, 2, SKILL, "Pulse Depth", "Pulse Touch carries through 2 more creatures, half again as hard.", "pulse_touch"));
        l.add(n("m4", 3, 3, "m2", 1, 2, SKILL, "Pressure Lanes", "Pressure Gust fires three lanes in a fan.", "pressure_gust"));
        l.add(n("m5", 3, 4, "m3|m4", 1, 3, PASSIVE, "Terminal Velocity", "Land from 4 blocks or more and the fall goes into the ground instead of you: 1.5 damage a block to foes within 4.", ""));
        // Flow
        l.add(n("f1", 5, 1, "root", 2, 1, STAT, "Air Purchase", "+1 Recoil Step before you land, per rank.", ""));
        l.add(n("f2", 5, 2, "f1", 1, 1, PASSIVE, "Soft Landing", "You take no fall damage.", ""));
        l.add(n("f3", 6, 2, "f1", 1, 2, PASSIVE, "Slipstream", "Sprinting builds speed: +5% each second, up to +30%.", ""));
        l.add(n("f4", 6, 3, "f3", 1, 2, SKILL, "Wind Lattice", "Wind Vector holds for 6 s and pulls from 9 blocks.", "wind_vector"));
        l.add(n("f5", 5, 4, "f2", 1, 2, PASSIVE, "Skimming", "Sprinting carries you over water and lava without sinking.", ""));
        // Pressure
        l.add(n("p1", 7, 1, "root", 3, 1, STAT, "Compression", "+6% damage from this book's pages, per rank.", ""));
        l.add(n("p2", 7, 2, "p1", 1, 2, SKILL, "Dense Plasma", "Plasma Point bursts a block wider, and twice.", "plasma_point"));
        l.add(n("p3", 8, 3, "p1", 1, 2, PASSIVE, "Ionized", "Foes caught by Plasma Point or Pressure Gust take 20% more from your pages for 5 s.", ""));
        l.add(n("p4", 7, 4, "p2|p3", 1, 3, PASSIVE, "Overpressure", "Every 5th page you cast gives back 50 mana.", ""));
        // the G wheel
        l.add(n("w1", 5, 5, "f2", 1, 2, WHEEL, "Hover Vector", "G wheel: turn your own gravity aside and hang in the air for 3 s.", "vec_hover"));
        l.add(n("w2", 1, 5, "r2", 1, 2, WHEEL, "Reverse Charge", "G wheel: every creature rushing you within 10 blocks has its momentum turned around.", "vec_reverse"));
        l.add(n("w3", 7, 5, "p1", 1, 2, WHEEL, "Air Lance", "G wheel: a spear of compressed air, 20 blocks, through everything in its line.", "vec_lance"));
        // keystones
        l.add(k("k1", 1, 6, "r4|r5", "k2", "Total Reflection", "Every projectile is reflected - but you return only half as much of a blow's force."));
        l.add(k("k2", 3, 6, "r4|m2", "k1", "Absolute Return", "A blow's force comes back in full, and a quarter of its damage with it - but you reflect only half as many projectiles."));
        l.add(k("k3", 5, 6, "p4|f4", "k4", "Eye of the Storm", "Vector Absolute lasts 20 s."));
        l.add(k("k4", 7, 6, "p4|m5", "k3", "Overload", "When Vector Absolute ends, everything it turned aside bursts out: 4 damage per redirect (up to 40) to foes within 8."));
        return l;
    }

    // ------------------------------------------------------------------ the Fuse Board
    private static List<Node> fuse() {
        List<Node> l = new ArrayList<>();
        l.add(n("root", 4, 0, null, 1, 0, ROOT, "Primed Touch", "Your blows arm what they strike. Detonate sets it off - creatures only, never a block. How many you can keep armed and how hard they blow grow with your Fuse level.", "detonate"));
        // Primer
        l.add(n("p1", 1, 1, "root", 3, 1, STAT, "Extra Fuse", "+1 target armed at once, per rank.", ""));
        l.add(n("p2", 0, 2, "p1", 1, 2, PASSIVE, "Hot Touch", "Arrows you shoot arm what they hit.", ""));
        l.add(n("p3", 1, 2, "p1", 3, 1, STAT, "Shaped Charge", "+10% blast damage, per rank.", ""));
        l.add(n("p4", 1, 3, "p3", 1, 2, SKILL, "Delayed Fuse", "Detonate: targets armed 5 s or longer blow 40% harder.", "detonate"));
        l.add(n("p5", 0, 4, "p2|p4", 1, 2, PASSIVE, "Sympathetic", "Chain Fuse can arm 3 more than your limit.", ""));
        // Seeker
        l.add(n("s1", 3, 1, "root", 2, 1, STAT, "Treads", "+20% Heat Seeker speed, per rank.", ""));
        l.add(n("s2", 3, 2, "s1", 1, 2, SKILL, "Armored Shell", "The Heat Seeker survives its first 2 blasts and keeps hunting.", "heat_seeker"));
        l.add(n("s3", 3, 3, "s2", 1, 3, SKILL, "Twin Seekers", "Heat Seeker launches two.", "heat_seeker"));
        l.add(n("s4", 4, 2, "s1", 1, 2, PASSIVE, "Heat Map", "Your blasts deal 25% more to burning or fire-proof foes.", ""));
        // Air
        l.add(n("a1", 5, 1, "root", 3, 1, STAT, "Bubble Count", "+2 Air Bubbles, per rank.", ""));
        l.add(n("a2", 5, 2, "a1", 1, 2, SKILL, "Drifting Mines", "Air Bubbles last 10 s longer, circle you, and dart at foes within 5.", "air_bubble"));
        l.add(n("a3", 6, 2, "a1", 1, 2, SKILL, "Booby Trap", "Prime Item arms up to 3 items and your next 5 arrows.", "prime_item"));
        l.add(n("a4", 5, 3, "a2", 1, 2, SKILL, "Kind Tenant", "Hidden Tenant lasts 60 s, and heals its host 4 when it goes off.", "hidden_tenant"));
        // Blast
        l.add(n("b1", 7, 1, "root", 3, 1, STAT, "Bigger Bang", "+0.5 blocks of blast radius, per rank.", ""));
        l.add(n("b2", 7, 2, "b1", 1, 2, PASSIVE, "Concussion", "Blasts slow foes by 30% for 2 s.", ""));
        l.add(n("b3", 8, 2, "b1", 1, 2, PASSIVE, "Shrapnel", "Each blast throws 4 shards at foes up to 6 blocks away, for 30% of its damage.", ""));
        l.add(n("b4", 7, 3, "b2|b3", 1, 3, PASSIVE, "Afterburn", "Blasts leave a burning ring: 1 damage every half second for 3 s.", ""));
        // the G wheel
        l.add(n("w1", 1, 5, "p2|p4", 1, 2, WHEEL, "Fuse Mode", "G wheel: choose how armed targets blow - on Detonate, 3 s after arming, or when a foe comes near.", "fuse_mode"));
        l.add(n("w2", 3, 5, "s1", 1, 2, WHEEL, "Primed Coin", "G wheel: flick a coin that arms the first creature it strikes - even past your limit.", "fuse_coin"));
        l.add(n("w3", 5, 5, "a1", 1, 2, WHEEL, "Defuse", "G wheel: disarm everything, and take back 8 mana for each.", "fuse_defuse"));
        // keystones
        l.add(k("k1", 1, 6, "p4|p5", "k2", "Quiet Hands", "Armed foes take 30% more from your blasts - but you can arm one fewer."));
        l.add(k("k2", 3, 6, "s2|b2", "k1", "Overkill", "Blasts are 50% wider - but each Detonate costs you 1 health."));
        l.add(k("k3", 5, 6, "a2|b4", "k4", "Endless Loop", "Loop of Ruin replays every blast twice."));
        l.add(k("k4", 7, 6, "b4|s3", "k3", "First Bomb", "Your first Detonate every 20 s blows twice as hard."));
        return l;
    }

    // ------------------------------------------------------------------ the Sightlines
    private static List<Node> foreseen() {
        List<Node> l = new ArrayList<>();
        l.add(n("root", 4, 0, null, 1, 0, ROOT, "Foresight", "A blow aimed at you is seen before it lands: it waits out your warning, and if you are out of its reach by then it misses. The warning and its reach grow with your Sight level.", "read_intent"));
        // Sight
        l.add(n("s1", 1, 1, "root", 3, 1, STAT, "Longer Glimpse", "+0.15 s of warning, per rank.", ""));
        l.add(n("s2", 0, 2, "s1", 2, 1, STAT, "Wide Eyes", "Foresight reaches 6 blocks further, per rank.", ""));
        l.add(n("s3", 1, 2, "s1", 1, 2, PASSIVE, "Crowd Reading", "Every foe that has you as its target is foreseen, not just the nearest.", ""));
        l.add(n("s4", 2, 3, "s3", 1, 2, PASSIVE, "Arrow Sight", "The path of every arrow and bolt flying at you is drawn ahead of it.", ""));
        l.add(n("s5", 1, 4, "s3|s2", 1, 3, PASSIVE, "Boss Omen", "Even a boss's blows can be foreseen.", ""));
        // Evasion
        l.add(n("e1", 3, 1, "root", 3, 1, STAT, "Light Feet", "Step Through carries you 1 block further, per rank.", ""));
        l.add(n("e2", 3, 2, "e1", 1, 2, PASSIVE, "Perfect Dodge", "Each dodge restores 15 mana and gives +20% speed for 1.5 s.", ""));
        l.add(n("e3", 4, 2, "e1", 1, 2, SKILL, "After-Step", "Step Through leaves a False Future double behind for 3 s.", "step_through"));
        l.add(n("e4", 3, 3, "e2", 1, 3, PASSIVE, "Untouchable", "Dodge three blows in a row and, for 4 s, every foreseen blow misses on its own.", ""));
        // Punish
        l.add(n("c1", 5, 1, "root", 3, 1, STAT, "Counterweight", "+15% Punish damage, per rank.", ""));
        l.add(n("c2", 5, 2, "c1", 1, 2, PASSIVE, "Exposed", "A foe whose blow you dodged takes 15% more from you for 4 s.", ""));
        l.add(n("c3", 6, 2, "c1", 1, 2, SKILL, "Inevitable Chain", "Inevitable strikes three points along the future path.", "inevitable"));
        l.add(n("c4", 5, 3, "c2", 1, 2, PASSIVE, "Fated Blow", "Every 4th Punish lands twice as hard.", ""));
        // Fate
        l.add(n("t1", 7, 1, "root", 2, 1, STAT, "Deep Memory", "Snap Back reaches 1 s further into the past, per rank.", ""));
        l.add(n("t2", 7, 2, "t1", 1, 2, SKILL, "Second Glance", "Read Intent marks 2 more foes near the first.", "read_intent"));
        l.add(n("t3", 8, 3, "t2", 1, 2, SKILL, "Seen Twice", "Seen It Before lasts 5 s longer.", "seen_it_before"));
        l.add(n("t4", 7, 3, "t2", 1, 3, SKILL, "Fate Ledger", "Rewrite undoes the last 2 blows, not just one.", "rewrite"));
        // the G wheel
        l.add(n("w1", 5, 5, "c1", 1, 2, WHEEL, "Foretold Strike", "G wheel: mark a spot - 2 s later, the strike you saw lands there.", "fore_strike"));
        l.add(n("w2", 3, 5, "e1", 1, 2, WHEEL, "Borrowed Second", "G wheel: step back to where you stood a second ago.", "fore_second"));
        l.add(n("w3", 7, 5, "t1", 1, 2, WHEEL, "Fate Thread", "G wheel: tie two foes together for 10 s - half of what you deal one, the other takes too.", "fore_thread"));
        // keystones
        l.add(k("k1", 1, 6, "s4|s5", "k2", "Almighty Eye", "Your warning is 0.5 s longer - but blows you did not foresee hurt 15% more."));
        l.add(k("k2", 3, 6, "s5|e4", "k1", "Closed Eyes", "No warnings, no held blows - instead, one blow in four simply misses you."));
        l.add(k("k3", 5, 6, "c4|t4", "k4", "Rewrite Anything", "Rewrite reaches 10 s back instead of 5."));
        l.add(k("k4", 7, 6, "t4|c3", "k3", "Second Draft", "Rewrite heals 30% more, and strikes the attacker twice."));
        return l;
    }

    // ------------------------------------------------------------------ the Bond Tree (Grimoire of the Bound Demon): almost every node changes how something works
    private static List<Node> bound() {
        List<Node> l = new ArrayList<>();
        l.add(n("root", 6, 0, null, 1, 0, ROOT, "The Bound Demon", "A demon lives in your katana. Possession rises as you fight; its power is yours - until it fills, and the demon takes the wheel. Allies near you calm it. Hurt them, and it wakes.", "demon_draw"));
        // Demon
        l.add(n("d1", 1, 1, "root", 1, 1, PASSIVE, "Hungry Edge", "Katana kills feed the demon: +8 Possession and 2 health each.", ""));
        l.add(n("d2", 0, 2, "d1", 1, 2, PASSIVE, "Red Eye", "At 50% Possession or more, a quarter of each katana blow lands again past armour.", ""));
        l.add(n("d3", 2, 2, "d1", 1, 2, PASSIVE, "Whispered Warning", "Before a takeover you get 3 s of warning. Demon Draw used then pushes the demon back by 25%.", ""));
        l.add(n("d4", 0, 3, "d2", 1, 2, PASSIVE, "Shadow Limbs", "At 75% Possession or more, every 4th katana blow is followed by a demon arm's sweep: 60% of it to up to 3 foes in front.", ""));
        l.add(n("d5", 2, 3, "d3", 1, 3, SKILL, "Inner Duel", "Demon's Whisper during the warning wins the fight in your head: no takeover, and 10 s of full Possession's power with full control.", "demons_whisper"));
        l.add(n("d10", 3, 4, "d5", 1, 2, SKILL, "Demon's Tongue", "Demon's Whisper drags every foe within 6 blocks to you.", "demons_whisper"));
        l.add(n("d6", 1, 4, "d4|d5", 1, 2, PASSIVE, "Ride the Frenzy", "In a takeover your wild blows land 50% harder and heal you for a tenth of what they deal.", ""));
        l.add(n("d7", 0, 5, "d6", 1, 2, PASSIVE, "Demon Skin", "In a takeover you take 30% less damage instead of 25% more, and can't be knocked back.", ""));
        l.add(n("d8", 2, 5, "d6", 1, 2, PASSIVE, "Feast", "Each kill in a takeover makes it last 2 s longer and heals you 4.", ""));
        l.add(n("d9", 1, 6, "d7|d8", 1, 3, PASSIVE, "Afterglow", "When a takeover ends you keep the demon's strength for 6 s more - in your own hands.", ""));
        // Blade
        l.add(n("k1", 4, 1, "root", 1, 1, SKILL, "Draw Cut", "Demon Draw cuts as the blade comes out: an arc in front of you.", "demon_draw"));
        l.add(n("k2", 3, 2, "k1", 1, 2, SKILL, "Smoke Trail", "Cursed Edge's black cut hangs in the air for 3 s and bites whatever crosses it.", "cursed_edge"));
        l.add(n("k3", 5, 2, "k1", 1, 2, SKILL, "Double Edge", "Within 2 s of Cursed Edge, cast it again - free - to dash back the way you came.", "cursed_edge"));
        l.add(n("k10", 3, 3, "k2", 1, 2, SKILL, "Severing Wind", "A flying cut leaves the end of Cursed Edge and runs on 10 blocks.", "cursed_edge"));
        l.add(n("k4", 4, 3, "k2|k3", 1, 2, PASSIVE, "Parry", "Tap sneak with the katana drawn just as a blow lands: it doesn't, and its striker staggers.", ""));
        l.add(n("k5", 5, 4, "k4", 1, 2, PASSIVE, "Iai Stance", "Stand still with the katana drawn for 2 s: your next Cursed Edge strikes three times as hard.", ""));
        l.add(n("k9", 5, 5, "k5", 1, 2, PASSIVE, "Blood on Steel", "Each katana hit stores a drop (up to 10); Cursed Edge spends them, +10% each.", ""));
        l.add(n("k6", 4, 5, "k4", 1, 2, SKILL, "Flowing Flurry", "Demon Flurry follows you as you move and lasts twice as long.", "demon_flurry"));
        l.add(n("k7", 4, 6, "k6", 1, 2, SKILL, "Ghost Blades", "Demon Flurry leaves three spectral blades circling you, still cutting, for 3 s.", "demon_flurry"));
        l.add(n("k8", 5, 7, "k7|k9", 1, 3, PASSIVE, "Executioner's Draw", "Katana blows on foes under 25% health cut through what's left: +40% of their missing health (up to 20).", ""));
        // Bond
        l.add(n("b1", 8, 1, "root", 1, 1, SKILL, "Shared Burden", "Bond Guard lasts 20 s, and you take only 30% of your ally's hurt instead of half.", "bond_guard"));
        l.add(n("b2", 7, 2, "b1", 1, 2, PASSIVE, "A Voice You Know", "In a takeover, an ally within 4 blocks makes it end twice as fast - and your wild blows pass them by.", ""));
        l.add(n("b3", 9, 2, "b1", 1, 2, SKILL, "Vow of Return", "If an ally was hurt in the last 3 s, Cursed Edge dashes straight at whatever hurt them.", "cursed_edge"));
        l.add(n("b4", 8, 3, "b2|b3", 1, 2, PASSIVE, "Shield of the Elder", "An ally near you who falls below 30% health is bound to you by Bond Guard at once (every 30 s).", ""));
        l.add(n("b5", 7, 4, "b4", 1, 2, PASSIVE, "Fight for Them", "Each ally within 10 blocks (up to 4): katana blows +10%, and the demon fills 10% slower.", ""));
        l.add(n("b6", 9, 4, "b4", 1, 2, PASSIVE, "Grudge", "Whatever kills an ally near you is marked a Sinner for a minute and takes double from you.", ""));
        l.add(n("b8", 7, 5, "b5", 1, 2, PASSIVE, "Carried Hope", "The ally bound by Bond Guard hits 20% harder.", ""));
        l.add(n("b7", 9, 5, "b6", 1, 2, PASSIVE, "Family Meal", "Killing a Sinner heals every ally within 8 blocks for 4.", ""));
        l.add(n("b9", 8, 6, "b7|b8", 1, 3, PASSIVE, "Never Again", "The awakening that saves a dying ally comes back twice as fast, and heals them to half.", ""));
        l.add(n("b10", 8, 7, "b9", 1, 3, PASSIVE, "Last Stand Together", "A killing blow with an ally beside you leaves you at 1 health, and you both can't be hurt for 3 s (every 3 min).", ""));
        // Salt
        l.add(n("s1", 11, 1, "root", 1, 2, SKILL, "Salt in the Veins", "Demon's Reach leaves salt in what it drags to you.", "demons_reach"));
        l.add(n("s2", 10, 2, "s1", 1, 2, PASSIVE, "Crystallize", "Three salt hits crust a foe: 60% slower for 3 s, and your next katana blow shatters it for 10 more.", ""));
        l.add(n("s4", 12, 2, "s1", 1, 2, PASSIVE, "Trumpet Call", "The awakening begins with a ringing blast: foes within 10 are thrown back and salted.", ""));
        l.add(n("s3", 10, 3, "s2", 1, 2, PASSIVE, "Pillar of Salt", "A crusted foe that dies bursts a second later: 6 to everything within 3 blocks.", ""));
        l.add(n("s5", 12, 3, "s4", 1, 2, PASSIVE, "Judgment Sight", "Awakened, whatever hurts you or an ally is marked a Sinner on the spot.", ""));
        l.add(n("s6", 11, 4, "s3|s5", 1, 2, PASSIVE, "Wing Guard", "Awakened, your wing curls round you: blows from behind never land.", ""));
        l.add(n("s7", 10, 5, "s6", 1, 2, PASSIVE, "Salt Rain", "Awakened, salt spears fall on Sinners twice as often.", ""));
        l.add(n("s8", 12, 5, "s6", 1, 2, PASSIVE, "Longer Wings", "The awakening lasts 30 s instead of 20.", ""));
        l.add(n("s9", 11, 6, "s7|s8", 1, 2, PASSIVE, "Seraph's Mercy", "Awakened, allies within 8 blocks heal 1 every 2 s.", ""));
        l.add(n("s10", 11, 7, "s9", 1, 3, PASSIVE, "Fallen Seraph", "Awaken in a takeover and the demon turns judge: still wild, but it never strikes an ally, every kill turns to salt, and it hits twice as hard.", ""));
        // the G wheel
        l.add(n("w1", 6, 2, "b1", 1, 2, WHEEL, "Call to Family", "G wheel: your tamed beasts come to you, and every ally within 16 gains speed and 4 absorption.", "bd_family"));
        l.add(n("w2", 6, 3, "s1|s2", 1, 2, WHEEL, "Salt Wall", "G wheel: a wall of salt for 4 s - arrows and bolts die in it, foes crossing it are salted.", "bd_saltwall"));
        l.add(n("w3", 6, 4, "s4|s8", 1, 2, WHEEL, "Wing Dash", "G wheel (after your first awakening): one beat of the wing - 10 blocks, through foes.", "bd_wingdash"));
        // keystones
        l.add(k("K1", 0, 8, "d9|d6", "K2", "Symbiosis", "The demon is your friend: Possession stops at 90% and you never lose control - but Demon's Whisper gives half."));
        l.add(k("K2", 2, 8, "d9|d8", "K1", "Surrender", "Takeovers last 12 s and hit twice as hard - and the demon strikes what you look at."));
        l.add(k("K5", 5, 8, "b9|k8", "K6", "Avenger", "Sinners stay marked until they fall, and take 50% more from you."));
        l.add(k("K6", 7, 8, "b9|b10", "K5", "Guardian", "Bond Guard binds up to three allies at once."));
        l.add(k("K3", 10, 8, "s9|s10", "K4", "One Wing", "The awakening keeps its one branched wing and gives no flight - but your blows land 40% harder in it."));
        l.add(k("K4", 12, 8, "s9|s10", "K3", "Black Wings", "The true awakening: a pair of ragged black wings. You fly, and the wings turn six blows aside."));
        return l;
    }

    // ------------------------------------------------------------------ the Ledger of Ill Luck (the Grimoire of Ill Omen)
    private static List<Node> omen() {
        List<Node> l = new ArrayList<>();
        l.add(n("root", 8, 0, null, 1, 0, ROOT, "The Law of Ill Fortune", "Every enemy near you charges a bar of Misfortune - the nearer, the faster - and so does anything that hunts you. When the bar fills, a calamity strikes it. Each calamity you call grows this tree.", "ill_fated_path"));
        // Footprints
        l.add(n("p1", 1, 1, "root", 1, 1, SKILL, "Long Shadow", "Ill-Fated Path lasts 15 s instead of 10.", "ill_fated_path"));
        l.add(n("p2", 0, 2, "p1", 1, 2, PASSIVE, "Black Cat", "Two of your prints trodden call a calamity, not three.", ""));
        l.add(n("p3", 2, 2, "p1", 1, 2, SKILL, "Ink Pools", "Your footprints wait 12 s instead of 8.", "ill_fated_path"));
        l.add(n("p4", 0, 3, "p2", 1, 2, PASSIVE, "Deep Prints", "Each print trodden brings 50 Misfortune instead of 34.", ""));
        l.add(n("p7", 2, 3, "p3", 1, 2, SKILL, "Haunted Steps", "Ill-Fated Path leaves its prints twice as close together.", "ill_fated_path"));
        l.add(n("p5", 0, 4, "p4", 1, 2, PASSIVE, "Tripwire", "Whatever treads a print is 40% slower for 1.5 s.", ""));
        l.add(n("p6", 2, 4, "p7", 1, 2, PASSIVE, "Walk It Off", "Each footprint you leave gives you 2 mana.", ""));
        // the Token
        l.add(n("t1", 4, 1, "root", 1, 1, SKILL, "Cursed Coin", "Laden Token splits in three: one where you aim, one to each side.", "laden_token"));
        l.add(n("t2", 3, 2, "t1", 1, 2, PASSIVE, "Heavy Coin", "A calamity a token calls strikes 30% harder.", ""));
        l.add(n("t3", 5, 2, "t1", 1, 2, SKILL, "Long Wait", "A token on the ground waits 60 s instead of 30.", "laden_token"));
        l.add(n("t5", 3, 3, "t2", 1, 2, PASSIVE, "Spreading Debt", "When a laden creature's calamity lands, the nearest other enemy within 6 is laden in its place.", ""));
        l.add(n("t4", 5, 3, "t3", 1, 2, PASSIVE, "Sticky Fortune", "A token on the ground is touched from twice as far.", ""));
        l.add(n("t6", 4, 4, "t5|t4", 1, 2, PASSIVE, "Lucky Coin", "Each calamity a token calls heals you 3.", ""));
        // Calamity itself
        l.add(n("c1", 8, 1, "root", 3, 1, STAT, "Ill Star", "Calamities strike 8% harder a rank.", ""));
        l.add(n("c2", 7, 2, "c1", 1, 2, PASSIVE, "Wide Sign", "A calamity splashes: 30% of it to every other enemy within 3 blocks.", ""));
        l.add(n("c3", 9, 2, "c1", 1, 2, PASSIVE, "Aftershock", "After a calamity its bar starts again at 40, not 20.", ""));
        l.add(n("c4", 8, 3, "c2|c3", 1, 2, PASSIVE, "Omen Reader", "The marks over enemies show from 16 blocks farther.", ""));
        l.add(n("c5", 7, 4, "c4", 1, 2, PASSIVE, "Feast of Ill Luck", "Each calamity gives you 5 mana.", ""));
        l.add(n("c6", 9, 4, "c4", 1, 2, PASSIVE, "Rare Misfortune", "The rare calamities come twice as often.", ""));
        l.add(n("c7", 8, 5, "c5|c6", 1, 3, PASSIVE, "Snowballing", "Each calamity on the same creature within 10 s strikes 15% harder than the last (up to 60%).", ""));
        // Pursuit
        l.add(n("a1", 11, 1, "root", 1, 1, SKILL, "Second Shadow", "Afterimage sends out two silhouettes, walking different ways.", "afterimage"));
        l.add(n("a3", 10, 2, "a1", 3, 1, STAT, "Dread Range", "Enemies start charging their bar from 2 blocks farther a rank.", ""));
        l.add(n("a4", 12, 2, "a1", 3, 1, STAT, "Creeping Dread", "Bars charge 10% faster a rank.", ""));
        l.add(n("a2", 10, 3, "a3", 1, 2, PASSIVE, "Lure", "Whatever chases your Afterimage charges its bar twice as fast.", ""));
        l.add(n("a5", 12, 3, "a4", 1, 2, PASSIVE, "Evil Eye", "An enemy looking straight at you charges its bar 50% faster.", ""));
        l.add(n("a6", 11, 4, "a2|a5", 1, 2, SKILL, "Shadow Burst", "When your Afterimage fades it bursts: every enemy within 4 gains 40 Misfortune.", "afterimage"));
        l.add(n("a7", 11, 5, "a6", 1, 2, PASSIVE, "Lingering Doom", "A bar fades half as fast once its creature gives up.", ""));
        // Rain and Ruin
        l.add(n("n1", 14, 1, "root", 1, 1, SKILL, "Downpour", "Needle Rain lasts 8 s instead of 5.", "needle_rain"));
        l.add(n("n2", 13, 2, "n1", 1, 2, PASSIVE, "Barbed Needles", "Each needle brings 15 Misfortune instead of 10.", ""));
        l.add(n("n3", 15, 2, "n1", 1, 2, SKILL, "Wide Rain", "Needle Rain reaches 14 blocks instead of 10.", "needle_rain"));
        l.add(n("n4", 13, 3, "n2", 1, 2, SKILL, "Long Fall", "Domino lasts 25 s instead of 15.", "domino"));
        l.add(n("n5", 15, 3, "n3|n4", 1, 2, PASSIVE, "Toppling Chain", "A calamity that leaps may leap once more.", ""));
        l.add(n("n6", 14, 4, "n5", 1, 2, PASSIVE, "Heavy Pieces", "A calamity that leaps strikes 20% harder.", ""));
        // Stillness
        l.add(n("s1", 17, 1, "root", 1, 1, SKILL, "Long Breath", "Stillness lasts 6 s instead of 4.", "stillness"));
        l.add(n("s2", 16, 2, "s1", 1, 2, PASSIVE, "Broken Mirror", "A blow turned back by Stillness throws shards: 4 to every other enemy within 4.", ""));
        l.add(n("s3", 18, 2, "s1", 1, 2, PASSIVE, "Calm Feet", "Stillness holds while you walk slowly, not only standing still.", ""));
        l.add(n("s4", 16, 3, "s2", 1, 2, PASSIVE, "Turned Fate", "A blow turned back heals you for half of it.", ""));
        l.add(n("s5", 18, 3, "s3|s4", 1, 2, PASSIVE, "Glass Heart", "Each blow turned back adds 1 s to Stillness.", ""));
        // Debt
        l.add(n("l1", 20, 1, "root", 1, 1, SKILL, "Compound Interest", "Karma's Ledger counts Misfortune at 25% instead of 15%.", "karmas_ledger"));
        l.add(n("l2", 19, 2, "l1", 1, 2, PASSIVE, "Unpaid Debt", "What the Ledger's target can't pay - the damage past its health - falls on the nearest enemy within 8.", ""));
        l.add(n("l3", 21, 2, "l1", 1, 2, SKILL, "Audit", "Karma's Ledger also lands on up to 2 more marked enemies near it, at half.", "karmas_ledger"));
        l.add(n("l4", 19, 3, "l2", 1, 2, PASSIVE, "Bad Credit", "The Ledger's target charges its bar twice as fast for 10 s after.", ""));
        l.add(n("l5", 21, 3, "l3", 1, 2, SKILL, "Long Arm", "The Law Itself reaches 32 blocks instead of 24.", "the_law_itself"));
        l.add(n("l6", 20, 4, "l4|l5", 1, 2, PASSIVE, "Harsh Sentence", "Each strike of The Law Itself grows 35% instead of 25%.", ""));
        l.add(n("l8", 21, 5, "l5", 1, 2, SKILL, "No Mercy", "The Law Itself lasts 25 s instead of 20.", "the_law_itself"));
        l.add(n("l7", 20, 6, "l6|l8", 1, 3, PASSIVE, "Thirteenth Hour", "13 s after The Law Itself ends, it strikes every pursuer once more.", ""));
        // the G wheel
        l.add(n("w1", 1, 6, "p5|p6", 1, 2, WHEEL, "Cross My Path", "G wheel: a line of five footprints ahead of you, at once.", "omen_cross"));
        l.add(n("w2", 4, 6, "t6", 1, 2, WHEEL, "Bad Penny", "G wheel: a Laden Token at your feet, waiting.", "omen_penny"));
        l.add(n("w3", 14, 6, "n6|a7", 1, 2, WHEEL, "Final Notice", "G wheel: every enemy within 16 whose bar is half full or more meets its calamity now.", "omen_notice"));
        // keystones
        l.add(k("K1", 7, 7, "c7", "K2", "Prophet", "Bars charge 20% faster - but calamities strike 15% softer."));
        l.add(k("K2", 9, 7, "c7", "K1", "Harbinger", "Calamities strike 40% harder - but bars charge 20% slower."));
        l.add(k("K3", 16, 5, "s5|s4", "K4", "Jinx", "Every calamity leaps once to the nearest enemy within 8, at half."));
        l.add(k("K4", 18, 5, "s5|s4", "K3", "Curse-Bearer", "Enemies with half a bar or more hit you 10% softer, and their blows bring 30 Misfortune instead of 15."));
        l.add(k("K5", 19, 8, "l7", "K6", "Judge", "Karma's Ledger strikes bosses and elites 50% harder."));
        l.add(k("K6", 21, 8, "l7", "K5", "Executioner", "A calamity on an enemy under 30% health strikes twice."));
        return l;
    }

    // ------------------------------------------------------------------ the Anti-Magic Edge (Black Grimoire)
    private static List<Node> black() {
        List<Node> l = new ArrayList<>();
        l.add(n("root", 4, 0, null, 1, 0, ROOT, "Anti-Magic Edge", "Every blow of this book's pages leaves black flakes of anti-magic in what it cuts: for 3 s it takes 8% more from your pages.", "summon_greatsword"));
        // the Blade
        l.add(n("b1", 1, 1, "root", 3, 1, STAT, "Heavier Edge", "+5% damage from this book's pages, per rank.", ""));
        l.add(n("b2", 0, 2, "b1", 1, 2, SKILL, "Twin Zetten", "Zetten cuts twice: a second, smaller cut lands 0.4 s later at 40%.", "zetten"));
        l.add(n("b3", 2, 2, "b1", 1, 2, SKILL, "Dash Through", "Piercing Dash leaves a black line behind it that cuts everything it passed once more, 0.5 s later, at 30%.", "piercing_dash"));
        l.add(n("b4", 1, 3, "b2|b3", 1, 2, PASSIVE, "Cleave", "A page's blow also catches the nearest other foe within 3 blocks, at 35%.", ""));
        l.add(n("b5", 1, 4, "b4", 1, 2, SKILL, "Splitting Sky", "Sky Splitter throws what it strikes up into the air.", "sky_splitter"));
        // Anti-Magic
        l.add(n("a1", 4, 1, "root", 3, 1, STAT, "Null Skin", "Spells hit you 4% softer while this book is worn, per rank.", ""));
        l.add(n("a2", 3, 2, "a1", 1, 2, PASSIVE, "Spell Eater", "Each page blow eats a little magic: 3 mana back to you.", ""));
        l.add(n("a3", 5, 2, "a1", 1, 2, SKILL, "Magic Breaker", "For 4 s after Anti Magic, magic projectiles that reach you crumble to ash.", "anti_magic"));
        l.add(n("a4", 4, 3, "a2|a3", 1, 2, PASSIVE, "Shield Breaker", "Your pages strike bosses and elites 15% harder.", ""));
        l.add(n("a5", 4, 4, "a4", 1, 2, SKILL, "Null Burst", "Anti Magic bursts out of you: 6 damage to every foe within 4.", "anti_magic"));
        // Instinct
        l.add(n("i1", 7, 1, "root", 2, 1, STAT, "Ki Reach", "Ki Sense reaches 8 blocks further and its marks last 4 s longer, per rank.", ""));
        l.add(n("i2", 6, 2, "i1", 1, 2, PASSIVE, "Read the Blow", "Every 4th blow on you while you hold a sword lands at half.", ""));
        l.add(n("i3", 8, 2, "i1", 1, 2, SKILL, "Riposte", "Instinct Guard's counter cuts 50% harder.", "instinct_guard"));
        l.add(n("i4", 7, 3, "i2|i3", 1, 2, PASSIVE, "Last Breath of Ki", "Fall under 30% health and your ki surges: +25% speed for 5 s (once every 30 s).", ""));
        l.add(n("i5", 7, 4, "i4", 1, 2, SKILL, "Marked Prey", "Whatever Ki Sense marks takes 15% more from your pages while it glows.", "ki_sense"));
        // the G wheel
        l.add(n("w1", 1, 5, "b4", 1, 2, WHEEL, "Black Divergence", "G wheel: a straight dash of 8 blocks, straight through foes.", "black_divergence"));
        l.add(n("w2", 4, 5, "a4", 1, 2, WHEEL, "Null Ward", "G wheel: for 3 s every projectile that reaches you crumbles, and spells hit you half as hard.", "null_ward"));
        l.add(n("w3", 7, 5, "i4", 1, 2, WHEEL, "Black Leap", "G wheel: leap high and land without a scratch - foes within 4 of where you land are thrown back.", "falling_cleave"));
        // keystones
        l.add(k("K1", 1, 6, "b5|w1", "K2", "Berserker Edge", "Your pages cut 20% harder - but you take 10% more from everything."));
        l.add(k("K2", 3, 6, "b5|a5", "K1", "Calm Blade", "Blows on you land 15% softer - but your pages cut 10% softer."));
        l.add(k("K3", 5, 6, "a5|i5", "K4", "Devil's Debt", "Devil Union lasts 10 s longer."));
        l.add(k("K4", 7, 6, "i5|w3", "K3", "Unbroken Will", "A blow that would kill you leaves you at 1 health instead - once every 2 minutes."));
        return l;
    }

    // ------------------------------------------------------------------ the Night Path (Dark Grimoire)
    private static List<Node> dark() {
        List<Node> l = new ArrayList<>();
        l.add(n("root", 4, 0, null, 1, 0, ROOT, "Lingering Dark", "What this book's pages cut stays shrouded in darkness for 3 s: it takes 8% more from your pages.", "black_blade"));
        // Cuts
        l.add(n("c1", 1, 1, "root", 3, 1, STAT, "Keener Dark", "+5% damage from this book's pages, per rank.", ""));
        l.add(n("c2", 0, 2, "c1", 1, 2, SKILL, "Tear in Space", "Dimension Slash leaves a tear in the air: 1 s later it cuts what it hit again, at 30%.", "dimension_slash"));
        l.add(n("c3", 2, 2, "c1", 1, 2, SKILL, "Avidya Echo", "Avidya Slash cuts twice: an echo of it lands 0.3 s later at 40%.", "avidya_slash"));
        l.add(n("c4", 1, 3, "c2|c3", 1, 2, PASSIVE, "Edge of Night", "Your page blows slow what they hit by 20% for 2 s.", ""));
        l.add(n("c5", 1, 4, "c4", 1, 2, SKILL, "Deeper Thrust", "Death Thrust runs on through its target into the next foe behind it, at 60%.", "death_thrust"));
        // Darkness
        l.add(n("d1", 4, 1, "root", 2, 1, STAT, "Thick Cloak", "+2 armour while this book is worn, per rank.", ""));
        l.add(n("d2", 3, 2, "d1", 1, 2, SKILL, "Cocoon's Mercy", "Black Cocoon heals you 4 health as it closes.", "black_cocoon"));
        l.add(n("d3", 5, 2, "d1", 1, 2, PASSIVE, "Smother", "Shrouded foes strike you 10% softer.", ""));
        l.add(n("d4", 4, 3, "d2|d3", 1, 2, SKILL, "Crushing Moon", "Black Moon presses down on what it strikes: it's driven to the ground and slowed 40% for 2 s.", "black_moon"));
        l.add(n("d5", 4, 4, "d4", 1, 2, PASSIVE, "Night Feeds", "A shrouded foe that falls gives you 15 mana.", ""));
        // Senses
        l.add(n("s1", 7, 1, "root", 2, 1, STAT, "Dark Sight", "Ki Foresight also gives +10% speed for 5 s, per rank.", ""));
        l.add(n("s2", 6, 2, "s1", 1, 2, PASSIVE, "Slip Away", "After a blow lands on you, +15% speed for 2 s.", ""));
        l.add(n("s3", 8, 2, "s1", 1, 2, SKILL, "Foreseen Cut", "After Ki Foresight, your next page blow within 6 s cuts 30% harder.", "ki_foresight"));
        l.add(n("s4", 7, 3, "s2|s3", 1, 2, PASSIVE, "Black Instinct", "One blow in ten on you misses outright.", ""));
        l.add(n("s5", 7, 4, "s4", 1, 2, SKILL, "Hungry Hole", "Black Hole's pull and crush hit 20% harder.", "black_hole"));
        // the G wheel
        l.add(n("w1", 1, 5, "c4", 1, 2, WHEEL, "Shadow Step", "G wheel: step through the dark - up to 6 blocks ahead, at once.", "dark_step"));
        l.add(n("w2", 4, 5, "d3", 1, 2, WHEEL, "Void Grip", "G wheel: every foe within 8 is dragged in toward you, and shrouded.", "void_grip"));
        l.add(n("w3", 7, 5, "s4", 1, 2, WHEEL, "Night Fall", "G wheel: night falls round you for 4 s - foes within 6 are shrouded and slowed 40%.", "night_fall"));
        // keystones
        l.add(k("K1", 1, 6, "c5|w1", "K2", "Dark Swordsman", "Your pages cut 15% harder - but you wear 2 less armour."));
        l.add(k("K2", 3, 6, "c5|d5", "K1", "Patient Dark", "Your pages cut shrouded foes 25% harder (instead of 8%)."));
        l.add(k("K3", 5, 6, "d5|s5", "K4", "Endless Night", "Event Horizon cuts 25% harder."));
        l.add(k("K4", 7, 6, "s5|w3", "K3", "Zone Sense", "Inside your Mana Zone, blows on you land 20% softer."));
        return l;
    }

    // ------------------------------------------------------------------ the Gale Road (Wind Grimoire)
    private static List<Node> wind() {
        List<Node> l = new ArrayList<>();
        l.add(n("root", 4, 0, null, 1, 0, ROOT, "Tailwind", "Every blow of this book's pages puts the wind at your back: +5% speed for 3 s, up to three times over.", "sylphs_breath"));
        // Blades
        l.add(n("g1", 1, 1, "root", 3, 1, STAT, "Sharper Gusts", "+5% damage from this book's pages, per rank.", ""));
        l.add(n("g2", 0, 2, "g1", 1, 2, SKILL, "Second Shower", "Wind Blade Shower's blades come round again: what they cut is cut once more, 0.3 s later, at 30%.", "wind_blade_shower"));
        l.add(n("g3", 2, 2, "g1", 1, 2, SKILL, "Hungry Fang", "Tornado Fang cuts 25% harder.", "tornado_fang"));
        l.add(n("g4", 1, 3, "g2|g3", 1, 2, PASSIVE, "Cutting Wind", "Your page blows strip 2 armour from what they hit, for 4 s.", ""));
        l.add(n("g5", 1, 4, "g4", 1, 2, SKILL, "Euros Pierces", "Spirit of Euros strikes 30% harder.", "spirit_of_euros"));
        // Spirits
        l.add(n("s1", 4, 1, "root", 2, 1, STAT, "Sylph's Grace", "+20 maximum mana while this book is worn, per rank.", ""));
        l.add(n("s2", 3, 2, "s1", 1, 2, SKILL, "Zephyr's Edge", "Spirit of Zephyr cuts 25% harder.", "spirit_of_zephyr"));
        l.add(n("s3", 5, 2, "s1", 1, 2, PASSIVE, "Riding the Wind", "In Spirit Dive, your pages strike 15% harder.", "spirit_dive"));
        l.add(n("s4", 4, 3, "s2|s3", 1, 2, SKILL, "Boreas' Return", "Spirit of Boreas's halberds slow what they hit by 30% for 2 s.", "spirit_of_boreas"));
        l.add(n("s5", 4, 4, "s4", 1, 2, SKILL, "Eye of the Storm", "Spirit Storm gives you back 1 health for every blow it lands.", "spirit_storm"));
        // Air
        l.add(n("a1", 7, 1, "root", 2, 1, STAT, "Light Step", "+5% speed while this book is worn, per rank.", ""));
        l.add(n("a2", 6, 2, "a1", 1, 2, PASSIVE, "Gust Guard", "Arrows and other projectiles hit you 20% softer.", ""));
        l.add(n("a3", 8, 2, "a1", 1, 2, SKILL, "Hushed Return", "Spirit's Hushed Dance also gives you +30% speed for 2 s.", "hushed_dance"));
        l.add(n("a4", 7, 3, "a2|a3", 1, 2, PASSIVE, "Pushback", "A blow struck at you up close throws its striker back on the wind (once every 3 s).", ""));
        l.add(n("a5", 7, 4, "a4", 1, 2, PASSIVE, "Mana on the Wind", "Each page blow gives you 2 mana back.", ""));
        // the G wheel: ways to move and to keep clear - none of them strikes
        l.add(n("w1", 1, 5, "g4", 1, 2, WHEEL, "Updraft", "G wheel: the wind lifts you high into the air, and you drift down light as a leaf.", "wind_updraft"));
        l.add(n("w2", 4, 5, "s4", 1, 2, WHEEL, "Crosswind", "G wheel: a gust that blows every foe within 8 blocks away from you.", "wind_crosswind"));
        l.add(n("w4", 0, 5, "g5|w1", 1, 2, WHEEL, "Zephyr Edge", "G wheel: call the Zephyr Edge - a long blade of pressed wind - into your hand (on the Stellar side, the Meridian Spike).", "wind_zephyr_edge"));
        l.add(n("w3", 7, 5, "a4", 1, 2, WHEEL, "Sylph Ward", "G wheel: 4 s of wind round you - projectiles that reach you are torn apart, and whoever strikes you up close is thrown back.", "wind_shelter"));
        // keystones
        l.add(k("K1", 1, 6, "g5|w1", "K2", "Gale Force", "Your pages strike 15% harder - but you take 10% more from everything."));
        l.add(k("K2", 3, 6, "g5|s5", "K1", "Calm Air", "While your mana is above half, blows on you land 15% softer."));
        l.add(k("K3", 5, 6, "s5|a5", "K4", "Storm Caller", "Spirit Storm strikes 30% harder."));
        l.add(k("K4", 7, 6, "a5|w3", "K3", "Wind Body", "In Spirit Dive, blows on you land 20% softer."));
        // Stellar (the book's Stellar Half: these only matter once it is open)
        l.add(n("t1", 3, 3, "s1", 1, 2, PASSIVE, "Northern Light", "Stellar: one more star out at once (7).", ""));
        l.add(n("t2", 2, 4, "t1", 1, 2, PASSIVE, "Long Night", "Stellar: your stars shine 5 s longer.", ""));
        l.add(n("t3", 5, 3, "s1", 1, 2, SKILL, "Swift Step", "Stellar: Star Step's cooldown is 2.5 s and it costs 8 mana.", "star_step"));
        l.add(n("t4", 3, 5, "t2|t3", 1, 2, PASSIVE, "Heavy Sky", "Stellar: one more star out at once again (8).", ""));
        l.add(n("t5", 5, 5, "t3|t4", 1, 2, SKILL, "Deep Collapse", "Stellar: Collapse Point strikes 2 harder for every star it takes.", "collapse_point"));
        l.add(k("K5", 3, 7, "t4|t5", "K6", "Pole Star", "Stellar: a Fixed Star counts as three stars - three lances from it, three stars' weight in a Collapse Point."));
        // the forms (Stellar Half addon): Gale Form's upgrades, Star Form's, and the keystone that joins them
        l.add(n("f1", 6, 4, "s3", 1, 2, SKILL, "Long Twister", "Skybreaker's tornado holds for 5 s instead of 3.", "spirit_dive"));
        l.add(n("f2", 6, 5, "f1", 1, 2, PASSIVE, "Steady Gale", "Gale Form drains 2 mana a second instead of 3.", "spirit_dive"));
        l.add(n("f3", 2, 5, "t2", 1, 2, SKILL, "Seventh Star", "Stellar: Star Form's halo holds 7 stars.", "stellar_crown"));
        l.add(n("f4", 1, 7, "f3", 1, 2, PASSIVE, "Long Crown", "Stellar: Star Form lasts 10 s longer.", "stellar_crown"));
        l.add(k("K7", 4, 7, "f2|f4", null, "Twin Sky", "Stellar: turn the book over while in Gale Form or Star Form to join both skies for 20 s (after you beat your Star Double once more). 180 s between; it spends all your mana when it ends."));
        l.add(k("K6", 5, 7, "t4|t5", "K5", "Meteor Shower", "Stellar: a Star Lance splits in two where it first strikes, each half at 40%."));
        return l;
    }

    // ------------------------------------------------------------------ the Sun's Arc (Meridian Grimoire)
    private static List<Node> meridian() {
        List<Node> l = new ArrayList<>();
        l.add(n("root", 4, 0, null, 1, 0, ROOT, "Gather Light", "Every blow of this book's pages gathers a little light: your sun meter climbs 2%.", "hearth_star"));
        // Day
        l.add(n("d1", 1, 1, "root", 3, 1, STAT, "Brighter Day", "+5% damage from the day pages, per rank.", ""));
        l.add(n("d2", 0, 2, "d1", 1, 2, SKILL, "Twin Stars", "Hearth Star bursts twice: a second, smaller burst 0.5 s after the first, at 40%.", "hearth_star"));
        l.add(n("d3", 2, 2, "d1", 1, 2, SKILL, "Reaver's Arc", "The Dayreaver's blows strike 10% harder and set what they hit alight.", "call_dayreaver"));
        l.add(n("d4", 1, 3, "d2|d3", 1, 2, PASSIVE, "Noon Heat", "While your sun meter is at 90% or more, your pages strike 15% harder.", ""));
        l.add(n("d5", 1, 4, "d4", 1, 2, SKILL, "Flare Shards", "Haughty Flare throws off embers: each foe it hits sends one into another foe within 6, for 3 damage.", "haughty_flare"));
        // Night
        l.add(n("n1", 7, 1, "root", 3, 1, STAT, "Deeper Night", "+5% damage from the night pages, per rank.", ""));
        l.add(n("n2", 6, 2, "n1", 1, 2, SKILL, "Long Lamp", "Lamplight strikes 25% harder.", "lamplight"));
        l.add(n("n3", 8, 2, "n1", 1, 2, SKILL, "Warm Mend", "Warm Hands heals you 3 more.", "warm_hands"));
        l.add(n("n4", 7, 3, "n2|n3", 1, 2, PASSIVE, "Ember Ward", "While the book holds its night pages, blows on you land 10% softer.", ""));
        l.add(n("n5", 7, 4, "n4", 1, 2, SKILL, "Coal's Last Word", "Every blow of Last Coal gives you 10 mana back.", "last_coal"));
        // Horizon
        l.add(n("h1", 4, 1, "root", 2, 1, STAT, "Sunlit Body", "+2 maximum health while this book is worn, per rank.", ""));
        l.add(n("h2", 3, 2, "h1", 1, 2, PASSIVE, "Dawn Rush", "When the book turns its pages - at dawn, at dusk - you get +20% speed for 10 s.", ""));
        l.add(n("h3", 5, 2, "h1", 1, 2, SKILL, "Zenith's Reach", "Zenith Unbound strikes 25% harder.", "zenith_unbound"));
        l.add(n("h4", 4, 3, "h2|h3", 1, 2, PASSIVE, "Afterglow", "For 5 s after a page fells a foe, your pages strike 10% harder.", ""));
        l.add(n("h5", 4, 4, "h4", 1, 2, PASSIVE, "Solar Wind", "Your page blows push what they hit back a little.", ""));
        // the G wheel: ways to move, mend and turn the day - none of them strikes
        l.add(n("w1", 1, 5, "d4", 1, 2, WHEEL, "Solar Step", "G wheel: a dash of 6 blocks on a trail of light.", "sun_step"));
        l.add(n("w2", 4, 5, "h4", 1, 2, WHEEL, "Morning Light", "G wheel: soft light mends you - 4 health over 4 s, and +20% speed while it lasts.", "sun_morning"));
        l.add(n("w3", 7, 5, "n4", 1, 2, WHEEL, "Sun Gift", "G wheel: your sun meter is 30% higher for 20 s.", "sun_glow"));
        // keystones
        l.add(k("K1", 1, 6, "d5|w1", "K2", "Day's Champion", "The day pages strike 20% harder - the night pages 10% softer."));
        l.add(k("K2", 3, 6, "d5|h5", "K1", "Night's Keeper", "The night pages strike 20% harder - the day pages 10% softer."));
        l.add(k("K3", 5, 6, "h5|n5", "K4", "Endless Noon", "Zenith Unbound lasts 10 s longer."));
        l.add(k("K4", 7, 6, "n5|w3", "K3", "Long Dusk", "The night pages strike 15% harder."));
        return l;
    }

    // ------------------------------------------------------------------ the Heartbeat Path (Overdrive Grimoire)
    private static List<Node> overdrive() {
        List<Node> l = new ArrayList<>();
        l.add(n("root", 4, 0, null, 1, 0, ROOT, "Racing Heart", "Every blow of this book's pages beats your heart 1 bpm faster still.", "heartbeat"));
        // Draw
        l.add(n("d1", 1, 1, "root", 3, 1, STAT, "Keen Edge", "+5% damage from this book's pages, per rank.", ""));
        l.add(n("d2", 0, 2, "d1", 1, 2, SKILL, "Thunderclap Echo", "Thunderclap Draw cuts 25% harder.", "pulse_cut"));
        l.add(n("d3", 2, 2, "d1", 1, 2, SKILL, "Deep Flatline", "Flatline runs 25% harder.", "flatline"));
        l.add(n("d4", 1, 3, "d2|d3", 1, 2, PASSIVE, "Fast Hands", "+10% attack speed while the Heartline is in your hand.", ""));
        l.add(n("d5", 1, 4, "d4", 1, 2, SKILL, "Ribbon Snap", "Ribbon Bind's pull ends in a second cut, at 40%.", "ribbon_bind"));
        // Pulse
        l.add(n("p1", 4, 1, "root", 2, 1, STAT, "Strong Heart", "+2 maximum health while this book is worn, per rank.", ""));
        l.add(n("p2", 3, 2, "p1", 1, 2, PASSIVE, "Quick Blood", "Your heart climbs 25% faster.", ""));
        l.add(n("p3", 5, 2, "p1", 1, 2, PASSIVE, "Running Hot", "While you're Hot or past it, your pages strike 10% harder still.", ""));
        l.add(n("p4", 4, 3, "p2|p3", 1, 2, PASSIVE, "Trained Heart", "The Redline strains you every 4 s instead of every 2.", ""));
        l.add(n("p5", 4, 4, "p4", 1, 2, SKILL, "Tachy Storm", "Tachycardia cuts 20% harder.", "tachycardia"));
        // Survive
        l.add(n("s1", 7, 1, "root", 2, 1, STAT, "Endurance", "+5% speed while this book is worn, per rank.", ""));
        l.add(n("s2", 6, 2, "s1", 1, 2, SKILL, "Deep Breath", "Second Wind heals you 3 more.", "second_wind"));
        l.add(n("s3", 8, 2, "s1", 1, 2, SKILL, "Long Read", "Read the Pulse waits 5 s for the attack instead of 3.", "heartbeat"));
        l.add(n("s4", 7, 3, "s2|s3", 1, 2, PASSIVE, "Quick Recovery", "When you collapse, it lasts half as long.", ""));
        l.add(n("s5", 7, 4, "s4", 1, 2, PASSIVE, "Blood Rush", "Each page blow gives you 2 mana back.", ""));
        // the G wheel: ways to move and steady yourself - none of them strikes
        l.add(n("w1", 1, 5, "d4", 1, 2, WHEEL, "Sheathe", "G wheel: sheathe the blade and spring 5 blocks back.", "od_sheathe"));
        l.add(n("w2", 4, 5, "p4", 1, 2, WHEEL, "Breathe", "G wheel: one long breath - your heart drops 30 bpm at once.", "od_breathe"));
        l.add(n("w3", 7, 5, "s4", 1, 2, WHEEL, "Pulse Sense", "G wheel: for 6 s you hear every heart within 20 - each foe's beat shows over it, and you move 10% quicker.", "od_sense"));
        // keystones
        l.add(k("K1", 1, 6, "d5|w1", "K2", "Iron Heart", "The Redline never strains you - but your heart can't climb past 210."));
        l.add(k("K2", 3, 6, "d5|p5", "K1", "Steady Hand", "While the Heartline is in your hand, you can't be knocked back."));
        l.add(k("K3", 5, 6, "p5|s5", "K4", "Flatliner", "Final Beat keeps 40% of the heart rate it spends."));
        l.add(k("K4", 7, 6, "s5|w3", "K3", "Afterimage", "Adrenaline Rush leaves an afterimage where you stood: the next attack on you in 3 s strikes it instead."));
        return l;
    }

    // ------------------------------------------------------------------ the Forecast (Weather Grimoire)
    private static List<Node> weather() {
        List<Node> l = new ArrayList<>();
        l.add(n("root", 4, 0, null, 1, 0, ROOT, "Your Own Sky", "Every blow of this book's pages gives you 1 mana back.", "rainbow"));
        // Sky
        l.add(n("k1", 1, 1, "root", 3, 1, STAT, "Harder Sky", "+5% damage from Sunbeam, Thunderclap and Hailstorm, per rank.", ""));
        l.add(n("k2", 0, 2, "k1", 1, 2, SKILL, "Burning Ray", "Sunbeam burns 25% harder.", "sunbeam"));
        l.add(n("k3", 2, 2, "k1", 1, 2, SKILL, "Split Bolt", "Thunderclap strikes 25% harder.", "thunder_strike"));
        l.add(n("k4", 1, 3, "k2|k3", 1, 2, SKILL, "Heavy Hail", "Hailstorm hammers 25% harder.", "hailstorm"));
        l.add(n("k5", 1, 4, "k4", 1, 2, PASSIVE, "Open Sky", "While your forecast is Sun or Storm, your pages strike 10% harder.", ""));
        // Front
        l.add(n("f1", 4, 1, "root", 3, 1, STAT, "Pressure Front", "+5% damage from Downpour, Gale and Cyclone, per rank.", ""));
        l.add(n("f2", 3, 2, "f1", 1, 2, SKILL, "Soaking Rain", "Downpour strikes 25% harder.", "downpour"));
        l.add(n("f3", 5, 2, "f1", 1, 2, SKILL, "Strong Gale", "Gale strikes 25% harder.", "gale"));
        l.add(n("f4", 4, 3, "f2|f3", 1, 2, SKILL, "Wide Cyclone", "Cyclone strikes 25% harder.", "cyclone"));
        l.add(n("f5", 4, 4, "f4", 1, 2, SKILL, "Thick Fog", "Inside your Fog Bank, blows on you land a further 10% softer.", "fog_bank"));
        // Climate
        l.add(n("c1", 7, 1, "root", 2, 1, STAT, "Weathered", "+2 maximum health while this book is worn, per rank.", ""));
        l.add(n("c2", 6, 2, "c1", 1, 2, PASSIVE, "Warm Front", "Rain: every hit heals you 0.5 more.", ""));
        l.add(n("c3", 8, 2, "c1", 1, 2, PASSIVE, "Cold Front", "Hail: your hits chill 10% more.", ""));
        l.add(n("c4", 7, 3, "c2|c3", 1, 2, PASSIVE, "Fair Weather", "Sun: your pages strike 5% harder still.", ""));
        l.add(n("c5", 7, 4, "c4", 1, 2, PASSIVE, "Still Air", "Wind: +5% more speed. Fog: blows on you land 5% softer still.", ""));
        // the G wheel: ways to move, keep dry and clear the sky - none of them strikes
        l.add(n("w1", 1, 5, "k4", 1, 2, WHEEL, "Tailwind Hop", "G wheel: the wind under you - a long leap forward, landing soft.", "wx_hop"));
        l.add(n("w2", 4, 5, "f4", 1, 2, WHEEL, "Umbrella", "G wheel: for 5 s your cloud covers you - projectiles that reach you break on it.", "wx_umbrella"));
        l.add(n("w3", 7, 5, "c4", 1, 2, WHEEL, "Clear Skies", "G wheel: your sky clears to Sun - fire on you goes out and every harmful effect on you lifts.", "wx_clear"));
        // keystones
        l.add(k("K1", 1, 6, "k5|w1", "K2", "Lightning Rod", "Thunderclap and the Eye's bolts on a soaked foe jump to another soaked foe within 6, at 50%."));
        l.add(k("K2", 3, 6, "k5|f5", "K1", "Permafrost", "Hailstorm and Hail's hits chill twice as hard."));
        l.add(k("K3", 5, 6, "f5|c5", "K4", "Eye Wall", "Eye of the Storm lasts 10 s longer."));
        l.add(k("K4", 7, 6, "c5|w3", "K3", "Changing Skies", "When the forecast changes, you keep the last one's gift too."));
        return l;
    }

    // ------------------------------------------------------------------ the Vault (Treasure Grimoire)
    private static List<Node> treasure() {
        List<Node> l = new ArrayList<>();
        l.add(n("root", 4, 0, null, 1, 0, ROOT, "Open Ripples", "Every blow of this book's pages gives you 1 mana back.", "vault_volley"));
        // Arsenal
        l.add(n("a1", 1, 1, "root", 3, 1, STAT, "Sharper Steel", "+5% damage from Vault Volley, Gilded Spear, Seeking Blades and Treasure Barrage, per rank.", ""));
        l.add(n("a2", 0, 2, "a1", 1, 2, SKILL, "Heavier Spear", "Gilded Spear strikes 25% harder.", "gilded_spear"));
        l.add(n("a3", 2, 2, "a1", 1, 2, SKILL, "Keen Hunters", "Seeking Blades strike 25% harder.", "seeking_blades"));
        l.add(n("a4", 1, 3, "a2|a3", 1, 2, SKILL, "Faster Barrage", "Treasure Barrage strikes 20% harder.", "treasure_barrage"));
        l.add(n("a5", 1, 4, "a4", 1, 2, PASSIVE, "Gold Edge", "While King's Vault is open, your pages strike 10% harder still.", ""));
        // Chains
        l.add(n("c1", 4, 1, "root", 2, 1, STAT, "Gilded Frame", "+2 maximum health while this book is worn, per rank.", ""));
        l.add(n("c2", 3, 2, "c1", 1, 2, SKILL, "Tighter Chains", "Vault Chains strike 25% harder.", "vault_chains"));
        l.add(n("c3", 5, 2, "c1", 1, 2, SKILL, "Wall of Edges", "Blade Wall strikes 25% harder.", "blade_wall"));
        l.add(n("c4", 4, 3, "c2|c3", 1, 2, PASSIVE, "Gilded Guard", "Inside your Vault Aegis, blows land 10% softer still.", ""));
        l.add(n("c5", 4, 4, "c4", 1, 2, SKILL, "Heavy Rain", "Blade Rain strikes 25% harder.", "blade_rain"));
        // Vault
        l.add(n("v1", 7, 1, "root", 2, 1, STAT, "Light Purse", "+5% speed while this book is worn, per rank.", ""));
        l.add(n("v2", 6, 2, "v1", 1, 2, PASSIVE, "Deep Vault", "Open Vault holds two more portals open (up to seven).", ""));
        l.add(n("v3", 8, 2, "v1", 1, 2, PASSIVE, "Long Ripples", "Open Vault's portals stay open 4 s longer.", ""));
        l.add(n("v4", 7, 3, "v2|v3", 1, 2, SKILL, "Key Turn", "Sundering Key strikes 20% harder.", "vault_breaker"));
        l.add(n("v5", 7, 4, "v4", 1, 2, PASSIVE, "Treasury", "Each page blow gives you 2 mana more.", ""));
        l.add(n("a6", 0, 4, "a4", 1, 2, PASSIVE, "Weapon Variety", "Now and then an Arsenal blow lands as an axe (cleaves a foe beside it at 50%), a mace (knocks back) or a rapier (pierces for 10% more).", ""));
        l.add(n("a7", 2, 4, "a4", 1, 2, SKILL, "Echoing Volley", "Vault Volley fires a second round a second later.", ""));
        l.add(n("c6", 3, 4, "c4", 1, 2, PASSIVE, "Heavy Links", "Your other pages strike a chained foe 15% harder.", ""));
        l.add(n("c7", 5, 4, "c4", 1, 2, SKILL, "Chain Web", "Vault Chains also binds the nearest other foe.", ""));
        l.add(n("v6", 6, 4, "v4", 1, 2, PASSIVE, "Interest", "Every 10 s without a Treasure cast stores a portal (up to 2); your next page opens with them.", ""));
        l.add(n("v7", 8, 4, "v4", 1, 2, PASSIVE, "Golden Return", "Open Vault's portals that close unused give you 3 mana each.", ""));
        // Relics: slots for the vault's relics (found on bosses and in Rift chests)
        l.add(n("r1", 10, 1, "root", 1, 1, PASSIVE, "First Setting", "Opens a relic slot. Right-click a relic with this book worn to set it.", ""));
        l.add(n("r2", 9, 2, "r1", 1, 2, PASSIVE, "Collector's Eye", "Relics drop twice as often, and a dropped relic glitters.", ""));
        l.add(n("r3", 11, 2, "r1", 1, 2, PASSIVE, "Second Setting", "Opens a second relic slot.", ""));
        l.add(n("r4", 10, 3, "r2|r3", 1, 3, PASSIVE, "Third Setting", "Opens a third relic slot.", ""));
        // the G wheel: ways to move and keep safe - none of them strikes
        l.add(n("w1", 1, 5, "a4", 1, 2, WHEEL, "Chain Grapple", "G wheel: a chain shoots from a ripple to where you look (24 blocks) and pulls you there.", "tr_grapple"));
        l.add(n("w2", 4, 5, "c4", 1, 2, WHEEL, "Ripple Ward", "G wheel: for 4 s, projectiles that reach you fall into a portal.", "tr_ward"));
        l.add(n("w3", 7, 5, "v4", 1, 2, WHEEL, "Gold Lift", "G wheel: a broad blade slides out under you and carries you up 8 blocks; you land soft.", "tr_lift"));
        // keystones
        l.add(k("K1", 1, 6, "a5|w1", "K2", "Golden Hoard", "Each open portal makes the weapons 8% harder instead of 5%."));
        l.add(k("K2", 3, 6, "a5|c5", "K1", "Iron Wall", "While King's Vault is open, blows on you land 15% softer."));
        l.add(k("K3", 5, 6, "c5|v5", "K4", "King's Hoard", "King's Vault stays open 10 s longer."));
        l.add(k("K4", 7, 6, "v5|w3", "K3", "Answering Steel", "Vault Aegis answers every blow with two weapons."));
        l.add(k("K5", 9, 4, "r4", "K6", "Hoarder's Curse", "Each relic set makes your pages 4% harder - and blows on you 2% harder."));
        l.add(k("K6", 11, 4, "r4", "K5", "Travelling Light", "+3% speed for each empty relic slot."));
        return l;
    }

    // ------------------------------------------------------------------ the Edge (Slash Grimoire)
    private static List<Node> slash() {
        List<Node> l = new ArrayList<>();
        l.add(n("root", 4, 0, null, 1, 0, ROOT, "Clean Lines", "Your pages cut 10% deeper into anything under half health.", "phantom_slash"));
        // Precision
        l.add(n("e1", 1, 1, "root", 3, 1, STAT, "Fine Edge", "+5% damage from this book's pages, per rank.", ""));
        l.add(n("e2", 0, 2, "e1", 1, 2, SKILL, "Longer Line", "Hairline cuts 25% harder.", "phantom_slash"));
        l.add(n("e3", 2, 2, "e1", 1, 2, SKILL, "Wide Mantis", "Mantis Crescent cuts 25% harder.", "crescent_cut"));
        l.add(n("e4", 1, 3, "e2|e3", 1, 2, SKILL, "Deeper Cross", "Reaper's Cross cuts 25% harder.", "cross_reaper"));
        l.add(n("e5", 1, 4, "e4", 1, 2, SKILL, "Full Harvest", "Grim Harvest cuts 20% harder.", "bloody_massacre"));
        // Wounds
        l.add(n("b1", 4, 1, "root", 2, 1, STAT, "Thin Skin", "+2 maximum health while this book is worn, per rank.", ""));
        l.add(n("b2", 3, 2, "b1", 1, 2, SKILL, "Finer Mince", "Mincing Sphere cuts 25% harder.", "thousand_cuts"));
        l.add(n("b3", 5, 2, "b1", 1, 2, SKILL, "Opened Wide", "Hidden Wounds burst 25% harder.", "bleeding_edge"));
        l.add(n("b4", 4, 3, "b2|b3", 1, 2, PASSIVE, "Blood Scent", "Your pages cut 15% harder into anything under half health.", ""));
        l.add(n("b5", 4, 4, "b4", 1, 2, PASSIVE, "Red Harvest", "Each foe your pages fell gives you 2 health.", ""));
        // Blur
        l.add(n("s1", 7, 1, "root", 2, 1, STAT, "Light Feet", "+5% speed while this book is worn, per rank.", ""));
        l.add(n("s2", 6, 2, "s1", 1, 2, SKILL, "Already There", "Behind You cuts 25% harder.", "shadow_step_slash"));
        l.add(n("s3", 8, 2, "s1", 1, 2, SKILL, "Longer Carnival", "Cutting Carnival lasts 5 s longer.", "ripper_frenzy"));
        l.add(n("s4", 7, 3, "s2|s3", 1, 2, PASSIVE, "Afterblur", "For 2 s after a page lands, you move 15% faster.", ""));
        l.add(n("s5", 7, 4, "s4", 1, 2, PASSIVE, "Edge Mana", "Each page blow gives you 2 mana back.", ""));
        // the G wheel: ways to move and keep clear - none of them cuts
        l.add(n("w1", 1, 5, "e4", 1, 2, WHEEL, "Blur Step", "G wheel: a blur of 7 blocks wherever you look.", "sl_blur"));
        l.add(n("w2", 4, 5, "b4", 1, 2, WHEEL, "Mark Prey", "G wheel: for 6 s every foe within 20 shows a scar where it's weakest, and you move 10% faster.", "sl_mark"));
        l.add(n("w3", 7, 5, "s4", 1, 2, WHEEL, "Sidestep", "G wheel: a quick step aside - the next blow on you in 2 s misses.", "sl_side"));
        // keystones
        l.add(k("K1", 1, 6, "e5|w1", "K2", "Thousand Lines", "Your pages cut 15% harder - but you take 10% more from everything."));
        l.add(k("K2", 3, 6, "e5|b5", "K1", "Surgeon", "Anything under 30% health takes 25% more from your pages."));
        l.add(k("K3", 5, 6, "b5|s5", "K4", "Endless Carnival", "Cutting Carnival lasts 10 s longer."));
        l.add(k("K4", 7, 6, "s5|w3", "K3", "Ghost Step", "After Behind You, the next blow on you in 2 s misses."));
        return l;
    }

    public static Node node(int book, String id) {
        if (book < 0 || book >= TREES.size()) return null;
        for (Node x : TREES.get(book)) if (x.id().equals(id)) return x;
        return null;
    }

    // ------------------------------------------------------------------ which book
    public static int kind(ItemStack b) {
        if (b == null || b.isEmpty()) return -1;
        if (b.is(AddonItemRegistry.VECTOR_GRIMOIRE.get())) return VECTOR;
        if (b.is(AddonItemRegistry.FUSE_GRIMOIRE.get())) return FUSE;
        if (b.is(AddonItemRegistry.FORESEEN_GRIMOIRE.get())) return FORESEEN;
        if (b.is(AddonItemRegistry.BOUND_GRIMOIRE.get())) return BOUND;
        if (b.is(AddonItemRegistry.OMEN_GRIMOIRE.get())) return OMEN;
        if (b.is(AddonItemRegistry.BLACK_GRIMOIRE.get())) return BLACK;
        if (b.is(AddonItemRegistry.DARK_GRIMOIRE.get())) return DARK;
        if (b.is(AddonItemRegistry.WIND_GRIMOIRE.get())) return WIND;
        if (b.is(AddonItemRegistry.MERIDIAN_GRIMOIRE.get())) return MERIDIAN;
        if (b.is(AddonItemRegistry.OVERDRIVE_GRIMOIRE.get())) return OVERDRIVE;
        if (b.is(AddonItemRegistry.WEATHER_GRIMOIRE.get())) return WEATHER;
        if (b.is(AddonItemRegistry.TREASURE_GRIMOIRE.get())) return TREASURE;
        if (b.is(AddonItemRegistry.SLASH_GRIMOIRE.get())) return SLASH;
        return -1;
    }
    public static ItemStack book(Player p) { ItemStack b = Utils.getPlayerSpellbookStack(p); return b == null ? ItemStack.EMPTY : b; }
    public static int kind(Player p) { return kind(book(p)); }

    // ------------------------------------------------------------------ what a tree holds
    public static CompoundTag data(ItemStack b) { return b.getOrCreateTagElement("BT"); }

    public static int rank(ItemStack b, String id) {
        if (b == null || b.isEmpty() || !b.hasTag()) return "root".equals(id) ? 1 : 0;
        if ("root".equals(id)) return 1;
        return b.getTag().getCompound("BT").getCompound("r").getInt(id);
    }
    public static int rank(Player p, String id) { return rank(book(p), id); }
    public static boolean has(Player p, String id) { return rank(p, id) > 0; }

    public static float xp(ItemStack b) { return b == null || !b.hasTag() ? 0 : b.getTag().getCompound("BT").getFloat("xp"); }

    /** Growth level: the n-th level takes 12 n growth (0 .. 30). */
    public static int level(float xp) {
        int l = 0;
        float need = 12;
        while (l < MAX_LEVEL && xp >= need) { xp -= need; l++; need = 12 * (l + 1); }
        return l;
    }
    public static int level(ItemStack b) { return level(xp(b)); }
    public static int level(Player p) { return level(book(p)); }
    /** Growth still wanted for the next level, and how much the whole level takes. */
    public static float[] toNext(float xp) {
        int l = 0; float need = 12;
        while (l < MAX_LEVEL && xp >= need) { xp -= need; l++; need = 12 * (l + 1); }
        return l >= MAX_LEVEL ? new float[]{0, 1} : new float[]{xp, need};
    }

    /** Points: the growth level and two a mastery level - and the Bond Tree, the biggest, twice the growth level. */
    public static int points(ItemStack b) { return level(b) * (kind(b) == BOUND || kind(b) == OMEN ? 2 : 1) + 2 * GrimoireMastery.level(b) + BossRelics.treePoints(b) + BookQuests.treePoints(b); }
    public static int spent(ItemStack b) {
        int k = kind(b), s = 0;
        if (k < 0) return 0;
        for (Node x : TREES.get(k)) if (!"root".equals(x.id())) s += rank(b, x.id()) * x.cost();
        return s;
    }

    /** Why a node can't take another rank now, or null if it can. */
    /** The Gale Road's Stellar nodes: unseen (and sealed) until the Wind Grimoire's Stellar Half is open. */
    public static final java.util.Set<String> STELLAR_NODES = java.util.Set.of("t1", "t2", "t3", "t4", "t5", "K5", "K6", "f3", "f4", "K7");

    public static boolean hidden(ItemStack b, Node x) {
        return kind(b) == WIND && STELLAR_NODES.contains(x.id()) && !StellarSide.open(b);
    }

    /** The nodes a book shows on its board. */
    public static List<Node> visible(int tree, ItemStack b) {
        List<Node> out = new ArrayList<>();
        for (Node n : TREES.get(tree)) if (!hidden(b, n)) out.add(n);
        return out;
    }

    public static String blocked(ItemStack b, Node x) {
        if (hidden(b, x)) return "Sealed - the Stellar Half isn't open";
        int r = rank(b, x.id());
        if (x.kind() == ROOT) return "Always yours";
        if (r >= x.ranks()) return x.ranks() > 1 ? "All ranks learned" : "Learned";
        boolean ok = x.req().length == 0;
        for (String q : x.req()) if (rank(b, q) > 0) { ok = true; break; }
        if (!ok) {
            StringBuilder s = new StringBuilder("Needs ");
            for (int i = 0; i < x.req().length; i++) { Node q = node(kind(b), x.req()[i]); s.append(i > 0 ? " or " : "").append(q == null ? x.req()[i] : q.name()); }
            return s.toString();
        }
        if (x.excl() != null && rank(b, x.excl()) > 0) return "You took " + node(kind(b), x.excl()).name();
        if (points(b) - spent(b) < x.cost()) return "Needs " + x.cost() + (x.cost() == 1 ? " point" : " points");
        return null;
    }

    // ------------------------------------------------------------------ server: growth, learning, unlearning
    private static final Map<UUID, Long> RESPEC = new HashMap<>();

    /** The book grows: amount of growth, if this book is the one worn. */
    public static void grow(ServerPlayer p, int kind, float amount) {
        ItemStack b = book(p);
        if (kind(b) != kind || amount <= 0) return;
        int before = level(b);
        CompoundTag d = data(b);
        d.putFloat("xp", Math.min(1e7f, d.getFloat("xp") + amount));
        int after = level(b);
        if (after > before) {
            p.displayClientMessage(Component.literal("✦ " + TREE[kind] + ": level " + after + " - a point to spend (G, then the middle)").withStyle(ChatFormatting.AQUA), false);
            FxUtil.play(p.serverLevel(), p.position(), "tree_learn", 0.9f, 1.2f);
            sync(p, false);
        } else if (p.tickCount % 10 == 0) sync(p, false);
    }

    public static void learn(ServerPlayer p, String id) {
        ItemStack b = book(p);
        int k = kind(b);
        Node x = node(k, id);
        if (x == null) return;
        String why = blocked(b, x);
        if (why != null) { p.displayClientMessage(Component.literal(why).withStyle(ChatFormatting.RED), true); return; }
        CompoundTag r = data(b).getCompound("r");
        r.putInt(id, r.getInt(id) + 1);
        data(b).put("r", r);
        FxUtil.play(p.serverLevel(), p.position(), "tree_learn", 0.8f, 1f + 0.1f * r.getInt(id));
        sync(p, false);
    }

    public static void respec(ServerPlayer p) {
        ItemStack b = book(p);
        if (kind(b) < 0) return;
        long now = p.level().getGameTime(), until = RESPEC.getOrDefault(p.getUUID(), 0L);
        if (now < until) { p.displayClientMessage(Component.literal("You can unlearn again in " + (until - now + 19) / 20 + " s").withStyle(ChatFormatting.RED), true); return; }
        data(b).put("r", new CompoundTag());
        RESPEC.put(p.getUUID(), now + RESPEC_TICKS);
        p.displayClientMessage(Component.literal("Every point is back in your hand.").withStyle(ChatFormatting.AQUA), true);
        sync(p, false);
    }

    // ------------------------------------------------------------------ the G wheel
    private static final Map<UUID, long[]> WHEEL_CD = new HashMap<>();
    /** The wheel's abilities (four; the Wind Grimoire's five - its sword): slot 0 is always there, the rest need their wheel node. */
    public static final String[][] WHEEL_IDS = {{"", "w1", "w2", "w3"}, {"", "w1", "w2", "w3"}, {"", "w2", "w1", "w3"}, {"", "w1", "w2", "w3"}, {"", "w1", "w2", "w3"}, {"", "w1", "w2", "w3"}, {"", "w1", "w2", "w3"}, {"", "w1", "w2", "w3"}, {"", "w1", "w2", "w3", "w4"}, {"", "w1", "w2", "w3"}, {"", "w1", "w2", "w3"}, {"", "w1", "w2", "w3"}, {"", "w1", "w2", "w3"}};
    public static final String[][] WHEEL_NAMES = {{"Stance Shift", "Hover Vector", "Reverse Charge", "Air Lance"},
            {"Detonate All", "Fuse Mode", "Primed Coin", "Defuse"}, {"Glimpse", "Borrowed Second", "Foretold Strike", "Fate Thread"},
            {"Restrain / Release", "Call to Family", "Salt Wall", "Wing Dash"}, {"Read the Signs", "Cross My Path", "Bad Penny", "Final Notice"},
            {"Sword Call", "Black Divergence", "Null Ward", "Black Leap"}, {"Dark Cloak", "Shadow Step", "Void Grip", "Night Fall"},
            {"Gust Step", "Updraft", "Crosswind", "Sylph Ward", "Zephyr Edge"}, {"Turn the Page", "Solar Step", "Morning Light", "Sun Gift"},
            {"Quickdraw", "Sheathe", "Breathe", "Pulse Sense"}, {"Change Forecast", "Tailwind Hop", "Umbrella", "Clear Skies"},
            {"Vault Step", "Chain Grapple", "Ripple Ward", "Gold Lift"}, {"Sheathe", "Blur Step", "Mark Prey", "Sidestep"}};
    public static final String[][] WHEEL_ICONS = {{"vec_stance", "vec_hover", "vec_reverse", "vec_lance"},
            {"detonate", "fuse_mode", "fuse_coin", "fuse_defuse"}, {"fore_glimpse", "fore_second", "fore_strike", "fore_thread"},
            {"bd_restrain", "bd_family", "bd_saltwall", "bd_wingdash"}, {"omen_signs", "omen_cross", "omen_penny", "omen_notice"},
            {"sword_call", "black_divergence", "null_ward", "falling_cleave"}, {"dark_cloak", "dark_step", "void_grip", "night_fall"},
            {"wind_gust_step", "wind_updraft", "wind_crosswind", "wind_shelter", "wind_zephyr_edge"}, {"sun_page", "sun_step", "sun_morning", "sun_glow"},
            {"od_quickdraw", "od_sheathe", "od_breathe", "od_sense"}, {"wx_forecast", "wx_hop", "wx_umbrella", "wx_clear"},
            {"tr_step", "tr_grapple", "tr_ward", "tr_lift"}, {"sl_sheathe", "sl_blur", "sl_mark", "sl_side"}};
    public static final String[][] WHEEL_DESC = {
            {"Switch stance: Reflect (projectiles), Return (blows), Flow (no fall damage, faster).", "Hang in the air for 3 s.", "Turn the momentum of everything rushing you.", "A spear of compressed air through everything in its line."},
            {"Set off everything armed - no mana.", "Choose how armed targets blow: on Detonate, on a 3 s timer, or when a foe comes near.", "A coin that arms the first creature it strikes.", "Disarm everything; 8 mana back for each."},
            {"For 5 s, see every nearby foe's next blow, and foresee them all.", "Step back to where you stood a second ago.", "Mark a spot: 2 s later the strike lands there.", "Tie two foes together for 10 s."},
            {"Balanced, Restrain (fills slowly), Release (fills fast).", "Your beasts come to you; allies within 16 gain speed and 4 absorption.", "A wall of salt for 4 s: arrows die in it, foes crossing are salted.", "One beat of the wing: 10 blocks, through foes."},
            {"Every enemy within 16 blocks: +15 Misfortune.", "A line of five footprints ahead of you, at once.", "A Laden Token at your feet, waiting.", "Every enemy within 16 whose bar is half full or more meets its calamity now."},
            {"Call the swords out of the grimoire: the greatsword into an empty hand, the second into the other - or swap them over.", "A straight dash of 8 blocks, straight through foes.", "3 s: every projectile that reaches you crumbles, and spells hit you half as hard.", "Leap high and land without a scratch; foes within 4 of where you land are thrown back."},
            {"Cloak your blade in darkness for 10 s: your weapon blows deal 3 more and shroud what they hit.", "Step through the dark - up to 6 blocks ahead, at once.", "Drag every foe within 8 in toward you, and shroud them.", "Night falls round you for 4 s: foes within 6 are shrouded and slowed 40%."},
            {"A gust carries you 6 blocks wherever you look - up, too.", "The wind lifts you high, and you drift down light as a leaf.", "A gust blows every foe within 8 away from you.", "4 s of wind round you: projectiles are torn apart, and strikers up close are thrown back.", "Call the Zephyr Edge into your hand (the Meridian Spike on the Stellar side) - or let it go."},
            {"Turn the book to its other pages - day or night - for 30 s, whatever the sun says.", "A dash of 6 blocks on a trail of light.", "Soft light mends you: 4 health over 4 s, and +20% speed while it lasts.", "Your sun meter is 30% higher for 20 s."},
            {"Draw the Heartline into your hand - no beat added.", "Sheathe the blade and spring 5 blocks back.", "One long breath: your heart drops 30 bpm at once.", "6 s: every foe's heartbeat shows over it, and you move 10% quicker."},
            {"Turn your sky to the next forecast: Sun, Rain, Storm, Hail, Wind, Fog.", "A long leap forward on the wind, landing soft.", "5 s: projectiles that reach you break on your cloud.", "Your sky clears to Sun; fire goes out and harmful effects lift."},
            {"Step into a ripple and out of another, up to 8 blocks where you look.", "A chain pulls you to where you look, up to 24 blocks.", "4 s: projectiles that reach you fall into a portal.", "A blade carries you up 8 blocks; you land soft."},
            {"Put the edge away: out of the fight, you move 20% faster for 5 s.", "A blur of 7 blocks wherever you look.", "6 s: every foe within 20 shows a scar, and you move 10% faster.", "Step aside - the next blow on you in 2 s misses."}};
    public static final int[][] WHEEL_COOLDOWN = {{20, 300, 240, 160}, {40, 10, 120, 200}, {400, 200, 160, 300}, {10, 600, 300, 160}, {300, 400, 300, 900}, {30, 160, 400, 240}, {600, 120, 300, 600}, {40, 300, 200, 400, 20}, {900, 120, 400, 900}, {40, 100, 400, 400}, {60, 160, 300, 600}, {60, 160, 400, 400}, {200, 60, 400, 200}};

    public static boolean wheelOpen(Player p, int slot) {
        int k = kind(p);
        if (k < 0 || slot < 0 || slot >= WHEEL_IDS[k].length) return false;
        return slot == 0 || has(p, WHEEL_IDS[k][slot]);
    }

    public static int wheelCd(Player p, int slot) {
        long[] cd = WHEEL_CD.get(p.getUUID());
        return cd == null || slot >= cd.length ? 0 : (int) Math.max(0, cd[slot] - p.level().getGameTime());
    }

    public static void useWheel(ServerPlayer p, int slot) {
        int k = kind(p);
        if (!wheelOpen(p, slot)) return;
        if (wheelCd(p, slot) > 0) { p.displayClientMessage(Component.literal(WHEEL_NAMES[k][slot] + " is ready in " + (wheelCd(p, slot) + 19) / 20 + " s").withStyle(ChatFormatting.GRAY), true); return; }
        boolean done = switch (k) {
            case VECTOR -> VectorFx.wheel(p, slot);
            case FUSE -> FuseFx.wheel(p, slot);
            case BOUND -> BoundFx.wheel(p, slot);
            case OMEN -> OmenFx.wheel(p, slot);
            case BLACK, DARK -> EdgeTrees.wheel(p, k, slot);
            case WIND, MERIDIAN -> SkyTrees.wheel(p, k, slot);
            case OVERDRIVE, WEATHER -> DriveTrees.wheel(p, k, slot);
            case TREASURE, SLASH -> BladeTrees.wheel(p, k, slot);
            default -> ForeseenFx.wheel(p, slot);
        };
        if (done) WHEEL_CD.computeIfAbsent(p.getUUID(), u -> new long[5])[slot] = p.level().getGameTime() + WHEEL_COOLDOWN[k][slot];
        sync(p, false);
    }

    // ------------------------------------------------------------------ sync
    public static void sync(ServerPlayer p, boolean open) {
        ItemStack b = book(p);
        int k = kind(b);
        StringBuilder s = new StringBuilder();
        int[] cd = new int[k >= 0 ? WHEEL_IDS[k].length : 4];
        int[] extra = new int[0];
        if (k >= 0) {
            for (Node x : TREES.get(k)) { int r = rank(b, x.id()); if (r > 0 && x.kind() != ROOT) s.append(x.id()).append(':').append(r).append(','); }
            for (int i = 0; i < cd.length; i++) cd[i] = wheelCd(p, i);
            extra = switch (k) { case VECTOR -> VectorFx.extra(p); case FUSE -> FuseFx.extra(p); case BOUND -> BoundFx.extra(p); case OMEN -> OmenFx.extra(p); case BLACK, DARK -> EdgeTrees.extra(p, k); case WIND, MERIDIAN -> SkyTrees.extra(p, k); case OVERDRIVE, WEATHER -> DriveTrees.extra(p, k); case TREASURE, SLASH -> BladeTrees.extra(p, k); default -> ForeseenFx.extra(p); };
        }
        long until = RESPEC.getOrDefault(p.getUUID(), 0L);
        AddonNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new BookTreePackets.Sync(k, xp(b), points(b), s.toString(), cd, extra,
                (int) Math.max(0, until - p.level().getGameTime()), open));
    }

    /** Client asks: 0 open the tree, 1 learn (id), 2 unlearn all, 3 use wheel slot (arg). */
    public static void act(ServerPlayer p, int action, int arg, String id) {
        if (action == 6) { SkyBlades.airSwing(p); return; }   // a full swing at the air with a sky blade
        if (action == 7) { GaleForm.dodge(p, arg); return; }  // Gale Form's dodge (a double-tapped direction)
        if (kind(p) < 0) return;
        switch (action) {
            case 0 -> { if (!StellarSide.tap(p)) sync(p, true); }   // a tap: the Wind Grimoire's flip (or its sealed pages), else the tree
            case 5 -> sync(p, true);   // the wheel's middle: always the tree
            case 1 -> learn(p, id);
            case 2 -> respec(p);
            case 3 -> useWheel(p, arg);
            case 4 -> { if (kind(p) == TREASURE) VaultRelics.takeOut(p, arg); }
            default -> {}
        }
    }

    /** Test hooks. */
    public static void testSet(ItemStack b, String id, int r) { CompoundTag t = data(b).getCompound("r"); t.putInt(id, r); data(b).put("r", t); }
    public static void testXp(ItemStack b, float xp) { data(b).putFloat("xp", xp); }
    public static void testClearCd(Player p) { WHEEL_CD.remove(p.getUUID()); RESPEC.remove(p.getUUID()); }
}
