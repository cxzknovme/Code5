package me.knovme.code5.client.map;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

/**
 * Определяет цвет блока на карте по РЕАЛЬНОЙ текстуре его верхней грани, а не по
 * 62-цветной палитре карт ({@code MapColor}). Из-за этого доски выглядят досками,
 * листва — листвой, а песок отличается от песчаника: карта читается как снимок
 * мира сверху, а не как схема.
 *
 * Как это устроено: у блока берётся его запечённая модель, из неё — грани,
 * смотрящие вверх, у грани — её спрайт в атласе, и по пикселям спрайта считается
 * средний цвет. Спрайты часто серые (трава, листва, вода) и раскрашиваются под
 * биом уже в игре — поэтому к среднему цвету отдельно домножается биомная
 * подкраска через {@link net.minecraft.client.color.block.BlockColors}.
 *
 * Разбор модели и чтение пикселей — недёшево, поэтому средний цвет текстуры
 * кэшируется на состояние блока. Меняется от точки к точке только подкраска
 * (она зависит от биома), и её домножаем каждый раз заново.
 */
public final class TopTextureSampler {

    /** Средний цвет текстуры (ARGB, всегда непрозрачный) и индекс подкраски (-1 — без неё). */
    private record Base(int rgb, int tintIndex) {
    }

    /** rgb == FAILED означает «текстуру прочитать не удалось» — падаем на палитру карт. */
    private static final int FAILED = 0;

    /** Пиксели прозрачнее этого в среднем цвете не участвуют (стекло, листья по краям). */
    private static final int ALPHA_CUTOFF = 128;

    private static final Map<BlockState, Base> CACHE = new HashMap<>();

    /** Средний цвет текстуры жидкости (без подкраски), на тип жидкости. */
    private static final Map<Fluid, Integer> FLUID_BASE = new HashMap<>();

    /** Фиксированное зерно: модели с вариантами должны давать один и тот же цвет между вызовами. */
    private static final RandomSource RANDOM = RandomSource.create();
    private static final long SEED = 42L;

    private TopTextureSampler() {
    }

    /**
     * Цвет блока на карте (ARGB, до затенения по высоте).
     *
     * @param level мир — нужен только для биомной подкраски в точке
     */
    public static int sample(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        // Жидкости не рисуются моделью блока (у них отдельный рендер), поэтому
        // текстуру берём у самой жидкости и красим её биомным цветом. Иначе вода
        // выходит серой — это её текстура water_still без подкраски.
        FluidState fluid = state.getFluidState();
        if (!fluid.isEmpty()) {
            return sampleFluid(level, pos, fluid);
        }

        Base base = CACHE.computeIfAbsent(state, TopTextureSampler::computeBase);

        if (base.rgb() == FAILED) {
            // Модель без пригодных граней (жидкость, барьер, воздухоподобные) —
            // возвращаемся к палитре карт: она хотя бы знает про такие блоки.
            return 0xFF000000 | (state.getMapColor(level, pos).col & 0xFFFFFF);
        }

        int argb = base.rgb();
        if (base.tintIndex() >= 0) {
            int tint = Minecraft.getInstance().getBlockColors().getColor(state, level, pos, base.tintIndex());
            if (tint != -1) {
                argb = applyTint(argb, tint);
            }
        }
        return argb;
    }

    /**
     * Цвет жидкости: средний цвет её текстуры (кэшируется на тип жидкости),
     * помноженный на биомную подкраску. Для воды подкраска — синий цвет биома,
     * для лавы она белая, так что оранжевая текстура остаётся как есть.
     */
    private static int sampleFluid(BlockAndTintGetter level, BlockPos pos, FluidState fluid) {
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fluid);
        int base = FLUID_BASE.computeIfAbsent(fluid.getType(), f -> {
            ResourceLocation tex = ext.getStillTexture(fluid, level, pos);
            if (tex == null) {
                return FAILED;
            }
            TextureAtlasSprite sprite = Minecraft.getInstance()
                    .getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(tex);
            return averageSprite(sprite);
        });

        if (base == FAILED) {
            return 0xFF000000 | (fluid.createLegacyBlock().getMapColor(level, pos).col & 0xFFFFFF);
        }

        int tint = ext.getTintColor(fluid, level, pos);
        return applyTint(base, tint);
    }

    private static Base computeBase(BlockState state) {
        try {
            BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
            BakedQuad quad = pickTopQuad(model, state);
            if (quad != null) {
                int rgb = averageSprite(quad.getSprite());
                if (rgb != FAILED) {
                    return new Base(rgb, quad.isTinted() ? quad.getTintIndex() : -1);
                }
            }
            // Крестовидные модели (трава, цветы) не отдают верхних граней —
            // берём хотя бы «иконку частиц», это и есть основная текстура блока.
            int particle = averageSprite(model.getParticleIcon());
            if (particle != FAILED) {
                return new Base(particle, -1);
            }
        } catch (Exception ignored) {
            // сломанная модель стороннего мода не должна ронять всю карту
        }
        return new Base(FAILED, -1);
    }

    /** Грань, смотрящая вверх; если её нет — первая общая грань модели. */
    private static BakedQuad pickTopQuad(BakedModel model, BlockState state) {
        RANDOM.setSeed(SEED);
        List<BakedQuad> up = model.getQuads(state, Direction.UP, RANDOM);
        if (!up.isEmpty()) {
            return up.get(0);
        }
        RANDOM.setSeed(SEED);
        List<BakedQuad> any = model.getQuads(state, null, RANDOM);
        return any.isEmpty() ? null : any.get(0);
    }

    /**
     * Средний цвет одного кадра спрайта. Анимированные текстуры (вода, магма)
     * хранят кадры стопкой по вертикали — берём только первый кадр
     * ({@code width}×{@code height}), а не всю ленту.
     */
    private static int averageSprite(TextureAtlasSprite sprite) {
        SpriteContents contents = sprite.contents();
        NativeImage image = contents.getOriginalImage();
        int w = contents.width();
        int h = contents.height();

        long r = 0, g = 0, b = 0;
        int count = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int abgr = image.getPixelRGBA(x, y);   // NativeImage хранит 0xAABBGGRR
                if ((abgr >>> 24) < ALPHA_CUTOFF) {
                    continue;
                }
                r += abgr & 0xFF;
                g += (abgr >> 8) & 0xFF;
                b += (abgr >> 16) & 0xFF;
                count++;
            }
        }
        if (count == 0) {
            return FAILED;
        }
        return 0xFF000000 | ((int) (r / count) << 16) | ((int) (g / count) << 8) | (int) (b / count);
    }

    /** Домножает цвет текстуры на биомную подкраску (0xRRGGBB) — как это делает сам рендер блока. */
    private static int applyTint(int argb, int tint) {
        int r = ((argb >> 16) & 0xFF) * ((tint >> 16) & 0xFF) / 255;
        int g = ((argb >> 8) & 0xFF) * ((tint >> 8) & 0xFF) / 255;
        int b = (argb & 0xFF) * (tint & 0xFF) / 255;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
