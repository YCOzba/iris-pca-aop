# Iris Veri Seti Üzerinde PCA ve AOP ile İzleme, Loglama ve Performans Analizi

![Java](https://img.shields.io/badge/Java-17%2B-ED8B00?logo=openjdk&logoColor=white)
![Dependencies](https://img.shields.io/badge/bağımlılık-yok-success)
![Tests](https://img.shields.io/badge/tests-43%20passed-brightgreen)
![License](https://img.shields.io/badge/license-MIT-blue)

Bu proje, makine öğrenmesinde sıkça kullanılan **Iris veri seti** üzerinde **Temel Bileşenler Analizi (PCA)** uygular ve bu sürecin tamamını **Aspect Oriented Programming (AOP)** yaklaşımıyla izler. Metod çağrılarının zamanlanması, veri doğrulama, işlem adımlarının loglanması, hata yönetimi ve performans metriklerinin toplanması iş kodunun içine tek satır eklenmeden, **aspect**'ler aracılığıyla dışarıdan sağlanır.

Proje **saf Java** ile yazılmıştır; harici kütüphane gerektirmez. PCA matematiği, AOP çatısı (JDK Dynamic Proxy), loglama (`java.util.logging`), grafikler (Java2D) ve testler sıfırdan yazılmıştır.

> **Grup Üyeleri**
>
> | Ad Soyad | Öğrenci No |
> |---|---|
> | Mehmet Akif GÖK | 1250505047 |
> | Yağız Çınar ÖZBAKIR | 1250505057 |
>
> **Ders:** Nesneye Yönelik Programlama &nbsp;•&nbsp; **Video:** _YouTube bağlantısı eklenecek_

---

## İçindekiler

- [Öne Çıkanlar](#öne-çıkanlar)
- [Kurulum ve Çalıştırma](#kurulum-ve-çalıştırma)
- [Proje Yapısı](#proje-yapısı)
- [Nesneye Yönelik Tasarım](#nesneye-yönelik-tasarım)
- [Iris Veri Seti](#iris-veri-seti)
- [PCA Uygulaması](#pca-uygulaması)
- [AOP Mimarisi](#aop-mimarisi)
- [Log Yönetimi](#log-yönetimi)
- [Hata Yönetimi](#hata-yönetimi)
- [Performans Ölçümleri](#performans-ölçümleri)
- [Sonuçlar ve Görseller](#sonuçlar-ve-görseller)
- [Testler](#testler)
- [Kaynaklar](#kaynaklar)

---

## Öne Çıkanlar

- **Sıfırdan PCA:** Kovaryans matrisi ve Jacobi özdeğer yöntemiyle yazıldı; sonuçlar scikit-learn değerleriyle **birebir aynı** (özdeğerler, bileşenler, izdüşüm).
- **Kendi AOP çatımız:** `JoinPoint`, `Pointcut`, `Aspect` ve `AspectWeaver` kavramları AspectJ / Spring AOP'ye benzer şekilde, **JDK Dynamic Proxy** ile uygulandı; `before`, `afterReturning`, `afterThrowing`, `after` ve `around` advice türleri desteklenir.
- **5 aspect:** Hata Yönetimi, Loglama, Performans, Zamanlama ve Doğrulama.
- **Bildirimsel doğrulama:** 46 ön koşul / son koşul kuralı tek bir yapılandırma sınıfında (`ValidationRules`) tanımlıdır.
- **Anotasyonlar:** `@Retry` ve `@Fallback` ile yeniden deneme ve yedek plan, Spring Retry'daki gibi bildirimsel olarak tanımlanır.
- **Çok kanallı loglama:** Renkli konsol, dönen (rotating) metin log'u, ayrı hata log'u ve JSON Lines formatında yapılandırılmış log.
- **Detaylı performans raporu:** Çağrı sayısı, ortalama / medyan / std / min / maks / p95 süre, CPU süresi, ayrılan bellek ve hata sayısı; JSON, CSV ve grafik olarak dışa aktarılır. AOP'nin kendi ek yükü de ayrıca ölçülür.
- **43 birim testi**, harici kütüphane olmadan kendi `TestRunner`'ımızla.

## Kurulum ve Çalıştırma

Gereksinim: **JDK 17 veya üzeri** (başka hiçbir şey gerekmez).

```bash
git clone https://github.com/YCOzba/iris-pca-aop.git
cd iris-pca-aop
```

| İşlem | Windows | Linux / macOS |
|---|---|---|
| Derle ve çalıştır | `run.bat` | `./run.sh` |
| Hata senaryolarıyla çalıştır | `run.bat --demo-errors` | `./run.sh --demo-errors` |
| 2 bileşenle | `run.bat --components 2` | `./run.sh --components 2` |
| Varyansın %95'i kadar bileşen | `run.bat --components 0.95` | `./run.sh --components 0.95` |
| Konsolda DEBUG logları | `run.bat --verbose` | `./run.sh --verbose` |
| Testler | `test.bat` | `./test.sh` |
| AOP ek yükü ölçümü | `benchmark.bat` | `java -cp build/classes com.irispca.Benchmark` |

Diğer seçenekler: `--source <dosya>`, `--output <klasör>`, `--slow-ms <ms>` (yavaş çağrı eşiği), `--no-memory` (bellek ölçümünü kapatır), `--help`.

**IDE ile:** Proje bir Maven projesi olarak (`pom.xml`) IntelliJ IDEA, Eclipse veya NetBeans'te doğrudan açılabilir. Ana sınıf `com.irispca.Main`'dir. Derleyiciye `-parameters` seçeneği verilmelidir (pom.xml'de tanımlıdır); bu, doğrulama kurallarının parametreleri adlarıyla bulabilmesi için gereklidir.

Çalıştırma sonunda oluşan çıktılar:

| Klasör | İçerik |
|---|---|
| `outputs/figures/` | 10 adet PNG grafik |
| `outputs/reports/` | `pca_results.json`, `pca_projection.csv`, `performance_metrics.json/.csv`, `validation_report.json`, `errors_report.json`, `timing_records.json`, `aop_overhead.json` |
| `outputs/logs/` | `app.log`, `errors.log`, `app.jsonl` |

## Proje Yapısı

```text
iris-pca-aop/
├── data/iris.csv                        # Iris veri seti (150 × 5)
├── run.bat / run.sh                     # Derle + çalıştır
├── test.bat / test.sh                   # Testler
├── benchmark.bat                        # AOP ek yükü ölçümü
├── pom.xml                              # IDE / Maven için proje tanımı
└── src/
    ├── main/java/com/irispca/
    │   ├── Main.java                    # Komut satırı giriş noktası, hata demosu
    │   ├── Benchmark.java               # AOP ek yükü kıyaslaması
    │   ├── aop/                         # ── AOP çatısı (iş mantığından bağımsız)
    │   │   ├── JoinPoint.java           #    Çağrı bilgisi (hedef, argümanlar, sonuç, hata)
    │   │   ├── Pointcut.java            #    Metod seçimi (joker karakterli kalıplar)
    │   │   ├── Aspect.java              #    Soyut taban sınıf (advice'lar)
    │   │   ├── AspectWeaver.java        #    Örücü: Dynamic Proxy üretir
    │   │   ├── AopInvocationHandler.java#    Aspect zincirini çalıştırır
    │   │   ├── Retry.java, Fallback.java#    Hata yönetimi anotasyonları
    │   │   ├── aspects/                 #    5 aspect
    │   │   └── validation/              #    Validator, ValidationRule, Validators
    │   ├── config/                      # AOP yapılandırması (pointcut'lar + kurallar)
    │   │   ├── AopConfig.java
    │   │   ├── AopContext.java          #    Örülmüş nesneleri üreten fabrika
    │   │   └── ValidationRules.java     #    46 doğrulama kuralı
    │   ├── data/                        # Yükleme, tanıtım, ön işleme
    │   ├── pca/                         # PcaModel arayüzü, PCA, ComponentSelection
    │   ├── math/                        # Matris işlemleri, özdeğer ayrışımı, istatistik
    │   ├── analysis/                    # Doğrulama, k-NN, silhouette
    │   ├── visualization/               # Java2D grafikleri
    │   ├── pipeline/                    # Uçtan uca akış ve rapor yazımı
    │   ├── logging/                     # Log altyapısı (formatlayıcılar, dönen dosya)
    │   ├── report/Json.java             # Bağımlılıksız JSON yazıcı
    │   └── exception/                   # Hata hiyerarşisi
    └── test/java/com/irispca/           # 43 test + TestRunner
```

## Nesneye Yönelik Tasarım

| Kavram / Desen | Projedeki kullanımı |
|---|---|
| **Kapsülleme** | `IrisDataset`, `PCA` gibi sınıflar alanlarını `private` tutar, getter'lar kopya döndürür (değiştirilemezlik). |
| **Kalıtım** | 5 aspect `Aspect` soyut sınıfından türer; hata sınıfları `IrisPcaException`'dan türer; `RotatingFileHandler` JUL'un `Handler` sınıfını genişletir. |
| **Polimorfizm** | Weaver aspect'lerin hangi alt sınıf olduğunu bilmeden `around()` çağırır; her aspect kendi davranışını uygular. |
| **Soyutlama / Arayüz** | `DataLoader`, `PcaModel`, `Analyzer`, `Visualizer`, `Pipeline`, `ResultExporter` arayüzleri; proxy'ler bu arayüzler üzerinden üretilir. |
| **Proxy** | `AspectWeaver.weave()` her iş nesnesini `java.lang.reflect.Proxy` ile sarar. |
| **Chain of Responsibility** | `AopInvocationHandler` aspect'leri sırayla birbirine bağlar; her biri `next.proceed()` ile bir sonrakine devreder. |
| **Template Method** | `Aspect.around()` varsayılan akışı tanımlar; alt sınıflar `before`/`afterReturning`/... adımlarını doldurur. |
| **Factory** | `AopContext.newPca()`, `newDataLoader()` ... örülmüş nesneler üretir; `ComponentSelection.count()/all()` statik fabrika metodlarıdır. |
| **Builder (akıcı arayüz)** | `ValidationRule.forMethod("PCA.fit").param(...).cross(...).result(...)` |
| **Strategy** | `Validator` arayüzü; 3 farklı log `Formatter`'ı. |
| **Dependency Injection** | `IrisPcaPipeline` tüm bileşenlerini kurucudan alır; AOP'den habersizdir. |
| **Record (Java 16+)** | `PreparedData`, `DatasetSummary`, `VerificationResult` gibi değiştirilemez veri taşıyıcıları. |

## Iris Veri Seti

Iris veri seti, R. A. Fisher tarafından 1936'da yayımlanan ve üç iris çiçeği türüne ait ölçümleri içeren klasik bir veri setidir.

| Özellik | Açıklama | Ortalama | Std | Min | Maks |
|---|---|---:|---:|---:|---:|
| `sepal_length` | Çanak yaprak uzunluğu (cm) | 5.84 | 0.83 | 4.3 | 7.9 |
| `sepal_width` | Çanak yaprak genişliği (cm) | 3.06 | 0.44 | 2.0 | 4.4 |
| `petal_length` | Taç yaprak uzunluğu (cm) | 3.76 | 1.77 | 1.0 | 6.9 |
| `petal_width` | Taç yaprak genişliği (cm) | 1.20 | 0.76 | 0.1 | 2.5 |

- **Örnek sayısı:** 150 &nbsp;•&nbsp; **Özellik sayısı:** 4 (hepsi sürekli, sayısal)
- **Sınıflar:** *setosa*, *versicolor*, *virginica*; her biri 50 örnek (dengeli)
- **Eksik değer:** yok &nbsp;•&nbsp; **Tekrarlı satır:** 1 (gerçek bir gözlem olduğu için korunur)
- En güçlü ilişki: `petal_length` ↔ `petal_width` (r = 0.96)

### Ön İşleme Adımları

1. **Okuma ve tip dönüşümü:** CSV başlıkları normalize edilir (`Sepal Length (cm)` → `sepal_length`); sayıya çevrilemeyen değerler eksik (`NaN`) kabul edilir.
2. **Eksik değer doldurma:** Eksik değerler, ait oldukları sınıfın medyanı ile doldurulur.
3. **Tekrarlı satır kontrolü:** Raporlanır, istenirse (`new IrisDataLoader(true)`) silinir.
4. **Etiket kodlama:** `setosa → 0`, `versicolor → 1`, `virginica → 2`.
5. **Standartlaştırma (z-skor):** `z = (x − μ) / σ`. PCA varyansa duyarlı olduğundan, ölçeği büyük olan özelliğin bileşenlere baskın çıkması böylece önlenir.

CSV dosyası okunamazsa program durmaz; koda gömülü veri setiyle (`BuiltinIrisData`) devam eder.

## PCA Uygulaması

PCA, `pca/PCA.java` içinde **sıfırdan** yazılmıştır:

| Adım | İşlem | Formül |
|---|---|---|
| 1 | Merkezleme | `Xc = X − μ` |
| 2 | Kovaryans matrisi | `C = Xcᵀ · Xc / (n − 1)` |
| 3 | Özdeğer ayrışımı | `C · v = λ · v` (Jacobi dönüşüm yöntemi) |
| 4 | Sıralama | Özdeğerler büyükten küçüğe |
| 5 | Bileşen seçimi | İlk *k* özvektör |
| 6 | İzdüşüm | `Z = Xc · Wᵀ` |

- **Açıklanan varyans oranı:** `λᵢ / Σλ`
- **Yükler (loadings):** `vᵢ · √λᵢ` (standart veride özellik ile bileşen arasındaki korelasyon)
- **İşaret belirsizliği:** `v` ve `−v` aynı bileşeni temsil ettiğinden, her bileşende mutlak değeri en büyük yük pozitif yapılarak sonuçlar tekrarlanabilir hale getirilir.
- Bileşen sayısı `ComponentSelection` ile seçilir: `all()`, `count(2)` veya `varianceRatio(0.95)`.

**Doğruluk kontrolü:** `PcaAnalyzer.verify` her çalıştırmada şunları denetler: özdeğer denklemi (`C·v = λ·v`), bileşenlerin ortonormalliği (`W·Wᵀ = I`), toplam varyansın korunması (`Σλ = iz(C)`), tüm bileşenlerle kayıpsız geri dönüşüm ve **bağımsız ikinci bir yöntemle** (kuvvet yinelemesi / power iteration) aynı sonucun bulunması. En büyük hata `2.2e-15`'tir. Ayrıca testler, sonuçların scikit-learn'ün aynı veri üzerindeki değerleriyle birebir aynı olduğunu doğrular.

## AOP Mimarisi

**Kesişen ilgiler (cross-cutting concerns)**, yani loglama, zamanlama, doğrulama, hata yönetimi ve performans ölçümü, uygulamanın her katmanında gereklidir. Bunları her metodun içine yazmak kod tekrarına ve iş mantığının kirlenmesine yol açar. AOP bu ilgileri **aspect** adı verilen ayrı sınıflara taşır ve çalışma zamanında hedef metodların etrafına **örer (weaving)**.

### Temel Kavramlar

| Kavram | Projedeki karşılığı |
|---|---|
| **Join point** | Arayüz üzerinden yapılan her metod çağrısı → `JoinPoint` nesnesi (hedef, argümanlar, sonuç, hata) |
| **Pointcut** | `Pointcut.all().excluding("*.get*", "*.is*")`, glob kalıbı veya anotasyon ile metod seçimi |
| **Advice** | `before`, `afterReturning`, `afterThrowing`, `after`, `around` |
| **Aspect** | `ErrorHandlingAspect`, `LoggingAspect`, `PerformanceAspect`, `TimingAspect`, `ValidationAspect` |
| **Weaving** | `AspectWeaver.weave(nesne, Arayuz.class)`: JDK Dynamic Proxy ile çalışma zamanında örme |
| **Aspect sırası** | `order()` değeri (Spring'deki `@Order`); küçük değer en dışta |

### Çağrı Akışı

```mermaid
flowchart LR
    A[Çağıran kod] --> X{{Proxy}}
    X --> E[ErrorHandling<br/>order=10]
    E --> L[Logging<br/>order=20]
    L --> P[Performance<br/>order=30]
    P --> T[Timing<br/>order=40]
    T --> V[Validation<br/>order=50]
    V --> M((PCA.fit))
    M -. sonuç / hata .-> V
    V -. son koşul .-> T
    T -. süre .-> P
    P -. bellek, istatistik .-> L
    L -. log .-> E
    E -. retry / fallback / wrap .-> A
```

### Örnek: İş Kodu ve Aspect'ler

İş sınıfı yalnızca algoritmayı içerir; loglama, zamanlama ya da `if` ile doğrulama satırı **yoktur**:

```java
public class PCA implements PcaModel {
    @Override
    public PcaModel fit(double[][] x) {
        mean = Matrices.columnMeans(x);
        double[][] centered = Matrices.subtractRow(x, mean);
        covariance = Matrices.covariance(centered);
        EigenDecomposition eigen = EigenDecomposition.ofSymmetric(covariance);
        ...
    }
}
```

Tüm kesişen ilgiler `config` paketinde bildirimsel olarak tanımlanır:

```java
// ValidationRules.java
ValidationRule.forMethod("PCA.fit")
        .param("x", notNull(), is2dNumeric(), noMissingValues(), allFinite(), minSamples(2))
        .cross(validComponentSelection(), componentsNotMoreThanFeatures())   // ön koşul
        .result(ratiosValid(), componentsOrthonormal());                     // son koşul

// AopConfig.java
AspectWeaver weaver = new AspectWeaver(List.of(errors, logging, performance, timing, validation));

// AopContext.java
PcaModel pca = weaver.weave(new PCA(selection), PcaModel.class);   // artık tüm çağrılar izleniyor
```

Hata yönetimi davranışı arayüz üzerinde anotasyonlarla bildirilir:

```java
public interface DataLoader {
    @Retry(maxAttempts = 3, delayMs = 50, backoff = 2.0, on = UncheckedIOException.class)
    @Fallback("loadBuiltin")
    IrisDataset load(String source);
    ...
}
```

### Aspect'lerin Görevleri

| Aspect | Advice | Görev |
|---|---|---|
| `ErrorHandlingAspect` | `around` | Hata yakalama, kaydetme, `@Retry` ile yeniden deneme, `@Fallback` ile yedek plan, hata dönüştürme |
| `LoggingAspect` | `before`, `afterReturning`, `afterThrowing` | Giriş/çıkış/hata logları, iç içe çağrılar için girintili çağrı ağacı |
| `PerformanceAspect` | `around` | Metod bazında süre istatistikleri, CPU süresi, ayrılan bellek; JSON/CSV/grafik rapor |
| `TimingAspect` | `around` | `System.nanoTime` ile duvar saati, `ThreadMXBean` ile CPU süresi, yavaş çağrı uyarısı |
| `ValidationAspect` | `before`, `afterReturning` | Parametre, çapraz ve sonuç kuralları; ihlalde `DataValidationException` |

> **Not (self-invocation):** Spring AOP'de olduğu gibi, proxy tabanlı AOP'de bir nesnenin **kendi** metodunu `this` üzerinden çağırması aspect'lerden geçmez. Bu yüzden pipeline adımları birbirine örülmüş (proxy) nesneler üzerinden bağlanmıştır; `PcaAnalyzer` da yeni PCA nesnelerini örülmüş fabrika (`AopContext::newPca`) üzerinden üretir.

## Log Yönetimi

| Hedef | Seviye | Amaç |
|---|---|---|
| Konsol | INFO | Akışı canlı izleme (renkli, stack trace'siz) |
| `logs/app.log` | DEBUG | Tüm ayrıntılar; 1 MB'da döner, 5 yedek |
| `logs/errors.log` | WARNING | Yalnızca uyarı ve hatalar, tam stack trace ile |
| `logs/app.jsonl` | DEBUG | Her satır bir JSON nesnesi; analiz araçlarına uygun |

Her log kaydı; çalıştırmaya özgü **`run_id`**, çağrıya özgü **`call_id`**, metod adı ve olay türü (`enter`, `exit`, `error`, `timing`, `retry`, `fallback`, `validation_failed` …) içerir. Böylece aynı çağrının giriş ve çıkışı eşleştirilebilir, farklı çalıştırmalar birbirinden ayrılabilir.

```text
21:39:49 INFO    --> IrisPcaPipeline.run()
21:39:49 INFO      --> IrisDataLoader.load(source="data/iris.csv")
21:39:49 INFO      <-- IrisDataLoader.load OK 18.343 ms -> IrisDataset(150 satır, kaynak=data\iris.csv)
21:39:49 INFO      --> PCA.fit(x=double[150][4])
21:39:49 INFO      <-- PCA.fit OK 6.005 ms -> PCA(n_components=tümü, k=4)
21:39:49 INFO      --> PcaAnalyzer.reconstructionErrors(x=double[150][4])
21:39:49 INFO        --> PCA.fit(x=double[150][4])
21:39:49 INFO        <-- PCA.fit OK 1.352 ms -> PCA(n_components=1, k=1)
```

```json
{"time":"2026-12-01T18:39:49.411Z","level":"INFO","logger":"iris.trace","run_id":"dd6d44c5","call_id":"2","method":"IrisDataLoader.load","event":"enter","thread":"main","message":"  --> IrisDataLoader.load(source=\"data/iris.csv\")"}
```

## Hata Yönetimi

Hata hiyerarşisi (`exception` paketi, hepsi `RuntimeException`):

```text
IrisPcaException
├── DataLoadException         veri okunamadı / bulunamadı
├── DataValidationException   doğrulama kuralı ihlali (metod, parametre ve kural adıyla)
├── PcaException              PCA hesaplama hatası
├── VisualizationException    grafik hatası
└── PipelineException         beklenmeyen hataların sarmalayıcısı (asıl hata getCause()'da)
```

`ErrorHandlingAspect` mekanizmaları:

1. **Yakalama ve kayıt:** Hata türü, mesajı, metodu ve nasıl ele alındığı kaydedilir (`errors_report.json`, `errors.log`).
2. **Yeniden deneme (`@Retry`):** `IrisDataLoader.load` için geçici IO hatalarında 3 deneme, üstel bekleme (50 ms → 100 ms).
3. **Yedek plan (`@Fallback`):** CSV dosyası bulunamazsa veri seti koda gömülü kopyadan yüklenir; program durmaz.
4. **Hata dönüştürme:** Alan dışı hatalar (`NullPointerException`, `IllegalStateException` …) `PipelineException` içine sarılır.
5. **Tekil kayıt:** İç içe çağrılarda yukarı taşınan aynı hata yalnızca bir kez kaydedilir.

`run.bat --demo-errors` şu senaryoları canlı gösterir:

| # | Senaryo | Sonuç |
|---|---|---|
| 1 | Var olmayan CSV | `fallback` → 150 satır yüklenir |
| 2 | NaN içeren veri ile `fit` | `no_missing_values` ihlali |
| 3 | 10 bileşen istendi, 4 özellik var | `n_components<=n_features` ihlali |
| 4 | `fit` edilmeden `transform` | `is_fitted` ihlali |
| 5 | Yanlış özellik sayısı ile `transform` | `same_n_features` ihlali |
| 6 | Satır uzunlukları farklı matris | `is_2d_numeric` ihlali |
| 7 | Sabit sütunlu veri | `non_zero_variance` ihlali |
| 8 | Varyans oranı 1.5 | `valid_n_components` ihlali |
| 9 | `null` veri | `not_null` ihlali |

## Performans Ölçümleri

`PerformanceAspect` ve `TimingAspect` her metod için şu metrikleri toplar:

| Metrik | Açıklama |
|---|---|
| `calls`, `errors` | Çağrı ve hata sayısı |
| `total_ms`, `mean_ms`, `median_ms`, `std_ms` | Duvar saati süre istatistikleri |
| `min_ms`, `max_ms`, `p95_ms` | Uç değerler ve 95. yüzdelik |
| `cpu_total_ms` | Yalnızca işlemcide geçen süre |
| `alloc_mean_bytes`, `alloc_max_bytes` | Çağrı sırasında ayrılan bellek (`ThreadMXBean`) |

Örnek çıktı (`run.bat`):

```text
Metod                                       Çağrı  Hata   Ort (ms)     Medyan        p95     Toplam Bellek/çağ.
---------------------------------------------------------------------------------------------------------------
IrisPcaPipeline.run                             1     0    813.634    813.634    813.634    813.634     40.6 MB
ChartVisualizer.plotFeatureDistributions        1     0    211.186    211.186    211.186    211.186      5.8 MB
PcaAnalyzer.classSeparability                   1     0     29.867     29.867     29.867     29.867      1.4 MB
IrisDataLoader.load                             1     0     18.343     18.343     18.343     18.343    890.0 KB
PCA.fit                                         6     0      1.940      1.276      4.437     11.639    376.8 KB
PCA.reconstructionError                         5     0      1.397      0.725      3.221      6.987    248.8 KB
PCA.transform                                   1     0      2.402      2.402      2.402      2.402    215.9 KB
```

### AOP'nin Ek Yükü

`Benchmark` sınıfı aynı `PCA.fit` işlemini 4 yapılandırmada çalıştırır (JIT ısınmasından sonra, 7 tur × 2000 tekrarın medyanı):

| Yapılandırma | Çağrı başına süre | Ek yük |
|---|---:|---:|
| Aspect'siz (doğrudan PCA) | 0.006 ms | – |
| Yalnızca TimingAspect | 0.015 ms | +0.009 ms |
| 5 aspect (bellek ölçümü kapalı) | 0.067 ms | +0.061 ms |
| 5 aspect (bellek ölçümü açık) | 0.070 ms | +0.064 ms |

**Yorum:** Iris gibi küçük bir veri setinde PCA hesabı mikrosaniyeler sürdüğü için oransal ek yük büyük görünür; ancak mutlak ek yük çağrı başına yalnızca **~0.06 ms**'dir. Bu sürenin büyük kısmı her çağrıda log dosyalarına yazmaktan gelir. Tam analizde yaklaşık 40 metod çağrısı örüldüğünden AOP'nin toplam süreye (~0.8 sn) katkısı birkaç milisaniye düzeyindedir; süreyi asıl belirleyen grafik çizimidir. İlk çağrıların daha yavaş olması JVM'in sınıf yükleme ve JIT derleme süresinden kaynaklanır.

## Sonuçlar ve Görseller

| Bileşen | Özdeğer (λ) | Açıklanan Varyans | Kümülatif |
|---|---:|---:|---:|
| PC1 | 2.9381 | %72.96 | %72.96 |
| PC2 | 0.9202 | %22.85 | %95.81 |
| PC3 | 0.1477 | %3.67 | %99.48 |
| PC4 | 0.0209 | %0.52 | %100.00 |

- İlk **iki bileşen varyansın %95.8'ini** açıklar; 4 boyutlu veri 2 boyuta çok az bilgi kaybıyla indirgenebilir.
- **PC1** ≈ `0.52·sepal_length − 0.27·sepal_width + 0.58·petal_length + 0.56·petal_width` → çiçeğin genel **boyutunu**, özellikle taç yaprak ölçülerini temsil eder.
- **PC2** büyük ölçüde `sepal_width` (0.92) ile belirlenir → çanak yaprak **genişliğini** temsil eder.
- *Setosa* PC1 ekseninde diğer iki türden tamamen ayrılır; *versicolor* ve *virginica* kısmen örtüşür.
- Yeniden kurma hatası (MSE): k=1 → 0.270, k=2 → 0.042, k=3 → 0.005, k=4 → 0.
- k-NN (5 katlı çapraz doğrulama) doğruluğu: 4 özellikle **%96.0**, yalnızca 2 bileşenle **%91.3**. Silhouette skoru 2 bileşende 0.381'den **0.401**'e yükselir.

| | |
|---|---|
| ![Scree](outputs/figures/04_scree_grafigi.png) | ![PCA 2B](outputs/figures/05_pca_2d.png) |
| ![Biplot](outputs/figures/07_biplot.png) | ![Yük matrisi](outputs/figures/08_yuk_matrisi.png) |
| ![PCA 3B](outputs/figures/06_pca_3d.png) | ![Yeniden kurma hatası](outputs/figures/09_yeniden_kurma_hatasi.png) |
| ![Korelasyon](outputs/figures/02_korelasyon_matrisi.png) | ![Dağılımlar](outputs/figures/01_ozellik_dagilimlari.png) |

![Performans metrikleri](outputs/figures/10_performans_metrikleri.png)

## Testler

```bash
test.bat        # Windows
./test.sh       # Linux / macOS
```

Testler JUnit yerine kendi yazdığımız küçük bir test çatısıyla çalışır: `@Test` anotasyonu, `Assert` sınıfı ve metodları reflection ile bulup çalıştıran `TestRunner`.

| Sınıf | Test | Kapsam |
|---|---:|---|
| `AopCoreTest` | 10 | Pointcut eşleşmesi, advice çalışma sırası, `around` ile sonuç değiştirme, hata yayılımı, proxy/unwrap, parametre adları, çağrı derinliği |
| `PcaTest` | 13 | scikit-learn ile karşılaştırma (özdeğer, oran, bileşen, izdüşüm), ortonormallik, kayıpsız geri dönüşüm, Jacobi ↔ kuvvet yinelemesi, k-NN ve silhouette |
| `DataLoaderTest` | 7 | CSV okuma, başlık normalizasyonu, gömülü veri, pandas ile aynı istatistikler, eksik değer doldurma, standartlaştırma |
| `AspectsTest` | 13 | Doğrulama kuralları, fallback, retry, hata sarmalama, tekil kayıt, performans/zamanlama metrikleri, uçtan uca akış |

## Kaynaklar

- Fisher, R. A. (1936). *The use of multiple measurements in taxonomic problems.* Annals of Eugenics, 7(2), 179–188.
- Jolliffe, I. T. & Cadima, J. (2016). *Principal component analysis: a review and recent developments.* Phil. Trans. R. Soc. A, 374.
- Kiczales, G. et al. (1997). *Aspect-Oriented Programming.* ECOOP'97, LNCS 1241.
- Press, W. H. et al. (2007). *Numerical Recipes*, 3rd ed., §11.1 Jacobi Transformations of a Symmetric Matrix.
- [Spring Framework: Aspect Oriented Programming](https://docs.spring.io/spring-framework/reference/core/aop.html)
- [Java SE: `java.lang.reflect.Proxy`](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/lang/reflect/Proxy.html) • [`java.util.logging`](https://docs.oracle.com/en/java/javase/17/docs/api/java.logging/java/util/logging/package-summary.html)

## Lisans

Bu proje [MIT Lisansı](LICENSE) ile lisanslanmıştır.
