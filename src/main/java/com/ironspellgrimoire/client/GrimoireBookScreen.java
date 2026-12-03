package com.ironspellgrimoire.client;

import com.ironspellgrimoire.AddonClientConfig;
import com.ironspellgrimoire.server.progression.GrimoireMastery;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The grimoire, opened (sneak + use while holding it): the same parchment pages as the floating 3D book, inside a
 * cover in the grimoire's colours. One spread per spell, in the book's order:
 *   left page   the spell's name and icon, and what it does
 *   right page  its numbers - base damage and the spell's own values, mana cost, cooldown, cast type - the mastery
 *               level it unlocks at, and the combos it belongs to
 * A spell the grimoire has not given you yet is a blank spread. Turn pages with the arrows, arrow keys / A-D or the
 * mouse wheel. The effect quality switch is above the book.
 */
public class GrimoireBookScreen extends Screen {
    private static final int BW = 300, BH = 190;
    private static final ResourceLocation PAGE_L = ResourceLocation.fromNamespaceAndPath("iron_spell_grimoire", "textures/gui/grimoire_page_left.png");
    private static final ResourceLocation PAGE_R = ResourceLocation.fromNamespaceAndPath("iron_spell_grimoire", "textures/gui/grimoire_page_right.png");
    private static final int INK = 0xFF2A1C10, INK_SOFT = 0xFF5A4630, RED_INK = 0xFF7A1A12;

    private final ItemStack stack;
    private final int book;
    private final List<String> ids = new ArrayList<>();
    private final List<Integer> unlockAt = new ArrayList<>();
    private int page = 0;
    private double flipAt = -100;
    private int flipDir = 1;
    private int ticks = 0;
    private boolean hidden = false;
    /** The Memories tab (the Lost Memory Pages, server/MemoryPages): which spread of it is open. */
    private boolean memories = false;
    /** The Blood Grimoire: read its pages as the Scarlet Moon's ice moves without being in the mode. */
    private boolean iceView = false;
    /** The Path tab (what's left on the way to Ascension) and the Upgrades tab (everything bound into this grimoire). */
    private boolean pathMode = false, upgMode = false;
    private int mpage = 0;
    private static final int MSPREADS = com.ironspellgrimoire.server.story.MemoryStory.CH * 3;

    /** Text on a page: readable, or scribbled out when the spell isn't unlocked yet. */
    private Component ink(Component c) {
        return hidden ? c.copy().withStyle(ChatFormatting.OBFUSCATED) : c;
    }

    public GrimoireBookScreen(ItemStack stack) {
        super(stack.getHoverName());
        this.stack = stack.copy();
        GrimoireMastery.Book b = GrimoireMastery.bookOf(stack);
        this.book = b == null ? 0 : Math.max(0, GrimoireMastery.BOOKS.indexOf(b));
        if (b != null) for (Map.Entry<String, Integer> e : b.unlocks().entrySet()) { ids.add(e.getKey()); unlockAt.add(e.getValue()); }
        if (com.ironspellgrimoire.server.progression.Awakening.awakened(stack)) { ids.add(com.ironspellgrimoire.server.progression.Awakening.spellFor(stack)); unlockAt.add(6); }   // the page it wrote when it awakened
    }

    /** The Blood Grimoire's ice view (the automatic screenshot run). */
    public void iceView(boolean on) { iceView = on; }

    /** Turns straight to a part of the book (the automatic screenshot run, UiShots): spells:N, path, upgrades, memories:N. */
    public void showPart(String part) {
        memories = pathMode = upgMode = false; flipAt = -100;
        if (part.startsWith("spells:")) page = Math.min(pages() - 1, Integer.parseInt(part.substring(7)));
        else if (part.equals("path")) pathMode = true;
        else if (part.equals("upgrades")) upgMode = true;
        else if (part.startsWith("memories:")) { memories = true; mpage = Math.min(MSPREADS - 1, Integer.parseInt(part.substring(9))); }
    }

    public static void open(ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        if (GrimoireMastery.bookOf(stack) == null) return;
        mc.setScreen(new GrimoireBookScreen(stack));
        if (mc.player != null) mc.player.playSound(SoundEvents.BOOK_PAGE_TURN, 1.0F, 0.8F);
    }

    @Override public boolean isPauseScreen() { return false; }

    private boolean unlocked(int i) {
        if (!MasteryClient.enabled()) return true;
        return GrimoireMastery.level(stack) >= unlockAt.get(i);
    }

    private AbstractSpell spell(int i) {
        try { return SpellRegistry.getSpell(ResourceLocation.fromNamespaceAndPath("iron_spell_grimoire", ids.get(i))); } catch (Throwable t) { return null; }
    }

    /** One page per spell. */
    private int pages() { return Math.max(1, ids.size()); }

