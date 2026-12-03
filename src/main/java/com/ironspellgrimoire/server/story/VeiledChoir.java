package com.ironspellgrimoire.server.story;

import com.ironspellgrimoire.server.fx.*;

import com.ironspellgrimoire.IronSpellGrimoire;
import com.ironspellgrimoire.entity.WildFolk;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The Veiled Choir (ASHFALL Arc IV; entity/WildFolk family CHOIR): they drink light. Every blow or spell of theirs that
 * lands on a mage takes 5 mana with it - no status effect, the mana is simply gone. The rest of what they do is the
 * wild families' (WildFolkAI: the Veiler closes in, the Cantor marks and strikes, the Precentor rallies).
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class VeiledChoir {
    private VeiledChoir() {}

    public static final float DRAIN = 5f;

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getSource().getEntity() instanceof WildFolk w) || w.kind.family != WildFolk.Family.CHOIR) return;
        drain(p);
    }

    public static void drain(ServerPlayer p) {
        try {
            var md = MagicData.getPlayerMagicData(p);
            md.setMana(Math.max(0, md.getMana() - DRAIN));
        } catch (Throwable ignored) {}
        FxSend.ring(p.serverLevel(), Fx.SILVER, p.position().add(0, 1.0, 0), 0.9f, 0.1f, 0.05f, 8);
    }
}
