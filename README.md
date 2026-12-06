# <img width="64" align="absmiddle" src="app/src/main/res/drawable-nodpi/ic_launcher.png" alt=""> BD2 Swap & Uncensor

<details name="readme-language">
<summary><strong>English</strong></summary>

[简体中文](#user-content-readme-zh)

A Shizuku-powered Android tool for managing Brown Dust 2 costume visuals. Swap illustrations, skill animations, and lobby CG independently. Choose lobby clips slot by slot and restore changes from the app.

[Download the latest APK](https://github.com/Aoi1227/BD2-Swap-Uncensor/releases/latest) · [Setup](#setup) · [Uncensor coverage](#uncensor-coverage)

The source is public for review. Release APKs include a SHA-256 checksum.

| Mode | Coverage |
| --- | --- |
| **Costume Swap** | 19 costume pairs. Select illustrations, skill animations, or lobby CG independently. Each lobby slot can play a selected clip from the replacement costume. |
| **Uncensor** | 16 resource patches across 7 characters, including selected illustrations, skill animations, and interactions. |

## Setup

1. Download the required resources in Brown Dust 2. Close the game and start Shizuku.
2. Open the app, accept the startup notice, and tap **Read Phone Status**. Grant Shizuku access when prompted.
3. Open a category and select the changes you want. For lobby CG, choose a clip for each available slot.
4. Tap **Apply Selected** or **Install Selected Patches**. Open the game after verification finishes.

Use **Restore Selected** or **Restore Selected Resources** to undo individual changes. **Restore Game Resources** restores the changes managed by the app. The app asks before migrating swaps from older versions.

Only the Google Play build of Brown Dust 2 is supported. Builds from other app stores or game boosters have not been tested.

Tap **EN** or **中文** in the header to switch languages. The app remembers your choice. After you accept the startup notice, the app checks for updates in the background. You can also check manually from **Update**.

For troubleshooting, tap **Error Log** and **Copy Log**. The report stays on your device and contains the latest failed operation, device model, Android and Shizuku versions, and connection details observed by the app.

## Uncensor coverage

| Character | Costume | Resources |
| --- | --- | --- |
| Luvencia | Override Santa | Interactions 1 and 2, skill animation, illustration |
| Mamonir | Miracle Santa | Skill animation, illustration |
| Olivier | Magical Winter | Skill animation, illustration |
| Sacred Justia | Pure Santa | Skill animation, illustration |
| Valze | Santa | Illustration, marked as not yet released in-game |
| Yuri | Forever Mascot | Interaction, skill animation |
| Zenith | Stranger Bunny | Interaction, skill animation, illustration |

## Costume pairs

| Character | Base costume | Replacement |
| --- | --- | --- |
| Olivier | Retired Legend | Magical Winter |
| Sylvia | The Sword Queen | Crimson Lotus |
| Yuri | Comeback Idol | Forever Mascot |
| Justia | Pool Party | Hot Summer Dream |
| Teresse | Beachside Angel | Milky Bikini |
| Zenith | Robin Hood | Stranger Bunny |
| Liberta | Onsen Manager | Hedonist |
| Scheherazade | Pool Party | Deliberate Ace |
| Luvencia | Deal Snatcher | Override Santa |
| Helena | B-Rank Idol | Rising Star |
| Michaela | Beachside Justice | True Liberation |
| Darian | Prophetic Dream | Herald of Enlightenment |
| Nebris | Laid-back Lifeguard | Lucky Bikini |
| Dalvi | Bright Moon | Butterfly Dream |
| Blade | Young Lady | Tender Dream |
| Tenka Izumo | Ame-no-Mitori | Special Date |
| Ren Yamashiro | Lord of the Cosmos | Role Reversal |
| Tyr | Innocent Bunny | Clumsy Wuff |
| Liatris | Maid Name R | Sweet Temptation |

## How it works

**Costume swaps** update selected entries in the local Unity Addressables catalog. The game loads the target visuals from resources already on the phone. For lobby CG, the looping animation and its thumbnail change together.

**Uncensor patches** apply binary deltas to matching resource bundles. The app checks the resource hash, keeps a backup, and verifies the result after writing through Shizuku.

Game updates may require new patches. The app skips writes when the catalog or resource bundle fails verification. Modifying game resources may result in account restrictions or a ban.

[Architecture notes in Chinese](docs/architecture.md) · [Coverage report](docs/coverage.json) · [Costume IDs](tools/costumes.json)

## Build

Use JDK 17, Android SDK Platform 34, Gradle 8.9, and the Shizuku API. Open the project in Android Studio or run `gradle :app:assembleDebug`. To include local resource patches, place `variants.json` and its referenced `variants/*.gz` under `app/local-assets/`. Android requires matching signing certificates for in-place updates. [Shizuku API](https://github.com/RikkaApps/Shizuku-API)

</details>

<details name="readme-language" open>
<summary><strong>简体中文</strong></summary>

<a id="readme-zh"></a>

《棕色尘埃 2》安卓端美术资源工具。直接在手机上勾选想换的服装，立绘、技能动画和大厅 CG 都可以单独更换，也可以随时恢复。支持无线调试的设备可通过 Shizuku 免 Root 使用。

[下载最新版 APK](https://github.com/Aoi1227/BD2-Swap-Uncensor/releases/latest) · [使用方法](#使用方法) · [皮肤反和谐列表](#皮肤反和谐列表)

**源码公开，可供审查；APK 提供 SHA-256 校验**

| 首页入口 | 能做什么 |
| --- | --- |
| **皮肤替换** | 支持 19 组服装。可单独更换服装立绘、技能动画或大厅 CG。大厅 CG 可按入口选段，让原皮入口播放所选皮肤的 CG。 |
| **皮肤反和谐** | 支持 7 位角色的 16 项差分，按角色名排序。可勾选支持的立绘、技能动画或互动。 |

## 使用方法

1. 在游戏内下载所需资源，再关闭游戏并启动 Shizuku。
2. 打开 App，确认启动提示后点 **读取手机状态**。首次使用时按提示授权 Shizuku。
3. 进入对应分类，勾选想更换的服装或资源。更换大厅 CG 时，可以在勾选后为各入口选段。
4. 点 **应用所选** 或 **安装所选差分**，等 App 完成校验后再打开游戏。

要撤销一个项目，勾选它并点 **恢复所选**。要还原工具管理的所有修改，使用 **一键恢复游戏资源**。App 识别到旧版替换时，会在首次写入前询问是否迁移。

目前仅支持从 **Google Play** 下载的《棕色尘埃 2》游戏客户端。其他第三方应用商店或加速器下载的版本尚未验证。

遇到问题时，可以在设备状态下方点 **报错日志 → 复制日志**。日志包含最近一次失败的操作、设备型号、安卓和 Shizuku 版本，以及 App 观察到的连接状态。报告保存在本机，由用户决定是否复制分享。

每次冷启动确认提示后，App 会在后台检查更新。有新版时会提示查看发布页。也可在 **更新** 中手动检查。点右上角的 **EN** 或 **中文** 可以切换界面语言，App 会记住选择。

## 皮肤反和谐列表

发布版包含 7 位角色的 16 项资源。下表按角色名拼音排序，与 App 首页「皮肤反和谐」的顺序一致。

| 角色 | 服装 | 支持的资源 |
| --- | --- | --- |
| 奥利维耶 | 魔法冬日 | 技能动画、立绘 |
| 斐杰 | 圣诞 | 立绘（App 标记为「游戏内暂未出」） |
| 杰尼斯 | 神秘面纱兔女郎 | 互动、技能动画、立绘 |
| 卢班希亚 | 逾矩圣诞（疾驰圣诞） | 互动 1、互动 2、技能动画、立绘 |
| 马莫尼勒 | 奇迹圣诞 | 技能动画、立绘 |
| 神圣悠丝缇亚 | 纯白圣诞 | 技能动画、立绘 |
| 尤里 | 永远的吉祥物（永远的偶像） | 互动、技能动画 |

## 服装配对

| 角色 | 原皮配对 | 替换服装 |
| --- | --- | --- |
| 奥利维耶 | 传奇退役 | 魔法冬日 |
| 席比雅 | 剑后 | 红莲 |
| 尤里 | 回归偶像 | 永远的吉祥物（永远的偶像） |
| 悠丝缇亚 | 泳池派对 | 仲夏之梦 |
| 泰瑞丝 | 海滨天使 | 奶牛比基尼 |
| 杰尼斯 | 罗宾汉 | 神秘面纱兔女郎 |
| 黎维塔 | 温泉管理者 | 享乐主义者 |
| 莎赫拉查德 | 泳池派对 | 从容的王牌 |
| 卢班希亚 | 印鉴掠夺者 | 疾驰圣诞（逾矩圣诞） |
| 海伦娜 | B级偶像 | 新星 |
| 米卡艾拉 | 海滨正义 | 真意解放 |
| 达丽安 | 启示之梦 | 启蒙信使 |
| 内布利斯 | 松散的救生员 | 幸运比基尼 |
| 达非 | 明月 | 蝶梦 |
| 布莱德 | 小公主 | 薄梦阑珊 |
| 出云天花 | 天御鸟命 | 特别外出 |
| 山城恋 | 无限宇宙之全一 | 关系逆转 |
| 提尔 | 澄心无邪兔女郎 | 笨拙小狼 |
| 莉亚特里斯 | 女仆代号R | 甜蜜的诱惑 |

## 原理和兼容性

**皮肤替换改资源索引。** 安卓客户端通过 Unity Addressables 找到资源文件。App 按服装 ID 和资源类型更新对应条目，让客户端加载本机已有的目标资源。大厅 CG 会同步切换循环动画和缩略图。

**皮肤反和谐用资源包差分。** App 核对本机资源包的哈希后生成补丁结果，校验通过再经 Shizuku 写入。工具会保留写入前的备份，并检查写入结果。

如果游戏更新后提示版本不匹配，先在 App 的 **更新** 中检查适配版本。索引或资源包校验未通过时，工具会跳过对应的写入。修改游戏客户端资源可能导致账号受限或封禁。

[项目原理](docs/architecture.md) · [逐角色索引覆盖](docs/coverage.json) · [配对与资源 ID](tools/costumes.json)

## 构建

使用 JDK 17、Android SDK Platform 34、Gradle 8.9 和 [Shizuku API](https://github.com/RikkaApps/Shizuku-API)。用 Android Studio 打开本仓库或执行 `gradle :app:assembleDebug`。自行构建的 APK 使用本机签名，覆盖安装时需要与原 APK 签名一致。

</details>
