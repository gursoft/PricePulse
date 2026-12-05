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

`.github/workflows/ios.yml` IPA üretir ve istenirse TestFlight'a yükler. Gerekenler:

1. **Apple Developer Program** üyeliği (99 USD/yıl).
2. developer.apple.com → Identifiers: `com.pricepulse.app` App ID oluştur.
3. **Apple Distribution** sertifikası oluştur, `.p12` olarak dışa aktar (parola belirle).
4. **App Store** tipinde Provisioning Profile oluştur (bu App ID + sertifika), `.mobileprovision` indir.
5. App Store Connect → Users and Access → Integrations → **API Key** oluştur (App Manager yetkisi); `.p8` dosyasını, Key ID ve Issuer ID'yi not et.
6. App Store Connect'te yeni uygulama kaydı aç (bundle id `com.pricepulse.app`).
7. Repo → Settings → Secrets and variables → Actions:

| Secret | İçerik |
|---|---|
| `APPLE_TEAM_ID` | 10 haneli Team ID |
| `IOS_CERT_P12_BASE64` | `base64 -i cert.p12` çıktısı |
| `IOS_CERT_PASSWORD` | .p12 parolası |
| `IOS_PROVISION_PROFILE_BASE64` | `base64 -i profile.mobileprovision` çıktısı |
| `APPSTORE_API_KEY_ID` | API Key ID |
| `APPSTORE_API_ISSUER_ID` | Issuer ID |
| `APPSTORE_API_PRIVATE_KEY` | `.p8` dosyasının tam metni |

8. Actions → iOS → **Run workflow** (upload işaretli). Build TestFlight'ta görününce App Store Connect'te sürümü seç, ekran görüntülerini (6.7" 1290x2796), gizlilik politikası URL'sini ve açıklamaları (`docs/store/`) gir, incelemeye gönder.

Secret yoksa workflow yalnızca imzasız simulator derlemesi yapar (kod doğrulaması).
