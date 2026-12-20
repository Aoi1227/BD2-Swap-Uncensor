# <img width="64" align="absmiddle" src="app/src/main/res/drawable-nodpi/ic_launcher.png" alt=""> BD2 Swap & Uncensor

[简体中文](README.md) · **English**

A Shizuku-powered Android tool for managing Brown Dust 2 costume visuals. Swap illustrations, skill animations, and lobby CG independently. Choose lobby clips slot by slot and restore changes from the app.

[Download the latest APK](https://github.com/Aoi1227/BD2-Swap-Uncensor/releases/latest) · [Setup](#setup) · [Uncensor coverage](#uncensor-coverage)

The source is public for review. Release APKs include a SHA-256 checksum.

| Mode | Coverage |
| --- | --- |
| **Costume Swap** | 21 costume pairs. Select illustrations, skill animations, or lobby CG independently. Each lobby slot can play a selected clip from the replacement costume. |
| **Uncensor** | 21 resource patches across 9 characters, including selected illustrations, skill animations, and interactions. |

**v2.2.2 lets you update resources separately.** Open **Update → Resources** to check for costume rules and patches. The full APK includes all patches from v2.0.20 for Brown Dust 2 v2.41.13. App features and file format changes still require a new APK.

All 21 costume pairs remain available after minor updates that pass the catalog layout check. Reapply any swaps the game overwrote. Even if the catalog fails verification, you can still check Uncensor patches independently.

## Setup

1. Download the required resources in Brown Dust 2 and set graphics quality to its highest setting. Close the game and start Shizuku.
2. Open the app, accept the startup notice, and tap **Read Phone Status**. Grant Shizuku access when prompted.
3. Open a category and select the changes you want. For lobby CG, choose a clip for each available slot.
4. Tap **Apply Selected** or **Install Selected Patches**. Open the game after verification finishes.

During a scan, the ring around the phone icon shows progress. The character and costume being checked appear below it. Once the scan finishes, **Costume Swap** shows the combined number of applied costume, skill animation and lobby CG changes. **Uncensor** shows the number of installed patches. Pending selections are excluded. Read phone status again after a game update.

Batch operations stage and verify selected files locally and need extra space. Incompatible items are skipped. A failed write stops later writes. Earlier successful changes remain in place. Read phone status again to confirm the results.

Tap **Manage Backups** to see storage use. Cleanup requires confirmation and removes only verified modified catalogs no longer referenced by undo records. Originals, patch backups and unknown files are kept. Incomplete records disable cleanup.

If the app cannot read the game files, tap a detected folder in **Choose Game Folder** or paste its path. For a standard install, choose `Android/data/com.neowizgames.game.browndust2/files`, the `files` folder containing `com.unity.addressables`. The app checks the selected folder immediately.

If you run the game in NetEase UU, select **UU Space** in the same dialog. Let the game finish downloading resources inside UU before reading phone status. In Android settings, force-stop UU and the game before applying or restoring changes.

Use **Restore Selected** or **Restore Selected Resources** to undo individual changes. **Restore Game Resources** restores the changes managed by the app. The app asks before migrating swaps from older versions.

The Google Play release of Brown Dust 2 for Android is the only distribution tested so far. You can use the same tool APK across in-game languages if the package name, resource paths, and file checks match. Builds from other app stores or game boosters have not been tested.

After you accept the startup notice, the app checks for updates in the background. Tap **Update** to check the app and resources separately.

### Resource updates

1. In **Update Center**, tap **Resources** to review the release notes and download size.
2. Tap **Update Now**. The app downloads only missing or changed files and verifies the signed manifest and file contents before switching. Current resources remain available offline.
3. Read phone status again and select what to apply. Updates and rollbacks only change the tool’s resources. They leave existing game files and applied changes in place.

After installing a resource update, you can roll back to the previous set in Update Center. If an operation fails, expand the affected items and review the troubleshooting tips or error log. Graphics settings and other MODs need to be checked manually.

To report a problem, reproduce it in the new version, then tap **Error Log → Copy Log**. The report stays on your device. You can switch between Chinese and English and copy the displayed language. Review the report before sharing.

The report includes the last failed operation, device model, Android and Shizuku versions, and connection status. When an Uncensor check, installation, or restore fails, it also includes the game resource version, actual and listed file sizes, actual and expected SHA-256 values, and MD5 values for the file, game manifest, and patch base. A dash (`-`) indicates an unavailable value.

## Uncensor coverage

Interaction 1 and 2 identify separate resource bundles. Their numbers are independent of in-game interaction stages.

| Character | Costume | Resources |
| --- | --- | --- |
| Eleaneer | Shadow Bunny | Interactions 1 and 2 |
| Luvencia | Override Santa | Interactions 1 and 2, skill animation, illustration |
| Mamonir | Miracle Santa | Skill animation, illustration |
| Olivier | Magical Winter | Skill animation, illustration |
| Palette | Miracle Present | Skill animation |
| Sacred Justia | Pure Santa | Skill animation, illustration |
| Valze | Ace Hunter | Skill animation |
| Valze | Dominant Santa | Skill animation, illustration |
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
| Valze | Dominant Santa | Ace Hunter |
| Palette | Miracle Violet | Miracle Present |

Both new pairs support animated illustrations. Dominant Santa Valze and Miracle Present Palette each have a standalone full-body image with no equivalent in the paired costume. Screens that use these images keep the original artwork.

## How it works

**Costume swaps** update selected entries in the local Unity Addressables catalog. The game loads the target visuals from resources already on the phone. For lobby CG, the looping animation and its thumbnail change together.

**Uncensor patches** modify the display assets inside selected resource bundles. Some illustrations, skill animations, and interactions have alternate atlas parts or animations, sometimes identified by suffixes such as `_v2` and `_v3`. Each delta targets a specific Android base bundle and makes the relevant display entry use the prepared variant. The app checks the SHA-256 of the downloaded bundle, reconstructs the patched bundle in a temporary file, then writes it back to the same cache location through Shizuku. A reverse delta restores the supported base bundle. If a game update changes the base bundle, that entry is skipped until a compatible patch is available.

The release APK includes the compressed deltas and their manifest. It relies on the Android resources downloaded by the game. The tool works on local artwork caches and the catalog. It does not call game APIs for accounts, combat, or progression.

Game updates may require new patches. The app skips writes when the catalog or resource bundle fails verification. Modifying game resources may result in account restrictions or a ban.

[Architecture](docs/architecture.en.md) · [Coverage report](docs/coverage.json) · [Costume IDs](tools/costumes.json)

## Build

Use JDK 17, Android SDK Platform 34, Gradle 8.9, and the Shizuku API. Open the project in Android Studio or run `gradle :app:assembleDebug`. To include local resource patches, place `variants.json` and its referenced `variants/*.gz` under `app/local-assets/`. Android requires matching signing certificates for in-place updates. [Shizuku API](https://github.com/RikkaApps/Shizuku-API)

Official APKs retain the same signing certificate. See [Release signing](docs/release-signing.md#release-signing) for the fingerprint, Android requirements, and verification procedure.
