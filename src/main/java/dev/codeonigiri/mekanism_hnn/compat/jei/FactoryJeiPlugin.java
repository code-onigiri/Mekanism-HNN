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
    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(MekanismHnn.MOD_ID, "jei");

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
        MekanismHnn.SIMULATION.values().forEach(factory -> registration.addIngredientInfo(
                factory.item().get(),
                Component.translatableWithFallback("mekanism_hnn.jei.simulation_factory",
                        "Processes Data Models using matching inputs, energy, and catalysts. Use the Factory Installer to upgrade.")));
        MekanismHnn.LOOT.values().forEach(factory -> registration.addIngredientInfo(
                factory.item().get(),
                Component.translatableWithFallback("mekanism_hnn.jei.loot_factory",
                        "Fabricates selected drops from model predictions using energy. Use the Factory Installer to upgrade.")));
    }
}
