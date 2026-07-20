package me.knovme.code5.client.map;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.math.Axis;
import me.knovme.code5.Code5;
import me.knovme.code5.client.ModKeyBindings;
import me.knovme.code5.client.screen.InventoryArt;
import me.knovme.code5.client.screen.NineSliceFrame;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * Карта мира на весь экран (клавиша M).
 *
 * Данные берутся из {@link WorldMapData}, а рисуется всё через одну динамическую
 * текстуру: рисовать карту поблочно — это сотни тысяч вызовов на кадр, поэтому
 * кусок мира один раз переносится в текстуру и дальше просто растягивается.
 * Текстура пересобирается только когда сдвинулся её угол, сменился масштаб
 * выборки или в кэше появились новые чанки.
 */
public class WorldMapScreen extends Screen {

    /** Сторона динамической текстуры в пикселях. */
    private static final int TEX = 1024;

    /** Отступ окна карты от края экрана. */
    private static final int MARGIN = 22;

    private static final double MIN_ZOOM = 0.25;
    private static final double MAX_ZOOM = 16.0;
    private static final double ZOOM_STEP = 1.25;

    /** Угол текстуры выравниваем по этой сетке — реже пересобираем при прокрутке. */
    private static final int ORIGIN_GRID = 64;

    /** Чаще этого пересобирать текстуру из-за новых чанков нет смысла. */
    private static final long REBUILD_COOLDOWN_MS = 250L;

    private static final ResourceLocation TEXTURE_ID =
            ResourceLocation.fromNamespaceAndPath(Code5.MOD_ID, "world_map_dynamic");

    private static final int UNEXPLORED = 0xFF0B0910;
    private static final int PANEL = 0xC0140C06;
    private static final int TEXT = 0xFFEAD9BC;
    private static final int TEXT_DIM = 0xFF9A8A6E;
    private static final int BORDER = 0xFFD08C30;

    /** Половина размера ромба метки и радиус попадания курсором по ней. */
    private static final int MARKER_HALF = 4;
    private static final int MARKER_HIT = 6;

    /** Панель создания метки. */
    private static final int CREATE_W = 188;
    private static final int CREATE_H = 96;
    private static final int SWATCH = 18;
    private static final int SWATCH_GAP = 4;

    private DynamicTexture texture;

    /** Идёт создание метки: перехватываем ввод, показываем панель. */
    private boolean creating;
    private int pendingX;
    private int pendingZ;
    private int pendingColor;
    private EditBox nameField;

    /** Мировые координаты пикселя (0,0) текстуры и шаг выборки (блоков на тексель). */
    private int originX = Integer.MIN_VALUE;
    private int originZ;
    private int step = 1;
    private int builtVersion = -1;
    private long lastRebuild;

    /** Центр обзора в мировых координатах и масштаб (экранных пикселей на блок). */
    private double centerX;
    private double centerZ;
    private double zoom = 2.0;

    /** Пока true — карта едет за игроком; первое же перетаскивание это выключает. */
    private boolean following = true;

    public WorldMapScreen() {
        super(Component.translatable("screen.code5.world_map"));
    }

    @Override
    protected void init() {
        if (texture == null) {
            texture = new DynamicTexture(TEX, TEX, false);
            this.minecraft.getTextureManager().register(TEXTURE_ID, texture);
        }
        if (following) {
            centerOnPlayer();
        }

        // Поле имени метки. Ввод в него прокидываем вручную (см. keyPressed/
        // charTyped/mouseClicked), поэтому не регистрируем его как виджет экрана:
        // иначе super.render рисовал бы его ПОД картой.
        int panelX = (this.width - CREATE_W) / 2;
        int panelY = this.height / 3;
        nameField = new EditBox(this.font, panelX + 12, panelY + 34, CREATE_W - 24, 16, Component.empty());
        nameField.setMaxLength(32);
        nameField.setHint(Component.translatable("screen.code5.waypoint.name_hint"));
    }

