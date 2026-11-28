package net.mcreator.mythologyolenchik.settlement;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Третя ніч. Хома читає в колі; слуги гасять свічки, стирають крейду й повертають йому голову; панночка кличе знайомими
 * голосами. Вій входить, і далі — цикли: слуги піднімають повіки (є час сховатися за стовп, у нішу чи за перегородку),
 * погляд кам'янить усіх, кого бачить, потім одна з чотирьох атак: важкий крок, поклик із темряви, руйнування укриття,
 * подвійний погляд. Сили Хоми тануть від згаслих свічок, розірваного кола й погляду. Порятунок — заслона (полагоджений
 * ворот) і службовий хід, угода — давній лист, показаний Вієві з піднятими повіками; інакше треті півні не встигнуть.
 */
final class ViyFight {
	static final int ENTRANCE = 16, FIRST = 24, CYCLE = 24, LAST = 156;
	static final int STEP = 0, CALL = 1, COVER = 2, DOUBLE = 3;
	private static final String[] SERVANTS = {"Snuffer", "Scraper", "Turner"};
	private static final String[] LIDS = {"LidLeft", "LidRight"};
	private static final String[] CALLS = {"Ходи сюди, за двері: тут вихід, я тебе виведу!", "Загаси свічку, бо Він іде на світло!",
			"Я тут, біля дзвіниці. Мені страшно — вийди до мене!", "Хома вже втік через вікно. Чого ти стоїш?"};

	private ViyFight() {
	}

	// ================================================================== фази

	static int phase(int t) {
		if (t < ENTRANCE)
			return -1;
		if (t < FIRST)
			return ViyActorEntity.WALK;
		if (t >= LAST - 4)
			return ViyActorEntity.RETREAT;
		int beat = (t - FIRST) % CYCLE;
		if (beat < 4)
			return ViyActorEntity.LIFT;
		if (beat < 9)
			return ViyActorEntity.GAZE;
		if (beat < 12)
			return ViyActorEntity.IDLE;
		if (attack(t) == DOUBLE)
			return beat < 14 ? ViyActorEntity.LIFT : beat < 18 ? ViyActorEntity.GAZE : ViyActorEntity.IDLE;
		return beat < 15 ? ViyActorEntity.WINDUP : beat == 15 ? ViyActorEntity.SLAM : ViyActorEntity.IDLE;
	}

	static int attack(int t) {
		int cycle = (t - FIRST) / CYCLE;
		return cycle < 1 ? STEP : (cycle - 1) % 4 == 3 ? DOUBLE : (cycle - 1) % 4;
	}

	static boolean lidsRaised(int t) {
		int p = phase(t);
		return p == ViyActorEntity.LIFT || p == ViyActorEntity.GAZE;
	}

	// ================================================================== такт (раз на секунду)

