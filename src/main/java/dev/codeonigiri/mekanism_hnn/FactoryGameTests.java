package dev.codeonigiri.mekanism_hnn;

import dev.shadowsoffire.hostilenetworks.Hostile;
import dev.shadowsoffire.hostilenetworks.HostileConfig;
import dev.shadowsoffire.hostilenetworks.data.DataModel;
import dev.shadowsoffire.hostilenetworks.data.DataModelRegistry;
import dev.shadowsoffire.hostilenetworks.item.DataModelItem;
import java.util.List;
import mekanism.api.Upgrade;
import mekanism.api.RelativeSide;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.interfaces.IRedstoneControl.RedstoneControl;
import mekanism.common.registries.MekanismItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(MekanismHnn.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FactoryGameTests {
    private static FactoryBlockEntity place(GameTestHelper test, boolean simulation, String tier, BlockPos pos) {
        test.setBlock(pos, (simulation ? MekanismHnn.SIMULATION : MekanismHnn.LOOT).get(tier).block().get());
        return (FactoryBlockEntity) test.getBlockEntity(pos);
    }

    private static DataModel model(String id) {
        return DataModelRegistry.INSTANCE.getValue(ResourceLocation.fromNamespaceAndPath("hostilenetworks", id));
    }

    private static ItemStack trained(DataModel model) {
        ItemStack stack = new ItemStack(Hostile.Items.DATA_MODEL.value());
        DataModelItem.setStoredModel(stack, model);
        DataModelItem.setData(stack, 1254);
        return stack;
    }

    private static void tick(FactoryBlockEntity entity, int ticks) {
        for (int i = 0; i < ticks; i++) {
            FactoryBlockEntity.tickServer(entity.getLevel(), entity.getBlockPos(), entity.getBlockState(), entity);
        }
    }

    @GameTest(template = "empty")
    public static void productionLine(GameTestHelper test) {
        var sim = place(test, true, "basic", BlockPos.ZERO);
        var fab = place(test, false, "basic", new BlockPos(1, 0, 0));
        var models = List.of(model("blaze"), model("enderman"), model("creeper"));
        var drops = List.of(Items.BLAZE_ROD, Items.ENDER_PEARL, Items.GUNPOWDER);
        var level = test.getLevel();
        var input = level.getCapability(Capabilities.ItemHandler.BLOCK, sim.getBlockPos(), Direction.UP);
        var generic = level.getCapability(Capabilities.ItemHandler.BLOCK, sim.getBlockPos(), Direction.DOWN);
        for (var factory : List.of(sim, fab)) {
            for (Direction side : Direction.values()) {
                var power = level.getCapability(Capabilities.EnergyStorage.BLOCK, factory.getBlockPos(), side);
                test.assertTrue(power != null && power.receiveEnergy(1, true) == 1 && !power.canExtract(),
                        "Expected FE input only on " + side);
            }
            factory.energy().receiveEnergy(1_000_000, false);
        }
        fab.getConfig().getConfig(TransmissionType.ITEM).setDataType(DataType.INPUT, RelativeSide.RIGHT);
        sim.getConfig().getConfig(TransmissionType.ITEM).setEjecting(true);
        for (int i = 0; i < 3; i++) {
            sim.inventory().setStackInSlot(i * 4, trained(models.get(i)));
            test.assertTrue(fab.select(i, models.get(i).getPredictionDrop(), 0), "Invalid drop configuration");
        }
        test.assertTrue(input.insertItem(0, new ItemStack(Hostile.Items.PREDICTION_MATRIX.value(), 3), false).isEmpty(), "Shared input rejected");
        fab.inventory().setStackInSlot(9, new ItemStack(Items.GUNPOWDER, 64));
        tick(sim, 241 + 3 * 11); // One item type per native ejector interval.
        tick(fab, 61);
        test.assertTrue(sim.energy().getEnergyStored() == 1_000_000 - 239 * (256 + 512 + 128), "Per-lane HNN FE mismatch");
        for (int i = 0; i < 3; i++) {
            test.assertTrue(sim.inventory().getStackInSlot(4 * i + 3).isEmpty(), "Ejected prediction duplicated");
            test.assertTrue(ItemStack.matches(generic.extractItem(i, 64, false), models.get(i).baseDrop()), "Generic output mixed");
            test.assertTrue(DataModelItem.getIters(sim.inventory().getStackInSlot(i * 4)) == 1, "Attempt count mismatch");
        }
        test.assertTrue(fab.inventory().getStackInSlot(9).getCount() == 64 && fab.status(2) == 3, "Full lane not blocked");
        fab.inventory().setStackInSlot(9, ItemStack.EMPTY);
        tick(fab, 61);
        for (int i = 0; i < 3; i++) {
            ItemStack output = fab.inventory().getStackInSlot(4 * i + 1);
            test.assertTrue(output.is(drops.get(i)) && ItemStack.matches(output, models.get(i).fabDrops().getFirst()), "Wrong drop or count on " + i);
        }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void autoDistribution(GameTestHelper test) {
        var sim = place(test, true, "basic", BlockPos.ZERO);
        var fab = place(test, false, "basic", new BlockPos(1, 0, 0));
        var creeper = model("creeper");
        var modelStack = trained(creeper);
        sim.inventory().setStackInSlot(0, modelStack);
        sim.inventory().setStackInSlot(8, trained(creeper));
        sim.inventory().setStackInSlot(1, new ItemStack(Hostile.Items.PREDICTION_MATRIX.value(), 7));
        tick(sim, 1);
        test.assertTrue(sim.inventory().getStackInSlot(0) == modelStack && sim.inventory().getStackInSlot(1).getCount() == 4
                && sim.inventory().getStackInSlot(5).isEmpty() && sim.inventory().getStackInSlot(9).getCount() == 3,
                "Catalysts not balanced across installed models");
        var prediction = creeper.getPredictionDrop();
        fab.select(0, prediction, 0);
        fab.select(1, model("blaze").getPredictionDrop(), 0);
        fab.select(2, prediction, 1);
        fab.toggleSorting();
        fab.inventory().setStackInSlot(0, prediction.copyWithCount(8));
        fab.energy().receiveEnergy(100_000, false);
        tick(fab, 1);
        test.assertTrue(fab.locked(0) && !fab.locked(2) && fab.inventory().getStackInSlot(0).getCount() == 7,
                "Disabled sorting shared a prediction");
        var regs = test.getLevel().registryAccess();
        var saved = fab.saveWithoutMetadata(regs);
        fab.toggleSorting();
        fab.loadWithComponents(saved, regs);
        test.assertFalse(fab.sorting(), "Sorting toggle not saved");
        fab.toggleSorting();
        tick(fab, 1);
        test.assertTrue(fab.locked(2) && fab.inventory().getStackInSlot(0).getCount() == 3
                && fab.inventory().getStackInSlot(4).isEmpty() && fab.inventory().getStackInSlot(8).getCount() == 3,
                "Predictions not balanced by selected model");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void chooseDropBeforeProcessing(GameTestHelper test) {
        var fab = place(test, false, "basic", BlockPos.ZERO);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(fab.getBlockPos().getCenter());
        var menu = new FactoryMenu(1, player.getInventory(), fab);
        var creeper = model("creeper");
        fab.energy().receiveEnergy(100_000, false);
        fab.inventory().setStackInSlot(0, creeper.getPredictionDrop().copy());
        test.assertTrue(menu.clickMenuButton(player, FactoryMenu.CONFIGURE), "Cannot open item selection");
        tick(fab, 80);
        test.assertTrue(!fab.locked(0) && fab.choice(0).isEmpty() && fab.inventory().getStackInSlot(0).getCount() == 1,
                "Opening selector consumed a prediction or chose a default");
        test.assertFalse(menu.clickMenuButton(player, FactoryMenu.CHOOSE + 999), "Accepted unknown drop");
        menu.clickMenuButton(player, FactoryMenu.CHOOSE + 1);
        tick(fab, 10);
        menu.clickMenuButton(player, FactoryMenu.CONFIGURE);
        int energy = fab.energy().getEnergyStored();
        tick(fab, 80);
        test.assertTrue(fab.locked(0) && fab.energy().getEnergyStored() == energy && fab.inventory().getStackInSlot(1).isEmpty(),
                "Running fabrication continued while selecting");
        menu.clickMenuButton(player, FactoryMenu.CANCEL);
        tick(fab, 51);
        test.assertTrue(ItemStack.matches(fab.inventory().getStackInSlot(1), creeper.fabDrops().get(1)),
                "Cancel changed the selected output");
        fab.inventory().setStackInSlot(0, creeper.getPredictionDrop().copy());
        tick(fab, 10);
        test.assertTrue(fab.locked(0), "Expected active fabrication before reset");
        menu.clickMenuButton(player, FactoryMenu.CONFIGURE);
        test.assertTrue(menu.clickMenuButton(player, FactoryMenu.RESET), "Cannot clear selection");
        tick(fab, 80);
        test.assertTrue(!fab.editing(0) && !fab.locked(0) && fab.prediction(0).isEmpty() && fab.choice(0).isEmpty()
                && ItemStack.matches(fab.inventory().getStackInSlot(0), creeper.getPredictionDrop())
                && ItemStack.matches(fab.inventory().getStackInSlot(1), creeper.fabDrops().get(1)), "Reset lost items or resumed");
        test.assertFalse(menu.clickMenuButton(player, FactoryMenu.RESET), "Accepted stale reset");
        menu.clickMenuButton(player, FactoryMenu.CONFIGURE);
        menu.removed(player);
        test.assertFalse(fab.editing(0), "Closing menu left fabrication paused");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void sharedPredictions(GameTestHelper test) {
        var fab = place(test, false, "basic", BlockPos.ZERO);
        var creeper = model("creeper");
        var prediction = creeper.getPredictionDrop();
        for (int i = 0; i < 3; i++) fab.select(i, prediction, i % 2);
        fab.energy().receiveEnergy(100_000, false);
        for (int i = 0; i < 3; i++) {
            fab.inventory().setStackInSlot(0, prediction.copy());
            tick(fab, 63);
            test.assertTrue(ItemStack.matches(fab.inventory().getStackInSlot(i * 4 + 1), creeper.fabDrops().get(i % 2)), "Shared prediction duplicated or starved");
        }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void upgradeWhileRunning(GameTestHelper test) {
        var sim = place(test, true, "normal", BlockPos.ZERO);
        var inv = sim.inventory();
        inv.setStackInSlot(0, trained(model("creeper")));
        inv.setStackInSlot(1, new ItemStack(Hostile.Items.PREDICTION_MATRIX.value()));
        var regs = test.getLevel().registryAccess();
        var saved = sim.saveWithoutMetadata(regs);
        var legacy = new net.neoforged.neoforge.items.ItemStackHandler(7);
        legacy.setStackInSlot(0, inv.getStackInSlot(0));
        legacy.setStackInSlot(1, inv.getStackInSlot(1));
        legacy.setStackInSlot(4, new ItemStack(MekanismItems.SPEED_UPGRADE.get(), 2));
        legacy.setStackInSlot(5, new ItemStack(MekanismItems.ENERGY_UPGRADE.get(), 3));
        saved.put("inventory", legacy.serializeNBT(regs));
        saved.putIntArray("sides", new int[]{0, 2, 4, 1, 1, 3});
        saved.putBoolean("eject", true);
        saved.putInt("factoryRedstone", 2);
        sim.loadWithComponents(saved, regs);
        sim.energy().receiveEnergy(500_000, false);
        sim.getConfig().getConfig(TransmissionType.ENERGY).setDataType(DataType.INPUT, RelativeSide.RIGHT);
        tick(sim, 60);
        test.assertTrue(sim.progress(0) > 25 && inv.extractItem(0, 1, false).isEmpty(), "Speed upgrade or model lock failed");
        var pos = sim.getBlockPos();
        var installer = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("mekanism:basic_tier_installer")));
        var result = ((FactoryBlock) sim.getBlockState().getBlock()).useItemOn(installer, sim.getBlockState(), test.getLevel(), pos,
                test.makeMockPlayer(GameType.SURVIVAL), InteractionHand.MAIN_HAND, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        var upgraded = (FactoryBlockEntity) test.getBlockEntity(BlockPos.ZERO);
        test.assertTrue(result.consumesAction() && installer.isEmpty() && upgraded.tier().processes() == 3, "Native installer failed");
        test.assertTrue(upgraded.energy().getEnergyStored() == sim.energy().getEnergyStored() && upgraded.energy().getEnergyStored() > 50_000, "FE lost");
        var items = upgraded.getConfig().getConfig(TransmissionType.ITEM);
        test.assertTrue(upgraded.progress(0) == sim.progress(0) && items.isEjecting()
                && items.getDataType(RelativeSide.RIGHT) == DataType.INPUT, "Settings or progress lost");
        var level = test.getLevel();
        test.assertTrue(upgraded.getControlType() == RedstoneControl.LOW
                && level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.WEST) != null
                && level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, Direction.WEST) != null,
                "Legacy control mode or independent west-side item/energy configuration lost");
        test.assertTrue(upgraded.getComponent().getUpgrades(Upgrade.SPEED) == 2
                && upgraded.getComponent().getUpgrades(Upgrade.ENERGY) == 3, "Legacy upgrades lost on tier change");
        test.assertTrue(upgraded.inventory().getStackInSlot(4).isEmpty(), "New lane not empty");
        items.setEjecting(false);
        tick(upgraded, 240);
        test.assertTrue(upgraded.inventory().getStackInSlot(3).getCount() == 1, "Reserved input lost or duplicated");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void trainingAndRedstone(GameTestHelper test) {
        var sim = place(test, true, "normal", BlockPos.ZERO);
        ItemStack stack = trained(model("creeper"));
        DataModelItem.setData(stack, 0);
        sim.inventory().setStackInSlot(0, stack);
        sim.inventory().setStackInSlot(1, new ItemStack(Hostile.Items.PREDICTION_MATRIX.value()));
        tick(sim, 1);
        test.assertTrue(sim.status(0) == 7 && !sim.locked(0), "Untrained model consumed resources");
        DataModelItem.setData(stack, 6);
        sim.toggleTraining(0);
        tick(sim, 1);
        test.assertTrue(sim.status(0) == 4 && !sim.locked(0), "No-power start consumed resources");
        sim.energy().receiveEnergy(100_000, false);
        sim.setControlType(RedstoneControl.HIGH);
        tick(sim, 1);
        test.assertTrue(sim.status(0) == 5 && !sim.locked(0), "Redstone start not gated");
        sim.setControlType(RedstoneControl.LOW);
        tick(sim, 301);
        test.assertTrue(DataModelItem.getData(stack) == 7 && DataModelItem.getIters(stack) == 1 && sim.inventory().getStackInSlot(2).isEmpty(), "Training must not produce drops");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void blockedRollAndRestart(GameTestHelper test) {
        var sim = place(test, true, "normal", BlockPos.ZERO);
        sim.inventory().setStackInSlot(0, trained(model("blaze")));
        test.assertFalse(sim.inventory().isItemValid(1, new ItemStack(Items.DIRT)), "Accepted wrong catalyst");
        sim.inventory().setStackInSlot(1, new ItemStack(Hostile.Items.PREDICTION_MATRIX.value()));
        sim.energy().receiveEnergy(250_000, false);
        tick(sim, 240);
        sim.inventory().setStackInSlot(3, new ItemStack(Items.STONE, 64));
        tick(sim, 2);
        var regs = test.getLevel().registryAccess();
        var saved = sim.saveWithoutMetadata(regs);
        test.assertTrue(saved.getList("lanes", 10).getCompound(0).getInt("roll") == 1 && sim.locked(0), "Roll not retained");
        var restored = place(test, true, "normal", new BlockPos(1, 0, 0));
        restored.loadWithComponents(saved, regs);
        restored.inventory().setStackInSlot(3, ItemStack.EMPTY);
        tick(restored, 2);
        test.assertTrue(restored.energy().getEnergyStored() == sim.energy().getEnergyStored()
                && restored.inventory().getStackInSlot(3).getCount() == 1
                && DataModelItem.getIters(restored.inventory().getStackInSlot(0)) == 1, "Paid job was lost or repeated");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void sharedModelAndLargeBuffer(GameTestHelper test) {
        int previous = HostileConfig.simPowerCap;
        FactoryBlockEntity sim;
        try {
            HostileConfig.simPowerCap = 1_500_000_000;
            sim = place(test, true, "basic", BlockPos.ZERO);
        } finally {
            HostileConfig.simPowerCap = previous;
        }
        var regs = test.getLevel().registryAccess();
        var legacy = sim.saveWithoutMetadata(regs);
        legacy.putInt("energy", 1_999_872);
        sim.loadWithComponents(legacy, regs);
        test.assertTrue(sim.storedFE() == 1_999_872, "Lost legacy FE");
        var fe = sim.energy();
        fe.receiveEnergy(Integer.MAX_VALUE, false);
        fe.receiveEnergy(Integer.MAX_VALUE, false);
        test.assertTrue(fe.receiveEnergy(Integer.MAX_VALUE, true) == 4_500_000_000L - sim.storedFE(), "Wrong simulated fill");
        fe.receiveEnergy(Integer.MAX_VALUE, false);
        test.assertTrue(fe.receiveEnergy(1, false) == 0, "Overfilled large buffer");
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(sim.getBlockPos().getCenter());
        var menu = new FactoryMenu(1, player.getInventory(), sim);
        var inv = sim.inventory();
        var source = trained(model("creeper"));
        DataModelItem.setData(source, 6);
        inv.setStackInSlot(0, source);
        test.assertFalse(menu.clickMenuButton(player, FactoryMenu.CLEAR), "Shared an immature model");
        DataModelItem.setData(source, 1254);
        test.assertTrue(menu.clickMenuButton(player, FactoryMenu.CLEAR) && menu.modelSource(2) == 0, "Missing shared source");
        sim.toggleTraining(2);
        test.assertTrue(sim.sourceFor(2) == -1, "Shared into training");
        sim.toggleTraining(2);
        inv.setStackInSlot(1, new ItemStack(Hostile.Items.PREDICTION_MATRIX.value(), 3));
        tick(sim, 5);
        sim.loadWithComponents(sim.saveWithoutMetadata(regs), regs);
        menu.clickMenuButton(player, FactoryMenu.CLEAR);
        test.assertTrue(sim.sourceFor(0) == -1 && sim.sourceFor(1) == 0, "Changed source mid-job");
        tick(sim, 236);
        menu.broadcastChanges();
        test.assertTrue(menu.capacity() == 4_500_000_000L && menu.energy() == menu.capacity() - 3 * 239 * 128,
                "Truncated FE or incorrect shared charge");
        test.assertTrue(DataModelItem.getIters(inv.getStackInSlot(0)) == 3 && inv.getStackInSlot(4).isEmpty()
                && inv.getStackInSlot(8).isEmpty() && sim.sourceFor(1) == -1, "Model copied or not released");
        sim.toggleSorting();
        sim.toggleSharing(0);
        inv.setStackInSlot(5, new ItemStack(Hostile.Items.PREDICTION_MATRIX.value()));
        tick(sim, 1);
        test.assertTrue(!sim.locked(0) && inv.extractItem(0, 1, false).isEmpty(), "Borrowed model extracted");
        menu.removed(player);
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void bulkFabrication(GameTestHelper test) {
        if (!ModList.get().isLoaded("emextras")) {
            test.succeed();
            return;
        }
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var small = place(test, false, "cosmic", BlockPos.ZERO);
        player.setPos(small.getBlockPos().getCenter());
        var single = new FactoryMenu(1, player.getInventory(), small);
        var prediction = model("creeper").getPredictionDrop();
        small.inventory().setStackInSlot(0, prediction.copy());
        single.clickMenuButton(player, FactoryMenu.CONFIGURE);
        test.assertFalse(single.clickMenuButton(player, FactoryMenu.BULK), "Bulk enabled at 15 lanes");
        single.removed(player);

        var fab = place(test, false, "cosmic_dense", new BlockPos(1, 0, 0));
        var menu = new FactoryMenu(2, player.getInventory(), fab);
        fab.inventory().setStackInSlot(0, prediction.copy());
        fab.select(15, prediction, 0);
        fab.select(2, model("blaze").getPredictionDrop(), 0);
        fab.inventory().setStackInSlot(12, model("enderman").getPredictionDrop());
        var other = fab.choice(2).copy();
        menu.clickMenuButton(player, FactoryMenu.CONFIGURE);
        test.assertTrue(menu.clickMenuButton(player, FactoryMenu.BULK) && fab.editing(15)
                && !fab.editing(2) && !fab.editing(3), "Wrong set of lanes paused");
        menu.clickMenuButton(player, FactoryMenu.CANCEL);
        test.assertTrue(!fab.editing(15) && fab.choice(1).isEmpty(), "Cancel changed settings or left a lane paused");
        menu.clickMenuButton(player, FactoryMenu.CONFIGURE);
        menu.clickMenuButton(player, FactoryMenu.BULK);
        menu.clickMenuButton(player, FactoryMenu.CHOOSE + 1);
        for (int i : new int[]{0, 1, 15}) {
            test.assertTrue(!fab.editing(i) && ItemStack.matches(fab.choice(i), model("creeper").fabDrops().get(1)),
                    "Missed bulk choice on lane " + i);
        }
        test.assertTrue(ItemStack.matches(fab.choice(2), other) && fab.choice(3).isEmpty(), "Overwrote another model");
        menu.clickMenuButton(player, FactoryMenu.CONFIGURE);
        menu.clickMenuButton(player, FactoryMenu.BULK);
        menu.clickMenuButton(player, FactoryMenu.RESET);
        test.assertTrue(fab.choice(15).isEmpty() && ItemStack.matches(fab.choice(2), other), "Bulk reset mismatch");
        menu.removed(player);
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void stackUpgradeAccounting(GameTestHelper test) {
        var mx = ModList.get().isLoaded("mekanism_extras");
        String tier = mx ? "infinite" : "ultimate";
        var sim = place(test, true, tier, BlockPos.ZERO);
        var fab = place(test, false, tier, new BlockPos(1, 0, 0));
        var creeper = model("creeper");
        sim.inventory().setStackInSlot(0, trained(creeper));
        fab.select(0, creeper.getPredictionDrop(), 0);
        for (int n : mx ? new int[]{0, 3, 6, 8} : new int[]{0}) {
            int count = 1 << Math.min(n, 6);
            for (var machine : List.of(sim, fab)) {
                machine.energy().receiveEnergy(10_000_000, false);
                if (n > 0) {
                    var component = machine.getComponent();
                    var stack = Upgrade.valueOf("STACK");
                    test.assertTrue(component.supports(stack), "Missing MX stack support");
                    component.addUpgrades(stack, n - component.getUpgrades(stack));
                }
            }
            int before = sim.energy().getEnergyStored();
            sim.inventory().setStackInSlot(1, new ItemStack(Hostile.Items.PREDICTION_MATRIX.value(), count));
            tick(sim, 241);
            var predictions = sim.inventory().extractItem(3, 64, false);
            test.assertTrue(predictions.getCount() == count && sim.inventory().extractItem(2, 64, false).getCount() == count
                    && before - sim.energy().getEnergyStored() == 128 * 239 * count, "Simulation batch mismatch " + count);
            fab.inventory().setStackInSlot(0, predictions);
            before = fab.energy().getEnergyStored();
            tick(fab, 61);
            int produced = 0;
            for (int i = 0; i < count; i++) {
                produced += fab.inventory().extractItem(1, 64, false).getCount();
                tick(fab, 1);
            }
            test.assertTrue(produced == 32 * count && before - fab.energy().getEnergyStored() == 256 * 60 * count
                    && !fab.locked(0), "Loot batch mismatch " + count);
        }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void recipesAndTiers(GameTestHelper test) {
        var mods = ModList.get();
        int expected = 5 + (mods.isLoaded("mekanism_extras") ? 4 : 0) + (mods.isLoaded("evolvedmekanism") ? 5 : 0) + (mods.isLoaded("emextras") ? 4 : 0);
        if (FactoryTiers.RECOVERY) expected = 18;
        test.assertTrue(MekanismHnn.SIMULATION.size() == expected && MekanismHnn.LOOT.size() == expected, "Incorrect enabled tiers");
        for (String kind : List.of("simulation", "loot")) {
            var factories = kind.equals("simulation") ? MekanismHnn.SIMULATION : MekanismHnn.LOOT;
            for (var entry : factories.entrySet()) {
                var id = ResourceLocation.fromNamespaceAndPath(MekanismHnn.MOD_ID, kind + "_factory_" + entry.getKey());
                var found = test.getLevel().getRecipeManager().byKey(id);
                if (entry.getKey().equals("creative")) {
                    test.assertTrue(found.isEmpty(), "Creative must not be craftable");
                    continue;
                }
                var recipe = (ShapedRecipe) found.orElseThrow(() -> new AssertionError("Missing " + id)).value();
                var items = recipe.getIngredients().stream().map(ingredient -> {
                    var choices = ingredient.getItems();
                    test.assertTrue(choices.length > 0, "Empty ingredient in " + id);
                    return choices[0].copy();
                }).toList();
                var grid = CraftingInput.of(3, 3, items);
                test.assertTrue(recipe.matches(grid, test.getLevel()) && recipe.assemble(grid, test.getLevel().registryAccess())
                        .is(entry.getValue().item().get()), "Cannot craft " + id);
                for (int slot : entry.getKey().contains("_") ? new int[]{3, 5} : new int[]{4}) {
                    items.get(slot).set(DataComponents.CUSTOM_NAME, Component.literal("modified"));
                    test.assertFalse(recipe.matches(CraftingInput.of(3, 3, items), test.getLevel()), "Modified machine consumed by " + id);
                    items.get(slot).remove(DataComponents.CUSTOM_NAME);
                }
            }
        }
        test.succeed();
    }
}
