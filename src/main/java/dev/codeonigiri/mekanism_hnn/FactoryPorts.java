package dev.codeonigiri.mekanism_hnn;

import java.util.ArrayList;
import java.util.List;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.RelativeSide;
import mekanism.api.SerializerHelper;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.BaseSlotInfo;
import mekanism.common.tile.base.CapabilityTileEntity;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;

/** Native Mekanism config and capability views over the factory's real item/energy storage. */
final class FactoryPorts {
    private final FactoryBlockEntity factory;
    private final Port unsided;

    FactoryPorts(FactoryBlockEntity factory) {
        this.factory = factory;
        int lanes = factory.tier().processes();
        var inputs = new ArrayList<IInventorySlot>(lanes);
        var outputs = new ArrayList<IInventorySlot>(lanes);
        var outputs2 = new ArrayList<IInventorySlot>(factory.simulation() ? lanes : 0);
        for (int i = 0; i < lanes; i++) {
            inputs.add(new Slot(4 * i + (factory.simulation() ? 1 : 0), true));
            outputs.add(new Slot(4 * i + (factory.simulation() ? 3 : 1), false));
            if (factory.simulation()) outputs2.add(new Slot(4 * i + 2, false));
        }
        var item = factory.configComponent.getConfig(TransmissionType.ITEM);
        item.addSlotInfo(DataType.INPUT, new InventorySlotInfo(true, false, inputs));
        item.addSlotInfo(DataType.OUTPUT, new InventorySlotInfo(false, true, outputs));
        if (!outputs2.isEmpty()) item.addSlotInfo(DataType.OUTPUT_2, new InventorySlotInfo(false, true, outputs2));
        var inputOutput = new ArrayList<IInventorySlot>(inputs);
        inputOutput.addAll(outputs);
        inputOutput.addAll(outputs2);
        item.addSlotInfo(DataType.INPUT_OUTPUT, new InventorySlotInfo(true, true, inputOutput));
        unsided = new Port(inputOutput);
        var energy = factory.configComponent.getConfig(TransmissionType.ENERGY);
        energy.setCanEject(false);
        energy.addSlotInfo(DataType.INPUT, new BaseSlotInfo(true, false) {
            @Override public boolean isEmpty() { return factory.energy().getEnergyStored() == 0; }
        });
        item.setDataType(DataType.INPUT, RelativeSide.TOP);
        item.setDataType(DataType.OUTPUT, RelativeSide.LEFT);
        if (factory.simulation()) item.setDataType(DataType.OUTPUT_2, RelativeSide.BOTTOM);
        for (RelativeSide side : RelativeSide.values()) energy.setDataType(DataType.INPUT, side);
    }

    IEnergyStorage energy(Direction side) {
        return side == null || factory.configComponent.getSlotInfo(TransmissionType.ENERGY, side) != null ? factory.energy() : null;
    }

    IItemHandler items(Direction side) {
        return side == null ? unsided : CapabilityTileEntity.ITEM_HANDLER_PROVIDER.getCapability(factory, side);
    }

    void migrate(int[] modes, boolean eject) {
        var item = factory.configComponent.getConfig(TransmissionType.ITEM);
        var energy = factory.configComponent.getConfig(TransmissionType.ENERGY);
        // The old clockwise face is LEFT when looking at the machine from the front.
        RelativeSide[] faces = {RelativeSide.FRONT, RelativeSide.LEFT, RelativeSide.BACK,
                RelativeSide.RIGHT, RelativeSide.TOP, RelativeSide.BOTTOM};
        for (int i = 0; i < faces.length; i++) {
            RelativeSide side = faces[i];
            int mode = modes[i];
            DataType type = switch (mode) {
                case 1 -> DataType.INPUT;
                case 2 -> DataType.OUTPUT;
                case 3 -> factory.simulation() ? DataType.OUTPUT_2 : DataType.NONE;
                default -> DataType.NONE;
            };
            item.setDataType(type, side);
            energy.setDataType(mode == 4 ? DataType.INPUT : DataType.NONE, side);
        }
        item.setEjecting(eject);
    }

    private final class Slot implements IInventorySlot {
        private final int index;
        private final boolean input;
        Slot(int index, boolean input) { this.index = index; this.input = input; }
        @Override public ItemStack getStack() { return factory.inventory().getStackInSlot(index); }
        @Override public void setStack(ItemStack stack) { factory.inventory().setStackInSlot(index, stack); }
        @Override public void deserializeNBT(HolderLookup.Provider regs, CompoundTag tag) {
            setStack(SerializerHelper.parseOversizedOptional(regs, tag.getCompound("item")));
        }
        @Override public int getLimit(ItemStack stack) { return factory.inventory().getSlotLimit(index); }
        @Override public boolean isItemValid(ItemStack stack) { return input && !factory.isRemoved() && factory.inventory().isItemValid(index, stack); }
        @Override public ItemStack insertItem(ItemStack stack, Action action, AutomationType automationType) {
            return input && !factory.isRemoved() ? factory.inventory().insertItem(index, stack, action.simulate()) : stack;
        }
        @Override public ItemStack extractItem(int amount, Action action, AutomationType automationType) {
            return input || factory.isRemoved() ? ItemStack.EMPTY : factory.inventory().extractItem(index, amount, action.simulate());
        }
        @Override public void onContentsChanged() { factory.setChanged(); }
    }

    private record Port(List<IInventorySlot> slots) implements IItemHandler {
        @Override public int getSlots() { return slots.size(); }
        @Override public ItemStack getStackInSlot(int slot) { return slots.get(slot).getStack(); }
        @Override public int getSlotLimit(int slot) { return slots.get(slot).getLimit(getStackInSlot(slot)); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return slots.get(slot).isItemValid(stack); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slots.get(slot).insertItem(stack, Action.get(!simulate), AutomationType.EXTERNAL);
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slots.get(slot).extractItem(amount, Action.get(!simulate), AutomationType.EXTERNAL);
        }
    }
}
