package dev.codeonigiri.mekanism_hnn;

import dev.codeonigiri.mek_tier_lib.api.FactoryTierDefinition;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

/** Resolves native tier installers without linking to optional add-on classes. */
public final class AddonTierSupport {
    private static final Map<String, FactoryTierDefinition> TIERS = FactoryTiers.ALL.stream()
            .collect(Collectors.toUnmodifiableMap(FactoryTierDefinition::id, Function.identity()));

    private AddonTierSupport() {
    }

    public static boolean acceptsInstaller(ItemStack stack, FactoryTierDefinition tier) {
        String id = tier.id();
        if (id.startsWith("ame_")) {
            int index = (FactoryTiers.instant(tier) ? FactoryTiers.ASTRAL : FactoryTiers.AME).indexOf(tier);
            return index > 0 && isAmeInstaller(stack, FactoryTiers.ASTRAL.get(index).id().substring("ame_astral_".length()));
        }
        if (id.equals("creative")) return false;
        String mod = switch (id) {
            case "normal", "basic", "advanced", "elite", "ultimate" -> "mekanism";
            case "absolute", "supreme", "cosmic", "infinite" -> "mekanism_extras";
            case "overclocked", "quantum", "dense", "multiversal" -> "evolvedmekanism";
            case "absolute_overclocked", "supreme_quantum", "cosmic_dense", "infinite_multiversal" -> "emextras";
            default -> null;
        };
        return mod != null && (mod.equals("mekanism") || ModList.get().isLoaded(mod))
                && stack.is(BuiltInRegistries.ITEM.get(new ResourceLocation(mod, id + "_tier_installer")));
    }

    private static boolean isAmeInstaller(ItemStack stack, String name) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem())
                .equals(new ResourceLocation("astral_mekanism", name + "_tier_installer"));
    }

    public static FactoryTierDefinition upgradeTarget(FactoryTierDefinition current, ItemStack installer) {
        if (current.id().startsWith("ame_")) {
            var chain = FactoryTiers.instant(current) ? FactoryTiers.ASTRAL : FactoryTiers.AME;
            int index = chain.indexOf(current);
            if (index < 0 || index + 1 == chain.size()) return null;
            if (isAmeInstaller(installer, "astronomical_max")) return chain.get(chain.size() - 1);
            var next = chain.get(index + 1);
            return acceptsInstaller(installer, next) ? next : null;
        }
        String[] candidates = switch (current.id()) {
            case "normal" -> new String[] {"basic"};
            case "basic" -> new String[] {"advanced"};
            case "advanced" -> new String[] {"elite"};
            case "elite" -> new String[] {"ultimate"};
            case "ultimate" -> new String[] {"absolute", "overclocked"};
            case "absolute" -> new String[] {"supreme", "absolute_overclocked"};
            case "supreme" -> new String[] {"cosmic", "supreme_quantum"};
            case "cosmic" -> new String[] {"infinite", "cosmic_dense"};
            case "infinite" -> new String[] {"infinite_multiversal"};
            case "overclocked" -> new String[] {"quantum", "absolute_overclocked"};
            case "quantum" -> new String[] {"dense", "supreme_quantum"};
            case "dense" -> new String[] {"multiversal", "cosmic_dense"};
            case "multiversal" -> new String[] {"infinite_multiversal"};
            case "absolute_overclocked" -> new String[] {"supreme_quantum"};
            case "supreme_quantum" -> new String[] {"cosmic_dense"};
            case "cosmic_dense" -> new String[] {"infinite_multiversal"};
            default -> new String[0];
        };
        for (String id : candidates) {
            FactoryTierDefinition tier = TIERS.get(id);
            if (tier != null && acceptsInstaller(installer, tier)) return tier;
        }
        return null;
    }
}
