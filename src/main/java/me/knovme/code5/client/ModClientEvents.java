package me.knovme.code5.client;

import me.knovme.code5.Code5;
import me.knovme.code5.client.entity.FlatItemEntityRenderer;
import me.knovme.code5.client.hud.MinimapHudLayer;
import me.knovme.code5.client.hud.StatsHudLayer;
import me.knovme.code5.client.map.WorldMapData;
import me.knovme.code5.client.map.WorldMapScreen;
import me.knovme.code5.client.screen.Code5InventoryScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Клиентская обвязка: свои слои HUD, свой экран инвентаря, отключение заменённых ванильных элементов. */
@EventBusSubscriber(modid = Code5.MOD_ID, value = Dist.CLIENT)
public final class ModClientEvents {

    private ModClientEvents() {
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(
                VanillaGuiLayers.HOTBAR,
                ResourceLocation.fromNamespaceAndPath(Code5.MOD_ID, "stats_bars"),
                new StatsHudLayer()
        );
        event.registerAbove(
                VanillaGuiLayers.HOTBAR,
                ResourceLocation.fromNamespaceAndPath(Code5.MOD_ID, "minimap"),
                new MinimapHudLayer()
        );
    }

    /**
     * Ванильные подсказки обведены фиолетовым — он выбивается из нашего
     * золотисто-коричневого интерфейса. Перекрашиваем рамку и подложку разом
     * для ВСЕХ подсказок в игре, а не только для наших экранов.
     *
     * Цвета взяты из той же палитры, что рамки инвентаря и ячейки слотов.
     */
    @SubscribeEvent
    public static void styleTooltips(RenderTooltipEvent.Color event) {
        event.setBackgroundStart(0xF01C1109);   // тёмно-коричневая подложка
        event.setBackgroundEnd(0xF0140C06);
        event.setBorderStart(0xFFD08C30);       // золото рамки
        event.setBorderEnd(0xFF8A5A1E);         // и его затемнение книзу
    }

    /** Свой рендер выброшенных предметов: лежат плашмя + луч редкости. */
    @SubscribeEvent
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(EntityType.ITEM, FlatItemEntityRenderer::new);
    }

    /**
     * Ванильные сердца, голод и полоска опыта (LVL) больше не нужны — их роль
     * играют наши полоски HP / стамины / маны.
     */
    @SubscribeEvent
    public static void hideReplacedVanillaLayers(RenderGuiLayerEvent.Pre event) {
        ResourceLocation layer = event.getName();
        if (layer.equals(VanillaGuiLayers.PLAYER_HEALTH)
                || layer.equals(VanillaGuiLayers.FOOD_LEVEL)
                || layer.equals(VanillaGuiLayers.EXPERIENCE_BAR)) {
            event.setCanceled(true);
        }
    }

    /**
     * Карта разведывается фоном, пока игрок ходит по миру, — иначе при первом
     * открытии она была бы пустой всюду, кроме текущего радиуса прогрузки.
     * Здесь же ловим саму клавишу M.
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        WorldMapData.tick(mc);

        if (mc.screen == null && ModKeyBindings.WORLD_MAP.consumeClick()) {
            mc.setScreen(new WorldMapScreen());
        }
    }

    /**
     * Клавиша инвентаря открывает наш экран. Используем то же меню игрока, что и
     * ваниль, поэтому регистрировать своё MenuType и слать пакеты не нужно.
     */
    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof InventoryScreen)) {
            return;
        }
        var player = Minecraft.getInstance().player;
        if (player != null) {
            event.setNewScreen(new Code5InventoryScreen(player.inventoryMenu, player.getInventory()));
        }
    }
}
