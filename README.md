# Iris Veri Seti Üzerinde PCA ve AOP ile İzleme

Bu proje, makine öğrenmesinde sıkça kullanılan **Iris veri seti** üzerinde **Temel Bileşenler Analizi (PCA)** uygular. Uygulama süreci **Aspect Oriented Programming (AOP)** yaklaşımıyla izlenir: zamanlama, veri doğrulama, loglama, hata yönetimi ve performans ölçümü iş kodunun içine yazılmaz, tek bir aspect sınıfından yönetilir.

Proje Java ile yazılmıştır. PCA, özdeğer hesabı, grafik çizimi ve AOP katmanı dahil hiçbir harici kütüphane kullanılmaz.

## Grup Üyeleri

| Ad Soyad | Öğrenci No |
|----------|------------|
| Ad Soyad 1 | 0000000000 |
| Ad Soyad 2 | 0000000000 |
| Ad Soyad 3 | 0000000000 |

## Proje Tanıtım Videosu

[YouTube bağlantısı](https://www.youtube.com/)

## İçindekiler

- [Özellikler](#özellikler)
- [Proje Yapısı](#proje-yapısı)
- [Kurulum ve Çalıştırma](#kurulum-ve-çalıştırma)
- [Iris Veri Seti](#iris-veri-seti)
- [PCA Nasıl Uygulandı?](#pca-nasıl-uygulandı)
- [AOP Nasıl Uygulandı?](#aop-nasıl-uygulandı)
- [Sonuçlar](#sonuçlar)
- [Log Yönetimi](#log-yönetimi)
- [Hata Yönetimi](#hata-yönetimi)
- [Performans Ölçümleri](#performans-ölçümleri)

## Özellikler

**Iris veri seti işlemleri**
- CSV dosyasından veri yükleme
- Veri setinin içeriğinin özetlenmesi (gözlem sayısı, özellikler, sınıflar, istatistikler)
- Ön işleme: eksik değerlerin doldurulması ve z-skor standartlaştırması
- PCA analizi (kovaryans matrisi + Jacobi özdeğer yöntemi)
- PCA sonuçlarının matematiksel doğruluk kontrolü
- Sonuçların PNG grafik olarak görselleştirilmesi

**AOP ile gerçekleştirilen işlemler**
- Metod çağrılarının süresinin ölçülmesi
- Veri doğrulama kontrolleri (ön koşul ve son koşul)
- İşlem adımlarının loglanması
- Merkezi hata yönetimi
- Performans metriklerinin toplanması ve raporlanması

## Proje Yapısı

```
iris-pca-aop/
├── pom.xml
├── README.md
├── docs/images/                    # README'deki grafikler
└── src/main/
    ├── resources/
    │   └── iris.csv                # Iris veri seti (150 satır)
    └── java/irispca/
        ├── Main.java               # Programın giriş noktası, akışı yönetir
        ├── Izle.java               # @Izle anotasyonu (pointcut)
        ├── AopProxy.java           # Aspect: zamanlama, doğrulama, log, hata, performans
        ├── IrisIslemleri.java      # İzlenen metodların arayüzü (join point'ler)
        ├── IrisIslemleriImpl.java  # İş mantığı: yükleme, özet, ön işleme, PCA, grafik
        ├── PcaAnaliz.java          # PCA algoritması ve doğruluk kontrolü
        ├── Grafik.java             # Java2D ile grafik çizimi
        ├── PerformansRaporu.java   # Performans metriklerinin saklanması ve raporu
        ├── VeriSeti.java           # Veri modeli
        └── IrisHatasi.java         # Uygulamaya özel hata sınıfı
```

## Kurulum ve Çalıştırma

**Gereksinimler:** Java 17 veya üzeri. Maven ile derlemek için Maven 3.6 veya üzeri.

### IntelliJ IDEA ile

1. Projeyi `File > Open` ile açın (`pom.xml` otomatik tanınır).
2. `src/main/java/irispca/Main.java` dosyasını açıp **Run** tuşuna basın.
3. Hata yönetimi demosunu görmek için `Run > Edit Configurations > Program arguments` alanına `--hata-demo` yazın.

### Maven ile

```bash
mvn package
java -jar target/iris-pca-aop.jar
java -jar target/iris-pca-aop.jar --hata-demo
```

Program çalıştıktan sonra şu dosyalar oluşur:

| Dosya | İçerik |
|-------|--------|
| `cikti/pca_2d.png` | PC1 - PC2 saçılım grafiği |
| `cikti/aciklanan_varyans.png` | Scree grafiği |
| `cikti/performans.csv` | Metod bazında performans ölçümleri |
| `logs/uygulama0.log` | Tüm loglar |
| `logs/hatalar0.log` | Sadece uyarı ve hata logları |

> Windows konsolunda Türkçe karakterler bozuk görünürse programı `-Dstdout.encoding=UTF-8` parametresiyle çalıştırın. Log dosyaları her zaman UTF-8 olarak yazılır.

## Iris Veri Seti

Iris veri seti, R. A. Fisher tarafından 1936'da yayımlanan ve üç farklı süsen (iris) türüne ait çiçek ölçümlerini içeren bir veri setidir.

| Özellik | Açıklama | Birim |
|---------|----------|-------|
| `sepal_length` | Çanak yaprak uzunluğu | cm |
| `sepal_width` | Çanak yaprak genişliği | cm |
| `petal_length` | Taç yaprak uzunluğu | cm |
| `petal_width` | Taç yaprak genişliği | cm |
| `species` | Tür: setosa, versicolor, virginica | sınıf |

- Toplam **150 gözlem** vardır, her türden 50 örnek bulunur.
- Veri setinde **eksik değer yoktur**.
- 4 sayısal özellik + 1 sınıf etiketi içerir.

Programın ürettiği özet:

```
Özellik            Min    Maks      Ort      Std
sepal_length      4.30    7.90    5.843    0.828
sepal_width       2.00    4.40    3.057    0.436
petal_length      1.00    6.90    3.758    1.765
petal_width       0.10    2.50    1.199    0.762
```

## PCA Nasıl Uygulandı?

**Temel Bileşenler Analizi (PCA)**, çok boyutlu bir veriyi, içindeki bilginin (varyansın) mümkün olduğunca büyük kısmını koruyarak daha az boyuta indirgeyen bir yöntemdir. Bu projede 4 boyutlu Iris verisi 2 boyuta indirgenmiştir.

PCA, `PcaAnaliz.java` dosyasında hazır kütüphane kullanılmadan adım adım uygulanmıştır:

1. **Standartlaştırma:** Her özellik `z = (x - ortalama) / standart sapma` ile ölçeklenir. Böylece değeri büyük olan özellikler sonuca baskın çıkmaz.
2. **Merkezleme:** Her sütundan ortalaması çıkarılır.
3. **Kovaryans matrisi:** `C = Xᵀ · X / (n - 1)` ile 4x4 boyutlu matris hesaplanır.
4. **Özdeğer ve özvektörler:** Simetrik matrisler için kararlı bir yöntem olan **Jacobi yöntemi** ile bulunur.
5. **Sıralama:** Özdeğerler büyükten küçüğe sıralanır. Her özdeğer, ilgili bileşenin taşıdığı varyanstır.
6. **Açıklanan varyans oranı:** `özdeğer / özdeğerlerin toplamı`
7. **Projeksiyon:** Veri, ilk k özvektör ile çarpılarak yeni eksenlere yansıtılır: `Skor = X · V_k`

### Doğruluk Kontrolü

Program, PCA'nın matematiksel olarak doğru olduğunu her çalıştığında kendisi kontrol eder:

```
[GEÇTİ] C·v = λ·v (özdeğer denklemi)           en büyük sapma = 4.44e-16
[GEÇTİ] Özvektörler ortonormal (Vᵀ·V = I)      en büyük sapma = 4.44e-16
[GEÇTİ] Özdeğer toplamı = toplam varyans       en büyük sapma = 0.00e+00
```

Sonuçlar ayrıca Python'daki **scikit-learn** kütüphanesinin sonuçlarıyla karşılaştırılmış ve açıklanan varyans oranlarının birebir aynı olduğu görülmüştür:

| Bileşen | Bu proje | scikit-learn |
|---------|----------|--------------|
| PC1 | %72.96 | %72.96 |
| PC2 | %22.85 | %22.85 |
| PC3 | %3.67 | %3.67 |
| PC4 | %0.52 | %0.52 |

> Not: Özdeğerlerin kendisi scikit-learn'den biraz farklı görünebilir (2.918 ve 2.938). Bunun sebebi, scikit-learn'ün `StandardScaler` sınıfının standart sapmayı `n`, bu projenin ise `n - 1` ile hesaplamasıdır. Oranlar bu farktan etkilenmez.

## AOP Nasıl Uygulandı?

**Aspect Oriented Programming (AOP)**, programın birçok yerinde tekrar eden işleri (loglama, süre ölçümü, hata yakalama gibi) iş kodundan ayırıp tek bir yerde toplamayı sağlayan bir programlama yaklaşımıdır. Bu tekrar eden işlere **kesişen ilgiler (cross-cutting concerns)** denir.

AOP kullanılmasaydı her metodun içine log, süre ölçümü ve try/catch kodu yazılması gerekirdi. Bu projede `IrisIslemleriImpl` sınıfında bunların hiçbiri yoktur; hepsi `AopProxy` sınıfında toplanmıştır.

### Kullanılan AOP Kavramları

| Kavram | Projedeki karşılığı |
|--------|---------------------|
| **Aspect** | `AopProxy` sınıfı |
| **Join Point** | `IrisIslemleri` arayüzündeki metod çağrıları |
| **Pointcut** | `@Izle` anotasyonu ile işaretlenen metodlar |
| **Advice (Around)** | `AopProxy.invoke()` metodu, çağrının öncesinde ve sonrasında çalışır |
| **Weaving** | `AopProxy.olustur()` metodu, gerçek nesneyi proxy ile sarar |

### Çalışma Mantığı

AOP, Java'nın **Dynamic Proxy** özelliği ile uygulanmıştır. Spring AOP de arka planda aynı mekanizmayı kullanır.

```java
// Gerçek nesne yerine proxy kullanılır
IrisIslemleri iris = AopProxy.olustur(new IrisIslemleriImpl(), IrisIslemleri.class);

// Bu çağrı önce AopProxy.invoke() metoduna gider
iris.pcaUygula(veri, 2);
```

```
Main ──> Proxy ──> AopProxy.invoke() ──> IrisIslemleriImpl.pcaUygula()
                     │
                     ├─ 1) Giriş logu
                     ├─ 2) Parametre doğrulama (ön koşul)
                     ├─ 3) Süre / CPU / bellek ölçümünü başlat
                     ├─    Gerçek metodu çağır
                     ├─ 2) Sonuç doğrulama (son koşul)
                     ├─ 1) Çıkış logu
                     ├─ 5) Hata olursa: yakala, logla, IrisHatasi'na çevir
                     └─ 3-4) Süreyi logla, performans metriğini kaydet (finally)
```

İzlenecek metodlar arayüzde `@Izle` anotasyonu ile seçilir:

```java
@Izle(temizVeri = true)          // gelen veride eksik değer olmamalı
PcaAnaliz.PcaSonuc pcaUygula(VeriSeti veri, int bilesenSayisi);

@Izle(esikMs = 2000)             // 2 saniyeden uzun sürerse uyarı ver
List<String> sonuclariGorsellestir(PcaAnaliz.PcaSonuc sonuc, String klasor);
```

### Veri Doğrulama Kuralları

| Kontrol | Ne zaman? | Kural |
|---------|-----------|-------|
| Boş parametre | Metod öncesi | Parametre `null` veya boş metin olamaz |
| Gözlem sayısı | Metod öncesi | En az 2 satır olmalı |
| Ölçüm aralığı | Metod öncesi | Ham veride `0 < x ≤ 100 cm` olmalı |
| Eksik değer | Metod öncesi | `@Izle(temizVeri = true)` ise NaN olamaz |
| Bileşen sayısı | Metod öncesi | 1 ile özellik sayısı arasında olmalı |
| Standartlaştırma | Metod sonrası | Her sütunun ortalaması 0, standart sapması 1 olmalı |
| PCA sonucu | Metod sonrası | Özdeğerler negatif olmamalı ve sıralı olmalı, oranların toplamı 1 olmalı |

## Sonuçlar

| Bileşen | Özdeğer | Açıklanan Varyans | Kümülatif |
|---------|---------|-------------------|-----------|
| PC1 | 2.9185 | %72.96 | %72.96 |
| PC2 | 0.9140 | %22.85 | %95.81 |
| PC3 | 0.1468 | %3.67 | %99.48 |
| PC4 | 0.0207 | %0.52 | %100.00 |

İlk iki bileşen toplam bilginin **%95.81'ini** korur. Yani 4 boyutlu veri, çok az bilgi kaybıyla 2 boyutta gösterilebilir.

### PCA Saçılım Grafiği

![PCA 2D](docs/images/pca_2d.png)

**Setosa** türü diğer iki türden açıkça ayrılmıştır. **Versicolor** ve **virginica** birbirine daha yakındır ve kısmen iç içe geçmiştir. PC1 ekseni türleri ayırmada en etkili eksendir.

### Açıklanan Varyans (Scree) Grafiği

![Scree](docs/images/aciklanan_varyans.png)

### Özvektörlerin Yorumu

| Özellik | PC1 | PC2 |
|---------|-----|-----|
| sepal_length | 0.521 | 0.377 |
| sepal_width | -0.269 | **0.923** |
| petal_length | **0.580** | 0.025 |
| petal_width | **0.565** | 0.067 |

- **PC1** ağırlıklı olarak taç yaprak (petal) ölçülerinden oluşur. Çiçeğin genel büyüklüğünü temsil eder.
- **PC2** büyük ölçüde çanak yaprak genişliğinden (`sepal_width`) oluşur.

## Log Yönetimi

Loglama Java'nın kendi `java.util.logging` kütüphanesi ile yapılır ve üç farklı hedefe yazılır:

| Hedef | Seviye | Stack trace | Amaç |
|-------|--------|-------------|------|
| Konsol | INFO ve üstü | Hayır | Akışı canlı izlemek |
| `logs/uygulama0.log` | Tüm seviyeler | Evet | Ayrıntılı kayıt |
| `logs/hatalar0.log` | WARNING ve SEVERE | Evet | Sadece hataları takip etmek |

- Log dosyaları 5 MB (hata logu 1 MB) dolunca yeni dosyaya geçilir ve en fazla 3 dosya saklanır (**log rotation**).
- Dosyalar UTF-8 kodlamasıyla yazılır.

Örnek log çıktısı:

```
2026-11-30 19:22:34.925 | INFO    | --> pcaUygula(VeriSeti[150x4, standart, eksik=0], 2) başladı
2026-11-30 19:22:34.932 | INFO    | [DOĞRULAMA] pcaUygula sonucu kontrol edildi: geçerli
2026-11-30 19:22:34.932 | INFO    | <-- pcaUygula tamamlandı, sonuç: PcaSonuc[k=2, açıklanan varyans=%95.81]
2026-11-30 19:22:34.933 | INFO    | [SÜRE] pcaUygula 6.689 ms
```

## Hata Yönetimi

Tüm hatalar `AopProxy` içinde merkezi olarak yakalanır ve iki gruba ayrılır:

- **Beklenen hatalar (doğrulama hataları):** Örneğin geçersiz bileşen sayısı. Kısa bir mesajla loglanır.
- **Beklenmeyen hatalar:** Örneğin dosyanın bulunamaması. Stack trace ile birlikte log dosyasına yazılır.

Her iki durumda da hata, uygulamaya özel `IrisHatasi` sınıfına çevrilir. Böylece program çökmez, anlaşılır bir mesaj gösterilir. Hata türleri sayılarak performans raporuna eklenir.

`--hata-demo` parametresiyle çalıştırıldığında şu senaryolar denenir:

| Senaryo | Sonuç |
|---------|-------|
| Olmayan dosya yükleme | `IOException` yakalanır, `IrisHatasi`'na çevrilir |
| Bileşen sayısı = 7 | Doğrulama hatası: 1 ile 4 arasında olmalı |
| Eksik değerli veriyle PCA | Doğrulama hatası: önce ön işleme yapılmalı |
| Eksik veri → ön işleme → PCA | Başarılı (eksik değerler ortalama ile doldurulur) |
| Negatif ölçüm değeri | Doğrulama hatası: ölçüm geçersiz |

## Performans Ölçümleri

Her izlenen metod için şu metrikler toplanır ve program sonunda raporlanır:

| Metrik | Açıklama |
|--------|----------|
| Çağrı / Hata | Metodun kaç kez çağrıldığı ve kaçında hata oluştuğu |
| Toplam / Ort / Min / Maks | Çalışma süreleri (ms), `System.nanoTime()` ile ölçülür |
| CPU ms | Metodun işlemcide geçirdiği süre |
| Bellek KB | Metod çalışırken ayrılan bellek miktarı |
| Başarı | Başarılı çağrıların yüzdesi |

Örnek rapor (`--hata-demo` ile):

```
Metod                     Çağrı  Hata   Toplam ms     Ort ms     Min ms    Maks ms     CPU ms    Bellek KB   Başarı
veriYukle                     3     1      53.307     17.769      3.431     41.620     34.300        987.4      67%
veriSetiniTanimla             1     0       2.919      2.919      2.919      2.919      3.261         54.7     100%
onIsle                        4     1       5.579      1.395      1.039      1.709      6.954        159.9      75%
pcaUygula                     4     2      14.246      3.562      1.030      6.689     15.317        542.1      50%
sonuclariGorsellestir         1     0     475.278    475.278    475.278    475.278    339.245       8235.8     100%
```

Ölçümler ayrıca Excel'de açılabilen `cikti/performans.csv` dosyasına kaydedilir.

## Kullanılan Teknolojiler

- Java 17
- Maven
- `java.lang.reflect.Proxy` (AOP)
- `java.util.logging` (loglama)
- `java.awt` / `javax.imageio` (grafik)
- `java.lang.management` (CPU ve bellek ölçümü)

## Kaynaklar

- Fisher, R. A. (1936). *The use of multiple measurements in taxonomic problems.* Annals of Eugenics, 7(2), 179-188.
- [UCI Machine Learning Repository - Iris Data Set](https://archive.ics.uci.edu/dataset/53/iris)
- [Spring Framework Documentation - Aspect Oriented Programming](https://docs.spring.io/spring-framework/reference/core/aop.html)
- Jolliffe, I. T. (2002). *Principal Component Analysis.* Springer.
