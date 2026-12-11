package com.fantasyclouds.lose_blood.client;

import com.fantasyclouds.lose_blood.runtime.BloodAttributes;
import com.fantasyclouds.lose_blood.runtime.BloodHudSync;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

import java.util.Locale;

/** A GUI-only liquid meter, backed by server blood state and the synced capacity attribute. */
public final class BloodHud {
    private static final int W = 52, H = 64;
    private static final int[][] OUTLINE = {
            {23,1},{29,1},{33,4},{34,10},{32,15},{30,17},{30,19},{35,20},
            {43,23},{50,23},{52,26},{51,30},{44,31},{35,28},{34,36},{36,45},
            {36,59},{39,61},{38,64},{29,64},{27,61},{26,47},{25,47},{24,61},
            {22,64},{13,64},{12,61},{15,59},{15,45},{17,36},{16,28},{7,31},
            {1,30},{0,26},{2,23},{9,23},{17,20},{22,19},{22,17},{20,15},{18,10},{19,4}
    };
    private static final boolean[][] MASK = new boolean[H][W];
    private static final boolean[][] INSIDE = new boolean[H][W];
    private static final double[] VOLUME = new double[H + 1];
    private static int area;
    private static double target = Double.NaN, shown;
    private static long lastFrame;
    private static final double[] SURFACE = new double[W];
    private static double lastCapacity = Double.NaN, lastNumberFraction = Double.NaN;
    private static String cachedNumber = "";

    static {
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) MASK[y][x] = contains(x + .5, y + .5);
        for (int y = H - 1; y >= 0; y--) {
            VOLUME[y] = VOLUME[y + 1];
            for (int x = 1; x < W - 1; x++) {
                if (y > 0 && y < H - 1 && MASK[y][x] && MASK[y-1][x] && MASK[y+1][x]
                        && MASK[y][x-1] && MASK[y][x+1]) {
                    INSIDE[y][x] = true;
                    VOLUME[y]++;
                }
            }
        }
        area = (int) VOLUME[0];
    }

    private BloodHud() {}

    public static void init() {
        BloodHudConfig.reload();
        ClientPlayNetworking.registerGlobalReceiver(BloodHudSync.ID, (payload, context) -> {
            if (!Double.isFinite(payload.fraction())) return;
            double fraction = MathHelper.clamp(payload.fraction(), 0, 1);
            if (!Double.isFinite(target)) shown = fraction;
            target = fraction;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            target = Double.NaN;
            lastFrame = 0;
        });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
                ClientCommandManager.literal("loseblood_client").then(ClientCommandManager.literal("hud_reload")
                        .executes(context -> {
                            if (BloodHudConfig.reload()) {
                                context.getSource().sendFeedback(Text.translatable("lose_blood.hud.reloaded"));
                                return 1;
                            }
                            context.getSource().sendError(Text.translatable("lose_blood.hud.invalid_config"));
                            return 0;
                        }))));
        HudRenderCallback.EVENT.register((context, ticks) -> render(context));
    }

    private static void render(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        BloodHudConfig cfg = BloodHudConfig.get();
        if (!cfg.enabled() || client.player == null || client.options.hudHidden || client.player.isSpectator()
                || !Double.isFinite(target)) return;
        var attribute = client.player.getAttributeInstance(BloodAttributes.bloodCapacity());
        if (attribute == null) return;
        double capacity = attribute.getValue();
        if (cfg.showNumbers() && (lastCapacity != capacity || lastNumberFraction != target)) {
            cachedNumber = String.format(Locale.ROOT, "%.1f / %.1f", capacity * target, capacity);
            lastCapacity = capacity;
            lastNumberFraction = target;
        }
        String number = cfg.showNumbers() ? cachedNumber : "";
        int totalWidth = Math.max(W, client.textRenderer.getWidth(number));
        int totalHeight = H + (cfg.showNumbers() ? 11 : 0);
        int maxX = Math.max(0, ctx.getScaledWindowWidth() - totalWidth);
        int maxY = Math.max(0, ctx.getScaledWindowHeight() - totalHeight);
        boolean right = cfg.anchor() == BloodHudConfig.Anchor.BOTTOM_RIGHT || cfg.anchor() == BloodHudConfig.Anchor.TOP_RIGHT;
        boolean bottom = cfg.anchor() == BloodHudConfig.Anchor.BOTTOM_LEFT || cfg.anchor() == BloodHudConfig.Anchor.BOTTOM_RIGHT;
        int x = (int) MathHelper.clamp((right ? (long) maxX : 0L) + cfg.xOffset(), 0L, maxX);
        int y = (int) MathHelper.clamp((bottom ? (long) maxY : 0L) + cfg.yOffset(), 0L, maxY);
        long now = Util.getMeasuringTimeMs();
        shown += (target - shown) * (1 - Math.exp(-Math.min(100, now - lastFrame) / 105.0));
        lastFrame = now;
        if (Math.abs(target - shown) < 0.002) shown = target;
        draw(ctx, x + (totalWidth - W) / 2, y, shown, (now % 60000) / 1000.0);
        if (cfg.showNumbers()) ctx.drawCenteredTextWithShadow(client.textRenderer, number, x + totalWidth / 2, y + H + 2, 0xFFF3CED3);
    }

    static double level(double fraction) {
        if (fraction <= 0) return H + 1;
        if (fraction >= 1) return -2;
        double volume = fraction * area;
        for (int y = H - 1; y >= 0; y--) {
            if (volume <= VOLUME[y] && VOLUME[y] > VOLUME[y + 1]) {
                return y + 1 - (volume - VOLUME[y + 1]) / (VOLUME[y] - VOLUME[y + 1]);
            }
        }
        return 0;
    }

    private static void draw(DrawContext ctx, int left, int top, double fraction, double time) {
        double level = level(fraction);
        double amplitude = Math.min(1.55, Math.min(fraction, 1 - fraction) * 40);
        for (int x = 0; x < W; x++) {
            SURFACE[x] = level + amplitude * (.74 * Math.sin(x * .23 - time * 4.1)
                    + .26 * Math.sin(x * .49 + time * 3));
        }
        for (int y = 0; y < H; y++) {
            int red = 163 + (H - y) / 2;
            int liquid = 0xFF001128 | red << 16;
            int previous = 0, start = 0;
            for (int x = 0; x <= W; x++) {
                int color = 0;
                if (x < W && MASK[y][x]) {
                    if (!INSIDE[y][x]) color = 0xFFCDA4A8;
                    else if (y + .5 < SURFACE[x]) color = 0xD826151C;
                    else if (y + .5 < SURFACE[x] + 1.35) color = 0xFFFF6578;
                    else color = liquid;
                }
                if (color != previous) {
                    if (previous != 0) ctx.fill(left + start, top + y, left + x, top + y + 1, previous);
                    start = x;
                    previous = color;
                }
            }
        }
    }

    private static boolean contains(double x, double y) {
        boolean inside = false;
        for (int i = 0, j = OUTLINE.length - 1; i < OUTLINE.length; j = i++) {
            int[] a = OUTLINE[i], b = OUTLINE[j];
            if ((a[1] > y) != (b[1] > y) && x < a[0] + (y - a[1]) * (b[0] - a[0]) / (b[1] - a[1])) inside = !inside;
        }
        return inside;
    }
}
