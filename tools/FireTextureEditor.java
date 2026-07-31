import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/** Recolors only pale white-hot pixels while preserving each 16x16 frame. */
public final class FireTextureEditor {
    private static final int FRAME_SIZE = 16;

    private FireTextureEditor() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length == 0) throw new IllegalArgumentException("Expected one or more PNG paths");
        for (String argument : args) edit(Path.of(argument));
    }

    private static void edit(Path path) throws IOException {
        BufferedImage source = ImageIO.read(path.toFile());
        if (source == null || source.getWidth() != FRAME_SIZE || source.getHeight() % FRAME_SIZE != 0) {
            throw new IOException("Expected a 16-pixel-wide stacked frame sheet: " + path);
        }

        boolean soul = path.getFileName().toString().contains("soul");
        BufferedImage result = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        int replaced = 0;
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                int argb = source.getRGB(x, y);
                Color color = new Color(argb, true);
                if (color.getAlpha() != 0 && isBrightSpot(color, soul)) {
                    result.setRGB(x, y, nearestPaletteColor(source, x, y, soul).getRGB());
                    replaced++;
                } else {
                    result.setRGB(x, y, argb);
                }
            }
        }

        if (!ImageIO.write(result, "png", path.toFile())) {
            throw new IOException("No PNG writer available for " + path);
        }
        System.out.println(path.getFileName() + ": recolored " + replaced + " bright pixels");
    }

    private static boolean isBrightSpot(Color color, boolean soul) {
        return soul
            ? color.getRed() >= 150 && color.getGreen() >= 250 && color.getBlue() >= 252
            : color.getRed() >= 238 && color.getGreen() >= 200 && color.getBlue() >= 70;
    }

    private static Color nearestPaletteColor(BufferedImage image, int x, int y, boolean soul) {
        int frameTop = y / FRAME_SIZE * FRAME_SIZE;
        for (int radius = 1; radius < FRAME_SIZE; radius++) {
            int red = 0;
            int green = 0;
            int blue = 0;
            int count = 0;
            for (int offsetY = -radius; offsetY <= radius; offsetY++) {
                for (int offsetX = -radius; offsetX <= radius; offsetX++) {
                    if (Math.abs(offsetX) + Math.abs(offsetY) != radius) continue;
                    int sampleX = x + offsetX;
                    int sampleY = y + offsetY;
                    if (sampleX < 0 || sampleX >= FRAME_SIZE || sampleY < frameTop || sampleY >= frameTop + FRAME_SIZE) {
                        continue;
                    }

                    Color sample = new Color(image.getRGB(sampleX, sampleY), true);
                    if (sample.getAlpha() == 0 || isBrightSpot(sample, soul)) continue;
                    red += sample.getRed();
                    green += sample.getGreen();
                    blue += sample.getBlue();
                    count++;
                }
            }
            if (count > 0) return new Color(red / count, green / count, blue / count, 255);
        }
        return soul ? new Color(0, 184, 192) : new Color(255, 160, 0);
    }
}
