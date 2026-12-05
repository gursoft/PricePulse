# PricePulse

Fiyat düştü mü takip eden iOS + Android uygulaması (Kotlin Multiplatform + Compose Multiplatform, tek kod tabanı).

* URL ekle → fiyat otomatik bulunur; bulunamazsa sayfada elle işaretlenir
* Her URL için kontrol sıklığı ve hedef fiyat aralığı, hedefe ulaşınca bildirim
* Her fiyat değişimi kaydedilir; detay ekranında istatistik ve grafik
* TR / EN, telefon diline göre açılır, bayraklarla değişir
* Elle işaretlenen alan site bazında hatırlanır (aynı siteden eklenen URL'lerde otomatik denenir)

## Yapı

```
shared/      ortak kod (UI, ağ, veri) + androidMain / iosMain platform kodu
androidApp/  Android uygulaması
iosApp/      iOS kabuğu (Swift + XcodeGen project.yml)
docs/        logo ve mağazalar için metin/görseller
```

## Derleme

**Android** — Android Studio ile aç, `androidApp` çalıştır. Komut satırı: `gradle wrapper && ./gradlew :androidApp:assembleDebug`

**iOS** — macOS + Xcode 15+, `brew install xcodegen`, ardından:
```
cd iosApp && xcodegen generate && open iosApp.xcodeproj
```

> Not: iOS'ta arka plan kontrolü (BGAppRefresh) sistem tarafından yönetilir; Android'deki gibi düzenli aralıkla çalışması garanti değildir. Kısa aralıklı takip için uygulama arada açılmalıdır.

## App Store / TestFlight (GitHub Actions)

Bundle ID: `com.gursoft.pricepulse`, Team ID: `RHDXYR8W8H`. Sertifika ve profil Xcode otomatik imzalama ile App Store Connect API anahtarı üzerinden üretilir.

Repo → Settings → Secrets and variables → Actions:

| Secret | İçerik |
|---|---|
| `APPSTORE_API_KEY_ID` | API Key ID |
| `APPSTORE_API_ISSUER_ID` | Issuer ID |
| `APPSTORE_API_PRIVATE_KEY` | `.p8` dosyasının tam metni |

Sonra Actions → iOS → **Run workflow**. IPA artifact olarak çıkar ve TestFlight'a yüklenir. Secret yoksa yalnızca imzasız simulator derlemesi yapılır.
