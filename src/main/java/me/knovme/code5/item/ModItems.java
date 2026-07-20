package me.knovme.code5.item;

import me.knovme.code5.Code5;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * Предметы стального сета. Пути реестра совпадают с путями моделей
 * (assets/code5/models/item/steel_set/*.json) и текстур, поэтому ассеты,
 * оставшиеся от прошлой версии, подхватываются как есть.
 */
public final class ModItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Code5.MOD_ID);

    public static final DeferredItem<Item> STEEL_KATANA = weapon("katana");
    public static final DeferredItem<Item> STEEL_SWORD = weapon("sword");
    public static final DeferredItem<Item> STEEL_KNIFE = weapon("knife");
    public static final DeferredItem<Item> STEEL_AXE = weapon("axe");
    public static final DeferredItem<Item> STEEL_HAMMER = weapon("hammer");
    public static final DeferredItem<Item> STEEL_BAT = weapon("bat");
    public static final DeferredItem<Item> STEEL_KEY = weapon("key");

    /** Багровая катана: та же модель, перекрашенная текстура, свой красный след. */
    public static final DeferredItem<Item> CRIMSON_KATANA =
            ITEMS.registerSimpleItem("crimson_katana", new Item.Properties().stacksTo(1));

    /** Порядок отображения в творческой вкладке. */
    private static final List<DeferredItem<Item>> COMBAT_TAB_ORDER = List.of(
            STEEL_SWORD, STEEL_KATANA, CRIMSON_KATANA, STEEL_KNIFE, STEEL_AXE, STEEL_HAMMER, STEEL_BAT, STEEL_KEY
    );

    /** Боевое оружие (ключ сюда не входит) — им Epic Fight даёт боёвку, а мы списываем стамину. */
    private static final List<DeferredItem<Item>> WEAPONS = List.of(
            STEEL_SWORD, STEEL_KATANA, CRIMSON_KATANA, STEEL_KNIFE, STEEL_AXE, STEEL_HAMMER, STEEL_BAT
    );

    public static boolean isSteelWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (DeferredItem<Item> weapon : WEAPONS) {
            if (stack.is(weapon.get())) {
                return true;
            }
        }
        return false;
    }

    private ModItems() {
    }

    private static DeferredItem<Item> weapon(String name) {
        return ITEMS.registerSimpleItem("steel_set/" + name, new Item.Properties().stacksTo(1));
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(ModItems::addToCreativeTab);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            COMBAT_TAB_ORDER.forEach(item -> event.accept(item.get()));
        }
    }
}
