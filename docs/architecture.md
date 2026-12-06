# 项目原理

## 索引与资源分类

游戏通过 Unity Addressables 的本地 JSON 索引从资源包加载立绘、动画和大厅 CG。索引中 `m_EntryDataString` 是 Base64 编码的定长记录表。离线生成器按服装 ID 找两端的记录，匹配资源类型和 Provider，保留条目自身的键和类型，并重定向资源位置及其依赖相关字段。

| 功能 | 索引范围 |
| --- | --- |
| 皮肤替换 | 服装立绘、持有界面和技能立绘图，以及角色与服装图标 |
| 技能动画替换 | 技能 CutScene、Timeline 和对应的一次性演出 |
| 大厅 CG 替换 | 循环 CutScene 及对应缩略图 |

每个「服装配对 × 功能」是一组独立的可逆字节区间。大厅 CG 选择器把同一入口的循环动画和缩略图指到同一目标段。生成器只提供能同时匹配必需记录的段落。找不到相同类型对应记录的资源保留游戏索引原值，逐项记录在 [覆盖报告](coverage.json)。

## 校验、写入和恢复

读取时识别每组记录的官方值或可逆替换值，再按官方值规范化校验整个索引的 SHA-256。新旧索引规则都有独立校验。1.9 的对调先在内存中还原为官方索引，迁移时按已启用的服装组重新应用新版规则。第一次读取不会写入游戏文件，迁移需在界面确认。

写入时关闭游戏，通过 Shizuku UserService 只访问应用已支持的游戏资源路径。写入前核对手机文件与读取时的 SHA-256，保存快照，在替换后重新校验。每个已支持的索引修改都可恢复。游戏更新后的新索引需要对应的规则。

## 更新版本

应用启动确认后最多每 12 小时自动请求一次 GitHub 最新正式发布，也可在「项目与更新」中手动检查。比较数字版本号后提示，并在用户点击时打开该版本的发布页。版本检查仅访问 GitHub 发布信息。

[GitHub Releases API](https://docs.github.com/en/rest/releases/releases#get-the-latest-release)

## 适配和本地素材

使用 Python 3.10+ 对已获取的干净 Android catalog 生成新规则。需要按目标版本核对配对和覆盖，再用对应的安卓客户端验证显示效果。

```sh
python tools/generate_catalog_patch.py /path/to/catalog.json app/src/main/assets/groups.json --report docs/coverage.json
```

仓库包含索引级补丁和生成器。私有构建可以把现有的 `variants.json` 和它引用的 `variants/*.gz` 放到 `app/local-assets/`，供皮肤反和谐功能使用。差分应用前后都要匹配文件哈希。对局部文件的跳过和失败会显示在设备状态中。
