package dev.echo;

import java.util.Comparator;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.MiningToolItem;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;

/** Use server player interactions for Create automation and construction.
 * These operations never synthesize blocks, drops, tool durability or kinetic speed. */
final class CreateArm {
    private static final Identifier CRANK=new Identifier("create","hand_crank");
    private static final int[] LINE={0,-1,1};
    private BlockPos crank;
    private boolean reverse;

    static int collect(ServerPlayerEntity p,LinkedPowers link) {
        Vec3d eye=p.getEyePos(),look=p.getRotationVec(1);
        var items=p.getServerWorld().getEntitiesByClass(ItemEntity.class,p.getBoundingBox().expand(16),
            item->item.isAlive() && !item.cannotPickup() && p.squaredDistanceTo(item)<=256 && p.canSee(item)
                && look.dotProduct(item.getBoundingBox().getCenter().subtract(eye).normalize())>.86);
        items.sort(Comparator.comparingDouble(i->-look.dotProduct(i.getBoundingBox().getCenter().subtract(eye).normalize())));
        for(var item:items) {
            Vec3d point=item.getBoundingBox().getCenter();
            int before=item.getStack().getCount();
            // Vanilla rechecks ownership, inventory space and pickup events.
            item.onPlayerCollision(p);
            if(!item.isRemoved() && item.getStack().getCount()>=before) continue;
            link.reach=point;
            link.time[1]=12;
            return 0;
        }
        return link.fail(items.isEmpty()?"请瞄准 16 格内可拾取的掉落物":"物品无法拾取 · 请检查归属和背包空间");
    }
    int assist(ServerPlayerEntity p,LinkedPowers link,int rank) {
        if(!p.canModifyBlocks() || p.isUsingItem()) return link.fail("辅助施工需要能正常操作方块");
        if(!(p.raycast(6,1,false) instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK)
            return link.fail("请瞄准 6 格内的手摇曲柄或施工面");
        var w=p.getServerWorld();
        BlockPos pos=hit.getBlockPos();
        if(!allowed(p,w,pos)) return link.fail("目标超出范围或无法操作");
        Block block=w.getBlockState(pos).getBlock();
        if(CRANK.equals(Registries.BLOCK.getId(block))) {
            if(!p.getMainHandStack().isEmpty() || p.isSneaking() && !p.getOffHandStack().isEmpty())
                return link.fail("请主手留空 · 反转曲柄时双手留空并保持潜行");
            if(!interact(p,w,hit)) return link.fail("无法操作手摇曲柄");
            crank=pos.toImmutable();
            reverse=p.isSneaking();
            link.aid=hit.getPos();
            link.time[2]=120+rank*20;
            return 0;
        }
        var tool=p.getMainHandStack();
        if(!p.isSneaking() || !(tool.getItem() instanceof MiningToolItem || tool.getItem() instanceof BlockItem))
            return link.fail("主手留空对准曲柄 · 或潜行并手持工具或方块施工");
        Direction face=hit.getSide();
        Direction across=(face.getAxis().isVertical()?p.getHorizontalFacing():face).rotateYClockwise();
        int done=0;
        for(int step:LINE) {
            if(tool.isEmpty() || tool!=p.getMainHandStack()) break;
            BlockPos base=pos.offset(across,step);
            if(!allowed(p,w,base)) continue;
            var state=w.getBlockState(base);
            if(!state.isOf(block) || state.hasBlockEntity() || state.isReplaceable()) continue;
            Vec3d surface=base.toCenterPos().add(Vec3d.of(face.getVector()).multiply(.499));
            var visible=step==0?hit:trace(p,surface);
            if(visible.getType()!=HitResult.Type.BLOCK || !visible.getBlockPos().equals(base) ||
                visible.getSide()!=face) continue;
            if(tool.getItem() instanceof BlockItem place) {
                var target=base.offset(face);
                if(!allowed(p,w,target) || !w.getBlockState(target).isAir() || place.getBlock() instanceof BlockEntityProvider ||
                    !place.getBlock().getDefaultState().isFullCube(w,target) || !p.canPlaceOn(target,face,tool)) continue;
                if(interact(p,w,visible) && w.getBlockState(target).isOf(place.getBlock())) done++;
            } else if(tool.getItem() instanceof MiningToolItem && state.getHardness(w,base)>=0 &&
                    tool.isSuitableFor(state) && p.canHarvest(state) &&
                    AttackBlockCallback.EVENT.invoker().interact(p,w,Hand.MAIN_HAND,base,face)==ActionResult.PASS &&
                    p.interactionManager.tryBreakBlock(base)) done++;
        }
        if(done==0) return link.fail("没有可施工的位置 · 请检查工具、方块和权限");
        crank=null;
        link.aid=hit.getPos();
        link.time[2]=16;
        Echo.say(p,"机械臂完成施工 · "+done+" 个方块");
        return 0;
    }
    void tick(ServerPlayerEntity p,LinkedPowers link) {
        if(crank==null || link.time[2]%8!=0) return;
        var world=p.getServerWorld();
        if(p.canModifyBlocks() && !p.isUsingItem() && p.isSneaking()==reverse && p.getMainHandStack().isEmpty() &&
           (!reverse || p.getOffHandStack().isEmpty()) && allowed(p,world,crank) &&
           CRANK.equals(Registries.BLOCK.getId(world.getBlockState(crank).getBlock()))) {
            var hit=trace(p,crank.toCenterPos());
            if(hit.getType()==HitResult.Type.BLOCK && hit.getBlockPos().equals(crank) && interact(p,world,hit)) return;
        }
        link.time[2]=0;
        link.aid=null;
        crank=null;
        Echo.say(p,"已停止转动曲柄");
    }
    private static boolean interact(ServerPlayerEntity p,ServerWorld world,BlockHitResult hit) {
        return p.interactionManager.interactBlock(p,world,p.getMainHandStack(),Hand.MAIN_HAND,hit).isAccepted();
    }
    private static boolean allowed(ServerPlayerEntity p,ServerWorld w,BlockPos pos) {
        return w.isInBuildLimit(pos) && w.getWorldBorder().contains(pos) && p.getEyePos().squaredDistanceTo(pos.toCenterPos())<=36 &&
            w.getChunkManager().isChunkLoaded(pos.getX()>>4,pos.getZ()>>4) && w.canPlayerModifyAt(p,pos);
    }
    private static BlockHitResult trace(ServerPlayerEntity p,Vec3d end) {
        return p.getWorld().raycast(new RaycastContext(p.getEyePos(),end,RaycastContext.ShapeType.OUTLINE,
            RaycastContext.FluidHandling.NONE,p));
    }
}
