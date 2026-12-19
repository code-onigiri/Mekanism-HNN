package dev.codeonigiri.mekanism_hnn;

import dev.codeonigiri.mek_tier_lib.api.FactoryTierDefinition;
import java.util.ArrayList;
import java.util.List;
import net.minecraftforge.fml.ModList;

/** Tier data shared by both factory families and datagen. */
public final class FactoryTiers {
    public static final List<FactoryTierDefinition> CORE = List.of(
            new FactoryTierDefinition("normal", 1, 0x808080, 1.0),
            new FactoryTierDefinition("basic", 3, 0xE0A52B, 1.0),
            new FactoryTierDefinition("advanced", 5, 0x4A90E2, 1.0),
            new FactoryTierDefinition("elite", 7, 0x9B59B6, 1.0),
            new FactoryTierDefinition("ultimate", 9, 0xF1C40F, 1.0));

    public static final List<FactoryTierDefinition> OPTIONAL = List.of(
            new FactoryTierDefinition("absolute", 11, 0xE74C3C, 1.0),
            new FactoryTierDefinition("supreme", 13, 0x1ABC9C, 1.0),
            new FactoryTierDefinition("cosmic", 15, 0x3498DB, 1.0),
            new FactoryTierDefinition("infinite", 17, 0xECF0F1, 1.0),
            new FactoryTierDefinition("overclocked", 11, 0xD35400, 1.0),
            new FactoryTierDefinition("quantum", 13, 0x8E44AD, 1.0),
            new FactoryTierDefinition("dense", 15, 0x2C3E50, 1.0),
            new FactoryTierDefinition("multiversal", 17, 0x16A085, 1.0),
            new FactoryTierDefinition("creative", 19, 0xF5F5F5, 1.0),
            new FactoryTierDefinition("absolute_overclocked", 12, 0xFF6B35, 1.0),
            new FactoryTierDefinition("supreme_quantum", 14, 0xC56CF0, 1.0),
            new FactoryTierDefinition("cosmic_dense", 16, 0x4834D4, 1.0),
            new FactoryTierDefinition("infinite_multiversal", 18, 0x7BED9F, 1.0));

    private static final List<FactoryTierDefinition> MX = OPTIONAL.subList(0, 4);
    private static final List<FactoryTierDefinition> EM = OPTIONAL.subList(4, 9);
    private static final List<FactoryTierDefinition> EME = OPTIONAL.subList(9, 13);
    static final List<FactoryTierDefinition> AME = List.of(
            new FactoryTierDefinition("ame_essential", 12, 0xFF22F9, 1),
            new FactoryTierDefinition("ame_basic_standard", 16, 0x5FFFB8, 1),
            new FactoryTierDefinition("ame_advanced", 24, 0xFF806A, 1),
            new FactoryTierDefinition("ame_elite", 32, 0x4BF8FF, 1),
            new FactoryTierDefinition("ame_enchanted_ultimate", 48, 0xF787FF, 1),
            new FactoryTierDefinition("ame_absolute_overclocked", 64, 0x5FFFB8, 1),
            new FactoryTierDefinition("ame_supreme_quantum", 96, 0xFF806A, 1),
            new FactoryTierDefinition("ame_cosmic_dense", 128, 0x4BF8FF, 1),
            new FactoryTierDefinition("ame_infinite_multiversal", 192, 0xF787FF, 1),
            new FactoryTierDefinition("ame_astral", 256, 0xD4A1FF, 1));
    static final List<FactoryTierDefinition> ASTRAL = AME.stream().map(tier -> new FactoryTierDefinition(
            "ame_astral_" + (tier.id().equals("ame_astral") ? "astronomical" : tier.id().substring(4)),
            tier.processes(), tier.tint(), 1)).toList();

    static final FactoryTierDefinition APPLIED = new FactoryTierDefinition("ame_applied", 1, 0xB799FF, 1);

    static boolean instant(FactoryTierDefinition tier) {
        return tier == APPLIED || tier.id().startsWith("ame_astral_");
    }

    // The pre-release prototype registered every optional ID, even in vanilla Mekanism worlds.
    static final boolean RECOVERY = Boolean.getBoolean("mekanism_hnn.recoverTiers");

    static boolean supportsStack(FactoryTierDefinition tier) {
        return (MX.contains(tier) || AME.contains(tier)) && ModList.get().isLoaded("mekanism_extras");
    }

    /** The tiers that can be registered in this mod-loading environment. */
    public static final List<FactoryTierDefinition> ALL = enabled();

    private static List<FactoryTierDefinition> enabled() {
        List<FactoryTierDefinition> tiers = new ArrayList<>(CORE);
        boolean mx = ModList.get().isLoaded("mekanism_extras");
        boolean em = ModList.get().isLoaded("evolvedmekanism");
        if (mx || RECOVERY) tiers.addAll(MX);
        if (em || RECOVERY) tiers.addAll(EM);
        if (RECOVERY || mx && em && ModList.get().isLoaded("emextras")) tiers.addAll(EME);
        if (ModList.get().isLoaded("astral_mekanism")) {
            tiers.addAll(AME);
            tiers.addAll(ASTRAL);
            tiers.add(APPLIED);
        }
        return List.copyOf(tiers);
    }

    private FactoryTiers() {
    }
}
