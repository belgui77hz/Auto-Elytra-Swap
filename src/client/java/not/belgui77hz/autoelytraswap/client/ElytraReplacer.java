// Copyright (C) 2026 belgui77hz
package not.belgui77hz.autoelytraswap.client;

import eu.midnightdust.lib.config.MidnightConfig;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.OptionalInt;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

public final class ElytraReplacer {
    private static final int CHESTPLATE_MENU_SLOT = 6;
    private static final int HOTBAR_MENU_OFFSET = 36;
    private static final int SWAP_COOLDOWN_TICKS = 2;
    private static final int MAX_RESUME_TICKS = 4;

    private static final int UNBREAKING_WEIGHT = 100;
    private static final int MENDING_BONUS = 50;
    private static final int VANISHING_PENALTY = 50;

    private int swapCooldownTicks;
    private int resumeFlightTicks;

    public void toggle(LocalPlayer player) {
        AutoElytraSwapConfig.enabled = !AutoElytraSwapConfig.enabled;
        MidnightConfig.write(AutoElytraSwapClient.MOD_ID);
        if (!AutoElytraSwapConfig.enabled) {
            resumeFlightTicks = 0;
        }

        if (player == null || !AutoElytraSwapConfig.chatMessages) {
            return;
        }

        String key = AutoElytraSwapConfig.enabled
                ? "autoelytraswap.message.enabled"
                : "autoelytraswap.message.disabled";
        ChatFormatting color = AutoElytraSwapConfig.enabled ? ChatFormatting.GREEN : ChatFormatting.RED;
        sendNotification(player, Component.translatable(key).withStyle(color));
    }

    public void onClientTick(Minecraft client) {
        if (swapCooldownTicks > 0) {
            swapCooldownTicks--;
        }

        LocalPlayer player = client.player;
        MultiPlayerGameMode gameMode = client.gameMode;
        ClientPacketListener connection = client.getConnection();
        if (player == null || gameMode == null || connection == null) {
            resetState();
            return;
        }

        if (!AutoElytraSwapConfig.enabled) {
            return;
        }

        if (resumeFlightTicks > 0) {
            handlePendingFlightResume(player, connection);
        }

        if (swapCooldownTicks > 0
                || player.containerMenu != player.inventoryMenu
                || !player.inventoryMenu.getCarried().isEmpty()
                || !isBrokenGlider(player.getItemBySlot(EquipmentSlot.CHEST))) {
            return;
        }

        InventoryScan scan = scanInventory(player.getInventory());
        ReplacementMatch match = scan.best();
        if (match == null) {
            return;
        }

        boolean shouldResumeFlight = player.isFallFlying()
                || (isMidAir(player) && player.getDeltaMovement().y < 0.0);
        ItemStack displayIcon = match.stack().copy();

        swapWithChestSlot(gameMode, player, match.menuSlot());
        swapCooldownTicks = SWAP_COOLDOWN_TICKS;

        if (AutoElytraSwapConfig.totemAnimation) {
            player.displayItemActivation(displayIcon);
        }

        if (AutoElytraSwapConfig.chatMessages) {
            sendSwapNotification(player, match.remaining(), displayIcon.getMaxDamage(), scan.usableCount() - 1);
        }

        if (shouldResumeFlight) {
            resumeFlightTicks = MAX_RESUME_TICKS;
            handlePendingFlightResume(player, connection);
        }
    }

    private void handlePendingFlightResume(LocalPlayer player, ClientPacketListener connection) {
        if (!isMidAir(player)) {
            resumeFlightTicks = 0;
            return;
        }

        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!isGlider(chest) || chest.nextDamageWillBreak()) {
            resumeFlightTicks = 0;
            return;
        }

        if (player.isFallFlying()) {
            resumeFlightTicks--;
            return;
        }

