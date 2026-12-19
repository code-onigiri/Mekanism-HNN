package dev.codeonigiri.mekanism_hnn;

import dev.codeonigiri.mek_tier_lib.api.FactoryTierDefinition;
import mekanism.api.Upgrade;
import mekanism.common.MekanismLang;
import mekanism.common.block.attribute.AttributeUpgradeSupport;
import mekanism.common.block.attribute.AttributeGui;
import mekanism.common.block.attribute.AttributeSideConfig;
import mekanism.common.block.attribute.AttributeStateFacing;
import mekanism.common.block.attribute.Attributes;
import mekanism.common.block.prefab.BlockTile;
import mekanism.common.content.blocktype.BlockTypeTile;
import mekanism.common.registration.impl.TileEntityTypeRegistryObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

public final class FactoryBlock extends BlockTile<FactoryBlockEntity, BlockTypeTile<FactoryBlockEntity>> {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private final FactoryTierDefinition tier;
    private final boolean simulation;

    public FactoryBlock(FactoryTierDefinition tier, TileEntityTypeRegistryObject<FactoryBlockEntity> type,
            boolean simulation) {
        super(blockType(type, tier), Properties.of().strength(3.5F).requiresCorrectToolForDrops());
        this.tier = tier;
        this.simulation = simulation;
        registerDefaultState(stateDefinition.any().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH)
                .setValue(ACTIVE, false));
    }

    private static BlockTypeTile<FactoryBlockEntity> blockType(
            TileEntityTypeRegistryObject<FactoryBlockEntity> tileType, FactoryTierDefinition tier) {
        var type = new BlockTypeTile<>(() -> tileType, MekanismLang.DESCRIPTION_FACTORY);
        type.add(new AttributeGui(() -> MekanismHnn.FACTORY_MENU, null),
                AttributeSideConfig.ELECTRIC_MACHINE, new AttributeStateFacing(), Attributes.REDSTONE,
                FactoryTiers.supportsStack(tier)
                        ? AttributeUpgradeSupport.create(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.valueOf("STACK"))
                        : AttributeUpgradeSupport.SPEED_ENERGY);
        return type;
    }

    public FactoryTierDefinition tier() {
        return tier;
    }

    @Override
    protected ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state,
            net.minecraft.world.level.Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof FactoryBlockEntity factory) {
            FactoryTierDefinition nextTier = AddonTierSupport.upgradeTarget(tier, stack);
            if (nextTier != null && player.mayBuild() && level.mayInteract(player, pos)) {
                var machines = simulation ? MekanismHnn.SIMULATION : MekanismHnn.LOOT;
                var next = machines.get(nextTier.id());
                if (next != null) {
                    FactoryBlock nextBlock = next.block().get();
                    BlockState upgradedState = nextBlock.defaultBlockState()
                            .setValue(HorizontalDirectionalBlock.FACING, state.getValue(HorizontalDirectionalBlock.FACING))
                            .setValue(ACTIVE, state.getValue(ACTIVE));
                    var prepared = nextBlock.newBlockEntity(pos, upgradedState);
                    if (prepared == null || !factory.copyStateTo(prepared)) return ItemInteractionResult.FAIL;

                    factory.upgrading = true;
                    if (!level.setBlock(pos, upgradedState, Block.UPDATE_ALL)) {
                        factory.upgrading = false;
                        return ItemInteractionResult.FAIL;
                    }
                    level.setBlockEntity(prepared);
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                    return ItemInteractionResult.sidedSuccess(level.isClientSide);
                }
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        return defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HorizontalDirectionalBlock.FACING, ACTIVE);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HorizontalDirectionalBlock.FACING, rotation.rotate(state.getValue(HorizontalDirectionalBlock.FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(HorizontalDirectionalBlock.FACING)));
    }

    @Override
    public void onRemove(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, BlockState newState,
            boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof FactoryBlockEntity factory
                && !factory.upgrading && !level.isClientSide) {
            factory.dropContents();
            factory.dropUpgrades();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            net.minecraft.world.level.Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : (world, pos, blockState, blockEntity) -> {
            if (blockEntity instanceof FactoryBlockEntity factory) FactoryBlockEntity.tickServer(world, pos, blockState, factory);
        };
    }
}
