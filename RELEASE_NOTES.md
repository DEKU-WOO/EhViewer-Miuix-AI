# 发布说明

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
