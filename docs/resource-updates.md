# 独立资源发布

APK 版本走 GitHub 最新正式版。资源版本使用 main 分支的 `resources/manifest.json` 和 `resources-N` 标签。R0 对应完整 APK 的内置文件。每次发布 APK 或资源前都需要向项目所有者展示版本、主要改动和验证结果，并得到明确确认。

## 本地准备

在 Windows 上使用 Python 3.10 以上版本和 cryptography。资源签名采用 ECDSA P-256 和 SHA-256，独立于 APK 安装证书。公钥位于 `app/src/main/assets/resources-public.der`。私钥由 Windows DPAPI 保护，位于当前用户的 `%LOCALAPPDATA%/BD2Swap/resource-signing.dpapi`。保留原 Windows 用户的恢复能力，不要把私钥、密码或访问令牌上传到仓库。仅复制 DPAPI 文件到另一台电脑不足以恢复签名。初始化只执行一次，现有项目不要再运行 init。

保留 APK 的内置基线。把下一版完整资源放在独立工作目录。base 放 groups.json 和 labels-en.json，local 放 variants.json 和它引用的 variants/*.gz。已有服装组的位置和 CG 选择器需兼容内置版本。新增服装组追加到末尾。变更数据格式时先升级 APK。

```powershell
python tools/resource_pack.py prepare --revision 1 --out build/resources-1 --base build/next/base --local build/next/local --notes "本次改动" --english "Changes in this release"
python tools/publish_resources.py build/resources-1
python tools/test_resource_pack.py
```

前两条命令分别生成本地签名清单和检查待发布文件，第三条用临时密钥和模拟的 GitHub 接口测试。都不上传。按实际版本填写递增编号。生成目录必须是新目录。发布前还需核对真实底包的应用、恢复与下载大小，运行 tools/VerifyResourceUpdates.java。应用代码 33 是第一版支持本协议的客户端。

## 确认后发布

1. 确认本地 HEAD 与 GitHub main 一致，main 上仍为上一版签名清单。获得本次发布许可后，执行 `python tools/publish_resources.py build/resources-1 --publish resources-1`。脚本只上传新增文件，检查 GitHub 返回的大小和 SHA-256，将资源 Release 的 make_latest 设置为 false。
2. 验证各文件的公开下载和摘要，确认最新正式 APK 的链接仍正确。保留旧资源 Release，跨版本更新可能引用历史文件。
3. 验证完成后，把输出目录的 manifest.json 更新到仓库的 resources/manifest.json，审查并提交该清单到 main。不要提交构建目录。清单上线后客户端才会提示更新。检查全新安装和旧版本升级两条路径。
4. 已发布版本需要更正时，用更大的编号重新签名。客户端拒绝低于本机已见最高版本的远程清单。用户可在更新中心手动回退一版，之后可以回到内置资源。资源回退与恢复游戏文件是两个不同操作。

## Resource update protocol

The APK uses the latest stable GitHub release. Resource releases use separate resources-N tags and never take the latest slot. The signed manifest on main selects the active resource set. Source 0 denotes the bundled file. Positive source numbers identify the release that first supplied a file. Keep referenced releases available for users who skip revisions.

The app verifies the manifest with its embedded public key, checks the minimum app version, validates the file list and verifies SHA-256 digests. It downloads data files only. A single atomic state change selects the complete set and preserves the previous set. Switching resources clears pending selections and requires a fresh phone status check. It never starts a game write.
