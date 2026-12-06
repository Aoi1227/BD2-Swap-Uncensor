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

When the app reads the catalog, it recognizes the original or supported replacement value for each record. It then verifies the SHA-256 of the full catalog with those records treated as their original values. Current and legacy rules have separate checks. A migration reverses edits made by the older rules before applying the current rules to active costume groups. Migration from 2.0.2 keeps lobby clips selected for the base costume and reverses changes to the replacement costume's own slots. The initial read performs no writes, and migration requires confirmation in the app.

Close the game before writing. The Shizuku UserService accesses the supported game resource paths. It checks the file against the SHA-256 recorded during the read, keeps a snapshot, and verifies the result after writing. The app can restore supported catalog edits. A game update that changes the catalog may require updated rules.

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
