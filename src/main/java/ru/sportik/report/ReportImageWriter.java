package ru.sportik.report;

import ru.sportik.model.RegionSportCount;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class ReportImageWriter {
    private static final Color BACKGROUND = new Color(248, 250, 252);
    private static final Color TEXT = new Color(24, 32, 44);
    private static final Color MUTED = new Color(82, 93, 112);
    private static final Color BAR = new Color(32, 126, 154);
    private static final Color BAR_ACCENT = new Color(235, 137, 57);

    private final Path outputDirectory;

    public ReportImageWriter(Path outputDirectory) throws IOException {
        this.outputDirectory = outputDirectory;
        Files.createDirectories(outputDirectory);
    }

    public void writeConsoleScreenshot(String fileName, String report) throws IOException {
        String[] lines = report.stripTrailing().split("\\R");
        Font font = findFont(Font.MONOSPACED, Font.PLAIN, 22);
        int padding = 36;
        int lineHeight = 32;
        int width = 1180;
        int height = padding * 2 + lineHeight * lines.length;

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        setup(graphics);
        graphics.setColor(new Color(15, 23, 42));
        graphics.fillRect(0, 0, width, height);
        graphics.setColor(new Color(226, 232, 240));
        graphics.setFont(font);

        int y = padding + font.getSize();
        for (String line : lines) {
            graphics.drawString(line, padding, y);
            y += lineHeight;
        }
        graphics.dispose();

        ImageIO.write(image, "png", outputDirectory.resolve(fileName).toFile());
    }

    public void writeHistogram(String fileName, List<RegionSportCount> counts) throws IOException {
        int rowHeight = 25;
        int top = 95;
        int bottom = 45;
        int left = 390;
        int right = 90;
        int width = 1500;
        int height = top + bottom + rowHeight * counts.size();
        int maxCount = counts.stream().mapToInt(RegionSportCount::count).max().orElse(1);

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        setup(graphics);
        graphics.setColor(BACKGROUND);
        graphics.fillRect(0, 0, width, height);

        Font titleFont = findFont(Font.SANS_SERIF, Font.BOLD, 30);
        Font labelFont = findFont(Font.SANS_SERIF, Font.PLAIN, 15);
        Font smallFont = findFont(Font.SANS_SERIF, Font.PLAIN, 13);

        graphics.setColor(TEXT);
        graphics.setFont(titleFont);
        graphics.drawString("Количество объектов спорта по регионам", 36, 45);
        graphics.setColor(MUTED);
        graphics.setFont(smallFont);
        graphics.drawString("Москва и Московская область объединены в один регион", 38, 72);

        int chartWidth = width - left - right;
        int xAxisY = top + rowHeight * counts.size() + 6;
        graphics.setColor(new Color(203, 213, 225));
        graphics.setStroke(new BasicStroke(1f));
        graphics.drawLine(left, top - 16, left, xAxisY);

        graphics.setFont(labelFont);
        FontMetrics labelMetrics = graphics.getFontMetrics();

        for (int i = 0; i < counts.size(); i++) {
            RegionSportCount item = counts.get(i);
            int rowY = top + i * rowHeight;
            int barHeight = 15;
            int barWidth = Math.max(2, (int) Math.round(item.count() * (chartWidth / (double) maxCount)));

            graphics.setColor(TEXT);
            String region = shorten(item.regionName(), 42);
            graphics.drawString(region, left - 18 - labelMetrics.stringWidth(region), rowY + 14);

            graphics.setColor(i < 3 ? BAR_ACCENT : BAR);
            graphics.fillRoundRect(left, rowY, barWidth, barHeight, 6, 6);

            graphics.setColor(TEXT);
            graphics.drawString(String.valueOf(item.count()), left + barWidth + 8, rowY + 13);
        }

        graphics.dispose();
        ImageIO.write(image, "png", outputDirectory.resolve(fileName).toFile());
    }

    private void setup(Graphics2D graphics) {
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    private Font findFont(String family, int style, int size) {
        return new Font(family, style, size);
    }

    private String shorten(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength - 1) + "...";
    }
}
