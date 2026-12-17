# 方块存储 API 变更与附属兼容性

## 1. 范围

本次比较 `fix/sqlite-block-storage-performance` 的 `e3b655174` 与 `14a843f8c`。不修改数据库版本、位置键或库存格式。`US_ASCII` 来自已包含在基线里的 `3ee2513a6`，不是本次新增的 API 或编码变更。

## 2. 新增签名

| 类型 | 签名 | 影响 |
| --- | --- | --- |
| `BlockDataController` | `public @Nullable String getBlockId(Location l)` | 只查普通方块身份，不保证内容已加载。 |
| `IDataSourceAdapter<T>` | `List<RecordSet> getWorldData(RecordKey projection, String worldName)` | **新增抽象方法，无 default 实现。** 直接实现接口的第三方具体类必须补实现才能重新编译；旧二进制在调用缺失的方法时可能抛出 `AbstractMethodError`。 |
| `ADataController` | `protected List<RecordSet> getWorldData(RecordKey projection, String worldName)` | 转发给数据源。 |
| `SqlCommonAdapter` | `protected List<RecordSet> executeQuery(String sql, String... parameters)` | 新增参数化重载。只覆盖旧单参数方法不会拦截新重载。 |
| `SqlUtils` | `public static List<RecordSet> execWorldQuery(Connection conn, String sql, String... parameters) throws SQLException` | 只读世界元数据文本列，不用于二进制库存。原 `execQuery(Connection, String)` 不变。 |

`SqlCommonAdapter` 实现世界查询，MySQL、PostgreSQL 继承该实现，SQLite 覆盖它。新增的 `SlimefunChunkData` 构造器仅包内可见。

## 3. 调用契约

`BlockStorage.check`、`checkID`、`getLocationInfo(l, "id")` 签名保留，但不再隐式同步加载 KV、库存或菜单。`retrieve` 和内容读取仍走完整加载路径。索引无法判定时，仅主线程且物理区块已驻留才尝试读取 TileState PDC；仅接受已注册且非 `UniversalBlock` 的 ID，不凭 PDC 创建数据库记录。

自定义适配器每个世界分别返回 `CHUNK_DATA(chunk, data_key, data_val)` 和 `BLOCK_RECORD(chunk, loc, sf_id)` 的投影。传入原始世界名，匹配字面量 `世界名;` 前缀，不能把 `_`、`%` 当通配符。两批查询完成后装填缓存、同步发布区块事件。默认机器内容按区块异步提交，不保证事件触发时库存已就绪。

## 4. 边界与错误

| 条件 | 行为 |
| --- | --- |
| 已有记录、删除标记或已就绪区块的空位 | 以内存为准，不查 PDC 或 SQL。 |
| 索引与 PDC 均无法判定 | `LOAD_ON_STARTUP` 返回 `null`；`LOAD_WITH_CHUNK` 可同步查 `BLOCK_RECORD`，不缓存空结果。 |
| 世界查询投影为空 | 内置 SQL 适配器拒绝空投影，不退回 `SELECT *`。 |
| 任一世界查询失败 | 传播异常，不发布仅查完一张表的结果。 |

## 5. 兼容性示例

- 普通附属只调用 `checkID` 判断机器类型：不需要改签名。
- 附属依赖 `checkID` 顺便初始化菜单：改用 `BlockStorage.getInventory` 或显式加载内容。
- 第三方直接实现 `IDataSourceAdapter`：实现世界查询并重新编译；不能以空列表代替未实现的读取，否则启动时可能漏掉整个世界的数据。

## 6. 验证

`BlockDataLoadingTest` 覆盖身份与内容分离、PDC、区块生成、事件及失败时不发布部分数据；`SqliteWorldDataTest` 覆盖实际 SQLite 查询和普通启动查询。第三方实现需另测两种投影、相似世界名及旧实现升级；本地测试不代表外部附属已验证。

## 7. 历史物品 API：`3ee2513a6`，非本次变更

该提交将数据库版本从 2 升到 3。`DataUtils.serializeItemStack(ItemStack)` 和 `deserializeItemStack(String)` 保留但标记弃用，新增 `serializeItemStackBytes(ItemStack)`、`deserializeItemStack(byte[])`、`isLegacyItemStack(byte[])`。`RecordSet` 新增 `put(FieldKey, byte[])`、`getValue`、`getAllValues`。保留旧签名不等于新旧序列化字节完全一致。

- 错误：把二进制库存先转为 ASCII 字符串，或直接调用 `deserializeItemStack(null)`（重载歧义）。
- 正确：二进制原样交给 `deserializeItemStack(byte[])`；仅旧 Base64 文本使用 ASCII。传空值时明确类型，例如 `deserializeItemStack((byte[]) null)`。旧方法描述符由 `PublicStorageApiCompatibilityTest` 检查。
