package com.ironspellgrimoire.client;

import com.ironspellgrimoire.registry.AddonItemRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client half of Gale Form and the sky blades: a double-tapped movement key while in Gale Form asks for a dodge
 * (BookTree action 7, arg = 0 forward / 1 back / 2 left / 3 right); a full swing at the air with a sky blade asks for
 * its wind arc (action 6).
 */
@Mod.EventBusSubscriber(modid = com.ironspellgrimoire.IronSpellGrimoire.MODID, value = Dist.CLIENT)
public final class GaleFormClient {
    private GaleFormClient() {}

    private static final int TAP = 7;   // ticks between the two taps
    private static final boolean[] DOWN = new boolean[4];
    private static final long[] LAST = {-100, -100, -100, -100};

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.screen != null) return;
        long now = mc.level.getGameTime();
        boolean gale = FxRenderer.inSpiritDive(p.getId(), now);
        KeyMapping[] keys = {mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight};
        for (int i = 0; i < 4; i++) {
            boolean d = keys[i].isDown();
            if (d && !DOWN[i] && gale) {
                if (now - LAST[i] <= TAP) { BookTreeClient.send(7, i, ""); LAST[i] = -100; }
                else LAST[i] = now;
            }
            DOWN[i] = d;
        }
    }

    @SubscribeEvent
    public static void onSwingAir(PlayerInteractEvent.LeftClickEmpty e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || e.getEntity() != p || !(p.getMainHandItem().getItem() instanceof com.ironspellgrimoire.item.SkyBladeItem)) return;
        BookTreeClient.send(6, 0, "");   // the server paces it by the sword's attack speed
    }
}
