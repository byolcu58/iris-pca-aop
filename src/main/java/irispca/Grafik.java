package irispca;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * PCA sonuçlarını Java'nın kendi çizim kütüphanesi (Java2D) ile PNG dosyasına çizer.
 */
public final class Grafik {

    private static final int GENISLIK = 900, YUKSEKLIK = 650;
    private static final int SOL = 90, SAG = 40, UST = 70, ALT = 80; // kenar boşlukları
    private static final Color[] RENKLER = {
            new Color(0x0072B2), new Color(0xE69F00), new Color(0x009E73)}; // renk körü dostu
    private static final Color IZGARA = new Color(0xE6E6E6), YAZI = new Color(0x333333);

    private Grafik() {
    }

    /** PC1 - PC2 saçılım grafiği: her nokta bir çiçek, renk = tür. */
    public static String pcaSaclimGrafigi(PcaAnaliz.PcaSonuc s, Path dosya) throws IOException {
        if (s.bilesenSayisi() < 2) {
            throw new IllegalArgumentException("2 boyutlu grafik için en az 2 bileşen gerekli");
        }
        double xMin = Double.MAX_VALUE, xMax = -Double.MAX_VALUE, yMin = Double.MAX_VALUE, yMax = -Double.MAX_VALUE;
        for (double[] skor : s.skorlar()) {
            xMin = Math.min(xMin, skor[0]); xMax = Math.max(xMax, skor[0]);
            yMin = Math.min(yMin, skor[1]); yMax = Math.max(yMax, skor[1]);
        }
        double[] xs = yuvarla(xMin, xMax), ys = yuvarla(yMin, yMax);

        BufferedImage resim = new BufferedImage(GENISLIK, YUKSEKLIK, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = hazirla(resim, "Iris veri seti - PCA ile 2 boyuta indirgeme");
        String xEtiket = String.format(Locale.ROOT, "PC1 (varyansın %%%.1f'i)", s.aciklananOran()[0] * 100);
        String yEtiket = String.format(Locale.ROOT, "PC2 (varyansın %%%.1f'i)", s.aciklananOran()[1] * 100);
        eksenCiz(g, xs, ys, xEtiket, yEtiket);

        // Türleri sırayla bul ve her türü kendi rengiyle çiz
        List<String> turler = new ArrayList<>();
        for (String e : s.etiketler()) if (!turler.contains(e)) turler.add(e);
        for (int i = 0; i < s.skorlar().length; i++) {
            int px = xPiksel(s.skorlar()[i][0], xs), py = yPiksel(s.skorlar()[i][1], ys);
            Color renk = RENKLER[turler.indexOf(s.etiketler()[i]) % RENKLER.length];
            g.setColor(renk);
            g.fillOval(px - 5, py - 5, 10, 10);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(1f));
            g.drawOval(px - 5, py - 5, 10, 10);
        }
        // Lejant
        int lx = GENISLIK - SAG - 150, ly = UST + 15;
        for (int t = 0; t < turler.size(); t++) {
            g.setColor(RENKLER[t % RENKLER.length]);
            g.fillOval(lx, ly + t * 24 - 9, 12, 12);
            g.setColor(YAZI);
            g.drawString(turler.get(t), lx + 20, ly + t * 24 + 2);
        }
        return kaydet(resim, g, dosya);
    }