    private void turn(int dir) {
        if (memories) {
            int np = Mth.clamp(mpage + dir, 0, MSPREADS - 1);
            if (np == mpage) return;
            mpage = np; flipAt = ticks; flipDir = dir;
            Minecraft.getInstance().player.playSound(SoundEvents.BOOK_PAGE_TURN, 1.0F, 0.9F + 0.2F * (float) Math.random());
            return;
        }
        if (ids.isEmpty()) return;
        int np = Mth.clamp(page + dir, 0, pages() - 1);
        if (np == page) return;
        page = np; flipAt = ticks; flipDir = dir;
        Minecraft.getInstance().player.playSound(SoundEvents.BOOK_PAGE_TURN, 1.0F, 0.9F + 0.2F * (float) Math.random());
    }

    @Override public void tick() { ticks++; }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_D) { turn(1); return true; }
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_A) { turn(-1); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) { turn(delta < 0 ? 1 : -1); return true; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int x0 = (width - BW) / 2, y0 = (height - BH) / 2;
        if (book == GrimoireWheel.BLOOD && inside(mx, my, x0 + BW + 7, y0 + 90, 54, 16)) {   // the Blood Grimoire's fourth ribbon: Ice / Blood
            iceView = !iceView; flipAt = ticks; flipDir = iceView ? 1 : -1;
            Minecraft.getInstance().player.playSound(iceView ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.BOOK_PAGE_TURN, 1.0F, iceView ? 1.4F : 0.8F);
            return true;
        }
        if (pathClick(mx, my, x0, y0)) return true;
        if (inside(mx, my, x0 - 2, y0 + BH - 20, 22, 16)) { turn(-1); return true; }
        if (inside(mx, my, x0 + BW - 20, y0 + BH - 20, 22, 16)) { turn(1); return true; }
        if (inside(mx, my, x0 + BW + 7, y0 + 24, 54, 16)) {   // the first ribbon: the Memories (or back to the spells)
            memories = !memories; pathMode = false; upgMode = false; flipAt = ticks; flipDir = memories ? 1 : -1;
            Minecraft.getInstance().player.playSound(SoundEvents.BOOK_PAGE_TURN, 1.0F, 0.7F);
            return true;
        }
        if (inside(mx, my, x0 + BW + 7, y0 + 46, 54, 16)) {   // the second ribbon: the Path
            pathMode = !pathMode; upgMode = false; memories = false; flipAt = ticks; flipDir = pathMode ? 1 : -1;
            Minecraft.getInstance().player.playSound(SoundEvents.BOOK_PAGE_TURN, 1.0F, 0.65F);
            return true;
        }
        if (inside(mx, my, x0 + BW + 7, y0 + 68, 54, 16)) {   // the third ribbon: the Upgrades
            upgMode = !upgMode; pathMode = false; memories = false; flipAt = ticks; flipDir = upgMode ? 1 : -1;
            Minecraft.getInstance().player.playSound(SoundEvents.BOOK_PAGE_TURN, 1.0F, 0.75F);
            return true;
        }
        if (inside(mx, my, x0 + BW - 92, y0 - 16, 92, 12)) {
            AddonClientConfig.Quality[] q = AddonClientConfig.Quality.values();
            AddonClientConfig.setQuality(q[(AddonClientConfig.quality().ordinal() + 1) % q.length]);
            Minecraft.getInstance().player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.6F, 1.0F);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        Font f = font;
        int[] c = GrimoireWheel.themeColors(iceView ? GrimoireWheel.ICE : GrimoireWheel.themeFor(book));   // pageIn, pageOut, trim, accent, panel, title
        int x0 = (width - BW) / 2, y0 = (height - BH) / 2, mid = x0 + BW / 2;
        float flip = (float) Mth.clamp(1.0 - (ticks + pt - flipAt) / 5.0, 0.0, 1.0);

        // the cover, in the grimoire's colours, with its trim
        g.fill(x0 - 9, y0 - 8, x0 + BW + 9, y0 + BH + 8, 0xFF000000 | dark(c[2], 0.35F));
        g.fill(x0 - 7, y0 - 6, x0 + BW + 7, y0 + BH + 6, 0xFF000000 | c[4]);
        frame(g, x0 - 5, y0 - 4, BW + 10, BH + 8, 0xFF000000 | c[2]);
        // the parchment pages of the 3D book
        g.blit(PAGE_L, x0, y0, BW / 2, BH, 0, 0, 256, 320, 256, 320);
        g.blit(PAGE_R, mid, y0, BW / 2, BH, 0, 0, 256, 320, 256, 320);

        String q = "Effects: " + AddonClientConfig.quality().name();
        boolean hq = inside(mx, my, x0 + BW - 92, y0 - 16, 92, 12);
        g.drawString(f, q, x0 + BW - f.width(q), y0 - 15, hq ? 0xFFFFFFFF : 0xFF000000 | c[5], true);
        g.drawString(f, getTitle(), x0, y0 - 15, 0xFF000000 | c[5], true);
        // your merit stars (bounties and rifts), under the book
        String ms = "\u2605 " + BountyHud.stars() + " merit stars";
        g.drawString(f, ms, x0 + (BW - f.width(ms)) / 2, y0 + BH + 6, 0xFFFFD27A, true);

        // the ribbons on the book's edge: Memories, the Path, the Upgrades (and the Blood Grimoire's Ice)
        ribbon(g, f, x0, y0 + 24, memories ? "Spells" : "Memories", memories, mx, my, c);
        ribbon(g, f, x0, y0 + 46, pathMode ? "Spells" : "Path", pathMode, mx, my, c);
        ribbon(g, f, x0, y0 + 68, upgMode ? "Spells" : "Upgrades", upgMode, mx, my, c);
        if (book == GrimoireWheel.BLOOD) ribbon(g, f, x0, y0 + 90, iceView ? "Blood" : "\u2744 Ice", iceView, mx, my, c);
        if (pathMode) { drawPath(g, f, x0, y0, mid); return; }
        if (upgMode) { drawUpgrades(g, f, x0, y0, mid); return; }
        if (memories) {
            drawMemories(g, f, x0, y0, mid, mx, my);
            if (flip > 0F) {
                float k = 1F - flip;
                int half = BW / 2, w = (int) (half * Math.abs(Mth.cos(k * Mth.PI)));
                boolean firstHalf = k < 0.5F;
                int px = flipDir > 0 ? (firstHalf ? mid : mid - w) : (firstHalf ? mid - w : mid);
                if (w > 0) g.blit((flipDir > 0) == firstHalf ? PAGE_R : PAGE_L, px, y0, w, BH, 0, 0, 256, 320, 256, 320);
            }
            return;
        }
        if (ids.isEmpty()) return;
        String num = (page + 1) + " / " + pages();
        g.drawString(f, num, mid - f.width(num) / 2, y0 + BH - 13, INK_SOFT, false);
        if (page > 0) g.drawString(f, "<", x0 + 6, y0 + BH - 15, inside(mx, my, x0 - 2, y0 + BH - 20, 22, 16) ? RED_INK : INK, false);
        if (page < pages() - 1) g.drawString(f, ">", x0 + BW - 12, y0 + BH - 15, inside(mx, my, x0 + BW - 20, y0 + BH - 20, 22, 16) ? RED_INK : INK, false);

        AbstractSpell sp = spell(Math.min(page, ids.size() - 1));
        if (sp != null) {
            hidden = !unlocked(page);   // not unlocked yet: the page is written, but scribbled - you can't read it
            boolean was = com.ironspellgrimoire.spells.IceView.on;
            if (iceView) com.ironspellgrimoire.spells.IceView.on = true;   // the ice move's name and picture
            try {
                drawLeft(g, f, sp, x0 + 16, y0 + 14, BW / 2 - 30, BH - 34, c);
                drawRight(g, f, sp, page, mid + 14, y0 + 14, BW / 2 - 30, book == GrimoireWheel.BLOOD ? BH - 84 : BH - 34);   // the Blood pages keep room for the paths
            } finally { com.ironspellgrimoire.spells.IceView.on = was; }
            hidden = false;
            drawPaths(g, f, mid + 14, y0, BW / 2 - 30, mx, my);
        }
        if (flip > 0F) {   // a page turning over
            float k = 1F - flip;
            int half = BW / 2;
            int w = (int) (half * Math.abs(Mth.cos(k * Mth.PI)));
            boolean firstHalf = k < 0.5F;
            int px = flipDir > 0 ? (firstHalf ? mid : mid - w) : (firstHalf ? mid - w : mid);
            ResourceLocation tex = (flipDir > 0) == firstHalf ? PAGE_R : PAGE_L;
            if (w > 0) g.blit(tex, px, y0, w, BH, 0, 0, 256, 320, 256, 320);
        }
    }

    /** Left page: name, icon, what the spell does. */
    private void drawLeft(GuiGraphics g, Font f, AbstractSpell sp, int x, int y, int w, int h, int[] c) {
        Minecraft mc = Minecraft.getInstance();
        int yy = y;
        for (FormattedCharSequence l : f.split(ink(sp.getDisplayName(mc.player).copy().withStyle(ChatFormatting.BOLD)), w)) {
            g.drawString(f, l, x + (w - f.width(l)) / 2, yy, RED_INK, false);
            yy += 10;
        }
        yy += 2;
        if (hidden) {   // no picture yet: a smudge of ink where it will be
            g.drawCenteredString(f, Component.literal("?").withStyle(ChatFormatting.BOLD), x + w / 2, yy + 8, INK_SOFT);
        } else try {   // the spell's icon, like an illustration on the page
            g.blit(sp.getSpellIconResource(), x + w / 2 - 12, yy, 24, 24, 0, 0, 16, 16, 16, 16);
        } catch (Throwable ignored) {}
        yy += 28;
        g.fill(x + 10, yy, x + w - 10, yy + 1, 0x60000000 | (INK & 0xFFFFFF));
        yy += 5;
        String key = "spell.iron_spell_grimoire." + ((iceView || GrimoireWheel.themeFor(book) == GrimoireWheel.ICE) && net.minecraft.client.resources.language.I18n.exists("spell.iron_spell_grimoire.ice_" + ids.get(page) + ".guide") ? "ice_" : "") + ids.get(page) + ".guide";   // under the Scarlet Moon: the ice move
        if (I18n.exists(key)) {
            for (FormattedCharSequence l : f.split(ink(Component.translatable(key)), w)) {
                if (yy > y + h - 8) break;
                g.drawString(f, l, x, yy, INK, false);
                yy += 9;
            }
        }
    }

    /** Right page: every number, the unlock level and the combos. */
    private void drawRight(GuiGraphics g, Font f, AbstractSpell sp, int i, int x, int y, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        int lvl = 1;
        try { lvl = sp.getLevelFor(1, mc.player); } catch (Throwable ignored) {}
        List<Component> info = new ArrayList<>();
        try {
            List<? extends Component> u = sp.getUniqueInfo(lvl, mc.player);
            if (u.isEmpty()) info.add(Component.translatable("ui.irons_spellbooks.damage", String.format("%.1f", sp.getSpellPower(lvl, mc.player))));
            else info.addAll(u);
        } catch (Throwable ignored) {}
        try { info.add(Component.translatable("ui.irons_spellbooks.mana_cost", sp.getManaCost(lvl))); } catch (Throwable ignored) {}
        try { info.add(Component.translatable("tooltip.irons_spellbooks.cooldown_length_seconds", Utils.timeFromTicks(sp.getSpellCooldown(), 1))); } catch (Throwable ignored) {}
        try { info.add(Component.literal("Cast: " + pretty(sp.getCastType().name()))); } catch (Throwable ignored) {}
        info.add(Component.literal(com.ironspellgrimoire.server.progression.Awakening.isAwakenedSpell(ids.get(i)) ? "Unlocks at: Awakening" : "Unlocks at mastery " + unlockAt.get(i)));
        if (com.ironspellgrimoire.server.progression.SpellEvolution.evolved(stack, ids.get(i)))   // its evolution
            info.add(Component.literal("\u2726 Evolved: +" + (com.ironspellgrimoire.server.progression.Ascension.ascended(stack) ? "35% and a gold echo" : "20%")).withStyle(ChatFormatting.DARK_PURPLE));
        else info.add(Component.literal("Evolution: " + com.ironspellgrimoire.server.progression.SpellEvolution.casts(stack, ids.get(i)) + " / " + com.ironspellgrimoire.server.progression.SpellEvolution.EVOLVE_AT + " casts"));
        int yy = y;
        g.drawString(f, Component.literal("Spell").withStyle(ChatFormatting.BOLD), x, yy, RED_INK, false);
        yy += 12;
        for (Component cmp : info) {
            boolean always = cmp.getString().startsWith("Unlocks at") || cmp.getString().startsWith("Evolution");   // when you'll get it stays readable
            for (FormattedCharSequence l : f.split(always ? cmp : ink(cmp), w)) {
                if (yy > y + h - 8) return;
                g.drawString(f, l, x, yy, INK, false);
                yy += 10;
            }
        }
    }

    // ------------------------------------------------------------------ the Blood Grimoire's paths (server/BloodPaths)
    private int chosenPath(String spell) {
        return stack.hasTag() ? stack.getTag().getCompound("BloodPaths").getInt(spell) : 0;
    }

    /** At the foot of a Blood spell's right page: its two paths, the chosen one marked; open at mastery 5. */
    private void drawPaths(GuiGraphics g, Font f, int x, int y0, int w, int mx, int my) {
        if (book != GrimoireWheel.BLOOD || page >= ids.size()) return;
        String[] p = com.ironspellgrimoire.server.grimoire.BloodPaths.PATHS.get(ids.get(page));
        if (p == null) return;
        boolean open = GrimoireMastery.level(stack) >= com.ironspellgrimoire.server.grimoire.BloodPaths.NEEDS;
        int y = y0 + BH - 62, chosen = chosenPath(ids.get(page));
        g.fill(x, y - 3, x + w, y - 2, 0x60000000 | (INK & 0xFFFFFF));
        g.drawString(f, open ? "Path - choose one:" : "Paths open at mastery " + com.ironspellgrimoire.server.grimoire.BloodPaths.NEEDS, x, y, RED_INK, false);
        for (int i = 0; i < 2; i++) {
            int yy = y + 11 + i * 20;
            boolean hot = open && inside(mx, my, x - 2, yy - 2, w + 4, 19), on = chosen == i + 1;
            if (on) g.fill(x - 2, yy - 2, x + w + 2, yy + 17, 0x40A0101E);
            else if (hot) g.fill(x - 2, yy - 2, x + w + 2, yy + 17, 0x20000000);
            g.drawString(f, (on ? "\u25C6 " : "\u25C7 ") + p[i * 2], x, yy, on ? RED_INK : open ? INK : INK_SOFT, false);
            List<FormattedCharSequence> lines = f.split(Component.literal(p[i * 2 + 1]), (int) ((w - 6) / 0.75F));
            if (!lines.isEmpty()) {
                g.pose().pushPose(); g.pose().translate(x + 6, yy + 9, 0); g.pose().scale(0.75F, 0.75F, 1F);
                g.drawString(f, lines.get(0), 0, 0, INK_SOFT, false);
                g.pose().popPose();
            }
        }
    }

    private boolean pathClick(double mx, double my, int x0, int y0) {
        if (book != GrimoireWheel.BLOOD || memories || pathMode || upgMode || page >= ids.size()) return false;
        if (!com.ironspellgrimoire.server.grimoire.BloodPaths.PATHS.containsKey(ids.get(page)) || GrimoireMastery.level(stack) < com.ironspellgrimoire.server.grimoire.BloodPaths.NEEDS) return false;
        int x = x0 + BW / 2 + 14, w = BW / 2 - 30, y = y0 + BH - 62;
        for (int i = 0; i < 2; i++) {
            int yy = y + 11 + i * 20;
            if (!inside(mx, my, x - 2, yy - 2, w + 4, 19)) continue;
            String id = ids.get(page);
            com.ironspellgrimoire.network.AddonNetwork.CHANNEL.sendToServer(new com.ironspellgrimoire.network.TreePackets.Act(11 + i, id + "@" + book));
            net.minecraft.nbt.CompoundTag t = stack.getOrCreateTag().getCompound("BloodPaths");   // shown at once; the server keeps the real one
            t.putInt(id, i + 1);
            stack.getOrCreateTag().put("BloodPaths", t);
            Minecraft.getInstance().player.playSound(SoundEvents.BOOK_PAGE_TURN, 1.0F, 1.2F);
            return true;
        }
        return false;
    }

    private void ribbon(GuiGraphics g, Font f, int x0, int y, String label, boolean on, int mx, int my, int[] c) {
        boolean hot = inside(mx, my, x0 + BW + 7, y, 54, 16);
        g.fill(x0 + BW + 5, y, x0 + BW + 62, y + 16, 0xFF000000 | dark(c[2], 0.35F));
        g.fill(x0 + BW + 6, y + 1, x0 + BW + 61, y + 15, 0xFF000000 | (hot || on ? c[2] : c[4]));
        g.drawString(f, label, x0 + BW + 34 - f.width(label) / 2, y + 5, hot || on ? 0xFF000000 | c[4] : 0xFF000000 | c[5], false);
    }

    // ------------------------------------------------------------------ the Path: what's done, and what's next
    private void drawPath(GuiGraphics g, Font f, int x0, int y0, int mid) {
        ItemStack bk = treeBook();
        int lv = com.ironspellgrimoire.server.progression.GrimoireMastery.level(bk), cap = com.ironspellgrimoire.server.progression.GrimoireMastery.cap(bk);
        boolean exam = com.ironspellgrimoire.server.progression.GrimoireMastery.ascended(bk), awake = com.ironspellgrimoire.server.progression.Awakening.awakened(bk),
                asc = com.ironspellgrimoire.server.progression.Ascension.ascended(bk);
        java.util.List<String> sp = com.ironspellgrimoire.server.progression.SpellEvolution.spells(bk);
        int evolved = 0, best = 0;
        for (String id : sp) {
            if (com.ironspellgrimoire.server.progression.SpellEvolution.evolved(bk, id)) evolved++;
            else best = Math.max(best, com.ironspellgrimoire.server.progression.SpellEvolution.casts(bk, id));
        }
        int treeKind = com.ironspellgrimoire.server.progression.BookTree.kind(bk);   // the newer grimoires' own skill trees (server/BookTree)
        boolean treeLive = treeKind >= 0 && BookTreeClient.book == treeKind;
        int treeSpent = treeLive ? BookTreeClient.spent() : 0, treePts = treeLive ? BookTreeClient.points : 0;
        int mem = 0;
        for (int ch = 0; ch < com.ironspellgrimoire.server.story.MemoryStory.CH; ch++) if (MemoryClient.done(ch)) mem++;
        String[][] steps = {
                {lv >= 5 ? "y" : "n", "Mastery 5", "Cast this grimoire's spells: it grows with use. (" + lv + " / " + cap + ")"},
                {exam ? "y" : "n", "Magic Knight Exam", "At mastery 5, take the Exam at a Grimoire Altar. Pass it and mastery can reach 7."},
                {awake ? "y" : "n", "Awakening", "Pass the Exam and reach mastery 6, then awaken the grimoire at a Grimoire Altar."},
                {lv >= 8 ? "y" : "n", "Mastery 8", "An awakened grimoire grows to mastery 8."},
                {asc ? "y" : "n", "Ascension", "Awakened and at mastery 8: face your Reflection in the Ascension Trial, from the altar."},
                {evolved >= sp.size() && !sp.isEmpty() ? "y" : evolved > 0 ? "h" : "n", "Spell Evolution (" + evolved + " / " + sp.size() + ")",
                        "Each spell evolves after " + com.ironspellgrimoire.server.progression.SpellEvolution.EVOLVE_AT + " casts. Closest: " + best + " / " + com.ironspellgrimoire.server.progression.SpellEvolution.EVOLVE_AT + "."},
                treeKind < 0 ? new String[]{GrimoireMastery.level(bk) >= cap ? "y" : "h", "Grimoire Upgrades", "Bind upgrades into it at a Grimoire Altar: sigils, rift ink, devil shards, empowered spells."}
                        : new String[]{treeLive && treePts > 0 && treeSpent >= treePts ? "y" : treeSpent > 0 ? "h" : "n", "Skill Tree" + (treeLive ? " (" + treeSpent + " / " + treePts + " points)" : ""),
                        "Its own skill tree: open it with the G key. Points come with the tree's level and your mastery."},
                {mem >= 3 ? "y" : mem > 0 ? "h" : "n", "Lost Memories (" + mem + " / 3)", "Bosses drop torn Memory Pages; each chapter ends with a Memory Guardian."}};
        int lx = x0 + 16, y = y0 + 12;
        g.drawString(f, Component.literal("The Path").withStyle(ChatFormatting.BOLD), lx, y, RED_INK, false);
        y += 14;
        int next = -1;
        for (int i = 0; i < steps.length; i++) {
            boolean ok = steps[i][0].equals("y"), half = steps[i][0].equals("h");
            if (!ok && next < 0) next = i;
            String mark = ok ? "\u2714" : half ? "\u25D0" : "\u2610";
            g.drawString(f, mark, lx, y, ok ? 0xFF2A6A20 : half ? 0xFF9A6A10 : INK_SOFT, false);
            g.drawString(f, steps[i][1], lx + 12, y, ok ? INK_SOFT : i == next ? RED_INK : INK, false);
            y += 15;
        }
        int rx = mid + 14, ry = y0 + 12, w = BW / 2 - 30;
        g.drawString(f, Component.literal(next < 0 ? "Every step taken" : "Next: " + steps[next][1]).withStyle(ChatFormatting.BOLD), rx, ry, RED_INK, false);
        ry += 16;
        String body = next < 0 ? "This grimoire has gone as far as a grimoire can. Its mage is a legend now." : steps[next][2];
        for (FormattedCharSequence l : f.split(Component.literal(body), w)) { g.drawString(f, l, rx, ry, INK, false); ry += 10; }
        ry += 8;
        for (FormattedCharSequence l : f.split(Component.literal("Mastery " + lv + " of " + cap + (awake ? " (awakened)" : exam ? " (Magic Knight)" : "") + "."), w)) { g.drawString(f, l, rx, ry, INK_SOFT, false); ry += 10; }
        // how far to the next level, and what it opens
        int[] th = com.ironspellgrimoire.server.progression.GrimoireMastery.THRESHOLDS;
        if (lv < cap && lv + 1 < th.length) {
            int xp = com.ironspellgrimoire.server.progression.GrimoireMastery.xp(bk), from = th[lv], to = th[lv + 1];
            float pr = Mth.clamp((xp - from) / (float) Math.max(1, to - from), 0, 1);
            ry += 4;
            g.fill(rx, ry, rx + w, ry + 4, 0x40301A08);
            g.fill(rx, ry, rx + Math.round(w * pr), ry + 4, RED_INK);
            ry += 7;
            g.drawString(f, (xp - from) + " / " + (to - from) + " xp to mastery " + (lv + 1), rx, ry, INK_SOFT, false);
            ry += 12;
            List<String> opens = new ArrayList<>();
            for (int i = 0; i < ids.size(); i++) if (unlockAt.get(i) == lv + 1) { AbstractSpell sp2 = spell(i); if (sp2 != null) opens.add(sp2.getDisplayName(Minecraft.getInstance().player).getString()); }
            String nx = opens.isEmpty() ? "Mastery " + (lv + 1) + ": stronger spells (+4% power, +50 mana)." : "Mastery " + (lv + 1) + " opens: " + String.join(", ", opens) + ".";
            for (FormattedCharSequence l : f.split(Component.literal(nx), w)) { g.drawString(f, l, rx, ry, INK, false); ry += 10; }
        }
    }

    // ------------------------------------------------------------------ the Upgrades: everything bound into the grimoire, and what it adds up to
    private void drawUpgrades(GuiGraphics g, Font f, int x0, int y0, int mid) {
        ItemStack bk = treeBook();
        net.minecraft.nbt.CompoundTag t = bk.hasTag() ? bk.getTag() : new net.minecraft.nbt.CompoundTag();
        int lx = x0 + 16, y = y0 + 12, w = BW / 2 - 30;
        g.drawString(f, Component.literal("Bound Upgrades").withStyle(ChatFormatting.BOLD), lx, y, RED_INK, false);
        y += 14;
        boolean any = false;
        for (var k : com.ironspellgrimoire.server.progression.GrimoireUpgrades.KINDS) {
            int n = com.ironspellgrimoire.server.progression.GrimoireUpgrades.count(bk, k.id());
            if (n <= 0) continue;
            any = true;
            if (y > y0 + BH - 30) { g.drawString(f, "...", lx, y, INK_SOFT, false); break; }
            String head = k.name() + (k.max() > 1 ? "  \u00D7" + n : "");
            g.drawString(f, head, lx, y, INK, false);
            y += 9;
            g.pose().pushPose();
            g.pose().translate(lx + 4, y, 0);
            g.pose().scale(0.75F, 0.75F, 1F);
            String each = k.each();
            int ww = (int) ((w - 4) / 0.75F);
            if (f.width(each) > ww) each = f.plainSubstrByWidth(each, ww - 8) + "..";
            g.drawString(f, each, 0, 0, INK_SOFT, false);
            g.pose().popPose();
            y += 9;
        }
        if (!any) for (FormattedCharSequence l : f.split(Component.literal("Nothing bound yet. Bosses, bounties, quests and rifts give upgrades; bind them at a Grimoire Altar."), w)) { g.drawString(f, l, lx, y, INK_SOFT, false); y += 10; }
        int rx = mid + 14, ry = y0 + 12;
        g.drawString(f, Component.literal("On the Book").withStyle(ChatFormatting.BOLD), rx, ry, RED_INK, false);
        ry += 14;
        int sig = t.getInt("Sigil");
        String[] lines = {
                "Sigil: " + (sig > 0 && sig <= com.ironspellgrimoire.server.progression.StarForge.SIGIL_SHORT.length ? com.ironspellgrimoire.server.progression.StarForge.SIGIL_SHORT[sig - 1] + " (" + com.ironspellgrimoire.server.progression.StarForge.SIGIL_EFFECTS[sig - 1] + ")" : "none"),
                "Ink: " + ink(t, "RiftInk", true) + ink(t, "RiftInk2", t.getBoolean("InkSlot2")) + ink(t, "RiftInk3", t.getBoolean("InkSlot3")),
                "Devil Shards: " + t.getInt("DevilShards"),
                "Empowered spells: " + t.getCompound("StarBoost").size() + ", mutated: " + t.getCompound("StarMut").size(),
                "Evolved spells: " + t.getCompound("Evolved").size()};
        for (String ln : lines) for (FormattedCharSequence l : f.split(Component.literal(ln), w)) { g.drawString(f, l, rx, ry, INK, false); ry += 10; }
    }

    private static String ink(net.minecraft.nbt.CompoundTag t, String key, boolean open) {
        if (!open) return "";
        int r = t.getInt(key) - 1;
        String n = r >= 0 && r < com.ironspellgrimoire.item.RiftInkItem.NAMES.length ? com.ironspellgrimoire.item.RiftInkItem.NAMES[r] : "(empty page)";
        return (key.equals("RiftInk") ? "" : ", ") + n;
    }

    // ------------------------------------------------------------------ the live book (what the server has made of it)
    private ItemStack treeBook() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return stack;
        ItemStack live = Utils.getPlayerSpellbookStack(mc.player);   // equipped, or held, or carried: the real one, as the server changes it
        if (live != null && live.is(stack.getItem())) return live;
        for (ItemStack s : new ItemStack[]{mc.player.getMainHandItem(), mc.player.getOffhandItem()}) if (s.is(stack.getItem())) return s;
        for (ItemStack s : mc.player.getInventory().items) if (s.is(stack.getItem())) return s;
        return stack;
    }

    private static void line(GuiGraphics g, int x1, int y1, int x2, int y2, int col) {
        int n = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        for (int i = 0; i <= n; i++) {
            int x = x1 + (x2 - x1) * i / Math.max(1, n), y = y1 + (y2 - y1) * i / Math.max(1, n);
            g.fill(x, y, x + 2, y + 2, col);
        }
    }

    private static String toStr(FormattedCharSequence s) {
        StringBuilder b = new StringBuilder();
        s.accept((i, st, cp) -> { b.appendCodePoint(cp); return true; });
        return b.toString();
    }

    /** The Memories: the first binder's story, two pages to a spread, in ink - a lost page is a torn blank. */
    private void drawMemories(GuiGraphics g, Font f, int x0, int y0, int mid, int mx, int my) {
        int ch = mpage / 3, left = (mpage % 3) * 2;
        String num = (mpage + 1) + " / " + MSPREADS;
        g.drawString(f, num, mid - f.width(num) / 2, y0 + BH - 13, INK_SOFT, false);
        if (mpage > 0) g.drawString(f, "<", x0 + 6, y0 + BH - 15, inside(mx, my, x0 - 2, y0 + BH - 20, 22, 16) ? RED_INK : INK, false);
        if (mpage < MSPREADS - 1) g.drawString(f, ">", x0 + BW - 12, y0 + BH - 15, inside(mx, my, x0 + BW - 20, y0 + BH - 20, 22, 16) ? RED_INK : INK, false);
        memoryPage(g, f, ch, left, x0 + 16, y0 + 12, BW / 2 - 30, BH - 32);
        memoryPage(g, f, ch, left + 1, mid + 14, y0 + 12, BW / 2 - 30, BH - 32);
    }

    private void memoryPage(GuiGraphics g, Font f, int ch, int pg, int x, int y, int w, int h) {
        int yy = y;
        if (pg == 0) {   // the chapter's title, in red ink
            g.drawString(f, Component.literal("Chapter " + com.ironspellgrimoire.server.story.MemoryStory.CHAPTERS[ch]).withStyle(ChatFormatting.BOLD), x, yy, RED_INK, false);
            int n = 0;
            for (int i = 0; i < com.ironspellgrimoire.server.story.MemoryStory.PER; i++) if (MemoryClient.read(ch, i)) n++;
            yy += 10;
            g.drawString(f, n + " of " + com.ironspellgrimoire.server.story.MemoryStory.PER + " pages", x, yy, INK_SOFT, false);
            yy += 13;
        } else {
            String hd = "- " + (pg + 1) + " -";
            g.drawString(f, hd, x + (w - f.width(hd)) / 2, yy, INK_SOFT, false);
            yy += 13;
        }
        if (!MemoryClient.read(ch, pg)) {   // still lost: a torn blank, with a ragged edge where it was ripped out
            for (int i = 0; i < w; i += 3) {
                int j = (int) (Math.abs(Math.sin(i * 1.7 + pg * 3.1 + ch)) * 5);
                g.fill(x + i, yy + 2 + j, x + i + 3, yy + 3 + j, 0x405A4630);
            }
            yy += 14;
            for (FormattedCharSequence l : f.split(Component.literal("This page is still lost.").withStyle(ChatFormatting.ITALIC), w)) { g.drawString(f, l, x, yy, INK_SOFT, false); yy += 10; }
            String hint = pg == com.ironspellgrimoire.server.story.MemoryStory.PER - 1 ? "The chapter's Memory Guardian keeps this one." : "One of the great foes of the world carries it.";
            yy += 4;
            for (FormattedCharSequence l : f.split(Component.literal(hint), w)) { g.drawString(f, l, x, yy, 0x905A4630, false); yy += 10; }
            return;
        }
        float sc = 0.82F;
        int ww = (int) (w / sc);
        g.pose().pushPose();
        g.pose().translate(x, yy, 0);
        g.pose().scale(sc, sc, 1F);
        int ly = 0;
        boolean last = pg == com.ironspellgrimoire.server.story.MemoryStory.PER - 1;   // the guardian's own page, spoken: a darker ink
        for (FormattedCharSequence l : f.split(Component.literal(com.ironspellgrimoire.server.story.MemoryStory.PAGES[ch][pg]).withStyle(last ? ChatFormatting.ITALIC : ChatFormatting.RESET), ww)) {
            g.drawString(f, l, 0, ly, last ? RED_INK : INK, false);
            ly += 10;
        }
        g.pose().popPose();
    }

    private static String pretty(String s) {
        s = s.toLowerCase().replace('_', ' ');
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static void frame(GuiGraphics g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col); g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y, x + 1, y + h, col); g.fill(x + w - 1, y, x + w, y + h, col);
    }

    private static int dark(int rgb, float k) {
        return ((int) ((rgb >> 16 & 255) * k) << 16) | ((int) ((rgb >> 8 & 255) * k) << 8) | (int) ((rgb & 255) * k);
    }
}
