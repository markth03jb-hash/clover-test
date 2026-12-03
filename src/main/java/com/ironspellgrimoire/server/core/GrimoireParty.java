package com.ironspellgrimoire.server.core;

import com.ironspellgrimoire.server.story.*;

import com.ironspellgrimoire.IronSpellGrimoire;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

/**
 * /grimoire party: a fighting party anyone can make, story or not. Party members can't hurt each other - not with
 * weapons, not with spells - and spells that pick or lock onto enemies pass them by. Members of the same story party
 * count as allies too. /grimoire party invite|accept|leave|list.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class GrimoireParty {
    private GrimoireParty() {}

    public static final class Data extends SavedData {
        public final Map<UUID, Integer> partyOf = new HashMap<>();
        public int next = 1;

        @Override public CompoundTag save(CompoundTag t) {
            ListTag l = new ListTag();
            for (var en : partyOf.entrySet()) { CompoundTag x = new CompoundTag(); x.putUUID("U", en.getKey()); x.putInt("P", en.getValue()); l.add(x); }
            t.put("Members", l);
            t.putInt("Next", next);
            return t;
        }

        public static Data load(CompoundTag t) {
            Data d = new Data();
            for (Tag x : t.getList("Members", Tag.TAG_COMPOUND)) d.partyOf.put(((CompoundTag) x).getUUID("U"), ((CompoundTag) x).getInt("P"));
            d.next = Math.max(1, t.getInt("Next"));
            return d;
        }
    }

    public static Data data(MinecraftServer s) { return s.overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, "isg_party"); }

    /** Pending invitations: who was asked, into whose party (runtime; they lapse after a minute). */
    public static final Map<UUID, Object[]> INVITES = new HashMap<>();

    // ================================================================== who's an ally
    /** The player behind an entity: itself, a projectile's or summon's owner. */
    public static UUID ownerOf(Entity e) {
        if (e == null) return null;
        if (e instanceof Player p) return p.getUUID();
        if (e instanceof Projectile pr && pr.getOwner() != null && pr.getOwner() != e) return ownerOf(pr.getOwner());
        if (e instanceof com.ironspellgrimoire.entity.ShadowSoldier s) return s.ownerUUID();
        if (e instanceof OwnableEntity o && o.getOwnerUUID() != null) return o.getOwnerUUID();
        return null;
    }

    /** Two players (or what they own) in the same party - a /grimoire party or a story party of two or more. */
    public static boolean allies(Entity a, Entity b) {
        if (a == null || b == null) return false;
        UUID ua = ownerOf(a), ub = ownerOf(b);
        if (ua == null || ub == null || ua.equals(ub)) return false;
        MinecraftServer s = ServerLifecycleHooks.getCurrentServer();
        if (s == null) return false;
        Integer pa = data(s).partyOf.get(ua);
        if (pa != null && pa.equals(data(s).partyOf.get(ub))) return true;
        Story.Party sp = Story.partyOf(s, ua);
        return sp != null && sp.members.size() > 1 && sp.members.contains(ub);
    }

    /** No blow between allies lands - weapons, spells, arrows, summons. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(LivingAttackEvent e) {
        if (e.getEntity().level().isClientSide || !(e.getEntity() instanceof Player)) return;
        Entity by = e.getSource().getEntity() != null ? e.getSource().getEntity() : e.getSource().getDirectEntity();
        if (allies(by, e.getEntity())) e.setCanceled(true);
    }

    // ================================================================== the command
    public static List<ServerPlayer> online(MinecraftServer s, int party) {
        List<ServerPlayer> out = new ArrayList<>();
        for (var en : data(s).partyOf.entrySet()) if (en.getValue() == party) { ServerPlayer p = s.getPlayerList().getPlayer(en.getKey()); if (p != null) out.add(p); }
        return out;
    }

    public static int size(MinecraftServer s, int party) {
        int n = 0;
        for (int v : data(s).partyOf.values()) if (v == party) n++;
        return n;
    }

    public static void tell(ServerPlayer p, String msg) { p.sendSystemMessage(Component.literal(msg).withStyle(ChatFormatting.GOLD)); }

    public static int invite(ServerPlayer p, ServerPlayer who) {
        if (who == p) { tell(p, "You can't invite yourself."); return 0; }
        Data d = data(p.server);
        Integer mine = d.partyOf.get(p.getUUID());
        if (mine != null && mine.equals(d.partyOf.get(who.getUUID()))) { tell(p, who.getGameProfile().getName() + " is already in your party."); return 0; }
        INVITES.put(who.getUUID(), new Object[]{p.getUUID(), p.serverLevel().getGameTime() + 1200});
        tell(p, "Invited " + who.getGameProfile().getName() + " to your party.");
        who.sendSystemMessage(Component.literal(p.getGameProfile().getName() + " invites you to their party. ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal("[Accept]").withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN).withBold(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/grimoire party accept")))));
        return 1;
    }

    public static int accept(ServerPlayer p) {
        Object[] inv = INVITES.remove(p.getUUID());
        if (inv == null || (long) inv[1] < p.serverLevel().getGameTime()) { tell(p, "You have no party invitation (they last a minute)."); return 0; }
        Data d = data(p.server);
        UUID from = (UUID) inv[0];
        Integer party = d.partyOf.get(from);
        if (party == null) { party = d.next++; d.partyOf.put(from, party); }
        quit(p, false);
        d.partyOf.put(p.getUUID(), party);
        d.setDirty();
        for (ServerPlayer o : online(p.server, party)) if (o != p) tell(o, p.getGameProfile().getName() + " joined the party.");
        tell(p, "You joined the party. Party members can't hurt each other, and your spells pass them by.");
        return 1;
    }

    public static boolean quit(ServerPlayer p, boolean say) {
        Data d = data(p.server);
        Integer party = d.partyOf.remove(p.getUUID());
        if (party == null) { if (say) tell(p, "You're not in a party."); return false; }
        if (size(p.server, party) == 1) d.partyOf.values().removeIf(v -> v.equals(party));   // the last one left on their own: no party
        d.setDirty();
        if (say) {
            for (ServerPlayer o : online(p.server, party)) tell(o, p.getGameProfile().getName() + " left the party.");
            tell(p, "You left the party.");
        }
        return true;
    }

    public static int list(ServerPlayer p) {
        Data d = data(p.server);
        Integer party = d.partyOf.get(p.getUUID());
        if (party == null) { tell(p, "You're not in a party. /grimoire party invite <player> to start one."); return 0; }
        StringBuilder b = new StringBuilder("Your party: ");
        boolean first = true;
        for (var en : d.partyOf.entrySet()) {
            if (!en.getValue().equals(party)) continue;
            ServerPlayer o = p.server.getPlayerList().getPlayer(en.getKey());
            var prof = p.server.getProfileCache() == null ? null : p.server.getProfileCache().get(en.getKey()).orElse(null);
            b.append(first ? "" : ", ").append(o != null ? o.getGameProfile().getName() : prof != null ? prof.getName() + " (away)" : "someone away");
            first = false;
        }
        tell(p, b.toString());
        return 1;
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("grimoire")
                .then(Commands.literal("party")
                        .executes(c -> list(c.getSource().getPlayerOrException()))
                        .then(Commands.literal("list").executes(c -> list(c.getSource().getPlayerOrException())))
                        .then(Commands.literal("invite").then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> invite(c.getSource().getPlayerOrException(), EntityArgument.getPlayer(c, "player")))))
                        .then(Commands.literal("accept").executes(c -> accept(c.getSource().getPlayerOrException())))
                        .then(Commands.literal("leave").executes(c -> quit(c.getSource().getPlayerOrException(), true) ? 1 : 0))));
    }

    /** Test hook: put two players in one party. */
    public static void testJoin(ServerPlayer a, ServerPlayer b) {
        Data d = data(a.server);
        int party = d.next++;
        d.partyOf.put(a.getUUID(), party);
        d.partyOf.put(b.getUUID(), party);
    }

    public static void testClear(ServerPlayer a) { data(a.server).partyOf.remove(a.getUUID()); }
}
