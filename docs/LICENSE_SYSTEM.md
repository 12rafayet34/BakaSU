# Activation / License System — Flowers (BakaSU)

এক নজরে: admin panel এ দিন (days) সিলেক্ট করে টোকেন বানাবেন → সেই টোকেন manager app এ
paste করবেন → টোকেনের মেয়াদ শেষ না হওয়া পর্যন্ত app খুলবে। ভুল টোকেন দিলে auto exit।
Settings → License এ গিয়ে কত দিন বাকি, কখন expire হবে সব দেখা যাবে।

সবকিছু **offline** — কোনো server, Firebase, internet লাগে না।

---

## 1. কেন এই ডিজাইন (অন্য option এর সাথে তুলনা)

| | Offline signed token ✅ (এটা করা হয়েছে) | Online license server |
|---|---|---|
| Server / খরচ | লাগে না | VPS/Firebase + domain |
| Internet ছাড়া চলে | হ্যাঁ | না |
| Revoke করা | কঠিন (নতুন build লাগে) | সহজ, সাথে সাথে |
| Device limit enforce | token এ bind করা যায় | সহজে |
| Crack করা | APK patch করে bypass করা যায় | কঠিনতর |
| Setup | ০ মিনিট | কয়েক ঘণ্টা |

তাই **offline ECDSA signed token** বেছে নেওয়া হয়েছে — আপনার নিজের private app, নিজের
ফোনে ব্যবহার করেন, আর মাঝে মাঝে কয়েকজনকে দিবেন। এর জন্য এটাই best trade-off।

> যদি ভবিষ্যতে অনেক user / paid subscription / instant revoke দরকার হয়, তবে §8 এ
> online upgrade এর রাস্তা লেখা আছে — token format একই থাকবে, শুধু একটা HTTP call যোগ হবে।

---

## 2. Token ফরম্যাট

```
NIMBUS1.<base64url(payload JSON)>.<base64url(ECDSA P-256 signature)>
```

* Curve: **NIST P-256 (secp256r1)**, Hash: **SHA-256**
* Signature: ECDSA raw `r || s` (64 bytes) — ঠিক যেটা browser এর
  `crypto.subtle.sign({name:"ECDSA", hash:"SHA-256"})` দেয়। JCA DER চায়,তাই 
  verifier এ raw ↔ DER convert করা আছে।
* Signed input: `"NIMBUS1." + base64url(payload)` — prefix সহ, যাতে prefix বদলে দেওয়া না যায়।

Payload:

```json
{
  "v": 1,
  "tid": "c8950498",      // token id (8 hex) — revoke/track এর জন্য
  "iat": 1798209351,      // issued at (epoch seconds)
  "exp": 1800801351,      // expires at (epoch seconds)
  "did": "",              // device id; খালি = যেকোনো ফোনে চলবে
  "note": "daily driver"  // নিজের জন্য লেবেল
}
```

উদাহরণ টোকেন (৩০ দিনের):

```
NIMBUS1.eyJ2IjoxLCJ0aWQiOiJjODk1MDQ5OCIsImlhdCI6MTc5ODIwOTM1MSwiZXhwIjoxODAwODAxMzUxLCJkaWQiOiIiLCJub3RlIjoidGVzdCBmcm9tIG5vZGUifQ.qUxDSY1M_K-IqjPsPyH7fvUZ9moDQBv8ud4FQYAtJK65196HDk9kxZoX6TUt-sgAMgRioQAldF3mVTanjrAGGw
```

---

## 3. Key management

| | Public key | Private key |
|---|---|---|
| কোথায় | `manager/token-core/.../LicensePublicKey.kt` | admin panel এর browser localStorage |
| কাজ | token verify | token sign |
| লিক হলে | সমস্যা নেই | সবাই টোকেন বানাতে পারবে ⚠️ |

* Private key **কখনো repo তে কমিট করবেন না** — তাই admin panel এ key embed করা নেই,
  browser এর localStorage এ থাকে।
* Panel থেকে backup নিতে পারবেন (Key tab → Export key)।
* একবার বানানো keypair এর public key টা app এ hardcoded —key হারালে পুরোনো টোকেন
  verify হবে ঠিকই, কিন্তু নতুন করে issue করা যাবে না। তাই backup রাখুন।

বর্তমানে repo তে একটা generated keypair এর public key বসানো আছে, আর private key আছে
`license-keys.txt` ফাইলে (workspace root, repo এর বাইরে)। প্রথমেই admin panel এ Import করে
নিজের backup নিয়ে নিন, অথবা পুরো নতুন keypair বানিয়ে নিন।

---

## 4. ব্যবহার (step by step)

### ৪.১ Admin panel খোলা

`tools/admin-panel.html` — ফোন বা PC এর browser এ সরাসরি খুলুন। (Chrome এ double click
করলেই চলে; যদি WebCrypto warning দেয়, তাহলে `python3 -m http.server` দিয়ে localhost এ খুলুন।)

