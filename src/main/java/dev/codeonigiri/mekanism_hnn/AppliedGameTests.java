package dev.codeonigiri.mekanism_hnn;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.glodblock.github.appflux.common.me.key.FluxKey;
import com.glodblock.github.appflux.common.me.key.type.EnergyType;
import dev.shadowsoffire.hostilenetworks.HostileConfig;
import dev.shadowsoffire.hostilenetworks.Hostile;
import dev.shadowsoffire.hostilenetworks.data.DataModelRegistry;
import dev.shadowsoffire.hostilenetworks.item.DataModelItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

// Keep optional APIs out of the class scanned by Forge on an installation without AME.
final class AppliedGameTests {
    static void run(GameTestHelper test) {
        var center = new BlockPos(1, 0, 1);
        test.setBlock(center, AEBlocks.DRIVE.block());
        test.setBlock(center.above(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        var drive = (DriveBlockEntity) test.getBlockEntity(center);
        var cells = drive.getInternalInventory();
        cells.setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        cells.setItemDirect(1, new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("appflux", "fe_16m_cell"))));
        test.setBlock(center.west(), MekanismHnn.SIMULATION.get("ame_applied").block().get());
        test.setBlock(center.east(), MekanismHnn.LOOT.get("ame_applied").block().get());
        var sim = (AppliedFactoryBlockEntity) test.getBlockEntity(center.west());
        var fab = (AppliedFactoryBlockEntity) test.getBlockEntity(center.east());
        var creeper = DataModelRegistry.INSTANCE.getValue(new ResourceLocation("hostilenetworks", "creeper"));
        var model = new ItemStack(Hostile.Items.DATA_MODEL.get());
        DataModelItem.setStoredModel(model, creeper);
        DataModelItem.setData(model, 1254);
        sim.predictionRandom.setSeed(0);
        sim.inventory().setStackInSlot(0, model);
        fab.select(0, creeper.getPredictionDrop(), 1);
        test.runAfterDelay(60, () -> {
            test.assertTrue(sim.getMainNode().isActive() && fab.getMainNode().isActive(), "ME grid did not connect");
            var me = drive.getMainNode().getGrid().getStorageService().getInventory();
            var source = IActionSource.empty();
            var fe = FluxKey.of(EnergyType.FE);
            long energy = 96L * (creeper.simCost() + HostileConfig.fabPowerCost) + 1;
            test.assertTrue(me.insert(fe, energy, Actionable.MODULATE, source) == energy, "Flux cell not mounted");
            test.assertTrue(me.insert(AEItemKey.of(creeper.input()), 96, Actionable.MODULATE, source) == 96, "Item cell not mounted");
            test.runAfterDelay(5, () -> {
                long output = me.extract(AEItemKey.of(creeper.fabDrops().get(1)), 1000, Actionable.SIMULATE, source);
                long generic = me.extract(AEItemKey.of(creeper.baseDrop()), 1000, Actionable.SIMULATE, source);
                test.assertTrue(DataModelItem.getIters(model) == 96 && generic == 96 && output == 96L * creeper.fabDrops().get(1).getCount(),
                        "Single-model ME production failed: attempts=" + DataModelItem.getIters(model) + ", generic=" + generic + ", loot=" + output);
                long remaining = me.extract(fe, energy, Actionable.SIMULATE, source);
                test.assertTrue(remaining == 1, "ME energy mismatch: " + remaining + " FE left");
                test.succeed();
            });
        });
    }
}
