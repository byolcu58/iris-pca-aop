package irispca;

import java.util.List;

/**
 * Iris üzerinde yapılan tüm işlemlerin arayüzü.
 *
 * AOP açısından önemli nokta: bu arayüzdeki @Izle ile işaretli her metod bir
 * "join point"tir. AopProxy bu metodların çağrılmasını araya girerek yakalar.
 * Gerçek iş kodu IrisIslemleriImpl sınıfındadır ve içinde hiç log, süre ölçümü
 * veya try/catch yoktur.
 */
public interface IrisIslemleri {

    /** Veri setini CSV dosyasından yükler (önce diskte, yoksa resources içinde arar). */
    @Izle
    VeriSeti veriYukle(String dosya);

    /** Veri setinin neleri kapsadığını anlatan özet metni üretir. */
    @Izle
    String veriSetiniTanimla(VeriSeti veri);

    /** Ön işleme: eksik değerleri sütun ortalamasıyla doldurur ve z-skor standartlaştırması yapar. */
    @Izle
    VeriSeti onIsle(VeriSeti veri);

    /** PCA uygular ve veriyi bilesenSayisi boyuta indirger. */
    @Izle(temizVeri = true)
    PcaAnaliz.PcaSonuc pcaUygula(VeriSeti veri, int bilesenSayisi);

    /** Grafikleri PNG olarak kaydeder, oluşan dosyaların yollarını döndürür. */
    @Izle(esikMs = 2000)
    List<String> sonuclariGorsellestir(PcaAnaliz.PcaSonuc sonuc, String klasor);
}
