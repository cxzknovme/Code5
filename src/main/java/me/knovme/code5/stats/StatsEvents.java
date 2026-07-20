package me.knovme.code5.stats;

import me.knovme.code5.Code5;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Серверный тик характеристик: восстановление стамины/маны и трата стамины на
 * спринт. Пакет синхронизации шлём только когда значение реально изменилось,
 * чтобы не спамить сеть каждый тик.
 */
@EventBusSubscriber(modid = Code5.MOD_ID)
public final class StatsEvents {

    private static final float STAMINA_REGEN_PER_TICK = 0.5F;   // 10 в секунду
    private static final float STAMINA_SPRINT_DRAIN_PER_TICK = 0.25F; // 5 в секунду
    private static final float MANA_REGEN_PER_TICK = 0.1F;      // 2 в секунду

    private StatsEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player instanceof ServerPlayer)) {
            return;
        }

        boolean changed = false;

        float stamina = PlayerStats.getStamina(player);
        float staminaDelta = player.isSprinting() ? -STAMINA_SPRINT_DRAIN_PER_TICK : STAMINA_REGEN_PER_TICK;
        float newStamina = Mth.clamp(stamina + staminaDelta, 0.0F, PlayerStats.MAX_STAMINA);
        if (newStamina != stamina) {
            player.setData(ModAttachments.STAMINA, newStamina);
            changed = true;
        }

        // Без стамины спринт не тянем — иначе можно бежать бесконечно в минус.
        if (newStamina <= 0.0F && player.isSprinting()) {
            player.setSprinting(false);
        }

        float mana = PlayerStats.getMana(player);
        float newMana = Mth.clamp(mana + MANA_REGEN_PER_TICK, 0.0F, PlayerStats.MAX_MANA);
        if (newMana != mana) {
            player.setData(ModAttachments.MANA, newMana);
            changed = true;
        }

        if (changed) {
            PlayerStats.sync(player);
        }
    }

    /** При входе в мир клиент должен сразу узнать свои значения. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        PlayerStats.sync(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        PlayerStats.sync(event.getEntity());
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        PlayerStats.sync(event.getEntity());
    }
}
