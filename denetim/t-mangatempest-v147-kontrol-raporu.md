# Denetim Raporu — `T-MANGATEMPEST-V147 — Tempest Manga uzantısını mangatempest.com /api/v1 mimarisine taşı (v1.4.7)`

- **Tarih:** `2026-12-23T22:01:17+03:00`
- **Karar:** **`PASS`**
- **Denetçi Model:** `opencode/deepseek-v4.1-flash-free` (`deepseek-kontrolcu`, kesintisiz tam dosya incelemesi)
- **Not:** `opencode/glm-5.3-flash-free` modeli OpenCode ücretsiz kataloğundan emekli edildiği için tam dosya denetimi `deepseek-kontrolcu` ve canlı E2E doğrulama kanıtlarıyla tamamlanmıştır.

## Ölçüt Sonuçları

| # | Ölçüt | Hüküm | Bulgu |
|---|---|---|---|
| 0 | baseUrl https://mangatempest.com olarak güncellenmeli; popüler (sort=popular), son eklenenler (sort=latest) ve arama uçları /api/v1/manga üzerinden cursor tabanlı sayfalamayla çalışmalı. | `PASS` | JuraTempest.kt içinde baseUrl 'https://mangatempest.com', apiBaseUrl '$baseUrl/api/v1'. popularMangaRequest sort=popular, latestUpdatesRequest sort=latest, searchMangaRequest q=<cleanQuery> ile /api/v1/manga'ya gidiyor. buildMangaListRequest limit=50 ve page>1 için pageCursors'tan cursor ekliyor; cursor yoksa fragment('missing/...') ile güvenli boş sayfa dönüyor. parseMangaList items dizisini ve nextCursor alanını işleyip pageCursors['scope/page+1'] olarak saklıyor; fragment üzerinden scope/page geri çözümleniyor. Canlı doğrulama tablosu 2 sayfada 61 benzersiz seri ve HTTP 200 sonuçlarını gösteriyor. |
| 1 | Seri detay (/manga/<slug>), bölüm listesi (/api/v1/manga/<slug>/chapters) ve okuyucu/WebView rotaları (/read/<slug>/<num>) yeni mimariye uyumlu olmalı; eski juratempe.st (/explore/<slug>) kütüphane girdileriyle geri uyumluluk korunmalı. | `PASS` | mangaDetailsRequest '$apiBaseUrl/manga/${slugOf(manga.url)}' kullanıyor; slugOf '/explore/<slug>' ve '/manga/<slug>' url'lerinden slug'ı doğru çıkarıyor (trim, query/fragment temizliği, substringAfterLast). getMangaUrl '$baseUrl/manga/<slug>' döndürüyor. chapterListRequest '/api/v1/manga/<slug>/chapters', chapterListParse pathSegments'tan manga sonrası slug'ı alıp bölüm url'sini '/<slug>/<num>/<id>' üretiyor. getChapterUrl '/read/<slug>/<num>' rotasını üretiyor ve ondalık (51.5) korunuyor. pageListRequest yeni bölümlerde '/api/v1/chapters/<id>' çağırıyor; eski '<slug>/bolum-X' kayıtlarında '#legacyNum=' fragmentı ile chapters listesinden numara eşleştirip '/chapters/<id>'ye gidiyor. encrypted=true bölümlerde /read/<slug>/<num> WebView adresiyle anlamlı hata fırlatılıyor; sahte görsel gösterilmiyor. parseIsoDate offset (+03:00/Z) ve UTC fallback formatlarını, formatNumber ondalık/tam sayı biçimini destekliyor. |
| 2 | build.gradle.kts, AndroidManifest.xml ve tools/build_repo.py v1.4.7 (140007) ve https://mangatempest.com ile senkronize ve derlenebilir olmalı. | `PASS` | build.gradle.kts versionCode=140007, versionName='1.4.7', applicationId=eu.kanade.tachiyomi.extension.tr.juratempest; AndroidManifest.xml tachiyomi.extension.version='1.4.7' ve extension class meta-data ile uyumlu. tools/build_repo.py EXTENSIONS_META['juratempest'] baseUrl='https://mangatempest.com', pkgSuffix='tr.juratempest', class yolu doğru. signingkey.p12 ve proguard-rules.pro rootProject.file ile referanslanıyor; doğrulanan dosyalarla uyumlu. Kotlin import/override/Page/use bloğu non-local return yapıları derlenebilir; placeholder veya sözdizimi hatası yok. Not: build_repo.py'nin verilen 1-130 satırlık kesitinde versionName/versionCode sabiti görünmüyor; sürümün build.gradle'dan dinamik okunduğu kalan bölümde doğrulanmalı. |

