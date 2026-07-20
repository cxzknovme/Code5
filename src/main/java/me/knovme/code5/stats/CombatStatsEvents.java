package me.knovme.code5.stats;

import me.knovme.code5.Code5;
import me.knovme.code5.item.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Связка наших характеристик с боёвкой Epic Fight.
 *
 * Сама боёвка (анимации, комбо, коллайдеры) — целиком на Epic Fight, но урон в
 * итоге всё равно проходит через ванильные события, поэтому цеплять стамину
 * можно здесь: удар стальным оружием стоит стамины, а если её не хватило —
 * удар "выдыхается" и наносит заметно меньше урона.
 *
 * За счёт этого полоска стамины в HUD становится реальной боевой ресурсной
 * механикой, а не украшением.
 */
@EventBusSubscriber(modid = Code5.MOD_ID)
public final class CombatStatsEvents {

    private static final float ATTACK_STAMINA_COST = 12.0F;
    private static final float EXHAUSTED_DAMAGE_MULTIPLIER = 0.35F;

    private CombatStatsEvents() {
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker)) {
            return;
        }
        if (!ModItems.isSteelWeapon(attacker.getMainHandItem())) {
            return;
        }

        if (PlayerStats.tryConsumeStamina(attacker, ATTACK_STAMINA_COST)) {
            return;
        }

        // Стамины не хватило — удар вялый.
        event.setAmount(event.getAmount() * EXHAUSTED_DAMAGE_MULTIPLIER);
        attacker.level().playSound(
                null, attacker.getX(), attacker.getY(), attacker.getZ(),
                SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.PLAYERS, 0.8F, 1.0F
        );
    }
}
