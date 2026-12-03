package irispca;

import java.nio.file.Path;
import java.util.List;

/**
 * Programın giriş noktası.
 *
 * Çalıştırma:
 *   java -jar iris-pca-aop.jar               -> normal akış
 *   java -jar iris-pca-aop.jar --hata-demo   -> normal akış + hata yönetimi gösterimi
 */
public class Main {

    public static void main(String[] args) throws Exception {
        AopProxy.loglamayiBaslat("logs");

        // Gerçek nesne yerine AOP proxy'si kullanılır. Tüm çağrılar AopProxy'den geçer.
        IrisIslemleri iris = AopProxy.olustur(new IrisIslemleriImpl(), IrisIslemleri.class);

        try {
            // 1) Veri setinin yüklenmesi
            VeriSeti hamVeri = iris.veriYukle("iris.csv");

            // 2) Veri setinin hangi verileri kapsadığı
            System.out.println(iris.veriSetiniTanimla(hamVeri));

            // 3) Ön işleme (eksik değer doldurma + standartlaştırma)
            VeriSeti temizVeri = iris.onIsle(hamVeri);

            // 4) PCA analizi: 4 özellik -> 2 bileşen
            PcaAnaliz.PcaSonuc sonuc = iris.pcaUygula(temizVeri, 2);
            System.out.println(sonuc.rapor());
            System.out.println(PcaAnaliz.dogrulukKontrolu(temizVeri, sonuc));

            // 5) Sonuçların görselleştirilmesi
            List<String> grafikler = iris.sonuclariGorsellestir(sonuc, "cikti");
            System.out.println("Grafikler kaydedildi: " + grafikler + "\n");

        } catch (IrisHatasi e) {
            System.out.println("İŞLEM DURDURULDU: " + e.getMessage());
        }

        if (List.of(args).contains("--hata-demo")) {
            hataDemosu(iris);
        }

        // 6) Performans raporu
        System.out.println(PerformansRaporu.rapor());
        PerformansRaporu.csvKaydet(Path.of("cikti", "performans.csv"));
        System.out.println("Performans ölçümleri: cikti/performans.csv");
        System.out.println("Log dosyaları       : logs/uygulama0.log, logs/hatalar0.log");
    }

    /** Hata yönetimini göstermek için bilerek hatalı çağrılar yapar. Program çökmez. */
    private static void hataDemosu(IrisIslemleri iris) {
        System.out.println("\n==== HATA YÖNETİMİ DEMOSU ====");
        String[] ozellikler = {"sepal_length", "sepal_width", "petal_length", "petal_width"};
        String[] etiketler = {"setosa", "versicolor", "virginica"};

        // a) Olmayan dosya -> beklenmeyen hata (IOException), AOP yakalar ve IrisHatasi'na çevirir
        dene("Olmayan dosya", () -> iris.veriYukle("olmayan_dosya.csv"));

        // b) Geçersiz bileşen sayısı -> doğrulama hatası
        dene("Bileşen sayısı = 7", () -> iris.pcaUygula(iris.onIsle(iris.veriYukle("iris.csv")), 7));

        // c) Eksik değerli veri doğrudan PCA'ya verilirse -> doğrulama hatası
        VeriSeti eksikli = new VeriSeti(ozellikler, new double[][]{
                {5.1, 3.5, Double.NaN, 0.2}, {7.0, 3.2, 4.7, 1.4}, {6.3, Double.NaN, 6.0, 2.5}}, etiketler, false);
        dene("Eksik değerli veri ile PCA", () -> iris.pcaUygula(eksikli, 2));

        // d) Aynı veri önce ön işlemeden geçerse sorun çözülür
        dene("Eksik veri -> ön işleme -> PCA", () -> iris.pcaUygula(iris.onIsle(eksikli), 2));

        // e) Fiziksel olarak imkansız ölçüm (negatif uzunluk) -> doğrulama hatası
        VeriSeti negatif = new VeriSeti(ozellikler, new double[][]{
                {5.1, 3.5, 1.4, 0.2}, {-7.0, 3.2, 4.7, 1.4}}, new String[]{"setosa", "versicolor"}, false);
        dene("Negatif ölçüm", () -> iris.onIsle(negatif));
        System.out.println();
    }

    private static void dene(String senaryo, Runnable islem) {
        try {
            islem.run();
            System.out.println("[DEMO] " + senaryo + " -> başarılı");
        } catch (IrisHatasi e) {
            System.out.println("[DEMO] " + senaryo + " -> yakalandı: " + e.getMessage());
        }
    }
}