        // Player#tryToStartFallFlying only flips the client flag; mirror LocalPlayer by sending the packet.
        if (player.tryToStartFallFlying()) {
            connection.send(new ServerboundPlayerCommandPacket(
                    player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
            resumeFlightTicks = 0;
            return;
        }

        resumeFlightTicks--;
    }

    private static boolean isMidAir(LocalPlayer player) {
        return !player.onGround() && !player.isInLiquid() && !player.onClimbable();
    }

    private static boolean isGlider(ItemStack stack) {
        return !stack.isEmpty() && stack.has(DataComponents.GLIDER);
    }

    private static boolean isBrokenGlider(ItemStack stack) {
        return isGlider(stack) && stack.nextDamageWillBreak();
    }

    private static InventoryScan scanInventory(Inventory inventory) {
        ReplacementMatch best = null;
        int usableCount = 0;

        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            ItemStack candidate = inventory.getItem(i);
            if (!isGlider(candidate) || candidate.nextDamageWillBreak()) {
                continue;
            }

            OptionalInt score = evaluateEnchantments(candidate);
            if (score.isEmpty()) {
                continue;
            }

            usableCount++;
            int remaining = candidate.getMaxDamage() - candidate.getDamageValue();
            int enchantScore = score.getAsInt();
            if (isBetterCandidate(best, enchantScore, remaining)) {
                int menuSlot = Inventory.isHotbarSlot(i) ? HOTBAR_MENU_OFFSET + i : i;
                best = new ReplacementMatch(menuSlot, enchantScore, remaining, candidate);
            }
        }

        return new InventoryScan(best, usableCount);
    }

    private static OptionalInt evaluateEnchantments(ItemStack stack) {
        int score = 0;
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : stack.getEnchantments().entrySet()) {
            Holder<Enchantment> holder = entry.getKey();
            if (holder.is(Enchantments.BINDING_CURSE)) {
                return OptionalInt.empty();
            }

            if (holder.is(Enchantments.UNBREAKING)) {
                score += entry.getIntValue() * UNBREAKING_WEIGHT;
            } else if (holder.is(Enchantments.MENDING)) {
                score += MENDING_BONUS;
            } else if (holder.is(Enchantments.VANISHING_CURSE)) {
                score -= VANISHING_PENALTY;
            }
        }
        return OptionalInt.of(score);
    }

    private static boolean isBetterCandidate(ReplacementMatch currentBest, int enchantScore, int remaining) {
        if (currentBest == null) {
            return true;
        }
        return enchantScore != currentBest.enchantScore()
                ? enchantScore > currentBest.enchantScore()
                : remaining > currentBest.remaining();
    }

    private static void swapWithChestSlot(MultiPlayerGameMode gameMode, LocalPlayer player, int sourceMenuSlot) {
        int containerId = player.inventoryMenu.containerId;
        gameMode.handleContainerInput(containerId, sourceMenuSlot, 0, ContainerInput.PICKUP, player);
        gameMode.handleContainerInput(containerId, CHESTPLATE_MENU_SLOT, 0, ContainerInput.PICKUP, player);
        gameMode.handleContainerInput(containerId, sourceMenuSlot, 0, ContainerInput.PICKUP, player);
    }

    private static void sendSwapNotification(LocalPlayer player, int remaining, int max, int spareCount) {
        String spareKey = spareCount == 1 ? "autoelytraswap.message.spare.one" : "autoelytraswap.message.spare.many";
        Component details = Component.translatable(
                        "autoelytraswap.message.details",
                        remaining,
                        max,
                        spareCount,
                        Component.translatable(spareKey))
                .withStyle(ChatFormatting.AQUA);
        MutableComponent body = Component.translatable("autoelytraswap.message.swapped")
                .withStyle(ChatFormatting.YELLOW)
                .append(details);
        sendNotification(player, body);
    }

    private static void sendNotification(LocalPlayer player, Component body) {
        MutableComponent message = Component.translatable("autoelytraswap.message.prefix")
                .withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                .append(body);
        player.sendSystemMessage(message);
    }

    private void resetState() {
        swapCooldownTicks = 0;
        resumeFlightTicks = 0;
    }

    private record ReplacementMatch(int menuSlot, int enchantScore, int remaining, ItemStack stack) {}

    private record InventoryScan(ReplacementMatch best, int usableCount) {}
}
