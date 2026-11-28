package net.mcreator.mythologyolenchik.client.gui;

import net.mcreator.mythologyolenchik.client.renderer.HutCabinPreview;
import net.mcreator.mythologyolenchik.hut.HutEntity;
import net.mcreator.mythologyolenchik.hut.HutKind;
import net.mcreator.mythologyolenchik.quest.FieldGuide;
import net.mcreator.mythologyolenchik.settlement.MillGuestEntity;
import net.mcreator.mythologyolenchik.settlement.Profession;
import net.mcreator.mythologyolenchik.settlement.SettlerEntity;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

final class JournalPortrait {
    private Object subject;
    private ClientLevel level;
    private int currentPose = -1;
    private LivingEntity model;

    String[] poses(Object entry) {
        if (entry instanceof FieldGuide.People)
            return new String[] {"Мешканець", "Мешканка", "За роботою"};
        if (entry instanceof FieldGuide.Entry creature) {
            return switch (creature.type()) {
                case "hut_witch" -> new String[] {"Господиня", "Відьма", "Зблизька"};
                case "perelesnyk" -> new String[] {"У польоті", "Спуск", "Зблизька"};
                case "mill_guest" -> new String[] {"Стійка", switch (creature.variant()) {
                    case MillGuestEntity.CROW, MillGuestEntity.BROOM, MillGuestEntity.WITCH -> "У польоті";
                    case MillGuestEntity.SHULER -> "За грою";
                    default -> "На гулянці";
                }, "Зблизька"};
                default -> new String[] {"Стійка", "У русі", "Зблизька"};
            };
        }
        return new String[0];
    }

    void render(GuiGraphics g, Object entry, int pose, int center, int bottom, int maxHeight) {
        ClientLevel world = Minecraft.getInstance().level;
        if (world == null) return;
        if (entry != subject || pose != currentPose || world != level) {
            subject = entry;
            currentPose = pose;
            level = world;
            model = create(world, entry, pose);
        }
        if (model == null) return;

        var creature = entry instanceof FieldGuide.Entry species ? species : null;
        boolean spirit = creature == FieldGuide.FIERY;
        boolean walking = pose == 1 && !(entry instanceof FieldGuide.People);
        long ms = Util.getMillis();
        model.tickCount = (int) ((ms / 50) % 24000);
        model.walkAnimation.update(walking ? .52F : 0, .2F);
        boolean hut = model instanceof HutEntity;
        float extent = model.getBbHeight();
        if (model instanceof HutEntity hutModel) {
            HutKind kind = hutModel.kind();
            extent = kind.sizeY() + kind.legHeight();
        }
        float size = maxHeight / Math.max(.65F, extent);
        if (spirit) size *= .48F;
        if (pose == 2 && !hut) size *= 1.28F;
        float facing = switch (pose) {
            case 1 -> -2.55F;
            case 2 -> .18F;
            default -> 1.55F;
        };
        facing += (float) Math.sin(ms / 1200D) * .13F;
        int feet = bottom + (pose == 2 && !hut ? (int) (maxHeight * .12F) : 0);
        if (spirit) {
            feet -= maxHeight / 3;
            model.setDeltaMovement(.2, pose == 1 ? -.18 : 0, 0);
            model.yRotO = 180 + facing * 40;
        }
        model.yBodyRotO = 180 + facing * 20;
        InventoryScreen.renderEntityInInventoryFollowsAngle(g, center, feet, Math.max(3, (int) size),
                facing, hut ? .42F : .29F, model);
    }

    private LivingEntity create(ClientLevel world, Object entry, int pose) {
        var creature = entry instanceof FieldGuide.Entry species ? species : null;
        var key = creature != null ? creature.entityType() : new ResourceLocation(FieldGuide.MOD, "settler");
        var type = ForgeRegistries.ENTITY_TYPES.getValue(key);
        if (type == null || !(type.create(world) instanceof LivingEntity living)) return null;

        CompoundTag appearance = new CompoundTag();
        if (entry instanceof FieldGuide.People people) {
            Profession profession = switch (people.culture()) {
                case HUTSUL, STEP -> Profession.SHEPHERD;
                case PODUNAVYA -> Profession.FISHER;
                case PODILLIA -> Profession.POTTER;
                default -> pose == 1 ? Profession.WEAVER : Profession.FARMER;
            };
            appearance.putInt("Culture", people.culture().ordinal());
            appearance.putBoolean("Female", pose == 1);
            appearance.putInt("Prof", profession.ordinal());
            appearance.putInt("Variant", pose + 1);
        } else if (creature != null) {
            switch (creature.type()) {
                case "mill_guest" -> {
                    int kind = creature.variant();
                    appearance.putInt("Kind", kind);
                    int action = switch (kind) {
                        case MillGuestEntity.CROW, MillGuestEntity.BROOM, MillGuestEntity.WITCH -> MillGuestEntity.FLY;
                        case MillGuestEntity.SHULER -> MillGuestEntity.SHUFFLE;
                        default -> MillGuestEntity.DANCE;
                    };
                    appearance.putInt("Act", pose == 1 ? action : MillGuestEntity.IDLE);
                    appearance.putInt("Wi", pose);
                }
                case "chicken_hut" -> {
                    HutKind kind = HutKind.byId(creature.variant());
                    appearance.putByte("Kind", (byte) kind.ordinal());
                    appearance.put("Pieces", HutCabinPreview.pieces(kind));
                }
                case "hut_witch" -> {
                    appearance.putByte("Variant", (byte) creature.variant());
                    appearance.putBoolean("WitchForm", pose != 0);
                }
                case "fortune_teller", "fair_host" -> {
                    appearance.putInt("FairRole", creature.variant());
                    appearance.putBoolean("Female", creature.variant() == 0 || creature.variant() == 5);
                }
                case "settler" -> appearance.putInt("Variant", 2);
                default -> { }
            }
        }
        if (!appearance.isEmpty()) living.readAdditionalSaveData(appearance);
        if (living instanceof SettlerEntity settler) {
            int action = entry instanceof FieldGuide.People && pose == 2 ? SettlerEntity.WORK
                    : pose == 1 ? SettlerEntity.GREET : SettlerEntity.IDLE;
            settler.poseForJournal(action, creature == FieldGuide.GHOST);
        }
        living.setDeltaMovement(Vec3.ZERO);
        return living;
    }

}
