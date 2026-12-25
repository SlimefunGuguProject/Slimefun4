# 修复 BlockMenu Inventory 构造函数缺失 preset 初始化

## 目标

让 `BlockMenu(BlockMenuPreset, Location, Inventory)` 与其他构造函数一样完成 `preset.clone(this)` 初始化，同时保留传入 Inventory 中的已存物品。

## 背景与证据

- `BlockMenu.java` 的 `Inventory` 构造函数（commit `68c243b30` 引入）只执行 `this.location = l; this.inventory = inv;`，跳过了 `preset.clone(this)`。
- 对比同文件 `ItemStack[]` 构造函数：先写入物品，再 `preset.clone(this)` 与 `this.getContents()`。
- 唯一调用点为 `BlockDataController.move()`：调用前已执行 `menu.lock()` → `InventoryUtil.closeInventory(this.inventory)` 关闭全部查看者，因此无需为保留玩家视图而复用旧 `Inventory` 实例。
- 直接复用旧实例会同时导致：点击处理器、打开/关闭处理器、`size`、`setPlayerInventoryClickable(true)`、`newInstance` 初始化全部缺失；且 `Inventory` 的 holder 仍指向旧 `BlockMenu`（持有旧位置），`MenuListener` 会按旧菜单处理点击。

## 需求与验收

- [x] `Inventory` 构造函数委托至 `ItemStack[]` 构造函数，以 `inv.getContents()` 保留物品并完成完整 preset 初始化。
- [x] 添加回归测试，断言已存物品、菜单尺寸、背包可点击性、preset 点击处理器、新 `Inventory` 实例及 `newInstance` 回调。
- [x] 运行 `spotlessCheck`、`test`、`build` 全部通过。

## 范围外

- 重构 `BlockMenuPreset.clone()` 或改写旧 `ChestMenu` 体系。
- 修改 `BlockDataController.move()` 的方块移动流程。
