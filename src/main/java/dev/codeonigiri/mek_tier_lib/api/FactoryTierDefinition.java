package dev.codeonigiri.mek_tier_lib.api;

import java.util.Objects;

/**
 * Data shared by a factory tier's registrations and data generation.
 *
 * @param id          registry path (for example, {@code overclocked})
 * @param processes   number of parallel processes supported by the tier
 * @param tint        RGB tint used for the tier's masked texture regions
 * @param energyScale relative energy-use multiplier; interpretation is left to the machine
 */
public record FactoryTierDefinition(String id, int processes, int tint, double energyScale) {

    public FactoryTierDefinition {
        Objects.requireNonNull(id, "id");
        if (!id.matches("[a-z0-9_./-]+")) {
            throw new IllegalArgumentException("Tier id must be a valid registry path: " + id);
        }
        if (processes < 1) {
            throw new IllegalArgumentException("A factory tier must support at least one process");
        }
        if (!Double.isFinite(energyScale) || energyScale <= 0) {
            throw new IllegalArgumentException("Energy scale must be finite and greater than zero");
        }
        tint &= 0xFFFFFF;
    }

    public int red() {
        return (tint >> 16) & 0xFF;
    }

    public int green() {
        return (tint >> 8) & 0xFF;
    }

    public int blue() {
        return tint & 0xFF;
    }
}
