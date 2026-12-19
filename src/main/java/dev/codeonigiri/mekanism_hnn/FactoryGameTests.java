package dev.codeonigiri.mekanism_hnn;

import dev.shadowsoffire.hostilenetworks.Hostile;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(MekanismHnn.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FactoryGameTests {
    private static FactoryBlockEntity place(GameTestHelper test, boolean simulation, String tier, BlockPos pos) {
        test.setBlock(pos, (simulation ? MekanismHnn.SIMULATION : MekanismHnn.LOOT).get(tier).block().get());
        FactoryBlockEntity factory = (FactoryBlockEntity) test.getBlockEntity(pos);
        // HNN 5.x self-aware accuracy is 99.5%; keep accounting tests reproducible.
        if (simulation) factory.predictionRandom.setSeed(0);
        return factory;
    }

    private static DataModel model(String id) {
        return DataModelRegistry.INSTANCE.getValue(new ResourceLocation("hostilenetworks", id));
    }

    private static ItemStack trained(DataModel model) {
        ItemStack stack = new ItemStack(Hostile.Items.DATA_MODEL.get());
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
        var input = sim.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElseThrow(AssertionError::new);
        var generic = sim.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.DOWN).orElseThrow(AssertionError::new);
        for (var factory : List.of(sim, fab)) {
            for (Direction side : Direction.values()) {
                var power = factory.getCapability(ForgeCapabilities.ENERGY, side).orElseThrow(AssertionError::new);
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
        test.assertTrue(input.insertItem(0, new ItemStack(Hostile.Items.PREDICTION_MATRIX.get(), 3), false).isEmpty(), "Shared input rejected");
        fab.inventory().setStackInSlot(9, new ItemStack(Items.GUNPOWDER, 64));
        tick(sim, 301 + 3 * 11); // One item type per native ejector interval.
        tick(fab, 61);
        test.assertTrue(sim.energy().getEnergyStored() == 1_000_000 - 299 * (256 + 512 + 128), "Per-lane HNN FE mismatch");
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
            test.assertTrue(output.is(drops.get(i)) && ItemStack.matches(output, models.get(i).fabDrops().get(0)), "Wrong drop or count on " + i);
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
        sim.inventory().setStackInSlot(1, new ItemStack(Hostile.Items.PREDICTION_MATRIX.get(), 7));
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
        var saved = fab.saveWithoutMetadata();
        fab.toggleSorting();
        fab.load(saved);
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
        var player = test.makeMockSurvivalPlayer();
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
        inv.setStackInSlot(1, new ItemStack(Hostile.Items.PREDICTION_MATRIX.get()));
        var saved = sim.saveWithoutMetadata();
        var legacy = new net.minecraftforge.items.ItemStackHandler(7);
        legacy.setStackInSlot(0, inv.getStackInSlot(0));
        legacy.setStackInSlot(1, inv.getStackInSlot(1));
        legacy.setStackInSlot(4, new ItemStack(MekanismItems.SPEED_UPGRADE.get(), 2));
        legacy.setStackInSlot(5, new ItemStack(MekanismItems.ENERGY_UPGRADE.get(), 3));
        saved.put("inventory", legacy.serializeNBT());
        saved.putIntArray("sides", new int[]{0, 2, 4, 1, 1, 3});
        saved.putBoolean("eject", true);
        saved.putInt("factoryRedstone", 2);
        sim.load(saved);
        sim.energy().receiveEnergy(500_000, false);
        sim.getConfig().getConfig(TransmissionType.ENERGY).setDataType(DataType.INPUT, RelativeSide.RIGHT);
        tick(sim, 60);
        test.assertTrue(sim.progress(0) > 25 && inv.extractItem(0, 1, false).isEmpty(), "Speed upgrade or model lock failed");
        var pos = sim.getBlockPos();
        var installer = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("mekanism", "basic_tier_installer")));
        var player = test.makeMockSurvivalPlayer();
        player.setItemInHand(InteractionHand.MAIN_HAND, installer);
        var result = sim.getBlockState().use(test.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        var upgraded = (FactoryBlockEntity) test.getBlockEntity(BlockPos.ZERO);
        test.assertTrue(result.consumesAction() && installer.isEmpty() && upgraded.tier().processes() == 3, "Native installer failed");
        test.assertTrue(upgraded.energy().getEnergyStored() == sim.energy().getEnergyStored() && upgraded.energy().getEnergyStored() > 50_000, "FE lost");
        var items = upgraded.getConfig().getConfig(TransmissionType.ITEM);
        test.assertTrue(upgraded.progress(0) == sim.progress(0) && items.isEjecting()
                && items.getDataType(RelativeSide.RIGHT) == DataType.INPUT, "Settings or progress lost");
        test.assertTrue(upgraded.getControlType() == RedstoneControl.LOW
                && upgraded.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.WEST).isPresent()
                && upgraded.getCapability(ForgeCapabilities.ENERGY, Direction.WEST).isPresent(),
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
    public static void sharedModel(GameTestHelper test) {
        var sim = place(test, true, "basic", BlockPos.ZERO);
        var inv = sim.inventory();
        var player = test.makeMockSurvivalPlayer();
        player.setPos(sim.getBlockPos().getCenter());
        var menu = new FactoryMenu(1, player.getInventory(), sim);
        var creeper = model("creeper");
        var source = trained(creeper);
        DataModelItem.setData(source, 6);
        inv.setStackInSlot(0, source);
        test.assertFalse(menu.clickMenuButton(player, FactoryMenu.CLEAR), "Shared an immature model");
        DataModelItem.setData(source, 1254);
        test.assertTrue(menu.clickMenuButton(player, FactoryMenu.CLEAR) && menu.modelSource(2) == 0,
                "Self-aware model unavailable on an empty lane");
        sim.energy().receiveEnergy(500_000, false);
        inv.setStackInSlot(1, creeper.input().copyWithCount(3));
        sim.predictionRandom.setSeed(222); // First three draws: .737, .999, .372.
        tick(sim, 301);
        int hits = 0;
        for (int i = 0; i < 3; i++) {
            test.assertTrue(inv.getStackInSlot(4 * i + 1).isEmpty() && inv.extractItem(4 * i + 2, 64, false).getCount() == 1,
                    "Incorrect shared catalyst or generic output count");
            hits += inv.extractItem(4 * i + 3, 64, false).getCount();
        }
        test.assertTrue(hits == 2 && DataModelItem.getIters(source) == 3 && inv.getStackInSlot(4).isEmpty()
                && inv.getStackInSlot(8).isEmpty() && sim.energy().getEnergyStored() == 500_000 - 3 * 299 * creeper.simCost(),
                "Shared attempts were duplicated, rolled together, or not charged individually");

        sim.toggleSorting();
        inv.setStackInSlot(8, trained(model("blaze")));
        inv.setStackInSlot(5, creeper.input().copy());
        tick(sim, 5);
        sim.load(sim.saveWithoutMetadata());
        menu.broadcastChanges();
        test.assertTrue(menu.modelSource(1) == 0 && menu.modelSource(2) == -1 && menu.locked(0) && !sim.locked(0),
                "Shared reference or source lock lost after reload");
        test.assertTrue(menu.clickMenuButton(player, FactoryMenu.CLEAR + 2) && sim.sourceFor(1) == 0
                && inv.extractItem(0, 1, false).isEmpty(), "Switch redirected an active job or released its source");
        tick(sim, 296);
        test.assertTrue(DataModelItem.getIters(inv.extractItem(0, 1, false)) == 4 && sim.sourceFor(1) == 2,
                "Borrowed model not released or charged correctly");
        sim.toggleTraining(1);
        test.assertTrue(sim.sourceFor(1) == -1 && sim.sourceFor(0) == 2, "Sharing leaked into training");
        menu.clickMenuButton(player, FactoryMenu.CLEAR + 2);
        test.assertTrue(sim.sourceFor(0) == -1, "Sharing did not stop");
        menu.removed(player);
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void trainingAndRedstone(GameTestHelper test) {
        var sim = place(test, true, "normal", BlockPos.ZERO);
        ItemStack stack = trained(model("creeper"));
        DataModelItem.setData(stack, 0);
        sim.inventory().setStackInSlot(0, stack);
        sim.inventory().setStackInSlot(1, new ItemStack(Hostile.Items.PREDICTION_MATRIX.get()));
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
        sim.inventory().setStackInSlot(1, new ItemStack(Hostile.Items.PREDICTION_MATRIX.get()));
        sim.energy().receiveEnergy(250_000, false);
        tick(sim, 300);
        sim.inventory().setStackInSlot(3, new ItemStack(Items.STONE, 64));
        tick(sim, 2);
        var saved = sim.saveWithoutMetadata();
        test.assertTrue(saved.getList("lanes", 10).getCompound(0).getInt("roll") == 1 && sim.locked(0), "Roll not retained");
        var restored = place(test, true, "normal", new BlockPos(1, 0, 0));
        restored.load(saved);
        restored.inventory().setStackInSlot(3, ItemStack.EMPTY);
        tick(restored, 2);
        test.assertTrue(restored.energy().getEnergyStored() == sim.energy().getEnergyStored()
                && restored.inventory().getStackInSlot(3).getCount() == 1
                && DataModelItem.getIters(restored.inventory().getStackInSlot(0)) == 1, "Paid job was lost or repeated");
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
            sim.predictionRandom.setSeed(0);
            sim.inventory().setStackInSlot(1, new ItemStack(Hostile.Items.PREDICTION_MATRIX.get(), count));
            tick(sim, 301);
            var predictions = sim.inventory().extractItem(3, 64, false);
            test.assertTrue(predictions.getCount() == count && sim.inventory().extractItem(2, 64, false).getCount() == count
                    && before - sim.energy().getEnergyStored() == 128 * 299 * count, "Simulation batch mismatch " + count);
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
    public static void bulkFabrication(GameTestHelper test) {
        if (!ModList.get().isLoaded("emextras")) {
            test.succeed();
            return;
        }
        var player = test.makeMockSurvivalPlayer();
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
    public static void astralFactories(GameTestHelper test) {
        if (!ModList.get().isLoaded("astral_mekanism")) {
            test.assertFalse(MekanismHnn.LOOT.containsKey("ame_essential"), "AME registered without its mod");
            test.succeed();
            return;
        }
        var creeper = model("creeper");
        var normal = place(test, true, "ame_astral", BlockPos.ZERO);
        normal.inventory().setStackInSlot(0, trained(creeper));
        normal.inventory().setStackInSlot(1, new ItemStack(Hostile.Items.PREDICTION_MATRIX.get(), 2));
        normal.energy().receiveEnergy(500_000, false);
        normal.getComponent().addUpgrades(Upgrade.valueOf("STACK"), 1);
        tick(normal, 1);
        test.assertTrue(normal.laneInput(0).getCount() == 2 && normal.inventory().getStackInSlot(2).isEmpty(),
                "Normal AME tier must retain timed stack processing");

        var sim = place(test, true, "ame_astral_astronomical", new BlockPos(1, 0, 0));
        sim.inventory().setStackInSlot(1020, trained(creeper));
        sim.inventory().setStackInSlot(1021, new ItemStack(Hostile.Items.PREDICTION_MATRIX.get(), 64));
        sim.energy().receiveEnergy(64 * creeper.simCost(), false);
        tick(sim, 1);
        test.assertTrue(sim.used() == 64 * creeper.simCost() && sim.inventory().getStackInSlot(1022).getCount() == 64
                && !sim.locked(255) && !sim.getComponent().supports(Upgrade.SPEED), "Astral simulation batch failed");

        var fab = place(test, false, "ame_astral_astronomical", new BlockPos(2, 0, 0));
        fab.inventory().setStackInSlot(1020, sim.inventory().extractItem(1023, 4, false));
        var player = test.makeMockSurvivalPlayer();
        player.setPos(fab.getBlockPos().getCenter());
        var menu = new FactoryMenu(1, player.getInventory(), fab);
        for (int command : new int[]{-64, -64, -64, -55}) menu.clickMenuButton(player, command);
        test.assertTrue(menu.firstLane() == 247 && menu.clickMenuButton(player, FactoryMenu.CONFIGURE + 8)
                && menu.editingLane() == 255 && menu.clickMenuButton(player, FactoryMenu.CHOOSE), "Cannot select last lane");
        for (int command : new int[]{-128, -128, -128, -119}) menu.clickMenuButton(player, command);
        test.assertTrue(menu.firstLane() == 0, "Cannot scroll back");
        menu.removed(player);
        fab.load(fab.saveWithoutMetadata());
        fab.energy().receiveEnergy(256, false);
        tick(fab, 1);
        test.assertTrue(fab.used() == 256 && fab.inventory().getStackInSlot(1021).getCount() == 32,
                "Astral fabrication exceeded available power");
        fab.energy().receiveEnergy(1024, false);
        tick(fab, 2);
        test.assertTrue(fab.inventory().getStackInSlot(1021).getCount() == 64 && !fab.locked(255)
                && fab.inventory().getStackInSlot(1020).getCount() == 2 && fab.energy().getEnergyStored() == 768,
                "Astral fabrication overcharged or consumed blocked input");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void largeEnergyBuffer(GameTestHelper test) {
        var base = place(test, true, "normal", BlockPos.ZERO);
        var legacy = base.saveWithoutMetadata();
        legacy.putInt("energy", 1_999_872);
        base.load(legacy);
        test.assertTrue(base.storedFE() == 1_999_872 && base.capacityFE() == dev.shadowsoffire.hostilenetworks.HostileConfig.simPowerCap,
                "Old integer FE storage changed");
        if (ModList.get().isLoaded("astral_mekanism")) {
            var sim = place(test, true, "ame_astral_essential", new BlockPos(1, 0, 0));
            var fab = place(test, false, "ame_applied", new BlockPos(2, 0, 0));
            long max = mekanism.api.math.FloatingLong.MAX_VALUE.divideToLong(mekanism.common.config.MekanismConfig.general.forgeConversionRate.get());
            test.assertTrue(sim.capacityFE() == max && fab.capacityFE() == max && max > Integer.MAX_VALUE, "AME capacity truncated");
            var fe = sim.getCapability(ForgeCapabilities.ENERGY, Direction.UP).orElseThrow(AssertionError::new);
            fe.receiveEnergy(Integer.MAX_VALUE, false);
            fe.receiveEnergy(Integer.MAX_VALUE, false);
            sim.inventory().setStackInSlot(0, trained(model("creeper")));
            sim.inventory().setStackInSlot(1, model("creeper").input().copy());
            tick(sim, 1);
            var saved = sim.saveWithoutMetadata();
            sim.load(saved);
            var menu = new FactoryMenu(1, test.makeMockSurvivalPlayer().getInventory(), sim);
            test.assertTrue(menu.energy() == 2L * Integer.MAX_VALUE - 128 && menu.capacity() == max, "FE truncated in processing, NBT or menu");
            saved.putLong("energy", max - 3);
            sim.load(saved);
            test.assertTrue(fe.receiveEnergy(20, true) == 3 && sim.storedFE() == max - 3
                    && fe.receiveEnergy(20, false) == 3 && fe.receiveEnergy(1, false) == 0 && sim.storedFE() == max,
                    "Overflow at AME capacity");
        }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void appliedMachines(GameTestHelper test) {
        if (!ModList.get().isLoaded("astral_mekanism")) {
            test.assertFalse(MekanismHnn.SIMULATION.containsKey("ame_applied"), "Electronic machine without AME");
            test.succeed();
            return;
        }
        var sim = place(test, true, "ame_applied", BlockPos.ZERO);
        var creeper = model("creeper");
        sim.inventory().setStackInSlot(0, trained(creeper));
        sim.inventory().setStackInSlot(1, creeper.input().copy());
        sim.energy().receiveEnergy(100_000, false);
        tick(sim, 1);
        test.assertTrue(sim.status(0) == 9 && sim.used() == 0 && !sim.inventory().getStackInSlot(1).isEmpty(),
                "Disconnected machine consumed inputs");
        var fab = place(test, false, "ame_applied", new BlockPos(1, 0, 0));
        var player = test.makeMockSurvivalPlayer();
        player.setPos(fab.getBlockPos().getCenter());
        var menu = new FactoryMenu(1, player.getInventory(), fab);
        var card = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("astral_mekanism", "item_information_card")));
        menu.setCarried(card);
        test.assertFalse(menu.clickMenuButton(player, FactoryMenu.CONFIGURE), "Unconfigured card accepted");
        CardTest.store(card, creeper.getPredictionDrop());
        test.assertTrue(menu.clickMenuButton(player, FactoryMenu.CONFIGURE)
                && menu.clickMenuButton(player, FactoryMenu.CHOOSE + 1)
                && ItemStack.matches(fab.choice(0), creeper.fabDrops().get(1))
                && ItemStack.matches(fab.networkInput(), creeper.getPredictionDrop())
                && menu.getCarried() == card, "Information card did not configure fabrication");
        menu.setCarried(ItemStack.EMPTY);
        menu.removed(player);
        test.succeed();
    }

    private static class CardTest {
        static void store(ItemStack card, ItemStack prediction) {
            var item = (astral_mekanism.item.recipecard.ItemIngredientCardItem) card.getItem();
            item.getConfigInventory(card).setStack(0, new appeng.api.stacks.GenericStack(
                    appeng.api.stacks.AEItemKey.of(prediction), 1));
        }
    }

    @GameTest(template = "empty")
    public static void appliedStorage(GameTestHelper test) {
        if (ModList.get().isLoaded("astral_mekanism")) AppliedGameTests.run(test);
        else test.succeed();
    }

    @GameTest(template = "empty")
    public static void recipesAndTiers(GameTestHelper test) {
        var mods = ModList.get();
        int expected = 5 + (mods.isLoaded("mekanism_extras") ? 4 : 0) + (mods.isLoaded("evolvedmekanism") ? 5 : 0) + (mods.isLoaded("emextras") ? 4 : 0);
        if (FactoryTiers.RECOVERY) expected = 18;
        if (mods.isLoaded("astral_mekanism")) expected += 21;
        test.assertTrue(MekanismHnn.SIMULATION.size() == expected && MekanismHnn.LOOT.size() == expected, "Incorrect enabled tiers");
        var player = test.makeMockSurvivalPlayer();
        var grid = new TransientCraftingContainer(new CraftingMenu(0, player.getInventory()), 3, 3);
        for (String kind : List.of("simulation", "loot")) {
            var factories = kind.equals("simulation") ? MekanismHnn.SIMULATION : MekanismHnn.LOOT;
            for (var entry : factories.entrySet()) {
                var id = ResourceLocation.fromNamespaceAndPath(MekanismHnn.MOD_ID, kind + "_factory_" + entry.getKey());
                var found = test.getLevel().getRecipeManager().byKey(id);
                if (entry.getKey().equals("creative")) {
                    test.assertTrue(found.isEmpty(), "Creative must not be craftable");
                    continue;
                }
                var recipe = (ShapedRecipe) found.orElseThrow(() -> new AssertionError("Missing " + id));
                for (int i = 0; i < 9; i++) {
                    var choices = recipe.getIngredients().get(i).getItems();
                    test.assertTrue(choices.length > 0, "Empty ingredient " + i + " in " + id);
                    grid.setItem(i, choices[0].copy());
                }
                test.assertTrue(recipe.matches(grid, test.getLevel()) && recipe.assemble(grid, test.getLevel().registryAccess())
                        .is(entry.getValue().asItem()), "Cannot craft " + id);
                boolean fusion = entry.getKey().contains("_") && !entry.getKey().startsWith("ame_");
                boolean entryTier = entry.getKey().matches("ame_(astral_)?essential");
                for (int slot : fusion ? new int[]{3, 5} : entryTier ? new int[]{1, 4} : new int[]{4}) {
                    var clean = grid.getItem(slot);
                    grid.setItem(slot, clean.copy().setHoverName(Component.literal("modified")));
                    test.assertFalse(recipe.matches(grid, test.getLevel()), "Modified machine consumed by " + id);
                    grid.setItem(slot, clean);
                }
            }
        }
        test.succeed();
    }
}
