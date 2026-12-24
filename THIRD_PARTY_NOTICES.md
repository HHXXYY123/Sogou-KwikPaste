# Third-party notices / 第三方许可声明

## 项目许可边界

Sogou-KwikPaste 的原创部分由 HHXXYY123 按根目录 `LICENSE` 中的 **MIT + NO CLAUDE License (MITNC-1.0)** 授权；上游使用的标识是 `LicenseRef-MITNC-1.0`。本声明和根许可证不重新授权、撤销或收紧第三方组件原有的许可。第三方组件继续按各自原许可证授权；MITNC 的排除条款不能被解释为第三方权利人对其原组件施加的新限制。

原文来源：https://raw.githubusercontent.com/the-shop/mitnc/main/LICENSE 。根文件仅将上游版权行改为 `Copyright (c) 2026 HHXXYY123`，其余条款保留原文。

### MITNC 与 Apache-2.0 的关键区别

- **不是非商业许可**：MITNC 的 NC 是 **NO CLAUDE**，不是 Non-Commercial。对未被排除的被许可人，原文允许商业使用、销售、复制、修改和分发。
- **主体排除与传递限制**：MITNC 第 2 条排除 Anthropic 及定义内的关联方、代其行事者和其控制的系统，保留针对这些主体的访问、训练、评测等权利，并要求再分发/衍生物继续受排除条款约束。独立第三方为自身非 Anthropic 目的选择工具的情形有第 2(c) 条例外，但不会因此授予 Anthropic 保留、训练或评测该材料的权利。不能简单概括为“任何人不得使用 Claude”。
- **开源分类**：Apache-2.0 是标准的 OSI 开源许可证；MITNC 含按主体区别对待的限制，不应称为标准 OSI 开源许可证，也不能标成普通 MIT。
- **专利**：Apache-2.0 第 3 条有明确的贡献者专利授权与专利诉讼终止机制；MITNC 没有对应的明确正面专利授权条款，对被排除主体还明确不授予专利等权利。
- **再分发**：Apache-2.0 要求附许可证、修改文件显著标注变更、保留相关源形式归属声明，以及在存在上游 NOTICE 时传递其适用内容；允许修改部分采用不同条款，但不能取消上游授予的权利。MITNC 要求保留版权、许可通知和第 2 条，并传递排除限制。
- **共同点**：两者都含不提供担保/责任限制；具体适用和可执行性仍依法律与实际事实判断。本说明不是法律意见。

## 随包必须保留的文件

发布源码或 APK 时，应一起提供根 `LICENSE`、本文件以及整个 `licenses/` 目录。APK 可把它们放在 assets 中，路径应保持可辨识，并让接收者能读取/提取。只提供上游链接不能替代许可证全文或必需归属声明。

| 文件 | 内容 |
| --- | --- |
| `LICENSE` | 项目 MITNC-1.0 完整原文（版权 2026 HHXXYY123） |
| `licenses/RUST-LICENSES.txt` | Cargo 目标依赖的逐包完整许可/NOTICE/归属文件，包含构建及过程宏依赖的保守超集 |
| `licenses/RUST-SOURCE-NOTICES.txt` | Rust 及其内嵌 C/汇编源码中发现的补充版权/许可注释；按原路径归属 |
| `licenses/libxposed-102.0.0-LICENSE.txt` | service/interface 102.0.0 的完整 Apache-2.0 |
| `licenses/OpenSSL-3.5.5-LICENSE.txt` | 官方 openssl-3.5.5 的完整 LICENSE.txt |
| `licenses/OpenSSL-3.5.5-NOTICES.txt` | 官方 README 版权声明及附带 Perl 构建工具许可；本文件不是上游 NOTICE |
| `licenses/OpenSSL-3.5.5-SOURCE-NOTICES.txt` | 官方 OpenSSL 3.5.5 源码版权/许可注释补充，保守保留其附带第三方归属 |
| `licenses/kotlin-stdlib-2.2.10-LICENSES.txt` | Kotlin 2.2.10 Apache-2.0、版权、上游 NOTICE、stdlib 的 GWT/Guava/Boost/ThreeTenBP 许可及源码归属 |
| `licenses/jetbrains-annotations-13.0-LICENSES.txt` | annotations 13.0 Apache-2.0 全文、发布 POM 与对应源码版权声明 |
| `licenses/rust-1.95/COPYRIGHT-library.html` | 实际 Rust 1.95.0 工具链提供的标准库版权/第三方许可清单，原 HTML 保留 |
| `licenses/rust-1.95/licenses/` | 实际 Rust 工具链附带的全部 12 份许可及例外全文；与标准库版权清单相对路径对应 |
| `licenses/android-ndk-27.1.12297006/NOTICE` | 实际 NDK r27b 的完整 NOTICE |
| `licenses/android-ndk-27.1.12297006/NOTICE.toolchain` | 实际 NDK r27b 的完整工具链 NOTICE |

