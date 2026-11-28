package net.mcreator.mythologyolenchik.client.renderer;

import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.mcreator.mythologyolenchik.settlement.FairHostEntity;
import net.mcreator.mythologyolenchik.client.model.FairHostModel;

public final class FairHostRenderer extends HumanoidMobRenderer<FairHostEntity,FairHostModel> {
    public FairHostRenderer(EntityRendererProvider.Context context){super(context,new FairHostModel(context.bakeLayer(FairHostModel.LAYER)),.45F);}
    @Override public ResourceLocation getTextureLocation(FairHostEntity actor){return new ResourceLocation("mythology_olenchik","textures/entities/fair_host_"+actor.fairRole()+".png");}
}
