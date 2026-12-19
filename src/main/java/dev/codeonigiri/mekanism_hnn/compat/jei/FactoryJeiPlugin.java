package dev.codeonigiri.mekanism_hnn.compat.jei;

import dev.codeonigiri.mekanism_hnn.MekanismHnn;
import dev.shadowsoffire.hostilenetworks.jei.LootFabCategory;
import dev.shadowsoffire.hostilenetworks.jei.SimChamberCategory;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
public final class FactoryJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = new ResourceLocation(MekanismHnn.MOD_ID, "jei");

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        MekanismHnn.SIMULATION.values().forEach(factory -> registration.addRecipeCatalyst(
                factory.item().get().getDefaultInstance(), SimChamberCategory.TYPE));
        MekanismHnn.LOOT.values().forEach(factory -> registration.addRecipeCatalyst(
                factory.item().get().getDefaultInstance(), LootFabCategory.TYPE));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        MekanismHnn.SIMULATION.forEach((tier, factory) -> registration.addIngredientInfo(
                factory.item().get(), info(tier, "simulation_factory")));
        MekanismHnn.LOOT.forEach((tier, factory) -> registration.addIngredientInfo(
                factory.item().get(), info(tier, "loot_factory")));
    }

    private static Component info(String tier, String kind) {
        var info = Component.translatable("mekanism_hnn.jei." + kind);
        if (tier.equals("ame_applied")) return Component.translatable("mekanism_hnn.jei.applied." + kind);
        if (tier.startsWith("ame_")) info.append("\n").append(Component.translatable(
                tier.startsWith("ame_astral_") ? "mekanism_hnn.jei.astral" : "mekanism_hnn.jei.ame"));
        return info;
    }
}
