# Java Pos Gateway - Payment gateway library for Turkish banks.

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Maven Central](https://img.shields.io/maven-central/v/com.mewebstudio/pos-gateway)](https://central.sonatype.com/artifact/com.mewebstudio/pos-gateway)
[![Javadoc](https://javadoc.io/badge2/com.mewebstudio/pos-gateway/javadoc.svg)](https://javadoc.io/doc/com.mewebstudio/pos-gateway)

Java payment gateway library for Turkish virtual POS systems.

Provides a unified interface to 14 Turkish bank payment gateways through a single
`Pos` facade. Switch between banks or payment models with minimal code changes —
all responses are normalized to the same structure.

---

## Table of Contents

- [Supported Gateways](#supported-gateways)
- [Features](#features)
- [Requirements](#requirements)
- [Installation](#installation)
- [Quick Start](#quick-start)
- [Configuration](#configuration)
  - [GatewayConfig](#gatewayconfig)
  - [Account Credentials](#account-credentials)
- [Payment Models](#payment-models)
- [Transaction Types](#transaction-types)
- [Usage Examples](#usage-examples)
  - [Non-Secure Payment](#non-secure-payment)
  - [Pre-Authorization](#pre-authorization)
  - [Post-Authorization (Capture)](#post-authorization-capture)
  - [3D Secure Payment](#3d-secure-payment)
  - [3D Pay Payment](#3d-pay-payment)
  - [3D Host Payment](#3d-host-payment)
  - [Cancel](#cancel)
  - [Refund](#refund)
  - [Status Query](#status-query)
  - [Order History](#order-history)
  - [Date-Range History](#date-range-history)
  - [Custom Query](#custom-query)
- [Card Model](#card-model)
  - [Card Provider](#card-provider)
  - [Card Type](#card-type)
- [Order Model](#order-model)
- [Response Handling](#response-handling)
- [Exception Handling](#exception-handling)
- [Example Spring Boot Application](#example-spring-boot-application)
- [Running the Examples Server](#running-the-examples-server)
- [Differences Between Payment Models](#differences-between-payment-models)
- [Differences Between Cancel and Refund](#differences-between-cancel-and-refund)
- [Differences Between Authorization Types](#differences-between-authorization-types)

---

## Supported Gateways

| Gateway | Banks | Payment Models | Operations |
|---------|-------|----------------|------------|
| **EstPos**<br>*(Payten / Asseco)* | Akbank (legacy), TEB, İşbank, Şekerbank, Halkbank, Finansbank, Ziraat | NonSecure, 3DSecure, 3DPay, 3DHost, 3DPayHosting | Cancel, Refund, Status |
| **EstV3Pos**<br>*(Payten / Asseco SHA-512)* | Akbank (legacy), TEB, İşbank, Şekerbank, Halkbank, Finansbank, Ziraat | NonSecure, 3DSecure, 3DPay, 3DHost, 3DPayHosting | Cancel, Refund, Status |
| **AkbankPos**<br>*(New JSON API)* | Akbank | NonSecure, 3DSecure, 3DPay, 3DHost | Cancel, Refund |
| **GarantiPos** | Garanti BBVA | NonSecure, 3DSecure, 3DPay, 3DHost | Cancel, Refund, Status |
| **PayFlexV4Pos**<br>*(VPOS 7/24)* | VakıfBank, Ziraat, İşbank | NonSecure, 3DSecure, 3DPay, 3DHost | Cancel, Refund, Status |
| **PayFlexCPV4Pos**<br>*(Common Payment)* | VakıfBank, Ziraat, İşbank | 3DPay, 3DHost | — |
| **PosNet**<br>*(Yapı Kredi)* | Yapı Kredi | NonSecure, 3DSecure, 3DPay | Cancel, Refund, Status |
| **PosNetV1Pos**<br>*(JSON API)* | Albaraka Türk | NonSecure, 3DSecure, 3DHost | Cancel, Refund, Status |
| **PayFor**<br>*(QNB Finansbank)* | QNB Finansbank, Enpara, Ziraat Katılım | NonSecure, 3DSecure, 3DPay, 3DHost | Cancel, Refund, Status |
| **InterPos**<br>*(Denizbank)* | Denizbank | NonSecure, 3DSecure, 3DPay, 3DHost | Cancel, Refund, Status |
| **KuveytPos** | Kuveyt Türk | NonSecure, 3DSecure | Cancel, Refund, Status |
| **VakifKatilimPos** | Vakıf Katılım | NonSecure, 3DSecure, 3DHost | Cancel, Refund, Status |
| **ToslaPos**<br>*(formerly AKÖde)* | Tosla | NonSecure, 3DPay, 3DHost | Cancel, Refund, Status |
| **ParamPos** | Param | NonSecure, 3DSecure, 3DPay | Cancel, Refund, Status |

---

## Features

- **Single facade** — one `Pos` class for all 14 gateways
- **Builder pattern** — all operation parameters set at build time; method calls take no arguments
- **Normalized responses** — all gateways return the same `Map<String, Object>` response format
- **All payment models** — NonSecure, 3DSecure, 3DPay, 3DHost, 3DPayHosting
- **Full transaction support** — payment, pre-auth, post-auth, cancel, refund, status, order history
- **Installment payments** — set installment count on the Order
- **Multi-currency** — TRY, USD, EUR, GBP, and more (ISO 4217)
- **SLF4J logging** — plug in any SLF4J-compatible logger
- **Test mode** — `GatewayConfig.Builder.testMode(true)` routes to test endpoints

---

## Requirements

- Java 17+
- Maven 3.6+

**Dependencies** (declared in `pom.xml`, pulled automatically by Maven):

| Library | Version | Purpose |
|---------|---------|---------|
| `jackson-databind` | 2.18.x | JSON serialization / deserialization |
| `slf4j-api` | 2.0.x | Logging facade |
| `jakarta.xml.bind-api` | 4.0.x | XML binding (SOAP gateways) |
| `jaxb-runtime` | 4.0.x | JAXB runtime |

---

## Installation

### Build from source

```bash
git clone https://github.com/mewebstudio/pos-gateway.git
cd pos-gateway
mvn install -DskipTests
```

Then add the dependency to your project:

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

## Quick Start

```java
import com.mewebstudio.pos.Pos;
import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.gateway.EstPosGateway;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.account.EstPosAccount;

// 1. Build account credentials
EstPosAccount account = new EstPosAccount.Builder()
    .clientId("700655000200")
    .storeKey("SKEY2009")
    .username("ISBANKAPI")
    .password("ISBANK07")
    .build();

// 2. Build gateway configuration
GatewayConfig config = new GatewayConfig.Builder()
    .gatewayClass(EstPosGateway.class)
    .account(account)
    .endpoint(Enums.PaymentModel.NON_SECURE, "https://entegrasyon.asseco-see.com.tr/fim/api")
    .endpoint(Enums.PaymentModel.THREE_D_SECURE, "https://entegrasyon.asseco-see.com.tr/fim/est3Dgate")
    .testMode(true)
    .build();

// 3. Build order and card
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

// 4. Build Pos facade and pay
Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .card(card)
    .txType(Enums.TransactionType.PAY_AUTH)
    .build();

pos.makeRegularPayment();

if (pos.isSuccess()) {
    System.out.println("Payment successful!");
    System.out.println(pos.getResponse());
} else {
    System.out.println("Payment failed: " + pos.getResponse().get("error_message"));
}
```

---

## Configuration

### GatewayConfig

`GatewayConfig` holds the gateway class, account credentials, endpoint URLs per payment model,
and test mode flag. Build one config per bank and reuse it for all requests.

```java
GatewayConfig config = new GatewayConfig.Builder()
    .gatewayClass(GarantiPosGateway.class)        // required
    .account(account)                              // required
    .endpoint(Enums.PaymentModel.NON_SECURE,       "https://...")
    .endpoint(Enums.PaymentModel.THREE_D_SECURE,   "https://...")
    .endpoint(Enums.PaymentModel.THREE_D_PAY,      "https://...")
    .endpoint(Enums.PaymentModel.THREE_D_HOST,     "https://...")
    .testMode(true)                                // optional, default false
    .build();
```

At least one endpoint is required. If an endpoint for a specific model is not set,
the library falls back to the `NON_SECURE` endpoint.

### Account Credentials

Each gateway uses its own account class. All extend `AbstractBaseAccount` and follow
the same Builder pattern.

#### EstPosAccount
*(used by: `EstPosGateway`, `EstV3PosGateway`)*
*(banks: Akbank legacy, TEB, İşbank, Şekerbank, Halkbank, Finansbank, Ziraat)*

```java
EstPosAccount account = new EstPosAccount.Builder()
    .clientId("700655000200")   // Client/merchant ID
    .storeKey("SKEY2009")       // Store key for hash signing
    .username("ISBANKAPI")      // API username
    .password("ISBANK07")       // API password
    .language(Enums.Language.TR) // optional, default TR
    .build();
```

#### AkbankPosAccount
*(used by: `AkbankPosGateway`)*

```java
AkbankPosAccount account = new AkbankPosAccount.Builder()
    .merchantSafeId("2023090417500272654BD9A49CF07574")
    .terminalSafeId("2023090417500284633D137A249DBBEB")
    .secretKey("3230323330393034313735303032...")
    .build();
```

#### GarantiPosAccount
*(used by: `GarantiPosGateway`)*

```java
GarantiPosAccount account = new GarantiPosAccount.Builder()
    .terminalId("30691297")
    .merchantId("7000679")
    .storeKey("12345678")
    .username("PROVAUT")
    .password("123qweASD/")
    .refundUsername("PROVRFN")    // required for refund operations
    .refundPassword("123qweASD/") // required for refund operations
    .build();
```

#### KuveytPosAccount
*(used by: `KuveytPosGateway`, `VakifKatilimPosGateway`)*

```java
KuveytPosAccount account = new KuveytPosAccount.Builder()
    .merchantId("496")
    .customerId("400235")
    .username("apiuser")
    .storeKey("api123")
    .build();
```

#### InterPosAccount
*(used by: `InterPosGateway`)*

```java
InterPosAccount account = new InterPosAccount.Builder()
    .shopCode("3123")
    .username("DENIZTEST")
    .password("DENIZTEST123")
    .storeKey("gDg1N05sDgs1bPCFRr8JBfFDnxqBuSUn")
    .build();
```

#### ParamPosAccount
*(used by: `ParamPosGateway`)*

```java
ParamPosAccount account = new ParamPosAccount.Builder()
    .clientId("10738")
    .username("Test")
    .password("Test")
    .secretKey("0c13d406-873b-403b-9c09-a5766840d98c")
    .build();
```

#### PayFlexAccount
*(used by: `PayFlexV4PosGateway`, `PayFlexCPV4PosGateway`)*

```java
PayFlexAccount account = new PayFlexAccount.Builder()
    .merchantId("000100000013506")
    .password("test12345")
    .terminalId("VP000579")
    .merchantType(PayFlexAccount.MERCHANT_TYPE_STANDARD)
    .build();
```

#### PayForAccount
*(used by: `PayForPosGateway`)*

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
*(used by: `PosNetGateway`, `PosNetV1PosGateway`)*

```java
PosNetAccount account = new PosNetAccount.Builder()
    .merchantId("6700950031")
    .terminalId("67540050")
    .posNetId("27426")
    .storeKey("10,10,10,10,10,10,10,10,10,10,10,10,10,10,10,10")
    .build();
```

#### ToslaPosAccount
*(used by: `ToslaPosGateway`)*

```java
ToslaPosAccount account = new ToslaPosAccount.Builder()
    .clientId("1000000494")
    .username("POS_ENT_TEST_001")
    .storeKey("POS_ENT_TEST_001!*!*")
    .build();
```

---

## Payment Models

| Model | Enum | Description |
|-------|------|-------------|
| **NonSecure** | `PaymentModel.NON_SECURE` | Direct payment without 3D authentication. Card is charged server-side. |
| **3D Secure** | `PaymentModel.THREE_D_SECURE` | Customer authenticates with the bank. Your server processes the final payment after callback. |
| **3D Pay** | `PaymentModel.THREE_D_PAY` | Customer authenticates with the bank. Bank processes the payment directly. Your server only confirms. |
| **3D Host** | `PaymentModel.THREE_D_HOST` | Customer enters card details on the bank's hosted page. Your server never sees the card. |
| **3D Pay Hosting** | `PaymentModel.THREE_D_PAY_HOSTING` | Variant of 3DPay with additional hosting support (EstPos family). |

**Key differences:**

- In **NonSecure**, you must PCI-DSS compliant — card data passes through your server.
- In **3D Secure**, you redirect the user to the bank, receive a callback, and complete the payment from your server. If the 3D check fails, the library still attempts payment (configurable).
- In **3D Pay / 3D Host**, the bank handles the charge. You only receive a confirmation callback.
- **3D Host** is the safest for merchants: the customer never enters card data on your page.

---

## Transaction Types

| Type | Enum | Description |
|------|------|-------------|
| Authorization | `TransactionType.PAY_AUTH` | Standard immediate payment |
| Pre-authorization | `TransactionType.PAY_PRE_AUTH` | Blocks amount without charging |
| Post-authorization | `TransactionType.PAY_POST_AUTH` | Captures a pre-authorized amount |
| Cancel | `TransactionType.CANCEL` | Cancels a payment (same day, before batch close) |
| Refund | `TransactionType.REFUND` | Returns funds after batch close |
| Partial refund | `TransactionType.REFUND_PARTIAL` | Returns part of the charged amount |
| Status | `TransactionType.STATUS` | Queries order status |
| Order history | `TransactionType.ORDER_HISTORY` | Transaction history for an order |
| History | `TransactionType.HISTORY` | Full transaction history |

---

## Usage Examples

All examples follow the same pattern:

1. Build `GatewayConfig` (once per gateway)
2. Build `Order` (per request)
3. Build `Card` (for payment operations)
4. Build `Pos` via `Pos.Builder` with all needed parameters
5. Call the operation method (no arguments)
6. Check `pos.isSuccess()` and read `pos.getResponse()`

### Non-Secure Payment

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
    // Payment approved
    Map<String, Object> response = pos.getResponse();
    String authCode = (String) response.get("auth_code");
    String transactionId = (String) response.get("transaction_id");
}
```

### Pre-Authorization

Blocks the amount without charging the card. Must be captured later with `makeRegularPostPayment()`.

```java
Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .card(card)
    .txType(Enums.TransactionType.PAY_PRE_AUTH)
    .build();

pos.makeRegularPayment();
// Store order ID for later capture
```

### Post-Authorization (Capture)

Captures a previously pre-authorized amount. Card is **not** required.

```java
Order order = new Order.Builder()
    .id("ORDER-001")           // same ID used in pre-auth
    .amount(new BigDecimal("150.00"))
    .currency(Enums.Currency.TRY)
    .build();

Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .build();

pos.makeRegularPostPayment();
```

> **Note:** Post-authorization is only supported in `NonSecure` mode.
> Some gateways (e.g. PosNet) require the bank-assigned `hostLogKey` to be stored from the
> pre-auth response and passed as `order.groupId()`.

### 3D Secure Payment

3D Secure is a two-step flow:
1. Generate a form and redirect the customer to the bank.
2. Receive the bank callback and complete the payment.

**Step 1 — Generate redirect form:**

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
// Render formData.toHtmlForm() in your HTTP response
// The browser will auto-submit this form to the bank's 3D page
```

**Step 2 — Handle the bank callback (POST to your callback URL):**

```java
// callbackData = all POST parameters from the bank
Map<String, String> callbackData = /* read from request */;

Pos pos = new Pos.Builder()
    .config(config)
    .order(order)   // reconstruct the same order (e.g. from session/database)
    .card(card)     // card may be needed for the final charge step
    .txType(Enums.TransactionType.PAY_AUTH)
    .build();

pos.make3DPayment(callbackData);

if (pos.isSuccess()) {
    // Payment completed
}
```

> **Important:** Store `order.getId()` and the amount in your session or database
> before step 1. You need to reconstruct the same order in the callback.

### 3D Pay Payment

In 3D Pay, the bank handles the charge. Your callback only needs to confirm the result.

**Step 1 — Generate redirect form:**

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

**Step 2 — Handle callback:**

```java
Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .txType(Enums.TransactionType.PAY_AUTH)
    .build();

pos.make3DPayPayment(callbackData);
```

### 3D Host Payment

In 3D Host, the customer enters card details on the bank's page. No card data is needed from your server.

**Step 1 — Generate redirect URL/form:**

```java
Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .model(Enums.PaymentModel.THREE_D_HOST)
    .txType(Enums.TransactionType.PAY_AUTH)
    .build();

ThreeDFormData formData = pos.get3DFormData();
// Redirect customer to formData.getGatewayUrl()
```

**Step 2 — Handle callback:**

```java
Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .txType(Enums.TransactionType.PAY_AUTH)
    .build();

pos.make3DHostPayment(callbackData);
```

### Cancel

Cancels a completed payment. Only possible **before the daily batch closes**.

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
    System.out.println("Order cancelled.");
}
```

### Refund

Returns funds to the customer. Used after the daily batch closes.
The amount field is required because partial refunds are supported.

```java
Order order = new Order.Builder()
    .id("ORDER-001")
    .amount(new BigDecimal("150.00"))  // amount to refund
    .currency(Enums.Currency.TRY)
    .build();

Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .build();

pos.refund();
```

For a **partial refund**, set the amount to the portion you want to return:

```java
Order order = new Order.Builder()
    .id("ORDER-001")
    .amount(new BigDecimal("50.00"))  // partial refund amount
    .currency(Enums.Currency.TRY)
    .build();
```

### Status Query

Queries the current status of an order.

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

### Order History

Queries the full transaction history for an order (not supported by all gateways).

```java
Pos pos = new Pos.Builder()
    .config(config)
    .order(order)
    .build();

pos.orderHistory();
```

---

### Date-Range History

Queries the transaction history for a date range (supported by GarantiPos, AkbankPos, ParamPos, PayFor, VakifKatilimPos).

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

### Custom Query

Sends a raw bank request — supported by all gateways except KuveytPos.
If `apiUrl` is null, the gateway's default API URL is used.

```java
Map<String, Object> requestData = new HashMap<>();
requestData.put("TransactionType", "List");

Pos pos = new Pos.Builder()
    .config(config)
    .build();

pos.customQuery(requestData, null);

// With a custom URL:
pos.customQuery(requestData, "https://custom.bank.api/query");
```

---

## Card Model

```java
Card card = new Card.Builder()
    .number("4355084355084358")              // required, digits only
    .expireMonth("12")                       // required, MM
    .expireYear("26")                        // required, YY
    .cvv("000")                              // required
    .holderName("John Doe")                  // optional
    .provider(Enums.CardProvider.VISA)       // required by some gateways (see below)
    .type(Enums.CardType.CREDIT)             // optional, CREDIT or DEBIT
    .build();
```

### Card Provider

`Enums.CardProvider` represents the card brand (network). Some gateways send this to the bank API
and **require** it — if `provider` is null, a `CardTypeRequiredException` is thrown.

| Gateway | Required | Values sent to bank |
|---------|----------|---------------------|
| **InterPos** | Yes | `VISA` → `"0"`, `MASTERCARD` → `"1"`, `AMERICAN_EXPRESS` → `"2"`, `TROY` → `"3"` |
| **KuveytPos** | No (sent if set) | `VISA` → `"Visa"`, `MASTERCARD` → `"MasterCard"`, `TROY` → `"Troy"` |
| **PayFlexV4Pos** | No (sent if set) | `VISA` → `"100"`, `MASTERCARD` → `"200"`, `TROY` → `"300"`, `AMERICAN_EXPRESS` → `"400"` |
| **PayFlexCPV4Pos** | No (sent if set) | `VISA` → `"100"`, `MASTERCARD` → `"200"`, `TROY` → `"300"`, `AMERICAN_EXPRESS` → `"400"` |
| All others | Not used | — |

Available providers: `VISA`, `MASTERCARD`, `TROY`, `AMERICAN_EXPRESS`.

### Card Type

`Enums.CardType` represents the funding type (`CREDIT` or `DEBIT`). No gateway currently uses this
field in the API request — it is available for application-level logic only.

---

## Order Model

```java
Order order = new Order.Builder()
    .id("ORDER-001")                           // required — your merchant order ID
    .amount(new BigDecimal("150.00"))           // required — must be > 0
    .currency(Enums.Currency.TRY)              // optional — default TRY
    .installment(3)                            // optional — 0 = single payment
    .successUrl("https://yoursite.com/ok")     // required for 3D flows
    .failUrl("https://yoursite.com/fail")      // required for 3D flows
    .ip("1.2.3.4")                             // optional — customer IP
    .email("customer@example.com")             // optional
    .groupId("GROUP-001")                      // optional — used for post-auth on some gateways
    .subMerchantId("SUB-001")                  // optional — marketplace sub-merchant
    .billingAddress(billingAddress)            // optional
    .shippingAddress(shippingAddress)          // optional
    .build();
```

**Address model:**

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

## Response Handling

All operations return a `Map<String, Object>` via `pos.getResponse()`.
The keys are normalized across all gateways:

| Key | Type | Description |
|-----|------|-------------|
| `status` | String | `"approved"` or `"declined"` |
| `error_code` | String | Bank error code (on failure) |
| `error_message` | String | Human-readable error (on failure) |
| `order_id` | String | Your merchant order ID |
| `transaction_id` | String | Bank transaction ID |
| `auth_code` | String | Authorization code |
| `ref_ret_num` | String | Bank reference/retrieval number |
| `amount` | String | Charged amount |
| `currency` | String | Currency code |
| `transaction_time` | String | Transaction timestamp |
| `proc_return_code` | String | Bank processing return code |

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

## Exception Handling

All exceptions extend `GatewayException` (itself extending `RuntimeException`).
Wrap operations in try-catch to handle them:

```java
try {
    pos.makeRegularPayment();
} catch (UnsupportedPaymentModelException e) {
    // Gateway does not support the requested payment model
} catch (UnsupportedTransactionTypeException e) {
    // Gateway does not support the requested transaction type
} catch (HashMismatchException e) {
    // 3D callback hash verification failed — possible tampering
} catch (CardTypeRequiredException e) {
    // Gateway requires card.provider() to be set — see Card Provider table
} catch (CardTypeNotSupportedException e) {
    // card.provider() is set but not supported by this gateway
} catch (MissingParameterException e) {
    // Required parameter (config, order, etc.) was not set
} catch (GatewayNotFoundException e) {
    // Gateway class could not be instantiated
} catch (GatewayException e) {
    // Any other gateway-level error
}
```

**Exception hierarchy:**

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
└── NotImplementedException (extends UnsupportedOperationException)
```

> **`HashMismatchException`**: Thrown during 3D callback processing when the bank's
> MAC/hash does not match the locally computed value. This indicates a potential
> security issue (man-in-the-middle or tampered response). Always log and reject
> such requests.

---

## Differences Between Payment Models

### When to use which model

| Model | Card data on your server | Bank handles charge | 3D authentication | PCI scope |
|-------|--------------------------|---------------------|-------------------|-----------|
| NonSecure | Yes | No | No | High |
| 3D Secure | Yes | No | Yes | High |
| 3D Pay | Yes | Yes | Yes | Medium |
| 3D Host | No | Yes | Yes | Low |

- **NonSecure** is the simplest but your server handles raw card data — highest PCI responsibility.
- **3D Secure** adds authentication but your server still completes the charge.
- **3D Pay** reduces your responsibility — the bank charges the card, you just confirm.
- **3D Host** is recommended for new integrations — the bank hosts the card entry page, minimizing your PCI scope.

---

## Differences Between Cancel and Refund

| Operation | When | Amount required |
|-----------|------|-----------------|
| **Cancel** | Same day, before daily batch closes | Not always required |
| **Refund** | After batch closes (next day and beyond) | Always required |

Use `cancel()` to void a transaction on the same day it was made.
Use `refund()` to return funds after the batch has been processed.
Some gateways support partial refunds — set the `amount` field to the portion to return.

---

## Differences Between Authorization Types

| Type | Amount charged immediately | Card required later |
|------|---------------------------|---------------------|
| **PAY_AUTH** (Authorization) | Yes | No |
| **PAY_PRE_AUTH** (Pre-authorization) | No — blocked only | No |
| **PAY_POST_AUTH** (Post-authorization) | Yes — captures pre-auth | No |

**Typical pre-auth flow:**

```
1. Customer places order → makeRegularPayment() with PAY_PRE_AUTH
   → Amount is blocked on the card, not charged

2. You process/ship the order

3. When ready to charge → makeRegularPostPayment() with PAY_POST_AUTH
   → Blocked amount is actually charged

4. If order is cancelled before capture → cancel()
   → Block is released
```

---

## Example Spring Boot Application

The [pos-gateway-example](https://github.com/mewebstudio/pos-gateway-example) project is a standalone Spring Boot 4.1.0 application demonstrating all gateway operations.

---

## Running the Examples Server

The `pos-gateway-example` project is a standalone Spring Boot 4.1.0 application demonstrating all gateway operations.

```bash
cd pos-gateway-example
mvn spring-boot:run
```

The server starts on `http://localhost:8080`.

Pre-auth is only available in NonSecure mode. It is useful when you want to
verify the card and reserve funds without immediately charging the customer.

---

## License

MIT
