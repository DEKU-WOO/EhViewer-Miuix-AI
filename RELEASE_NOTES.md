# 发布说明

## 1.20.0-r153-ai

本次更新从主上游 `137458/EhViewer-Miuix`（`0695ebb`、`fc4bd48`）手工摘取合入多项纯 Kotlin 稳定性、并发与安全加固补丁（完整保留本机协程 `Mutex`、网络超时与可重试连接优化、VPS 历史同步、磁盘快照池、CBZ 修复、自建 Cloudflare 反代更新与 LiquidGlass/MIUIX 定制）：

### 修复与安全加固

- **下载路径穿越防御**
  - 加固 `DownloadManager`、`EhDB`、`SpiderDen` 与 `DownloadThumbInterceptor`：拦截空白目录名、`.`/`..`、绝对路径与路径分隔符写入或清理下载根目录之外，缩略图缓存文件扩展名改用白名单校验。
- **下载会话回调隔离**
  - 新增 `DownloadCallbackSession` 并重构 `DownloadManager` 会话跟踪与测速通道，切换或取消下载任务后旧任务的进度、速度与完成回调不再串扰新任务通知。
- **Cronet / SpiderQueen / 偏好写入 / 动画 WebP 并发加固**
  - `CronetEngine` 引入 `CronetRequestCompletion` 状态机与连接/读取双超时看门狗，防止迟到回调覆盖超时判定，同时保留本机私有直接缓冲与可重试网络异常映射。
  - `SpiderQueen` 引入 `SpiderModeState` 与完成态原子判定，修复下载/阅读模式切换锁序与退出下载后失败页无法重试的问题，并保留按页 `Mutex` 串行与 `nl` 重试机制。
  - `PrefDelegate` 串行化异步写入并消除冷读钉住默认值问题，避免高频并发改配置丢写入。
  - 动画 WebP（`AnimatedWebPDecoder` / `AnimatedWebPDrawable` / `Image`）改为独立直接缓冲并补充弱引用兜底回收与 `reachabilityFence`，防止缓存驱逐或回收竞态导致原生句柄泄漏。
- **PendingIntent 与内部 Intent 校验**
  - 新增 `InternalIntentGuard`（应用私有持久令牌）与 `IntentPolicy`，为下载中/已完成通知分配独立 `requestCode`，在 `MainActivity` 校验下载跳转、更新安装与外部 `file://` 私有目录访问，兼容进程重启后的合法通知跳转。

## 1.20.0-r152-ai

本次更新从上游 `137458/EhViewer-Miuix` 精选合入多项纯 Kotlin 数据库、存储、链接解析与启动流程稳定性修复（完整保留本机 VPS 历史同步、磁盘快照池、自建 Cloudflare 反代更新与 LiquidGlass/MIUIX 定制）：

### 修复与安全加固

- **数据库与存储持久化（EHV-03）**
  - 搜索建议（`SearchDao`）与下载标签过滤（`DownloadLabelDao`）对 SQLite `LIKE` 通配符（`%`、`_`、`\`）显式转义，输入特殊字符不再误匹配。
  - 阅读进度写入（`ProgressDao`）改为原子判断画廊存在性，消除与历史清理及 VPS 历史同步并发落库时的外键竞态异常。
  - SAF 文件复制（`AndroidFileSystem` / `ChunkedTransfer`）改用分块精确传输并在未传满字节时抛出 `IOException`，同时修复管道型描述符复制回退；数据库导入临时文件改用时间戳 + 原子自增序号防冲突并确保异常时清理残留。
- **链接解析安全校验（EHV-04）**
  - 阅读器详情页图片链接解析（`GalleryDetailPageLinksParser`）切换为 Ktor `Url` 解析，仅放行官方域名白名单的 HTTP/HTTPS 链接并拒绝携带 `userinfo@` 的伪装地址。
  - 画廊单页链接解析（`GalleryPageUrlParser`）拦截 `gid <= 0` 与异常页码，避免无效链接触发错误请求。
- **启动弹窗异常隔离（EHV-05）**
  - 引入独立的 `DialogDismissedException` 与 `ignoreDialogDismiss`，隔离用户主动关闭启动提示弹窗的取消信号，避免误中断后续自动更新检查。
