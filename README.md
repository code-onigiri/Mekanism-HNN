<img src="src/main/resources/mekanism-hnn.png" width="112" alt="Mekanism-HNN" align="right">

# Mekanism-HNN

Hostile Neural Networks（HNN）のシミュレーションとルート製造を、Mekanismの工場のように並列化するMinecraft Modです。1台で複数のモブを処理でき、面設定や自動分配で搬入・搬出を管理できます。

## ダウンロード

Minecraftのバージョンに合わせて、**本体とMEK Tier Libraryの両方**を選んでください。各リリースの **Assets** から `.jar` を取得します。

| Minecraft | ローダー / Java | 本体 | MEK Tier Library | ソース |
|---|---|---|---|---|
| 1.20.1 | Forge 47 / Java 17 | [0.1.5](https://github.com/code-onigiri/Mekanism-HNN/releases/tag/v0.1.5-forge-1.20.1) | [Forge版](https://github.com/code-onigiri/mek-tier-lib/releases/tag/v0.1.0-forge-1.20.1) | [1.20.1](https://github.com/code-onigiri/mekanism-hnn/tree/1.20.1) |
| 1.21.1 | NeoForge 21.1 / Java 21 | [0.1.3](https://github.com/code-onigiri/Mekanism-HNN/releases/tag/v0.1.3-neoforge-1.21.1) | [NeoForge版](https://github.com/code-onigiri/mek-tier-lib/releases/tag/v0.1.0) | [main](https://github.com/code-onigiri/mekanism-hnn/tree/main) |

本体とライブラリに加えて、[Mekanism](https://www.curseforge.com/minecraft/mc-mods/mekanism)、[Hostile Neural Networks](https://www.curseforge.com/minecraft/mc-mods/hostile-neural-networks)、[Placebo](https://www.curseforge.com/minecraft/mc-mods/placebo) が必要です。動作確認に使用したバージョンは以下のとおりです。

| Minecraft | Mekanism | HNN | Placebo |
|---|---|---|---|
| 1.20.1 | 10.4.16 | 5.3.3 | 8.6.3 |
| 1.21.1 | 10.7.19 | 6.6.0 | 9.9.0 |

すべてのJarを `mods` フォルダに入れます。マルチプレイではサーバーとクライアントの両方に同じ構成を導入してください。更新時は旧版の本体Jarを差し替えます。

## 最初の工場を動かす

1. **シミュレーションチャンバー**に育成済みデータモデルと予測マトリックスを入れ、FEを供給します。モブ固有の予測が出る確率はモデルの成長度で決まります。
2. **ルートファブリケータ**にモブ固有の予測を入れ、矢印をクリックして製造するアイテムを選びます。
3. Basic以上では複数レーンが同時に動きます。自動分配をオンにすると材料が分配されます。自動化する際は面設定で搬入・搬出先を指定してください。

## 両バージョン共通の操作

- **モデル共有**：自己認識済みモデルの下の矢印を `Shift`＋クリック。緑の `S` が共有元、空き枠の数字が参照先です。もう一度同じ操作で解除します。別モデルのあるレーンと育成中のレーンは対象外です。材料の消費と成功判定は各レーンで独立しています。
- **製造品の変更**：選択画面で「なし（設定を解除）」を選ぶと設定を解除できます。16レーン以上では「一括設定」も使えます。
- **表示の切り替え**：10レーン以上ではレーン上のホイールか下のスクロールバーで移動します。画面外でも処理は続きます。

## 蓄電と追加Mod

通常機の蓄電上限はHNNの機械1台分の設定値 × レーン数です。NeoForge 1.21.1版の0.1.1から、合計が2,147,483,647 FEを超えても蓄電・保存・表示できます。HNNの標準設定での容量は変わりません。

### Astral Mekanism & Energistics（Forge 1.20.1のみ・任意）

[AME](https://www.curseforge.com/minecraft/mc-mods/astral-mekanism) とその依存Modを導入すると、次の機械が追加されます。レシピはJEIで確認できます。

| 系列 | 特徴 |
|---|---|
| 通常型 | 12〜256レーン。HNNの処理時間を基準に、アップグレードで高速化できます。 |
| 天体型 | 12〜256レーン。電力と材料、出力の空きが許す分を毎ティック処理します。 |
| 電子式 | MEネットワークから材料とApplied FluxのFEを取り出し、製造品をME倉庫に戻します。接続が切れると停止します。 |

0.1.3から天体型と電子式の蓄電上限はAMEの天体型と同じです。FE換算値はMekanismの設定で変わります。通常型の容量は従来どおりレーン数に比例します。

[CurseForge掲載用の紹介文・アイコン・スクリーンショット](docs/)

## 開発環境

対象のブランチで、リポジトリの `flake.nix` を使います。

```sh
nix develop --command gradle build
nix develop --command gradle runClient
```

Jarの出力先は `build/libs/` です。Forge版の開発クライアントにはAMEが含まれます。AMEなしで試す場合は `nix develop --command gradle runClient -PwithoutAME` を使い、AME入りのワールドとは分けてください。

不具合は [Issues](https://github.com/code-onigiri/mekanism-hnn/issues) に、Minecraft・ローダー・関連Modのバージョン、再現手順、該当ログを添えて報告してください。
