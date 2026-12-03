package irispca;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.management.ManagementFactory;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.StreamHandler;

/**
 * AOP'nin kalbi: "Aspect" sınıfı.
 *
 * Java'nın Dynamic Proxy özelliği ile gerçek nesnenin (IrisIslemleriImpl) önüne
 * bir vekil (proxy) koyar. Main, proxy'nin metodunu çağırdığında aslında
 * {@link #invoke} çalışır. Burada @Izle ile işaretli metodların ETRAFINDA
 * (around advice) şu 5 işlem yapılır:
 *
 * <pre>
 *  1) LOGLAMA         : metoda giriş / çıkış / hata loglanır
 *  2) VERİ DOĞRULAMA  : parametreler (ön koşul) ve sonuç (son koşul) kontrol edilir
 *  3) ZAMANLAMA       : metodun süresi nanosaniye hassasiyetle ölçülür
 *  4) PERFORMANS      : süre, CPU süresi ve ayrılan bellek PerformansRaporu'na yazılır
 *  5) HATA YÖNETİMİ   : her türlü hata yakalanır, loglanır, IrisHatasi'na çevrilir
 * </pre>
 *
 * Spring AOP de arka planda aynı mekanizmayı (JDK Dynamic Proxy) kullanır.
 */
public class AopProxy implements InvocationHandler {

    private static final Logger LOG = Logger.getLogger("AOP");
    private final Object hedef;

    private AopProxy(Object hedef) {
        this.hedef = hedef;
    }

    /** "Weaving" (örme): gerçek nesneyi aspect ile saran proxy nesnesini üretir. */
    @SuppressWarnings("unchecked")
    public static <T> T olustur(T hedef, Class<T> arayuz) {
        return (T) Proxy.newProxyInstance(arayuz.getClassLoader(), new Class<?>[]{arayuz}, new AopProxy(hedef));
    }

    @Override
    public Object invoke(Object proxy, Method metod, Object[] args) throws Throwable {
        Izle izle = metod.getAnnotation(Izle.class);
        if (izle == null) {                       // pointcut'a uymayan metod: araya girme
            return metod.invoke(hedef, args);
        }
        String ad = metod.getName();
        Object[] parametreler = args == null ? new Object[0] : args;

        // ---- 1) LOGLAMA: giriş ----
        LOG.info("--> " + ad + "(" + ozetle(parametreler) + ") başladı");

        // ---- 3-4) ZAMANLAMA ve PERFORMANS: ölçüm başlangıcı ----
        long baslangic = System.nanoTime();
        long cpuBaslangic = cpuZamani();
        long bellekBaslangic = ayrilanBellek();
        boolean basarili = false;
        try {
            // ---- 2) VERİ DOĞRULAMA: ön koşul ----
            parametreleriDogrula(ad, parametreler, izle);

            Object sonuc = gercekMetoduCagir(metod, parametreler);

            // ---- 2) VERİ DOĞRULAMA: son koşul ----
            sonucuDogrula(ad, sonuc);

            // ---- 1) LOGLAMA: başarılı çıkış ----
            LOG.info("<-- " + ad + " tamamlandı, sonuç: " + ozetle(sonuc));
            basarili = true;
            return sonuc;

        } catch (Throwable hata) {
            // ---- 5) HATA YÖNETİMİ ----
            throw hatayiYonet(ad, parametreler, hata);

        } finally {
            // ---- 3) ZAMANLAMA: süreyi logla (hata olsa bile çalışır) ----
            double sureMs = (System.nanoTime() - baslangic) / 1e6;
            Level seviye = sureMs > izle.esikMs() ? Level.WARNING : Level.INFO;
            LOG.log(seviye, String.format(Locale.ROOT, "[SÜRE] %s %.3f ms%s", ad, sureMs,
                    sureMs > izle.esikMs() ? " (YAVAŞ! eşik: " + izle.esikMs() + " ms)" : ""));

            // ---- 4) PERFORMANS METRİKLERİ ----
            double cpuMs = (cpuZamani() - cpuBaslangic) / 1e6;
            double bellekKb = (ayrilanBellek() - bellekBaslangic) / 1024.0;
            PerformansRaporu.kaydet(ad, sureMs, cpuMs, bellekKb, basarili);
            LOG.fine(String.format(Locale.ROOT, "[PERFORMANS] %s cpu=%.3f ms, bellek=%.1f KB", ad, cpuMs, bellekKb));
        }
    }

    private Object gercekMetoduCagir(Method metod, Object[] parametreler) throws Throwable {
        try {
            return metod.invoke(hedef, parametreler);
        } catch (InvocationTargetException e) {
            throw e.getCause(); // reflection'ın sardığı asıl hatayı çıkar
        }
    }

