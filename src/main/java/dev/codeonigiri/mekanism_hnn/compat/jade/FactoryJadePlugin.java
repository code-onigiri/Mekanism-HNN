package dev.codeonigiri.mekanism_hnn.compat.jade;

import dev.codeonigiri.mekanism_hnn.FactoryBlock;
import dev.codeonigiri.mekanism_hnn.FactoryBlockEntity;
import dev.codeonigiri.mekanism_hnn.MekanismHnn;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin(MekanismHnn.MOD_ID)
public final class FactoryJadePlugin implements IWailaPlugin, IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    private static final ResourceLocation UID = new ResourceLocation(MekanismHnn.MOD_ID, "factory");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(this, FactoryBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(this, FactoryBlock.class);
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof FactoryBlockEntity factory)) return;
        int lanes = factory.tier().processes();
        int[] stats = new int[2 + lanes * 2];
        stats[0] = factory.energy().getEnergyStored();
        stats[1] = factory.used();
        for (int lane = 0; lane < lanes; lane++) {
            stats[2 + lane * 2] = factory.progress(lane);
            stats[3 + lane * 2] = factory.status(lane);
        }
        data.putIntArray("mekanism_hnn_factory", stats);
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        int[] stats = accessor.getServerData().getIntArray("mekanism_hnn_factory");
        if (stats.length < 2) return;
        tooltip.add(Component.translatableWithFallback("mekanism_hnn.jade.energy", "Energy: %s FE",
                stats[0]));
        tooltip.add(Component.translatableWithFallback("mekanism_hnn.jade.power", "Power usage: %s FE/t",
                stats[1]));
        int count = (stats.length - 2) / 2;
        int running = 0;
        for (int i = 0; i < count; i++) if (stats[3 + i * 2] == 0) running++;
        tooltip.add(Component.translatable("mekanism_hnn.jade.running", running, count));
        if (count > 19) {
            int[] stopped = new int[10];
            for (int lane = 0; lane < count; lane++) stopped[stats[3 + lane * 2]]++;
            for (int reason = 2; reason < stopped.length; reason++) {
                if (stopped[reason] > 0) tooltip.add(Component.translatable("gui.mekanism_hnn.status." + reason)
                        .append(" × " + stopped[reason]));
            }
            return;
        }
        for (int lane = 0; lane < count; lane++) {
            int progress = stats[2 + lane * 2];
            int status = stats[3 + lane * 2];
            if (status == 1 || status == 0 && count > 9) continue;
            Component reason = Component.translatable("gui.mekanism_hnn.status." + status);
            tooltip.add(Component.translatableWithFallback("mekanism_hnn.jade.lane",
                    "Lane %s: %s (%s%%)", lane + 1, reason, progress));
        }
    }
}
