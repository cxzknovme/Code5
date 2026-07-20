package me.knovme.code5.client;

import me.knovme.code5.network.StatsSyncPayload;
import me.knovme.code5.stats.PlayerStats;

/**
 * Клиентский кэш характеристик: сервер присылает значения, HUD их рисует.
 * Клиент сам ничего не считает — только отображает.
 */
public final class ClientStats {

    private static float stamina = PlayerStats.MAX_STAMINA;
    private static float mana = PlayerStats.MAX_MANA;

    private ClientStats() {
    }

    public static void accept(StatsSyncPayload payload) {
        stamina = payload.stamina();
        mana = payload.mana();
    }

    public static float stamina() {
        return stamina;
    }

    public static float mana() {
        return mana;
    }

    public static float staminaFraction() {
        return stamina / PlayerStats.MAX_STAMINA;
    }

    public static float manaFraction() {
        return mana / PlayerStats.MAX_MANA;
    }
}
