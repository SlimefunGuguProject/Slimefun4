# 技术设计

## P0：身份查询

`BlockStorage.getLocationInfo(Location, String)` 的 `id` 分支委托 `BlockDataController#getBlockId(Location)`，`checkID` 和各 `check` 重载继续走该路径。其他 KV/菜单方法不变；`retrieve` 仍完整加载再清除数据。

身份查询先看已有区块索引、删除标记和已就绪区块的空位；未知位置仅在主线程且区块已驻留时查看 PDC，只接受已注册的非通用方块 ID。仍未知时，`LOAD_WITH_CHUNK` 可按位置读取 `BLOCK_RECORD`，不回填区块、不缓存空结果。完整读取仍可按原流程解析物理区块。

## P1：世界批量读取

1. 数据源按世界取出 `CHUNK_DATA(chunk, data_key, data_value)` 及 `BLOCK_RECORD(chunk, location, sfid)`，不查 `DISTINCT chunk`。SQLite 使用绑定的二进制词典序范围 `[world + ";", world + "<")`；其他 SQL 方言使用转义的绑定 `LIKE`。控制器将同一世界的历史大小写变体归到当前名称，但不接管另一已加载世界，也不匹配其他相似名称。
2. 控制器按世界 UUID 和坐标构造 `SlimefunChunkData`，或保留已有容器。合并不覆盖未保存值和本地删除墓碑；`LOAD_WITH_CHUNK` 显式重载不会再次装填已就绪的区块 KV，避免复活待写入的删除。填完元数据才标为已加载。先读取两张表；SQL 失败不发布只读了一张表的结果。
3. 主线程维护 `loadWorld` 和 `SlimefunChunkDataLoadEvent` 的同步发布语义；不把公开 API 改成先返回再填充，这会使只读缓存的插件调用返回假阴性。事件本身不查询 Minecraft 区块，但附属若显式调用事件的 `getChunk`，仍可触发加载，这是原有契约。
4. 默认完整加载仍进入读线程池，世界批量路径按区块提交预加载任务。它仍可能触发原有注册、迁移和菜单行为，不能视为本任务已经移除所有启动期查询或所有区块访问。`loadChunk` 为事件/显式加载保留原入口，不在此任务并行重做完整加载调度。

两批元数据仍按原有同步契约在启动调用线程读取；本轮降低 SQL 和区块加载次数，不宣称去除启动期全部主线程 JDBC。后续如果仍然过慢，需单独设计对附属可见的世界就绪契约。
