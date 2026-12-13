package com.mindcraft.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.entity.EntityTypeTest;

public class AiCreationWand extends Item {
    private static final String[] PERSONALITIES = {"friendly", "brave", "shy", "intelligent", "aggressive", "funny", "calm", "curious"};

    public AiCreationWand(Properties p) { super(p); }

    @Override public InteractionResult useOn(UseOnContext c) {
        if (c.getLevel().isClientSide) return InteractionResult.SUCCESS;
        if (!(c.getPlayer() instanceof ServerPlayer sp) || !(c.getLevel() instanceof ServerLevel sl)) return InteractionResult.PASS;
        int owned = sl.getEntities(EntityTypeTest.forClass(AiNpcEntity.class), e -> sp.getUUID().equals(e.ownerId)).size();
        if (owned >= AiConfig.MAX_NPCS.get()) { sp.sendSystemMessage(Component.literal("NPC limit reached (" + AiConfig.MAX_NPCS.get() + ").")); return InteractionResult.FAIL; }
        BlockPos pos = c.getClickedPos().relative(c.getClickedFace());
        AiNpcEntity n = MindCraftAI.NPC.get().create(sl);
        if (n == null) return InteractionResult.FAIL;
        n.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, sp.getYRot() + 180f, 0f);
        n.ownerId = sp.getUUID();
        n.ownerName = sp.getGameProfile().getName();
        n.personality = PERSONALITIES[sl.random.nextInt(PERSONALITIES.length)];
        sl.addFreshEntity(n);
        sp.sendSystemMessage(Component.literal("An AI NPC appeared (" + n.personality + "). Right-click it with the wand to talk."));
        return InteractionResult.SUCCESS;
    }

    @Override public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof AiNpcEntity n)) return InteractionResult.PASS;
        if (player.level().isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) {
            if (n.canControl(sp)) n.sendState(sp, true);
            else sp.sendSystemMessage(Component.literal("This NPC belongs to " + n.ownerName + "."));
        }
        return InteractionResult.SUCCESS;
    }
}
