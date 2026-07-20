package me.knovme.code5;

import me.knovme.code5.item.ModItems;
import me.knovme.code5.stats.ModAttachments;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

/**
 * Точка входа мода (NeoForge 1.21.1).
 *
 * Боёвка и анимации отданы Epic Fight — здесь остаётся то, что Epic Fight не
 * закрывает: предметы, характеристики (HP/стамина/мана) и свой инвентарь.
 */
@Mod(Code5.MOD_ID)
public class Code5 {

    public static final String MOD_ID = "code5";

    public Code5(IEventBus modBus, ModContainer container) {
        ModItems.register(modBus);
        ModAttachments.register(modBus);
    }
}
