package com.ironspellgrimoire.client;

import com.mojang.blaze3d.systems.RenderSystem;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;

/**
 * The grimoire's own mana bar, in place of Iron's while one of this addon's grimoires is equipped: a frame in the
 * grimoire's trim colour, the mana inside in the grimoire's colour with a sheen running
 * through it, and the numbers beside it. The bar eases toward the real value instead of jumping.
 * Asta's grimoire has no mana (anti magic): its bar is pitch black with a flickering blood-red edge.
 */
@Mod.EventBusSubscriber(modid = "iron_spell_grimoire", value = Dist.CLIENT)
public final class ManaBarHud {
    private ManaBarHud() {}

    /** {frame/trim, mana fill, fill highlight, dark inside, text} per grimoire (GrimoireMastery.BOOKS order). */
    private static final int[][] COL = {
            {0x8A7A6E, 0x120608, 0xFF2014, 0x050304, 0xFF6A5A},   // Asta (anti magic)
            {0xB4A9C8, 0x6A2BC8, 0xC89BFF, 0x0B0712, 0xD6B8FF},   // Yami
            {0xE7D9A0, 0x1FA86A, 0x9CFFD0, 0x07140F, 0xC8FFE0},   // Yuno
            {0xDCE6F2, 0x8794AA, 0xFFFFFF, 0x0C1018, 0xEEF4FF},   // Nozel
            {0xD9A94C, 0xE0601A, 0xFFD27A, 0x140805, 0xFFC27A},   // Magna
            {0xEDE7C8, 0x2F7FE0, 0xBFE8FF, 0x060C18, 0xBFE4FF},   // Luck
            {0xE8B652, 0xC4201A, 0xFF9A70, 0x160505, 0xFFB08A},   // Mereoleona
            {0xEDE3CC, 0xBBA98C, 0xFFF8E6, 0x100808, 0xF5EBD5},   // Zenon
            {0xD9A94C, 0x5E7896, 0xD8E6F6, 0x101216, 0xE6EEF8},   // Klaus
            {0xF2DDE8, 0xE0559A, 0xFFC4E2, 0x1C0814, 0xFFD0E8},   // Vanessa
            {0xE7C766, 0x6A48D8, 0xC8B4FF, 0x090620, 0xE6DAFF},   // Finral
            {0xDCEEFF, 0x1E78D8, 0x9CE0FF, 0x061224, 0xB8E4FF},   // Noelle
            {0xE8E8F2, 0x8A86B8, 0xFFD0EA, 0x0E0C18, 0xEEE6FF},   // Gauche
            {0xE0B0F0, 0x9A22B0, 0xFF7AF0, 0x14061A, 0xF2C0FF},   // Langris
            {0xF0CE7A, 0xE0501A, 0xFFB070, 0x140503, 0xFFB890},   // Fuegoleon
            {0xFFD36B, 0xE69010, 0xFFE08A, 0x180C03, 0xFFE0A0},   // Leopold
            {0xE8F0E8, 0x1EB040, 0x80FF90, 0x060E08, 0xC0FFCC},   // Jack (green)
            {0xD8B878, 0x8A6034, 0xD8B070, 0x140E07, 0xEBD0A0},   // Sol
            {0xC8F2FF, 0x22B8E8, 0x8CE6FF, 0x04101C, 0xE0FAFF},   // Julius
            {0xFFF6D8, 0xE8C040, 0xFFFFFF, 0x141006, 0xFFF4C0},   // Patolli: light
            {0xD8D0D8, 0xA8101E, 0xFF6A74, 0x12040A, 0xFFB0B8},   // Blood: oxblood well, silver casing, blood-red mana
            {0xD8CCFF, 0x6A3CE0, 0xB89CFF, 0x0A0614, 0xDCCBFF},   // Gravity: violet mana sinking in a black well
            {0xD6FFF4, 0x22C8A0, 0x9CFFE4, 0x041412, 0xD6FFF4},   // Sound: sea-green
            {0xEDE3CC, 0x2A2A50, 0x6A70FF, 0x06060C, 0xF0E8D8},   // Ink: ink with an indigo sheen in a paper casing
            {0xFF9CE6, 0xD01CA0, 0x3CF0FF, 0x08040C, 0xFFD0F4},   // Error: magenta, glinting cyan
            {0xFFE7A0, 0xE0A020, 0xFFF4C0, 0x140E04, 0xFFF0C0},   // Treasure: gold
            {0xC8D0DC, 0x7A8696, 0xE8C66A, 0x0C0E12, 0xE6ECF4},   // Chain: steel links
            {0xB8B0A8, 0x9A1020, 0xFF5060, 0x0E0606, 0xF0D0C8},   // Hunter: blood in a tarnished silver vial
            {0xFFFFFF, 0x202020, 0xFFFFFF, 0x000000, 0xFFFFFF},   // Void: white in black
            {0xF2CF5A, 0x1A8A44, 0xFFE890, 0x05160C, 0xFFF0B8},   // Gambler: felt green, gold casing
            {0xE8C66A, 0x7A3CC8, 0xD8B8FF, 0x10071C, 0xF4E4FF},   // Tarot: violet, gold
            {0x5C7A94, 0x0E5A6A, 0x34F0D2, 0x02040A, 0xA8FFF0},   // Abyss: teal glow in the black
            {0xFFC21A, 0xD05A10, 0xFFA040, 0x0E1012, 0xFFE8A8},   // Mech: hazard yellow, hot orange core
            {0xF2F8FF, 0x3A8AD0, 0xFFD34A, 0x0A1A2A, 0xEAF6FF},   // Weather: sky blue with a sun glint
            {0xFFB0B8, 0xD0102A, 0xFFFFFF, 0x0C0206, 0xFFE0E4},   // Overdrive: heart-red, a white glint
            {0xFF9AA2, 0x7A5CE0, 0x3CE0D0, 0x140E28, 0xFFF0F4},   // Dream: lavender mana, coral trim, a teal glint
            {0x8CC8FF, 0x1E50C8, 0xD8ECFF, 0x05060C, 0xD8ECFF},   // Shadow: blue fire on black
            {0xE8B8B0, 0xC0183A, 0xFF5070, 0x140608, 0xFFC8C8},   // Parasite: blood-red biomass, bone trim
            {0xE6DCC8, 0xC83A14, 0xFF8A50, 0x100A08, 0xFFD8C0},   // Hunger Blade: hungry ember-red
            {0xF0F6FF, 0x1A70C8, 0x6AE0FF, 0x05142A, 0xE0F4FF},   // Architect: blueprint blue
            {0xFFF2C8, 0xE89010, 0xFFE070, 0x1C0E03, 0xFFF0C0},   // Meridian: sun gold
            {0x6A7ADC, 0xB00818, 0xFF4050, 0x05050A, 0xFFB8C0},   // Bound Demon: crimson on black
            {0xFFFFFF, 0x8898C0, 0xFFFFFF, 0x050507, 0xFFFFFF},   // Vector: white on black
            {0xD9A94C, 0xD86010, 0xFFB050, 0x0E0906, 0xFFD8A0},   // Quiet Fuse: fuse orange, brass
            {0xEEF4FF, 0x6A98E0, 0xD8ECFF, 0x0C121E, 0xEAF2FF},   // Foreseen: pale glass blue
            {0xDCDCE4, 0x3A5CC8, 0x9CB8FF, 0x08090E, 0xD8E4FF},   // Ill Omen: calamity blue on ink
            {0xF0D27A, 0x9A80D0, 0xF0E8FF, 0x100C14, 0xFFF0D0},   // Masked Twins: lilac and gold
            {0xF2F8FF, 0x7FC4F4, 0xFFFFFF, 0x0A1424, 0xDDF2FF},   // the Scarlet Moon's ice: frosted silver, ice-blue mana
    };

