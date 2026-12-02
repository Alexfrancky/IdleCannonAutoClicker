import com.autoclick.idlecannon.PickupDetector;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import java.util.List;

/** Test sur PC : java DetectorTest <dossier_de_captures> [largeur_cible] [largeur_source_simulee] */
public class DetectorTest {
    public static void main(String[] args) throws Exception {
        File dir = new File(args[0]);
        int tw = args.length > 1 ? Integer.parseInt(args[1]) : 360;
        int srcW = args.length > 2 ? Integer.parseInt(args[2]) : 0;
        File[] files = dir.listFiles((d, n) -> n.toLowerCase().endsWith(".jpg") || n.toLowerCase().endsWith(".png"));
        Arrays.sort(files);
        boolean[] all = new boolean[PickupDetector.TARGETS.length];
        Arrays.fill(all, true);
        for (File f : files) {
            BufferedImage src = ImageIO.read(f);
            int sw = srcW > 0 ? srcW : src.getWidth();
            int sh = Math.round(src.getHeight() * (sw / (float) src.getWidth()));
            BufferedImage full = new BufferedImage(sw, sh, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = full.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(src, 0, 0, sw, sh, null);
            g.dispose();
            int[] raw = full.getRGB(0, 0, sw, sh, null, 0, sw);
            int k = Math.max(1, Math.round(sw / (float) tw));
            int[] px = PickupDetector.downscale(raw, sw, sh, k);
            int tw2 = sw / k, th = sh / k;
            List<PickupDetector.Hit> hits = PickupDetector.detect(px, tw2, th, all);
            StringBuilder sb = new StringBuilder();
            for (PickupDetector.Hit h : hits) {
                sb.append(String.format("  %s @ (%d,%d)", h.target.key, Math.round(h.x * 720), Math.round(h.y * 1600)));
            }
            System.out.println(f.getName() + " -> " + (hits.isEmpty() ? "(aucun)" : sb));
        }
    }
}
