# T-MANGATEMPEST-V147 Denetim ve Kanıt Raporu

## 1. Görev Özeti ve Hedefler
- **Görev Kimliği:** `T-MANGATEMPEST-V147`
- **Hedef:** Eski `https://juratempe.st` alan adından `https://mangatempest.com` alan adına ve yeni Next.js + `/api/v1` REST API mimarisine taşınan Tempest Manga (`JuraTempest`) uzantısını mevcut Tachimanga kütüphane kayıtlarını bozmadan güncellemek.
- **Sürüm:** `v1.4.7` (`versionCode = 140007`)

## 2. Tespit Edilen Mimari Değişiklikler ve Yapılan Düzeltmeler

### A. Yeni Alan Adı ve `/api/v1` REST Mimarisi
- **Eski Durum:** `https://juratempe.st` üzerinde SolidStart SSR ve `POST /api/rpc/*` (oRPC) uçları ile `/explore/<slug>` rotaları kullanılıyordu. Yeni alan adında `/api/rpc/*` tamamen kaldırılmış olup `404` dönmektedir.
- **Yeni Mimari (`https://mangatempest.com`):**
  - Popüler listeleme: `GET /api/v1/manga?limit=50&sort=popular` (+ `nextCursor` ile cursor tabanlı sayfalama)
  - Son güncellenenler: `GET /api/v1/manga?limit=50&sort=latest` (+ `nextCursor` sayfalama)
  - Arama: `GET /api/v1/manga?limit=50&q=<sorgu>` (+ tam URL yapıştırma normalizasyonu)
  - Seri detayları: `GET /api/v1/manga/<slug>` ve WebView rotası `https://mangatempest.com/manga/<slug>`
  - Bölüm listesi: `GET /api/v1/manga/<slug>/chapters` (tek çağrıda tüm bölümleri döndürür; örn. `cenk-zirvesi` için 3.854 bölüm)
  - Sayfa listesi: `GET /api/v1/chapters/<chapterId>` ve okuyucu WebView rotası `https://mangatempest.com/read/<slug>/<bölümNo>`

### B. Kütüphane Geri Uyumluluğu (Backward Compatibility)
- Tachimanga kaynak kimliğinin (`6705015340834810281`) değişmemesi ve kullanıcının kütüphanesindeki mevcut serilerin kırılmaması için paket adı (`eu.kanade.tachiyomi.extension.tr.juratempest`) ve kaynak adı (`Jura Tempest`) korunmuştur.
- Eski `/explore/<slug>` biçiminde kayıtlı seri URL'leri `slugOf()` ile otomatik olarak `<slug>` değerine çözümlenir; eski `<slug>/bolum-<no>` biçimindeki bölüm kayıtları da yeni `/read/<slug>/<no>` ve `/api/v1/chapters/<id>` uçlarına geriye dönük uyumlu şekilde eşlenir.

### C. Şifreli Bölümler (`encrypted: true`) ve Cloudflare Turnstile Yönetimi
- Yeni sitede `/api/v1/chapters/<id>` yanıtında `encrypted: false` olan bölümler (ve çok parçalı `segments` dizileri) doğrudan yerel okuyucuya aktarılır.
- `encrypted: true` olan bölümlerde görseller `MRE1` (AES-256-GCM) ile şifrelenmiş olup anahtar uç noktası (`POST /api/v1/chapters/<id>/key`) Cloudflare Turnstile (`403 humanCheck`) doğrulaması istemekte, anahtarsız isteklerde ise sahte (decoy) görsel döndürmektedir.
- Sahte görsel gösterimini önlemek ve Turnstile doğrulamasının görünür arayüzde tamamlanabilmesini sağlamak amacıyla `encrypted: true` bölümlerde kullanıcı doğrudan çalışan `https://mangatempest.com/read/<slug>/<bölümNo>` WebView okuyucu adresine yönlendirilir.

## 3. Canlı Doğrulama Sonuçları (`mangatempest.com`)

| Kontrol Kalemi | Test Edilen Uç / Örnek | Sonuç |
|---|---|---|
| **Popüler + Cursor Sayfalama** | Sayfa 1 (50 seri) + Sayfa 2 (`nextCursor`, 11 seri) | **61 / 61 benzersiz seri (HTTP 200)** |
| **Kapak Görseli** | `/media/covers/9da31babf8c9919befc5f4bf.jpg` | **HTTP 200 (`image/jpeg`, 119 KB)** |
| **Son Güncellenenler** | `GET /api/v1/manga?limit=50&sort=latest` | **HTTP 200 (güncel sıra doğrulandı)** |
| **Arama** | `q=alya` ve URL yapıştırma | **HTTP 200 (doğru eşleşme)** |
| **Seri Detay & Eski URL Uyumu** | `/manga/cenk-zirvesi` ve `/explore/haimiya-senpai-...` | **HTTP 200 (başlık, durum, türler tam)** |
| **Bölüm Listesi & Ondalık Bölüm** | `cenk-zirvesi` (3.854 bölüm) ve `51.5` bölümü | **HTTP 200 (eksiksiz ayrıştırma)** |
| **WebView Okuyucu Rotaları** | `/read/haimiya-senpai-dehset-derecede-sevimli/51.5` ve `/read/cenk-zirvesi/3852` | **HTTP 200 OK (0 hata)** |
