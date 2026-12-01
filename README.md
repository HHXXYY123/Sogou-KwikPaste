# 搜狗 · 快贴同步

LSPosed 模块，使用快贴的「微信输入法同步」扩展，在 Android 搜狗输入法和电脑之间双向同步纯文本。v0.2.1 的收发运行在搜狗主进程中，模块设置页用于配对和切换模式。

## 使用

1. 安装 ARM64 APK，在支持 libxposed API 102 的 LSPosed 中启用模块，作用域选择「搜狗输入法」，然后重新启动输入法进程。
2. 在模块设置页生成配对码，在电脑快贴的「偏好设置 → 扩展 → 微信输入法同步」中输入，在手机上确认电脑名称。
3. 打开「双向同步纯文本」，按需切换剪贴板模式。切换保留原配对。

- **系统剪贴板**接收的文本可用手机的系统粘贴命令直接粘贴。
- **搜狗剪贴板**接收的文本在搜狗面板中点选粘贴，保留手机系统剪贴板的原内容。此模式适配搜狗 `20.21.1`（`versionCode 2661`）。

文本经过微信输入法同步服务。手机解锁并使用搜狗时，模块才能同步。已在 OnePlus 15 上验证两种模式的双向收发、搜狗进程重启和短时锁屏后的手机发送。长时间闲置后的恢复尚待验证。

## 本地构建

在 Windows Git Bash 中使用 JDK 21、Android SDK 37、NDK `27.1.12297006`、Rust `1.92+` 和 Python 3。将 `JAVA_HOME` 指向 JDK，将 `ANDROID_HOME` 指向 Android SDK。`WETYPE_TOOLS` 指向包含 `protoc.exe`、ARM64 Android 静态 OpenSSL 安装目录 `ssl-arm-install` 和 x64 Windows MSVC 静态 OpenSSL 安装目录 `ssl-parallel-install` 的目录。两个 OpenSSL 目录都应包含 `include/` 和 `lib/`。

```bash
rustup target add aarch64-linux-android
cargo fetch --locked --manifest-path worker/Cargo.toml --target aarch64-linux-android --target x86_64-pc-windows-msvc
bash build-worker.sh
./gradlew.bat assembleDebug
python3 tests/runtime_contract.py
```

调试签名 APK 输出到 `app/build/outputs/apk/debug/app-debug.apk`。
