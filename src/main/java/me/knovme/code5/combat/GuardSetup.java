package me.knovme.code5.combat;

import me.knovme.code5.Code5;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/**
 * Блок на ПКМ.
 *
 * Своя система блока не нужна: у Epic Fight она уже есть — скилл
 * {@code epicfight:guard}, который вешается на правую кнопку и поддерживает
 * ровно те категории оружия, в которые попал наш сет (uchigatana, sword, axe,
 * greatsword, longsword). Не поддерживается только dagger — кинжалом там
 * блокировать не задумано.
 *
 * Проблема была одна: по умолчанию игроку выдаются только COMBO_ATTACKS и
 * KNOCKDOWN_WAKEUP, а слот GUARD остаётся пустым — поэтому ПКМ ничего не делал,
 * скилл надо было экипировать руками в редакторе скиллов. Здесь мы кладём его в
 * слот при входе в мир, если игрок не занял слот сам.
 */
@EventBusSubscriber(modid = Code5.MOD_ID)
public final class GuardSetup {

    private GuardSetup() {
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!ModList.get().isLoaded("epicfight")) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) {
            return;
        }

        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(serverPlayer);
        if (patch == null) {
            return;
        }

        SkillContainer guardSlot = patch.getSkill(SkillSlots.GUARD);
        // Если игрок уже что-то поставил в слот блока — не перетираем его выбор.
        if (guardSlot == null || guardSlot.hasSkill()) {
            return;
        }
        guardSlot.setSkill(EpicFightSkills.GUARD.get());
    }
}
