package com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon;

import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_BACKPACK_ID;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_BACKPACK_NAME;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_BACKPACK_NUM;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_BACKPACK_SIZE;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_CHUNK;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_DATA_KEY;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_DATA_VALUE;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_INVENTORY_ITEM;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_INVENTORY_SLOT;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_LOCATION;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_PLAYER_NAME;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_PLAYER_UUID;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_RESEARCH_KEY;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_SLIMEFUN_ID;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_TABLE_METADATA_KEY;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_TABLE_METADATA_VALUE;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_UNIVERSAL_TRAITS;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.FIELD_UNIVERSAL_UUID;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.TABLE_NAME_BACKPACK;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.TABLE_NAME_BACKPACK_INVENTORY;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.TABLE_NAME_BLOCK_DATA;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.TABLE_NAME_BLOCK_INVENTORY;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.TABLE_NAME_BLOCK_RECORD;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.TABLE_NAME_CHUNK_DATA;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.TABLE_NAME_PLAYER_PROFILE;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.TABLE_NAME_PLAYER_RESEARCH;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.TABLE_NAME_TABLE_METADATA;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.TABLE_NAME_UNIVERSAL_DATA;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.TABLE_NAME_UNIVERSAL_INVENTORY;
import static com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlcommon.SqlConstants.TABLE_NAME_UNIVERSAL_RECORD;