    private static float shown = -1F;
    private static Method getMana;

    /**
     * With a grimoire equipped, ours is drawn in place of Iron's own mana bar - at exactly its spot (its anchor and
     * offsets, worked out by Iron's own code) and its size (98 x 21), so it never lands on the hearts, hunger or XP.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onOverlay(RenderGuiOverlayEvent.Pre e) {
        var id = e.getOverlay().id();
        if (!"irons_spellbooks".equals(id.getNamespace()) || !id.getPath().contains("mana")) return;
        int book = GrimoireWheel.themeIndex();
        if (book < 0) { shown = -1F; return; }
        e.setCanceled(true);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        int[] at = ironsSpot(mc, e.getGuiGraphics().guiWidth(), e.getGuiGraphics().guiHeight());
        try { draw(e.getGuiGraphics(), mc, book == GrimoireWheel.ICE ? COL.length - 1 : Mth.clamp(book, 0, COL.length - 2), e.getPartialTick(), at[0], at[1]); } catch (Throwable ignored) { }
    }

    private static Method barX, barY;

    /** Where Iron's Spellbooks would put its mana bar (top-left of its 98 x 21 image). */
    private static int[] ironsSpot(Minecraft mc, int W, int H) {
        try {
            Class<?> c = io.redspace.ironsspellbooks.gui.overlays.ManaBarOverlay.class;
            Class<?> anchorC = Class.forName("io.redspace.ironsspellbooks.gui.overlays.ManaBarOverlay$Anchor");
            if (barX == null) {
                barX = c.getDeclaredMethod("getBarX", anchorC, int.class); barX.setAccessible(true);
                barY = c.getDeclaredMethod("getBarY", anchorC, int.class, net.minecraftforge.client.gui.overlay.ForgeGui.class); barY.setAccessible(true);
            }
            Object anchor = io.redspace.ironsspellbooks.config.ClientConfigs.MANA_BAR_ANCHOR.get();
            int x = (Integer) barX.invoke(null, anchor, W) + io.redspace.ironsspellbooks.config.ClientConfigs.MANA_BAR_X_OFFSET.get();
            int y = (Integer) barY.invoke(null, anchor, H, (net.minecraftforge.client.gui.overlay.ForgeGui) mc.gui) - io.redspace.ironsspellbooks.config.ClientConfigs.MANA_BAR_Y_OFFSET.get();
            return new int[]{x, y};
        } catch (Throwable t) {
            return new int[]{W / 2 + 50, H - 59};   // Iron's default: beside the hunger bar, a row above it
        }
    }

