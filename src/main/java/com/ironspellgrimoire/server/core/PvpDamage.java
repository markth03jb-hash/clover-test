package com.ironspellgrimoire.server.core;


import com.ironspellgrimoire.AddonConfig;
import com.ironspellgrimoire.IronSpellGrimoire;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * PvP damage (1.135.0): magic one player does to another - grimoire spells, Iron's Spellbooks spells, and the
 * projectiles and summons of either - is scaled by the server config's pvp_damage_multiplier (0.35 by default), so a
 * spell no longer one-shots a player. Plain melee (a fist or a sword with no spell) is left alone, and so is anything
 * done to a mob. Set in game with /grimoire pvp damage <0.05-1.0>.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class PvpDamage {
    private PvpDamage() {}

    /** A real melee swing this tick: attacker -> {game time, target id} (from AttackEntityEvent, which only a swing fires). */
    private static final Map<UUID, long[]> SWING = new HashMap<>();

    @SubscribeEvent
    public static void onSwing(AttackEntityEvent e) {
        if (e.getEntity().level().isClientSide) return;
        SWING.put(e.getEntity().getUUID(), new long[]{e.getEntity().level().getGameTime(), e.getTarget().getId()});
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent e) {
        if (e.getEntity().level().isClientSide || !(e.getEntity() instanceof Player victim)) return;
        if (scaled(victim, e.getSource())) e.setAmount(e.getAmount() * AddonConfig.pvpDamage());
    }

    /** Whether a blow on {@code victim} is a player's magic on another player (and so is scaled). */
    public static boolean scaled(Player victim, DamageSource src) {
        Entity by = src.getEntity(), direct = src.getDirectEntity();
        UUID owner = GrimoireParty.ownerOf(by != null ? by : direct);
        if (owner == null || owner.equals(victim.getUUID())) return false;
        if (src.is(DamageTypes.PLAYER_ATTACK) && direct instanceof Player p && melee(p)) return false;   // a plain swing
        String ns = src.typeHolder().unwrapKey().map(k -> k.location().getNamespace()).orElse("");
        if (ns.equals(IronSpellGrimoire.MODID) || ns.equals("irons_spellbooks")) return true;   // a spell's own damage type
        if (src.is(DamageTypes.MAGIC) || src.is(DamageTypes.INDIRECT_MAGIC)) return true;
        if (ours(direct) || ours(by)) return true;   // a projectile, summon or shadow of this mod or Iron's
        return src.is(DamageTypes.PLAYER_ATTACK) && direct instanceof Player;   // the mod's own spells that strike as the caster
    }

    private static boolean melee(Player p) {
        long[] s = SWING.get(p.getUUID());
        return s != null && s[0] == p.level().getGameTime();
    }

    private static boolean ours(Entity e) {
        if (e == null || e instanceof Player) return false;
        String n = e.getClass().getName();
        return n.startsWith("com.ironspellgrimoire.") || n.startsWith("io.redspace.ironsspellbooks.");
    }

    /** For the game test: as if {@code p} had just swung. */
    public static void testSwing(Player p, boolean on) {
        if (on) SWING.put(p.getUUID(), new long[]{p.level().getGameTime(), 0});
        else SWING.remove(p.getUUID());
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("grimoire")
                .then(Commands.literal("pvp").requires(src -> src.hasPermission(2))
                        .then(Commands.literal("damage")
                                .then(Commands.argument("multiplier", DoubleArgumentType.doubleArg(0.05, 1.0)).executes(c -> {
                                    double v = DoubleArgumentType.getDouble(c, "multiplier");
                                    AddonConfig.PVP_DAMAGE.set(v);
                                    AddonConfig.PVP_DAMAGE.save();
                                    c.getSource().sendSuccess(() -> Component.literal("PvP spell damage is now x" + String.format("%.2f", v) + " (melee and mobs unchanged).").withStyle(ChatFormatting.GOLD), true);
                                    return 1;
                                }))
                                .executes(c -> {
                                    c.getSource().sendSuccess(() -> Component.literal("PvP spell damage: x" + String.format("%.2f", AddonConfig.pvpDamage()) + " (melee and mobs unchanged).").withStyle(ChatFormatting.GOLD), false);
                                    return 1;
                                }))));
    }
}
