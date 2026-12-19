package dev.codeonigiri.mekanism_hnn;

import dev.codeonigiri.mek_tier_lib.api.FactoryTierDefinition;
import dev.shadowsoffire.hostilenetworks.Hostile;
import dev.shadowsoffire.hostilenetworks.HostileConfig;
import dev.shadowsoffire.hostilenetworks.data.DataModelInstance;
import dev.shadowsoffire.hostilenetworks.item.DataModelItem;
import dev.shadowsoffire.hostilenetworks.tile.SimChamberTileEntity.SimMode;
import java.util.Arrays;
import java.util.List;
import mekanism.api.IContentsListener;
import mekanism.api.Upgrade;
import mekanism.common.MekanismLang;
import mekanism.common.capabilities.holder.slot.IInventorySlotHolder;
import mekanism.common.config.MekanismConfig;
import mekanism.common.item.interfaces.IUpgradeItem;
import mekanism.common.util.UpgradeUtils;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import mekanism.common.tile.interfaces.IRedstoneControl.RedstoneControl;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.items.ItemStackHandler;

public final class FactoryBlockEntity extends TileEntityConfigurableMachine {
    private static final int RUNNING = 0, UNSET = 1, INPUT = 2, OUTPUT = 3, ENERGY = 4,
            REDSTONE = 5, INVALID = 6, UNTRAINED = 7, MAX_TRAINING = 8;
    private final Upgrade stackUpgrade;
    private final FactoryTierDefinition tier;
    private final boolean simulation;
    private final Lane[] lanes;
    private final ItemStackHandler inventory;
    private final Power power;
    final FactoryPorts ports;
    boolean upgrading;
    private int first, nextInput, used;
    private boolean sorting = true, sortNeeded = true;

    public FactoryBlockEntity(BlockPos pos, BlockState state, FactoryTierDefinition tier, boolean simulation) {
        super(state.getBlock().builtInRegistryHolder(), pos, state);
        this.tier = tier;
        stackUpgrade = FactoryTiers.supportsStack(tier) ? Upgrade.valueOf("STACK") : null;
        this.simulation = simulation;
        lanes = new Lane[tier.processes()];
        Arrays.setAll(lanes, i -> new Lane());
        inventory = new Storage();
        long capacity = (long) lanes.length * (simulation ? HostileConfig.simPowerCap : HostileConfig.fabPowerCap);
        power = new Power((int) Math.min(Integer.MAX_VALUE, capacity));
        ports = new FactoryPorts(this);
        ejectorComponent = new TileComponentEjector(this).setOutputData(configComponent, TransmissionType.ITEM);
    }

    // Mekanism's ejector extracts from its own sided handler, not the NeoForge registration.
    // Unsided menu and persistence are handled by the lane inventory.
    @Override protected IInventorySlotHolder getInitialInventory(IContentsListener listener) {
        return side -> side != null && configComponent.getSlotInfo(TransmissionType.ITEM, side) instanceof InventorySlotInfo info
                ? info.getSlots() : List.of();
    }

    private int parallelism() {
        return stackUpgrade == null ? 1 : 1 << Math.min(6, upgradeComponent.getUpgrades(stackUpgrade));
    }

    @Override public List<Component> getInfo(Upgrade upgrade) {
        return upgrade == stackUpgrade ? List.of(MekanismLang.UPGRADES_EFFECT.translate(parallelism()))
                : UpgradeUtils.getMultScaledInfo(this, upgrade);
    }

    public FactoryTierDefinition tier() { return tier; }
    public boolean simulation() { return simulation; }
    public ItemStackHandler inventory() { return inventory; }
    public EnergyStorage energy() { return power; }
    public int used() { return used; }
    public int status(int i) { return lanes[i].status; }
    public int progress(int i) { return lanes[i].duration == 0 ? 0 : 100 * lanes[i].ticks / lanes[i].duration; }
    public boolean locked(int i) { return !lanes[i].held.isEmpty(); }
    public ItemStack laneInput(int i) { return lanes[i].held; }
    public ItemStack choice(int i) { return lanes[i].choice; }
    public ItemStack prediction(int i) { return lanes[i].prediction; }
    public boolean training(int i) { return lanes[i].training; }
    boolean sorting() { return sorting; }
    void toggleSorting() {
        sorting = !sorting;
        sortNeeded = sorting;
        setChanged();
    }

