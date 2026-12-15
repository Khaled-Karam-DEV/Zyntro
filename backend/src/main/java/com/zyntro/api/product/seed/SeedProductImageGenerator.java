package com.zyntro.api.product.seed;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;

/** Generates clean offline-safe 640x480 studio PNG product images for startup seeding into MinIO. */
public final class SeedProductImageGenerator {

    static {
        System.setProperty("java.awt.headless", "true");
    }

    private SeedProductImageGenerator() {
    }

    public static byte[] generateProductPng(
            String track,
            String brandName,
            String productName,
            String specHighlight,
            int viewIndex,
            int paletteSeed
    ) {
        int width = 640;
        int height = 480;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            Color[] palette = resolvePalette(track, viewIndex, paletteSeed);
            GradientPaint bg = new GradientPaint(0, 0, palette[0], width, height, palette[1]);
            g.setPaint(bg);
            g.fillRect(0, 0, width, height);

            // Studio framing card
            g.setColor(new Color(255, 255, 255, 218));
            g.fill(new RoundRectangle2D.Double(28, 24, width - 56, height - 48, 28, 28));
            g.setColor(new Color(226, 232, 240));
            g.setStroke(new BasicStroke(2f));
            g.draw(new RoundRectangle2D.Double(28, 24, width - 56, height - 48, 28, 28));

            // Brand + View pill
            g.setColor(palette[2]);
            g.fill(new RoundRectangle2D.Double(52, 46, 150, 32, 16, 16));
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
            String pill = brandName.toUpperCase(Locale.ROOT) + "  |  #" + viewIndex;
            drawCenteredText(g, pill, 52, 46, 150, 32);

            // Track badge on top right
            g.setColor(new Color(241, 245, 249));
            g.fill(new RoundRectangle2D.Double(width - 212, 46, 160, 32, 16, 16));
            g.setColor(new Color(51, 65, 85));
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
            drawCenteredText(g, trackLabel(track), width - 212, 46, 160, 32);

            // Hardware silhouette center stage
            drawHardwareSilhouette(g, track, palette[2], palette[3], viewIndex);

            // Product title & spec highlight footer
            g.setColor(new Color(15, 23, 42));
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
            drawCenteredText(g, truncate(productName, 38), 44, 344, width - 88, 30);

            g.setColor(new Color(71, 85, 105));
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
            drawCenteredText(g, truncate(specHighlight, 52), 44, 382, width - 88, 24);

            g.setColor(palette[2]);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
            drawCenteredText(g, "ZYNTRO OFFICIAL CATALOG", 44, 414, width - 88, 20);
        } finally {
            g.dispose();
        }

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to encode seed PNG image", ex);
        }
    }

    private static void drawHardwareSilhouette(Graphics2D g, String track, Color accent, Color secondary, int view) {
        int cx = 320;
        int cy = 206;
        g.setColor(new Color(15, 23, 42, 22));
        g.fillOval(cx - 95, cy + 88, 190, 22);

        switch (track) {
            case "phones" -> {
                int w = view == 1 ? 108 : 122;
                int h = view == 1 ? 186 : 176;
                g.setColor(new Color(15, 23, 42));
                g.fill(new RoundRectangle2D.Double(cx - w / 2.0, cy - h / 2.0, w, h, 24, 24));
                g.setColor(accent);
                g.fill(new RoundRectangle2D.Double(cx - w / 2.0 + 7, cy - h / 2.0 + 7, w - 14, h - 14, 18, 18));
                g.setColor(new Color(255, 255, 255, 65));
                g.fillOval(cx - 26, cy - 40, 52, 52);
                g.setColor(new Color(15, 23, 42));
                g.fill(new RoundRectangle2D.Double(cx - 18, cy - h / 2.0 + 14, 36, 8, 6, 6));
            }
            case "smartwatches" -> {
                g.setColor(new Color(30, 41, 59));
                g.fill(new RoundRectangle2D.Double(cx - 26, cy - 102, 52, 204, 16, 16));
                g.setColor(secondary);
                g.fill(new RoundRectangle2D.Double(cx - 54, cy - 62, 108, 124, 28, 28));
                g.setColor(accent);
                g.fill(new RoundRectangle2D.Double(cx - 44, cy - 52, 88, 104, 22, 22));
                g.setColor(Color.WHITE);
                g.setStroke(new BasicStroke(4f));
                g.drawArc(cx - 26, cy - 26, 52, 52, 35, 265);
            }
            case "laptops" -> {
                g.setColor(new Color(30, 41, 59));
                g.fill(new RoundRectangle2D.Double(cx - 114, cy - 82, 228, 138, 14, 14));
                g.setColor(accent);
                g.fill(new RoundRectangle2D.Double(cx - 104, cy - 72, 208, 118, 8, 8));
                g.setColor(new Color(148, 163, 184));
                g.fill(new RoundRectangle2D.Double(cx - 134, cy + 56, 268, 18, 8, 8));
                g.setColor(new Color(255, 255, 255, 70));
                g.fill(new RoundRectangle2D.Double(cx - 72, cy - 42, 144, 58, 12, 12));
            }
            case "tvs" -> {
                g.setColor(new Color(15, 23, 42));
                g.fill(new RoundRectangle2D.Double(cx - 140, cy - 84, 280, 152, 10, 10));
                g.setColor(accent);
                g.fillRect(cx - 132, cy - 76, 264, 136);
                g.setColor(secondary);
                g.fillOval(cx - 42, cy - 42, 84, 84);
                g.setColor(new Color(30, 41, 59));
                g.fillRect(cx - 8, cy + 68, 16, 18);
                g.fill(new RoundRectangle2D.Double(cx - 64, cy + 84, 128, 8, 4, 4));
            }
            case "refrigerators" -> {
                g.setColor(new Color(203, 213, 225));
                g.fill(new RoundRectangle2D.Double(cx - 58, cy - 94, 116, 186, 14, 14));
                g.setColor(new Color(148, 163, 184));
                g.drawLine(cx - 56, cy - 16, cx + 56, cy - 16);
                if (view == 2) {
                    g.drawLine(cx, cy - 92, cx, cy + 90);
                }
                g.setColor(accent);
                g.fill(new RoundRectangle2D.Double(cx - 34, cy - 66, 24, 34, 6, 6));
                g.setColor(new Color(51, 65, 85));
                g.fillRect(cx + 38, cy - 72, 6, 42);
                g.fillRect(cx + 38, cy - 4, 6, 56);
            }
            case "microwaves" -> {
                g.setColor(new Color(30, 41, 59));
                g.fill(new RoundRectangle2D.Double(cx - 118, cy - 64, 236, 128, 16, 16));
                g.setColor(new Color(15, 23, 42));
                g.fill(new RoundRectangle2D.Double(cx - 102, cy - 48, 146, 96, 10, 10));
                g.setColor(accent);
                g.fill(new RoundRectangle2D.Double(cx + 58, cy - 44, 42, 34, 6, 6));
                g.setColor(Color.WHITE);
                g.fillOval(cx + 67, cy + 8, 24, 24);
            }
            case "audio" -> {
                g.setColor(new Color(15, 23, 42));
                g.setStroke(new BasicStroke(12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawArc(cx - 70, cy - 72, 140, 126, 0, 180);
                g.setColor(accent);
                g.fill(new RoundRectangle2D.Double(cx - 88, cy - 12, 36, 68, 18, 18));
                g.fill(new RoundRectangle2D.Double(cx + 52, cy - 12, 36, 68, 18, 18));
                g.setColor(secondary);
                g.fillOval(cx - 28, cy + 28, 56, 32);
            }
            default -> {
                // Gaming console + controller emblem
                g.setColor(new Color(30, 41, 59));
                g.fill(new RoundRectangle2D.Double(cx - 108, cy - 44, 216, 92, 42, 42));
                g.setColor(accent);
                g.fillOval(cx - 66, cy - 16, 36, 36);
                g.fillOval(cx + 32, cy - 16, 36, 36);
                g.setColor(Color.WHITE);
                g.fill(new RoundRectangle2D.Double(cx - 14, cy - 10, 28, 14, 6, 6));
            }
        }
    }

    private static Color[] resolvePalette(String track, int view, int seed) {
        return switch (track) {
            case "phones" -> new Color[]{
                    new Color(238, 242, 255), new Color(224, 231, 255),
                    view == 1 ? new Color(79, 70, 229) : new Color(67, 56, 202),
                    new Color(30, 27, 75)
            };
            case "smartwatches" -> new Color[]{
                    new Color(236, 253, 245), new Color(209, 250, 229),
                    view == 1 ? new Color(5, 150, 105) : new Color(4, 120, 87),
                    new Color(6, 78, 59)
            };
            case "laptops" -> new Color[]{
                    new Color(241, 245, 249), new Color(226, 232, 240),
                    view == 1 ? new Color(37, 99, 235) : new Color(29, 78, 216),
                    new Color(30, 58, 138)
            };
            case "tvs" -> new Color[]{
                    new Color(245, 243, 255), new Color(237, 233, 254),
                    view == 1 ? new Color(124, 58, 237) : new Color(109, 40, 217),
                    new Color(76, 29, 149)
            };
            case "refrigerators" -> new Color[]{
                    new Color(240, 249, 255), new Color(224, 242, 254),
                    view == 1 ? new Color(2, 132, 199) : new Color(3, 105, 161),
                    new Color(12, 74, 110)
            };
            case "microwaves" -> new Color[]{
                    new Color(255, 247, 237), new Color(254, 215, 170),
                    view == 1 ? new Color(234, 88, 12) : new Color(194, 65, 12),
                    new Color(124, 45, 18)
            };
            case "audio" -> new Color[]{
                    new Color(253, 242, 248), new Color(252, 231, 243),
                    view == 1 ? new Color(219, 39, 119) : new Color(190, 24, 93),
                    new Color(131, 24, 67)
            };
            default -> new Color[]{
                    new Color(248, 250, 252), new Color(226, 232, 240),
                    (seed % 2 == 0) ? new Color(220, 38, 38) : new Color(15, 118, 110),
                    new Color(30, 41, 59)
            };
        };
    }

    private static String trackLabel(String track) {
        return switch (track) {
            case "phones" -> "SMARTPHONES";
            case "smartwatches" -> "WEARABLES";
            case "laptops" -> "LAPTOPS & PC";
            case "tvs" -> "4K & 8K TV";
            case "refrigerators" -> "COOLING TECH";
            case "microwaves" -> "KITCHEN TECH";
            case "audio" -> "AUDIO & ANC";
            default -> "GAMING GEAR";
        };
    }

    private static void drawCenteredText(Graphics2D g, String text, int x, int y, int width, int height) {
        FontMetrics fm = g.getFontMetrics();
        int tx = x + Math.max(0, (width - fm.stringWidth(text)) / 2);
        int ty = y + ((height - fm.getHeight()) / 2) + fm.getAscent();
        g.drawString(text, tx, ty);
    }

    private static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}
