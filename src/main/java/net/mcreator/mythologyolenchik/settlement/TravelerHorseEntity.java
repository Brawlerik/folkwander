package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Власний кінь подорожнього: не тягне вершника випадковою прогулянкою вбік від шляху. */
public final class TravelerHorseEntity extends Horse {
	public TravelerHorseEntity(EntityType<? extends Horse> type,Level level) {
		super(type,level);
		setMaxUpStep(1.1F);
		setPersistenceRequired();
	}
	@Override protected void registerGoals() {
		goalSelector.addGoal(0,new FloatGoal(this));
		goalSelector.addGoal(7,new LookAtPlayerGoal(this,Player.class,5));
	}
	@Override public LivingEntity getControllingPassenger() {
		// Нульове введення NPC не має гасити рух серверного навігатора коня.
		return getFirstPassenger() instanceof SettlerEntity?null:super.getControllingPassenger();
	}
	@Override protected void positionRider(Entity passenger,Entity.MoveFunction move) {
		super.positionRider(passenger,move);
		if(passenger instanceof SettlerEntity person) {
			person.yBodyRot=person.yBodyRotO=getYRot();
			person.setYRot(getYRot());
		}
	}
}