    public void toggleTraining(int i) {
        if (simulation && i >= 0 && i < lanes.length && (lanes[i].training || HostileConfig.simModelUpgrade != 0)) {
            if (locked(i) && (lanes[i].status != INVALID && lanes[i].status != MAX_TRAINING || !refund(i))) return;
            lanes[i].training = !lanes[i].training;
            setChanged();
        }
    }

    private boolean refund(int i) {
        Lane lane = lanes[i];
        for (int n = 0; n < (sorting ? lanes.length : 1); n++) {
            int slot = (i + n) % lanes.length * 4 + (simulation ? 1 : 0);
            if (fits(slot, lane.held)) {
                sortNeeded = true;
                put(slot, lane.held);
                lane.finish();
                return true;
            }
        }
        return false;
    }

    static boolean validPrediction(ItemStack stack) {
        return stack.is(Hostile.Items.PREDICTION) && DataModelItem.getStoredModel(stack).isBound();
    }

    boolean editing(int i) { return lanes[i].editing; }
    void setEditing(int i, boolean editing) {
        lanes[i].editing = editing;
        sortNeeded = true;
    }

    public boolean select(int i, ItemStack stack, int index) {
        if (simulation || i < 0 || i >= lanes.length || index < -1) return false;
        Lane lane = lanes[i];
        if (index == -1) {
            if (locked(i) && !refund(i)) return false;
            lane.prediction = lane.choice = ItemStack.EMPTY;
        } else {
            if (!validPrediction(stack)) return false;
            var model = DataModelItem.getStoredModel(stack).get();
            var drops = model.fabDrops();
            if (index >= drops.size() || drops.get(index).isEmpty()) return false;
            if (locked(i) && !ItemStack.isSameItemSameComponents(stack, lane.held) && !refund(i)) return false;
            lane.prediction = model.getPredictionDrop();
            lane.choice = drops.get(index).copy();
        }
        sortNeeded = true;
        setChanged();
        return true;
    }

    private final class Power extends EnergyStorage {
        Power(int capacity) { super(capacity, capacity, 0); }
        @Override public int receiveEnergy(int amount, boolean simulate) {
            if (amount <= 0 || isRemoved()) return 0;
            int received = super.receiveEnergy(amount, simulate);
            if (!simulate && received > 0) setChanged();
            return received;
        }
        void restore(int amount) { energy = Math.clamp(amount, 0, capacity); }
        void pay(int amount) { energy -= amount; used += amount; }
    }

