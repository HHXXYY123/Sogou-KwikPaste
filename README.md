# 搜狗 · 快贴同步

LSPosed 模块，使用快贴的「微信输入法同步」扩展，在 Android 搜狗输入法和电脑之间双向同步文字和单张图片。收发运行在搜狗主进程中，配对后不用保持模块设置页打开。

## 使用

1. 安装 ARM64 APK，在支持 libxposed API 102 的 LSPosed 中启用模块，作用域选择「搜狗输入法」，然后重新启动输入法进程。
2. 在模块设置页生成配对码，在电脑快贴的「偏好设置 → 扩展 → 微信输入法同步」中输入，在手机上确认电脑名称。
3. 打开「启用双向同步」，按需切换剪贴板模式。图片另外开启「双向同步图片」。切换保留原配对。

- **系统剪贴板**接收的文本可用手机的系统粘贴命令直接粘贴。
- **搜狗剪贴板**接收的文本写入搜狗内部剪贴板，保留手机系统剪贴板的原内容。v0.2.4 在写入成功后补发搜狗原生候选栏通知，可在键盘顶部的剪贴板文本提示中直接点选粘贴，也可在搜狗剪贴板面板中点选。候选栏遵循搜狗自身的开关和输入环境限制；尚未绑定候选视图时仅暂存最新一条，绑定后尝试展示，新本地通知会取消旧待展示项。已在搜狗 `20.23.0`（`2680`）验证候选栏显示、直接点选及系统剪贴板不变；保留 `20.22.1`（`2671`）的旧入库接口，但未重新真机验收旧版候选栏。后续版本若再改变接口，可手动切换到系统剪贴板，模块不会自行切换。

### 图片同步（v0.3.2）

- 升级保留原配对、剪贴板模式和图片开关，首次安装图片默认关闭。电脑快贴 → 偏好设置 → 扩展 → 微信输入法同步，开启发送图片；手机模块开启「双向同步图片」。图片和文字均经过微信输入法同步服务，复制前请注意隐私。
- 电脑发往手机：复制图片内容或截图，不是复制文件路径。搜狗模式下快贴把本地图片交给搜狗自带的图片处理器，不写入文字历史、不自动覆盖系统剪贴板。点击原生「复制的图片」打开搜狗预览；可用操作由搜狗和目标应用决定。QQ 实测为「分享」，并非直接插入当前聊天。系统模式直接写入系统剪贴板。
- 手机发往电脑：复制单张可读的 `content://` 图片，快贴接收图片；自动写回电脑剪贴板还需要在快贴中打开相应选项。不读取相册或文件路径，不同步被标记敏感的图片、模块回写的图片和多选项。仅支持 PNG / JPEG，单张上限 16 MiB，单边不超过 16384 像素、总计不超过 4800 万像素，服务端可能另有限制。模块私有图片临时缓存约 1 小时，最多 64 MiB，复制后请及时粘贴。
- 适配搜狗 `20.23.3` 的文字候选服务入口，保留 `20.23.0` / `20.23.2` 签名匹配。图片候选使用搜狗本地图片入口，遵循搜狗的大小限制（此版本默认 10 MiB，配置可变）、候选开关和输入环境限制。未绑定时只保留最新的候选，图片等待最多两分钟；不添加浮层，不支持时不自动切换到系统剪贴板。

