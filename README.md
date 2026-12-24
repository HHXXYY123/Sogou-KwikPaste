# 搜狗 · 快贴同步

LSPosed 模块，使用快贴的「微信输入法同步」扩展，在 Android 搜狗输入法和电脑之间双向同步纯文本。收发运行在搜狗主进程中，配对后不用保持模块设置页打开。

## 使用

1. 安装 ARM64 APK，在支持 libxposed API 102 的 LSPosed 中启用模块，作用域选择「搜狗输入法」，然后重新启动输入法进程。
2. 在模块设置页生成配对码，在电脑快贴的「偏好设置 → 扩展 → 微信输入法同步」中输入，在手机上确认电脑名称。
3. 打开「双向同步纯文本」，按需切换剪贴板模式。切换保留原配对。

- **系统剪贴板**接收的文本可用手机的系统粘贴命令直接粘贴。
- **搜狗剪贴板**接收的文本写入搜狗内部剪贴板，保留手机系统剪贴板的原内容。v0.2.4 在写入成功后补发搜狗原生候选栏通知，可在键盘顶部的剪贴板文本提示中直接点选粘贴，也可在搜狗剪贴板面板中点选。候选栏遵循搜狗自身的开关和输入环境限制；尚未绑定候选视图时仅暂存最新一条，绑定后尝试展示，新本地通知会取消旧待展示项。已在搜狗 `20.23.0`（`2680`）验证候选栏显示、直接点选及系统剪贴板不变；保留 `20.22.1`（`2671`）的旧入库接口，但未重新真机验收旧版候选栏。后续版本若再改变接口，可手动切换到系统剪贴板，模块不会自行切换。

文本经过微信输入法同步服务。手机解锁且搜狗是默认输入法时，模块才同步。「已配对」表示保存了设备关系，不代表网络在线。v0.2.2 在解锁、默认网络恢复或长时间暂停后重建连接。网络中断期间发送失败的文字不会自动重发，恢复后请重新复制。

## 本地构建

在 Windows Git Bash 中使用 JDK 21、Android SDK 37、NDK `27.1.12297006`、Rust `1.92+` 和 Python 3。将 `JAVA_HOME` 指向 JDK，将 `ANDROID_HOME` 指向 Android SDK。`WETYPE_TOOLS` 指向包含 `protoc.exe`、ARM64 Android 静态 OpenSSL 安装目录 `ssl-arm-install` 和 x64 Windows MSVC 静态 OpenSSL 安装目录 `ssl-parallel-install` 的目录。两个 OpenSSL 目录都应包含 `include/` 和 `lib/`。

```bash
rustup target add aarch64-linux-android
cargo fetch --locked --manifest-path worker/Cargo.toml --target aarch64-linux-android --target x86_64-pc-windows-msvc
bash build-worker.sh
./gradlew.bat assembleDebug
python3 tests/runtime_contract.py
python3 tests/clipboard_reflection_test.py
python3 tests/candidate_reflection_test.py CandidateTest
```

调试签名 APK 输出到 `app/build/outputs/apk/debug/app-debug.apk`。