完整收集多重授权的原文不表示必须同时适用所有 OR 选项；原表达式中的 AND 组合和嵌套文件的额外授权不能忽略。例如 `matchit` 的 MIT **及** BSD-3-Clause、`ring` 的 Apache-2.0 **及** ISC、`unicode-ident` 的 Unicode-3.0、`webpki-roots` 的 CDLA-Permissive-2.0 已保留对应全文。不得将所有传递依赖概括成 MIT 或 Apache。

## 核查依据与范围

- 项目基线：`1cd13f2aef69a9f9a527641b7e27d14bcd4c3859`；直接声明依据 `worker/Cargo.toml`、`worker/Cargo.lock` 和 `app/build.gradle.kts`。
- Rust 清单来自只读命令 `cargo metadata --locked --offline --format-version 1 --filter-platform aarch64-linux-android --manifest-path worker/Cargo.toml`。未运行依赖构建脚本。全平台离线 metadata 因缺少 `bumpalo 3.20.4` 失败，因此本清单不覆盖其他目标平台；目标 Android 清单成功。
- Android 目标 metadata 共 186 个包（包括本项目），以下 185 个第三方包均附许可文本。metadata 的目标过滤不等于最终链接映射；本清单保守包含构建期、过程宏和可能未链接的可选/传递包，不声称每一个都在 APK 中。
- `wx-ime-sdk` 与 `wx-ime-protocol` 固定 Git commit `1ec70393cc9524c6c341cf768f090b0176586f72`，两 crate 均声明 Apache-2.0；许可全文取自该 checkout 的工作区根 LICENSE（其 crate 子目录没有单独 LICENSE），未发现独立 NOTICE。
- `jni-sys-macros 0.4.1` 包内无根许可文件，依据其 `.cargo_vcs_info.json` 指向的 `jni-rs/jni-sys@64d77b7a5f119d7b55b4e2c169a4668067ff59e6` 补入工作区 LICENSE-MIT 与 LICENSE-APACHE。
- `tonic-prost 0.14.9`、`tonic-prost-build 0.14.9` 包内无根许可文件，依据 `.cargo_vcs_info.json` 指向的 `grpc/grpc-rust@4c0f455c264fe2ec9f9ab5d0cc7fd2824d5daf70` 补入工作区 LICENSE（Copyright 2019 gRPC authors.，MIT）。
- `io.github.libxposed:service:102.0.0` 为应用 implementation 依赖，上游该版本声明 implementation `interface`，本地缓存也有 `interface:102.0.0` AAR。许可取自官方 tag `102.0.0` 的 commit `3318940876192e29cf6ab07637e899e22a87ebf0`；递归树无独立 NOTICE。`api:102.0.0` 和 `androidx.annotation:annotation:1.9.1` 是本项目 compileOnly，不作为已打包运行时依赖。AGP/lint/Gradle 等构建工具也不在本应用运行时许可清单中。
- **原生 OpenSSL 与 Rust 包版本分别核查**：构建负责人指定本次发布链接外置 **OpenSSL 3.5.5**；此处使用官方 `openssl/openssl` 的 `openssl-3.5.5` tag LICENSE.txt、README 和源码归属。递归树无独立 NOTICE。`openssl-sys 0.9.118` 不是原生 OpenSSL 版本；Cargo 锁中 `openssl-src 300.6.1+3.6.3` 是构建包装 crate，其自身许可保留，但它自带的 native 3.6.3 不作为本次发布的 native 库。若实际重新启用 vendored 3.6.3 或换版本，必须更新原生 OpenSSL 声明和全文。

