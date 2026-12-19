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
| 1.20.1 | Forge 47.4.0 | 10.4.16 | 5.3.3 | 8.6.3 | 0.1.0 Forge |
| 1.21.1 | NeoForge 21.1.234 | 10.7.19 | 6.6.0 | 9.9.0 | 0.1.0 NeoForge |

Mekanism Extras, Evolved Mekanism and Evolved Mekanism Extras unlock additional tiers. On Forge 1.20.1, Astral Mekanism & Energistics also adds factories with up to 256 lanes and Applied machines that use an ME network and Applied Flux.

## 日本語

Mekanism-HNNは、Hostile Neural Networksのシミュレーションとルート製造を並列化するアドオンです。基本ティアは3レーン、究極ティアは9レーン。複数のモブを同時に処理したり、1枚のモデルで同じ予測をまとめて生産したりできます。

### ドロップの作り方

1. シミュレーションチャンバーに育成済みのデータモデルと予測マトリックスを入れ、FEを供給します。
2. モブ固有の予測をルートファブリケータに入れ、矢印から製造品を選びます。選択中はそのレーンの処理が止まります。
3. 面設定・自動分配・自動搬出で材料の受け渡しを自動化できます。

**モデル共有：** 自己認識済みモデルの下の矢印をShift＋クリックします。緑の「S」が共有元、空き枠の数字が共有元のレーン番号です。材料と電力の消費、成功判定はレーンごとに独立しています。共有元の矢印をもう一度Shift＋クリックすると解除できます。

**一括設定：** 16レーン以上のルートファブリケータでは、同じ予測を使うレーンと空きレーンにまとめて製造品を設定できます。画面外のレーンも対象です。レーン上でホイールを回すか、下のスクロールバーをドラッグすると表示範囲を変えられます。

### 導入方法

上の表からMinecraftのバージョンに合う本体と前提Mod 4つを選び、クライアントとサーバーの両方に導入してください。

Mekanism Extras、Evolved Mekanism、Evolved Mekanism Extrasで上位ティアが追加されます。Forge 1.20.1版では、Astral Mekanism & Energisticsを導入すると最大256レーンの工場と、MEネットワークとApplied Fluxを使う電子式機械も利用できます。
