package com.ironspellgrimoire.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * What an Exam boss guards behind (server/ExamBossAI): the Proctor's light pillars (Second Trial) and the Archivist's
 * orbiting tomes (Closed Book). Nothing moves it but its boss; only a mage's blows or spells can break it. Drawn by
 * client/ExamBossFx (its own renderer draws nothing).
 */
public class ExamMark extends Mob {
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ExamMark.class, EntityDataSerializers.INT);
    public static final int PILLAR = 0, TOME = 1;

    public ExamMark(EntityType<? extends ExamMark> type, Level level) { super(type, level); setNoGravity(true); setPersistenceRequired(); }

    public static AttributeSupplier.Builder attributes() { return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 12).add(Attributes.KNOCKBACK_RESISTANCE, 1.0); }

    @Override protected void defineSynchedData() { super.defineSynchedData(); this.entityData.define(KIND, 0); }
    public int kind() { return this.entityData.get(KIND); }
    public void setKind(int k) { this.entityData.set(KIND, k); }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (!(src.getEntity() instanceof Player)) return false;   // only a mage breaks it
        return super.hurt(src, amount);
    }

    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(net.minecraft.world.entity.Entity e) {}
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean shouldDropExperience() { return false; }
    @Override public boolean causeFallDamage(float d, float m, DamageSource s) { return false; }
    @Override public void travel(net.minecraft.world.phys.Vec3 v) {}   // it stays where its boss puts it
}
