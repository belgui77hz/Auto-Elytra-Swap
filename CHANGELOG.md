# Changelog

## [0.1.1-mc-26.4.1] - 12-29-2026

### Changed
- Improved elytra selection performance by scanning the inventory and enchantments in a single pass.
- Removed the bonus for unrelated enchantments so selection strictly follows Unbreaking, Mending, and Curse of Vanishing priorities.
- Restricted the toggle keybind with `KeyMappingContext.IN_GAME` so it only triggers outside menus and avoids keybind conflicts in Controls.
- Updated the mid-air flight recovery check from `isInWater()` to `isInLiquid()` to match vanilla `Player#tryToStartFallFlying()` behavior in water and lava.
- Marked pure helper methods in `ElytraReplacer` as `private static`, replaced `HOTBAR_SIZE` with `Inventory.isHotbarSlot(i)`, and removed redundant enchantment evaluation from `handlePendingFlightResume` (along with `isUsableGlider`).
- Updated Fabric API to `0.170.1+26.4.1`.

## [0.1.0-mc-26.4.1] - 12-22-2026

### Added
- Automatic elytra swap when the equipped elytra reaches 1 durability.
- Automatic flight re-engagement after swapping.
- Keybind (`G` by default) to toggle the mod on or off.
- MidnightLib config screen (`config/autoelytraswap.json`) to toggle the mod, chat messages, and totem animation.
- Colored chat notifications and totem-style pop animation on swap.
- Enchantment selection priority: skips Curse of Binding, prioritizes Unbreaking over Mending, and penalizes Curse of Vanishing.
