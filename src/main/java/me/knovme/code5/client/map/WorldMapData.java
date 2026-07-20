package me.knovme.code5.client.map;

import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/**
 * Клиентский кэш карты мира: для каждого разведанного чанка хранит 16×16 цветов
 * поверхности.
 *
 * Клиент видит только чанки в радиусе прогрузки, поэтому карта не может быть
 * «готовой» — она накапливается по мере того, как игрок ходит по миру. Кэш живёт
 * до смены измерения: отойдя от места, ты по-прежнему видишь его на карте, хотя
 * чанки давно выгружены.
 *
 * Цвета берём из ванильной палитры карт ({@link MapColor}) вместе с её же
 * правилом затенения по перепаду высот — за счёт этого рельеф читается так же,
 * как на обычной карте, а не выглядит плоской заливкой.
 */
public final class WorldMapData {

    public static final int CHUNK = 16;

    /** Сколько чанков разбираем за тик — нагрузка размазывается по времени. */
    private static final int SCAN_PER_TICK = 6;

    /** В каком радиусе (в чанках) ищем ещё не разведанное. */
    private static final int SCAN_RADIUS = 12;

    /** Рядом с игроком перечитываем чанки, чтобы постройки попадали на карту. */
    private static final int REFRESH_RADIUS = 4;
    private static final long REFRESH_TICKS = 200;

    /** Насколько глубоко ныряем в поисках непрозрачного блока. */
    private static final int MAX_DESCENT = 96;

    private static final Long2ObjectMap<Tile> TILES = new Long2ObjectOpenHashMap<>();

    private static ResourceKey<Level> dimension;
    private static int version;

    private WorldMapData() {
    }

    private record Tile(int[] colors, long stamp) {
    }

    /** Колонка мира: цвет поверхности (ARGB, до затенения), высота поверхности и толщина воды над ней. */
    private record Column(int rgb, int surfaceY, int waterDepth) {
    }

    /**
     * Номер редакции кэша. Экран карты держит его у себя и перерисовывает
     * текстуру только когда номер изменился, а не каждый кадр.
     */
    public static int version() {
        return version;
    }

    /** Цвета чанка или {@code null}, если он ещё не разведан. */
    public static int[] tileAt(int chunkX, int chunkZ) {
        Tile tile = TILES.get(ChunkPos.asLong(chunkX, chunkZ));
        return tile == null ? null : tile.colors();
    }

    public static int exploredChunks() {
        return TILES.size();
    }

