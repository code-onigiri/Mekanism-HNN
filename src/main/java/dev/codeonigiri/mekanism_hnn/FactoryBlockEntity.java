package dev.codeonigiri.mekanism_hnn;

import dev.codeonigiri.mek_tier_lib.api.FactoryTierDefinition;
import dev.shadowsoffire.hostilenetworks.Hostile;
import dev.shadowsoffire.hostilenetworks.HostileConfig;
import dev.shadowsoffire.hostilenetworks.data.CachedModel;
import dev.shadowsoffire.hostilenetworks.data.ModelTier;
import dev.shadowsoffire.hostilenetworks.item.DataModelItem;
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
import mekanism.common.tile.component.TileComponentConfig;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import mekanism.common.tile.interfaces.IRedstoneControl.RedstoneControl;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import net.minecraft.core.BlockPos;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.items.ItemStackHandler;

public final class FactoryBlockEntity extends TileEntityConfigurableMachine {
    private static final int RUNNING = 0, UNSET = 1, INPUT = 2, OUTPUT = 3, ENERGY = 4,
            REDSTONE = 5, INVALID = 6, UNTRAINED = 7, MAX_TRAINING = 8;
    private final Upgrade stackUpgrade;
    final net.minecraft.util.RandomSource predictionRandom;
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
        super((simulation ? MekanismHnn.SIMULATION : MekanismHnn.LOOT).get(tier.id()), pos, state);
        this.tier = tier;
        predictionRandom = simulation ? net.minecraft.util.RandomSource.create() : null;
        stackUpgrade = FactoryTiers.supportsStack(tier) ? Upgrade.valueOf("STACK") : null;
        this.simulation = simulation;
        lanes = new Lane[tier.processes()];
        Arrays.setAll(lanes, i -> new Lane());
        inventory = new Storage();
        long capacity = (long) lanes.length * (simulation ? HostileConfig.simPowerCap : HostileConfig.fabPowerCap);
        power = new Power((int) Math.min(Integer.MAX_VALUE, capacity));
        configComponent = new TileComponentConfig(this, TransmissionType.ITEM, TransmissionType.ENERGY);
        ports = new FactoryPorts(this);
        addCapabilityResolver(mekanism.common.capabilities.resolver.BasicCapabilityResolver.constant(
                net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, power));
        ejectorComponent = new TileComponentEjector(this).setOutputData(configComponent, TransmissionType.ITEM);
    }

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
        return stack.is(Hostile.Items.PREDICTION.get()) && DataModelItem.getStoredModel(stack).isBound();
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
            if (locked(i) && !ItemStack.isSameItemSameTags(stack, lane.held) && !refund(i)) return false;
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
        void restore(int amount) { energy = Math.max(0, Math.min(amount, capacity)); }
        void pay(int amount) { energy -= amount; used += amount; }
    }

    private final class Storage extends ItemStackHandler {
        Storage() { super(lanes.length * 4); }
        @Override public int getSlotLimit(int slot) {
            return simulation && slot % 4 == 0 ? 1 : 64;
        }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            if (!simulation) return slot % 4 == 0 && validPrediction(stack);
            if (slot % 4 == 0) return !locked(slot / 4) && stack.is(Hostile.Items.DATA_MODEL.get()) && DataModelItem.getStoredModel(stack).isBound();
            if (slot % 4 == 1 && !stack.isEmpty()) {
                for (int i = 0; i < lanes.length; i++) {
                    if (DataModelItem.matchesInput(getStackInSlot(i * 4), stack)) return true;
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

        void save(CompoundTag tag) {
            if (training) tag.putBoolean("training", true);
            if (!prediction.isEmpty()) {
                tag.put("prediction", prediction.save(new CompoundTag()));
                tag.put("choice", choice.save(new CompoundTag()));
            }
            if (!held.isEmpty()) {
                tag.put("held", held.save(new CompoundTag()));
                tag.putInt("ticks", ticks);
                tag.putInt("duration", duration);
                tag.putInt("cost", cost);
                tag.putInt("roll", roll);
            }
        }

        void load(CompoundTag tag) {
            training = tag.getBoolean("training");
            prediction = ItemStack.of(tag.getCompound("prediction"));
            choice = ItemStack.of(tag.getCompound("choice"));
            held = ItemStack.of(tag.getCompound("held"));
            ticks = tag.getInt("ticks");
            duration = tag.getInt("duration");
            cost = tag.getInt("cost");
            roll = tag.contains("roll") ? tag.getInt("roll") : -1;
        }
    }

    private boolean acceptsInput(int i, ItemStack input) {
        return simulation ? DataModelItem.matchesInput(inventory.getStackInSlot(i * 4), input)
                : ItemStack.isSameItemSameTags(lanes[i].prediction, input);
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
                if (!current.isEmpty() && !ItemStack.isSameItemSameTags(current, input)) continue;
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
                if (!current.isEmpty() && !ItemStack.isSameItemSameTags(current, input)) continue;
                int count;
                if (acceptsInput(i, input)) {
                    count = (available + targets - 1) / targets--;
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

    @Override protected void onUpdateServer() {
        super.onUpdateServer();
        if (sorting && sortNeeded && lanes.length > 1) distributeInputs();
        used = 0;
        boolean active = false;
        if (!mekanism.common.util.MekanismUtils.canFunction(this)) {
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
        if (!stack.is(Hostile.Items.DATA_MODEL.get()) || stack.getCount() != 1) return INVALID;
        var model = new CachedModel(stack, base);
        if (!model.isValid()) return INVALID;
        if (model.getTier() == ModelTier.FAULTY) return UNTRAINED;
        if (lane.training && !canTrain(model)) return MAX_TRAINING;
        if (!lane.training && (!fits(base + 2, model.getModel().baseDrop()) || !fits(base + 3, model.getPredictionDrop()))) return OUTPUT;
        return start(i, lane, 300, model.getModel().simCost(),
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
            var model = new CachedModel(stack, base);
            if (!model.isValid() || model.getTier() == ModelTier.FAULTY || !DataModelItem.matchesInput(stack, lane.held)) return INVALID;
            while (!lane.held.isEmpty()) {
                if (lane.training) {
                    if (!canTrain(model)) return MAX_TRAINING;
                    model.setData(model.getData() + 1);
                } else {
                    if (lane.roll == -1) lane.roll = predictionRandom.nextFloat() <= model.getAccuracy() ? 1 : 0;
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

    private static boolean canTrain(CachedModel model) {
        return HostileConfig.simModelUpgrade != 0 && model.getTier().next() != model.getTier()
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
        return result.isEmpty() || ((current.isEmpty() || ItemStack.isSameItemSameTags(current, result))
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
        target.load(saveWithoutMetadata());
        target.setChanged();
        return true;
    }

    @Override public void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("tier", tier.id());
        tag.put("inventory", inventory.serializeNBT());
        tag.putInt("energy", power.getEnergyStored());
        tag.putInt("first", first);
        tag.putInt("nextInput", nextInput);
        tag.putBoolean("sorting", sorting);
        var jobs = new ListTag();
        for (Lane lane : lanes) {
            var job = new CompoundTag();
            lane.save(job);
            jobs.add(job);
        }
        tag.put("lanes", jobs);
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        var jobs = tag.getList("lanes", Tag.TAG_COMPOUND);
        var items = tag.getCompound("inventory");
        int size = items.getInt("Size");
        // Legacy saves had three extra slots after the lanes. Remove them before resizing for a tier change.
        if (size % 4 == 3) {
            items.getList("Items", Tag.TAG_COMPOUND).removeIf(entry -> {
                CompoundTag item = (CompoundTag) entry;
                if (item.getInt("Slot") < size - 3) return false;
                ItemStack stack = ItemStack.of(item);
                if (stack.getItem() instanceof IUpgradeItem upgrade) {
                    upgradeComponent.addUpgrades(upgrade.getUpgradeType(stack), stack.getCount());
                }
                return true;
            });
        }
        items.putInt("Size", inventory.getSlots());
        inventory.deserializeNBT(items);
        for (int i = 0; i < lanes.length; i++) lanes[i].load(jobs.getCompound(i));
        power.restore(tag.getInt("energy"));
        first = tag.getInt("first");
        nextInput = tag.getInt("nextInput");
        sorting = !tag.contains("sorting") || tag.getBoolean("sorting");
        sortNeeded = true;
        int[] sides = tag.getIntArray("sides");
        if (sides.length == 6) {
            ports.migrate(sides, tag.getBoolean("eject"));
            int mode = tag.getInt(tag.contains("factoryRedstone") ? "factoryRedstone" : "redstone");
            setControlType(RedstoneControl.byIndexStatic(mode));
        }
    }
}