- 构建负责人实际执行 `releaseRuntimeClasspath` 后确认还包含 `org.jetbrains.kotlin:kotlin-stdlib:2.2.10` → `org.jetbrains:annotations:13.0`。Kotlin 对应版本 Maven POM 与 annotations 本地缓存二进制 JAR 的内嵌 POM 均声明 Apache-2.0；归属取自 Maven Central 对应版本 sources JAR，而非从最新分支推断。Kotlin 完整许可、版权与保守附带的编译器 NOTICE 取自官方 `v2.2.10`；同版本 `license/README.md` 指定的 stdlib GWT/Guava/Boost/ThreeTenBP 许可全文及源文件版权注释一并保留。编译器 NOTICE 的保留不表示把 Kotlin 编译器作为 APK 运行时组件。
- 实际 sysroot 的 `rustc --version` 返回 `rustc 1.95.0 (59807616e 2026-04-14)`。已保留该工具链 `share/doc/rust/COPYRIGHT-library.html` 及其 `licenses/` 全部 12 个许可文件，避免仅依赖 Cargo.lock 而遗漏标准库及其内含第三方声明。
- 实际 NDK `source.properties` 标明 `Pkg.Revision = 27.1.12297006`、`Pkg.ReleaseName = r27b`。已保守完整保留其根 `NOTICE`（522923 字节）和 `NOTICE.toolchain`（806124 字节），涵盖工具链附带的多种许可及例外，而不是仅补一份通用 LLVM 文本。

### 发布核查结果与证据边界

本许可子任务只静态读取清单、缓存源代码、归档和上游许可，没有修改源码/构建设置，也没有构建、提交、推送或发布。构建负责人已报告实际 `releaseRuntimeClasspath` 结果（含上述 Kotlin/annotations），并核查已构建 APK 的 SO 含 OpenSSL 3.5.5 字符串、此前本任务提供的所有 legal 文件均存在于 assets；这些检查不再列作未核实缺口。本轮补充的 Kotlin、Rust、NDK 文件将由构建负责人随正式 APK 重新打包，再检查新增 assets。

上述标准库/NDK 许可文件现已从实际工具链补齐。保守分发完整工具链通知不等于其中每个组件或每种许可证都适用于本 APK，也不意味着证明最终对象文件的完整组成；SO 版本字符串也不是每个链接对象的来源证明。本声明不作“所有对象组成均已证明”或“任何第三方许可绝无遗漏”的保证。若更换依赖/工具链、原生库版本或修改第三方文件，应重新核对适用许可、归属及变更通知。

## Cargo 第三方包完整清单

下表表达式原样来自目标 metadata；历史 `/` 多重许可写法按上游原样保留。逐包原文见 `licenses/RUST-LICENSES.txt` 中的同名同版本段落。

