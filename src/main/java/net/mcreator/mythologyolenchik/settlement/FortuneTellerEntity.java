package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Dedicated mob type, available to summon and tracked as a real person in the travelling fair. */
public final class FortuneTellerEntity extends FairHostEntity {
    public FortuneTellerEntity(EntityType<? extends SettlerEntity> type,Level level){super(type,level);}
}
