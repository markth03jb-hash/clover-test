package com.ironspellgrimoire.client;

import com.ironspellgrimoire.server.progression.GrimoireMastery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Grimoire Mastery on the client: the on/off state from the server and the grimoire tooltip (level, XP bar, unlocks). */
@EventBusSubscriber(modid = "iron_spell_grimoire", value = {Dist.CLIENT})
public final class MasteryClient {
    private MasteryClient() {}

    private static boolean enabled = true;

    public static boolean enabled() { return enabled; }

    public static void setEnabled(boolean on) { enabled = on; }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent e) {
        ItemStack stack = e.getItemStack();
        GrimoireMastery.Book b = GrimoireMastery.bookOf(stack);
        if (b == null) return;
        List<Component> tip = e.getToolTip();
        if (!enabled) {
            tip.add(Component.translatable("tooltip.iron_spell_grimoire.mastery.off").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        int xp = GrimoireMastery.xp(stack), cap = GrimoireMastery.cap(stack), lvl = GrimoireMastery.levelFor(xp, cap);
        int[] th = GrimoireMastery.THRESHOLDS;
        boolean max = lvl >= cap;
        if (com.ironspellgrimoire.server.progression.Ascension.ascended(stack)) tip.add(Component.literal("\u2727 Ascended Grimoire - every spell +15%").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        if (stack.hasTag()) {   // what's bound into it at the altar
            var ups = stack.getTag().getCompound("Upgrades");
            for (var k : com.ironspellgrimoire.server.progression.GrimoireUpgrades.KINDS) {
                int n = ups.getInt(k.id());
                if (n > 0) tip.add(Component.literal("\u271A " + k.name() + " " + n + "/" + k.max() + " - " + k.each()).withStyle(ChatFormatting.DARK_AQUA));
            }
        }
        if (stack.hasTag() && !stack.getTag().getCompound("Evolved").isEmpty())
            tip.add(Component.literal("\u2726 " + stack.getTag().getCompound("Evolved").size() + " evolved spell" + (stack.getTag().getCompound("Evolved").size() == 1 ? "" : "s")).withStyle(ChatFormatting.LIGHT_PURPLE));
        if (com.ironspellgrimoire.server.progression.Awakening.awakened(stack)) tip.add(Component.literal("\u2726 Awakened - " + Component.translatable("spell.iron_spell_grimoire." + com.ironspellgrimoire.server.progression.Awakening.spellFor(stack)).getString()).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        else if (com.ironspellgrimoire.server.progression.Awakening.canAwaken(stack)) tip.add(Component.literal("\u2726 Ready to awaken - in a desperate fight against a boss").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        if (GrimoireMastery.ascended(stack)) tip.add(Component.literal("\u2694 Magic Knight - passed the exam").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        for (String page : new String[]{"RiftInk2", "RiftInk3"}) if (stack.hasTag() && stack.getTag().getInt(page) > 0) {
            int ink2 = Math.min(com.ironspellgrimoire.item.RiftInkItem.COUNT - 1, stack.getTag().getInt(page) - 1);
            tip.add(Component.literal("Inscribed: " + com.ironspellgrimoire.item.RiftInkItem.NAMES[ink2] + " - " + com.ironspellgrimoire.item.RiftInkItem.TEXT[ink2])
                    .withStyle(s -> s.withColor(com.ironspellgrimoire.item.RiftInkItem.COLORS[ink2])));
        }
        if (stack.hasTag()) {   // what has been forged into it with merit stars
            var boost = stack.getTag().getCompound("StarBoost");
            for (String k : boost.getAllKeys()) if (boost.getInt(k) > 0)
                tip.add(Component.literal("\u2605 " + Component.translatable("spell.iron_spell_grimoire." + k).getString() + " +" + boost.getInt(k) * 10 + "%").withStyle(ChatFormatting.YELLOW));
            if (stack.getTag().getBoolean("InkSlot3")) tip.add(Component.literal("\u2605 Three ink pages").withStyle(ChatFormatting.YELLOW));
            else if (stack.getTag().getBoolean("InkSlot2")) tip.add(Component.literal("\u2605 Two ink pages").withStyle(ChatFormatting.YELLOW));
            int sg = stack.getTag().getInt("Sigil");
            if (sg > 0 && sg <= com.ironspellgrimoire.server.progression.StarForge.SIGIL_NAMES.length) tip.add(Component.literal("\u2605 Sigil of " + com.ironspellgrimoire.server.progression.StarForge.SIGIL_NAMES[sg - 1] + ": " + com.ironspellgrimoire.server.progression.StarForge.SIGIL_EFFECTS[sg - 1]).withStyle(ChatFormatting.YELLOW));
        }
        if (stack.hasTag() && stack.getTag().getInt("RiftInk") > 0) {
            int ink = Math.min(com.ironspellgrimoire.item.RiftInkItem.COUNT - 1, stack.getTag().getInt("RiftInk") - 1);
            tip.add(Component.literal("Inscribed: " + com.ironspellgrimoire.item.RiftInkItem.NAMES[ink] + " - " + com.ironspellgrimoire.item.RiftInkItem.TEXT[ink])
                    .withStyle(s -> s.withColor(com.ironspellgrimoire.item.RiftInkItem.COLORS[ink])));
        }
        tip.add(Component.translatable("tooltip.iron_spell_grimoire.mastery.level", lvl, cap).withStyle(ChatFormatting.GOLD));
        // a text XP bar
        float frac = max ? 1f : (xp - th[lvl]) / (float) Math.max(1, th[lvl + 1] - th[lvl]);
        int filled = Math.round(frac * 20);
        tip.add(Component.literal("|".repeat(filled)).withStyle(ChatFormatting.YELLOW)
                .append(Component.literal("|".repeat(20 - filled)).withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal(max ? "  MASTERED" : "  " + (xp - th[lvl]) + " / " + (th[lvl + 1] - th[lvl]) + " XP").withStyle(ChatFormatting.GRAY)));
        if (lvl > GrimoireMastery.MAX_LEVEL) tip.add(Component.literal("Ultimate: +" + (lvl >= 7 ? 50 : 25) + "% damage").withStyle(ChatFormatting.GOLD));
        if (lvl >= GrimoireMastery.AWAKENED_MAX) tip.add(Component.literal("Awakened spell: +30% damage").withStyle(ChatFormatting.LIGHT_PURPLE));
        if (max && cap == GrimoireMastery.MAX_LEVEL) tip.add(Component.literal("Pass the Magic Knight Exam at the altar to go beyond.").withStyle(ChatFormatting.DARK_AQUA));
        if (lvl > 1) tip.add(Component.translatable("tooltip.iron_spell_grimoire.mastery.bonus", 4 * (lvl - 1), 3 * (lvl - 1), 50 * (lvl - 1)).withStyle(ChatFormatting.DARK_GREEN));
        if (!max) {
            List<String> next = GrimoireMastery.unlockedAt(b, lvl + 1);
            int ours = tip.size();   // the mastery lines from here on are already scrambled: leave them be
            if (!next.isEmpty()) tip.add(Component.translatable("tooltip.iron_spell_grimoire.mastery.next", lvl + 1, GrimoireMastery.hiddenNames(next)).withStyle(ChatFormatting.AQUA));
            List<String> locked = new ArrayList<>();
            for (Map.Entry<String, Integer> en : b.unlocks().entrySet()) if (en.getValue() > lvl) locked.add(en.getKey());
            if (!locked.isEmpty()) tip.add(Component.translatable("tooltip.iron_spell_grimoire.mastery.locked", GrimoireMastery.hiddenNames(locked)).withStyle(ChatFormatting.RED));
            // Iron's spell list in the tooltip: the spells not unlocked yet are scribbled out there too
            List<String> names = new ArrayList<>();
            for (String id : locked) names.add(Component.translatable("spell.iron_spell_grimoire." + id).getString());
            for (int i = 0; i < tip.size(); i++) {
                if (i >= ours && i < ours + 2) continue;   // "Mastery N unlocks" and "Locked"
                String line = tip.get(i).getString();
                boolean any = false;
                for (String n : names) if (!n.isEmpty() && line.contains(n)) { any = true; break; }
                if (!any) continue;
                // every locked name on the line scrambled, not just the first
                net.minecraft.network.chat.MutableComponent out = Component.empty();
                int pos = 0;
                while (pos < line.length()) {
                    int best = -1; String hit = null;
                    for (String n : names) {
                        if (n.isEmpty()) continue;
                        int at = line.indexOf(n, pos);
                        if (at >= 0 && (best < 0 || at < best)) { best = at; hit = n; }
                    }
                    if (best < 0) { out.append(Component.literal(line.substring(pos)).withStyle(ChatFormatting.GRAY)); break; }
                    if (best > pos) out.append(Component.literal(line.substring(pos, best)).withStyle(ChatFormatting.GRAY));
                    out.append(Component.literal(hit).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.OBFUSCATED));
                    pos = best + hit.length();
                }
                tip.set(i, out);
            }
        }
    }
}
