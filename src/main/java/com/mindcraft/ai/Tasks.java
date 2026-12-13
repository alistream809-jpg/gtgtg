package com.mindcraft.ai;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Task queue entries. tick() returns true when done, throws IllegalStateException to fail (queue is cleared and the owner is told). */
public final class Tasks {
    public static abstract class Task {
        public int age; public int limit = 6000;
        public abstract boolean tick(AiNpcEntity n);
        public abstract String describe();
    }

    public static class CollectTask extends Task {
        final String kind; final int target; int got, mine, searchCd, fails, stuck; BlockPos goal; final Set<BlockPos> bad = new HashSet<>();
        public CollectTask(String kind, int target) { this.kind = kind; this.target = target; limit = 12000; }
        public String describe() { return "collecting " + kind + " (" + got + "/" + target + ")"; }
        boolean stone() { return kind.equals("cobblestone"); }
        boolean valid(BlockState s) { return stone() ? (s.is(Blocks.STONE) || s.is(Blocks.COBBLESTONE)) : s.is(BlockTags.LOGS); }
        boolean matches(ItemStack s) { return stone() ? s.is(Items.COBBLESTONE) : s.is(ItemTags.LOGS); }

        public boolean tick(AiNpcEntity n) {
            if (got >= target) return true;
            ServerLevel lvl = (ServerLevel) n.level();
            if (stone() && !n.hasTool("pickaxe")) throw new IllegalStateException("I have no pickaxe");
            n.equipFor(stone() ? "pickaxe" : "axe");
            if (goal != null && !valid(lvl.getBlockState(goal))) goal = null;
            if (goal == null) {
                if (searchCd-- > 0) return false;
                searchCd = 20;
                goal = find(n, lvl);
                if (goal == null) {
                    if (++fails > 15) throw new IllegalStateException("no " + kind + " found nearby");
                    Vec3 v = DefaultRandomPos.getPos(n, 12, 6);
                    if (v != null) n.getNavigation().moveTo(v.x, v.y, v.z, 1.0);
                    return false;
                }
                fails = 0; mine = 0; stuck = 0;
            }
            double d = n.distanceToSqr(Vec3.atCenterOf(goal));
            if (d > 20) {
                if (n.tickCount % 10 == 0 || n.getNavigation().isDone()) {
                    boolean ok = n.getNavigation().moveTo(goal.getX() + .5, goal.getY(), goal.getZ() + .5, 1.0);
                    if (!ok || (n.getNavigation().isDone() && ++stuck > 6)) { bad.add(goal); goal = null; }
                }
                return false;
            }
            n.getNavigation().stop();
            n.getLookControl().setLookAt(goal.getX() + .5, goal.getY() + .5, goal.getZ() + .5);
            if (++mine % 5 == 0) n.swing(InteractionHand.MAIN_HAND);
            if (mine >= (stone() ? 24 : 14)) {
                BlockState st = lvl.getBlockState(goal);
                if (stone() && !n.getMainHandItem().isCorrectToolForDrops(st)) throw new IllegalStateException("my tool can't mine this");
                List<ItemStack> drops = Block.getDrops(st, lvl, goal, lvl.getBlockEntity(goal), n, n.getMainHandItem());
                lvl.destroyBlock(goal, false, n);
                for (ItemStack s : drops) { if (matches(s)) got += s.getCount(); n.give(s); }
                goal = null;
            }
            return got >= target;
        }

        BlockPos find(AiNpcEntity n, ServerLevel lvl) {
            BlockPos o = n.blockPosition(); BlockPos best = null; double bd = Double.MAX_VALUE;
            for (int dx = -16; dx <= 16; dx++) for (int dz = -16; dz <= 16; dz++) for (int dy = -6; dy <= 10; dy++) {
                BlockPos p = o.offset(dx, dy, dz);
                if (bad.contains(p) || !lvl.hasChunkAt(p) || !valid(lvl.getBlockState(p))) continue;
                boolean exposed = false;
                for (Direction dir : Direction.values()) if (!lvl.getBlockState(p.relative(dir)).canOcclude()) { exposed = true; break; }
                if (!exposed) continue;
                double dd = p.distSqr(o);
                if (dd < bd) { bd = dd; best = p; }
            }
            return best;
        }
    }

    public static class CraftTask extends Task {
        final String item; final int crafts;
        public CraftTask(String item, int crafts) { this.item = item; this.crafts = crafts; }
        public String describe() { return "crafting " + item; }
        public boolean tick(AiNpcEntity n) {
            if (age < 15) return false;
            if (!Crafting.craft(n, item, crafts)) throw new IllegalStateException("missing materials for " + item);
            n.swing(InteractionHand.MAIN_HAND);
            return true;
        }
    }

