package com.xzavier0722.mc.plugin.slimefun4.storage.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.xzavier0722.mc.plugin.slimefun4.storage.adapter.IDataSourceAdapter;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.DataScope;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.DataType;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.FieldKey;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.RecordKey;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.RecordSet;
import com.xzavier0722.mc.plugin.slimefun4.storage.event.SlimefunChunkDataLoadEvent;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.DataUtils;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.utils.tags.SlimefunTag;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import me.mrCookieSlime.Slimefun.api.BlockStorage;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPluginLoader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;

class BlockDataLoadingTest {
    private static final String MACHINE_ID = "TEST_STORAGE_BLOCK";
    private final TestAdapter adapter = new TestAdapter();
    private final ExecutorService reader = Executors.newSingleThreadExecutor();
    private World world;
    private BlockDataController controller;
    private SlimefunItem item;

    @TempDir
    Path pluginDataFolder;

    @BeforeEach
    void setUp() throws Exception {
        var server = MockBukkit.mock();
        world = server.addSimpleWorld("storage_world");
        // Slimefun 是 final；直接使用其测试构造函数，只安装存储测试所需的服务。
        Slimefun plugin;
        try (var descriptor = Slimefun.class.getResourceAsStream("/plugin.yml")) {
            plugin = new Slimefun(
                    new JavaPluginLoader(server),
                    new PluginDescriptionFile(descriptor),
                    pluginDataFolder.toFile(),
                    new File("slimefun.jar"));
        }
        setField(Slimefun.class, null, "instance", plugin);
        var manager = Slimefun.getDatabaseManager();
        setField(manager.getClass(), manager, "blockDataStorageType", StorageType.SQLITE);
        controller = ControllerHolder.createController(BlockDataController.class, StorageType.SQLITE);
        setField(ADataController.class, controller, "dataAdapter", adapter);
        setField(BlockDataController.class, controller, "chunkDataLoadMode", ChunkDataLoadMode.LOAD_WITH_CHUNK);
        controller.readExecutor = reader;

        item = new SlimefunItem(
                new ItemGroup(new NamespacedKey(plugin, "storage_test"), new ItemStack(Material.STONE)),
                new SlimefunItemStack(MACHINE_ID, Material.STONE, "存储测试方块"),
                RecipeType.NULL,
                new ItemStack[0]);
        Slimefun.getRegistry().getSlimefunItemIds().put(MACHINE_ID, item);
    }

    @AfterEach
    void tearDown() throws ReflectiveOperationException {
        reader.shutdownNow();
        ControllerHolder.clearControllers();
        setField(Slimefun.class, null, "instance", null);
        MockBukkit.unmock();
    }

    @Test
    void legacyIdentityLookupsDoNotLoadContents() {
        var location = world.getChunkAt(-10, 10).getBlock(0, 64, 0).getLocation();
        adapter.blockRecords = List.of(row(Map.of(FieldKey.SLIMEFUN_ID, MACHINE_ID)));
        controller.getBlockData(location);

        assertEquals(MACHINE_ID, BlockStorage.getLocationInfo(location, "id"));
        assertEquals(MACHINE_ID, BlockStorage.checkID(location));
        assertSame(item, BlockStorage.check(location));
        assertEquals(List.of(DataScope.BLOCK_RECORD), adapter.queries);
        assertFalse(controller.getBlockDataFromCache(location).isDataLoaded());

        assertNull(BlockStorage.getLocationInfo(location, "custom"));
        assertEquals(List.of(DataScope.BLOCK_RECORD, DataScope.BLOCK_DATA, DataScope.BLOCK_INVENTORY), adapter.queries);
    }

    @Test
    void anUnloadedIdentityLookupDoesNotSeedANewlyGeneratedChunk() {
        var location = unloadedLocation(-160, 160);
        adapter.blockRecords = List.of(row(Map.of(FieldKey.SLIMEFUN_ID, MACHINE_ID)));

        assertEquals(MACHINE_ID, BlockStorage.checkID(location));
        assertNull(controller.getBlockDataFromCache(location));
        controller.loadChunk(world.getChunkAt(-10, 10), true);

        assertNull(BlockStorage.checkID(location));
        assertEquals(List.of(DataScope.BLOCK_RECORD), adapter.queries);
    }

    @Test
    void legacyIdentityUsesTilePdcButDoesNotOverrideKnownEmptyChunk() throws Exception {
        SlimefunTag.TILE_ENTITIES.reload();
        var chunk = world.getChunkAt(0, 0);
        var block = chunk.getBlock(2, 64, 3);
        block.setType(Material.CHEST);
        Slimefun.getBlockDataService().setBlockData(block, MACHINE_ID);

        assertSame(item, BlockStorage.check(block.getLocation()));
        controller.loadChunk(chunk, true);
        assertNull(BlockStorage.checkID(block));
        assertTrue(adapter.queries.isEmpty());
    }

