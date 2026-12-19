# Mekanism-HNN — CurseForge 登録シート

[紹介文（英語・日本語）](description.md) · [アイコンを開く](Mekanism-HNN.png) · [Forge更新履歴](forge-1.20.1.md) · [NeoForge更新履歴](neoforge-1.21.1.md)

画像はリンク先の「Download raw file」から個別に保存できます。Minecraftのファイル欄には下記のJarをそれぞれ登録します。

## 1. プロジェクト

- 作成ページ：https://authors.curseforge.com/project/create
- Game / Class: Minecraft / Mods
- Name: Mekanism-HNN
- Slug候補: `mekanism-hnn`
- Summary: Run Hostile Neural Networks simulations and loot fabrication in parallel with Mekanism-style factories, shared data models and automatic input balancing.
- Avatar: `Mekanism-HNN.png`（400×400、PNG）
- Description: `description.md`（英語→日本語）。Markdownモードで貼り、公開プレビューで見出しとリンクを確認。
- Category候補: Technology → Processing / Automation。追加カテゴリは画面上で選べるものだけを選択。
- License: All Rights Reserved（両Jarのメタデータと同じ）
- Authors: codeonigiri（Mod内表記。プロジェクト所有者には自分のCurseForgeアカウントを使用）
- Source: https://github.com/code-onigiri/Mekanism-HNN
- Issues: https://github.com/code-onigiri/Mekanism-HNN/issues
- アイコンはMinecraft 1.21.1で稼働中のシミュレーションチャンバーを撮影し、正方形に切り抜いて縮小したものです。ギャラリーも実際のゲーム画面です。実装・紹介文・撮影操作にAI支援を利用しています。

## 2. ファイルを2件登録

同じプロジェクト内の別ファイルとして登録し、ローダーとMinecraftバージョンを混ぜないこと。どちらもGitHubではプレリリース扱いのため、Release TypeはBetaを推奨。

| Display Name | Game Version | Loader | Java | File | Changelog |
|---|---|---|---|---|---|
| Mekanism-HNN 0.1.5 — Forge 1.20.1 | 1.20.1 | Forge | 17 | [mekanism_hnn-forge-1.20.1-0.1.5.jar](https://github.com/code-onigiri/Mekanism-HNN/releases/download/v0.1.5-forge-1.20.1/mekanism_hnn-forge-1.20.1-0.1.5.jar) | `forge-1.20.1.md` |
| Mekanism-HNN 0.1.3 — NeoForge 1.21.1 | 1.21.1 | NeoForge | 21 | [mekanism_hnn-0.1.3.jar](https://github.com/code-onigiri/Mekanism-HNN/releases/download/v0.1.3-neoforge-1.21.1/mekanism_hnn-0.1.3.jar) | `neoforge-1.21.1.md` |

## 3. Relations（ファイル別）

- Required Dependency: [Mekanism](https://www.curseforge.com/minecraft/mc-mods/mekanism)、[Hostile Neural Networks](https://www.curseforge.com/minecraft/mc-mods/hostile-neural-networks)、[Placebo](https://www.curseforge.com/minecraft/mc-mods/placebo)、MEK Tier Library。
- **MEK Tier Libraryは別Jarです。** CurseForgeに同名の自作プロジェクトが未登録なら、[ライブラリ](https://github.com/code-onigiri/mek-tier-lib/releases)の両ローダー版を先に公開し、必須依存に指定してください。類似名の別Modは選ばないでください。
- Optional Dependency: Mekanism Extras、Evolved Mekanism、Evolved Mekanism Extras、Just Enough Items (JEI)、Jade。
- Forge 1.20.1のみ任意: Astral Mekanism & Energistics。NeoForge側には指定しないでください。
- 公開前にCurseForgeアプリの新規プロファイルで、各版の必須依存が揃うことを確認してください。

## 4. Gallery（画像と英語キャプション）

- [00-production.png](00-production.png) — Sixteen simulation lanes running from one shared Creeper data model. (NeoForge 1.21.1, Evolved Mekanism Extras)
- [01-shared-model.png](01-shared-model.png) — A 256-lane Astral factory. The green S marks the source; each 1 points back to lane one. (Forge 1.20.1, AME)
- [02-bulk.png](02-bulk.png) — Pick a drop once for every compatible lane, or clear the selection. (NeoForge 1.21.1)
- [03-output.png](03-output.png) — The same gunpowder recipe applied to the last nine lanes after scrolling. (NeoForge 1.21.1)

[登録ガイド](https://support.curseforge.com/en/support/solutions/articles/9000199552) · [審査ポリシー](https://support.curseforge.com/support/solutions/articles/9000197279-project-moderation-policies)
