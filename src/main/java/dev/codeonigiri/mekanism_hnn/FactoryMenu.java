package dev.codeonigiri.mekanism_hnn;

import dev.codeonigiri.mek_tier_lib.client.FactoryScrollLayout;
import java.util.BitSet;
import java.util.List;
import dev.shadowsoffire.hostilenetworks.item.DataModelItem;
import mekanism.common.inventory.container.slot.IVirtualSlot;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.SlotItemHandler;

public final class FactoryMenu extends MekanismTileContainer<FactoryBlockEntity> {
    public static final int CONFIGURE = 0, CLEAR = 9, SORT = 18, CANCEL = 19, CHOOSE = 40;
    public static final int RESET = CHOOSE - 1;
    public static final int BULK = 20;
    private BitSet bulkLanes;
    private static final int HEADER = 3;
    private long[] power;
    public int lanes, width, columns, inventoryY;
    public boolean simulation, applied;
    private int[] data;
    private SimpleContainer filters;
    private int playerStart;
    private int firstLane;

    public FactoryMenu(int id, Inventory inv, FactoryBlockEntity factory) {
        super(MekanismHnn.FACTORY_MENU, id, inv, factory);
    }

    @Override protected int getInventoryXOffset() { return (width - 160) / 2; }
    @Override protected int getInventoryYOffset() { return inventoryY; }

    @Override protected void addSlots() {
        lanes = tile.tier().processes();
        width = FactoryScrollLayout.DEFAULT_GUI_WIDTH + (lanes > 7 ? 34 : 0);
        // The last slot ends at x=196 in a 210px Ultimate factory. The power bar starts at 198.
        columns = FactoryScrollLayout.visibleProcesses(lanes, width, 27,
                FactoryScrollLayout.PROCESS_STEP, FactoryScrollLayout.PROCESS_SLOT_WIDTH, 14);
        inventoryY = 125 + (lanes > columns ? FactoryScrollLayout.INVENTORY_Y_OFFSET : 0);
        simulation = tile.simulation();
        applied = tile.tier() == FactoryTiers.APPLIED;
        filters = new SimpleContainer(simulation ? 0 : lanes * 2 + 1);
        data = new int[HEADER + 3 * lanes];
        trackArray(data);
        power = new long[2];
        trackArray(power);
        var handler = tile.inventory();
        for (int i = 0; i < lanes; i++) {
            final int lane = i;
            int x = laneX(lane);
            for (int part = 0; part < (simulation ? 4 : 2); part++) {
                int y = part == 0 ? 16 : !simulation ? 91 : part == 1 ? 34 : part == 2 ? 73 : 91;
                addSlot(new SlotItemHandler(handler, lane * 4 + part, x, y) {
                    @Override public boolean isActive() { return lane >= firstLane && lane < firstLane + columns; }
                    @Override public void setChanged() { tile.inventoryChanged(getSlotIndex()); }
                    @Override public boolean mayPickup(Player player) {
                        return isActive() && !(simulation && getSlotIndex() % 4 == 0 && locked(lane)) && super.mayPickup(player);
                    }
                    @Override public boolean mayPlace(ItemStack stack) {
                        return isActive() && getSlotIndex() % 4 < (simulation ? 2 : 1) && super.mayPlace(stack);
                    }
                });
            }
        }
        // Normal slot synchronization carries complete component stacks, never client-provided results.
        for (int i = 0; i < filters.getContainerSize(); i++) {
            addSlot(new Slot(filters, i, 0, 0) {
                @Override public boolean isActive() { return false; }
                @Override public boolean mayPickup(Player player) { return false; }
                @Override public boolean mayPlace(ItemStack stack) { return false; }
            });
        }
        super.addSlots();
        playerStart = slots.size();
        sync();
    }

    // GuiFactory's Basic/Advanced spacing, then the library's compact columns.
    public int laneX(int col) {
        return switch (lanes) {
            case 1 -> 85;
            case 3 -> 55 + col * 38;
            case 5 -> 35 + col * 26;
            case 7 -> 29 + col * FactoryScrollLayout.PROCESS_STEP;
            default -> 27 + col * FactoryScrollLayout.PROCESS_STEP;
        };
    }
    public int firstLane() { return firstLane; }
    public boolean scrollTo(int offset) {
        if (offset < 0 || offset > lanes - columns || firstLane == offset) return false;
        firstLane = offset;
        return true;
    }
    public long energy() { return power[0]; }
    public long capacity() { return power[1]; }
    public int used() { return data[0]; }
    public boolean sorting() { return data[1] != 0; }
    public int status(int lane) { return data[HEADER + 3 * lane]; }
    public int progress(int lane) { return data[HEADER + 3 * lane + 1]; }
    public boolean training(int lane) { return (data[HEADER + 3 * lane + 2] & 1) != 0; }
    public boolean locked(int lane) { return (data[HEADER + 3 * lane + 2] & 2) != 0; }
    public int modelSource(int lane) { return (data[HEADER + 3 * lane + 2] >>> 2) - 1; }
    public ItemStack prediction(int lane) { return filters.getItem(lane * 2); }
    public ItemStack choice(int lane) { return filters.getItem(lane * 2 + 1); }
    public int editingLane() { return data[2] - 1; }
    public boolean supportsBulk() { return !simulation && lanes >= 16; }
    private ItemStack pending() { return filters.getItem(lanes * 2); }
    public List<ItemStack> candidates() {
        if (editingLane() < 0 || !FactoryBlockEntity.validPrediction(pending())) return List.of();
        return DataModelItem.getStoredModel(pending()).get().fabDrops();
    }