    static float mana(Minecraft mc) {
        try {
            if (getMana == null) getMana = ClientMagicData.class.getMethod("getPlayerMana");
            return ((Number) getMana.invoke(null)).floatValue();
        } catch (Throwable t) {
            return 0F;
        }
    }

    /** Our bar inside Iron's 98 x 21 box at (ix, iy): the pill along the top, the numbers under it where Iron puts its own. */
    /** The bar, then its numbers: the bar's thirty-odd fills go to the GPU in one batch (drawManaged), not one draw call each. */
    private static void draw(GuiGraphics g, Minecraft mc, int book, float pt, int ix, int iy) {
        g.drawManaged(() -> bar(g, mc, book, pt, ix, iy));
        int[] c = COL[book];
        float max = (float) Math.max(1.0, mc.player.getAttributeValue(AttributeRegistry.MAX_MANA.get()));
        float mana = Mth.clamp(mana(mc), 0F, max);
        // the numbers (or ANTI MAGIC) centred under the bar, where Iron puts its own
        Font f = mc.font;
        String s = book == 0 ? "ANTI MAGIC" : (int) mana + " / " + (int) max;
        boolean text = true;
        try { text = io.redspace.ironsspellbooks.config.ClientConfigs.MANA_BAR_TEXT_VISIBLE.get(); } catch (Throwable ignored) { }
        if (text) g.drawString(f, Component.literal(s), ix + 49 - f.width(s) / 2, iy + 11, 0xFF000000 | c[4], true);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    private static void bar(GuiGraphics g, Minecraft mc, int book, float pt, int ix, int iy) {
        int[] c = COL[book];
        boolean anti = book == 0;
        float max = (float) Math.max(1.0, mc.player.getAttributeValue(AttributeRegistry.MAX_MANA.get()));
        float mana = Mth.clamp(mana(mc), 0F, max);
        float frac = mana / max;
        shown = shown < 0 ? frac : shown + (frac - shown) * 0.2F;   // eases toward the real value
        double time = mc.level.getGameTime() + pt;

        int bw = 90, bh = 7;
        int x = ix + 4, y = iy + 3;
        int steel = c[0], dk = darker(c[0], 0.40F), lt = mix(c[0], 0xFFFFFF, 0.45F);
        // steel casing with rounded ends (corner pixels cut), a bright top edge and a dark inside - Iron's bar shape
        g.fill(x - 3, y - 2, x + bw + 3, y + bh + 2, 0xFF000000);
        g.fill(x - 2, y - 3, x + bw + 2, y + bh + 3, 0xFF000000);
        g.fill(x - 2, y - 2, x + bw + 2, y + bh + 2, 0xFF000000 | dk);
        g.fill(x - 1, y - 2, x + bw + 1, y - 1, 0xFF000000 | lt);                       // bright upper edge
        g.fill(x - 2, y - 1, x - 1, y + bh + 1, 0xFF000000 | steel);                    // left rim
        g.fill(x + bw + 1, y - 1, x + bw + 2, y + bh + 1, 0xFF000000 | steel);         // right rim
        g.fill(x - 1, y + bh + 1, x + bw + 1, y + bh + 2, 0xFF000000 | steel);          // lower rim
        g.fill(x - 1, y - 1, x + bw + 1, y + bh + 1, 0xFF000000 | steel);
        g.fill(x, y, x + bw, y + bh, 0xFF000000 | c[3]);                                // dark well
        // ten segments, like Iron's mana: gaps between them, each filled in the grimoire's colour
        int segs = 10, sw = bw / segs;
        float fillW = bw * Mth.clamp(shown, 0F, 1F);
        if (anti) {
            // anti magic: nothing to fill - the segments stay black and a blood-red edge flickers along the well
            for (int i = 0; i < segs; i++) g.fill(x + i * sw + 1, y + 1, x + (i + 1) * sw, y + bh - 1, 0xFF000000 | mix(c[3], 0x000000, 0.4F));
            for (int i = 0; i < bw; i += 3) {
                float f = (float) (0.5 + 0.5 * Math.sin(time * 0.35 + i * 0.7) * Math.sin(time * 0.13 + i * 0.31));
                int al = (int) (90 + 140 * f);
                g.fill(x + i, y + bh - 1, Math.min(x + bw, x + i + 3), y + bh, (al << 24) | c[2]);
                if (f > 0.75F) g.fill(x + i, y, Math.min(x + bw, x + i + 2), y + 1, ((int) (al * 0.6F) << 24) | c[2]);
            }
        } else {
            for (int i = 0; i < segs; i++) {
                int sx0 = x + i * sw, sx1 = sx0 + sw - 1;
                int full = (int) Math.min(sx1 - sx0, Math.max(0F, x + fillW - sx0));
                g.fill(sx0, y + 1, sx1, y + bh - 1, 0xFF000000 | mix(c[3], c[1], 0.12F));       // empty segment
                if (full > 0) {
                    g.fill(sx0, y + 1, sx0 + full, y + bh - 1, 0xFF000000 | c[1]);
                    g.fill(sx0, y + 1, sx0 + full, y + 2, 0xFF000000 | mix(c[1], c[2], 0.65F));   // lit top of the segment
                    g.fill(sx0, y + bh - 2, sx0 + full, y + bh - 1, 0xFF000000 | darker(c[1], 0.65F));
                }
            }
            // a sheen sliding through the mana
            int fw = Math.round(fillW);
            int sx = (int) ((time * 1.6) % (bw + 30)) - 15;
            for (int k = 0; k < 8; k++) {
                int px = x + sx + k;
                if (px < x || px >= x + fw || (px - x) % sw == sw - 1) continue;
                int al = (int) (110 * (1F - Math.abs(k - 4) / 4F));
                g.fill(px, y + 1, px + 1, y + bh - 1, (al << 24) | c[2]);
            }
        }
    }

    private static int darker(int rgb, float k) {
        return ((int) ((rgb >> 16 & 255) * k) << 16) | ((int) ((rgb >> 8 & 255) * k) << 8) | (int) ((rgb & 255) * k);
    }

    private static int mix(int a, int b, float t) {
        int r = (int) Mth.lerp(t, a >> 16 & 255, b >> 16 & 255), gg = (int) Mth.lerp(t, a >> 8 & 255, b >> 8 & 255), bl = (int) Mth.lerp(t, a & 255, b & 255);
        return r << 16 | gg << 8 | bl;
    }
}