    @Override
    public void removed() {
        if (texture != null) {
            this.minecraft.getTextureManager().release(TEXTURE_ID);
            texture.close();
            texture = null;
        }
        originX = Integer.MIN_VALUE;
        builtVersion = -1;
    }

    /** Мир должен продолжать тикать: иначе чанки не подгружаются и карта не растёт. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (following) {
            centerOnPlayer();
        }
        super.render(graphics, mouseX, mouseY, partialTick);

        int left = MARGIN;
        int top = MARGIN;
        int right = this.width - MARGIN;
        int bottom = this.height - MARGIN;
        if (right - left < 32 || bottom - top < 32) {
            return;
        }

        ensureTexture(right - left, bottom - top);

        graphics.fill(left, top, right, bottom, UNEXPLORED);

        graphics.enableScissor(left, top, right, bottom);
        drawMap(graphics);
        drawWaypoints(graphics);
        drawPlayerMarker(graphics);
        graphics.disableScissor();

        NineSliceFrame.render(graphics, InventoryArt.FRAME,
                InventoryArt.FRAME_W, InventoryArt.FRAME_H, InventoryArt.FRAME_CORNER,
                left - 10, top - 10, (right - left) + 20, (bottom - top) + 20, 18);

        drawOverlay(graphics, left, top, right, bottom, mouseX, mouseY);
        drawWaypointTooltip(graphics, mouseX, mouseY);
        drawCreatePanel(graphics, mouseX, mouseY, partialTick);
    }

    // --- текстура ---------------------------------------------------------

    /**
     * Держит текстуру в согласии с обзором.
     *
     * Шаг выборки подбирается так, чтобы растянутой текстуры хватило на всё окно:
     * при сильном отдалении один тексель начинает отвечать за несколько блоков —
     * иначе на краях карты были бы пустые поля.
     */
    private void ensureTexture(int viewW, int viewH) {
        int neededStep = Math.max(1, Mth.ceil(Math.max(viewW, viewH) / (TEX * zoom)));
        int span = TEX * neededStep;

        int desiredX = floorTo(Mth.floor(centerX) - span / 2, ORIGIN_GRID * neededStep);
        int desiredZ = floorTo(Mth.floor(centerZ) - span / 2, ORIGIN_GRID * neededStep);

        boolean moved = desiredX != originX || desiredZ != originZ || neededStep != step;
        boolean grew = WorldMapData.version() != builtVersion;
        long now = Util.getMillis();

        // сдвиг обзора обязан примениться сразу, а новые чанки могут и подождать
        if (!moved && (!grew || now - lastRebuild < REBUILD_COOLDOWN_MS)) {
            return;
        }

        originX = desiredX;
        originZ = desiredZ;
        step = neededStep;
        builtVersion = WorldMapData.version();
        lastRebuild = now;
        rebuildTexture();
    }

    private void rebuildTexture() {
        NativeImage image = texture.getPixels();
        if (image == null) {
            return;
        }

        // Соседние тексели почти всегда лежат в одном чанке, поэтому держим
        // последний найденный: иначе это миллион обращений к карте за пересборку.
        int cachedChunkX = Integer.MIN_VALUE;
        int cachedChunkZ = Integer.MIN_VALUE;
        int[] tile = null;

        for (int py = 0; py < TEX; py++) {
            int wz = originZ + py * step;
            int chunkZ = wz >> 4;
            cachedChunkX = Integer.MIN_VALUE;

            for (int px = 0; px < TEX; px++) {
                int wx = originX + px * step;
                int chunkX = wx >> 4;

                if (chunkX != cachedChunkX || chunkZ != cachedChunkZ) {
                    tile = WorldMapData.tileAt(chunkX, chunkZ);
                    cachedChunkX = chunkX;
                    cachedChunkZ = chunkZ;
                }
                image.setPixelRGBA(px, py, tile == null ? 0 : tile[(wz & 15) * WorldMapData.CHUNK + (wx & 15)]);
            }
        }
        texture.upload();
    }

