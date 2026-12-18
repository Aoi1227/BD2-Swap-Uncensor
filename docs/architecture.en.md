# Architecture

[简体中文](architecture.md) · **English**

## Resource catalog and asset types

Brown Dust 2 uses a local Unity Addressables JSON catalog to load illustrations, animations, and lobby CG from asset bundles. The catalog's `m_EntryDataString` field holds a Base64-encoded table of fixed-width records. The offline generator finds both costumes by ID, pairs records with matching resource types and providers, and redirects their resource locations and dependencies while preserving the original keys and types.

| Feature | Catalog entries |
| --- | --- |
| Costume swap | Costume illustrations, artwork used in the costume collection and skill screens, and character and costume icons |
| Skill animation swap | Skill cutscenes, timelines, and associated one-shot sequences |
| Lobby CG swap | Looping cutscenes and their thumbnails |

Each feature for a costume pair has its own set of reversible byte edits. The lobby CG selector points the base costume's slot to both the loop and thumbnail for the chosen clip. The replacement costume's own lobby slot keeps its original catalog entries. The generator offers a clip only if all required records can be matched. The [coverage report](coverage.json) lists entries left at their original values when no matching resource type is available.

## Verification, writing, and restoration

The app checks each editable record against its original value and supported replacements, then calculates the full catalog SHA-256 with those records treated as original. All 21 pairs passed offline tests on both December 17 catalogs and the December 18 catalog for v2.41.13. The earlier compatible catalog retains 19 pairs.

If the full hash changes, the current 21-pair rules can also recognize compatible rebuilds through [CatalogLayout](../app/src/main/java/local/bd2/costumes/CatalogLayout.java). This in-memory check allows limited changes to fields such as the build ID, bundle hashes and sizes. Edit locations, resource types, catalog structure and the dependency records used by swaps must still match. If both checks fail, the app pauses catalog edits. You can still check Uncensor patches separately.

Reading phone status leaves game files untouched. Legacy swaps migrate only within their original catalog and require confirmation. Migration reverses legacy edits before applying current rules to active pairs. Migration from 2.0.2 preserves the selected clips for the base costume and removes reverse changes to the replacement costume’s slots.

Close the game before writing. The app saves a snapshot. The Shizuku service compares the current file with the SHA-256 recorded during the read and verifies the result after writing. If a game update overwrites your swaps, reapply them to the new catalog.

## How uncensor patches work

In v2.41.13, the game updated the default loop and `loop_v2` for Forever Mascot Yuri’s interaction. The `loop_v3` data stayed the same. The v2.0.19 patch uses the updated Android bundle, retaining the default loop name and using the `loop_v3` data from that bundle. Both the patched and restored files passed byte-for-byte comparisons. Interaction patches only change how existing animations appear. They do not unlock interactions or edit progress.

The app checks bundle versions in the game's `file.json`. If the list identifies a newer base bundle, the app skips that entry to avoid writing to a stale cache. File hash checks still apply when the list is unavailable.

1. **Locate and identify the bundle.** `variants.json` records the cache location, before-and-after SHA-256 values, and forward and reverse delta files. The app reads `UnityCache/Shared/.../__data` under the selected game folder through Shizuku. It identifies supported base bundles, bundles already patched, known older patches that can be migrated, and incompatible versions.
2. **Reconstruct the bundle.** `BundleDelta` decompresses the GZIP instruction stream and uses instructions to apply byte differences to the base or insert new bytes, producing a temporary file. Its SHA-256 must match the target. For a supported older patch, the app can first reconstruct and verify the expected base before applying the current delta.
3. **Write or restore.** The app keeps a local snapshot of the file before writing. The Shizuku service checks the game file again, writes to the same cache location, and verifies the result. If writing or verification fails, it attempts to roll back from the snapshot. Manual restoration uses the reverse delta and requires a matching output hash. Missing or incompatible bundles are skipped individually. A game update or a cache download can replace a previously patched bundle.

The app works with local artwork resources and the catalog. It makes no direct calls to game APIs for account, combat, or progression data. The publisher controls how the game client checks its local resources.

## Language and client compatibility

The default data folder is `Android/data/com.neowizgames.game.browndust2/files`. You can select another `files` folder under a supported Android game data layout. The app uses the same paths relative to the selected folder. Costume swaps verify the resource catalog. Uncensor patches verify each downloaded source bundle individually. Neither the game's language nor the tool's interface language is part of these checks. The same tool APK works across in-game languages when the relevant files still match.

The Google Play release for Android is the only distribution tested so far. Different distributions, game updates, and cache states can change the resource paths or contents. The files must pass verification even when the package name matches.

## Update checks

After you accept the startup notice on a cold launch, the app checks for updates in the background. This check works before reading phone status or connecting to Shizuku. You can also start it manually from **Update**. The app follows GitHub's latest-release redirect and reads the version number from the destination tag. When a newer version is available, the app offers to open its release page.

[Latest GitHub release](https://github.com/Aoi1227/BD2-Swap-Uncensor/releases/latest)

## Updating the rules and building with local patches

Use Python 3.10 or later to generate new rules from a clean Android catalog. Review the costume pairs and the coverage report for the target version, then check the in-game results on that Android client.

```sh
python tools/generate_catalog_patch.py /path/to/catalog.json app/src/main/assets/groups.json --report docs/coverage.json
```

The source repository includes the catalog rules and generator. Release APKs also package the available uncensor deltas. To include these deltas in a local build, put `variants.json` and the `variants/*.gz` files it references in `app/local-assets/`. The app verifies file hashes before and after applying each delta. Device status reports skipped or failed items.
