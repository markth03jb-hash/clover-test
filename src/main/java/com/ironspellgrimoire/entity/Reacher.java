package com.ironspellgrimoire.entity;

import com.ironspellgrimoire.server.boss.MawAI;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A Reacher (ASHFALL Arc IV): one of the Starless Maw's hands - a lightless arm risen out of a void ring in the ground.
 * Rooted where it rose. It grabs whoever comes near and drains their light (4 and 8 mana every 1.5 s); it shies from
 * the Brand's light (a mage whose Brand burns hits it 50% harder). Drawn as energy (client/MawClient). AI: MawAI.reach.
 */
public class Reacher extends Monster {
    public int grabCd = 20;
    public int grabbing = -1;   // the player it holds (entity id), for the client's arm
    public static final net.minecraft.network.syncher.EntityDataAccessor<Integer> HOLD =
            net.minecraft.network.syncher.SynchedEntityData.defineId(Reacher.class, net.minecraft.network.syncher.EntityDataSerializers.INT);

    public Reacher(EntityType<? extends Reacher> type, Level level) { super(type, level); setNoGravity(true); setPersistenceRequired(); }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.FOLLOW_RANGE, 24.0).add(Attributes.ATTACK_DAMAGE, 4.0);
    }

    @Override protected void defineSynchedData() { super.defineSynchedData(); this.entityData.define(HOLD, -1); }
    public int holding() { return this.entityData.get(HOLD); }
    public void setHolding(int id) { this.entityData.set(HOLD, id); }

    @Override protected void registerGoals() {}
    @Override public void travel(Vec3 v) { setDeltaMovement(Vec3.ZERO); }
    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override public boolean isSunBurnTick() { return false; }
    @Override public boolean causeFallDamage(float d, float m, DamageSource s) { return false; }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean shouldDropExperience() { return false; }
    @Override public boolean removeWhenFarAway(double d) { return false; }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide) MawAI.reach(this);
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        return super.hurt(src, amount * MawAI.reacherTaken(this, src));
    }
}
