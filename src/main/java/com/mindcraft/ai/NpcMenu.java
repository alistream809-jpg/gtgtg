package com.mindcraft.ai;

import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** NPC inventory: 6 equipment slots (hands + armor), 27 backpack slots, plus the player's inventory. */
public class NpcMenu extends AbstractContainerMenu {
    public static final EquipmentSlot[] EQ = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    public static final String[] EQ_LABELS = {"Main hand", "Off hand", "Helmet", "Chestplate", "Leggings", "Boots"};
    public final AiNpcEntity npc;

    public static class EquipContainer implements Container {
        final AiNpcEntity n;
        EquipContainer(AiNpcEntity n) { this.n = n; }
        @Override public int getContainerSize() { return EQ.length; }
        @Override public boolean isEmpty() { for (int i = 0; i < EQ.length; i++) if (!getItem(i).isEmpty()) return false; return true; }
        @Override public ItemStack getItem(int i) { return n.getItemBySlot(EQ[i]); }
        @Override public ItemStack removeItem(int i, int c) {
            ItemStack s = getItem(i);
            if (s.isEmpty()) return ItemStack.EMPTY;
            ItemStack r = s.split(c);
            if (s.isEmpty()) n.setItemSlot(EQ[i], ItemStack.EMPTY);
            return r;
        }
        @Override public ItemStack removeItemNoUpdate(int i) { ItemStack s = getItem(i); n.setItemSlot(EQ[i], ItemStack.EMPTY); return s; }
        @Override public void setItem(int i, ItemStack s) { n.setItemSlot(EQ[i], s); }
        @Override public void setChanged() {}
        @Override public boolean stillValid(Player p) { return n.isAlive() && p.distanceToSqr(n) < 64; }
        @Override public void clearContent() { for (EquipmentSlot s : EQ) n.setItemSlot(s, ItemStack.EMPTY); }
    }

    public NpcMenu(int id, Inventory pinv, AiNpcEntity npc) {
        super(MindCraftAI.NPC_MENU.get(), id);
        this.npc = npc;
        Container eq = new EquipContainer(npc);
        for (int i = 0; i < EQ.length; i++) {
            final EquipmentSlot es = EQ[i];
            addSlot(new Slot(eq, i, 8 + i * 18, 20) {
                @Override public boolean mayPlace(ItemStack s) { return es.getType() == EquipmentSlot.Type.HAND || npc.getEquipmentSlotForItem(s) == es; }
                @Override public int getMaxStackSize() { return es.getType() == EquipmentSlot.Type.HAND ? super.getMaxStackSize() : 1; }
            });
        }
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(npc.inv, c + r * 9, 8 + c * 18, 44 + r * 18));
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(pinv, c + r * 9 + 9, 8 + c * 18, 112 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(pinv, c, 8 + c * 18, 170));
    }

    @Override public ItemStack quickMoveStack(Player p, int idx) {
        Slot slot = slots.get(idx);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack s = slot.getItem();
        ItemStack ret = s.copy();
        if (idx < 33) {
            if (!moveItemStackTo(s, 33, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            boolean moved = false;
            EquipmentSlot es = npc.getEquipmentSlotForItem(s);
            for (int i = 2; i < 6 && !moved; i++) if (EQ[i] == es && !slots.get(i).hasItem()) moved = moveItemStackTo(s, i, i + 1, false);
            if (!moved && !moveItemStackTo(s, 6, 33, false)) return ItemStack.EMPTY;
        }
        if (s.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return ret;
    }

    @Override public boolean stillValid(Player p) { return npc.isAlive() && p.distanceToSqr(npc) < 64; }
}