import com.xzavier0722.mc.plugin.slimefun4.storage.common.DataScope;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.FieldKey;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.FieldMapper;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.RecordSet;
import io.github.bakedlibs.dough.collections.Pair;
import java.sql.Connection;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class SqlUtils {

    private static final FieldMapper<String> mapper;

    static {
        var fieldMap = new HashMap<FieldKey, String>();
        fieldMap.put(FieldKey.PLAYER_UUID, FIELD_PLAYER_UUID);
        fieldMap.put(FieldKey.PLAYER_NAME, FIELD_PLAYER_NAME);
        fieldMap.put(FieldKey.RESEARCH_ID, FIELD_RESEARCH_KEY);
        fieldMap.put(FieldKey.BACKPACK_ID, FIELD_BACKPACK_ID);
        fieldMap.put(FieldKey.BACKPACK_NUMBER, FIELD_BACKPACK_NUM);
        fieldMap.put(FieldKey.BACKPACK_NAME, FIELD_BACKPACK_NAME);
        fieldMap.put(FieldKey.BACKPACK_SIZE, FIELD_BACKPACK_SIZE);
        fieldMap.put(FieldKey.INVENTORY_SLOT, FIELD_INVENTORY_SLOT);
        fieldMap.put(FieldKey.INVENTORY_ITEM, FIELD_INVENTORY_ITEM);
        fieldMap.put(FieldKey.LOCATION, FIELD_LOCATION);
        fieldMap.put(FieldKey.CHUNK, FIELD_CHUNK);
        fieldMap.put(FieldKey.SLIMEFUN_ID, FIELD_SLIMEFUN_ID);
        fieldMap.put(FieldKey.DATA_KEY, FIELD_DATA_KEY);
        fieldMap.put(FieldKey.DATA_VALUE, FIELD_DATA_VALUE);
        fieldMap.put(FieldKey.UNIVERSAL_UUID, FIELD_UNIVERSAL_UUID);
        fieldMap.put(FieldKey.UNIVERSAL_TRAITS, FIELD_UNIVERSAL_TRAITS);
        fieldMap.put(FieldKey.METADATA_KEY, FIELD_TABLE_METADATA_KEY);
        fieldMap.put(FieldKey.METADATA_VALUE, FIELD_TABLE_METADATA_VALUE);
        mapper = new FieldMapper<>(fieldMap);
    }

    public static String mapTable(DataScope scope) {
        return switch (scope) {
            case PLAYER_PROFILE -> TABLE_NAME_PLAYER_PROFILE;
            case PLAYER_RESEARCH -> TABLE_NAME_PLAYER_RESEARCH;
            case BACKPACK_PROFILE -> TABLE_NAME_BACKPACK;
            case BACKPACK_INVENTORY -> TABLE_NAME_BACKPACK_INVENTORY;
            case BLOCK_RECORD -> TABLE_NAME_BLOCK_RECORD;
            case BLOCK_DATA -> TABLE_NAME_BLOCK_DATA;
            case CHUNK_DATA -> TABLE_NAME_CHUNK_DATA;
            case BLOCK_INVENTORY -> TABLE_NAME_BLOCK_INVENTORY;
            case UNIVERSAL_INVENTORY -> TABLE_NAME_UNIVERSAL_INVENTORY;
            case UNIVERSAL_RECORD -> TABLE_NAME_UNIVERSAL_RECORD;
            case UNIVERSAL_DATA -> TABLE_NAME_UNIVERSAL_DATA;
            case TABLE_METADATA -> TABLE_NAME_TABLE_METADATA;
            case NONE -> throw new IllegalArgumentException("NONE cannot be a storage data scope!");
        };
    }

    public static String mapTable(DataScope scope, String prefix) {
        return prefix + mapTable(scope);
    }

    public static String mapField(FieldKey key) {
        if (key == FieldKey.PLAYER_BACKPACK_NUM) {
            key = FieldKey.BACKPACK_NUMBER;
        }
        return mapper.get(key);
    }

    public static FieldKey mapField(String key) {
        return mapper.get(key);
    }

    public static Optional<String> buildFieldStr(Set<FieldKey> fields) {
        if (fields.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(
                String.join(", ", fields.stream().map(SqlUtils::mapField).toList()));
    }

    public static String buildConditionStr(List<Pair<FieldKey, String>> conditions) {
        if (conditions.isEmpty()) {
            return "";
        }

        return " WHERE "
                + String.join(
                        " AND ",
                        conditions.stream()
                                .map(condition -> buildKvStr(condition.getFirstValue(), condition.getSecondValue()))
                                .toList());
    }

    /**
     * @deprecated 请使用 {@link #buildKvStr(FieldKey, Object)}
     */
    @Deprecated
    public static String buildKvStr(FieldKey key, String val) {
        return buildKvStr(key, (Object) val);
    }

    public static String buildKvStr(FieldKey key, Object val) {
        if (val instanceof byte[] bytes) {
            return mapField(key) + "=" + toBinarySqlValStr(bytes, false);
        }
        var stringVal = (String) val;
        return mapField(key) + (isWildcardsMatching(stringVal) ? " LIKE " : "=") + toSqlValStr(key, stringVal);
    }

    /**
     * @deprecated 请使用 {@link #toSqlValStr(FieldKey, Object)}
     */
    @Deprecated
    public static String toSqlValStr(FieldKey key, String val) {
        return toSqlValStr(key, (Object) val);
    }

    public static String toSqlValStr(FieldKey key, Object val) {
        if (val instanceof byte[] bytes) {
            return toBinarySqlValStr(bytes, false);
        }
        var stringVal = (String) val;
        return key.isNumType() ? stringVal : "'" + stringVal + "'";
    }

    public static String toPostgreSqlValStr(FieldKey key, Object val) {
        return val instanceof byte[] bytes ? toBinarySqlValStr(bytes, true) : toSqlValStr(key, val);
    }

    public static List<RecordSet> execQuery(Connection conn, String sql) throws SQLException {
        try (var stmt = conn.createStatement()) {
            try (var result = stmt.executeQuery(sql)) {
                List<RecordSet> re = null;
                ResultSetMetaData metaData = null;
                int columnCount = 0;
                while (result.next()) {
                    if (re == null) {
                        re = new ArrayList<>();
                        metaData = result.getMetaData();
                        columnCount = metaData.getColumnCount();
                    }
                    var row = new RecordSet();
                    for (var i = 1; i <= columnCount; i++) {
                        var field = SqlUtils.mapField(metaData.getColumnName(i));
                        if (field == FieldKey.INVENTORY_ITEM) {
                            var storedItem = result.getObject(i);
                            row.put(
                                    field,
                                    storedItem instanceof byte[] bytes
                                            ? bytes
                                            : storedItem
                                                    .toString()
                                                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                        } else {
                            row.put(field, result.getString(i));
                        }
                    }
                    row.readonly();
                    re.add(row);
                }
                return re == null ? Collections.emptyList() : Collections.unmodifiableList(re);
            }
        }
    }

    public static List<RecordSet> execWorldQuery(Connection conn, String sql, String... parameters)
            throws SQLException {
        try (var stmt = conn.prepareStatement(sql)) {
            for (var i = 0; i < parameters.length; i++) {
                stmt.setString(i + 1, parameters[i]);
            }
            try (var result = stmt.executeQuery()) {
                var metaData = result.getMetaData();
                var fields = new FieldKey[metaData.getColumnCount()];
                for (int i = 0; i < fields.length; i++) {
                    fields[i] = mapField(metaData.getColumnName(i + 1));
                }
                List<RecordSet> records = new ArrayList<>();
                while (result.next()) {
                    var row = new RecordSet();
                    for (int i = 0; i < fields.length; i++) {
                        row.put(fields[i], result.getString(i + 1));
                    }
                    row.readonly();
                    records.add(row);
                }
                return Collections.unmodifiableList(records);
            }
        }
    }

    public static void execSql(Connection conn, String sql) throws SQLException {
        try (var stmt = conn.createStatement()) {
            stmt.execute(sql);
        }
    }

    public static int execUpdate(Connection conn, String sql) throws SQLException {
        try (var stmt = conn.createStatement()) {
            return stmt.executeUpdate(sql);
        }
    }

    private static boolean isWildcardsMatching(String val) {
        return val.endsWith("%") || val.contains("%");
    }

    private static String toBinarySqlValStr(byte[] val, boolean postgresql) {
        var hex = java.util.HexFormat.of().formatHex(val);
        return postgresql ? "decode('" + hex + "', 'hex')" : "X'" + hex + "'";
    }
}