    // =====================================================================
    //  HATA YÖNETİMİ
    // =====================================================================

    private IrisHatasi hatayiYonet(String ad, Object[] parametreler, Throwable hata) {
        PerformansRaporu.hataKaydet(hata.getClass().getSimpleName());
        if (hata instanceof IrisHatasi h && h.isDogrulamaHatasi()) {
            // Beklenen hata: kural ihlali. Stack trace gerekmez.
            LOG.severe("[HATA] " + ad + " | doğrulama hatası | " + h.getMessage());
            return h;
        }
        // Beklenmeyen hata: tüm detaylar (stack trace) log dosyasına yazılır.
        LOG.log(Level.SEVERE, "[HATA] " + ad + " | " + hata.getClass().getSimpleName() + " | "
                + hata.getMessage() + " | parametreler: " + ozetle(parametreler), hata);
        return new IrisHatasi(ad + " başarısız: " + hata.getClass().getSimpleName() + " - " + hata.getMessage(), hata);
    }

    // =====================================================================
    //  VERİ DOĞRULAMA
    // =====================================================================

    private void parametreleriDogrula(String ad, Object[] parametreler, Izle izle) {
        List<String> ihlaller = new ArrayList<>();
        VeriSeti veri = null;
        for (Object p : parametreler) {
            if (p == null) ihlaller.add("parametre null olamaz");
            if (p instanceof String s && s.isBlank()) ihlaller.add("metin parametre boş olamaz");
            if (p instanceof VeriSeti v) {
                veri = v;
                ihlaller.addAll(veriSetiKurallari(v, izle.temizVeri()));
            }
        }
        // PCA bileşen sayısı 1 ile özellik sayısı arasında olmalı
        for (Object p : parametreler) {
            if (p instanceof Integer k && veri != null && (k < 1 || k > veri.sutunSayisi())) {
                ihlaller.add("bileşen sayısı 1 ile " + veri.sutunSayisi() + " arasında olmalı, verilen: " + k);
            }
        }
        if (!ihlaller.isEmpty()) {
            LOG.warning("[DOĞRULAMA] " + ad + " parametreleri geçersiz: " + ihlaller);
            throw new IrisHatasi(ad + " parametre doğrulaması başarısız: " + ihlaller, true);
        }
        LOG.fine("[DOĞRULAMA] " + ad + " parametreleri geçerli");
    }

    private void sonucuDogrula(String ad, Object sonuc) {
        List<String> ihlaller = new ArrayList<>();
        if (sonuc instanceof VeriSeti v) {
            ihlaller.addAll(veriSetiKurallari(v, v.standart()));
            if (v.standart()) {
                // Standartlaştırma sonrası her sütunun ortalaması 0, std'si 1 olmalı
                for (int j = 0; j < v.sutunSayisi(); j++) {
                    double ort = 0, kare = 0;
                    for (double[] s : v.degerler()) ort += s[j] / v.satirSayisi();
                    for (double[] s : v.degerler()) kare += (s[j] - ort) * (s[j] - ort);
                    double std = Math.sqrt(kare / (v.satirSayisi() - 1));
                    if (Math.abs(ort) > 1e-9 || Math.abs(std - 1) > 1e-9) {
                        ihlaller.add(v.ozellikler()[j] + " standartlaştırılamadı (ort=" + ort + ", std=" + std + ")");
                    }
                }
            }
        }
        if (sonuc instanceof PcaAnaliz.PcaSonuc s) {
            double toplam = 0;
            for (int j = 0; j < s.ozdegerler().length; j++) {
                toplam += s.aciklananOran()[j];
                if (s.ozdegerler()[j] < -1e-10) ihlaller.add("negatif özdeğer: " + s.ozdegerler()[j]);
                if (j > 0 && s.ozdegerler()[j] > s.ozdegerler()[j - 1]) ihlaller.add("özdeğerler sıralı değil");
            }
            if (Math.abs(toplam - 1) > 1e-9) ihlaller.add("açıklanan varyans oranlarının toplamı 1 değil: " + toplam);
        }
        if (!ihlaller.isEmpty()) {
            LOG.warning("[DOĞRULAMA] " + ad + " sonucu geçersiz: " + ihlaller);
            throw new IrisHatasi(ad + " sonuç doğrulaması başarısız: " + ihlaller, true);
        }
        if (sonuc instanceof VeriSeti || sonuc instanceof PcaAnaliz.PcaSonuc) {
            LOG.info("[DOĞRULAMA] " + ad + " sonucu kontrol edildi: geçerli");
        }
    }

