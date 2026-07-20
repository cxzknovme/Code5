package me.knovme.code5.stats;

import com.mojang.serialization.Codec;
import me.knovme.code5.Code5;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/**
 * Хранилище характеристик игрока. Data attachments сохраняются в файл игрока
 * и (с copyOnDeath) переживают смерть — своя логика persistence не нужна.
 */
public final class ModAttachments {

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Code5.MOD_ID);

    public static final Supplier<AttachmentType<Float>> STAMINA = ATTACHMENTS.register(
            "stamina",
            () -> AttachmentType.builder(() -> PlayerStats.MAX_STAMINA)
                    .serialize(Codec.FLOAT)
                    .copyOnDeath()
                    .build()
    );

    public static final Supplier<AttachmentType<Float>> MANA = ATTACHMENTS.register(
            "mana",
            () -> AttachmentType.builder(() -> PlayerStats.MAX_MANA)
                    .serialize(Codec.FLOAT)
                    .copyOnDeath()
                    .build()
    );

    private ModAttachments() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }
}
