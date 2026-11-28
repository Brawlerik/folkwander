package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;

/** Distinct fair performers, with their own model and outfits rather than a relabelled village face. */
public class FairHostEntity extends SettlerEntity {
    private static final EntityDataAccessor<Integer> ROLE=SynchedEntityData.defineId(FairHostEntity.class,EntityDataSerializers.INT);
    public FairHostEntity(EntityType<? extends SettlerEntity> type,Level level){super(type,level);}
    @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(ROLE,0);}
    public int fairRole(){return entityData.get(ROLE);}
    public void fairRole(int role){entityData.set(ROLE,Math.max(0,Math.min(5,role)));}
    @Override public String title(){return FairPavilions.TITLES[fairRole()];}
    // розмова — як із будь-яким жителем: володар шатра пропонує оплатити гру (Fairs.options), а після оплати камера переходить до атракціону
    @Override public void addAdditionalSaveData(CompoundTag tag){super.addAdditionalSaveData(tag);tag.putInt("FairRole",fairRole());}
    @Override public void readAdditionalSaveData(CompoundTag tag){super.readAdditionalSaveData(tag);fairRole(tag.getInt("FairRole"));}
}
