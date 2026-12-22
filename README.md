# Mintu दुकान AI — मिंटू पाठक जनरल शॉप

यह प्रोजेक्ट दो जुड़े हुए उत्पाद प्रदान करता है:
1. **नेटिव Android मालिक ऐप (`app/`)** — Kotlin + Jetpack Compose + Material 3 में पूर्णतः हिंदी UI, पैकेज ID: `com.mintu.dukanai`, ऐप नाम: `Mintu दुकान AI`, Android 7.0 से Android 14/15/16+ (`minSdk = 24`, `targetSdk = 37`) तक पूर्ण संगत।
2. **मोबाइल ग्राहक वेब पोर्टल (`customer-web/`) एवं Cloud Functions (`firebase-backend/functions/`)** — बिना ऐप डाउनलोड किए निजी expiring token लिंक द्वारा केवल उसी ग्राहक का खाता, बिल, बाकी उधार, UPI QR और भुगतान रेफरेंस सबमिशन।

## APK डाउनलोड और अपने Android फोन पर इंस्टॉल करने के निर्देश

### तरीका 1: AI Studio से सीधे APK डाउनलोड करें
1. ऊपर दाईं ओर **Settings / Export** मेन्यू खोलें।
2. **Download APK / Export AAB** चुनें (इससे आपके पैकेज `com.mintu.dukanai` का इंस्टॉल करने योग्य APK बन जाएगा)।
3. डाउनलोड हुई `.apk` फ़ाइल अपने Android फोन पर खोलें।
4. यदि फोन पूछे, तो **Settings → Install unknown apps (अज्ञात ऐप्स इंस्टॉल करें)** की अनुमति दें।
5. **Install (इंस्टॉल करें)** दबाएं — **Mintu दुकान AI** आपके फोन पर तैयार है।

### तरीका 2: अपने कंप्यूटर पर Debug / Signed Release APK बनाना (Gradle)
यदि आप प्रोजेक्ट को ZIP के रूप में एक्सपोर्ट या GitHub से क्लोन करते हैं:

```bash
# Debug APK (तुरंत टेस्ट करने के लिए)
./gradlew :app:assembleDebug
# आउटपुट: app/build/outputs/apk/debug/app-debug.apk

# Signed Release APK (अपनी असली keystore से)
export KEYSTORE_PATH="/path/to/my-upload-key.jks"
export STORE_PASSWORD="YOUR_STORE_PASSWORD"
export KEY_PASSWORD="YOUR_KEY_PASSWORD"
./gradlew :app:assembleRelease
# आउटपुट: app/build/outputs/apk/release/app-release.apk
```

### Android Studio से Signed Release APK
1. Android Studio में यह प्रोजेक्ट खोलें और Gradle Sync पूरा होने दें।
2. **Build → Generate Signed Bundle / APK → APK** चुनें।
3. अपनी `.jks` keystore फ़ाइल चुनें (या **Create new...** करें) और `release` चुनकर **Create** दबाएं।
4. नई release keystore की **SHA-1 / SHA-256** को Firebase Console में `com.mintu.dukanai` के साथ जोड़ें ताकि Google लॉगिन और App Check रिलीज APK में भी काम करें।

## बाहरी सेवाएँ (वैकल्पिक)
- **Payment Provider Webhook**: स्वचालित UPI सत्यापन के लिए `PAYMENT_WEBHOOK_SECRET` के साथ `firebase-backend/functions/` डिप्लॉय करें।
- **Customer Web Hosting**: `customer-web/` को Firebase Hosting पर डिप्लॉय कर उसका HTTPS URL ऐप की सेटिंग्स में डालें।
- **SMS / Voice Provider**: स्वचालित SMS या सहमति-आधारित वॉइस रिमाइंडर के लिए DLT-पंजीकृत प्रदाता API कुंजी जोड़ें।