	/** Повертає фінал (ViyStory.RESCUE/PACT/TRAGEDY) або 0, поки ніч триває. */
	static int tick(ServerLevel level, Settlement village, Building church, CompoundTag state, SettlerEntity khoma, List<ServerPlayer> witnesses, int t) {
		if (state.getInt("Resolved") > 0)
			return state.getInt("Resolved");
		Vec3 ring = Vec3.atBottomCenterOf(ViyChurch.ring(church));
		Vec3 inward = Vec3.atLowerCornerOf(ViyChurch.inward(church).getNormal());
		if (t == 1) {
			state.putInt("Sila", 100);
			khoma.say("Третя ніч. Коло не переступай, що б не почулося.");
		}
		int sila = state.getInt("Sila");
		// ---- прихід Вія
		if (t == ENTRANCE - 3) {
			level.playSound(null, ViyChurch.entrance(church), GraveContent.viyRumble, SoundSource.HOSTILE, 2F, 1F);
			tell(witnesses, "§4Земля гуде. Двері церкви розчахнулися.");
			door(level, church.door(), true);
			khoma.say("Ведуть... Ведуть Вія!");
		}
		int phase = phase(t);
		Vec3 entrance = Vec3.atBottomCenterOf(ViyChurch.entrance(church)), stand = Vec3.atBottomCenterOf(ViyChurch.viyStand(church));
		Vec3 viyAt = t < FIRST ? entrance.lerp(stand, Math.max(0, (t - ENTRANCE) / (double) (FIRST - ENTRANCE))) : phase == ViyActorEntity.RETREAT
				? stand.lerp(entrance, Math.min(1, (t - (LAST - 4)) / 4.0)) : stand;
		ViyActorEntity viy = null;
		if (phase >= 0) {
			viy = figure(level, state, "Boss", ViyActorEntity.VIY, 0, phase, viyAt, yaw(inward));
			if (phase == ViyActorEntity.WALK && t % 2 == 0)
				level.playSound(null, BlockPos.containing(viyAt), GraveContent.viyStep, SoundSource.HOSTILE, 2F, 1F);
			lids(level, state, phase, viyAt, inward, t);
		}
		// ---- слуги
		servants(level, church, state, khoma, ring, inward, t);
		// ---- погляд
		if (phase == ViyActorEntity.LIFT && phase(t - 1) != ViyActorEntity.LIFT) {
			level.playSound(null, BlockPos.containing(viyAt), GraveContent.viyVoice, SoundSource.HOSTILE, 2.5F, 1F);
			tell(witnesses, attack(t) == DOUBLE && (t - FIRST) % CYCLE >= 12 ? "§4Повіки знову злітають! Ховайся!" : "§4«Підніміть мені повіки!» Сховайся за стовп, у нішу чи за перегородку!");
		}
		if (phase == ViyActorEntity.GAZE && viy != null) {
			if (phase(t - 1) != ViyActorEntity.GAZE)
				level.playSound(null, BlockPos.containing(viyAt), GraveContent.viyLids, SoundSource.HOSTILE, 2F, 1F);
			Vec3 eye = viyAt.add(0, 2.2, 0).add(inward.scale(.8));
			level.sendParticles(ParticleTypes.ASH, eye.x, eye.y, eye.z, 16, .4, .1, .4, .02);
			CompoundTag stone = state.getCompound("Stone");
			for (ServerPlayer p : witnesses) {
				String key = p.getUUID().toString();
				int s = stone.getInt(key);
				if (sees(level, viy, eye, inward, p.getEyePosition())) {
					s += 24;
					p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, Math.min(4, s / 25)));
					p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 50, 0));
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), p.getX(), p.getY() + 1, p.getZ(), 10, .25, .5, .25, .05);
					if (s >= 100) {
						p.displayClientMessage(Component.literal("§8Погляд Вія обернув тебе на камінь."), false);
						p.hurt(level.damageSources().magic(), 1000);
						s = 0;
					} else
						p.displayClientMessage(Component.literal("§7Ти кам'янієш: " + s + "%"), true);
				} else
					s = Math.max(0, s - 20);
				stone.putInt(key, s);
			}
			state.put("Stone", stone);
			if (state.getBoolean("Turned") && sees(level, viy, eye, inward, khoma.getEyePosition())) {
				sila -= 12;
				level.sendParticles(ParticleTypes.SQUID_INK, khoma.getX(), khoma.getY() + 1.4, khoma.getZ(), 6, .2, .3, .2, .02);
				if (t % 2 == 0)
					khoma.say("Він бачить мене!");
			}
		} else if (phase != ViyActorEntity.GAZE) {
			CompoundTag stone = state.getCompound("Stone");
			for (String key : stone.getAllKeys())
				stone.putInt(key, Math.max(0, stone.getInt(key) - 20));
		}
		// ---- атаки
		if (t >= FIRST && phase != ViyActorEntity.RETREAT)
			attacks(level, church, state, khoma, witnesses, viyAt, inward, t);
		// ---- панночка кличе знайомими голосами
		if (t % 13 == 5 && t > 4)
			call(level, village, state, witnesses);
		// ---- сили Хоми
		int unlit = 0;
		for (int i = 0; i < ViyChurch.CANDLES.length; i++) {
			BlockState c = level.getBlockState(ViyChurch.candle(church, i));
			if (!(c.getBlock() instanceof AbstractCandleBlock) || !c.getValue(AbstractCandleBlock.LIT))
				unlit++;
		}
		sila -= unlit;
		if (unlit == ViyChurch.CANDLES.length && t % 6 == 0)
			tell(witnesses, "§6Усі свічки згасли — Хома читає наосліп. Запали їх кресалом!");
		if (state.getBoolean("Broken"))
			sila -= 2;
		if (state.getBoolean("Lured"))
			sila -= 2;
		if (witnesses.stream().noneMatch(p -> p.position().distanceTo(ring) < 15)) {
			sila -= 2;
			if (t % 8 == 0)
				khoma.say("Де ти? Не лишай мене самого!");
		}
		state.putInt("Sila", Math.max(0, sila));
		if (t % 4 == 0 || sila < 30)
			for (ServerPlayer p : witnesses)
				if (state.getCompound("Stone").getInt(p.getUUID().toString()) == 0)
					p.displayClientMessage(Component.literal("§eСили Хоми: " + bar(sila)), true);
		// ---- порятунок через службовий хід
		if (state.getBoolean("Sealed")) {
			BlockPos door = ViyChurch.serviceDoor(church);
			if (state.getBoolean("DoorOpen") && khoma.blockPosition().closerThan(door, 2.6))
				return resolve(state, ViyStory.RESCUE);
		}
		if (sila <= 0) {
			khoma.say("Не можу... не можу більше...");
			return resolve(state, ViyStory.TRAGEDY);
		}
		if (t >= LAST) {
			tell(witnesses, "§4Треті півні не встигли. Останній погляд упав на Хому.");
			return resolve(state, ViyStory.TRAGEDY);
		}
		return 0;
	}

	private static int resolve(CompoundTag state, int outcome) {
		state.putInt("Resolved", outcome);
		return outcome;
	}

	private static String bar(int sila) {
		int n = Math.max(0, Math.min(10, (sila + 9) / 10));
		return (sila > 50 ? "§a" : sila > 25 ? "§6" : "§c") + "█".repeat(n) + "§8" + "█".repeat(10 - n) + " §7" + sila;
	}

	// ================================================================== повіки й погляд

	private static void lids(ServerLevel level, CompoundTag state, int phase, Vec3 viyAt, Vec3 inward, int t) {
		Vec3 side = new Vec3(inward.z, 0, -inward.x);
		boolean lifting = phase == ViyActorEntity.LIFT || phase == ViyActorEntity.GAZE;
		int cycle = t < FIRST ? -1 : (t - FIRST) / CYCLE;
		for (int i = 0; i < 2; i++) {
			String key = LIDS[i];
			if (state.getInt("Gone" + key) == cycle + 1)
				continue; // збитий слуга повернеться наступного циклу
			Vec3 pos = viyAt.add(side.scale((i == 0 ? -1 : 1) * (lifting ? 1.05 : 1.7))).add(inward.scale(lifting ? .95 : .2));
			ViyActorEntity a = figure(level, state, key, ViyActorEntity.SERVANT, ViyActorEntity.BEARER, lifting ? ViyActorEntity.LIFT : phase, pos,
					lifting ? yaw(viyAt.add(inward.scale(.7)).subtract(pos)) : yaw(inward));
			if (a != null && !state.getCompound("HP").contains(key))
				hp(state, key, 4);
		}
	}

	static boolean sees(ServerLevel level, Entity source, Vec3 eye, Vec3 direction, Vec3 target) {
		Vec3 line = target.subtract(eye);
		return line.lengthSqr() < 20 * 20 && direction.normalize().dot(line.normalize()) > .25
				&& level.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source)).getType() == HitResult.Type.MISS;
	}

	// ================================================================== атаки

	private static void attacks(ServerLevel level, Building church, CompoundTag state, SettlerEntity khoma, List<ServerPlayer> players, Vec3 viyAt, Vec3 inward, int t) {
		int beat = (t - FIRST) % CYCLE, kind = attack(t);
		if (kind == STEP) {
			if (beat == 12) {
				CompoundTag zones = new CompoundTag();
				int i = 0;
				for (ServerPlayer p : players)
					if (p.position().distanceTo(viyAt) < 16 && i < 3)
						zones.putLong("Z" + i++, p.blockPosition().asLong());
				if (i == 0)
					zones.putLong("Z0", ViyChurch.ring(church).relative(ViyChurch.inward(church).getOpposite(), 3).asLong());
				state.put("Zones", zones);
				level.playSound(null, BlockPos.containing(viyAt), GraveContent.viyStep, SoundSource.HOSTILE, 2F, .8F);
				tell(players, "§cВій заносить ногу. Тікай із позначеного місця!");
			}
			if (beat >= 12 && beat < 15)
				for (String k : state.getCompound("Zones").getAllKeys()) {
					BlockPos z = BlockPos.of(state.getCompound("Zones").getLong(k));
					level.sendParticles(ParticleTypes.ANGRY_VILLAGER, z.getX() + .5, z.getY() + .15, z.getZ() + .5, 14, 1.1, .05, 1.1, 0);
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), z.getX() + .5, z.getY() + .1, z.getZ() + .5, 8, 1, 0, 1, 0);
				}
			if (beat == 15) {
				for (String k : state.getCompound("Zones").getAllKeys())
					slam(level, BlockPos.of(state.getCompound("Zones").getLong(k)), 6);
				state.remove("Zones");
			}
		} else if (kind == CALL) {
			if (beat == 12) {
				level.playSound(null, ViyChurch.entrance(church), GraveContent.viyCall, SoundSource.HOSTILE, 2F, 1F);
				state.putBoolean("Lured", true);
				state.putInt("Hold", 0);
				khoma.say("Хто кличе мене?.. Іду, іду...");
				khoma.replanNow();
				tell(players, "§cГолос із темряви вабить Хому до дверей. Стань поруч і втримай його!");
			}
			if (state.getBoolean("Lured")) {
				boolean held = players.stream().anyMatch(p -> p.distanceTo(khoma) < 1.9);
				int hold = state.getInt("Hold") + (held ? 1 : 0);
				state.putInt("Hold", hold);
				BlockPos k = khoma.blockPosition();
				boolean far = k.distSqr(ViyChurch.ring(church)) > 16;
				if (hold >= 3) {
					state.putBoolean("Lured", false);
					khoma.say("Ох... Дякую. Я вже йшов до нього.");
					khoma.replanNow();
				} else if (far || beat >= 22) {
					state.putBoolean("Lured", false);
					state.putInt("Sila", state.getInt("Sila") - 25);
					khoma.say("Він дихнув на мене холодом!..");
					khoma.replanNow();
				}
			}
		} else if (kind == COVER) {
			if (beat == 12) {
				int pick = -1;
				double best = 99;
				for (int i = 0; i < ViyChurch.PARTITIONS.length; i++) {
					BlockPos c = ViyChurch.partitionCenter(church, i);
					if (level.isEmptyBlock(c))
						continue;
					for (ServerPlayer p : players) {
						double d = p.position().distanceTo(Vec3.atCenterOf(c));
						if (d < best) {
							best = d;
							pick = i;
						}
					}
				}
				state.putInt("Cover", pick);
				level.playSound(null, BlockPos.containing(viyAt), GraveContent.viyVoice, SoundSource.HOSTILE, 1.6F, .8F);
				tell(players, pick < 0 ? "§cВій шукає, де ти сховався." : "§cВій указує на перегородку клиросу. Відійди від неї!");
			}
			int pick = state.getInt("Cover");
			if (beat >= 12 && beat < 15 && pick >= 0) {
				BlockPos c = ViyChurch.partitionCenter(church, pick);
				level.sendParticles(ParticleTypes.SMOKE, c.getX() + 1, c.getY() + 1.5, c.getZ() + .5, 10, .8, .4, .2, .01);
			}
			if (beat == 15) {
				if (pick >= 0) {
					BlockPos c = ViyChurch.partitionCenter(church, pick);
					ViyChurch.partition(level, church, pick, false);
					state.putBoolean("Broke" + pick, true);
					slam(level, c, 4);
				} else
					for (ServerPlayer p : players)
						slam(level, p.blockPosition(), 4);
			}
		}
	}

	private static void slam(ServerLevel level, BlockPos impact, float damage) {
		level.playSound(null, impact, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, .6F, .6F);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CRACKED_STONE_BRICKS.defaultBlockState()),
				impact.getX() + .5, impact.getY() + .35, impact.getZ() + .5, 40, 1.1, .2, 1.1, .12);
		Vec3 c = Vec3.atBottomCenterOf(impact);
		for (ServerPlayer p : level.players())
			if (p.distanceToSqr(c) < 2.3 * 2.3 && !p.isSpectator()) {
				p.hurt(level.damageSources().magic(), damage);
				p.knockback(.7, c.x - p.getX(), c.z - p.getZ());
			}
	}

	private static void call(ServerLevel level, Settlement village, CompoundTag state, List<ServerPlayer> players) {
		List<SettlementData.Resident> alive = village.residents.stream().filter(r -> !r.dead && !r.child && r.name != null && !r.name.isEmpty()
				&& !(state.hasUUID("Khoma") && state.getUUID("Khoma").equals(r.uuid))).toList();
		if (players.isEmpty())
			return;
		String who = alive.isEmpty() ? "сотника" : alive.get(level.random.nextInt(alive.size())).name;
		String line = CALLS[level.random.nextInt(CALLS.length)];
		level.playSound(null, BlockPos.containing(players.get(0).position()), GraveContent.viyCall, SoundSource.HOSTILE, .7F, 1.25F);
		for (ServerPlayer p : players)
			p.sendSystemMessage(Component.literal("§7Знайомий голос (" + who + "): «" + line + "»"));
	}

	// ================================================================== слуги

	private static void servants(ServerLevel level, Building church, CompoundTag state, SettlerEntity khoma, Vec3 ring, Vec3 inward, int t) {
		int[] arrive = {8, 12, FIRST + CYCLE};
		Vec3 door = Vec3.atBottomCenterOf(ViyChurch.entrance(church));
		for (int i = 0; i < SERVANTS.length; i++) {
			String key = SERVANTS[i];
			if (t < arrive[i] || t >= LAST - 4) {
				discard(level, state, key);
				continue;
			}
			if (state.contains("Dead" + key) && t - state.getInt("Dead" + key) < 14)
				continue;
			Entity known = state.hasUUID(key) ? level.getEntity(state.getUUID(key)) : null;
			Vec3 at = known != null ? known.position() : door;
			if (known == null) {
				state.remove("Dead" + key);
				hp(state, key, 3);
			}
			Vec3 target;
			int act = ViyActorEntity.WALK;
			switch (i) {
				case 0 -> { // гасильник: до найближчої запаленої свічки
					BlockPos best = null;
					for (int c = 0; c < ViyChurch.CANDLES.length; c++) {
						BlockPos p = ViyChurch.candle(church, c);
						BlockState st = level.getBlockState(p);
						if (st.getBlock() instanceof AbstractCandleBlock && st.getValue(AbstractCandleBlock.LIT)
								&& (best == null || Vec3.atCenterOf(p).distanceTo(at) < Vec3.atCenterOf(best).distanceTo(at)))
							best = p;
					}
					target = best == null ? ring.add(inward.scale(-3.2)) : Vec3.atBottomCenterOf(best).add(at.subtract(Vec3.atBottomCenterOf(best)).normalize().scale(.6));
					if (best != null && at.distanceTo(Vec3.atBottomCenterOf(best)) < 1.3) {
						act = ViyActorEntity.WINDUP;
						int n = state.getInt("Snuff") + 1;
						state.putInt("Snuff", n);
						if (n >= 2) {
							state.putInt("Snuff", 0);
							BlockState st = level.getBlockState(best);
							level.setBlockAndUpdate(best, st.setValue(AbstractCandleBlock.LIT, false));
							level.playSound(null, best, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .9F, .7F);
							khoma.say("Свічка згасла!");
						}
					}
				}
				case 1 -> { // стирач крейди: до краю кола з боку дверей
					target = ring.add(inward.scale(-2.4));
					if (at.distanceTo(target) < 1.1) {
						act = ViyActorEntity.WINDUP;
						level.sendParticles(ParticleTypes.WHITE_ASH, target.x, target.y + .1, target.z, 12, .4, .02, .4, 0);
						int n = state.getInt("Scrape") + 1;
						state.putInt("Scrape", n);
						if (n == 3 && !state.getBoolean("Broken")) {
							state.putBoolean("Broken", true);
							khoma.say("Коло! Він стер коло!");
						}
					}
				}
				default -> { // повертач голови: лише крізь розірване коло
					if (state.getBoolean("Broken")) {
						target = khoma.position().add(inward.scale(.8));
						if (at.distanceTo(khoma.position()) < 1.5) {
							act = ViyActorEntity.LIFT;
							if (!state.getBoolean("Turned")) {
								state.putBoolean("Turned", true);
								khoma.say("Пусти! Він повертає мені голову до Нього!");
							}
						}
					} else {
						double a = t * .45;
						target = ring.add(Math.cos(a) * 3.4, 0, Math.sin(a) * 3.4);
						state.putBoolean("Turned", false);
					}
				}
			}
			Vec3 step = target.subtract(at);
			double len = step.length();
			Vec3 next = len < 1.4 ? target : at.add(step.scale(1.4 / len));
			figure(level, state, key, ViyActorEntity.SERVANT, i, act, next, yaw(len < .05 ? inward : step));
		}
		if (state.contains("RestoreAt") && t >= state.getInt("RestoreAt")) {
			state.remove("RestoreAt");
			state.putBoolean("Broken", false);
			state.putInt("Scrape", 0);
			khoma.say("Обвів коло наново. Тримаймося.");
		}
	}

	private static void hp(CompoundTag state, String key, int hp) {
		CompoundTag t = state.getCompound("HP");
		t.putInt(key, hp);
		state.put("HP", t);
	}

	private static void discard(ServerLevel level, CompoundTag state, String key) {
		if (state.hasUUID(key)) {
			Entity e = level.getEntity(state.getUUID(key));
			if (e != null)
				e.discard();
			state.remove(key);
		}
	}

	/** Гравець ударив фігуру сцени. */
	static void struck(ViyActorEntity actor, ServerPlayer player) {
		ServerLevel level = player.serverLevel();
		SettlementData data = SettlementData.get(level);
		CompoundTag state = ViyStory.nightState(data);
		if (state == null)
			return;
		if (actor.role() == ViyActorEntity.VIY) {
			player.displayClientMessage(Component.literal("Удар відскочив, наче від сирої землі."), true);
			return;
		}
		for (String key : new String[] {SERVANTS[0], SERVANTS[1], SERVANTS[2], LIDS[0], LIDS[1], "Intruder"}) {
			if (!state.hasUUID(key) || !state.getUUID(key).equals(actor.getUUID()))
				continue;
			CompoundTag hp = state.getCompound("HP");
			int left = hp.getInt(key) - 1;
			level.sendParticles(ParticleTypes.SMOKE, actor.getX(), actor.getY() + .8, actor.getZ(), 6, .2, .3, .2, .02);
			level.playSound(null, actor.blockPosition(), SoundEvents.WOOD_HIT, SoundSource.HOSTILE, 1F, .6F);
			if (left > 0) {
				hp.putInt(key, left);
				state.put("HP", hp);
				return;
			}
			hp.remove(key);
			state.put("HP", hp);
			actor.discard();
			state.remove(key);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, actor.getX(), actor.getY() + .6, actor.getZ(), 20, .3, .4, .3, .03);
			int t = state.getInt("Seconds");
			if (key.startsWith("Lid")) {
				state.putInt("Gone" + key, (t - FIRST) / CYCLE + 1);
				player.displayClientMessage(Component.literal("Слуга розсипався землею — одна повіка впала."), true);
			} else {
				state.putInt("Dead" + key, t);
				if (key.equals("Scraper"))
					state.putInt("RestoreAt", t + 4);
				if (key.equals("Turner"))
					state.putBoolean("Turned", false);
				player.displayClientMessage(Component.literal("Слуга розсипався сирою землею."), true);
			}
			data.changed();
			return;
		}
	}

	/** ПКМ по фігурі: угода — показати Вієві давній лист, поки повіки підняті. */
	static void touched(ViyActorEntity actor, ServerPlayer player) {
		SettlementData data = SettlementData.get(player.serverLevel());
		CompoundTag state = ViyStory.fightState(data);
		if (state == null || actor.role() != ViyActorEntity.VIY)
			return;
		int t = state.getInt("Seconds");
		if (!ViyCatacombs.holds(player, ViyCatacombs.CONTRACT)) {
			player.displayClientMessage(Component.literal("Від нього тягне вогкою землею. Без чого прийшов?"), true);
			return;
		}
		if (!lidsRaised(t)) {
			player.displayClientMessage(Component.literal("Повіки опущені — Він не побачить листа."), true);
			return;
		}
		state.putInt("Resolved", ViyStory.PACT);
		state.putUUID("PactBy", player.getUUID());
		ItemStackHelper.consume(player, ViyCatacombs.CONTRACT);
		player.serverLevel().playSound(null, actor.blockPosition(), GraveContent.viyVoice, SoundSource.HOSTILE, 2F, .7F);
		player.sendSystemMessage(Component.literal("§5Залізні повіки повільно опустилися. «Тиша», — прогуло з-під підлоги."));
		data.changed();
	}

	/** Ворот заслони під час третьої ночі. */
	static boolean winch(ServerPlayer player, Building church, CompoundTag state, SettlementData data) {
		if (state.getBoolean("Sealed"))
			return true;
		ServerLevel level = player.serverLevel();
		if (!ViyChurch.shutter(level, church, true)) {
			player.displayClientMessage(Component.literal("Щось застрягло в пазах заслони."), true);
			return true;
		}
		state.putBoolean("Sealed", true);
		level.playSound(null, ViyChurch.mechanism(church), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 2F, .5F);
		level.playSound(null, ViyChurch.mechanism(church), SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.5F, .6F);
		tell(level.players().stream().filter(p -> p.distanceToSqr(Vec3.atCenterOf(ViyChurch.ring(church))) < 400).toList(),
				"§bЗалізна заслона впала між Вієм і колом! Відчини паламарські двері за престолом — Хома вийде службовим ходом.");
		data.changed();
		return true;
	}

	// ================================================================== фігури

	static @Nullable ViyActorEntity figure(ServerLevel level, CompoundTag state, String key, int role, int kind, int phase, Vec3 at, float yaw) {
		Entity known = state.hasUUID(key) ? level.getEntity(state.getUUID(key)) : null;
		if (known instanceof ViyActorEntity f && f.isAlive()) {
			f.kind(kind);
			f.direct(role, phase, at, yaw);
			return f;
		}
		ViyActorEntity actor = SettlementContent.viyActor.create(level);
		if (actor == null)
			return null;
		actor.kind(kind);
		actor.direct(role, phase, at, yaw);
		if (!level.addFreshEntity(actor))
			return null;
		state.putUUID(key, actor.getUUID());
		return actor;
	}

	static void clear(ServerLevel level, CompoundTag state) {
		for (String key : List.of("Boss", SERVANTS[0], SERVANTS[1], SERVANTS[2], LIDS[0], LIDS[1], "Intruder"))
			discard(level, state, key);
		for (String k : List.of("HP", "Zones", "Stone", "Broken", "Turned", "Lured", "Hold", "Snuff", "Scrape", "RestoreAt", "Cover", "Resolved", "Sealed", "DoorOpen"))
			state.remove(k);
		for (String k : List.copyOf(state.getAllKeys()))
			if (k.startsWith("Dead") || k.startsWith("Gone"))
				state.remove(k);
	}

	static float yaw(Vec3 v) { return (float) (Math.toDegrees(Math.atan2(v.z, v.x)) - 90); }

	static void door(ServerLevel level, BlockPos at, boolean open) {
		for (BlockPos p : new BlockPos[] {at, at.above(), at.below()}) {
			BlockState st = level.getBlockState(p);
			if (st.getBlock() instanceof DoorBlock && st.getValue(DoorBlock.OPEN) != open)
				level.setBlock(p, st.setValue(DoorBlock.OPEN, open), 10);
		}
		level.playSound(null, at, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1F, .7F);
	}

	static void tell(List<ServerPlayer> players, String text) {
		for (ServerPlayer p : players)
			p.displayClientMessage(Component.literal(text), true);
	}

	/** Дрібниці з предметами. */
	static final class ItemStackHelper {
		static void consume(ServerPlayer p, String title) {
			for (net.minecraft.world.item.ItemStack s : new net.minecraft.world.item.ItemStack[] {p.getMainHandItem(), p.getOffhandItem()})
				if (s.is(net.minecraft.world.item.Items.WRITTEN_BOOK) && s.hasTag() && title.equals(s.getTag().getString("title"))) {
					s.shrink(1);
					return;
				}
		}
	}
}