    /** Her bileşenin açıkladığı varyans (çubuk) + kümülatif varyans (çizgi). */
    public static String aciklananVaryansGrafigi(PcaAnaliz.PcaSonuc s, Path dosya) throws IOException {
        int p = s.ozdegerler().length;
        double[] xs = {0, p, 1};           // kategorik eksen
        double[] ys = {0, 100, 20};        // yüzde ekseni

        BufferedImage resim = new BufferedImage(GENISLIK, YUKSEKLIK, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = hazirla(resim, "Bileşenlerin açıkladığı varyans (Scree grafiği)");
        eksenCiz(g, null, ys, "Temel bileşen", "Açıklanan varyans (%)");

        int dilim = (GENISLIK - SOL - SAG) / p;
        int[] ortaX = new int[p], kumY = new int[p];
        for (int j = 0; j < p; j++) {
            double yuzde = s.aciklananOran()[j] * 100;
            int x = SOL + j * dilim + dilim / 4, w = dilim / 2;
            int yUst = yPiksel(yuzde, ys), yAlt = yPiksel(0, ys);
            g.setColor(j < s.bilesenSayisi() ? RENKLER[0] : new Color(0x9DB9D3));
            g.fillRoundRect(x, yUst, w, yAlt - yUst, 6, 6);
            g.fillRect(x, Math.max(yUst, yAlt - 6), w, Math.min(6, yAlt - yUst)); // taban düz kalsın
            // Uzun çubukta yüzde değeri çubuğun içine (beyaz), kısa çubukta üstüne yazılır
            String etiket = String.format(Locale.ROOT, "%%%.1f", yuzde);
            if (yAlt - yUst > 40) {
                g.setColor(Color.WHITE);
                yaziOrtala(g, etiket, x + w / 2, yUst + 24);
            } else {
                g.setColor(YAZI);
                yaziOrtala(g, etiket, x + w / 2, yUst - 8);
            }
            g.setColor(YAZI);
            yaziOrtala(g, "PC" + (j + 1), x + w / 2, yAlt + 22);
            ortaX[j] = x + w / 2;
            kumY[j] = yPiksel(s.kumulatifOran()[j] * 100, ys);
        }
        // Kümülatif çizgi
        g.setColor(RENKLER[1]);
        g.setStroke(new BasicStroke(2.5f));
        for (int j = 1; j < p; j++) g.drawLine(ortaX[j - 1], kumY[j - 1], ortaX[j], kumY[j]);
        for (int j = 0; j < p; j++) g.fillOval(ortaX[j] - 5, kumY[j] - 5, 10, 10);
        // Lejant
        int lx = GENISLIK - SAG - 260, ly = UST + 140;
        g.setColor(RENKLER[0]);
        g.fillRect(lx, ly - 10, 14, 12);
        g.setColor(YAZI);
        g.drawString("Bileşenin açıkladığı varyans", lx + 22, ly);
        g.setColor(RENKLER[1]);
        g.fillOval(lx + 1, ly + 14, 11, 11);
        g.setColor(YAZI);
        g.drawString("Kümülatif varyans", lx + 22, ly + 24);
        return kaydet(resim, g, dosya);
    }

    // ---------------- Yardımcı metodlar ----------------

    private static Graphics2D hazirla(BufferedImage resim, String baslik) {
        Graphics2D g = resim.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, GENISLIK, YUKSEKLIK);
        g.setColor(YAZI);
        g.setFont(new Font("SansSerif", Font.BOLD, 20));
        g.drawString(baslik, SOL, 40);
        g.setFont(new Font("SansSerif", Font.PLAIN, 14));
        return g;
    }

    /** Izgara çizgileri, eksen sayıları ve eksen başlıkları. xs null ise x ekseni sayısız çizilir. */
    private static void eksenCiz(Graphics2D g, double[] xs, double[] ys, String xEtiket, String yEtiket) {
        g.setStroke(new BasicStroke(1f));
        for (double y = ys[0]; y <= ys[1] + 1e-9; y += ys[2]) {
            int py = yPiksel(y, ys);
            g.setColor(IZGARA);
            g.drawLine(SOL, py, GENISLIK - SAG, py);
            g.setColor(YAZI);
            String t = sayi(y);
            g.drawString(t, SOL - 10 - g.getFontMetrics().stringWidth(t), py + 5);
        }
        if (xs != null) {
            for (double x = xs[0]; x <= xs[1] + 1e-9; x += xs[2]) {
                int px = xPiksel(x, xs);
                g.setColor(IZGARA);
                g.drawLine(px, UST, px, YUKSEKLIK - ALT);
                g.setColor(YAZI);
                yaziOrtala(g, sayi(x), px, YUKSEKLIK - ALT + 22);
            }
        }
        g.setColor(new Color(0x999999));
        g.drawLine(SOL, YUKSEKLIK - ALT, GENISLIK - SAG, YUKSEKLIK - ALT);
        g.setColor(YAZI);
        yaziOrtala(g, xEtiket, (SOL + GENISLIK - SAG) / 2, YUKSEKLIK - 25);
        Graphics2D d = (Graphics2D) g.create();
        d.rotate(-Math.PI / 2);
        yaziOrtala(d, yEtiket, -(UST + YUKSEKLIK - ALT) / 2, 30);
        d.dispose();
    }

    /** Eksen aralığını "güzel" sayılara yuvarlar: {min, maks, adım}. */
    private static double[] yuvarla(double min, double max) {
        double ham = (max - min) / 6;
        double us = Math.pow(10, Math.floor(Math.log10(ham)));
        double adim = ham / us < 2 ? 2 * us : ham / us < 5 ? 5 * us : 10 * us;
        if (ham / us < 1.5) adim = us;
        return new double[]{Math.floor(min / adim) * adim, Math.ceil(max / adim) * adim, adim};
    }

    private static int xPiksel(double x, double[] xs) {
        return (int) Math.round(SOL + (x - xs[0]) / (xs[1] - xs[0]) * (GENISLIK - SOL - SAG));
    }

    private static int yPiksel(double y, double[] ys) {
        return (int) Math.round(YUKSEKLIK - ALT - (y - ys[0]) / (ys[1] - ys[0]) * (YUKSEKLIK - ALT - UST));
    }

    private static String sayi(double x) {
        return Math.abs(x - Math.round(x)) < 1e-9 ? String.valueOf(Math.round(x))
                : String.format(Locale.ROOT, "%.1f", x);
    }

    private static void yaziOrtala(Graphics2D g, String yazi, int x, int y) {
        g.drawString(yazi, x - g.getFontMetrics().stringWidth(yazi) / 2, y);
    }

    private static String kaydet(BufferedImage resim, Graphics2D g, Path dosya) throws IOException {
        g.dispose();
        ImageIO.write(resim, "png", dosya.toFile());
        return dosya.toString();
    }
}
