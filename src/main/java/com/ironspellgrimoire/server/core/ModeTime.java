package com.ironspellgrimoire.server.core;


import com.ironspellgrimoire.IronSpellGrimoire;
import io.redspace.ironsspellbooks.api.events.SpellCooldownAddedEvent;
import java.util.Set;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The modes and Mana Zones last twice as long as they first did (1.134.0, the owner's pick), and to pay for it their
 * cooldowns are 1.5x as long. The cooldown is stretched where Iron's adds it, so it also holds on worlds whose spell
 * config file was written before.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class ModeTime {
    private ModeTime() {}

    /** How much longer a mode lasts. */
    public static final int LONGER = 2;
    /** A Mana Zone: 20 s before, 40 s now. */
    public static final int ZONE = 400 * LONGER;
    /** How much longer the cooldown. */
    public static final float COOLDOWN = 1.5f;

    public static final Set<String> MODES = Set.of("devil_union", "spirit_dive", "thunder_god_mode", "hellfire_incarnate", "beelzebub_union",
            "eclipse_union", "mana_zone", "lion_mana_zone", "mana_zone_dimension_slash");

    @SubscribeEvent
    public static void onCooldown(SpellCooldownAddedEvent.Pre e) {
        if (e.getSpell() == null) return;
        var key = e.getSpell().getSpellResource();
        if (key == null || !IronSpellGrimoire.MODID.equals(key.getNamespace()) || !MODES.contains(key.getPath())) return;
        e.setEffectiveCooldown(Math.round(e.getEffectiveCooldown() * COOLDOWN));
    }
}
