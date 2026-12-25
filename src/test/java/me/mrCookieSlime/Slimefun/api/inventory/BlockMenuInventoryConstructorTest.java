package me.mrCookieSlime.Slimefun.api.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.utils.ChestMenuUtils;
import java.io.File;
import java.nio.file.Path;
import javax.annotation.Nonnull;
import me.mrCookieSlime.Slimefun.api.item_transport.ItemTransportFlow;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPluginLoader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;

class BlockMenuInventoryConstructorTest {

    @TempDir
    Path pluginDataFolder;

    private World world;

    @BeforeEach
    void setUp() throws Exception {
        var server = MockBukkit.mock();
        world = server.addSimpleWorld("block_menu_world");
        Slimefun plugin;
        try (var descriptor = Slimefun.class.getResourceAsStream("/plugin.yml")) {
            plugin = new Slimefun(
                    new JavaPluginLoader(server),
                    new PluginDescriptionFile(descriptor),
                    pluginDataFolder.toFile(),
                    new File("slimefun.jar"));
        }
        setField(Slimefun.class, null, "instance", plugin);
    }

    @AfterEach
    void tearDown() throws ReflectiveOperationException {
        setField(Slimefun.class, null, "instance", null);
        MockBukkit.unmock();
    }

    @Test
    void inventoryConstructorInitializesPresetAndKeepsContents() {
        var preset = new TestPreset();
        Location location = world.getChunkAt(0, 0).getBlock(0, 64, 0).getLocation();
        Inventory source = Bukkit.createInventory(null, 27);
        ItemStack stored = new ItemStack(Material.IRON_INGOT, 5);
        source.setItem(10, stored);

        BlockMenu menu = new BlockMenu(preset, location, source);

        assertEquals(stored, menu.getItemInSlot(10));
        assertEquals(27, menu.getSize());
        assertTrue(menu.isPlayerInventoryClickable());
        assertNotNull(menu.getMenuClickHandler(3));
        assertNotSame(source, menu.toInventory());
        assertTrue(preset.newInstanceCalled);
    }

    private static void setField(Class<?> clazz, Object instance, String name, Object value)
            throws ReflectiveOperationException {
        var field = clazz.getDeclaredField(name);
        field.setAccessible(true);
        field.set(instance, value);
    }

    private static class TestPreset extends BlockMenuPreset {
        private boolean newInstanceCalled;

        TestPreset() {
            super("TEST_BLOCK_MENU_INVENTORY", "Test Menu");
        }

        @Override
        public void init() {
            setSize(27);
            drawBackground(ChestMenuUtils.getBackground(), new int[] {0, 1, 2});
            addItem(3, ChestMenuUtils.getInputSlotTexture(), ChestMenuUtils.getEmptyClickHandler());
        }

        @Override
        public boolean canOpen(@Nonnull Block b, @Nonnull Player p) {
            return true;
        }

        @Override
        public int[] getSlotsAccessedByItemTransport(ItemTransportFlow flow) {
            return new int[0];
        }

        @Override
        public void newInstance(@Nonnull BlockMenu menu, @Nonnull Location l) {
            newInstanceCalled = true;
        }
    }
}
