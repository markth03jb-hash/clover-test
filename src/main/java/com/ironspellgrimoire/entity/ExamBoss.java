package com.ironspellgrimoire.entity;

import com.ironspellgrimoire.registry.AddonSounds;
import com.ironspellgrimoire.server.boss.ExamBossAI;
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
 * The Magic Knight Exam's own bosses - made only for the Exam Hall, one after another (skins tools/exam_boss_skins.py,
 * extras drawn by client/ExamBossFx, fights in {@link ExamBossAI}):
 * <ol start="0">
 *   <li><b>The Gauntlet Proctor</b> - bronze and slate, a shield of light and a baton-spear. 320 health, 8.</li>
 *   <li><b>The Archivist</b> - ink-blue robes, a book worn as a mask, pages and tomes about it. 380, 9.</li>
 *   <li><b>The Seventh Seal</b> - checkered armour-robes, a crown of seven seals, twin blades of light. 460, 11.</li>
 * </ol>
 * Health and damage grow with the rift's rank and the number who came in, as the Rift Lords' do.
 */
public class ExamBoss extends AddonBoss {
    public static final String[] NAMES = {"The Gauntlet Proctor", "The Archivist", "The Seventh Seal"};
    public static final float[] HEALTH = {320, 380, 460}, DAMAGE = {8, 9, 11};

    public ExamBoss(EntityType<? extends ExamBoss> type, Level level) { super(type, level, "Examiner", BossEvent.BossBarColor.YELLOW); }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 320).add(Attributes.ARMOR, 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.ATTACK_DAMAGE, 8.0);
    }

    public int kind() { return Math.max(0, Math.min(2, flag() & 3)); }
    /** Server-side state the client needs for its look: shield up (Proctor), seals left (Seventh Seal) - packed into the flag. */
    public int extra() { return flag() >> 2; }
    public void setExtra(int x) { setFlag(kind() | (x << 2)); }
    public int rank = 1;
    public boolean guarded;   // immune while its marks stand (Second Trial, Closed Book)

    public void setup(int kind, int rank, int players) {
        setFlag(kind);
        this.rank = rank;
        float scale = (1 + 0.22f * (rank - 1)) * (1 + 0.5f * Math.max(0, players - 1));
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH[kind] * scale);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(DAMAGE[kind] * (1 + 0.15f * (rank - 1)));
        getAttribute(Attributes.ARMOR).setBaseValue(4 + kind * 2 + rank);
        setHealth(getMaxHealth());
        setBarName(Component.literal(NAMES[kind]));
        if (kind == 2) setExtra(7);
    }

    @Override protected float[] phaseLines() { return kind() == 2 ? new float[]{6 / 7f, 5 / 7f, 4 / 7f, 3 / 7f, 2 / 7f, 1 / 7f} : new float[]{0.5f}; }
    @Override public int maxPhase() { return kind() == 2 ? 7 : 2; }
    @Override public List<RegistryObject<SoundEvent>> music() { return kind() == 2 ? AddonSounds.LICHT_MUSIC : AddonSounds.BOSS_MUSIC; }
    @Override protected void aiTick() { ExamBossAI.tick(this); }
    @Override protected void onPhase(int phase) { ExamBossAI.phase(this, phase); }
    @Override protected void onDying(int t) { ExamBossAI.dying(this, t); }
    @Override protected void onHurt(DamageSource src, float amount) { ExamBossAI.onHurt(this, src, amount); }
    @Override protected float damageTaken(DamageSource src) { return guarded ? 0f : ExamBossAI.taken(this, src); }
    @Override public boolean shouldBeSaved() { return false; }
}