    /** Разбирает несколько чанков вокруг игрока. Зовётся каждый клиентский тик. */
    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) {
            return;
        }

        // Нижний мир и Энд рисуются по своим правилам, а координаты чанков в них
        // те же самые — общий кэш смешал бы измерения в кашу.
        if (!level.dimension().equals(dimension)) {
            TILES.clear();
            dimension = level.dimension();
            version++;
            // Порядок важен: сначала очистили кэш, потом просим диск подгрузить
            // сохранённое — иначе загруженные тайлы стёрлись бы этой же очисткой.
            MapStorage.setLevel(level);
            WaypointStore.setLevel(level);
            MapStorage.loadAllInto();
        }

        long now = level.getGameTime();
        ChunkPos center = player.chunkPosition();
        int scanned = 0;

        for (int ring = 0; ring <= SCAN_RADIUS && scanned < SCAN_PER_TICK; ring++) {
            for (int dz = -ring; dz <= ring && scanned < SCAN_PER_TICK; dz++) {
                for (int dx = -ring; dx <= ring && scanned < SCAN_PER_TICK; dx++) {
                    // идём кольцами от игрока: ближнее разведывается первым
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    if (scanChunk(level, player, center.x + dx, center.z + dz, ring, now)) {
                        scanned++;
                    }
                }
            }
        }
    }

    /** @return true, если чанк действительно был разобран. */
    private static boolean scanChunk(ClientLevel level, LocalPlayer player, int cx, int cz, int ring, long now) {
        long key = ChunkPos.asLong(cx, cz);
        Tile cached = TILES.get(key);

        boolean stale = cached != null && ring <= REFRESH_RADIUS && now - cached.stamp() > REFRESH_TICKS;
        if (cached != null && !stale) {
            return false;
        }

        // requireChunk = false: за краем прогрузки вернётся null, а не пустышка
        ChunkAccess chunk = level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
        if (chunk == null) {
            return false;
        }

        int[] colors = readChunk(level, chunk, player.getBlockY());
        TILES.put(key, new Tile(colors, now));
        version++;
        MapStorage.saveTile(cx, cz, colors);
        return true;
    }

    /**
     * Вставляет тайл, поднятый с диска. Не перетирает уже разведанное в этой
     * сессии: диск лишь дозаполняет пустые места. Метка времени 0 помечает тайл
     * как «старый», поэтому вблизи игрока он будет пересканирован и обновлён.
     */
    public static void putFromDisk(long key, int[] colors) {
        if (!TILES.containsKey(key)) {
            TILES.put(key, new Tile(colors, 0L));
            version++;
        }
    }

    /**
     * Переводит чанк в 16×16 цветов.
     *
     * Колонки берём на строку шире, чем нужно (от lz = -1): затенение рельефа
     * считается по перепаду высот с соседом севернее, и для верхнего ряда этот
     * сосед лежит уже в другом чанке.
     */
    private static int[] readChunk(ClientLevel level, ChunkAccess chunk, int playerY) {
        int[] out = new int[CHUNK * CHUNK];
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        boolean ceiling = level.dimensionType().hasCeiling();

        int baseX = chunk.getPos().getMinBlockX();
        int baseZ = chunk.getPos().getMinBlockZ();

        Column[] columns = new Column[CHUNK * (CHUNK + 1)];
        for (int row = 0; row < CHUNK + 1; row++) {
            int wz = baseZ + row - 1;
            for (int lx = 0; lx < CHUNK; lx++) {
                columns[row * CHUNK + lx] = readColumn(level, cursor, baseX + lx, wz, ceiling, playerY);
            }
        }

        for (int lz = 0; lz < CHUNK; lz++) {
            for (int lx = 0; lx < CHUNK; lx++) {
                Column here = columns[(lz + 1) * CHUNK + lx];
                if (here == null) {
                    out[lz * CHUNK + lx] = 0;
                    continue;
                }
                Column north = columns[lz * CHUNK + lx];
                int northY = north == null ? here.surfaceY() : north.surfaceY();

                out[lz * CHUNK + lx] = shadeToAbgr(here.rgb(),
                        brightness(here, northY, baseX + lx, baseZ + lz));
            }
        }
        return out;
    }

    /**
     * Спускается по колонке до первого блока, которым можно закрасить пиксель.
     *
     * Вода прозрачна: сквозь неё видно дно, поэтому её толщину копим отдельно и
     * потом притемняем ею цвет — так на карте читается глубина.
     */
    private static Column readColumn(ClientLevel level, BlockPos.MutableBlockPos cursor,
                                     int wx, int wz, boolean ceiling, int playerY) {
        // В Нижнем мире карта высот упирается в бедрок потолка и вся карта
        // выходит серой — там начинаем спуск от самого игрока.
        int top = ceiling ? playerY : level.getHeight(Heightmap.Types.MOTION_BLOCKING, wx, wz);
        int bottom = Math.max(level.getMinBuildHeight(), top - MAX_DESCENT);

        int waterDepth = 0;
        int waterRgb = 0;
        boolean hasWater = false;

        for (int y = top; y >= bottom; y--) {
            cursor.set(wx, y, wz);
            BlockState state = level.getBlockState(cursor);
            if (state.isAir()) {
                continue;
            }

            if (!state.getFluidState().isEmpty()) {
                waterDepth++;
                if (!hasWater) {
                    waterRgb = TopTextureSampler.sample(level, cursor, state);
                    hasWater = true;
                }
                continue;
            }

            // MapColor.NONE — хороший признак «блок ничего не рисует» (воздух,
            // барьеры): такие пропускаем и копаем дальше до видимой поверхности.
            if (state.getMapColor(level, cursor) == MapColor.NONE) {
                continue;
            }
            return hasWater
                    ? new Column(waterRgb, y, waterDepth)
                    : new Column(TopTextureSampler.sample(level, cursor, state), y, 0);
        }

        // дна не нашли — рисуем хотя бы саму воду
        return hasWater ? new Column(waterRgb, top, waterDepth) : null;
    }

    /**
     * Ванильное правило затенения: свет падает с севера, поэтому склон, идущий
     * вверх к югу, светлее, а обрыв — темнее. Шахматная добавка размывает
     * ступеньки на пологих участках.
     */
    private static MapColor.Brightness brightness(Column here, int northY, int wx, int wz) {
        int checker = (wx + wz) & 1;

        if (here.waterDepth() > 0) {
            double depth = here.waterDepth() * 0.1 + checker * 0.2;
            if (depth < 0.5) {
                return MapColor.Brightness.HIGH;
            }
            return depth > 0.9 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
        }

        double slope = (here.surfaceY() - northY) * 4.0 / 5.0 + (checker - 0.5) * 0.4;
        if (slope > 0.6) {
            return MapColor.Brightness.HIGH;
        }
        return slope < -0.6 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
    }

    /**
     * Затеняет цвет текстуры по той же шкале, что ванильная карта (модификатор
     * 135/180/220/255 из {@link MapColor.Brightness}), и переставляет каналы в
     * порядок ABGR, который ждёт {@link NativeImage#setPixelRGBA}.
     */
    private static int shadeToAbgr(int argb, MapColor.Brightness brightness) {
        int m = brightness.modifier;
        int r = ((argb >> 16) & 0xFF) * m / 255;
        int g = ((argb >> 8) & 0xFF) * m / 255;
        int b = (argb & 0xFF) * m / 255;
        return 0xFF000000 | (b << 16) | (g << 8) | r;
    }
}