- 快贴 `2.1.3` 的微信输入法同步扩展会过滤短时间内连续发送的相同内容。若原生图片候选已关闭，且未同步过其他内容，可在首次发送超过 60 秒后再复制。详见[快贴 #71](https://github.com/ManSanDADADA/KwikPaste/issues/71)。

手机解锁且搜狗是默认输入法时，模块才同步。「已配对」表示保存了设备关系，不代表网络在线。v0.2.2 在解锁、默认网络恢复或长时间暂停后重建连接。网络中断期间发送失败的文字不会自动重发，恢复后请重新复制。

## 本地构建

在 Windows Git Bash 中使用 JDK 21、Android SDK 37、NDK `27.1.12297006`、Rust `1.92+` 和 Python 3。将 `JAVA_HOME` 指向 JDK，将 `ANDROID_HOME` 指向 Android SDK。`WETYPE_TOOLS` 指向包含 `protoc.exe`、ARM64 Android 静态 OpenSSL 安装目录 `ssl-arm-install` 和 x64 Windows MSVC 静态 OpenSSL 安装目录 `ssl-parallel-install` 的目录。两个 OpenSSL 目录都应包含 `include/` 和 `lib/`。

```bash
rustup target add aarch64-linux-android
cargo fetch --locked --manifest-path worker/Cargo.toml --target aarch64-linux-android --target x86_64-pc-windows-msvc
bash build-worker.sh --release
./gradlew.bat assembleDebug assembleRelease
python3 tests/runtime_contract.py
python3 tests/clipboard_reflection_test.py
python3 tests/candidate_reflection_test.py CandidateTest
python3 tests/release_contract.py

# 本地规则测试（JDK 21）
J=app/src/main/java/local/kwikpaste/sogou
mkdir -p build/rules
javac -encoding UTF-8 -d build/rules "$J"/{ClipboardRules,SyncRecovery,InboundReceipt,ImageRules}.java tests/*Test.java
for test in ClipboardRulesTest SyncRecoveryTest ImageRulesTest; do
  java -ea -cp build/rules local.kwikpaste.sogou.$test || exit 1
done
```

Release APK 输出到 `app/build/outputs/apk/release/app-release.apk`，启用 R8 代码优化与资源压缩；Rust 同步引擎使用 `opt-level="s"`、Thin LTO，保留 JNI 的 panic 捕获。编译后还须核对 LSPosed 入口、JNI 导出、签名和真机同步，不应只把 Debug APK 改名为 Release。

v0.2.6 适配搜狗 `20.23.2`（`2682`）。候选服务获取和通知方法改为在各自指定类中按完整签名唯一匹配，不依赖这两个方法的混淆名称。无匹配或匹配不唯一时，不注册候选栏钩子，仍保留独立的剪贴板入库功能。保留 `20.23.0` 的接口回归测试。

v0.2.5 ARM64 Release 包为 `3,786,616` 字节（约 `3.79 MB`），相较 v0.2.4 Debug 包的 `6,776,046` 字节减小约 `44.12%`，已包含第三方许可文本。在搜狗 `20.23.0`（`2680`）验证手机→电脑、电脑→键盘顶部候选直接点选，以及搜狗冷启动后先接收再开键盘点选；手机系统剪贴板及原配对/运行配置保持不变。整机重启、实际切网和长时间闲置未在本版本重新验收。

为兼容此前安装，当前 Release 构建继续使用本机既有调试证书签名，但不启用 `debuggable`。它是 Release 优化包，不是独立生产密钥签名包。更换密钥会影响覆盖升级，应作为单独迁移；签名文件不进仓库。`./gradlew.bat assembleDebug` 仍可生成调试包；`runtime_contract.py` 使用该调试输出，首次执行该测试前需先生成一次 Debug APK。

## 许可证

本项目原创部分采用 [MIT + NO CLAUDE License（MITNC-1.0）](LICENSE)，自定义标识为 `LicenseRef-MITNC-1.0`。它不是“非商业 MIT”：除协议定义的 Anthropic 及相关排除方外，允许使用、修改、再分发和商用；分发必须保留声明及排除条款。因按主体设限，不属于 OSI 定义的开源许可证，GitHub 可能显示 `Other`。

第三方组件继续遵守各自许可证，**不因本项目选择 MITNC 而被重新许可或限制其上游授权**。详情及保留文本见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) 和 `licenses/`；这些声明也随 APK 的 `assets/legal/` 一同分发。
