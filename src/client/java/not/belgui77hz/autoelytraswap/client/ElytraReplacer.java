package not.belgui77hz.autoelytraswap.client;

import eu.midnightdust.lib.config.MidnightConfig;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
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
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class ElytraReplacer {
    private static final int CHESTPLATE_MENU_SLOT = 6;
    private static final int HOTBAR_SIZE = 9;
    private static final int HOTBAR_MENU_OFFSET = 36;
    private static final int SWAP_COOLDOWN_TICKS = 2;
    private static final int MAX_RESUME_TICKS = 4;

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

        if (swapCooldownTicks > 0) {
            return;
        }

        ItemStack carried = player.inventoryMenu.getCarried();
        if (player.containerMenu != player.inventoryMenu || !carried.isEmpty()) {
            return;
        }

        ItemStack chestStack = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!isBrokenGlider(chestStack)) {
            return;
        }

        Inventory inventory = player.getInventory();
        ReplacementMatch match = findBestReplacement(inventory);
        if (match == null) {
            return;
        }

        boolean shouldResumeFlight = player.isFallFlying() || canAttemptMidAirResume(player);
        ItemStack displayIcon = match.stack().copy();
        int newRemaining = match.remaining();
        int newMax = match.stack().getMaxDamage();
        int spareCount = countUsableGliders(inventory) - 1;

        swapWithChestSlot(gameMode, player, match.menuSlot());
        swapCooldownTicks = SWAP_COOLDOWN_TICKS;

        if (AutoElytraSwapConfig.totemAnimation) {
            player.displayItemActivation(displayIcon);
        }

        if (AutoElytraSwapConfig.chatMessages) {
            sendSwapNotification(player, newRemaining, newMax, spareCount);
        }

        if (shouldResumeFlight) {
            resumeFlightTicks = MAX_RESUME_TICKS;
            handlePendingFlightResume(player, connection);
        }
    }

    private void handlePendingFlightResume(LocalPlayer player, ClientPacketListener connection) {
        if (player.onGround() || player.isInWater() || player.onClimbable()) {
            resumeFlightTicks = 0;
            return;
        }

        ItemStack chestStack = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!isUsableGlider(chestStack)) {
            resumeFlightTicks = 0;
            return;
        }

        if (player.isFallFlying()) {
            resumeFlightTicks--;
            return;
        }

        // Player#tryToStartFallFlying only flips the client flag; mirror LocalPlayer by sending the packet.
        if (player.tryToStartFallFlying()) {
            ServerboundPlayerCommandPacket packet = new ServerboundPlayerCommandPacket(
                    player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING);
            connection.send(packet);
            resumeFlightTicks = 0;
            return;
        }

        resumeFlightTicks--;
    }

    private boolean canAttemptMidAirResume(LocalPlayer player) {
        return !player.onGround() && !player.isInWater() && !player.onClimbable() && player.getDeltaMovement().y < 0.0;
    }

    private boolean isBrokenGlider(ItemStack stack) {
        return !stack.isEmpty() && stack.has(DataComponents.GLIDER) && stack.nextDamageWillBreak();
    }

    private boolean isUsableGlider(ItemStack stack) {
        return !stack.isEmpty()
                && stack.has(DataComponents.GLIDER)
                && !stack.nextDamageWillBreak()
                && !hasBindingCurse(stack);
    }

    private boolean hasBindingCurse(ItemStack stack) {
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : stack.getEnchantments().entrySet()) {
            if (entry.getKey().is(Enchantments.BINDING_CURSE)) {
                return true;
            }
        }
        return false;
    }

    private ReplacementMatch findBestReplacement(Inventory inventory) {
        ReplacementMatch best = null;

        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            ItemStack candidate = inventory.getItem(i);
            if (!isUsableGlider(candidate)) {
                continue;
            }

            int remaining = candidate.getMaxDamage() - candidate.getDamageValue();
            int enchantScore = scoreEnchantments(candidate);
            if (isBetterCandidate(best, enchantScore, remaining)) {
                int menuSlot = i < HOTBAR_SIZE ? HOTBAR_MENU_OFFSET + i : i;
                best = new ReplacementMatch(menuSlot, enchantScore, remaining, candidate);
            }
        }

        return best;
    }

    private boolean isBetterCandidate(ReplacementMatch currentBest, int enchantScore, int remaining) {
        if (currentBest == null) {
            return true;
        }

        if (enchantScore != currentBest.enchantScore()) {
            return enchantScore > currentBest.enchantScore();
        }

        return remaining > currentBest.remaining();
    }

    private int scoreEnchantments(ItemStack stack) {
        ItemEnchantments enchantments = stack.getEnchantments();
        int score = 0;
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            Holder<Enchantment> holder = entry.getKey();
            int level = entry.getIntValue();
            if (holder.is(Enchantments.UNBREAKING)) {
                score += level * 100;
            } else if (holder.is(Enchantments.MENDING)) {
                score += 50;
            } else if (holder.is(Enchantments.VANISHING_CURSE)) {
                score -= 50;
            } else {
                score += level * 5;
            }
        }
        return score;
    }

    private int countUsableGliders(Inventory inventory) {
        int count = 0;
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            if (isUsableGlider(inventory.getItem(i))) {
                count++;
            }
        }
        return count;
    }

    private void swapWithChestSlot(MultiPlayerGameMode gameMode, LocalPlayer player, int sourceMenuSlot) {
        int containerId = player.inventoryMenu.containerId;
        gameMode.handleContainerInput(containerId, sourceMenuSlot, 0, ContainerInput.PICKUP, player);
        gameMode.handleContainerInput(containerId, CHESTPLATE_MENU_SLOT, 0, ContainerInput.PICKUP, player);
        gameMode.handleContainerInput(containerId, sourceMenuSlot, 0, ContainerInput.PICKUP, player);
    }

    private void sendSwapNotification(LocalPlayer player, int remaining, int max, int spareCount) {
        String spareKey = spareCount == 1 ? "autoelytraswap.message.spare.one" : "autoelytraswap.message.spare.many";
        Component spareLabel = Component.translatable(spareKey);
        MutableComponent body = Component.translatable("autoelytraswap.message.swapped")
                .withStyle(ChatFormatting.YELLOW)
                .append(Component.translatable("autoelytraswap.message.details", remaining, max, spareCount, spareLabel)
                        .withStyle(ChatFormatting.AQUA));
        sendNotification(player, body);
    }

    private void sendNotification(LocalPlayer player, Component body) {
        MutableComponent prefix = Component.translatable("autoelytraswap.message.prefix")
                .withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                .append(body);
        player.sendSystemMessage(prefix);
    }

    private void resetState() {
        swapCooldownTicks = 0;
        resumeFlightTicks = 0;
    }

    private record ReplacementMatch(int menuSlot, int enchantScore, int remaining, ItemStack stack) {}
}
