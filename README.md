# Java Pos Gateway - Türk bankaları için ödeme geçidi kütüphanesi

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Maven Central](https://img.shields.io/maven-central/v/com.mewebstudio/pos-gateway)](https://central.sonatype.com/artifact/com.mewebstudio/pos-gateway)
[![Javadoc](https://javadoc.io/badge2/com.mewebstudio/pos-gateway/javadoc.svg)](https://javadoc.io/doc/com.mewebstudio/pos-gateway)

Türk sanal POS sistemleri için Java ödeme gateway kütüphanesi.

14 Türk bankası ödeme gateway'ine tek bir `Pos` facade'ı üzerinden erişim sağlar.
Bankalar veya ödeme modelleri arasında minimum kod değişikliğiyle geçiş yapılabilir —
tüm yanıtlar aynı yapıya normalize edilir.

---

## İçindekiler

- [Desteklenen Gateway'ler](#desteklenen-gatewayler)
- [Özellikler](#özellikler)
- [Gereksinimler](#gereksinimler)
- [Kurulum](#kurulum)
- [Hızlı Başlangıç](#hızlı-başlangıç)
- [Yapılandırma](#yapılandırma)
  - [GatewayConfig](#gatewayconfig)
  - [Hesap Bilgileri](#hesap-bilgileri)
- [Ödeme Modelleri](#ödeme-modelleri)
- [İşlem Tipleri](#işlem-tipleri)
- [Kullanım Örnekleri](#kullanım-örnekleri)
  - [Direkt Ödeme](#direkt-ödeme)
  - [Ön Provizyon](#ön-provizyon)
  - [Son Provizyon (Capture)](#son-provizyon-capture)
  - [3D Secure Ödeme](#3d-secure-ödeme)
  - [3D Pay Ödeme](#3d-pay-ödeme)
  - [3D Host Ödeme](#3d-host-ödeme)
  - [İptal](#i̇ptal)
  - [İade](#i̇ade)
  - [Durum Sorgulama](#durum-sorgulama)
  - [Sipariş Geçmişi](#sipariş-geçmişi)
  - [Tarih Aralığı Geçmişi](#tarih-aralığı-geçmişi)
  - [Özel Sorgu](#özel-sorgu)
- [Kart Modeli](#kart-modeli)
  - [Kart Sağlayıcı](#kart-sağlayıcı)
  - [Kart Tipi](#kart-tipi)
- [Sipariş Modeli](#sipariş-modeli)
- [Yanıt İşleme](#yanıt-işleme)
- [Hata Yönetimi](#hata-yönetimi)
- [Örnek Spring Boot Uygulaması](#örnek-spring-boot-uygulaması)
- [Örnek Sunucuyu Çalıştırma](#örnek-sunucuyu-çalıştırma)
- [Ödeme Modelleri Arasındaki Farklar](#ödeme-modelleri-arasındaki-farklar)
- [İptal ve İade Arasındaki Farklar](#i̇ptal-ve-i̇ade-arasındaki-farklar)
- [Yetkilendirme Tipleri Arasındaki Farklar](#yetkilendirme-tipleri-arasındaki-farklar)

---

## Desteklenen Gateway'ler

| Gateway | Bankalar | Ödeme Modelleri | İşlemler |
|---------|----------|-----------------|----------|
| **EstPos**<br>*(Payten / Asseco)* | Akbank (eski), TEB, İşbank, Şekerbank, Halkbank, Finansbank, Ziraat | NonSecure, 3DSecure, 3DPay, 3DHost, 3DPayHosting | İptal, İade, Durum |
| **EstV3Pos**<br>*(Payten / Asseco SHA-512)* | Akbank (eski), TEB, İşbank, Şekerbank, Halkbank, Finansbank, Ziraat | NonSecure, 3DSecure, 3DPay, 3DHost, 3DPayHosting | İptal, İade, Durum |
| **AkbankPos**<br>*(Yeni JSON API)* | Akbank | NonSecure, 3DSecure, 3DPay, 3DHost | İptal, İade |
| **GarantiPos** | Garanti BBVA | NonSecure, 3DSecure, 3DPay, 3DHost | İptal, İade, Durum |
| **PayFlexV4Pos**<br>*(VPOS 7/24)* | VakıfBank, Ziraat, İşbank | NonSecure, 3DSecure, 3DPay, 3DHost | İptal, İade, Durum |
| **PayFlexCPV4Pos**<br>*(Common Payment)* | VakıfBank, Ziraat, İşbank | 3DPay, 3DHost | — |
| **PosNet**<br>*(Yapı Kredi)* | Yapı Kredi | NonSecure, 3DSecure, 3DPay | İptal, İade, Durum |
| **PosNetV1Pos**<br>*(JSON API)* | Albaraka Türk | NonSecure, 3DSecure, 3DHost | İptal, İade, Durum |
| **PayFor**<br>*(QNB Finansbank)* | QNB Finansbank, Enpara, Ziraat Katılım | NonSecure, 3DSecure, 3DPay, 3DHost | İptal, İade, Durum |
| **InterPos**<br>*(Denizbank)* | Denizbank | NonSecure, 3DSecure, 3DPay, 3DHost | İptal, İade, Durum |
| **KuveytPos** | Kuveyt Türk | NonSecure, 3DSecure | İptal, İade, Durum |
| **VakifKatilimPos** | Vakıf Katılım | NonSecure, 3DSecure, 3DHost | İptal, İade, Durum |
| **ToslaPos**<br>*(eski adıyla AKÖde)* | Tosla | NonSecure, 3DPay, 3DHost | İptal, İade, Durum |
| **ParamPos** | Param | NonSecure, 3DSecure, 3DPay | İptal, İade, Durum |

---

## Özellikler

- **Tek facade** — 14 gateway için tek bir `Pos` sınıfı
- **Builder pattern** — tüm işlem parametreleri build aşamasında belirlenir; metot çağrıları argümansızdır
- **Normalize yanıtlar** — tüm gateway'ler aynı `Map<String, Object>` yanıt formatını döner
- **Tüm ödeme modelleri** — NonSecure, 3DSecure, 3DPay, 3DHost, 3DPayHosting
- **Tam işlem desteği** — ödeme, ön provizyon, son provizyon, iptal, iade, durum, sipariş geçmişi
- **Taksitli ödeme** — Order üzerinde taksit sayısı belirtilir
- **Çoklu para birimi** — TRY, USD, EUR, GBP ve daha fazlası (ISO 4217)
- **SLF4J loglama** — SLF4J uyumlu herhangi bir logger takılabilir
- **Test modu** — `GatewayConfig.Builder.testMode(true)` ile sandbox endpoint'lerine yönlendirme

---

## Gereksinimler

- Java 17+
- Maven 3.6+

**Bağımlılıklar** (`pom.xml` üzerinde tanımlanır, Maven tarafından otomatik indirilir):

| Kütüphane | Versiyon | Amaç |
|-----------|---------|------|
| `jackson-databind` | 2.18.x | JSON serializasyon / deserializasyon |
| `slf4j-api` | 2.0.x | Loglama facade'ı |
| `jakarta.xml.bind-api` | 4.0.x | XML binding (SOAP gateway'ler) |
| `jaxb-runtime` | 4.0.x | JAXB runtime |

---

## Kurulum

### Kaynaktan derleme

```bash
git clone https://github.com/mewebstudio/pos-gateway.git
cd pos-gateway
mvn install -DskipTests
```

Ardından projenizin bağımlılık dosyasına ekleyin:

**Maven (`pom.xml`):**

```xml
<dependency>
    <groupId>com.mewebstudio</groupId>
    <artifactId>pos-gateway</artifactId>
    <version>0.1.0</version>
</dependency>
```

**Gradle (`build.gradle`):**

```groovy
implementation 'com.mewebstudio:pos-gateway:0.1.0'
```

**Gradle Kotlin DSL (`build.gradle.kts`):**

```kotlin
implementation("com.mewebstudio:pos-gateway:0.1.0")
```

---

## Hızlı Başlangıç

```java
import com.mewebstudio.pos.Pos;
import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.gateway.EstPosGateway;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.account.EstPosAccount;

// 1. Hesap bilgilerini oluştur
EstPosAccount account = new EstPosAccount.Builder()
    .clientId("700655000200")
    .storeKey("SKEY2009")
    .username("ISBANKAPI")
    .password("ISBANK07")
    .build();

// 2. Gateway yapılandırmasını oluştur
GatewayConfig config = new GatewayConfig.Builder()
    .gatewayClass(EstPosGateway.class)
    .account(account)
    .endpoint(Enums.PaymentModel.NON_SECURE, "https://entegrasyon.asseco-see.com.tr/fim/api")
    .endpoint(Enums.PaymentModel.THREE_D_SECURE, "https://entegrasyon.asseco-see.com.tr/fim/est3Dgate")
    .testMode(true)
    .build();

// 3. Sipariş ve kart oluştur
Order order = new Order.Builder()
    .id("ORDER-001")
    .amount(new java.math.BigDecimal("99.90"))
    .currency(Enums.Currency.TRY)
    .installment(0)
    .successUrl("https://yoursite.com/payment/success")
    .failUrl("https://yoursite.com/payment/fail")
    .ip("1.2.3.4")
    .build();

Card card = new Card.Builder()
    .number("4355084355084358")
    .expireMonth("12")
    .expireYear("26")
    .cvv("000")
    .build();

// 4. Pos facade oluştur ve ödeme yap
Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .card(card)
    .txType(Enums.TransactionType.PAY_AUTH)
    .build();

pos.makeRegularPayment();

if (pos.isSuccess()) {
    System.out.println("Ödeme başarılı!");
    System.out.println(pos.getResponse());
} else {
    System.out.println("Ödeme başarısız: " + pos.getResponse().get("error_message"));
}
```

---

## Yapılandırma

### GatewayConfig

`GatewayConfig`; gateway sınıfını, hesap bilgilerini, ödeme modeline göre endpoint URL'lerini ve test modu bayrağını tutar. Her banka için bir kez oluşturulur ve tüm isteklerde yeniden kullanılır.

```java
GatewayConfig config = new GatewayConfig.Builder()
    .gatewayClass(GarantiPosGateway.class)        // zorunlu
    .account(account)                              // zorunlu
    .endpoint(Enums.PaymentModel.NON_SECURE,       "https://...")
    .endpoint(Enums.PaymentModel.THREE_D_SECURE,   "https://...")
    .endpoint(Enums.PaymentModel.THREE_D_PAY,      "https://...")
    .endpoint(Enums.PaymentModel.THREE_D_HOST,     "https://...")
    .testMode(true)                                // opsiyonel, varsayılan false
    .build();
```

En az bir endpoint tanımlanmalıdır. Belirli bir model için endpoint tanımlanmamışsa kütüphane `NON_SECURE` endpoint'ini kullanır.

### Hesap Bilgileri

Her gateway kendi hesap sınıfını kullanır. Tümü `AbstractBaseAccount` sınıfını genişletir ve aynı Builder pattern'ını izler.

#### EstPosAccount
*(kullanan gateway'ler: `EstPosGateway`, `EstV3PosGateway`)*
*(bankalar: Akbank eski, TEB, İşbank, Şekerbank, Halkbank, Finansbank, Ziraat)*

```java
EstPosAccount account = new EstPosAccount.Builder()
    .clientId("700655000200")   // İstemci / üye ID
    .storeKey("SKEY2009")       // Hash imzalama için store key
    .username("ISBANKAPI")      // API kullanıcı adı
    .password("ISBANK07")       // API şifresi
    .language(Enums.Language.TR) // opsiyonel, varsayılan TR
    .build();
```

#### AkbankPosAccount
*(kullanan gateway: `AkbankPosGateway`)*

```java
AkbankPosAccount account = new AkbankPosAccount.Builder()
    .merchantSafeId("2023090417500272654BD9A49CF07574")
    .terminalSafeId("2023090417500284633D137A249DBBEB")
    .secretKey("3230323330393034313735303032...")
    .build();
```

#### GarantiPosAccount
*(kullanan gateway: `GarantiPosGateway`)*

```java
GarantiPosAccount account = new GarantiPosAccount.Builder()
    .terminalId("30691297")
    .merchantId("7000679")
    .storeKey("12345678")
    .username("PROVAUT")
    .password("123qweASD/")
    .refundUsername("PROVRFN")    // iade işlemleri için zorunlu
    .refundPassword("123qweASD/") // iade işlemleri için zorunlu
    .build();
```

#### KuveytPosAccount
*(kullanan gateway'ler: `KuveytPosGateway`, `VakifKatilimPosGateway`)*

```java
KuveytPosAccount account = new KuveytPosAccount.Builder()
    .merchantId("496")
    .customerId("400235")
    .username("apiuser")
    .storeKey("api123")
    .build();
```

#### InterPosAccount
*(kullanan gateway: `InterPosGateway`)*

```java
InterPosAccount account = new InterPosAccount.Builder()
    .shopCode("3123")
    .username("DENIZTEST")
    .password("DENIZTEST123")
    .storeKey("gDg1N05sDgs1bPCFRr8JBfFDnxqBuSUn")
    .build();
```

#### ParamPosAccount
*(kullanan gateway: `ParamPosGateway`)*

```java
ParamPosAccount account = new ParamPosAccount.Builder()
    .clientId("10738")
    .username("Test")
    .password("Test")
    .secretKey("0c13d406-873b-403b-9c09-a5766840d98c")
    .build();
```

#### PayFlexAccount
*(kullanan gateway'ler: `PayFlexV4PosGateway`, `PayFlexCPV4PosGateway`)*

```java
PayFlexAccount account = new PayFlexAccount.Builder()
    .merchantId("000100000013506")
    .password("test12345")
    .terminalId("VP000579")
    .merchantType(PayFlexAccount.MERCHANT_TYPE_STANDARD)
    .build();
```

#### PayForAccount
*(kullanan gateway: `PayForPosGateway`)*

```java
PayForAccount account = new PayForAccount.Builder()
    .merchantId("085300000009704")
    .username("QNB_API_KULLANICI_3DPAY")
    .password("UcBN0")
    .storeKey("12345678")
    .mbrId(PayForAccount.MBR_ID_FINANSBANK)
    .build();
```

#### PosNetAccount
*(kullanan gateway'ler: `PosNetGateway`, `PosNetV1PosGateway`)*

```java
PosNetAccount account = new PosNetAccount.Builder()
    .merchantId("6700950031")
    .terminalId("67540050")
    .posNetId("27426")
    .storeKey("10,10,10,10,10,10,10,10,10,10,10,10,10,10,10,10")
    .build();
```

#### ToslaPosAccount
*(kullanan gateway: `ToslaPosGateway`)*

```java
ToslaPosAccount account = new ToslaPosAccount.Builder()
    .clientId("1000000494")
    .username("POS_ENT_TEST_001")
    .storeKey("POS_ENT_TEST_001!*!*")
    .build();
```

---

## Ödeme Modelleri

| Model | Enum | Açıklama |
|-------|------|----------|
| **NonSecure** | `PaymentModel.NON_SECURE` | 3D doğrulama olmadan direkt ödeme. Kart sunucu tarafında tahsil edilir. |
| **3D Secure** | `PaymentModel.THREE_D_SECURE` | Müşteri banka tarafından doğrulanır. Callback sonrasında ödeme sunucunuz tarafından tamamlanır. |
| **3D Pay** | `PaymentModel.THREE_D_PAY` | Müşteri banka tarafından doğrulanır. Ödemeyi banka gerçekleştirir. Sunucunuz yalnızca onaylar. |
| **3D Host** | `PaymentModel.THREE_D_HOST` | Müşteri kart bilgilerini bankanın barındırdığı sayfaya girer. Kart verisi sunucunuza hiç ulaşmaz. |
| **3D Pay Hosting** | `PaymentModel.THREE_D_PAY_HOSTING` | 3DPay'in ek hosting desteği olan varyantı (EstPos ailesi). |

**Temel farklar:**

- **NonSecure** modunda kart verisi sunucunuzdan geçer — PCI-DSS uyumluluğu zorunludur.
- **3D Secure**'da kullanıcı bankaya yönlendirilir, callback alınır ve ödeme sunucunuzdan tamamlanır.
- **3D Pay / 3D Host** modellerinde ödemeyi banka gerçekleştirir, siz yalnızca onay callback'i alırsınız.
- **3D Host**, üyeler için en güvenli modeldir: müşteri kart bilgisini hiçbir zaman sizin sayfanıza girmez.

---

## İşlem Tipleri

| Tip | Enum | Açıklama |
|-----|------|----------|
| Provizyon | `TransactionType.PAY_AUTH` | Standart anlık ödeme |
| Ön provizyon | `TransactionType.PAY_PRE_AUTH` | Tutarı bloke eder, tahsil etmez |
| Son provizyon | `TransactionType.PAY_POST_AUTH` | Önceden bloke edilen tutarı tahsil eder |
| İptal | `TransactionType.CANCEL` | Ödemeyi iptal eder (aynı gün, batch kapanmadan) |
| İade | `TransactionType.REFUND` | Batch kapandıktan sonra tutarı iade eder |
| Kısmi iade | `TransactionType.REFUND_PARTIAL` | Tahsil edilen tutarın bir bölümünü iade eder |
| Durum | `TransactionType.STATUS` | Sipariş durumunu sorgular |
| Sipariş geçmişi | `TransactionType.ORDER_HISTORY` | Siparişe ait işlem geçmişi |
| Geçmiş | `TransactionType.HISTORY` | Tüm işlem geçmişi |

---

## Kullanım Örnekleri

Tüm örnekler aynı pattern'ı izler:

1. `GatewayConfig` oluştur (gateway başına bir kez)
2. `Order` oluştur (her istek için)
3. `Card` oluştur (ödeme işlemleri için)
4. `Pos.Builder` ile gerekli parametreleri içeren `Pos` facade'ı oluştur
5. İşlem metodunu çağır (argümansız)
6. `pos.isSuccess()` kontrolü yap ve `pos.getResponse()` oku

### Direkt Ödeme

```java
Order order = new Order.Builder()
    .id("ORDER-001")
    .amount(new BigDecimal("150.00"))
    .currency(Enums.Currency.TRY)
    .installment(0)
    .ip("1.2.3.4")
    .email("customer@example.com")
    .successUrl("https://yoursite.com/success")
    .failUrl("https://yoursite.com/fail")
    .build();

Card card = new Card.Builder()
    .number("4355084355084358")
    .expireMonth("12")
    .expireYear("26")
    .cvv("000")
    .build();

Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .card(card)
    .txType(Enums.TransactionType.PAY_AUTH)
    .build();

pos.makeRegularPayment();

if (pos.isSuccess()) {
    Map<String, Object> response = pos.getResponse();
    String authCode = (String) response.get("auth_code");
    String transactionId = (String) response.get("transaction_id");
}
```

### Ön Provizyon

Kartı tahsil etmeden tutarı bloke eder. Daha sonra `makeRegularPostPayment()` ile çekilmelidir.

```java
Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .card(card)
    .txType(Enums.TransactionType.PAY_PRE_AUTH)
    .build();

pos.makeRegularPayment();
// Sipariş ID'sini sonraki capture için saklayın
```

### Son Provizyon (Capture)

Önceden ön provizyon yapılan tutarı tahsil eder. Kart **gerekmez**.

```java
Order order = new Order.Builder()
    .id("ORDER-001")           // ön provizyonda kullanılan aynı ID
    .amount(new BigDecimal("150.00"))
    .currency(Enums.Currency.TRY)
    .build();

Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .build();

pos.makeRegularPostPayment();
```

> **Not:** Son provizyon yalnızca `NonSecure` modunda desteklenir.
> Bazı gateway'ler (ör. PosNet), ön provizyon yanıtından alınan `hostLogKey` değerini
> `order.groupId()` üzerinden iletmenizi gerektirir.

### 3D Secure Ödeme

3D Secure iki adımdan oluşur:
1. Form oluştur ve müşteriyi bankaya yönlendir.
2. Banka callback'ini al ve ödemeyi tamamla.

**Adım 1 — Yönlendirme formu oluştur:**

```java
Order order = new Order.Builder()
    .id("ORDER-001")
    .amount(new BigDecimal("150.00"))
    .currency(Enums.Currency.TRY)
    .successUrl("https://yoursite.com/payment/callback")
    .failUrl("https://yoursite.com/payment/callback")
    .ip("1.2.3.4")
    .build();

Card card = new Card.Builder()
    .number("4355084355084358")
    .expireMonth("12")
    .expireYear("26")
    .cvv("000")
    .build();

Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .card(card)
    .model(Enums.PaymentModel.THREE_D_SECURE)
    .txType(Enums.TransactionType.PAY_AUTH)
    .build();

ThreeDFormData formData = pos.get3DFormData();
// formData.toHtmlForm() çıktısını HTTP yanıtınıza gömin
// Tarayıcı bu formu otomatik olarak bankanın 3D sayfasına gönderecektir
```

**Adım 2 — Banka callback'ini işle (callback URL'nize POST gelir):**

```java
// callbackData = bankadan gelen tüm POST parametreleri
Map<String, String> callbackData = /* istekten oku */;

Pos pos = new Pos.Builder()
    .config(config)
    .order(order)   // aynı siparişi yeniden oluştur (oturum/veritabanından)
    .card(card)     // son tahsil adımı için kart gerekebilir
    .txType(Enums.TransactionType.PAY_AUTH)
    .build();

pos.make3DPayment(callbackData);

if (pos.isSuccess()) {
    // Ödeme tamamlandı
}
```

> **Önemli:** 1. adımdan önce `order.getId()` ve tutarı oturumda veya veritabanında saklayın.
> Callback'te aynı siparişi yeniden oluşturmanız gerekir.

### 3D Pay Ödeme

3D Pay'de ödemeyi banka gerçekleştirir. Callback'inizin yalnızca sonucu onaylaması yeterlidir.

**Adım 1 — Yönlendirme formu oluştur:**

```java
Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .card(card)
    .model(Enums.PaymentModel.THREE_D_PAY)
    .txType(Enums.TransactionType.PAY_AUTH)
    .build();

ThreeDFormData formData = pos.get3DFormData();
```

**Adım 2 — Callback'i işle:**

```java
Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .txType(Enums.TransactionType.PAY_AUTH)
    .build();

pos.make3DPayPayment(callbackData);
```

### 3D Host Ödeme

3D Host'ta müşteri kart bilgilerini bankanın sayfasına girer. Sunucunuzdan kart verisi gerekmez.

**Adım 1 — Yönlendirme URL'si / formu oluştur:**

```java
Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .model(Enums.PaymentModel.THREE_D_HOST)
    .txType(Enums.TransactionType.PAY_AUTH)
    .build();

ThreeDFormData formData = pos.get3DFormData();
// Müşteriyi formData.getGatewayUrl() adresine yönlendirin
```

**Adım 2 — Callback'i işle:**

```java
Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .txType(Enums.TransactionType.PAY_AUTH)
    .build();

pos.make3DHostPayment(callbackData);
```

### İptal

Tamamlanmış bir ödemeyi iptal eder. Yalnızca **günlük batch kapanmadan önce** mümkündür.

```java
Order order = new Order.Builder()
    .id("ORDER-001")
    .amount(new BigDecimal("150.00"))
    .currency(Enums.Currency.TRY)
    .build();

Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .build();

pos.cancel();

if (pos.isSuccess()) {
    System.out.println("Sipariş iptal edildi.");
}
```

### İade

Müşteriye tutarı iade eder. Günlük batch kapandıktan sonra kullanılır.
Kısmi iade desteklendiğinden `amount` alanı zorunludur.

```java
Order order = new Order.Builder()
    .id("ORDER-001")
    .amount(new BigDecimal("150.00"))  // iade tutarı
    .currency(Enums.Currency.TRY)
    .build();

Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .build();

pos.refund();
```

**Kısmi iade** için amount'u iade etmek istediğiniz kısma ayarlayın:

```java
Order order = new Order.Builder()
    .id("ORDER-001")
    .amount(new BigDecimal("50.00"))  // kısmi iade tutarı
    .currency(Enums.Currency.TRY)
    .build();
```

### Durum Sorgulama

Bir siparişin mevcut durumunu sorgular.

```java
Order order = new Order.Builder()
    .id("ORDER-001")
    .amount(new BigDecimal("150.00"))
    .currency(Enums.Currency.TRY)
    .build();

Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .build();

pos.status();

Map<String, Object> response = pos.getResponse();
String status = (String) response.get("status");
```

### Sipariş Geçmişi

Bir siparişe ait tüm işlem geçmişini sorgular (tüm gateway'lerde desteklenmez).

```java
Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .build();

pos.orderHistory();
```

---

### Tarih Aralığı Geçmişi

Belirli bir tarih aralığındaki işlem geçmişini sorgular (GarantiPos, AkbankPos, ParamPos, PayFor, VakifKatilimPos tarafından desteklenir).

```java
Map<String, Object> data = new HashMap<>();
data.put("start_date", "2024-01-01");
data.put("end_date", "2024-01-31");

Pos pos = new Pos.Builder()
    .config(config)
    .build();

pos.history(data);
```

---

### Özel Sorgu

Ham banka isteği gönderir — KuveytPos hariç tüm gateway'lerde desteklenir.
`apiUrl` parametresi null ise gateway'in varsayılan API URL'si kullanılır.

```java
Map<String, Object> requestData = new HashMap<>();
requestData.put("TransactionType", "List");

Pos pos = new Pos.Builder()
    .config(config)
    .build();

pos.customQuery(requestData, null);

// Özel URL ile:
pos.customQuery(requestData, "https://custom.bank.api/query");
```

---

## Kart Modeli

```java
Card card = new Card.Builder()
    .number("4355084355084358")              // zorunlu, yalnızca rakam
    .expireMonth("12")                       // zorunlu, MM
    .expireYear("26")                        // zorunlu, YY
    .cvv("000")                              // zorunlu
    .holderName("John Doe")                  // opsiyonel
    .provider(Enums.CardProvider.VISA)       // bazı gateway'lerde zorunlu (aşağıya bakın)
    .type(Enums.CardType.CREDIT)             // opsiyonel, CREDIT veya DEBIT
    .build();
```

### Kart Sağlayıcı

`Enums.CardProvider`, kart markasını (ağını) temsil eder. Bazı gateway'ler bunu banka API'sine göndererek **zorunlu** tutar — `provider` null ise `CardTypeRequiredException` fırlatılır.

| Gateway | Zorunlu | Bankaya gönderilen değerler |
|---------|---------|----------------------------|
| **InterPos** | Evet | `VISA` → `"0"`, `MASTERCARD` → `"1"`, `AMERICAN_EXPRESS` → `"2"`, `TROY` → `"3"` |
| **KuveytPos** | Hayır (set edilmişse gönderilir) | `VISA` → `"Visa"`, `MASTERCARD` → `"MasterCard"`, `TROY` → `"Troy"` |
| **PayFlexV4Pos** | Hayır (set edilmişse gönderilir) | `VISA` → `"100"`, `MASTERCARD` → `"200"`, `TROY` → `"300"`, `AMERICAN_EXPRESS` → `"400"` |
| **PayFlexCPV4Pos** | Hayır (set edilmişse gönderilir) | `VISA` → `"100"`, `MASTERCARD` → `"200"`, `TROY` → `"300"`, `AMERICAN_EXPRESS` → `"400"` |
| Diğerleri | Kullanılmaz | — |

Desteklenen sağlayıcılar: `VISA`, `MASTERCARD`, `TROY`, `AMERICAN_EXPRESS`.

### Kart Tipi

`Enums.CardType`, finansman tipini (`CREDIT` veya `DEBIT`) temsil eder. Şu an hiçbir gateway bu alanı API isteğinde kullanmaz — yalnızca uygulama seviyesinde kullanılabilir.

---

## Sipariş Modeli

```java
Order order = new Order.Builder()
    .id("ORDER-001")                           // zorunlu — kendi sipariş ID'niz
    .amount(new BigDecimal("150.00"))           // zorunlu — 0'dan büyük olmalı
    .currency(Enums.Currency.TRY)              // opsiyonel — varsayılan TRY
    .installment(3)                            // opsiyonel — 0 = tek çekim
    .successUrl("https://yoursite.com/ok")     // 3D akışları için zorunlu
    .failUrl("https://yoursite.com/fail")      // 3D akışları için zorunlu
    .ip("1.2.3.4")                             // opsiyonel — müşteri IP'si
    .email("customer@example.com")             // opsiyonel
    .groupId("GROUP-001")                      // opsiyonel — bazı gateway'lerde son provizyon için
    .subMerchantId("SUB-001")                  // opsiyonel — marketplace alt üye işyeri
    .billingAddress(billingAddress)            // opsiyonel
    .shippingAddress(shippingAddress)          // opsiyonel
    .build();
```

**Adres modeli:**

```java
Address address = new Address.Builder()
    .fullName("John Doe")
    .city("Istanbul")
    .country("TR")
    .address("Atatürk Cad. No:1")
    .postCode("34000")
    .phoneNumber("+905001234567")
    .build();
```

---

## Yanıt İşleme

Tüm işlemler `pos.getResponse()` aracılığıyla `Map<String, Object>` döner.
Anahtarlar tüm gateway'lerde normalize edilmiştir:

| Anahtar | Tip | Açıklama |
|---------|-----|----------|
| `status` | String | `"approved"` veya `"declined"` |
| `error_code` | String | Banka hata kodu (başarısızlıkta) |
| `error_message` | String | Okunabilir hata mesajı (başarısızlıkta) |
| `order_id` | String | Kendi sipariş ID'niz |
| `transaction_id` | String | Banka işlem ID'si |
| `auth_code` | String | Yetkilendirme kodu |
| `ref_ret_num` | String | Banka referans / geri alma numarası |
| `amount` | String | Tahsil edilen tutar |
| `currency` | String | Para birimi kodu |
| `transaction_time` | String | İşlem zamanı |
| `proc_return_code` | String | Banka işlem dönüş kodu |

```java
pos.makeRegularPayment();

Map<String, Object> response = pos.getResponse();

if (pos.isSuccess()) {
    String authCode      = (String) response.get("auth_code");
    String transactionId = (String) response.get("transaction_id");
    String refRetNum     = (String) response.get("ref_ret_num");
} else {
    String errorCode    = (String) response.get("error_code");
    String errorMessage = (String) response.get("error_message");
}
```

---

## Hata Yönetimi

Tüm istisnalar `GatewayException`'ı (kendisi `RuntimeException`'ı genişletir) genişletir.
Hataları yakalamak için işlemleri try-catch içine alın:

```java
try {
    pos.makeRegularPayment();
} catch (UnsupportedPaymentModelException e) {
    // Gateway, istenen ödeme modelini desteklemiyor
} catch (UnsupportedTransactionTypeException e) {
    // Gateway, istenen işlem tipini desteklemiyor
} catch (HashMismatchException e) {
    // 3D callback hash doğrulaması başarısız — olası değiştirme girişimi
} catch (CardTypeRequiredException e) {
    // Gateway card.provider() alanının set edilmesini gerektiriyor — Kart Sağlayıcı tablosuna bakın
} catch (CardTypeNotSupportedException e) {
    // card.provider() set edilmiş ancak bu gateway tarafından desteklenmiyor
} catch (MissingParameterException e) {
    // Zorunlu parametre (config, order, vb.) set edilmemiş
} catch (GatewayNotFoundException e) {
    // Gateway sınıfı örneklenemedi
} catch (GatewayException e) {
    // Diğer gateway seviyesi hatalar
}
```

**İstisna hiyerarşisi:**

```
RuntimeException
├── GatewayException
│   ├── CardTypeNotSupportedException
│   ├── CardTypeRequiredException
│   ├── CryptException
│   ├── GatewayClassNullException
│   ├── GatewayNotFoundException
│   ├── HashMismatchException
│   ├── MissingParameterException
│   ├── UnsupportedPaymentModelException
│   └── UnsupportedTransactionTypeException
└── NotImplementedException (UnsupportedOperationException'ı genişletir)
```

> **`HashMismatchException`**: 3D callback işleme sırasında bankanın MAC/hash değeri yerel olarak
> hesaplanan değerle eşleşmediğinde fırlatılır. Bu durum olası bir güvenlik açığına işaret eder
> (ortadaki adam saldırısı veya değiştirilmiş yanıt). Bu tür istekleri her zaman loglayın ve reddedin.

---

## Ödeme Modelleri Arasındaki Farklar

### Hangi modeli ne zaman kullanmalı

| Model | Kart verisi sunucunuzda | Ödemeyi banka yapar | 3D doğrulama | PCI kapsamı |
|-------|------------------------|---------------------|--------------|-------------|
| NonSecure | Evet | Hayır | Hayır | Yüksek |
| 3D Secure | Evet | Hayır | Evet | Yüksek |
| 3D Pay | Evet | Evet | Evet | Orta |
| 3D Host | Hayır | Evet | Evet | Düşük |

- **NonSecure** en basit modeldir; ancak sunucunuz ham kart verisini işler — en yüksek PCI sorumluluğu.
- **3D Secure**'da doğrulama eklenir, ancak tahsili yine sunucunuz gerçekleştirir.
- **3D Pay** sorumluluğunuzu azaltır — ödemeyi banka yapar, siz yalnızca onaylarsınız.
- **3D Host** yeni entegrasyonlar için önerilir — kart giriş sayfasını banka barındırır, PCI kapsamınızı en aza indirir.

---

## İptal ve İade Arasındaki Farklar

| İşlem | Ne zaman | Tutar zorunlu mu |
|-------|----------|-----------------|
| **İptal** | Aynı gün, batch kapanmadan önce | Her zaman değil |
| **İade** | Batch kapandıktan sonra (ertesi gün ve sonrası) | Her zaman |

Aynı gün yapılan bir işlemi geçersiz kılmak için `cancel()` kullanın.
Batch işlendikten sonra geri ödeme için `refund()` kullanın.
Bazı gateway'ler kısmi iade destekler — iade edilecek kısmı `amount` alanına girin.

---

## Yetkilendirme Tipleri Arasındaki Farklar

| Tip | Tutar anında tahsil edilir | Sonra kart gerekir |
|-----|--------------------------|-------------------|
| **PAY_AUTH** (Provizyon) | Evet | Hayır |
| **PAY_PRE_AUTH** (Ön provizyon) | Hayır — yalnızca bloke | Hayır |
| **PAY_POST_AUTH** (Son provizyon) | Evet — ön provizyonu tahsil eder | Hayır |

**Tipik ön provizyon akışı:**

```
1. Müşteri sipariş verir → PAY_PRE_AUTH ile makeRegularPayment()
   → Tutar kartta bloke edilir, tahsil edilmez

2. Siparişi işler / kargolarsınız

3. Tahsil etmeye hazır olunca → PAY_POST_AUTH ile makeRegularPostPayment()
   → Bloke edilen tutar tahsil edilir

4. Tahsil öncesi sipariş iptal edilirse → cancel()
   → Blok kaldırılır
```

---

## Örnek Spring Boot Uygulaması

[pos-gateway-example](https://www.github.com/mewebstudio/pos-gateway-example) projesi, tüm gateway işlemlerini gösteren bağımsız bir Spring Boot 4.1.0 uygulamasıdır.

---

## Örnek Sunucuyu Çalıştırma

`pos-gateway-example` projesi, tüm gateway işlemlerini gösteren bağımsız bir Spring Boot 4.1.0 uygulamasıdır.

```bash
cd pos-gateway-example
mvn spring-boot:run
```

Sunucu `http://localhost:8080` adresinde başlar.

Ön provizyon yalnızca NonSecure modunda kullanılabilir. Müşteriyi anında tahsil etmeden
kartı doğrulamak ve fonu rezerve etmek istediğinizde idealdir.

---

## Lisans

MIT
