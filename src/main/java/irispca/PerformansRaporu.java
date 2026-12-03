package irispca;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * AopProxy'nin topladığı performans metriklerini saklar ve raporlar.
 * Her metod için: çağrı sayısı, hata sayısı, toplam/ortalama/min/maks süre,
 * CPU süresi ve ayrılan bellek tutulur. Ayrıca hata türlerinin sayısı tutulur.
 */
public final class PerformansRaporu {

    /** Tek bir metodun birikmiş ölçümleri. */
    private static class Olcum {
        int cagri, hata;
        double toplamMs, minMs = Double.MAX_VALUE, maksMs, cpuMs, bellekKb;
    }

    private static final Map<String, Olcum> OLCUMLER = new LinkedHashMap<>();
    private static final Map<String, Integer> HATA_TURLERI = new TreeMap<>();

    private PerformansRaporu() {
    }

    public static synchronized void kaydet(String metod, double sureMs, double cpuMs, double bellekKb, boolean basarili) {
        Olcum o = OLCUMLER.computeIfAbsent(metod, k -> new Olcum());
        o.cagri++;
        if (!basarili) o.hata++;
        o.toplamMs += sureMs;
        o.minMs = Math.min(o.minMs, sureMs);
        o.maksMs = Math.max(o.maksMs, sureMs);
        o.cpuMs += cpuMs;
        o.bellekKb += bellekKb;
    }

    public static synchronized void hataKaydet(String hataTuru) {
        HATA_TURLERI.merge(hataTuru, 1, Integer::sum);
    }

    public static synchronized String rapor() {
        StringBuilder sb = new StringBuilder("\n==== PERFORMANS RAPORU ====\n");
        sb.append(String.format("%-24s %6s %5s %11s %10s %10s %10s %10s %12s %8s%n", "Metod", "Çağrı", "Hata",
                "Toplam ms", "Ort ms", "Min ms", "Maks ms", "CPU ms", "Bellek KB", "Başarı"));
        sb.append("-".repeat(115)).append("\n");
        double genelToplam = 0;
        for (Map.Entry<String, Olcum> e : OLCUMLER.entrySet()) {
            Olcum o = e.getValue();
            genelToplam += o.toplamMs;
            sb.append(String.format(Locale.ROOT, "%-24s %6d %5d %11.3f %10.3f %10.3f %10.3f %10.3f %12.1f %7.0f%%%n",
                    e.getKey(), o.cagri, o.hata, o.toplamMs, o.toplamMs / o.cagri, o.minMs, o.maksMs,
                    o.cpuMs, o.bellekKb, 100.0 * (o.cagri - o.hata) / o.cagri));
        }
        sb.append("-".repeat(115)).append("\n");
        sb.append(String.format(Locale.ROOT, "İzlenen metodların toplam süresi: %.3f ms%n", genelToplam));
        Runtime r = Runtime.getRuntime();
        sb.append(String.format(Locale.ROOT, "JVM bellek kullanımı: %.1f MB / %.1f MB%n",
                (r.totalMemory() - r.freeMemory()) / 1048576.0, r.totalMemory() / 1048576.0));
        sb.append("Yakalanan hata türleri: ").append(HATA_TURLERI.isEmpty() ? "yok" : HATA_TURLERI).append("\n");
        return sb.toString();
    }

    /** Ölçümleri Excel'de açılabilecek CSV dosyasına yazar. */
    public static synchronized void csvKaydet(Path dosya) throws IOException {
        StringBuilder sb = new StringBuilder("metod,cagri,hata,toplam_ms,ortalama_ms,min_ms,maks_ms,cpu_ms,bellek_kb\n");
        for (Map.Entry<String, Olcum> e : OLCUMLER.entrySet()) {
            Olcum o = e.getValue();
            sb.append(String.format(Locale.ROOT, "%s,%d,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.1f%n", e.getKey(), o.cagri,
                    o.hata, o.toplamMs, o.toplamMs / o.cagri, o.minMs, o.maksMs, o.cpuMs, o.bellekKb));
        }
        Files.createDirectories(dosya.toAbsolutePath().getParent());
        Files.writeString(dosya, sb.toString());
    }
}
