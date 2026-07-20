package me.knovme.code5.client.screen;

import me.knovme.code5.Code5;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;

/**
 * Категории вкладок инвентаря — иконки берутся из assets (icon_all.png и т.д.).
 * Квестовых предметов в моде пока нет — вкладка оставлена под будущий контент,
 * сейчас она всегда пустая.
 */
public enum InventoryFilter {

    ALL("Все", "icon_all"),
    WEAPON("Оружие", "icon_weapon"),
    ARMOR("Броня", "icon_armor"),
    MATERIAL("Материалы", "icon_materials"),
    CONSUMABLE("Расходники", "icon_consumables"),
    QUEST("Квест", "icon_quest");

    public final String label;
    public final ResourceLocation icon;

    InventoryFilter(String label, String iconName) {
        this.label = label;
        this.icon = ResourceLocation.fromNamespaceAndPath(Code5.MOD_ID, "textures/hud/inventory/" + iconName + ".png");
    }

    public boolean matches(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return switch (this) {
            case ALL -> true;
            case WEAPON -> isWeapon(stack);
            case ARMOR -> isArmor(stack);
            case CONSUMABLE -> isConsumable(stack);
            case QUEST -> false;
            case MATERIAL -> !isWeapon(stack) && !isArmor(stack) && !isConsumable(stack);
        };
    }

    private static boolean isWeapon(ItemStack stack) {
        // Мечи опознаём по тегу (туда же попадает наш стальной сет, если добавить
        // его в тег), остальное оружие — по классам предметов.
        var item = stack.getItem();
        return stack.is(ItemTags.SWORDS)
                || item instanceof AxeItem
                || item instanceof TridentItem
                || item instanceof MaceItem
                || item instanceof ProjectileWeaponItem
                || item.builtInRegistryHolder().key().location().getPath().startsWith("steel_set/");
    }

    private static boolean isArmor(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem;
    }

    private static boolean isConsumable(ItemStack stack) {
        return stack.has(DataComponents.FOOD) || stack.getItem() instanceof PotionItem;
    }
}
