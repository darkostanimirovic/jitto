import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Independent encoder/decoder with a textured calibration field, to catch shifted crops. */
public class Fixture {
    public static void main(String[] args) throws Exception {
        File root = new File(args[1]);
        if ("make".equals(args[0])) {
            BufferedImage src = new BufferedImage(6000, 4000, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < 4000; y++) for (int x = 0; x < 6000; x++) {
                int l = ((x / 37 + y / 83) % 2 == 1 ? 120 : 10) + (x * 3 + y * 7) % 115;
                src.setRGB(x, y, (l << 16) | ((l + 10) << 8) | (l + 20));
            }
            ImageIO.write(src, "jpg", new File(root, "large.jpg"));
            ImageIO.write(src.getSubimage(0, 0, 600, 400), "jpg", new File(root, "small.jpg"));
        } else {
            BufferedImage src = ImageIO.read(new File(root, "large.jpg"));
            verify(root, src, "FILM", 3360, 3920);
            verify(root, src, "SENSOR", 4480, 3840);
            verify(root, src, "PORTRAIT", 3426, 3997);
            verify(root, src, "LANDSCAPE", 4662, 3996);
            verify(root, src, "SQUARE", 4000, 4000);
        }
    }

    static void verify(File dir, BufferedImage src, String name, int w, int h) throws Exception {
        BufferedImage out = ImageIO.read(new File(dir, name + ".JPG"));
        if (out.getWidth() != w || out.getHeight() != h) throw new AssertionError(name + " bounds");
        long sum = 0, samples = 0;
        for (int y = 0; y < h; y += 7) for (int x = 0; x < w; x += 7) {
            int a = src.getRGB((name.equals("SENSOR") ? 756 : name.equals("FILM") ? 1332 : (6000 - w) / 2) + x, (4000 - h) / 2 + y);
            int b = out.getRGB(x, y);
            sum += Math.abs(((a >> 8) & 255) - ((b >> 8) & 255));
            samples++;
        }
        double mae = (double)sum / samples;
        System.out.printf("PASS %s %dx%d, mean channel error %.2f%n", name, w, h, mae);
        if (mae > 3) throw new AssertionError("crop shifted");
    }
}
