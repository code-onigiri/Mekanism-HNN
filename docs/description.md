# Mekanism-HNN

Run several Hostile Neural Networks simulations in one machine. Give each lane a different mob or use one Self-Aware model to produce more of the same prediction. Basic machines have three lanes and Ultimate machines have nine.

## Making drops

1. Put a trained data model and Prediction Matrices in a Simulation Chamber and supply FE.
2. Feed a mob prediction into a Loot Fabricator. Click the arrow to choose a drop. The lane pauses while you choose.
3. Use side configuration, automatic input balancing and auto-ejection to move materials between machines.

**Share a model:** Shift-click the arrow under a Self-Aware model. A green **S** marks the source. The number in each empty slot points to the source lane. Each lane consumes its own materials and energy and rolls independently. Shift-click the source again to stop sharing.

**Configure multiple lanes:** Scroll over the lanes or drag the horizontal scrollbar. On Loot Fabricators with 16 or more lanes, turn on **Apply to all** to set the drop for empty lanes and lanes using the same prediction, including those off screen.

## Installation

Install Mekanism-HNN and the four required mods below on both client and server.

| Minecraft | Loader | Mekanism | Hostile Neural Networks | Placebo | MEK Tier Library |
|---|---|---|---|---|---|
| 1.20.1 | Forge 47.4.0 | 10.4.16 | 5.3.3 | 8.6.3 | [0.1.0 Forge](https://github.com/code-onigiri/mek-tier-lib/releases/tag/v0.1.0-forge-1.20.1) |
| 1.21.1 | NeoForge 21.1.234 | 10.7.19 | 6.6.0 | 9.9.0 | [0.1.0 NeoForge](https://github.com/code-onigiri/mek-tier-lib/releases/tag/v0.1.0) |

Mekanism Extras, Evolved Mekanism and Evolved Mekanism Extras unlock additional tiers. On Forge 1.20.1, Astral Mekanism & Energistics also adds factories with up to 256 lanes and Applied machines that use an ME network and Applied Flux.

