package com.ironspellgrimoire.entity;

import com.ironspellgrimoire.registry.AddonSounds;
import com.ironspellgrimoire.server.boss.StarDoubleAI;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
 * The Star Double: the Wind Grimoire's Stellar chapter (server/StellarSide). Its challenger's own shape, made of night
 * and starlight - their skin darkened to midnight blue, gold stars and a constellation glowing on it, three small stars
 * turning round it. It fights with stars: seeds that shoot, lances from every star at once, and steps from star to star.
 * Its fight is in {@link StarDoubleAI}.
 */
public class StarDouble extends AddonBoss {
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(StarDouble.class, EntityDataSerializers.OPTIONAL_UUID);

    public StarDouble(EntityType<? extends StarDouble> type, Level level) { super(type, level, "Star Double", BossEvent.BossBarColor.YELLOW); }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 320).add(Attributes.ARMOR, 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0);
    }

    @Override protected void defineSynchedData() { super.defineSynchedData(); this.entityData.define(OWNER, Optional.empty()); }
    public UUID owner() { return this.entityData.get(OWNER).orElse(null); }
    public void setOwner(UUID u) { this.entityData.set(OWNER, Optional.ofNullable(u)); }

    @Override protected float[] phaseLines() { return getPersistentData().getBoolean("isg_twin_trial") ? new float[0] : new float[]{0.5f}; }   // the Twin Sky rematch: one phase
    @Override public int maxPhase() { return 2; }
    @Override public List<RegistryObject<SoundEvent>> music() { return AddonSounds.RHYA_MUSIC; }
    @Override protected void aiTick() { StarDoubleAI.tick(this); }
    @Override protected void onPhase(int phase) { StarDoubleAI.phase(this, phase); }
    @Override protected void onDying(int t) { StarDoubleAI.dying(this, t); }
    @Override protected void onHurt(DamageSource src, float amount) { StarDoubleAI.onHurt(this, src, amount); }
    @Override public void remove(RemovalReason reason) { if (!level().isClientSide) com.ironspellgrimoire.server.stellar.Stars.clear(getUUID()); super.remove(reason); }

    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag t) { super.addAdditionalSaveData(t); if (owner() != null) t.putUUID("Owner", owner()); }
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag t) { super.readAdditionalSaveData(t); if (t.hasUUID("Owner")) setOwner(t.getUUID("Owner")); }
}
