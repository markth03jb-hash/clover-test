package com.ironspellgrimoire.entity;

import com.ironspellgrimoire.registry.AddonSounds;
import com.ironspellgrimoire.server.boss.RiftLordAI;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;

/**
 * The Rift's own bosses (1.134.0), made for its rooms - they never leave the room, never break a block, and every blow
 * is shown first. Which one is its kind (the boss's free synced number), so the client dresses it:
 * <ol start="0">
 *   <li><b>The Hollow Warden</b> - a knight of black stone with the rift showing through the cracks; it guards the
 *       elite rooms.</li>
 *   <li><b>The Prism Weaver</b> - a robed caster of glass and pale light; the elite rooms of deep rifts and the lesser
 *       relic chambers.</li>
 *   <li><b>The Rift Sovereign</b> - the rift's heart given a shape, crowned in violet; the relic chambers of the deep
 *       rifts.</li>
 * </ol>
 * Its fight is in {@link RiftLordAI}. It isn't kept with the world (a rift's foes are its own).
 */
public class RiftLord extends AddonBoss {
    public static final String[] NAMES = {"The Hollow Warden", "The Prism Weaver", "The Rift Sovereign"};

    public RiftLord(EntityType<? extends RiftLord> type, Level level) { super(type, level, "Rift Lord", BossEvent.BossBarColor.PURPLE); }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.ARMOR, 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0);
    }

    public int kind() { return Math.max(0, Math.min(2, flag())); }
    public int rank = 1;

    /** Its kind, the rift's rank (1-5) and how many came in: health and armour to match. */
    public void setup(int kind, int rank, int players) {
        setFlag(kind);
        this.rank = rank;
        float base = new float[]{240, 320, 480}[kind] * (1 + 0.22f * (rank - 1)) * (1 + 0.5f * Math.max(0, players - 1));
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(base);
        getAttribute(Attributes.ARMOR).setBaseValue(4 + kind * 2 + rank);
        setHealth(getMaxHealth());
        setBarName(Component.literal(NAMES[kind]));
    }

    @Override protected float[] phaseLines() { return kind() == 2 ? new float[]{0.66f, 0.33f} : new float[]{0.5f}; }
    @Override public int maxPhase() { return kind() == 2 ? 3 : 2; }
    @Override public List<RegistryObject<SoundEvent>> music() { return kind() == 2 ? AddonSounds.LICHT_MUSIC : AddonSounds.BOSS_MUSIC; }
    @Override protected void aiTick() { RiftLordAI.tick(this); }
    @Override protected void onPhase(int phase) { RiftLordAI.phase(this, phase); }
    @Override protected void onDying(int t) { RiftLordAI.dying(this, t); }
    @Override protected void onHurt(DamageSource src, float amount) { RiftLordAI.onHurt(this, src, amount); }
    @Override public boolean shouldBeSaved() { return false; }
}
