package me.knovme.code5.client.map;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Сохранение разведанной карты на диск, чтобы она не пропадала при выходе из мира.
 *
 * Раскладка папок и приём «чанк = отдельный PNG» переняты у мода Simple Minimap
 * (MIT, см. THIRD_PARTY_LICENSES.txt): один мир — одна папка, внутри — по файлу
 * {@code <chunkLong>.png} на чанк. Плюс этого приёма в том, что данные карты
 * сами по себе картинка: 16×16 пикселей чанка ложатся в 16×16 PNG без
 * промежуточного формата.
 *
 * {@link NativeImage} не трогает OpenGL — это просто буфер в native-памяти,
 * поэтому чтение и запись вынесены в фоновый пул и не дёргают игровой поток.
 * Применение загруженного обратно в кэш возвращается на клиентский поток через
 * {@link Minecraft#execute}, потому что {@link WorldMapData} на нём и живёт.
 */
public final class MapStorage {

    private static final Logger LOGGER = LoggerFactory.getLogger("code5/map");
    private static final int CHUNK = WorldMapData.CHUNK;

    /** Папка мира без учёта измерения — рядом с ней лежат и вейпоинты. */
    private static Path worldDir;
    /** Папка конкретного измерения — сюда пишутся чанки. */
    private static Path dimensionDir;

    private MapStorage() {
    }

    /** Выбирает папку под текущий мир и измерение. Зовётся при входе в мир/смене измерения. */
    public static void setLevel(Level level) {
        Minecraft mc = Minecraft.getInstance();
        Path base = mc.gameDirectory.toPath().resolve("code5").resolve("map");

        String side;
        String folder;
        MinecraftServer integrated = mc.getSingleplayerServer();
        if (mc.hasSingleplayerServer() && integrated != null) {
            side = "singleplayer";
            // storageSource защищён; папку мира достаём через публичный getWorldPath:
            // путь к level.dat, родитель — сама папка сохранения.
            folder = integrated.getWorldPath(LevelResource.LEVEL_DATA_FILE).getParent().getFileName().toString();
        } else {
            ServerData server = mc.getCurrentServer();
            side = "multiplayer";
            folder = server != null ? server.ip : "unknown";
        }

        worldDir = base.resolve(side).resolve(sanitize(folder));
        dimensionDir = worldDir.resolve(sanitize(level.dimension().location().toString()));
    }

    /** Папка текущего мира (все измерения) — для файла вейпоинтов. */
    public static Path worldDir() {
        return worldDir;
    }

    /** Пишет один чанк карты на диск. {@code colors} — 16×16 в формате ABGR, как в тайле. */
    public static void saveTile(int chunkX, int chunkZ, int[] colors) {
        Path dir = dimensionDir;
        if (dir == null) {
            return;
        }
        int[] copy = colors.clone();   // фон пишет отложенно, исходный тайл может смениться
        Path path = dir.resolve(ChunkPos.asLong(chunkX, chunkZ) + ".png");
        Util.backgroundExecutor().execute(() -> {
            NativeImage image = new NativeImage(CHUNK, CHUNK, false);
            try {
                for (int z = 0; z < CHUNK; z++) {
                    for (int x = 0; x < CHUNK; x++) {
                        image.setPixelRGBA(x, z, copy[z * CHUNK + x]);
                    }
                }
                Files.createDirectories(dir);
                image.writeToFile(path);
            } catch (IOException e) {
                LOGGER.warn("Не удалось сохранить чанк карты {} {}", chunkX, chunkZ, e);
            } finally {
                image.close();
            }
        });
    }

    /**
     * Читает всю сохранённую карту текущего измерения и вливает её в кэш.
     *
     * Читаем в фоне, а раскладываем по тайлам уже на клиентском потоке — так
     * {@link WorldMapData} остаётся однопоточным, и загрузка с диска не гонится
     * со сканированием живых чанков.
     */
    public static void loadAllInto() {
        Path dir = dimensionDir;
        if (dir == null) {
            return;
        }
        Util.backgroundExecutor().execute(() -> {
            if (!Files.exists(dir)) {
                return;
            }
            try (Stream<Path> stream = Files.walk(dir)) {
                stream.filter(p -> p.getFileName().toString().endsWith(".png")).forEach(MapStorage::loadOne);
            } catch (IOException e) {
                LOGGER.warn("Не удалось прочитать карту из {}", dir, e);
            }
        });
    }

    private static void loadOne(Path path) {
        long key;
        try {
            key = Long.parseLong(path.getFileName().toString().replace(".png", ""));
        } catch (NumberFormatException e) {
            return;
        }
        int[] colors = new int[CHUNK * CHUNK];
        try (InputStream in = Files.newInputStream(path); NativeImage image = NativeImage.read(in)) {
            if (image.getWidth() != CHUNK || image.getHeight() != CHUNK) {
                return;
            }
            for (int z = 0; z < CHUNK; z++) {
                for (int x = 0; x < CHUNK; x++) {
                    colors[z * CHUNK + x] = image.getPixelRGBA(x, z);
                }
            }
        } catch (IOException e) {
            LOGGER.warn("Не удалось прочитать чанк карты {}", path, e);
            return;
        }
        Minecraft.getInstance().execute(() -> WorldMapData.putFromDisk(key, colors));
    }

    /** Оставляет в имени папки только безопасные символы (в IP есть двоеточие). */
    private static String sanitize(String raw) {
        return raw.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
