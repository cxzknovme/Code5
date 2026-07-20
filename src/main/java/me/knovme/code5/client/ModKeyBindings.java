package me.knovme.code5.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

/** Клавиши мода. Регистрируются на модовой шине из {@link Code5Client}. */
public final class ModKeyBindings {

    public static final String CATEGORY = "key.categories.code5";

    public static final KeyMapping WORLD_MAP = new KeyMapping(
            "key.code5.world_map", InputConstants.Type.KEYSYM, InputConstants.KEY_M, CATEGORY);

    private ModKeyBindings() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterKeyMappingsEvent.class, event -> event.register(WORLD_MAP));
    }
}
