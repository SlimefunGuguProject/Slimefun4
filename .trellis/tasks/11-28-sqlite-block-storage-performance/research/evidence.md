# 现场证据与基线源码

## 现场

- [Spark 公开摘要](https://spark.lucko.me/thumb/xSnDZPA5ue.png)：Purpur 1.21.11，采样 14 分 1 秒，MSPT P95 70.2ms，峰值 1250ms。动态火焰图未独立读取；`9.93% / 82,172ms`、`7.56% / 62,588ms` 和 `__lll_lock_wait` 来自用户提供的报告分析，不作为已复测数值。
- [日志](https://api.mclo.gs/1/raw/N23xhQV) 20:25:25–20:25:55 连续转储：SlimeGlue `BlockListener.onBlockBreak:21` → `BlockStorage.check:139` → `checkID:153` → `getLocationInfo:78` → `getBlockData:72` → `BlockDataController.loadBlockData:987` → `SqliteAdapter.getData:103` → `SqlUtils.execQuery:168` → `org.sqlite.core.NativeDB.step`。这是主线程进入原生 SQLite 的证据，不足以确定锁持有者、checkpoint 归因或 busy handler 行为。
- 同一日志 20:09:20 主世界加载 `239,510ms`，期间四次 `Timed out waiting for world statistics`；总启动 `364.431s`。20:14:37 的 `49506.9ms` / `25334 blocks` 是 **Slimefun 性能分析器**的 ticker 统计，不是 Paper 单 Tick，也没有证据与同一条 SQL 因果相连。
- `profile-storage` 连接池告警是独立配置问题，不能单凭该告警认定 `block-storage` 卡顿原因。

## `origin/master` / `c111c3573`

- `BlockStorage.java:65–79`：完整加载助手在 `id` 特判之前执行；`:132–162` 的检查重载共同路径会受影响。
- `BlockDataController.java:490–541`：按加载模式选择纯缓存/按位置查询；后者落到 `BLOCK_RECORD`，查空不记忆。`:1556–1578` 的按位置缓存助手还可能用 `Location#getChunk()`；`:977–1049` 是真实方块数据、库存和菜单加载。
- `BlockDataController.java:826–896`：`loadWorld` 查两张表的 `DISTINCT chunk`，再用 `LocationUtils.toChunk` 和 `loadChunk` 读每区块两张表。`LocationUtils.java:64–70` 的 `getChunkAt(..., false)` 也可能加载已有区块；它不是 `isChunkLoaded`。
- `ChunkDataLoadMode.java:3–9`：`LOAD_ON_STARTUP` 的普通读取仅查缓存。`SlimefunStartupTask.java:49–53` 在这个模式注册 `WorldListener`；不能随意将缓存准备改为异步最终一致。
- `SqliteAdapter.java:215–254`：`CHUNK_DATA` 有 `(chunk, data_key)` 复合主键，`BLOCK_RECORD` 有 `index_chunk`。SQLite [官方优化器说明](https://www.sqlite.org/optoverview.html#the_like_optimization)指出，默认大小写不敏感的 `LIKE` 与现有二进制索引排序不匹配；`DISTINCT` 的计划可能表现为**覆盖索引扫描**，不应一概表述为物理全表扫描。验证改为范围后的 `SEARCH`。
- `SqliteConfig.java:19–25` 只显式设置 WAL、同步及锁模式等参数；URL 未设置 `busy_timeout` 不等于驱动没有默认超时，也不等于该参数能治愈原生互斥等待。

## 服主临时缓解

先备份配置和数据库。基线 `SlimefunDatabaseManager.java:58–60,84–86` 已对两个 SQLite 存储分组强制使用单写线程（不会采用配置的 `writeExecutorThread`）。4 核环境可适度减少 `readExecutorThread`，使相应分组满足池大小建议；不要仅靠提高连接上限增加并发。`block-storage.yml` 可试 `dataLoadMode: LOAD_WITH_CHUNK`，会把部分启动成本转移到区块首次访问，仍要观察运行期间 MSPT。切换数据库类型不会自动迁移已有数据。
