package me.knovme.code5.client;

import me.knovme.code5.Code5;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

/**
 * Клиентская точка входа. Существует отдельно от {@link Code5}, чтобы всё
 * клиентское — клавиши, экраны, рендер — не попадало на сервер даже классами.
 */
@Mod(value = Code5.MOD_ID, dist = Dist.CLIENT)
public class Code5Client {

    public Code5Client(IEventBus modBus, ModContainer container) {
        ModKeyBindings.register(modBus);
    }
}