    public static class GoToOwnerTask extends Task {
        final boolean give;
        public GoToOwnerTask(boolean give) { this.give = give; limit = 2400; }
        public String describe() { return give ? "bringing items" : "coming to you"; }
        public boolean tick(AiNpcEntity n) {
            Player o = n.owner();
            if (o == null) throw new IllegalStateException("owner not nearby");
            double d = n.distanceTo(o);
            if (d > 40) n.teleportTo(o.getX(), o.getY(), o.getZ());
            if (d > 3.0) {
                if (n.tickCount % 10 == 0 || n.getNavigation().isDone()) n.getNavigation().moveTo(o, 1.2);
                return false;
            }
            n.getNavigation().stop();
            if (give) {
                for (int i = 0; i < n.inv.getContainerSize(); i++) {
                    ItemStack s = n.inv.removeItemNoUpdate(i);
                    if (s.isEmpty()) continue;
                    o.getInventory().add(s);
                    if (!s.isEmpty()) o.drop(s, false);
                }
            }
            return true;
        }
    }
    public static class BuildTask extends Task {
        final List<Build.Placement> list; final BlockPos stand; int idx, stuck;
        public BuildTask(List<Build.Placement> l, BlockPos stand) { list = l; this.stand = stand; limit = 60000; }
        public String describe() { return "building (" + idx + "/" + list.size() + ")"; }
        public boolean tick(AiNpcEntity n) {
            ServerLevel lvl = (ServerLevel) n.level();
            if (age == 1) { n.lastBuild = new ArrayList<>(); n.teleportTo(stand.getX() + .5, stand.getY(), stand.getZ() + .5); }
            if (idx >= list.size()) return true;
            BlockPos next = list.get(idx).pos();
            if (n.distanceToSqr(Vec3.atCenterOf(next)) > 400) {
                if (n.tickCount % 10 == 0 || n.getNavigation().isDone()) {
                    boolean ok = n.getNavigation().moveTo(next.getX() + .5, next.getY(), next.getZ() + .5, 1.3);
                    if (!ok || ++stuck > 12) { BlockPos top = lvl.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, next); n.teleportTo(top.getX() + .5, top.getY(), top.getZ() + .5); stuck = 0; }
                }
                return false;
            }
            int per = AiConfig.BUILD_PER_TICK.get();
            for (int k = 0; k < per && idx < list.size(); k++) {
                Build.Placement p = list.get(idx);
                if (n.distanceToSqr(Vec3.atCenterOf(p.pos())) > 576) break;
                BlockPos feet = n.blockPosition();
                if (p.pos().equals(feet) || p.pos().equals(feet.above())) n.teleportTo(stand.getX() + .5, stand.getY(), stand.getZ() + .5);
                n.lastBuild.add(new Object[]{p.pos(), lvl.getBlockState(p.pos())});
                lvl.setBlock(p.pos(), p.state(), 3);
                idx++;
            }
            BlockPos cur = list.get(Math.min(idx, list.size() - 1)).pos();
            n.getLookControl().setLookAt(cur.getX() + .5, cur.getY() + .5, cur.getZ() + .5);
            if (n.tickCount % 4 == 0) n.swing(InteractionHand.MAIN_HAND);
            if (n.tickCount % 3 == 0) lvl.playSound(null, cur, list.get(Math.min(idx, list.size() - 1)).state().getSoundType().getPlaceSound(), net.minecraft.sounds.SoundSource.BLOCKS, 0.7f, 1f);
            return idx >= list.size();
        }
    }

    public static class UndoTask extends Task {
        public String describe() { return "undoing the last build"; }
        public boolean tick(AiNpcEntity n) {
            ServerLevel lvl = (ServerLevel) n.level();
            List<Object[]> l = n.lastBuild;
            if (age == 1 && l.isEmpty()) throw new IllegalStateException("nothing to undo");
            for (int k = 0; k < 40 && !l.isEmpty(); k++) {
                Object[] e = l.remove(l.size() - 1);
                lvl.setBlock((BlockPos) e[0], (net.minecraft.world.level.block.state.BlockState) e[1], 3);
            }
            return l.isEmpty();
        }
    }

    public static class GoToPosTask extends Task {
        final double x, y, z; int stuck;
        public GoToPosTask(double x, double y, double z) { this.x = x; this.y = y; this.z = z; limit = 1800; }
        public String describe() { return "walking to " + (int) x + " " + (int) y + " " + (int) z; }
        public boolean tick(AiNpcEntity n) {
            if (n.distanceToSqr(x, y, z) < 6.25) { n.getNavigation().stop(); return true; }
            if (n.tickCount % 10 == 0 || n.getNavigation().isDone()) {
                if (!n.getNavigation().moveTo(x, y, z, 1.2) && ++stuck > 5) throw new IllegalStateException("I can't reach that spot");
            }
            return false;
        }
    }
    private Tasks() {}
}