| 包 | 版本 | 上游许可表达式 | 来源 |
| --- | --- | --- | --- |
| `aho-corasick` | `1.1.5` | `Unlicense OR MIT` | Cargo registry (Cargo.lock) |
| `anyhow` | `1.0.105` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `arrayvec` | `0.7.9` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `async-trait` | `0.1.92` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `atomic-waker` | `1.1.2` | `Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `axum` | `0.8.9` | `MIT` | Cargo registry (Cargo.lock) |
| `axum-core` | `0.5.6` | `MIT` | Cargo registry (Cargo.lock) |
| `base64` | `0.22.1` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `base64` | `0.23.1` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `bitflags` | `2.13.2` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `blake3` | `1.8.9` | `CC0-1.0 OR Apache-2.0 OR Apache-2.0 WITH LLVM-exception` | Cargo registry (Cargo.lock) |
| `bytes` | `1.12.2` | `MIT` | Cargo registry (Cargo.lock) |
| `cc` | `1.12.0` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `cesu8` | `1.1.0` | `Apache-2.0/MIT` | Cargo registry (Cargo.lock) |
| `cfg-if` | `1.0.5` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `cfg_aliases` | `0.2.2` | `MIT` | Cargo registry (Cargo.lock) |
| `chacha20` | `0.10.2` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `combine` | `4.6.9` | `MIT` | Cargo registry (Cargo.lock) |
| `constant_time_eq` | `0.6.2` | `CC0-1.0 OR MIT-0 OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `displaydoc` | `0.2.7` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `either` | `1.19.0` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `equivalent` | `1.0.3` | `Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `errno` | `0.3.15` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `fastrand` | `2.5.0` | `Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `find-msvc-tools` | `0.1.16` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `fixedbitset` | `0.5.9` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `fnv` | `1.0.7` | `Apache-2.0 / MIT` | Cargo registry (Cargo.lock) |
| `foldhash` | `0.1.5` | `Zlib` | Cargo registry (Cargo.lock) |
| `foreign-types` | `0.3.2` | `MIT/Apache-2.0` | Cargo registry (Cargo.lock) |
| `foreign-types-shared` | `0.1.1` | `MIT/Apache-2.0` | Cargo registry (Cargo.lock) |
| `form_urlencoded` | `1.2.3` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `fs2` | `0.4.3` | `MIT/Apache-2.0` | Cargo registry (Cargo.lock) |
| `futures-channel` | `0.3.34` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `futures-core` | `0.3.34` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `futures-macro` | `0.3.34` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `futures-sink` | `0.3.34` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `futures-task` | `0.3.34` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `futures-util` | `0.3.34` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `getrandom` | `0.2.17` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `getrandom` | `0.4.3` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `h2` | `0.4.21` | `MIT` | Cargo registry (Cargo.lock) |
| `hashbrown` | `0.15.5` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `hashbrown` | `0.17.2` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `heck` | `0.5.0` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `hex` | `0.4.3` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `http` | `1.6.0` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `http-body` | `1.1.0` | `MIT` | Cargo registry (Cargo.lock) |
| `http-body-util` | `0.1.5` | `MIT` | Cargo registry (Cargo.lock) |
| `httparse` | `1.10.1` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `httpdate` | `1.0.3` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `hyper` | `1.13.0` | `MIT` | Cargo registry (Cargo.lock) |
| `hyper-rustls` | `0.27.10` | `Apache-2.0 OR ISC OR MIT` | Cargo registry (Cargo.lock) |
| `hyper-timeout` | `0.5.2` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `hyper-util` | `0.1.21` | `MIT` | Cargo registry (Cargo.lock) |
| `icu_collections` | `2.4.0` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `icu_locale_core` | `2.4.0` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `icu_normalizer` | `2.4.0` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `icu_normalizer_data` | `2.4.0` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `icu_properties` | `2.4.0` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `icu_properties_data` | `2.4.0` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `icu_provider` | `2.4.0` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `idna` | `1.1.0` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `idna_adapter` | `1.2.2` | `Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `indexmap` | `2.14.2` | `Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `ipnet` | `2.12.3` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `itertools` | `0.15.0` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `itoa` | `1.0.19` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `jni` | `0.21.1` | `MIT/Apache-2.0` | Cargo registry (Cargo.lock) |
| `jni-sys` | `0.3.1` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `jni-sys` | `0.4.1` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `jni-sys-macros` | `0.4.1` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `libc` | `0.2.191` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `linux-raw-sys` | `0.12.1` | `Apache-2.0 WITH LLVM-exception OR Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `litemap` | `0.8.3` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `log` | `0.4.35` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `lru-slab` | `0.1.3` | `MIT OR Apache-2.0 OR Zlib` | Cargo registry (Cargo.lock) |
| `matchit` | `0.8.4` | `MIT AND BSD-3-Clause` | Cargo registry (Cargo.lock) |
| `memchr` | `2.8.3` | `Unlicense OR MIT` | Cargo registry (Cargo.lock) |
| `mime` | `0.3.18` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `mio` | `1.2.5` | `MIT` | Cargo registry (Cargo.lock) |
| `multimap` | `0.10.1` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `once_cell` | `1.21.4` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `openssl` | `0.10.82` | `Apache-2.0` | Cargo registry (Cargo.lock) |
| `openssl-macros` | `0.1.1` | `MIT/Apache-2.0` | Cargo registry (Cargo.lock) |
| `openssl-src` | `300.6.1+3.6.3` | `MIT/Apache-2.0` | Cargo registry (Cargo.lock) |
| `openssl-sys` | `0.9.118` | `MIT` | Cargo registry (Cargo.lock) |
| `percent-encoding` | `2.3.2` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `petgraph` | `0.8.3` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `pin-project` | `1.2.0` | `Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `pin-project-internal` | `1.2.0` | `Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `pin-project-lite` | `0.2.18` | `Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `pkg-config` | `0.3.34` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `potential_utf` | `0.1.6` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `prettyplease` | `0.2.37` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `prettyplease` | `0.3.0` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `proc-macro2` | `1.0.107` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `prost` | `0.14.6` | `Apache-2.0` | Cargo registry (Cargo.lock) |
| `prost-build` | `0.14.6` | `Apache-2.0` | Cargo registry (Cargo.lock) |
| `prost-derive` | `0.14.6` | `Apache-2.0` | Cargo registry (Cargo.lock) |
| `prost-types` | `0.14.6` | `Apache-2.0` | Cargo registry (Cargo.lock) |
| `pulldown-cmark` | `0.13.6` | `MIT` | Cargo registry (Cargo.lock) |
| `pulldown-cmark-to-cmark` | `22.0.3` | `Apache-2.0` | Cargo registry (Cargo.lock) |
| `quinn` | `0.11.12` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `quinn-proto` | `0.11.19` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `quinn-udp` | `0.5.16` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `quote` | `1.0.47` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `rand` | `0.10.4` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `rand_core` | `0.10.1` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `rand_pcg` | `0.10.3` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `regex` | `1.13.2` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `regex-automata` | `0.4.19` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `regex-syntax` | `0.8.12` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `reqwest` | `0.12.28` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `ring` | `0.17.14` | `Apache-2.0 AND ISC` | Cargo registry (Cargo.lock) |
| `rustc-hash` | `2.1.3` | `Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `rustix` | `1.1.6` | `Apache-2.0 WITH LLVM-exception OR Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `rustls` | `0.23.46` | `Apache-2.0 OR ISC OR MIT` | Cargo registry (Cargo.lock) |
| `rustls-pki-types` | `1.16.0` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `rustls-webpki` | `0.103.17` | `ISC` | Cargo registry (Cargo.lock) |
| `rustversion` | `1.0.23` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `ryu` | `1.0.23` | `Apache-2.0 OR BSL-1.0` | Cargo registry (Cargo.lock) |
| `same-file` | `1.0.6` | `Unlicense/MIT` | Cargo registry (Cargo.lock) |
| `serde` | `1.0.229` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `serde_core` | `1.0.229` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `serde_derive` | `1.0.229` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `serde_json` | `1.0.154` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `serde_urlencoded` | `0.7.1` | `MIT/Apache-2.0` | Cargo registry (Cargo.lock) |
| `shlex` | `2.0.1` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `slab` | `0.4.12` | `MIT` | Cargo registry (Cargo.lock) |
| `smallvec` | `1.16.6` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `snap` | `1.1.2` | `BSD-3-Clause` | Cargo registry (Cargo.lock) |
| `socket2` | `0.6.5` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `stable_deref_trait` | `1.2.1` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `subtle` | `2.6.1` | `BSD-3-Clause` | Cargo registry (Cargo.lock) |
| `syn` | `2.0.119` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `syn` | `3.0.10` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `sync_wrapper` | `1.0.2` | `Apache-2.0` | Cargo registry (Cargo.lock) |
| `synstructure` | `0.14.0` | `MIT` | Cargo registry (Cargo.lock) |
| `tempfile` | `3.27.0` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `thiserror` | `1.0.69` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `thiserror` | `2.0.21` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `thiserror-impl` | `1.0.69` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `thiserror-impl` | `2.0.21` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `tinystr` | `0.8.5` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `tinyvec` | `1.13.3` | `Zlib OR Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `tokio` | `1.54.1` | `MIT` | Cargo registry (Cargo.lock) |
| `tokio-macros` | `2.7.2` | `MIT` | Cargo registry (Cargo.lock) |
| `tokio-rustls` | `0.26.6` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `tokio-stream` | `0.1.19` | `MIT` | Cargo registry (Cargo.lock) |
| `tokio-util` | `0.7.20` | `MIT` | Cargo registry (Cargo.lock) |
| `tonic` | `0.14.9` | `MIT` | Cargo registry (Cargo.lock) |
| `tonic-build` | `0.14.9` | `MIT` | Cargo registry (Cargo.lock) |
| `tonic-prost` | `0.14.9` | `MIT` | Cargo registry (Cargo.lock) |
| `tonic-prost-build` | `0.14.9` | `MIT` | Cargo registry (Cargo.lock) |
| `tower` | `0.5.3` | `MIT` | Cargo registry (Cargo.lock) |
| `tower-http` | `0.6.11` | `MIT` | Cargo registry (Cargo.lock) |
| `tower-layer` | `0.3.3` | `MIT` | Cargo registry (Cargo.lock) |
| `tower-service` | `0.3.3` | `MIT` | Cargo registry (Cargo.lock) |
| `tracing` | `0.1.44` | `MIT` | Cargo registry (Cargo.lock) |
| `tracing-attributes` | `0.1.31` | `MIT` | Cargo registry (Cargo.lock) |
| `tracing-core` | `0.1.36` | `MIT` | Cargo registry (Cargo.lock) |
| `try-lock` | `0.2.5` | `MIT` | Cargo registry (Cargo.lock) |
| `unicase` | `2.10.0` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `unicode-ident` | `1.0.27` | `(MIT OR Apache-2.0) AND Unicode-3.0` | Cargo registry (Cargo.lock) |
| `untrusted` | `0.9.0` | `ISC` | Cargo registry (Cargo.lock) |
| `url` | `2.5.9` | `MIT OR Apache-2.0` | Cargo registry (Cargo.lock) |
| `utf8_iter` | `1.1.0` | `Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `utf_types` | `1.0.0` | `Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `uuid` | `1.29.3` | `Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `vcpkg` | `0.2.15` | `MIT/Apache-2.0` | Cargo registry (Cargo.lock) |
| `walkdir` | `2.5.1` | `Unlicense/MIT` | Cargo registry (Cargo.lock) |
| `want` | `0.3.2` | `MIT` | Cargo registry (Cargo.lock) |
| `webpki-roots` | `1.0.12` | `CDLA-Permissive-2.0` | Cargo registry (Cargo.lock) |
| `writeable` | `0.6.4` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `wx-ime-protocol` | `0.1.0` | `Apache-2.0` | wx-ime-sdk@1ec70393cc9524c6c341cf768f090b0176586f72 |
| `wx-ime-sdk` | `0.1.0` | `Apache-2.0` | wx-ime-sdk@1ec70393cc9524c6c341cf768f090b0176586f72 |
| `yoke` | `0.8.4` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `yoke-derive` | `0.8.4` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `zerofrom` | `0.1.8` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `zerofrom-derive` | `0.1.8` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `zeroize` | `1.9.2` | `Apache-2.0 OR MIT` | Cargo registry (Cargo.lock) |
| `zerotrie` | `0.2.5` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `zerovec` | `0.11.9` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `zerovec-derive` | `0.11.7` | `Unicode-3.0` | Cargo registry (Cargo.lock) |
| `zmij` | `1.0.23` | `MIT` | Cargo registry (Cargo.lock) |