প্রথমবার:

1. **Key** tab → **Import private key** → `license-keys.txt` এর
   `privateKeyPkcs8B64` লাইনটা paste করুন (অথবা **Generate new key** দিয়ে নতুন বানান)।
2. **Public key** বক্সের লেখাটা কপি করে `LicensePublicKey.kt` এর `SPKI_BASE64` এ বসান
   (নতুন key বানালে এটা অবশ্যই করতে হবে)।

### ৪.২ টোকেন বানানো

**Issue** tab:

* `1d / 7d / 30d / 90d / 1y` চিপ বা custom সংখ্যা — কত দিন active থাকবে
* **Note** — লেবেল
* **Bind to device id** — খালি রাখলে যেকোনো ফোনে চলবে; কোন নির্দিষ্ট ফোনে আটকে দিতে
  চাইলে সেই ফোনের device id দিন (manager app এর Settings → License এ দেখা যায়)
* **Generate token** → টোকেন কপি করে ফোনে পাঠান

### ৪.৩ App এ activate

1. Flowers app খুলুন → "Activation required" স্ক্রিন
2. **Paste** চেপে টোকেন বসান (চ্যাট থেকে কপি করলে newline থাকলেও সমস্যা নেই, automatic
   পরিষ্কার করা হয়) → **Activate**
3. ঠিক থাকলে app খুলে যাবে

ভুল টোকেন দিলে:

| কতবার ভুল | কী হবে |
|---|---|
| ১ম / ২য় বার | লাল লেখায় কারণ দেখাবে, "2 attempt(s) left" |
| ৩য় বার | **app নিজেই exit করবে** (`MAX_ACTIVATION_ATTEMPTS` = 3, Instant চাইলে
  `ActivationScreen.kt` এ `1` করে দিন) |
| মেয়াদ শেষ | টোকেন না দিলে app খুলবে না; ভেতরে থাকলেও প্রতি ৬০ সেকেন্ডে re-check, expire
  হলে সাথে সাথে lock screen |

### ৪.৪ কত দিন বাকি দেখা

Settings → Application Settings কার্ডের ভেতরে **License** রো —
`Active · 27 day(s) left`। এতে tap করলে পূর্ণ details:

* Status, Time left (দিন + ঘণ্টা), Expires (তারিখ), Token id, কত দিন বাকি
* Device ID (tap = copy)
* **Replace token** — নতুন টোকেন বসানোর ডায়ালগ

---

## 4.5 App signature check — kernel hash er sathe bondho

`kernel/manager/manager_sign.h` এ kernel শুধু একটা নির্দিষ্ট সার্টিফিকেটকে trust করে:

```c
#define EXPECTED_SIZE_FLOWERS 0x0376
#define EXPECTED_HASH_FLOWERS "cd582d8ed36abb1eca2c9b6cb4560495558e6c9bee8dafadad26cc3d78a62799"
```

`data/license/AppSignature.kt` অ্যাপের নিজের signing certificate এর SHA-256 আর size
বের করে **ঠিক ওই দুইটা মানের সাথে** মেলায়। মিললে তবেই gate খোলে।

ফলাফল:

| কেউ কী করল | কী হয় |
|---|---|
| License code patch করে **নিজের key দিয়ে re-sign** | signature check fail → `TAMPERED` → app খোলে না |
| Original key দিয়ে sign | kernel daemon চিনে নেয়, app ও খোলে |
| Debug build | চেক skip (`BuildConfig.DEBUG`) — 개발ের সময় অসুবিধা নেই |

তাই দুটো স্তর একসাথে কাজ করে: **kernel daemon** মিথ্যা manager মানে না, আর **manager
app** মিথ্যা sign করা build চালাতে দেয় না। একটাকে bypass করতে গেলে অন্যটাও ভাঙতে হয়।

## 5. Clock tamper protection

ফোনের তারিখ পিছিয়ে দিয়ে মেয়াদ বাড়ানোর চেষ্টা করলে:

* `high_water_millis` — এখন পর্যন্ত দেখা সবচেয়ে বড় wall-clock time, SharedPreferences এ।
* প্রতিবার check এ `now < highWater - 10min` হলে → `CLOCK_ROLLBACK` → app lock।
* মেয়াদ হিসাব হয় `max(now, highWater)` দিয়ে, তাই ঘড়ি পিছিয়ে দিলেও এক দিনও বাড়বে না।
* ১০ মিনিট tolerance আছে, কারণ NTP sync এ ঘড়ি সামান্য পিছাতে পারে।

সীমাবদ্ধতা: ফোন factory reset দিলে বা app এর data clear করলে high-water মুছে যায় —
তখনও অবশ্য expire হওয়া টোকেন কাজ করবে না, শুধু "একদিন আগে expire হয়েছে" টোকেন নিয়ে
ঘড়ি পিছিয়ে কাজ আদায় করা যেত। এটাই offline system এর স্বাভাবিক সীমা।

---

