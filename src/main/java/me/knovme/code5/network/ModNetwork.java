package me.knovme.code5.network;

import me.knovme.code5.Code5;
import me.knovme.code5.client.ClientStats;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Регистрация сетевых пакетов мода. */
@EventBusSubscriber(modid = Code5.MOD_ID)
public final class ModNetwork {

    private static final String PROTOCOL_VERSION = "1";

    private ModNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);

        registrar.playToClient(
                StatsSyncPayload.TYPE,
                StatsSyncPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    // Приём — только на клиенте; на выделенном сервере класса ClientStats нет.
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        ClientStats.accept(payload);
                    }
                })
        );
    }
}
