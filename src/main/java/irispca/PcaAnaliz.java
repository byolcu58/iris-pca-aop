package irispca;

import java.util.Locale;

/**
 * Temel Bileşenler Analizi (PCA) - hiçbir hazır kütüphane kullanmadan.
 *
 * Adımlar:
 *  1) Veriyi merkezle (her sütundan ortalamasını çıkar)
 *  2) Kovaryans matrisini hesapla:  C = Xᵀ·X / (n-1)
 *  3) C'nin özdeğer ve özvektörlerini bul (Jacobi yöntemi)
 *  4) Özdeğerleri büyükten küçüğe sırala
 *  5) Açıklanan varyans oranı = özdeğer / özdeğerlerin toplamı
 *  6) İlk k özvektörle veriyi yeni eksenlere yansıt:  Skor = X · V_k
 */
public final class PcaAnaliz {

    private PcaAnaliz() {
    }

    /** PCA sonucu. ozvektorler[i][j] = i. özelliğin j. bileşendeki ağırlığı. */
    public record PcaSonuc(String[] ozellikler, double[] ozdegerler, double[][] ozvektorler,
                           int bilesenSayisi, double[] aciklananOran, double[] kumulatifOran,
                           double[][] skorlar, String[] etiketler) {

        public String rapor() {
            StringBuilder sb = new StringBuilder("\n==== PCA SONUÇLARI ====\n");
            sb.append(String.format("%-8s %10s %14s %14s%n", "Bileşen", "Özdeğer", "Açıklanan %", "Kümülatif %"));
            for (int j = 0; j < ozdegerler.length; j++) {
                sb.append(String.format(Locale.ROOT, "PC%-6d %10.4f %14.2f %14.2f%s%n", j + 1, ozdegerler[j],
                        aciklananOran[j] * 100, kumulatifOran[j] * 100, j < bilesenSayisi ? "  <- kullanıldı" : ""));
            }
            sb.append("\nÖzvektörler (her özelliğin bileşenlere katkısı):\n");
            for (int i = 0; i < ozellikler.length; i++) {
                sb.append(String.format("%-14s", ozellikler[i]));
                for (int j = 0; j < ozdegerler.length; j++) {
                    sb.append(String.format(Locale.ROOT, " %8.4f", ozvektorler[i][j]));
                }
                sb.append("\n");
            }
            sb.append(String.format(Locale.ROOT, "%n%d özellik -> %d bileşen. Korunan bilgi (varyans): %%%.2f%n",
                    ozellikler.length, bilesenSayisi, kumulatifOran[bilesenSayisi - 1] * 100));
            return sb.toString();
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "PcaSonuc[k=%d, açıklanan varyans=%%%.2f]",
                    bilesenSayisi, kumulatifOran[bilesenSayisi - 1] * 100);
        }
    }

    public static PcaSonuc hesapla(VeriSeti veri, int k) {
        double[][] x = veri.degerler();
        int n = x.length, p = veri.sutunSayisi();

        // 1) Merkezleme
        double[] ort = new double[p];
        for (double[] satir : x) for (int j = 0; j < p; j++) ort[j] += satir[j] / n;
        double[][] xc = new double[n][p];
        for (int i = 0; i < n; i++) for (int j = 0; j < p; j++) xc[i][j] = x[i][j] - ort[j];

        // 2) Kovaryans matrisi
        double[][] kov = kovaryans(xc);

        // 3-4) Özdeğer / özvektör (sıralı)
        double[][] v = new double[p][p];
        double[] ozdeger = jacobi(kov, v);

        // 5) Açıklanan varyans oranları
        double toplam = 0;
        for (double d : ozdeger) toplam += d;
        double[] oran = new double[p], kumulatif = new double[p];
        for (int j = 0; j < p; j++) {
            oran[j] = ozdeger[j] / toplam;
            kumulatif[j] = oran[j] + (j > 0 ? kumulatif[j - 1] : 0);
        }

        // 6) Projeksiyon: skor = Xc · V_k
        double[][] skor = new double[n][k];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < k; j++)
                for (int t = 0; t < p; t++) skor[i][j] += xc[i][t] * v[t][j];

        return new PcaSonuc(veri.ozellikler(), ozdeger, v, k, oran, kumulatif, skor, veri.etiketler());
    }

    static double[][] kovaryans(double[][] xc) {
        int n = xc.length, p = xc[0].length;
        double[][] c = new double[p][p];
        for (double[] satir : xc)
            for (int a = 0; a < p; a++)
                for (int b = 0; b < p; b++) c[a][b] += satir[a] * satir[b] / (n - 1);
        return c;
    }

    /**
     * Jacobi özdeğer yöntemi (simetrik matrisler için).
     * Köşegen dışındaki elemanlar döndürme (rotation) ile tek tek sıfırlanır;
     * sonunda köşegende özdeğerler, v matrisinin sütunlarında özvektörler kalır.
     *
     * @param m  simetrik matris (değiştirilmez)
     * @param v  çıktı: özvektörler (sütun sütun), sıralı
     * @return   özdeğerler, büyükten küçüğe
     */
    static double[] jacobi(double[][] m, double[][] v) {
        int n = m.length;
        double[][] a = new double[n][];
        for (int i = 0; i < n; i++) a[i] = m[i].clone();
        double[][] vec = new double[n][n];
        for (int i = 0; i < n; i++) vec[i][i] = 1;

        for (int tur = 0; tur < 100; tur++) {
            double kosegenDisi = 0;
            for (int p = 0; p < n; p++) for (int q = p + 1; q < n; q++) kosegenDisi += a[p][q] * a[p][q];
            if (kosegenDisi < 1e-24) break; // yakınsadı

            for (int p = 0; p < n; p++) {
                for (int q = p + 1; q < n; q++) {
                    if (Math.abs(a[p][q]) < 1e-300) continue;
                    double theta = (a[q][q] - a[p][p]) / (2 * a[p][q]);
                    double t = theta == 0 ? 1 : Math.signum(theta) / (Math.abs(theta) + Math.sqrt(theta * theta + 1));
                    double c = 1 / Math.sqrt(t * t + 1), s = t * c;
                    for (int k = 0; k < n; k++) { // sütunları döndür
                        double akp = a[k][p], akq = a[k][q];
                        a[k][p] = c * akp - s * akq;
                        a[k][q] = s * akp + c * akq;
                    }
                    for (int k = 0; k < n; k++) { // satırları döndür
                        double apk = a[p][k], aqk = a[q][k];
                        a[p][k] = c * apk - s * aqk;
                        a[q][k] = s * apk + c * aqk;
                    }
                    for (int k = 0; k < n; k++) { // özvektörleri biriktir
                        double vkp = vec[k][p], vkq = vec[k][q];
                        vec[k][p] = c * vkp - s * vkq;
                        vec[k][q] = s * vkp + c * vkq;
                    }
                }
            }
        }

        // Büyükten küçüğe sırala (seçmeli sıralama, n küçük)
        double[] deger = new double[n];
        boolean[] alindi = new boolean[n];
        for (int j = 0; j < n; j++) {
            int enBuyuk = -1;
            for (int i = 0; i < n; i++) {
                if (!alindi[i] && (enBuyuk < 0 || a[i][i] > a[enBuyuk][enBuyuk])) enBuyuk = i;
            }
            alindi[enBuyuk] = true;
            deger[j] = a[enBuyuk][enBuyuk];
            // Özvektörün işareti keyfidir (v ve -v aynı ekseni gösterir).
            // Sonuç hep aynı çıksın diye mutlakça en büyük elemanı pozitif yapıyoruz.
            int maks = 0;
            for (int i = 1; i < n; i++) if (Math.abs(vec[i][enBuyuk]) > Math.abs(vec[maks][enBuyuk])) maks = i;
            double isaret = vec[maks][enBuyuk] < 0 ? -1 : 1;
            for (int i = 0; i < n; i++) v[i][j] = isaret * vec[i][enBuyuk];
        }
        return deger;
    }

    /**
     * PCA'nın doğru çalıştığını matematiksel olarak kontrol eder.
     * Her kontrol için "[GEÇTİ]" veya "[KALDI]" satırı döndürür.
     */
    public static String dogrulukKontrolu(VeriSeti veri, PcaSonuc s) {
        int p = veri.sutunSayisi();
        double[][] x = veri.degerler();
        double[] ort = new double[p];
        for (double[] satir : x) for (int j = 0; j < p; j++) ort[j] += satir[j] / x.length;
        double[][] xc = new double[x.length][p];
        for (int i = 0; i < x.length; i++) for (int j = 0; j < p; j++) xc[i][j] = x[i][j] - ort[j];
        double[][] c = kovaryans(xc);
        double[][] v = s.ozvektorler();

        // 1) C·v = λ·v  (özdeğer denklemi)
        double hata1 = 0;
        for (int j = 0; j < p; j++)
            for (int i = 0; i < p; i++) {
                double cv = 0;
                for (int t = 0; t < p; t++) cv += c[i][t] * v[t][j];
                hata1 = Math.max(hata1, Math.abs(cv - s.ozdegerler()[j] * v[i][j]));
            }
        // 2) Özvektörler birbirine dik ve birim uzunlukta (Vᵀ·V = I)
        double hata2 = 0;
        for (int a = 0; a < p; a++)
            for (int b = 0; b < p; b++) {
                double carpim = 0;
                for (int i = 0; i < p; i++) carpim += v[i][a] * v[i][b];
                hata2 = Math.max(hata2, Math.abs(carpim - (a == b ? 1 : 0)));
            }
        // 3) Özdeğerlerin toplamı = toplam varyans (kovaryans matrisinin izi)
        double iz = 0, toplam = 0;
        for (int i = 0; i < p; i++) {
            iz += c[i][i];
            toplam += s.ozdegerler()[i];
        }
        double hata3 = Math.abs(iz - toplam);

        return "\n==== PCA DOĞRULUK KONTROLÜ ====\n"
                + satir("C·v = λ·v (özdeğer denklemi)", hata1)
                + satir("Özvektörler ortonormal (Vᵀ·V = I)", hata2)
                + satir("Özdeğer toplamı = toplam varyans", hata3);
    }

    private static String satir(String ad, double hata) {
        return String.format(Locale.ROOT, "%s %-38s en büyük sapma = %.2e%n",
                hata < 1e-9 ? "[GEÇTİ]" : "[KALDI]", ad, hata);
    }
}
