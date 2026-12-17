# 发布与签名

正式 APK 沿用现有的发布签名证书，SHA-256 指纹如下。这是公开证书的指纹，可以用于校验。

```text
a5618e1a70d362a6f98adcab87c587f9fdd0198177d2e8e5ff42a5beba3fce03
```

从 GitHub Releases 下载 APK 后，可以用 Android SDK Build Tools 验证。

```sh
apksigner verify --verbose --print-certs BD2-Swap-Uncensor-2.0.15.apk
```

正式包应报告一个签名者，且 v2 和 v3 验证均通过。当前 APK 的最低系统要求是 Android 8.0（API 26），使用 v2 和 v3 签名即可覆盖支持的 Android 版本。

维护者将已有签名密钥保存在仓库外，继续用原证书签名。先执行 `zipalign`，再签名。需要无人值守时，用 `apksigner` 的 `env:` 或安全的凭据输入机制传入密码。

`tools/publish_release.py` 默认只检查本地 APK。它会执行签名验证，并核对证书、包名、版本和 Android SDK 要求。需经维护者确认后才传入 `--publish --notes <发布说明文件>`。发布工具先上传到草稿，只有 GitHub 报告的 APK SHA-256 与通过校验的本地文件一致时，才转为正式发布。

## Release signing

Official APKs use the certificate fingerprint shown above. Run the `apksigner` command above to check a downloaded APK. The expected result is one signer and successful v2 and v3 verification. The minimum supported version is Android 8.0 (API 26).

Keep the existing signing keystore outside the repository. Align the APK before signing and supply passwords through a secure input method or process environment variables.

`tools/publish_release.py` defaults to local verification of the signature, certificate, package, version, and SDK declarations. Use `--publish --notes <file>` only after approval. It publishes the draft only after GitHub confirms the uploaded APK's SHA-256 matches the verified local file.
