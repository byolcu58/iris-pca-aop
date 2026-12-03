package irispca;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Iris işlemlerinin gerçek (iş mantığı) kodu.
 *
 * DİKKAT: Bu sınıfta hiç log yazma, süre ölçme, veri doğrulama veya hata loglama yoktur.
 * (Tek istisna: Java'nın zorunlu tuttuğu IOException'ı UncheckedIOException'a çevirmek.)
 * Bu "kesişen ilgiler" (cross-cutting concerns) tamamen AopProxy'dedir.
 * AOP'nin amacı tam olarak budur: iş kodu sade kalır.
 */
public class IrisIslemleriImpl implements IrisIslemleri {

    @Override
    public VeriSeti veriYukle(String dosya) {
        try (BufferedReader okuyucu = dosyaAc(dosya)) {
            String[] baslik = okuyucu.readLine().split(",");
            int p = baslik.length - 1; // son sütun sınıf etiketi
            String[] ozellikler = new String[p];
            for (int j = 0; j < p; j++) ozellikler[j] = baslik[j].trim();

            List<double[]> satirlar = new ArrayList<>();
            List<String> etiketler = new ArrayList<>();
            String satir;
            while ((satir = okuyucu.readLine()) != null) {
                if (satir.isBlank()) continue;
                String[] hucreler = satir.split(",", -1);
                double[] degerler = new double[p];
                for (int j = 0; j < p; j++) {
                    String h = hucreler[j].trim();
                    // Boş hücre eksik veri kabul edilir (NaN). Ön işlemede doldurulur.
                    degerler[j] = h.isEmpty() ? Double.NaN : Double.parseDouble(h);
                }
                satirlar.add(degerler);
                etiketler.add(hucreler[p].trim());
            }
            return new VeriSeti(ozellikler, satirlar.toArray(new double[0][]),
                    etiketler.toArray(new String[0]), false);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Önce diskte arar, bulamazsa programın içindeki resources klasörüne bakar. */
    private BufferedReader dosyaAc(String dosya) throws IOException {
        Path yol = Path.of(dosya);
        if (Files.exists(yol)) {
            return Files.newBufferedReader(yol, StandardCharsets.UTF_8);
        }
        InputStream kaynak = getClass().getClassLoader().getResourceAsStream(dosya);
        if (kaynak == null) {
            throw new IOException("Dosya bulunamadı: " + dosya);
        }
        return new BufferedReader(new InputStreamReader(kaynak, StandardCharsets.UTF_8));
    }

    @Override
    public String veriSetiniTanimla(VeriSeti veri) {
        StringBuilder sb = new StringBuilder("\n==== VERİ SETİ HAKKINDA ====\n");
        sb.append("Gözlem (çiçek) sayısı : ").append(veri.satirSayisi()).append("\n");
        sb.append("Özellik sayısı        : ").append(veri.sutunSayisi())
                .append(" -> ").append(String.join(", ", veri.ozellikler())).append(" (cm)\n");
        sb.append("Eksik hücre sayısı    : ").append(veri.eksikHucreSayisi()).append("\n");

        Map<String, Integer> sinifSayilari = new LinkedHashMap<>();
        for (String e : veri.etiketler()) sinifSayilari.merge(e, 1, Integer::sum);
        sb.append("Sınıflar (türler)     : ").append(sinifSayilari).append("\n\n");

        sb.append(String.format("%-14s %7s %7s %8s %8s%n", "Özellik", "Min", "Maks", "Ort", "Std"));
        for (int j = 0; j < veri.sutunSayisi(); j++) {
            double min = Double.MAX_VALUE, maks = -Double.MAX_VALUE, toplam = 0;
            int adet = 0;
            for (double[] satir : veri.degerler()) {
                double x = satir[j];
                if (Double.isNaN(x)) continue;
                min = Math.min(min, x);
                maks = Math.max(maks, x);
                toplam += x;
                adet++;
            }
            double ort = toplam / adet, kareler = 0;
            for (double[] satir : veri.degerler()) {
                if (!Double.isNaN(satir[j])) kareler += (satir[j] - ort) * (satir[j] - ort);
            }
            double std = Math.sqrt(kareler / (adet - 1));
            sb.append(String.format(Locale.ROOT, "%-14s %7.2f %7.2f %8.3f %8.3f%n",
                    veri.ozellikler()[j], min, maks, ort, std));
        }
        return sb.toString();
    }

    @Override
    public VeriSeti onIsle(VeriSeti veri) {
        int n = veri.satirSayisi(), p = veri.sutunSayisi();
        double[][] x = new double[n][];
        for (int i = 0; i < n; i++) x[i] = veri.degerler()[i].clone();

        for (int j = 0; j < p; j++) {
            // 1) Eksik değerleri sütun ortalaması ile doldur
            double toplam = 0;
            int adet = 0;
            for (double[] satir : x) {
                if (!Double.isNaN(satir[j])) {
                    toplam += satir[j];
                    adet++;
                }
            }
            double ort = toplam / adet;
            for (double[] satir : x) if (Double.isNaN(satir[j])) satir[j] = ort;

            // 2) Standartlaştırma (z-skor): z = (x - ortalama) / standart sapma
            //    Böylece cm cinsinden büyük değerli özellikler PCA'ya baskın çıkmaz.
            double kareler = 0;
            for (double[] satir : x) kareler += (satir[j] - ort) * (satir[j] - ort);
            double std = Math.sqrt(kareler / (n - 1));
            for (double[] satir : x) satir[j] = (satir[j] - ort) / std;
        }
        return new VeriSeti(veri.ozellikler(), x, veri.etiketler(), true);
    }

    @Override
    public PcaAnaliz.PcaSonuc pcaUygula(VeriSeti veri, int bilesenSayisi) {
        return PcaAnaliz.hesapla(veri, bilesenSayisi);
    }

    @Override
    public List<String> sonuclariGorsellestir(PcaAnaliz.PcaSonuc sonuc, String klasor) {
        try {
            Path k = Path.of(klasor);
            Files.createDirectories(k);
            return List.of(
                    Grafik.pcaSaclimGrafigi(sonuc, k.resolve("pca_2d.png")),
                    Grafik.aciklananVaryansGrafigi(sonuc, k.resolve("aciklanan_varyans.png")));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
