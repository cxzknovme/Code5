package me.knovme.code5.client.map;

/**
 * Пользовательская метка на карте: имя, точка в мире, цвет и измерение, к
 * которому она привязана. Хранится на клиенте, у сервера о ней знать не нужно.
 */
public record Waypoint(String name, int x, int y, int z, int color, String dimension) {

    /** Палитра под наш интерфейс: золото, багрянец, зелень, лазурь, пурпур, кость. */
    public static final int[] PALETTE = {
            0xFFF2C14E, // золото
            0xFFC0392B, // багровый
            0xFF4E9A51, // зелёный
            0xFF3B82C4, // синий
            0xFF8E5BC4, // фиолетовый
            0xFFEAD9BC, // светлый
    };
}