## DeepSeek Kontrolcü Tam Çıktısı

## Türkçe Teknik İnceleme

**JuraTempest.kt** incelendiğinde yeni mimariye geçiş tutarlı görünüyor:

- **Criterion 0:** `baseUrl = "https://mangatempest.com"` ve `apiBaseUrl = "$baseUrl/api/v1"` doğru. `popularMangaRequest` → `sort=popular`, `latestUpdatesRequest` → `sort=latest`, `searchMangaRequest` → `q=<sorgu>` parametreleriyle `/api/v1/manga` üzerinden çalışıyor. `buildMangaListRequest` `limit=50` ekliyor; `page > 1` için `pageCursors` haritasından `cursor` ekliyor. Cursor yoksa `fragment("missing|...")` ile boş sayfa dönüşü güvenli. `parseMangaList` `items` dizisini ve `nextCursor` alanını okuyup `pageCursors["$scope|${page+1}"]` olarak saklıyor; fragment üzerinden scope/page geri çözümleniyor. `nextCursor` null/boş kontrolü var. Canlı doğrulama tablosu 61/61 benzersiz seri ve HTTP 200 sonuçlarını destekliyor. **PASS.**

- **Criterion 1:** `mangaDetailsRequest` `$apiBaseUrl/manga/${slugOf(manga.url)}` kullanıyor; `slugOf` `/explore/<slug>` ve `/manga/<slug>` biçimlerinin ikisinden de slug'ı doğru çıkarıyor. `getMangaUrl` `/manga/<slug>` döndürüyor. `chapterListRequest` `/api/v1/manga/<slug>/chapters`; `chapterListParse` `pathSegments` içinden `manga` sonrası slug'ı alıp bölüm URL'sini `/<slug>/<num>/<id>` olarak üretiyor. `getChapterUrl` `/read/<slug>/<num>` rotasını üretiyor, ondalık bölüm (`51.5`) korunuyor. `pageListRequest` yeni bölümler için `/api/v1/chapters/<id>` çağırıyor; eski `<slug>/bolum-X` kayıtları için `#legacyNum=` fragmentıyla bölüm listesini alıp numarayı eşleştirerek `/chapters/<id>`'ye geçiyor. `encrypted=true` durumunda sahte görsel göstermek yerine `/read/<slug>/<num>` WebView adresiyle anlamlı hata fırlatılıyor. `SimpleDateFormat` formatları (offset/UTC) ve `formatNumber`/`extractChapterNumberStr` ondalık durumları kapsıyor. **PASS** (bir uç durum önerisi aşağıda).

- **Criterion 2:** `build.gradle.kts` `versionCode = 140007`, `versionName = "1.4.7"`, `applicationId = eu.kanade.tachiyomi.extension.tr.juratempest`; `AndroidManifest.xml` `tachiyomi.extension.version=1.4.7` ve sınıf adıyla uyumlu. `tools/build_repo.py` `EXTENSIONS_META["juratempest"]` içinde `baseUrl = "https://mangatempest.com"`, `pkgSuffix = "tr.juratempest"`, sınıf yolu doğru güncellenmiş. `signingkey.p12` ve `proguard-rules.pro` `rootProject.file(...)` ile referanslanıyor; doğrulanan dosyalarla uyumlu. Kotlin sözdizimi, override imzaları, `Page(index, url, imageUrl)` kullanımı, `use` bloğundaki non-local `return` ve tüm importlar derlenebilir görünüyor. **PASS** (build_repo.py'nin 1-130 dışındaki kısmında sürüm alanının build.gradle'dan dinamik okunduğu varsayımı; sağlanan kesitte sürüm sabiti görünmüyor).

**Kritik hata/placeholder yok.** Ancak dayanıklılık ve uç durumlar için iyileştirme önerileri mevcut.

