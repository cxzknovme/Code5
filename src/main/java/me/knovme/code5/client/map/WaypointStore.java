package me.knovme.code5.client.map;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Список вейпоинтов текущего мира. Живёт только на клиенте и сохраняется рядом с
 * картой — одним файлом {@code waypoints.json} на мир (все измерения вместе, у
 * каждой метки записано своё измерение).
 *
 * Файл маленький, поэтому пишем его целиком при каждом изменении: проще и
 * надёжнее, чем вести дозапись.
 */
public final class WaypointStore {

    private static final Logger LOGGER = LoggerFactory.getLogger("code5/waypoints");
    private static final Gson GSON = new Gson();
    private static final String FILE = "waypoints.json";

    private static final List<Waypoint> WAYPOINTS = new ArrayList<>();
    private static Path file;

    private WaypointStore() {
    }

    /** Перечитывает вейпоинты выбранного мира. Вызывать после {@link MapStorage#setLevel}. */
    public static void setLevel(Level level) {
        WAYPOINTS.clear();
        Path dir = MapStorage.worldDir();
        file = dir == null ? null : dir.resolve(FILE);
        load();
    }

    /** Все вейпоинты указанного измерения. */
    public static List<Waypoint> forDimension(String dimension) {
        List<Waypoint> out = new ArrayList<>();
        for (Waypoint wp : WAYPOINTS) {
            if (wp.dimension().equals(dimension)) {
                out.add(wp);
            }
        }
        return out;
    }

    public static void add(Waypoint waypoint) {
        WAYPOINTS.add(waypoint);
        save();
    }

    public static void remove(Waypoint waypoint) {
        if (WAYPOINTS.remove(waypoint)) {
            save();
        }
    }

    private static void load() {
        if (file == null || !Files.exists(file)) {
            return;
        }
        try {
            JsonElement root = JsonParser.parseString(Files.readString(file));
            if (!root.isJsonArray()) {
                return;
            }
            for (JsonElement element : root.getAsJsonArray()) {
                JsonObject o = element.getAsJsonObject();
                WAYPOINTS.add(new Waypoint(
                        o.get("name").getAsString(),
                        o.get("x").getAsInt(),
                        o.get("y").getAsInt(),
                        o.get("z").getAsInt(),
                        o.get("color").getAsInt(),
                        o.get("dimension").getAsString()));
            }
        } catch (Exception e) {
            LOGGER.warn("Не удалось прочитать вейпоинты из {}", file, e);
        }
    }

    private static void save() {
        if (file == null) {
            return;
        }
        JsonArray array = new JsonArray();
        for (Waypoint wp : WAYPOINTS) {
            JsonObject o = new JsonObject();
            o.addProperty("name", wp.name());
            o.addProperty("x", wp.x());
            o.addProperty("y", wp.y());
            o.addProperty("z", wp.z());
            o.addProperty("color", wp.color());
            o.addProperty("dimension", wp.dimension());
            array.add(o);
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(array));
        } catch (IOException e) {
            LOGGER.warn("Не удалось сохранить вейпоинты в {}", file, e);
        }
    }
}