    private void drawMap(GuiGraphics graphics) {
        int drawSize = Mth.ceil(TEX * step * zoom);
        int drawX = Mth.floor(toScreenX(originX));
        int drawY = Mth.floor(toScreenY(originZ));
        graphics.blit(TEXTURE_ID, drawX, drawY, drawSize, drawSize, 0.0F, 0.0F, TEX, TEX, TEX, TEX);
    }

    // --- метки ------------------------------------------------------------

    private void drawPlayerMarker(GuiGraphics graphics) {
        LocalPlayer player = this.minecraft.player;
        if (player == null) {
            return;
        }

        graphics.pose().pushPose();
        graphics.pose().translate((float) toScreenX(player.getX()), (float) toScreenY(player.getZ()), 0.0F);
        // рыскание 0 — это взгляд на юг, а остриё нарисовано на север
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(player.getYRot() + 180.0F));

        arrow(graphics, 5, 0xFF1A1008);
        arrow(graphics, 3, 0xFFF2D9A6);

        graphics.pose().popPose();
    }

    /** Треугольник остриём вверх, собранный из горизонтальных строк. */
    private static void arrow(GuiGraphics graphics, int half, int color) {
        int height = half * 2;
        for (int i = 0; i < height; i++) {
            int w = Math.max(1, half * i / height);
            graphics.fill(-w, -half + i, w + 1, -half + i + 1, color);
        }
    }

    // --- вейпоинты --------------------------------------------------------

    private String currentDimensionId() {
        LocalPlayer player = this.minecraft.player;
        return player == null ? "" : player.level().dimension().location().toString();
    }

    /** Ромбы меток текущего измерения. Рисуются внутри scissor карты. */
    private void drawWaypoints(GuiGraphics graphics) {
        for (Waypoint wp : WaypointStore.forDimension(currentDimensionId())) {
            int sx = Mth.floor(toScreenX(wp.x() + 0.5));
            int sy = Mth.floor(toScreenY(wp.z() + 0.5));
            diamond(graphics, sx, sy, MARKER_HALF + 1, 0xFF1A1008);   // тёмный контур
            diamond(graphics, sx, sy, MARKER_HALF, wp.color());
        }
    }

    /** Метка под курсором или null. */
    private Waypoint hoveredWaypoint(int mouseX, int mouseY) {
        for (Waypoint wp : WaypointStore.forDimension(currentDimensionId())) {
            int sx = Mth.floor(toScreenX(wp.x() + 0.5));
            int sy = Mth.floor(toScreenY(wp.z() + 0.5));
            if (Math.abs(mouseX - sx) <= MARKER_HIT && Math.abs(mouseY - sy) <= MARKER_HIT) {
                return wp;
            }
        }
        return null;
    }

    private void drawWaypointTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (creating) {
            return;
        }
        Waypoint wp = hoveredWaypoint(mouseX, mouseY);
        if (wp == null) {
            return;
        }
        String coords = String.format("%d, %d, %d", wp.x(), wp.y(), wp.z());
        int w = Math.max(this.font.width(wp.name()), this.font.width(coords)) + 10;
        int h = 26;
        int x = Mth.clamp(mouseX + 10, 0, this.width - w);
        int y = Mth.clamp(mouseY - h - 4, 0, this.height - h);

        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 200.0F);
        graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, BORDER);
        graphics.fill(x, y, x + w, y + h, 0xF0140C06);
        graphics.drawString(this.font, wp.name(), x + 5, y + 4, wp.color(), false);
        graphics.drawString(this.font, coords, x + 5, y + 15, TEXT_DIM, false);
        graphics.pose().popPose();
    }

    /** Ромб: строки сходятся к центру сверху и снизу. */
    private static void diamond(GuiGraphics graphics, int cx, int cy, int half, int color) {
        for (int dy = -half; dy <= half; dy++) {
            int w = half - Math.abs(dy);
            graphics.fill(cx - w, cy + dy, cx + w + 1, cy + dy + 1, color);
        }
    }

    private void beginCreate(double mouseX, double mouseY) {
        creating = true;
        pendingX = Mth.floor(toWorldX(mouseX));
        pendingZ = Mth.floor(toWorldZ(mouseY));
        pendingColor = Waypoint.PALETTE[0];
        nameField.setValue("");
        nameField.setFocused(true);
    }

    private void commitWaypoint() {
        LocalPlayer player = this.minecraft.player;
        String name = nameField.getValue().trim();
        if (name.isEmpty()) {
            name = "Метка";
        }
        int y = player != null ? player.getBlockY() : 64;
        WaypointStore.add(new Waypoint(name, pendingX, y, pendingZ, pendingColor, currentDimensionId()));
        cancelCreate();
    }

    private void cancelCreate() {
        creating = false;
        nameField.setFocused(false);
    }

    private void drawCreatePanel(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!creating) {
            return;
        }
        int x = (this.width - CREATE_W) / 2;
        int y = this.height / 3;

        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 300.0F);

        graphics.fill(x - 1, y - 1, x + CREATE_W + 1, y + CREATE_H + 1, BORDER);
        graphics.fill(x, y, x + CREATE_W, y + CREATE_H, 0xF01C1109);

        graphics.drawString(this.font, "Новая метка", x + 12, y + 8, TEXT, false);
        graphics.drawString(this.font, String.format("%d, %d", pendingX, pendingZ),
                x + CREATE_W - this.font.width(String.format("%d, %d", pendingX, pendingZ)) - 12, y + 8, TEXT_DIM, false);

        nameField.render(graphics, mouseX, mouseY, partialTick);

        // ряд цветов; выбранный обведён светлым
        int rowY = y + 58;
        for (int i = 0; i < Waypoint.PALETTE.length; i++) {
            int sx = swatchX(x, i);
            int color = Waypoint.PALETTE[i];
            boolean selected = color == pendingColor;
            graphics.fill(sx - 1, rowY - 1, sx + SWATCH + 1, rowY + SWATCH + 1, selected ? TEXT : 0xFF1A1008);
            graphics.fill(sx, rowY, sx + SWATCH, rowY + SWATCH, color);
        }

        String hint = "Enter — создать • Esc — отмена";
        graphics.drawString(this.font, hint, x + (CREATE_W - this.font.width(hint)) / 2, y + CREATE_H - 14, TEXT_DIM, false);

        graphics.pose().popPose();
    }

    private static int swatchX(int panelX, int index) {
        int total = Waypoint.PALETTE.length * SWATCH + (Waypoint.PALETTE.length - 1) * SWATCH_GAP;
        int start = panelX + (CREATE_W - total) / 2;
        return start + index * (SWATCH + SWATCH_GAP);
    }

    // --- надписи ----------------------------------------------------------

    private void drawOverlay(GuiGraphics graphics, int left, int top, int right, int bottom, int mouseX, int mouseY) {
        LocalPlayer player = this.minecraft.player;
        if (player == null) {
            return;
        }

        String coords = String.format("X %d   Z %d", Mth.floor(player.getX()), Mth.floor(player.getZ()));
        String scale = String.format("×%.2f", zoom);
        String explored = WorldMapData.exploredChunks() + " чанков";

        graphics.fill(left, top, right, top + 14, PANEL);
        graphics.drawString(this.font, coords, left + 6, top + 3, TEXT, false);
        graphics.drawString(this.font, scale, right - this.font.width(scale) - 6, top + 3, TEXT_DIM, false);
        graphics.drawString(this.font, explored,
                right - this.font.width(scale) - this.font.width(explored) - 18, top + 3, TEXT_DIM, false);

        // координаты под курсором — только пока он над картой
        if (mouseX >= left && mouseX < right && mouseY >= top + 14 && mouseY < bottom - 14) {
            String under = String.format("%d, %d", Mth.floor(toWorldX(mouseX)), Mth.floor(toWorldZ(mouseY)));
            graphics.drawString(this.font, under, mouseX + 8, mouseY - 10, TEXT_DIM, false);
        }

        String hint = following
                ? "ЛКМ — двигать • ПКМ — метка • колесо — масштаб • M — закрыть"
                : "Пробел — к игроку • ПКМ — метка • колесо — масштаб • M — закрыть";
        graphics.fill(left, bottom - 14, right, bottom, PANEL);
        graphics.drawString(this.font, hint, (left + right - this.font.width(hint)) / 2, bottom - 11, TEXT_DIM, false);
    }

    // --- ввод -------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (creating) {
            int x = (this.width - CREATE_W) / 2;
            int rowY = this.height / 3 + 58;
            // выбор цвета
            if (button == 0 && mouseY >= rowY && mouseY < rowY + SWATCH) {
                for (int i = 0; i < Waypoint.PALETTE.length; i++) {
                    int sx = swatchX(x, i);
                    if (mouseX >= sx && mouseX < sx + SWATCH) {
                        pendingColor = Waypoint.PALETTE[i];
                        return true;
                    }
                }
            }
            if (nameField.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
            // остальные клики при создании гасим, чтобы не двигать карту под панелью
            return true;
        }

        // ПКМ по метке — удалить; по пустому месту карты — создать новую
        if (button == 1) {
            Waypoint hit = hoveredWaypoint((int) mouseX, (int) mouseY);
            if (hit != null) {
                WaypointStore.remove(hit);
            } else if (isOverMap(mouseX, mouseY)) {
                beginCreate(mouseX, mouseY);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean isOverMap(double x, double y) {
        return x >= MARGIN && x < this.width - MARGIN
                && y >= MARGIN + 14 && y < this.height - MARGIN - 14;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (creating) {
            return false;
        }
        if (button == 0) {
            following = false;
            centerX -= dragX / zoom;
            centerZ -= dragY / zoom;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0.0) {
            return false;
        }

        // точка мира под курсором должна остаться под ним же после приближения
        double anchorX = toWorldX(mouseX);
        double anchorZ = toWorldZ(mouseY);

        zoom = Mth.clamp(zoom * Math.pow(ZOOM_STEP, scrollY), MIN_ZOOM, MAX_ZOOM);

        if (!following) {
            centerX = anchorX - (mouseX - viewCenterX()) / zoom;
            centerZ = anchorZ - (mouseY - viewCenterY()) / zoom;
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (creating) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                commitWaypoint();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                cancelCreate();
                return true;
            }
            return nameField.keyPressed(keyCode, scanCode, modifiers);
        }
        if (ModKeyBindings.WORLD_MAP.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_SPACE) {
            following = true;
            centerOnPlayer();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (creating) {
            return nameField.charTyped(codePoint, modifiers);
        }
        return super.charTyped(codePoint, modifiers);
    }

    // --- пересчёт координат ------------------------------------------------

    private void centerOnPlayer() {
        LocalPlayer player = this.minecraft.player;
        if (player != null) {
            centerX = player.getX();
            centerZ = player.getZ();
        }
    }

    private double viewCenterX() {
        return this.width / 2.0;
    }

    private double viewCenterY() {
        return this.height / 2.0;
    }

    private double toScreenX(double worldX) {
        return viewCenterX() + (worldX - centerX) * zoom;
    }

    private double toScreenY(double worldZ) {
        return viewCenterY() + (worldZ - centerZ) * zoom;
    }

    private double toWorldX(double screenX) {
        return centerX + (screenX - viewCenterX()) / zoom;
    }

    private double toWorldZ(double screenY) {
        return centerZ + (screenY - viewCenterY()) / zoom;
    }

    /** Округление вниз до сетки, корректное и для отрицательных координат. */
    private static int floorTo(int value, int grid) {
        return Math.floorDiv(value, grid) * grid;
    }
}
