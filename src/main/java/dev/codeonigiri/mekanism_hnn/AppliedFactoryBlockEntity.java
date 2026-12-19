package dev.codeonigiri.mekanism_hnn;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.api.util.AECableType;
import appeng.api.config.Actionable;
import appeng.me.helpers.BlockEntityNodeListener;
import appeng.me.helpers.IGridConnectedBlockEntity;
import com.glodblock.github.appflux.common.me.key.FluxKey;
import com.glodblock.github.appflux.common.me.key.type.EnergyType;
import astral_mekanism.item.recipecard.ItemIngredientCardItem;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class AppliedFactoryBlockEntity extends FactoryBlockEntity implements FactoryBlockEntity.Network, IGridConnectedBlockEntity {
    private static final String NODE_TAG = "proxy";
    private final IManagedGridNode mainNode;
    private final FluxKey feKey = FluxKey.of(EnergyType.FE);
    private final IActionSource source = IActionSource.ofMachine(this);

    // Return the base type so the JVM can verify MekanismHnn without resolving AE2 interfaces.
    static FactoryBlockEntity create(BlockPos pos, BlockState state, boolean simulation) {
        return new AppliedFactoryBlockEntity(pos, state, simulation);
    }

    private AppliedFactoryBlockEntity(BlockPos pos, BlockState state, boolean simulation) {
        super(pos, state, FactoryTiers.APPLIED, simulation);
        mainNode = GridHelper.createManagedNode(this, BlockEntityNodeListener.INSTANCE)
                .setVisualRepresentation(blockProvider)
                .setInWorldNode(true)
                .setTagName(NODE_TAG);
    }

    static ItemStack cardInput(ItemStack card) {
        if (card.getItem() instanceof ItemIngredientCardItem ingredientCard) {
            AEItemKey key = ingredientCard.getKey(card);
            return key == null ? ItemStack.EMPTY : key.toStack();
        }
        return ItemStack.EMPTY;
    }

    @Override public IManagedGridNode getMainNode() { return mainNode; }
    @Override public AECableType getCableConnectionType(Direction direction) { return AECableType.SMART; }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        mainNode.loadFromNBT(tag);
    }

    @Override public void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        mainNode.saveToNBT(tag);
    }

    @Override public void onChunkUnloaded() {
        super.onChunkUnloaded();
        mainNode.destroy();
    }

    @Override public void setRemoved() {
        super.setRemoved();
        mainNode.destroy();
    }

    @Override public void clearRemoved() {
        super.clearRemoved();
        GridHelper.onFirstTick(this, tile -> tile.mainNode.create(tile.getLevel(), tile.getBlockPos()));
    }

    @Override public void saveChanges() {
        setChanged();
    }

    @Override public boolean transferNetwork() {
        if (!mainNode.isActive()) return false;
        MEStorage storage = mainNode.getGrid().getStorageService().getInventory();
        var inventory = inventory();
        int inputSlot = simulation() ? 1 : 0;
        for (int slot = inputSlot + 1; slot <= (simulation() ? 3 : 1); slot++) {
            ItemStack output = inventory.getStackInSlot(slot);
            if (output.isEmpty()) continue;
            long accepted = storage.insert(AEItemKey.of(output), output.getCount(), Actionable.MODULATE, source);
            if (accepted > 0) inventory.extractItem(slot, (int) accepted, false);
        }

        ItemStack desired = networkInput();
        if (desired.isEmpty()) return true;
        ItemStack buffered = inventory.getStackInSlot(inputSlot);
        if (!buffered.isEmpty() && !ItemStack.isSameItemSameTags(buffered, desired)) {
            // Return the old recipe's material before requesting a different one.
            long accepted = storage.insert(AEItemKey.of(buffered), buffered.getCount(), Actionable.MODULATE, source);
            if (accepted > 0) inventory.extractItem(inputSlot, (int) accepted, false);
            if (!inventory.getStackInSlot(inputSlot).isEmpty()) return true;
        }
        if (inventory.getStackInSlot(inputSlot).isEmpty()) {
            AEItemKey key = AEItemKey.of(desired);
            int count = (int) storage.extract(key, Math.min(desired.getMaxStackSize(), inventory.getSlotLimit(inputSlot)),
                    Actionable.MODULATE, source);
            if (count == 0) return true;
            inventory.setStackInSlot(inputSlot, key.toStack(count));
        }

        return true;
    }

    @Override public void requestEnergy(int amount) {
        // FluxKey quantities are FE. The configurable FE/byte ratio only determines cell capacity.
        var storage = mainNode.getGrid().getStorageService().getInventory();
        int extracted = (int) storage.extract(feKey, amount, Actionable.MODULATE, source);
        if (extracted > 0) energy().receiveEnergy(extracted, false);
    }
}