    private void sync() {
        if (inv.player.level().isClientSide) return;
        power[0] = tile.storedFE();
        power[1] = tile.capacityFE();
        data[0] = tile.used();
        data[1] = tile.sorting() ? 1 : 0;
        for (int i = 0; i < lanes; i++) {
            data[HEADER + 3 * i] = tile.status(i);
            data[HEADER + 3 * i + 1] = tile.progress(i);
            data[HEADER + 3 * i + 2] = (tile.training(i) ? 1 : 0) | (tile.modelLocked(i) ? 2 : 0)
                    | ((tile.sourceFor(i) + 1) << 2);
            if (!simulation) {
                if (!ItemStack.matches(prediction(i), tile.prediction(i))) filters.setItem(i * 2, tile.prediction(i).copy());
                if (!ItemStack.matches(choice(i), tile.choice(i))) filters.setItem(i * 2 + 1, tile.choice(i).copy());
            }
        }
    }

    @Override public void broadcastChanges() {
        sync();
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (!stillValid(player)) return false;
        if (editingLane() >= 0) {
            if (button == BULK && supportsBulk()) {
                toggleBulk();
                return true;
            }
            if (button != CANCEL) {
                int index = button - CHOOSE;
                if (button < RESET || !tile.select(editingLane(), pending(), index)) return false;
                if (bulkLanes != null) bulkLanes.stream().forEach(i -> tile.select(i, pending(), index));
            }
            endSelection();
        } else if (button < 0) return scrollTo(firstLane + (button >= -64 ? -button : button + 64));
        else if (button >= CANCEL) return false;
        else if (button == SORT) tile.toggleSorting();
        else if (button >= CONFIGURE) {
            int column = button % 9;
            if (column >= columns) return false;
            int lane = firstLane + column;
            if (tile.editing(lane)) return false;
            if (simulation) {
                if (button >= CLEAR && lanes > 1) {
                    if (!tile.toggleSharing(lane)) return false;
                } else tile.toggleTraining(lane);
            } else if (button >= CLEAR) {
                if (!tile.select(lane, ItemStack.EMPTY, -1)) return false;
            } else if (!beginSelection(lane)) return false;
        } else return false;
        broadcastChanges();
        return true;
    }

    private boolean beginSelection(int lane) {
        ItemStack input = getCarried();
        if (applied && !input.isEmpty() && !FactoryBlockEntity.validPrediction(input)) {
            input = AppliedFactoryBlockEntity.cardInput(input);
            if (input.isEmpty()) return false;
        }
        if (input.isEmpty()) input = tile.inventory().getStackInSlot(lane * 4);
        if (input.isEmpty()) input = tile.prediction(lane);
        if (!FactoryBlockEntity.validPrediction(input) || DataModelItem.getStoredModel(input).get().fabDrops().isEmpty()) return false;
        // Automation can move the original while the window is open. Never resolve the click against a different model.
        filters.setItem(lanes * 2, input.copyWithCount(1));
        data[2] = lane + 1;
        tile.setEditing(lane, true);
        return true;
    }

    // Only release lanes acquired by this menu; another player can have a picker open.
    private void toggleBulk() {
        if (bulkLanes != null) {
            bulkLanes.stream().forEach(i -> tile.setEditing(i, false));
            bulkLanes = null;
            return;
        }
        bulkLanes = new BitSet(lanes);
        for (int i = 0; i < lanes; i++) {
            if (tile.editing(i)) continue;
            ItemStack input = tile.inventory().getStackInSlot(i * 4);
            ItemStack filter = tile.prediction(i);
            if (!input.isEmpty() && !ItemStack.isSameItemSameTags(input, pending())) continue;
            if (!filter.isEmpty() && !ItemStack.isSameItemSameTags(filter, pending())) continue;
            bulkLanes.set(i);
            tile.setEditing(i, true);
        }
    }

    private void endSelection() {
        if (bulkLanes != null) toggleBulk();
        tile.setEditing(editingLane(), false);
        data[2] = 0;
        filters.setItem(lanes * 2, ItemStack.EMPTY);
    }

    @Override public void removed(Player player) {
        if (!player.level().isClientSide && editingLane() >= 0) endSelection();
        super.removed(player);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        if (slot instanceof IVirtualSlot || index >= playerStart && getUpgradeSlot().mayPlace(slot.getItem())) {
            return super.quickMoveStack(player, index);
        }
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (index < playerStart) {
            if (!moveItemStackTo(stack, playerStart, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            for (int i = 0; i < getUpgradeSlot().index && !stack.isEmpty(); i++) {
                if (slots.get(i).mayPlace(stack)) moveItemStackTo(stack, i, i + 1, false);
            }
            if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        tile.setChanged();
        return original;
    }

    @Override public boolean stillValid(Player player) {
        return super.stillValid(player) && player.distanceToSqr(tile.getBlockPos().getX() + 0.5,
                tile.getBlockPos().getY() + 0.5, tile.getBlockPos().getZ() + 0.5) <= 64
                && mekanism.common.util.SecurityUtils.get().canAccess(player, tile);
    }
}
