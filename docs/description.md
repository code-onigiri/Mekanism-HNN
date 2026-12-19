# Mekanism-HNN

Run several Hostile Neural Networks simulations in one Mekanism-style machine. Give each lane a different mob, or share one Self-Aware model across empty lanes to produce more of the same prediction.

## From a data model to a drop

1. Put a trained data model in a Simulation Chamber, supply Prediction Matrices and connect FE. Each lane consumes its own materials and rolls for a prediction independently.
2. Feed a mob prediction into a Loot Fabricator. Click the arrow to pick an output. The lane pauses while you choose, so it won't spend the prediction on the wrong drop.
3. Use side configuration, automatic input balancing and auto-ejection to connect the two machines. Basic machines have three lanes; Ultimate machines have nine.

**Sharing a model:** Shift-click the arrow under a Self-Aware model. A green **S** marks the source. Numbers show which lane supplies the model. Lanes with their own model and lanes in training are left alone. Shift-click the source again to stop sharing.

**Setting up a large factory:** Scroll over the lanes or drag the horizontal scrollbar. Hidden lanes keep running. On Loot Fabricators with 16 or more lanes, enable bulk selection to apply a drop to compatible lanes, including those off screen. Lanes configured for a different prediction are skipped.

## Installation

Install Mekanism-HNN, **Mekanism**, **Hostile Neural Networks**, **Placebo** and **MEK Tier Library** on both the client and the server. Use the matching loader for every mod.

- **Minecraft 1.20.1 — Forge 47.4.0, Java 17.** Tested with Mekanism 10.4.16, HNN 5.3.3, Placebo 8.6.3 and MEK Tier Library 0.1.0 for Forge.
- **Minecraft 1.21.1 — NeoForge 21.1.234, Java 21.** Tested with Mekanism 10.7.19, HNN 6.6.0, Placebo 9.9.0 and MEK Tier Library 0.1.0 for NeoForge.

Mekanism Extras, Evolved Mekanism and Evolved Mekanism Extras unlock additional tiers. JEI and Jade are optional.

**Forge 1.20.1 only:** [Astral Mekanism & Energistics](https://www.curseforge.com/minecraft/mc-mods/astral-mekanism) adds two factory lines with up to 256 lanes and Applied machines that use an ME network and Applied Flux. AME is not required for the base machines.

Formerly called **Mekanism Neural Factories**. When updating, replace the old Jar instead of installing both. The mod ID remains `mekanism_hnn`.

[Source and setup guide](https://github.com/code-onigiri/Mekanism-HNN) · [Report an issue](https://github.com/code-onigiri/Mekanism-HNN/issues)

---

## 日本語

Mekanism-HNNは、Hostile Neural Networksのシミュレーションとルート製造を1台で並列処理できるアドオンです。基本ティアは3レーン、究極ティアは9レーン。複数のモブを並べることも、1種類の予測をまとめて生産することもできます。

1. シミュレーションチャンバーに育成済みのデータモデルと予測マトリックスを入れ、FEを供給します。
2. モブ固有の予測をルートファブリケータに入れ、矢印から製造品を選びます。選択中はそのレーンの処理が止まります。
3. 面設定・自動分配・自動搬出を使って、2台を配管でつなげます。

**モデル共有：** 自己認識済みモデルの下の矢印をShift＋クリックすると、緑の「S」が付いたレーンのモデルを空きレーンから参照できます。育成中や別モデルのあるレーンは対象外です。材料・電力の消費と成功判定は各レーンで独立しています。

**一括設定：** 16レーン以上のルートファブリケータでは、同じ予測を使うレーンと空きレーンにまとめて製造品を設定できます。画面外のレーンも対象です。別の予測が設定されたレーンは上書きしません。

**導入：** 1.20.1はForge、1.21.1はNeoForgeです。本体とMekanism、Hostile Neural Networks、Placebo、MEK Tier Libraryをクライアントとサーバーの両方に導入してください。最大256レーンのAME連携と電子式機械はForge 1.20.1版限定です。
