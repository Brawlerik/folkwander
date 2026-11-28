package net.mcreator.mythologyolenchik.quest;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Промовляння замовлянь (документ «Прогресія», крок 2 — Вітровій I/II). Сервер — єдиний суддя:
 * клієнт лише просить «промовити», а сила, відновлення, перевірки й фізика рахуються тут.
 *
 * Спільний запас сили 100 (Adventurer data → Power), відновлюється повільно (~1 за 8 тіків).
 * Вітровій I «Порив» (20 сили, 2.5 с): конус вперед ~6 блоків штовхає звичайних мобів, предмети, снаряди,
 *   гасить вогонь на блоках і на істотах. Великих (велетні, троль — понад 60 здоров'я) не зрушує.
 * Вітровій II «Підскок» (30 сили, 2 с): у повітрі після стрибка — раз на один стрибок підкидає на ~2–3 блоки,
 *   якщо над головою є місце; скидає накопичене падіння. Не працює у воді, верхи, у польоті.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class Spells {
	public static final int MAX_POWER = 100, GUST_COST = 20, HOP_COST = 30, GUST_CD = 50, HOP_CD = 40;
	private static final String COOL = "MOSpellCool", HOPPED = "MOWindHop", DASHED = "MOWindDash";

	private Spells() {
	}

	// ------------------------------------------------------------------ сила

	static float power(CompoundTag d) {
		return d.contains("Power") ? d.getFloat("Power") : MAX_POWER;
	}

	@SubscribeEvent
	public static void tick(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p))
			return;
		var tmp = p.getPersistentData();
		if (p.onGround() || p.isInWater() || p.isPassenger() || p.getAbilities().flying)
			{
				tmp.remove(HOPPED);
				tmp.remove(DASHED);
			}
		if (tmp.getInt(COOL) > 0)
			tmp.putInt(COOL, tmp.getInt(COOL) - 1);
		if (p.tickCount % 8 != 0)
			return;
		CompoundTag d = Adventurer.data(p);
		if (!d.contains("Power"))
			return;
		float now = power(d);
		if (now < MAX_POWER) {
			d.putFloat("Power", Math.min(MAX_POWER, now + 1));
			if (p.tickCount % 24 == 0 || now + 1 >= MAX_POWER)
				send(p);
		}
	}

	static void send(ServerPlayer p) {
		if (p.connection != null)
			Quests.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Power(power(Adventurer.data(p)), p.getPersistentData().getInt(COOL)));
	}

	// ------------------------------------------------------------------ промовляння

	static void cast(ServerPlayer p, Adventurer.Spell spell) {
		CompoundTag d = Adventurer.data(p);
		int tier = Adventurer.tier(d, spell);
		if (tier <= 0 || p.isSpectator() || !p.isAlive())
			return;
		var tmp = p.getPersistentData();
		if (tmp.getInt(COOL) > 0) {
			send(p);
			return;
		}
		if (spell != Adventurer.Spell.WIND) {
			int cd = SpellEffects.cast(p, d, spell, tier);
			if (cd > 0)
				tmp.putInt(COOL, cd);
			send(p);
			return;
		}
		boolean air = !p.onGround() && !p.isInWater() && !p.isPassenger() && !p.getAbilities().flying && !p.onClimbable();
		// III «М'яке приземлення»: у швидкому падінні — потік униз гасить швидкість
		if (air && tier >= 3 && p.getDeltaMovement().y < -.55) {
			if (spend(p, d, 25)) {
				p.setDeltaMovement(p.getDeltaMovement().multiply(.5, 0, .5).add(0, -.08, 0));
				p.hurtMarked = true;
				p.fallDistance = 0;
				p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 50, 0, false, false, true));
				p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() - .2, p.getZ(), 20, .5, .1, .5, .05);
				p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, .4F, 1.2F);
				tmp.putInt(COOL, 30);
			}
			send(p);
			return;
		}
		if (air && tier >= 2 && !tmp.getBoolean(HOPPED)) {
			if (spend(p, d, HOP_COST) && hop(p)) {
				tmp.putBoolean(HOPPED, true);
				tmp.putInt(COOL, tier >= 4 ? 8 : HOP_CD);
			} else if (power(d) >= HOP_COST)
				p.displayClientMessage(Component.literal("§7Над головою нема місця для підскоку."), true);
			send(p);
			return;
		}
		// IV «Повітряний ривок»: раз до приземлення, після підскоку, у напрямку погляду
		if (air && tier >= 4 && tmp.getBoolean(HOPPED) && !tmp.getBoolean(DASHED)) {
			if (spend(p, d, 30)) {
				Vec3 look = p.getLookAngle();
				Vec3 dir = new Vec3(look.x, Math.max(-.2, Math.min(.35, look.y)), look.z).normalize().scale(1.15);
				p.setDeltaMovement(dir.x, Math.max(.1, dir.y + .1), dir.z);
				p.hurtMarked = true;
				p.fallDistance = 0;
				tmp.putBoolean(DASHED, true);
				p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + .8, p.getZ(), 16, .3, .3, .3, .08);
				p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, .5F, 1.9F);
				tmp.putInt(COOL, HOP_CD);
			}
			send(p);
			return;
		}
		if (spend(p, d, GUST_COST)) {
			gust(p, tier);
			tmp.putInt(COOL, GUST_CD);
		}
		send(p);
	}

	/** Списує силу, але для підскоку — лише якщо він справді вдасться (перевірка в hop до списання не потрібна: повертаємо). */
	static boolean spend(ServerPlayer p, CompoundTag d, int cost) {
		float now = power(d);
		if (now < cost) {
			p.displayClientMessage(Component.literal("§7Сили замало — " + (int) now + "/" + cost), true);
			return false;
		}
		d.putFloat("Power", now - cost);
		return true;
	}

	private static boolean hop(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		AABB room = p.getBoundingBox().expandTowards(0, 2.2, 0);
		if (!level.noCollision(p, room)) {
			CompoundTag d = Adventurer.data(p);
			d.putFloat("Power", power(d) + HOP_COST);
			return false;
		}
		Vec3 v = p.getDeltaMovement();
		Vec3 look = p.getLookAngle();
		p.setDeltaMovement(v.x * .6 + look.x * .18, .62, v.z * .6 + look.z * .18);
		p.hurtMarked = true;
		p.fallDistance = 0;
		level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 14, .35, .05, .35, .04);
		level.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, .35F, 1.7F);
		return true;
	}

	private static void gust(ServerPlayer p, int tier) {
		ServerLevel level = p.serverLevel();
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		double reach = 6 + (tier >= 3 ? 1 : 0), cos = Math.cos(Math.toRadians(32));
		boolean pvp = p.server.isPvpAllowed();
		int pushed = 0, doused = 0;
		for (Entity t : level.getEntities(p, p.getBoundingBox().inflate(reach), x -> x.isAlive() && !x.isSpectator())) {
			Vec3 to = t.getBoundingBox().getCenter().subtract(eye);
			double dist = to.length();
			if (dist > reach || dist < .01 || to.normalize().dot(look) < cos)
				continue;
			if (!p.hasLineOfSight(t))
				continue;
			if (t.isOnFire()) {
				t.clearFire();
				doused++;
			}
			if (t instanceof Player other && (!pvp || other.isCreative()))
				continue;
			if (t instanceof LivingEntity living && (living.getMaxHealth() > 60 || t.getBbHeight() > 3.2F))
				continue;
			if (!(t instanceof LivingEntity || t instanceof ItemEntity || t instanceof Projectile || t instanceof FallingBlockEntity))
				continue;
			if (t.isPassenger() || t.isVehicle() && !(t instanceof LivingEntity))
				continue;
			double force = (1.15 - dist / reach * .55) * (t instanceof ItemEntity ? 1.25 : 1);
			if (t instanceof LivingEntity living)
				force *= 1 - Mth.clamp(living.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE), 0, 1);
			Vec3 push = look.scale(force);
			t.setDeltaMovement(t.getDeltaMovement().scale(.3).add(push.x, Math.max(.22, push.y * .5 + .2), push.z));
			t.hurtMarked = true;
			if (t instanceof LivingEntity living && living.getLastHurtByMob() == null && !(t instanceof Player))
				living.setLastHurtByMob(p);
			pushed++;
		}
		if (net.mcreator.mythologyolenchik.settlement.WindSpire.gust(p, eye, look, reach))
			pushed++;
		// вогонь на блоках уздовж конуса
		for (double s = 1; s <= reach - 1.5; s += .5)
			for (int i = 0; i < 5; i++) {
				double spread = s * .45;
				Vec3 at = eye.add(look.scale(s)).add((i % 3 - 1) * spread * .6, (i / 3 - .5) * spread * .6, ((i + 1) % 3 - 1) * spread * .6);
				BlockPos pos = BlockPos.containing(at);
				for (BlockPos q : new BlockPos[] {pos, pos.below()}) {
					BlockState st = level.getBlockState(q);
					if (st.getBlock() instanceof BaseFireBlock) {
						level.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
						doused++;
					} else if (st.getBlock() instanceof CampfireBlock && st.getValue(CampfireBlock.LIT)) {
						CampfireBlock.dowse(p, level, q, st);
						level.setBlock(q, st.setValue(CampfireBlock.LIT, false), 3);
						doused++;
					}
				}
			}
		for (int i = 1; i <= 9; i++) {
			Vec3 at = eye.add(look.scale(i * reach / 9)).subtract(0, .3, 0);
			double w = i * .07;
			level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 2, w, w, w, .02);
			level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 1, w, w, w, .01);
		}
		level.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, .5F, 1.4F);
		if (doused > 0)
			level.playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .6F, 1.2F);
		if (pushed == 0 && doused == 0)
			p.displayClientMessage(Component.literal("§7Порив пройшов повз — нікого попереду."), true);
	}

	// ------------------------------------------------------------------ мережа

	public static void register(SimpleChannel channel) {
		channel.messageBuilder(Cast.class, 21, NetworkDirection.PLAY_TO_SERVER).encoder(Cast::encode).decoder(Cast::decode).consumerMainThread(Cast::handle).add();
		channel.messageBuilder(Power.class, 22, NetworkDirection.PLAY_TO_CLIENT).encoder(Power::encode).decoder(Power::decode).consumerMainThread(Power::handle).add();
	}

	public static void requestCast(Adventurer.Spell spell) {
		Quests.CHANNEL.sendToServer(new Cast(spell.ordinal()));
	}

	public record Cast(int spell) {
		static void encode(Cast m, FriendlyByteBuf buf) {
			buf.writeVarInt(m.spell);
		}

		static Cast decode(FriendlyByteBuf buf) {
			return new Cast(buf.readVarInt());
		}

		static void handle(Cast m, Supplier<NetworkEvent.Context> ctx) {
			ServerPlayer p = ctx.get().getSender();
			if (p != null && m.spell >= 0 && m.spell < Adventurer.Spell.values().length)
				cast(p, Adventurer.Spell.values()[m.spell]);
			ctx.get().setPacketHandled(true);
		}
	}

	/** Сервер -> клієнт: поточна сила й відкат (для смужки над хотбаром). */
	public record Power(float power, int cooldown) {
		static void encode(Power m, FriendlyByteBuf buf) {
			buf.writeFloat(m.power);
			buf.writeVarInt(m.cooldown);
		}

		static Power decode(FriendlyByteBuf buf) {
			return new Power(buf.readFloat(), buf.readVarInt());
		}

		static void handle(Power m, Supplier<NetworkEvent.Context> ctx) {
			ClientSpells.power = m.power;
			ClientSpells.cooldownUntil = System.currentTimeMillis() + m.cooldown * 50L;
			ClientSpells.stamp = System.currentTimeMillis();
			ctx.get().setPacketHandled(true);
		}
	}

	/** Клієнтський знімок — простий клас без клієнтських імпортів, щоб сервер його теж вантажив безпечно. */
	public static final class ClientSpells {
		public static float power = MAX_POWER;
		public static long cooldownUntil, stamp;
		public static int selected;

		/** Сила з урахуванням відновлення від останнього пакета (1 за 8 тіків = 2.5/с). */
		public static float now() {
			if (stamp == 0)
				return power;
			return Math.min(MAX_POWER, power + (System.currentTimeMillis() - stamp) / 400F);
		}
	}
}
