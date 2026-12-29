# EhViewer-Miuix-AI 上游仓库清单

> **最后更新**：2026-12-29  
> **定位说明**：本项目已收敛为**唯一主上游**跟踪模式；所有巡检与对照优先使用 `gh api` 只读查询，**严禁私自将参考或已移除仓库添加为 `git remote`**。

---

## 一、 唯一主上游

| 仓库 | 状态 | 跟踪重点 |
| :--- | :--- | :--- |
| `137458/EhViewer-Miuix` | 活跃（唯一主上游） | E 站解析规则与安全校验、画廊下载器/阅读器/Cronet/SpiderQueen 并发与 Bug 修复、SQLite/SAF 持久层加固、C/Rust 原生底层安全修复；对大范围 MIUIX/COUI UI 重构与桌面端裁剪仅做评估、不盲目照搬 |

---

## 二、 已移除 / 失效的上游仓库

| 仓库 | 状态 | 说明 |
| :--- | :--- | :--- |
| `LuoKX/EhViewer` | 已移除（2026-12-29） | 自 `2023-10-10`（`1.8.9.7`）起停更超过 3 年，代码基线严重过时，不再纳入巡检 |
| `FooIbar/EhViewer` | 已失效（DMCA 封禁） | 原上游仓库已于 `2026-10-05` 因 **DMCA（HTTP 451 Repository access blocked）** 被 GitHub 封禁下架，不可访问与跟踪 |

---

## 三、 合并与借鉴时的红线检查

1. **Rust / C 原生模块与 `libehviewer.so` 红线**：本机 `app/src/main/cpp/archive.c` 含自研 CBZ 打包修复（`8f17af9`），**严禁直接用上游预编译的 `app/src/main/jniLibs/arm64-v8a/libehviewer.so` 覆盖本地文件**，也**严禁只同步 C/Rust 源码不重编 `.so`**；同步原生改动必须源码级手工合并后通过 `-PbuildNative` 云端重编。
2. **核心定制保护**：合并上游时严禁破坏本机 `BuildConfig` 扩展字段与版本号流水线、本地磁盘快照池冷启动优化（`TabDiskSnapshotStore`）、VPS 同步与飞牛 WebDAV 功能（`VpsHistorySyncManager` / `WebDavClient`）、协程 `Mutex` 并发修复、Android 17 LiquidGlass/RenderNode 防递归渲染管线、平板竖排磁性 Dock 以及自建 Cloudflare 反代更新机制（`AppUpdater.kt` / `gh.52613484.xyz`）。
