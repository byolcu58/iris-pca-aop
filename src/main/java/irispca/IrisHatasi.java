package irispca;

/**
 * Uygulamanın kendi hata sınıfı.
 * AopProxy, metodlarda oluşan her türlü hatayı (dosya bulunamadı, sayı okunamadı,
 * doğrulama hatası ...) bu sınıfa çevirir. Böylece Main tek bir hata türünü yakalar.
 */
public class IrisHatasi extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final boolean dogrulamaHatasi;

    public IrisHatasi(String mesaj, boolean dogrulamaHatasi) {
        super(mesaj);
        this.dogrulamaHatasi = dogrulamaHatasi;
    }

    public IrisHatasi(String mesaj, Throwable sebep) {
        super(mesaj, sebep);
        this.dogrulamaHatasi = false;
    }

    /** true: veri kuralı ihlali (beklenen hata), false: beklenmeyen hata. */
    public boolean isDogrulamaHatasi() {
        return dogrulamaHatasi;
    }
}