## 6. Code map (কী কী যোগ হয়েছে)

**নতুন Gradle module**

```
manager/token-core/                         # pure-JVM library, Android dep নেই
  build.gradle.kts
  src/main/java/com/acme/nimbus/token/
    TokenCrypto.kt        # base64url, ECDSA verify, raw↔DER
    LicensePayload.kt     # payload model + token codec
    LicenseValidator.kt   # signature → expiry → device binding
    LicensePublicKey.kt   # embedded public key + REVOKED_TOKEN_IDS
```

**Manager app এ যোগ**

```
data/license/LicenseStore.kt        # SharedPreferences: token, high-water clock, device id
data/license/LicenseRepository.kt   # evaluate / activate, LicenseState sealed interface
data/license/AppSignature.kt        # APK signing cert ↔ EXPECTED_HASH_FLOWERS
ui/viewmodel/LicenseViewModel.kt    # state + failedAttempts
ui/screen/license/LicenseGate.kt    # পুরো UI এর চারপাশের gate + 60s ticker
ui/screen/license/ActivationScreen.kt
ui/screen/license/LicenseScreen.kt  # Settings → License details পেজ
```

**এডিট করা ফাইল**

| ফাইল | কী |
|---|---|
| `ui/MainActivity.kt` | `LicenseGate { ... }` দিয়ে content wrap, `onResume` এ `refresh()` |
| `ui/screen/main/HomePage.kt` | **হোম পেজে LicenseCard** — কত দিন বাকি, expire কখন, token id |
| `ui/screen/main/SettingsPage.kt` | License রো (days left সহ) |
| `ui/navigation/Routes.kt` | `Route.License` |
| `ui/NavContainer.kt` | `entry<Route.License>` |
| `di/AppModules.kt` | `LicenseStore`, `LicenseRepository`, `LicenseViewModel` |
| `res/values/strings.xml` | সব `license_*` স্ট্রিং |
| `settings.gradle.kts` | `include(":token-core")` |
| `app/build.gradle.kts` | `implementation(project(":token-core"))` |
| `build.gradle.kts`, `gradle/libs.versions.toml` | `kotlin.jvm` plugin alias |

**টুল**

```
tools/admin-panel.html      # single-file browser token issuer (WebCrypto, offline)
nimbus-admin/               # Android Studio admin app (আলাদা প্রজেক্ট, repo এর বাইরে)
  TokenCrypto.kt  P256.kt  LicenseToken.kt  AdminStore.kt  AdminApp.kt
```

দুটোই একই টোকেন বানায় (একই curve, একই raw `r||s` signature ফরম্যাট) — যেটা সুবিধা
হয় সেটা ব্যবহার করা যায়। অ্যান্ড্রয়েড অ্যাপটা নিজের ফোনে রাখা যায়, browser এর
localStorage এর উপর ভরসা করতে হয় না।

---

## 7. Build

```sh
cd manager
cat >> gradle.properties <<'EOF'
KEYSTORE_FILE=signing/nimbus.jks
KEYSTORE_PASSWORD=017947
KEY_ALIAS=nimbus
KEY_PASSWORD=017947
EOF
./gradlew assembleRelease
```

`token-core` আলাদা কিছু করতে হয় না, `:app` এর সাথে build হয়ে যাবে।

---

## 8. Online upgrade (ভবিষ্যতে দরকার হলে)

Token format বদলাতে হবে না। শুধু `LicenseRepository.verify()` এর পরে একটা চেক যোগ করুন:

```
GET https://your.worker.dev/license/<tid>
→ 200 {"revoked":false,"seats":1}
→ 404 / revoked=true  ⇒ LicenseState.Invalid(LicenseError.REVOKED)
```

* Cloudflare Worker + D1 (ফ্রি) বা Firebase Firestore — দুটোই যথেষ্ট।
* ৭ দিনের grace period রাখুন: net না থাকলে offline verify দিয়েই চলবে, শুধু Odin
  রেভোকেশন ধরা পড়বে।
* Admin panel এ একটা "Revoke" বাটন + table।
* এটা করলে instant revoke, seat limit, ব্যবহারের লগ — সব পাওয়া যাবে।

---

## 9. Security সৎভাবে

* APK যার কাছে আছে সে decompile করে `LicenseGate` bypass করতে পারবে (root manager app
  বলে এটা আরও সহজ, কারণ সে hook করে)। এটা **কাউকে বাইরে দেওয়া বন্ধ করার একটা দরজা**,
  adversarial pirate এর বিরুদ্ধে দুর্গ নয়।
* R8/Minify চালু আছে, তাই নাম obfuscate হবে — casual crack আটকাবে।
* আসল শক্তি: private key আপনার কাছে, তাই কেউ বৈধ টোকেন বানাতে পারবে না।
* যাদের টোকেন দিবেন তাদের ছোট মেয়াদ (7–30 দিন) দিন, যাতে leak হলে নিজে থেকেই মরে যায়।
