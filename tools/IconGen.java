import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;

/** Draws the Java DD launcher icon (a {@code </>} glyph on a dark rounded tile). */
public final class IconGen {

    public static void main(String[] args) throws Exception {
        int size = 192;
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g.setColor(new Color(0x14, 0x17, 0x1E));
        g.fillRoundRect(0, 0, size, size, 46, 46);
        g.setColor(new Color(0x3A, 0x42, 0x58));
        g.setStroke(new BasicStroke(3f));
        g.drawRoundRect(2, 2, size - 5, size - 5, 46, 46);

        int centerY = size / 2;
        g.setStroke(new BasicStroke(13f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0x8A, 0xA9, 0xFF));
        Path2D left = new Path2D.Float();
        left.moveTo(72, 58);
        left.lineTo(46, centerY);
        left.lineTo(72, size - 58);
        g.draw(left);
        Path2D right = new Path2D.Float();
        right.moveTo(size - 72, 58);
        right.lineTo(size - 46, centerY);
        right.lineTo(size - 72, size - 58);
        g.draw(right);

        g.setColor(new Color(0xE7, 0xE9, 0xF0));
        Path2D slash = new Path2D.Float();
        slash.moveTo(112, 54);
        slash.lineTo(84, size - 54);
        g.draw(slash);

        g.dispose();
        File out = new File(args[0]);
        out.getParentFile().mkdirs();
        ImageIO.write(image, "png", out);
        System.out.println("wrote " + out);
    }
}