    /** Veri seti kuralları. Iris ölçümleri cm cinsindendir: 0 < x <= 100 olmalı. */
    private List<String> veriSetiKurallari(VeriSeti v, boolean eksikOlmamali) {
        List<String> ihlaller = new ArrayList<>();
        if (v.satirSayisi() < 2) ihlaller.add("en az 2 gözlem gerekli");
        if (v.etiketler().length != v.satirSayisi()) ihlaller.add("etiket sayısı satır sayısına eşit değil");
        int eksik = 0, aralikDisi = 0, hataliSatir = 0;
        for (int i = 0; i < v.satirSayisi(); i++) {
            if (v.degerler()[i].length != v.sutunSayisi()) {
                hataliSatir++;
                continue;
            }
            for (double x : v.degerler()[i]) {
                if (Double.isNaN(x)) eksik++;
                else if (!v.standart() && (x <= 0 || x > 100)) aralikDisi++;
            }
        }
        if (hataliSatir > 0) ihlaller.add(hataliSatir + " satırın sütun sayısı hatalı");
        if (eksikOlmamali && eksik > 0) ihlaller.add(eksik + " hücrede eksik değer (NaN) var, önce ön işleme yapın");
        if (aralikDisi > 0) ihlaller.add(aralikDisi + " ölçüm geçersiz (0 < x <= 100 cm olmalı)");
        return ihlaller;
    }

    // =====================================================================
    //  YARDIMCI METODLAR
    // =====================================================================

    private static long cpuZamani() {
        return ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
    }

    /** Bu thread'in program başından beri ayırdığı toplam bellek (byte). */
    private static long ayrilanBellek() {
        if (ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean bean) {
            return bean.getCurrentThreadAllocatedBytes();
        }
        return 0;
    }

    /** Parametre / sonuçları logda kısa göstermek için. */
    private static String ozetle(Object o) {
        if (o instanceof Object[] dizi) {
            return String.join(", ", Arrays.stream(dizi).map(AopProxy::ozetle).toList());
        }
        if (o instanceof String s) {
            String tekSatir = s.strip().replace("\n", " ");
            return "\"" + (tekSatir.length() > 50 ? tekSatir.substring(0, 47) + "..." : tekSatir) + "\"";
        }
        return String.valueOf(o);
    }

    // =====================================================================
    //  LOG YÖNETİMİ
    // =====================================================================

    /**
     * Log ayarları:
     *  - Konsol            : INFO ve üstü, kısa format
     *  - logs/uygulama.log : tüm seviyeler + stack trace (5 MB dolunca yeni dosyaya geçer, 3 dosya tutulur)
     *  - logs/hatalar.log  : sadece WARNING ve SEVERE (hataları ayrı takip etmek için)
     */
    public static void loglamayiBaslat(String klasor) throws IOException {
        Files.createDirectories(Path.of(klasor));
        LogManager.getLogManager().reset();
        Logger kok = Logger.getLogger("");
        kok.setLevel(Level.ALL);

        // Konsol: System.out'a yazar (System.out.println çıktılarıyla aynı sırada görünsün diye)
        StreamHandler konsol = new StreamHandler(System.out, new LogFormati(false)) {
            @Override
            public synchronized void publish(LogRecord kayit) {
                super.publish(kayit);
                flush();
            }
        };
        konsol.setLevel(Level.INFO);
        konsol.setFormatter(new LogFormati(false));

        FileHandler uygulama = new FileHandler(klasor + "/uygulama%g.log", 5 * 1024 * 1024, 3, true);
        uygulama.setLevel(Level.ALL);
        uygulama.setEncoding("UTF-8");
        uygulama.setFormatter(new LogFormati(true));

        FileHandler hatalar = new FileHandler(klasor + "/hatalar%g.log", 1024 * 1024, 3, true);
        hatalar.setLevel(Level.WARNING);
        hatalar.setEncoding("UTF-8");
        hatalar.setFormatter(new LogFormati(true));

        kok.addHandler(konsol);
        kok.addHandler(uygulama);
        kok.addHandler(hatalar);
    }

    /** Örnek satır: 2026-11-30 19:45:01.123 | INFO    | --> pcaUygula(...) başladı */
    private static class LogFormati extends Formatter {
        private final boolean stackTraceYaz;

        LogFormati(boolean stackTraceYaz) {
            this.stackTraceYaz = stackTraceYaz;
        }

        @Override
        public String format(LogRecord kayit) {
            String satir = String.format("%1$tF %1$tT.%1$tL | %2$-7s | %3$s%n",
                    kayit.getMillis(), kayit.getLevel().getName(), formatMessage(kayit));
            if (stackTraceYaz && kayit.getThrown() != null) {
                StringWriter sw = new StringWriter();
                kayit.getThrown().printStackTrace(new PrintWriter(sw));
                satir += sw;
            }
            return satir;
        }
    }
}
