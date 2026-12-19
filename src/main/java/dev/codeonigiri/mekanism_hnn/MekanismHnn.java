package dev.codeonigiri.mekanism_hnn;

import dev.codeonigiri.mek_tier_lib.api.FactoryRegistrations;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import mekanism.common.registration.impl.ContainerTypeDeferredRegister;
import mekanism.common.registration.impl.ContainerTypeRegistryObject;
import mekanism.common.registration.impl.TileEntityTypeRegistryObject;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.network.chat.Component;

@Mod(MekanismHnn.MOD_ID)
public final class MekanismHnn {
    public static final String MOD_ID = "mekanism_hnn";
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    public static final ContainerTypeDeferredRegister MENUS = new ContainerTypeDeferredRegister(MOD_ID);
    public static final ContainerTypeRegistryObject<FactoryMenu> FACTORY_MENU =
            MENUS.register("factory", FactoryBlockEntity.class, FactoryMenu::new);

    public static final Map<String, FactoryRegistrations.TierMachine<FactoryBlock, FactoryBlockEntity>> SIMULATION =
            FactoryRegistrations.registerTierMachines(BLOCKS, ITEMS, BLOCK_ENTITIES, "simulation_factory_",
                    FactoryTiers.ALL, tier -> new FactoryBlock(tier, tileType(tier.id(), true), true),
                    (tier, pos, state) -> new FactoryBlockEntity(pos, state, tier, true));

    public static final Map<String, FactoryRegistrations.TierMachine<FactoryBlock, FactoryBlockEntity>> LOOT =
            FactoryRegistrations.registerTierMachines(BLOCKS, ITEMS, BLOCK_ENTITIES, "loot_factory_",
                    FactoryTiers.ALL, tier -> new FactoryBlock(tier, tileType(tier.id(), false), false),
                    (tier, pos, state) -> new FactoryBlockEntity(pos, state, tier, false));

    private static TileEntityTypeRegistryObject<FactoryBlockEntity> tileType(String id, boolean simulation) {
        var machine = (simulation ? SIMULATION : LOOT).get(id);
        return new TileEntityTypeRegistryObject<>(machine.blockEntityType().getKey());
    }

    public MekanismHnn(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        var tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
        tabs.register("factories", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + MOD_ID))
                .icon(() -> SIMULATION.get("basic").item().get().getDefaultInstance())
                .displayItems((parameters, output) -> {
                    for (var tier : FactoryTiers.ALL) {
                        output.accept(SIMULATION.get(tier.id()).item().get());
                        output.accept(LOOT.get(tier.id()).item().get());
                    }
                }).build());
        tabs.register(modEventBus);
        modEventBus.addListener(RegisterCapabilitiesEvent.class, MekanismHnn::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        SIMULATION.values().forEach(machine -> registerCapabilities(event, machine));
        LOOT.values().forEach(machine -> registerCapabilities(event, machine));
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event,
            FactoryRegistrations.TierMachine<FactoryBlock, FactoryBlockEntity> machine) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, machine.blockEntityType().get(),
                (be, side) -> be.ports.energy(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, machine.blockEntityType().get(),
                (be, side) -> be.ports.items(side));
    }
}
