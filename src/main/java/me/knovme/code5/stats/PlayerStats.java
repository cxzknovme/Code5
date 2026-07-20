package me.knovme.code5.stats;

import me.knovme.code5.network.StatsSyncPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Доступ к характеристикам игрока. Значения серверно-авторитетны: меняем их
 * только на сервере и после изменения шлём владельцу пакет синхронизации,
 * чтобы клиент знал, что рисовать в HUD.
 *
 * HP отдельно не храним — используется ванильное здоровье игрока.
 */
public final class PlayerStats {

    public static final float MAX_STAMINA = 100.0F;
    public static final float MAX_MANA = 100.0F;

    private PlayerStats() {
    }

    public static float getStamina(Player player) {
        return player.getData(ModAttachments.STAMINA);
    }

    public static float getMana(Player player) {
        return player.getData(ModAttachments.MANA);
    }

    public static void setStamina(Player player, float value) {
        player.setData(ModAttachments.STAMINA, Mth.clamp(value, 0.0F, MAX_STAMINA));
        sync(player);
    }

    public static void setMana(Player player, float value) {
        player.setData(ModAttachments.MANA, Mth.clamp(value, 0.0F, MAX_MANA));
        sync(player);
    }

    public static void addStamina(Player player, float delta) {
        setStamina(player, getStamina(player) + delta);
    }

    public static void addMana(Player player, float delta) {
        setMana(player, getMana(player) + delta);
    }

    /**
     * Пытается списать стамину. Если не хватает — ничего не тратит.
     *
     * @return true, если списание прошло
     */
    public static boolean tryConsumeStamina(Player player, float cost) {
        if (getStamina(player) < cost) {
            return false;
        }
        addStamina(player, -cost);
        return true;
    }

    /** Аналогично для маны. */
    public static boolean tryConsumeMana(Player player, float cost) {
        if (getMana(player) < cost) {
            return false;
        }
        addMana(player, -cost);
        return true;
    }

    /** Отправляет текущие значения владельцу (на клиенте — просто no-op). */
    public static void sync(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer,
                    new StatsSyncPayload(getStamina(player), getMana(player)));
        }
    }
}
