package com.ironspellgrimoire.entity;

import com.ironspellgrimoire.registry.AddonSounds;
import com.ironspellgrimoire.server.boss.MawAI;
import java.util.List;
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
 * The Starless Maw (ASHFALL, Arc IV's last foe): the hunger the star fled - a ring of void-glass teeth round a lightless
 * mouth, the stars it has eaten spiralling in, two reaching arms. No body: it's drawn as energy (client/MawClient).
 * 900 health, three phases (Swallow; at 2/3 Starless Sky - the star wakes; at 1/3 Hunger). Its fight: server/MawAI.
 */
public class StarlessMaw extends AddonBoss {
    public int party;
    public int swallowCd = 120, boltCd = 50, rainCd = 160, reachCd = 200;
    public long pullUntil;
    /** Hunger (phase 3): when the edge started closing (game time), or 0. */
    public long hungerAt;

    public StarlessMaw(EntityType<? extends StarlessMaw> type, Level level) {
        super(type, level, "The Starless Maw", BossEvent.BossBarColor.PURPLE);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 900).add(Attributes.ARMOR, 8).add(Attributes.ARMOR_TOUGHNESS, 2)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.MOVEMENT_SPEED, 0.0).add(Attributes.FOLLOW_RANGE, 64.0).add(Attributes.ATTACK_DAMAGE, 14.0);
    }

    @Override protected float damageTaken(DamageSource src) { return MawAI.taken(this, src); }
    @Override protected float[] phaseLines() { return new float[]{2f / 3f, 1f / 3f}; }
    @Override public int maxPhase() { return 3; }
    @Override public List<RegistryObject<SoundEvent>> music() { return AddonSounds.BOSS_MUSIC; }
    @Override protected void aiTick() { MawAI.tick(this); }
    @Override protected void onPhase(int phase) { MawAI.phase(this, phase); }
    @Override protected void onDying(int t) { MawAI.dying(this, t); }
    @Override public boolean isPushable() { return false; }
    @Override public void travel(net.minecraft.world.phys.Vec3 v) { setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO); }

    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag t) { super.addAdditionalSaveData(t); t.putInt("StoryParty", party); t.putLong("Hunger", hungerAt); }
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag t) { super.readAdditionalSaveData(t); party = t.getInt("StoryParty"); hungerAt = t.getLong("Hunger"); }
}
