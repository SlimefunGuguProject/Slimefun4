package com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlUtils;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.DataScope;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.FieldKey;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.RecordKey;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.RecordSet;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SqliteWorldDataTest {
    @Test
    void readsBothWorldMetadataTablesWithExistingIndexes() throws Exception {
        var world = "world%_'\\";
        var chunk = world + ";-2:3";
        var location = world + ";-32:64:48";
        try (var connection = openDatabase()) {
            var adapter = new InMemoryAdapter(connection);
            for (var name : List.of(world, world + "_nether", "World%_'\\", "worldXY'\\")) {
                insertMetadata(connection, name);
            }

            var chunkData = adapter.getWorldData(
                    new RecordKey(DataScope.CHUNK_DATA, Set.of(FieldKey.CHUNK, FieldKey.DATA_KEY, FieldKey.DATA_VALUE)),
                    world);
            var blockRecords = adapter.getWorldData(
                    new RecordKey(
                            DataScope.BLOCK_RECORD, Set.of(FieldKey.CHUNK, FieldKey.LOCATION, FieldKey.SLIMEFUN_ID)),
                    world);

            assertEquals(
                    List.of(Map.of(FieldKey.CHUNK, chunk, FieldKey.DATA_KEY, "state", FieldKey.DATA_VALUE, "ready")),
                    chunkData.stream().map(RecordSet::getAllValues).toList());
            assertEquals(
                    List.of(Map.of(
                            FieldKey.CHUNK, chunk, FieldKey.LOCATION, location, FieldKey.SLIMEFUN_ID, "MACHINE")),
                    blockRecords.stream().map(RecordSet::getAllValues).toList());
            assertEquals(2, adapter.queries.size());
            assertIndexedRange(connection, adapter.queries.getFirst(), world, "sqlite_autoindex_chunk_data_1");
            assertIndexedRange(connection, adapter.queries.getLast(), world, "index_chunk");
        }
    }

    @Test
    void readsUniversalRecordsOnStartup() throws Exception {
        try (var connection = openDatabase()) {
            var adapter = new InMemoryAdapter(connection);
            var key = new RecordKey(
                    DataScope.UNIVERSAL_RECORD,
                    Set.of(FieldKey.SLIMEFUN_ID, FieldKey.UNIVERSAL_UUID, FieldKey.UNIVERSAL_TRAITS));
            assertTrue(adapter.getData(key).isEmpty());
        }
    }

    @Test
    void returnsOnlyRequestedColumns() throws Exception {
        try (var connection = openDatabase()) {
            var adapter = new InMemoryAdapter(connection);
            insertMetadata(connection, "world");

            for (var scope : List.of(DataScope.CHUNK_DATA, DataScope.BLOCK_RECORD)) {
                var rows = adapter.getWorldData(new RecordKey(scope, Set.of(FieldKey.CHUNK)), "world");
                assertEquals(
                        List.of(Map.of(FieldKey.CHUNK, "world;-2:3")),
                        rows.stream().map(RecordSet::getAllValues).toList());
            }
        }
    }

    private static Connection openDatabase() throws SQLException, ClassNotFoundException {
        Class.forName("org.sqlite.JDBC");
        return DriverManager.getConnection("jdbc:sqlite::memory:");
    }

    private static void insertMetadata(Connection connection, String world) throws SQLException {
        var chunk = world + ";-2:3";
        try (var statement = connection.prepareStatement(
                "INSERT INTO chunk_data (chunk, data_key, data_val) VALUES (?, 'state', 'ready')")) {
            statement.setString(1, chunk);
            statement.executeUpdate();
        }
        try (var statement =
                connection.prepareStatement("INSERT INTO block_record (chunk, loc, sf_id) VALUES (?, ?, 'MACHINE')")) {
            statement.setString(1, chunk);
            statement.setString(2, world + ";-32:64:48");
            statement.executeUpdate();
        }
    }

    private static void assertIndexedRange(Connection connection, Query query, String world, String index)
            throws SQLException {
        assertEquals(List.of(world + ";", world + "<"), query.parameters());
        try (var statement = connection.prepareStatement("EXPLAIN QUERY PLAN " + query.sql())) {
            for (int i = 0; i < query.parameters().size(); i++) {
                statement.setString(i + 1, query.parameters().get(i));
            }
            try (var plan = statement.executeQuery()) {
                assertTrue(plan.next());
                var detail = plan.getString("detail");
                assertTrue(detail.startsWith("SEARCH "), detail);
                assertTrue(detail.contains(index), detail);
                assertTrue(detail.contains("chunk>?") && detail.contains("chunk<?"), detail);
            }
        }
    }

    private record Query(String sql, List<String> parameters) {}

    private static final class InMemoryAdapter extends SqliteAdapter {
        private final Connection connection;
        private final List<Query> queries = new ArrayList<>();

        private InMemoryAdapter(Connection connection) throws ReflectiveOperationException {
            this.connection = connection;
            // 复用生产区块表和索引的定义，不执行需要 Slimefun 实例的版本表初始化。
            var createBlockTables = SqliteAdapter.class.getDeclaredMethod("createBlockStorageTables");
            createBlockTables.setAccessible(true);
            createBlockTables.invoke(this);
        }

        @Override
        public void executeSql(String sql) {
            try {
                SqlUtils.execSql(connection, sql);
            } catch (SQLException e) {
                throw new AssertionError(sql, e);
            }
        }

        @Override
        protected List<RecordSet> executeQuery(String sql, String... parameters) {
            queries.add(new Query(sql, List.of(parameters)));
            try {
                return parameters.length == 0
                        ? SqlUtils.execQuery(connection, sql)
                        : SqlUtils.execWorldQuery(connection, sql, parameters);
            } catch (SQLException e) {
                throw new AssertionError(sql, e);
            }
        }
    }
}
