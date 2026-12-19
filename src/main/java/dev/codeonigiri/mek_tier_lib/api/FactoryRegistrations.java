package dev.codeonigiri.mek_tier_lib.api;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Forge registrations shared by the addon's factory families. */
public final class FactoryRegistrations {
    private FactoryRegistrations() {
    }

    public record TierMachine<B extends Block, E extends BlockEntity>(RegistryObject<B> block,
            RegistryObject<Item> item, RegistryObject<BlockEntityType<E>> blockEntityType) implements mekanism.api.providers.IBlockProvider {
        @Override public B getBlock() { return block.get(); }
        @Override public Item asItem() { return item.get(); }
    }

    public static <B extends Block, E extends BlockEntity> Map<String, TierMachine<B, E>> registerTierMachines(
            DeferredRegister<Block> blocks, DeferredRegister<Item> items,
            DeferredRegister<BlockEntityType<?>> blockEntities, String prefix, List<FactoryTierDefinition> tiers,
            Function<FactoryTierDefinition, B> blockFactory,
            TriFunction<FactoryTierDefinition, BlockPos, BlockState, E> entityFactory) {
        Map<String, TierMachine<B, E>> machines = new LinkedHashMap<>();
        for (FactoryTierDefinition tier : tiers) {
            String name = prefix + tier.id();
            RegistryObject<B> block = blocks.register(name, () -> blockFactory.apply(tier));
            RegistryObject<Item> item = items.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
            RegistryObject<BlockEntityType<E>> blockEntity = blockEntities.register(name,
                    () -> BlockEntityType.Builder.of((pos, state) -> entityFactory.apply(tier, pos, state), block.get())
                            .build(null));
            machines.put(tier.id(), new TierMachine<>(block, item, blockEntity));
        }
        return Map.copyOf(machines);
    }

    @FunctionalInterface
    public interface TriFunction<A, B, C, R> {
        R apply(A a, B b, C c);
    }
}
