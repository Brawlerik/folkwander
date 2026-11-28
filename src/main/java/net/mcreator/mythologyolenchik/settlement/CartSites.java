package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.phys.Vec3;

/** The ground under the wheels, the wagon body and the entire team must be clear, not the treetop heightmap. */
final class CartSites {
    static Vec3 find(ServerLevel level,double x,double z,float yaw,boolean covered,int radius) {
        return find(level,x,z,yaw,covered,radius,false,null);
    }
    /** avoid — місце не може займати інший віз (крім self): вози не стають один в одному. */
    static Vec3 find(ServerLevel level,double x,double z,float yaw,boolean covered,int radius,boolean avoid,net.minecraft.world.entity.Entity self) {
        for(int r=0;r<=radius;r+=2)for(int dx=-r;dx<=r;dx+=2)for(int dz=-r;dz<=r;dz+=2) {
            if(r>0&&Math.max(Math.abs(dx),Math.abs(dz))!=r)continue;
            int px=(int)Math.floor(x+dx),pz=(int)Math.floor(z+dz);
            if(!level.hasChunkAt(new BlockPos(px,0,pz)))continue;
            double y=Trees.ground(level,px,pz)+1;
            if(clear(level,px+.5,y,pz+.5,yaw,covered)&&(!avoid||!occupied(level,px+.5,y,pz+.5,yaw,covered,self)))return new Vec3(px+.5,y,pz+.5);
        }
        return null;
    }
    static boolean clear(ServerLevel level,double x,double y,double z,float yaw,boolean covered) {
        Vec3 forward=Vec3.directionFromRotation(0,yaw),side=new Vec3(-forward.z,0,forward.x);
        for(double along=covered?-3.3:-1.4;along<=(covered?6.0:4.0);along+=.8)
            for(double across=-1.35;across<=1.36;across+=.9) {
                BlockPos p=BlockPos.containing(x+forward.x*along+side.x*across,0,z+forward.z*along+side.z*across);
                if(!level.isPositionEntityTicking(p))return false;
                int ground=Trees.ground(level,p.getX(),p.getZ());
                var state=level.getBlockState(p.atY(ground));
                if(Math.abs(ground+1-y)>1.1||!state.getFluidState().isEmpty()||state.is(BlockTags.LOGS)||state.is(BlockTags.LEAVES))return false;
                for(int h=0;h<(covered?4:3);h++) {
                    BlockPos q=p.atY((int)Math.floor(y)+h);var block=level.getBlockState(q);
                    if(!block.getFluidState().isEmpty()||!block.getCollisionShape(level,q).isEmpty())return false;
                }
            }
        return true;
    }
    /** Чи стоїть уже поруч інший віз: кибитка з кіньми займає кроків дев'ять, тож центри — не ближче шести. */
    static boolean occupied(ServerLevel level,double x,double y,double z,float yaw,boolean covered,net.minecraft.world.entity.Entity self) {
        Vec3 forward=Vec3.directionFromRotation(0,yaw);
        double reach=covered?6.5:4.5, cx=x+forward.x*(covered?1.3:1.3), cz=z+forward.z*(covered?1.3:1.3);
        for(CartEntity other:level.getEntitiesOfClass(CartEntity.class,new net.minecraft.world.phys.AABB(cx-reach-4,y-3,cz-reach-4,cx+reach+4,y+4,cz+reach+4),c->c!=self&&c.isAlive())) {
            Vec3 of=Vec3.directionFromRotation(0,other.getYRot());
            double ox=other.getX()+of.x*1.3, oz=other.getZ()+of.z*1.3;
            // відстань між серединами (віз + упряж), з поправкою на те, що стоять уздовж чи пліч-о-пліч
            double dx=ox-cx, dz=oz-cz, along=Math.abs(dx*forward.x+dz*forward.z), across=Math.abs(-dx*forward.z+dz*forward.x);
            if(along<(covered?9.0:6.0)&&across<3.2)return true;
            if(dx*dx+dz*dz<reach*reach*0.6)return true;
        }
        return false;
    }
    private CartSites() {}
}
