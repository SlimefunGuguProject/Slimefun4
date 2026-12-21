# 缓解 SQLite 方块存储主线程阻塞与启动慢

## 目标

面向 4 核 vCPU、SQLite 的受限服务器，切断已知的破坏方块事件身份检查到同步库存查询的调用链，并移除启动期世界元数据加载的逐区块查询和区块访问开销。原始基线为 `c111c3573`，提交前已同步 `origin/master` 至 `14a843f8c`，实现分支为 `fix/sqlite-block-storage-performance`；不混入 #1213 内存优化分支。

## 背景与证据

- [Spark](https://spark.lucko.me/xSnDZPA5ue) 的公开摘要确认 MSPT P95 为 70.2ms、峰值 1250ms；用户提供的火焰图归因和 [服务器日志](https://api.mclo.gs/1/raw/N23xhQV) 的证据边界详见 [研究记录](research/evidence.md)。日志直接确认 40 秒 Watchdog 和主世界 `239,510ms` 的加载耗时。
- 公开 API 保持原有查询语义。不能为了消除同步访问而把未知位置当作已确认不存在：附属可能用返回值保护未完整预载的方块。

## 需求与验收

- [x] **P0：身份与内容分离。** `BlockStorage.check`、`checkID` 和 `getLocationInfo(l, "id")` 不加载 KV、库存或物理区块。已知记录、删除标记和就绪区块的空位均不查库。
- [x] **P0：优先使用已有数据。** 索引未知时仅在主线程读取驻留区块的方块实体 PDC。仍不能判定时仅 `LOAD_WITH_CHUNK` 允许查询 `BLOCK_RECORD`，不缓存空结果。
- [x] **P1：批量、索引化读取世界元数据。** `loadWorld` 不逐区块查 `CHUNK_DATA` / `BLOCK_RECORD`，每个世界两条元数据查询，SQLite 两表用现有索引完成世界前缀范围读取。不能混入近似世界名或将通配字符错误解释；MySQL、PostgreSQL 的合法世界数据仍可加载，无需迁移数据库。
- [x] **P1：保持加载契约。** 批量装填不通过 `World.getChunkAt` 遍历历史区块，保留仅有区块 KV 的区块、有效方块过滤、已有缓存值和数据加载事件。既有默认加载任务仍异步运行，不为每个方块一次性提交一个任务；不更改完整加载中的菜单、迁移或 ticker 规则。
- [x] 添加聚焦回归测试（记录 SQL 次数、SQLite `EXPLAIN QUERY PLAN`、不解析真实区块、身份检查和PDC），运行格式检查、相关测试和构建。记录实际验证限制。
- [ ] 在真实 4 核 SQLite 服务器用相同数据、配置和附属版本做前后对照，确认启动时间与破坏事件 MSPT 的改善；不承诺固定秒数或消灭所有同步数据库路径。另在真实 MySQL/PostgreSQL 服务上验证兼容路径。

## 范围外

- P2 的写入事务改造、全局 `PreparedStatement` 迁移、SQLite 连接参数及默认线程数改动；世界查询局部参数化不属于全局改造。
- 修改或发布 SlimeGlue、迁移服主数据库、调整生产服配置、合并 #1213 或部署至生产服。