    @Test
    void loadsWorldWithTwoQueriesWithoutLoadingHistoricalChunks() throws ReflectiveOperationException {
        setField(BlockDataController.class, controller, "chunkDataLoadMode", ChunkDataLoadMode.LOAD_ON_STARTUP);
        var machine = unloadedLocation(-160, 160);
        var kvOnly = unloadedLocation(320, -320);
        var machineChunk = "storage_world;-10:10";
        var kvChunk = "storage_world;20:-20";
        adapter.worldBlocks = List.of(row(Map.of(
                FieldKey.CHUNK,
                machineChunk,
                FieldKey.LOCATION,
                "storage_world;-160:64:160",
                FieldKey.SLIMEFUN_ID,
                MACHINE_ID)));
        adapter.worldChunks = List.of(row(Map.of(
                FieldKey.CHUNK,
                kvChunk,
                FieldKey.DATA_KEY,
                "key",
                FieldKey.DATA_VALUE,
                DataUtils.blockDataBase64("value"))));

        List<String> loadEvents = new ArrayList<>();
        Bukkit.getPluginManager()
                .registerEvents(
                        new Listener() {
                            @EventHandler
                            public void onLoad(SlimefunChunkDataLoadEvent event) {
                                assertTrue(event.getChunkData().isDataLoaded());
                                loadEvents.add(event.getChunkData().getKey());
                            }
                        },
                        MockBukkit.createMockPlugin());
        controller.loadWorld(world);

        assertEquals(MACHINE_ID, BlockStorage.checkID(machine));
        assertEquals("value", controller.getChunkDataFromCache(kvOnly).getData("key"));
        assertTrue(controller.getChunkDataFromCache(machine).isDataLoaded());
        assertNull(controller.getBlockData(kvOnly));
        assertFalse(world.isChunkLoaded(-10, 10));
        assertFalse(world.isChunkLoaded(20, -20));
        assertEquals(2, loadEvents.size());
        assertEquals(Set.of(machineChunk, kvChunk), Set.copyOf(loadEvents));
        assertEquals(List.of(DataScope.CHUNK_DATA, DataScope.BLOCK_RECORD), adapter.queries);
    }

    @Test
    void doesNotPublishChunkValuesIfWorldBlockQueryFails() {
        adapter.worldChunks = List.of(row(Map.of(
                FieldKey.CHUNK, "storage_world;20:-20",
                FieldKey.DATA_KEY, "key",
                FieldKey.DATA_VALUE, DataUtils.blockDataBase64("value"))));
        adapter.failWorldBlocks = true;

        assertThrows(IllegalStateException.class, () -> controller.loadWorld(world));
        assertTrue(controller.getAllLoadedChunkData().isEmpty());
        assertEquals(List.of(DataScope.CHUNK_DATA, DataScope.BLOCK_RECORD), adapter.queries);
    }

    @Test
    void acceptsCaseFoldedKeysOnlyForTheSameWorld() {
        var location = unloadedLocation(-160, 160);
        var outside = unloadedLocation(320, -320);
        adapter.worldChunks = List.of(
                row(Map.of(
                        FieldKey.CHUNK,
                        "STORAGE_WORLD;-10:10",
                        FieldKey.DATA_KEY,
                        "key",
                        FieldKey.DATA_VALUE,
                        DataUtils.blockDataBase64("value"))),
                row(Map.of(
                        FieldKey.CHUNK,
                        "storage_world_other;20:-20",
                        FieldKey.DATA_KEY,
                        "key",
                        FieldKey.DATA_VALUE,
                        DataUtils.blockDataBase64("wrong"))));
        adapter.worldBlocks = List.of(row(Map.of(
                FieldKey.CHUNK,
                "STORAGE_WORLD;-10:10",
                FieldKey.LOCATION,
                "STORAGE_WORLD;-160:64:160",
                FieldKey.SLIMEFUN_ID,
                MACHINE_ID)));

        controller.loadWorld(world);

        assertEquals(1, controller.getAllLoadedChunkData().size());
        assertEquals("value", controller.getChunkDataFromCache(location).getData("key"));
        assertEquals(MACHINE_ID, BlockStorage.checkID(location));
        assertNull(controller.getBlockDataFromCache(outside));
    }

    @Test
    void aWorldReloadDoesNotRestoreDeletedChunkValuesInChunkLoadMode() {
        var chunk = world.getChunkAt(20, -20);
        controller.loadChunk(chunk, true);
        adapter.worldChunks = List.of(row(Map.of(
                FieldKey.CHUNK,
                "storage_world;20:-20",
                FieldKey.DATA_KEY,
                "deleted",
                FieldKey.DATA_VALUE,
                DataUtils.blockDataBase64("old"))));

        controller.loadWorld(world);

        assertNull(controller.getChunkDataFromCache(chunk).getData("deleted"));
    }

    private Location unloadedLocation(int x, int z) {
        return new Location(world, x, 64, z) {
            @Override
            public Chunk getChunk() {
                throw new AssertionError("查找方块记录不应加载物理区块");
            }
        };
    }

    private static void setField(Class<?> owner, Object target, String name, Object value)
            throws ReflectiveOperationException {
        var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static RecordSet row(Map<FieldKey, String> values) {
        var row = new RecordSet();
        values.forEach(row::put);
        return row;
    }

    private static final class TestAdapter implements IDataSourceAdapter<Void> {
        private final List<DataScope> queries = new ArrayList<>();
        private List<RecordSet> blockRecords = List.of();
        private List<RecordSet> worldChunks = List.of();
        private List<RecordSet> worldBlocks = List.of();
        private boolean failWorldBlocks;

        @Override
        public List<RecordSet> getData(RecordKey key, boolean distinct) {
            queries.add(key.getScope());
            return key.getScope() == DataScope.BLOCK_RECORD ? blockRecords : List.of();
        }

        @Override
        public List<RecordSet> getWorldData(RecordKey projection, String worldName) {
            queries.add(projection.getScope());
            if (failWorldBlocks && projection.getScope() == DataScope.BLOCK_RECORD) {
                throw new IllegalStateException("模拟世界方块表读取失败");
            }
            return projection.getScope() == DataScope.CHUNK_DATA ? worldChunks : worldBlocks;
        }

        @Override
        public void prepare(Void config) {}

        @Override
        public void initStorage(DataType type) {}

        @Override
        public void shutdown() {}

        @Override
        public void setData(RecordKey key, RecordSet item) {}

        @Override
        public void deleteData(RecordKey key) {}

        @Override
        public void patch() {}
    }
}