    private final class Storage extends ItemStackHandler {
        Storage() { super(lanes.length * 4); }
        @Override public int getSlotLimit(int slot) {
            return simulation && slot % 4 == 0 ? 1 : 64;
        }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            if (!simulation) return slot % 4 == 0 && validPrediction(stack);
            if (slot % 4 == 0) return !locked(slot / 4) && stack.is(Hostile.Items.DATA_MODEL) && DataModelItem.getStoredModel(stack).isBound();
            if (slot % 4 == 1 && !stack.isEmpty()) {
                for (int i = 0; i < lanes.length; i++) {
                    if (DataModelItem.matchesModelInput(getStackInSlot(i * 4), stack)) return true;
                }
            }
            return false;
        }
        @Override public ItemStack extractItem(int slot, int count, boolean simulate) {
            if (simulation && slot % 4 == 0 && locked(slot / 4)) return ItemStack.EMPTY;
            return super.extractItem(slot, count, simulate);
        }
        @Override protected void onContentsChanged(int slot) { inventoryChanged(slot); }
    }

    void inventoryChanged(int slot) {
        if (slot % 4 <= (simulation ? 1 : 0)) sortNeeded = true;
        setChanged();
    }

    // The held item is no longer in the shared pool. A completed roll, including zero, survives backpressure.
    private final class Lane {
        ItemStack held = ItemStack.EMPTY, prediction = ItemStack.EMPTY, choice = ItemStack.EMPTY;
        int ticks, duration, cost, roll = -1, status = UNSET;
        boolean training, editing;

        void finish() {
            held = ItemStack.EMPTY;
            ticks = duration = cost = 0;
            roll = -1;
        }

        void save(CompoundTag tag, HolderLookup.Provider regs) {
            if (training) tag.putBoolean("training", true);
            if (!prediction.isEmpty()) {
                tag.put("prediction", prediction.save(regs));
                tag.put("choice", choice.save(regs));
            }
            if (!held.isEmpty()) {
                tag.put("held", held.save(regs));
                tag.putInt("ticks", ticks);
                tag.putInt("duration", duration);
                tag.putInt("cost", cost);
                tag.putInt("roll", roll);
            }
        }

        void load(CompoundTag tag, HolderLookup.Provider regs) {
            training = tag.getBoolean("training");
            prediction = ItemStack.parseOptional(regs, tag.getCompound("prediction"));
            choice = ItemStack.parseOptional(regs, tag.getCompound("choice"));
            held = ItemStack.parseOptional(regs, tag.getCompound("held"));
            ticks = tag.getInt("ticks");
            duration = tag.getInt("duration");
            cost = tag.getInt("cost");
            roll = tag.contains("roll") ? tag.getInt("roll") : -1;
        }
    }

    private boolean acceptsInput(int i, ItemStack input) {
        return simulation ? DataModelItem.matchesModelInput(inventory.getStackInSlot(i * 4), input)
                : ItemStack.isSameItemSameComponents(lanes[i].prediction, input);
    }

    // Balance identical stacks only. Excess stays in its original input slots, never in a model or output.
    private void distributeInputs() {
        int offset = simulation ? 1 : 0;
        for (int source = offset; source < inventory.getSlots(); source += 4) {
            if (editing(source / 4)) continue;
            ItemStack input = inventory.getStackInSlot(source);
            if (input.isEmpty()) continue;
            int total = 0, targets = 0;
            for (int slot = offset; slot < inventory.getSlots(); slot += 4) {
                if (editing(slot / 4)) continue;
                ItemStack current = inventory.getStackInSlot(slot);
                if (!current.isEmpty() && !ItemStack.isSameItemSameComponents(current, input)) continue;
                if (!current.isEmpty() && slot < source) {
                    total = 0; // Already balanced this item.
                    break;
                }
                total += current.getCount();
                if (acceptsInput(slot / 4, input)) targets++;
            }
            if (total == 0 || targets == 0) continue;
            int available = Math.min(total, targets * input.getMaxStackSize());
            int overflow = total - available;
            for (int n = 0; n < lanes.length; n++) {
                int i = (nextInput + n) % lanes.length;
                if (editing(i)) continue;
                int slot = i * 4 + offset;
                ItemStack current = inventory.getStackInSlot(slot);
                if (!current.isEmpty() && !ItemStack.isSameItemSameComponents(current, input)) continue;
                int count;
                if (acceptsInput(i, input)) {
                    count = Math.ceilDiv(available, targets--);
                    available -= count;
                } else {
                    count = Math.min(overflow, current.getCount());
                    overflow -= count;
                }
                if (count != current.getCount()) inventory.setStackInSlot(slot, input.copyWithCount(count));
            }
        }
        sortNeeded = false;
    }

    @Override protected boolean onUpdateServer() {
        boolean update = super.onUpdateServer();
        if (sorting && sortNeeded && lanes.length > 1) distributeInputs();
        used = 0;
        boolean active = false;
        if (!canFunction()) {
            for (Lane lane : lanes) lane.status = REDSTONE;
        } else {
            // Rotate FE priority each tick, but input priority only when a job reserves an item.
            int start = nextInput;
            for (int n = 0; n < lanes.length; n++) {
                int i = (start + n) % lanes.length;
                if (editing(i) || locked(i)) continue;
                Lane lane = lanes[i];
                lane.status = begin(i, lane);
                if (lane.status == RUNNING) {
                    nextInput = (i + 1) % lanes.length;
                    active = true;
                }
            }
            for (int n = 0; n < lanes.length; n++) {
                int i = (first + n) % lanes.length;
                Lane lane = lanes[i];
                if (editing(i) || !locked(i)) continue;
                if (lane.ticks == -1) {
                    lane.ticks = 0;
                    continue;
                }
                lane.status = advance(i * 4, lane);
                active |= lane.status == RUNNING;
            }
            if (active) {
                first = (first + 1) % lanes.length;
                setChanged();
            }
        }
        var state = getBlockState();
        if (state.getValue(FactoryBlock.ACTIVE) != active) {
            level.setBlock(worldPosition, state.setValue(FactoryBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
        return update;
    }

    private int begin(int i, Lane lane) {
        int base = i * 4;
        ItemStack stack = inventory.getStackInSlot(base);
        if (!simulation) {
            if (lane.choice.isEmpty()) return UNSET;
            if (!validChoice(lane)) return INVALID;
            if (!fits(base + 1, lane.choice)) return OUTPUT;
            return start(i, lane, 60, HostileConfig.fabPowerCost, 64);
        }
        if (stack.isEmpty()) return UNSET;
        if (!stack.is(Hostile.Items.DATA_MODEL) || stack.getCount() != 1) return INVALID;
        var model = new DataModelInstance(stack, base);
        if (!model.isValid()) return INVALID;
        if (!model.getTier().canSim()) return UNTRAINED;
        if (lane.training && !canTrain(model)) return MAX_TRAINING;
        if (!lane.training && (!fits(base + 2, model.getModel().baseDrop()) || !fits(base + 3, model.getPredictionDrop()))) return OUTPUT;
        SimMode mode = lane.training ? SimMode.TRAINING : SimMode.INFERENCE;
        return start(i, lane, mode.getRuntime(), mode.adjustCost(model.getModel().simCost()),
                lane.training ? model.getNextTierData() - model.getData() : 64);
    }

    private int advance(int base, Lane lane) {
        if (lane.ticks < lane.duration) {
            if (power.getEnergyStored() < lane.cost) return ENERGY;
            power.pay(lane.cost);
            lane.ticks++;
            return RUNNING;
        }
        if (simulation) {
            ItemStack stack = inventory.getStackInSlot(base);
            var model = new DataModelInstance(stack, base);
            if (!model.isValid() || !model.getTier().canSim() || !DataModelItem.matchesModelInput(stack, lane.held)) return INVALID;
            while (!lane.held.isEmpty()) {
                if (lane.training) {
                    if (!canTrain(model)) return MAX_TRAINING;
                    model.setData(model.getData() + 1);
                } else {
                    if (lane.roll == -1) lane.roll = model.rollPredictions(level.random);
                    ItemStack generic = model.getModel().baseDrop();
                    ItemStack specific = model.getPredictionDrop().copyWithCount(lane.roll);
                    if (!fits(base + 2, generic) || !fits(base + 3, specific)) {
                        setChanged();
                        return OUTPUT;
                    }
                    put(base + 2, generic);
                    put(base + 3, specific);
                    lane.roll = -1;
                }
                DataModelItem.setIters(stack, DataModelItem.getIters(stack) + 1);
                lane.held.shrink(1);
            }
        } else {
            if (!validChoice(lane)) return INVALID;
            int room = (lane.choice.getMaxStackSize() - inventory.getStackInSlot(base + 1).getCount()) / lane.choice.getCount();
            if (room == 0 || !fits(base + 1, lane.choice)) return OUTPUT;
            int count = Math.min(room, lane.held.getCount());
            put(base + 1, lane.choice.copyWithCount(count * lane.choice.getCount()));
            lane.held.shrink(count);
            if (!lane.held.isEmpty()) {
                setChanged();
                return OUTPUT;
            }
        }
        lane.finish();
        return RUNNING;
    }

    private static boolean canTrain(DataModelInstance model) {
        return HostileConfig.simModelUpgrade != 0 && !model.getTier().isMax()
                && (HostileConfig.simModelUpgrade != 2 || model.getData() < model.getNextTierData());
    }

    private static boolean validChoice(Lane lane) {
        if (!validPrediction(lane.prediction)) return false;
        for (ItemStack drop : DataModelItem.getStoredModel(lane.prediction).get().fabDrops()) {
            if (ItemStack.matches(lane.choice, drop)) return true;
        }
        return false;
    }

    private int start(int i, Lane lane, int runtime, int baseCost, int limit) {
        for (int n = 0; n < (sorting ? lanes.length : 1); n++) {
            int source = (i + n) % lanes.length;
            if (editing(source)) continue;
            int slot = source * 4 + (simulation ? 1 : 0);
            ItemStack input = inventory.getStackInSlot(slot);
            if (input.isEmpty() || !acceptsInput(i, input)) continue;
            // Mekanism's getTicksD/getEnergyPerTick curves, sampled once for this job.
            double speed = (double) upgradeComponent.getUpgrades(Upgrade.SPEED) / Upgrade.SPEED.getMax();
            double efficiency = (double) upgradeComponent.getUpgrades(Upgrade.ENERGY) / Upgrade.ENERGY.getMax();
            int multiplier = MekanismConfig.general.maxUpgradeMultiplier.get();
            int cost = (int) Math.ceil(baseCost * Math.pow(multiplier, 2 * speed - efficiency));
            if (power.getEnergyStored() < cost) return ENERGY;
            int parallel = parallelism();
            int count = Math.min(Math.min(limit, parallel), input.getCount());
            if (cost > 0) count = Math.min(count, power.getEnergyStored() / cost);
            lane.cost = cost * count;
            lane.ticks = simulation ? -1 : 0;
            // HNN inference/training has a start tick and a separate unpaid completion tick.
            lane.duration = Math.max(1, (int) (runtime * Math.pow(multiplier, -speed)) - (simulation ? 1 : 0));
            lane.held = inventory.extractItem(slot, count, false);
            return RUNNING;
        }
        return INPUT;
    }

    private boolean fits(int slot, ItemStack result) {
        ItemStack current = inventory.getStackInSlot(slot);
        return result.isEmpty() || ((current.isEmpty() || ItemStack.isSameItemSameComponents(current, result))
                && current.getCount() + result.getCount() <= result.getMaxStackSize());
    }

    private void put(int slot, ItemStack result) {
        if (result.isEmpty()) return;
        ItemStack current = inventory.getStackInSlot(slot);
        if (current.isEmpty()) inventory.setStackInSlot(slot, result.copy());
        else current.grow(result.getCount());
    }

    public void dropContents() {
        for (int slot = 0; slot < inventory.getSlots(); slot++) Block.popResource(level, worldPosition, inventory.getStackInSlot(slot));
        for (Lane lane : lanes) Block.popResource(level, worldPosition, lane.held);
    }

    void dropUpgrades() {
        for (Upgrade upgrade : upgradeComponent.getInstalledTypes()) {
            Block.popResource(level, worldPosition, UpgradeUtils.getStack(upgrade, upgradeComponent.getUpgrades(upgrade)));
        }
        Block.popResource(level, worldPosition, upgradeComponent.getUpgradeSlot().getStack());
        Block.popResource(level, worldPosition, upgradeComponent.getUpgradeOutputSlot().getStack());
    }

    public boolean copyStateTo(FactoryBlockEntity target) {
        if (target.simulation != simulation || target.lanes.length < lanes.length || target.power.getMaxEnergyStored() < power.getEnergyStored()) return false;
        var regs = level.registryAccess();
        target.loadAdditional(saveWithoutMetadata(regs), regs);
        target.setChanged();
        return true;
    }

    @Override public void saveAdditional(CompoundTag tag, HolderLookup.Provider regs) {
        super.saveAdditional(tag, regs);
        tag.putString("tier", tier.id());
        tag.put("inventory", inventory.serializeNBT(regs));
        tag.putInt("energy", power.getEnergyStored());
        tag.putInt("first", first);
        tag.putInt("nextInput", nextInput);
        tag.putBoolean("sorting", sorting);
        var jobs = new ListTag();
        for (Lane lane : lanes) {
            var job = new CompoundTag();
            lane.save(job, regs);
            jobs.add(job);
        }
        tag.put("lanes", jobs);
    }

    @Override public void loadAdditional(CompoundTag tag, HolderLookup.Provider regs) {
        super.loadAdditional(tag, regs);
        var jobs = tag.getList("lanes", Tag.TAG_COMPOUND);
        var items = tag.getCompound("inventory");
        int size = items.getInt("Size");
        // Legacy saves had three extra slots after the lanes. Remove them before resizing for a tier change.
        if (size % 4 == 3) {
            items.getList("Items", Tag.TAG_COMPOUND).removeIf(entry -> {
                CompoundTag item = (CompoundTag) entry;
                if (item.getInt("Slot") < size - 3) return false;
                ItemStack stack = ItemStack.parseOptional(regs, item);
                if (stack.getItem() instanceof IUpgradeItem upgrade) {
                    upgradeComponent.addUpgrades(upgrade.getUpgradeType(stack), stack.getCount());
                }
                return true;
            });
        }
        items.putInt("Size", inventory.getSlots());
        inventory.deserializeNBT(regs, items);
        for (int i = 0; i < lanes.length; i++) lanes[i].load(jobs.getCompound(i), regs);
        power.restore(tag.getInt("energy"));
        first = tag.getInt("first");
        nextInput = tag.getInt("nextInput");
        sorting = !tag.contains("sorting") || tag.getBoolean("sorting");
        sortNeeded = true;
        int[] sides = tag.getIntArray("sides");
        if (sides.length == 6) {
            ports.migrate(sides, tag.getBoolean("eject"));
            int mode = tag.getInt(tag.contains("factoryRedstone") ? "factoryRedstone" : "redstone");
            setControlType(RedstoneControl.BY_ID.apply(mode));
        }
    }
}