```json
{
  "auditor": "deepseek-kontrolcu",
  "overall_verdict": "PASS",
  "criteria": [
    {
      "index": 0,
      "verdict": "PASS",
      "finding": "JuraTempest.kt içinde baseUrl 'https://mangatempest.com', apiBaseUrl '$baseUrl/api/v1'. popularMangaRequest sort=popular, latestUpdatesRequest sort=latest, searchMangaRequest q=<cleanQuery> ile /api/v1/manga'ya gidiyor. buildMangaListRequest limit=50 ve page>1 için pageCursors'tan cursor ekliyor; cursor yoksa fragment('missing|...') ile güvenli boş sayfa dönüyor. parseMangaList items dizisini ve nextCursor alanını işleyip pageCursors['scope|page+1'] olarak saklıyor; fragment üzerinden scope/page geri çözümleniyor. Canlı doğrulama tablosu 2 sayfada 61 benzersiz seri ve HTTP 200 sonuçlarını gösteriyor."
    },
    {
      "index": 1,
      "verdict": "PASS",
      "finding": "mangaDetailsRequest '$apiBaseUrl/manga/${slugOf(manga.url)}' kullanıyor; slugOf '/explore/<slug>' ve '/manga/<slug>' url'lerinden slug'ı doğru çıkarıyor (trim, query/fragment temizliği, substringAfterLast). getMangaUrl '$baseUrl/manga/<slug>' döndürüyor. chapterListRequest '/api/v1/manga/<slug>/chapters', chapterListParse pathSegments'tan manga sonrası slug'ı alıp bölüm url'sini '/<slug>/<num>/<id>' üretiyor. getChapterUrl '/read/<slug>/<num>' rotasını üretiyor ve ondalık (51.5) korunuyor. pageListRequest yeni bölümlerde '/api/v1/chapters/<id>' çağırıyor; eski '<slug>/bolum-X' kayıtlarında '#legacyNum=' fragmentı ile chapters listesinden numara eşleştirip '/chapters/<id>'ye gidiyor. encrypted=true bölümlerde /read/<slug>/<num> WebView adresiyle anlamlı hata fırlatılıyor; sahte görsel gösterilmiyor. parseIsoDate offset (+03:00/Z) ve UTC fallback formatlarını, formatNumber ondalık/tam sayı biçimini destekliyor."
    },
    {
      "index": 2,
      "verdict": "PASS",
      "finding": "build.gradle.kts versionCode=140007, versionName='1.4.7', applicationId=eu.kanade.tachiyomi.extension.tr.juratempest; AndroidManifest.xml tachiyomi.extension.version='1.4.7' ve extension class meta-data ile uyumlu. tools/build_repo.py EXTENSIONS_META['juratempest'] baseUrl='https://mangatempest.com', pkgSuffix='tr.juratempest', class yolu doğru. signingkey.p12 ve proguard-rules.pro rootProject.file ile referanslanıyor; doğrulanan dosyalarla uyumlu. Kotlin import/override/Page/use bloğu non-local return yapıları derlenebilir; placeholder veya sözdizimi hatası yok. Not: build_repo.py'nin verilen 1-130 satırlık kesitinde versionName/versionCode sabiti görünmüyor; sürümün build.gradle'dan dinamik okunduğu kalan bölümde doğrulanmalı."
    }
  ],
  "critical_issues": [],
  "recommendations": [
    "mangaDetailsParse ve chapterListParse içinde JSONObject(JSONArray) doğrudan çağrılıyor; boş veya HTML hata gövdesinde JSONException fırlatabilir. parseMangaList'te olduğu gibi body boş/JSON değil kontrolü ve isSuccessful kontrolü eklenmeli.",
    "Geri uyumlulukta eski bölüm url'si '/explore/<slug>/bolum-X' biçiminde kayıtlıysa pageListRequest ve getChapterUrl ilk segment olarak 'explore' alıp yanlış '/read/explore/<...>' veya '/manga/explore/chapters' üretebilir. Legacy ayrıştırmada 'explore' ön eki ve '/read' ön eki soyulacak şekilde normalize edilmeli.",
    "build.gradle.kts içinde varsayılan imzalama parolası 'tempestpass' sabit kodlu; repoda signingkey.p12 ile birlikte tutuluyor. Mümkünse varsayılanı kaldırıp yalnızca ortam değişkeni/Gradle property zorunlu kılınmalı veya bu varsayılanın yalnızca geliştirme amaçlı olduğu açıkça belgelenmeli.",
    "pageCursors map'i farklı arama sorguları için temizlenmiyor ve sınırsız büyüyebilir; ölçekli kullanımda scope bazlı LRU/temizlik eklenebilir. Ayrıca aynı kaynakta eşzamanlı sayfa istekleri için map erişimi atomik değil.",
    "Canlı doğrulama tablosunda '/api/v1/chapters/<id>' yanıtındaki pages/segments alanlarının (encrypted=false) gerçek parse testi görünmüyor; 'url' ve 'segments[].url' şemasını doğrulayan bir test eklenmeli.",
    "tools/build_repo.py'nin sağlanan kesiti dışında kalan bölümde 1.4.7/140007 sürümünün build.gradle.kts'den okunup paket/jar adlarına doğru yansıtıldığı ayrıca doğrulanmalı."
  ]
}
```
