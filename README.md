# Destination IPS Operator

**Direct participant in the NexusPay Scheme** (e.g. UPI in India, FAST in Singapore). Asks the Destination SAP to review (step 7), sends the instruction to the Destination PSP (step 9), then settles S$135.67 from the FXP's account to the Destination PSP (step 11). Runs or connects the proxy service (e.g. PayNow).

> The domestic instant payment system in the receiving country: answers proxy/account resolution, settles the destination leg from the FXP's account and delivers the payment to the Destination PSP.

Part of the **NexusPay** proof of concept: a multilateral instant cross-border payment scheme that implements the BIS Innovation Hub **Project Nexus** specification on **Hyperledger Fabric**. Each participant in a Nexus payment is a separate repository.

**Status:** specification, ready for implementation · **Owner:** NexusPay Technical Operator · **Contact:** teamnexuspay@gmail.com

---

## 1. Where this repo fits

| Repo | Participant |
|---|---|
| [`nexuspay-gateway`](https://github.com/teamnexuspay/nexuspay-gateway) | NexusPay hub: Drunix ledger platform (a Hyperledger Fabric fork), the `nexuspay` chaincode, the Source and Destination Gateways and the network configuration ([`nexuspay-network/`](https://github.com/teamnexuspay/nexuspay-gateway/tree/main/nexuspay-network)) |
| [`source-psp`](https://github.com/teamnexuspay/source-psp) | Source PSP |
| [`source-ips-operator`](https://github.com/teamnexuspay/source-ips-operator) | Source IPS Operator |
| [`fxp`](https://github.com/teamnexuspay/fxp) | FX Provider (FXP) |
| [`source-sap`](https://github.com/teamnexuspay/source-sap) | Source SAP |
| [`destination-ips-operator`](https://github.com/teamnexuspay/destination-ips-operator) | Destination IPS Operator **← this repo** |
| [`destination-sap`](https://github.com/teamnexuspay/destination-sap) | Destination SAP |
| [`destination-psp`](https://github.com/teamnexuspay/destination-psp) | Destination PSP |

**The 13-step payment** (2024 worked example in the spec: EUR → SGD, €100 debited, rate 1.3774, S$135 credited). NexusPay holds no funds: it coordinates two domestic instant payments (steps 3 and 11), and the chaincode confirms within 60 seconds or reverses.

```mermaid
sequenceDiagram
    participant SP as Source PSP
    participant SI as Source IPS
    participant SS as Source SAP (FXP's EUR a/c)
    participant N as NexusPay gateways (Fabric)
    participant FX as FXP
    participant DI as Destination IPS
    participant DS as Destination SAP (FXP's SGD a/c)
    participant DP as Destination PSP
    Note over SP,DP: Before step 1: reference data, quotes, acmt.023/acmt.024 proxy resolution, Sender confirms
    SP->>SP: 1. Debit Sender €100 (keeps €1.50 fee)
    SP->>SI: 2. pacs.008
    SI->>SS: 3. Settle €98.50: Source PSP → FXP's EUR account
    SI->>N: 4. Forward pacs.008 to the Source Gateway
    N->>N: 5. Look up quote, apply 1.3774 → S$135.67, transform agents
    N->>DI: 6. Forward pacs.008 to the Destination IPS
    DI->>DS: 7. Send to the Destination SAP for review
    DS-->>DI: 8. FXP has the funds: approve payout
    DI->>DP: 9. pacs.008 for acceptance
    DP-->>DI: 10. Accept
    DI->>DP: 11. Settle S$135.67: FXP's SGD account → Destination PSP
    DP->>DP: 12. Deduct S$0.67 fee, credit Recipient S$135
    DP-->>SP: 13. pacs.002 back via Destination IPS → NexusPay → Source IPS, Sender told
    N-->>FX: Payment notification (callback)
```

## 2. Role

The Destination IPSO connects **directly** to NexusPay and hosts the receiving endpoints for the messages NexusPay delivers. It runs or connects the country's proxy service (Proxy Directory Operator) for `acmt.023`, asks the Destination SAP to review each payment, gets the Destination PSP's acceptance, then settles from the FXP's account to the Destination PSP and returns the `pacs.002`.

**How it connects:** **directly** to the NexusPay gateway (hosted ISO 20022 endpoints, Operations API, connectivity), and to `destination-sap`, `destination-psp` and the proxy directory.

## 3. Responsibilities

1. Host endpoints for `pacs.008`, `pacs.002`, `pacs.028`, `acmt.023`, `acmt.024`, `camt.056`, `admi.002`, `admi.004` delivered by NexusPay.
2. Resolve `acmt.023`: query the proxy directory or the Destination PSP for account verification; return `acmt.024` with the masked display name per masking rules.
3. **Step 7:** on the `pacs.008` from NexusPay (step 6), validate, translate if needed and send it to the FXP's Destination SAP for review; wait for its approval (step 8).
4. **Step 9:** forward the instruction to the Destination PSP for acceptance; receive its acceptance (step 10).
5. **Step 11:** settle the destination leg: move the amount (S$135.67 in the example) from the FXP's account at the Destination SAP to the Destination PSP (method agreed with the SAP, spec 11.5.2).
6. **Step 13:** return the Destination PSP's `pacs.002` (ACCC / RJCT) to NexusPay within the SLA; if the SAP or PSP rejects, nothing is settled.
7. Run or connect the country's **proxy service** (e.g. PayNow) for `acmt.023` resolution.
8. Receive `camt.056` from Nexus when a High-Priority payment ran out of time (default reason `DS24`), stop it, and optionally confirm with `camt.029`; answer `pacs.028`.
9. Host Heartbeat and Health check; publish availability via `admi.004`.
10. Use the Operations API for reconciliation and support.

## 4. Interfaces

The full contract, with XSD-valid samples of every message in and out, is [`service/src/main/resources/static/openapi.yaml`](service/src/main/resources/static/openapi.yaml), shown first on `/swagger-ui.html`. What this operator sends to NexusPay and to the SAP and PSP is documented there as callbacks.

| Direction | Interface | Purpose |
|---|---|---|
| Hosts for NexusPay | `POST /iso20022/pacs008`, `/acmt023`, `/pacs028`, `/camt056`, `/pacs002`, `/admi002`, `/admi004`, `/camt054` | Receive messages from the gateway: XSD check (400), 202, processed in the background, one per Message ID |
| Calls NexusPay | `POST /v1/iso20022/pacs002`, `/acmt024`, `/camt029`, `/admi002` | Asynchronous answers |
| Domestic | Proxy directory (PDO) lookup | Proxy → account + name (simulated directory in the prototype) |
| Domestic | `destination-sap`: `POST /iso20022/pacs008` review (steps 7–8), `/iso20022/pacs002` final status | Synchronous, 5 s; no answer = `AB06` |
| Domestic | `destination-psp`: `POST /iso20022/pacs008` acceptance (9–10), `/iso20022/pacs002` final status | Synchronous, 10 s; no answer = `AB05` |
| Hosts | `GET /v1/connectivity/heartbeat`, `POST /v1/connectivity/health`, `/ops/payments`, `/ops/payments/{uetr}`, `/ops/settlement/accounts`, `/ops/availability`, `/ops/outbox` | Connectivity and operations |

### Implemented in the prototype

| Flow | What happens |
|---|---|
| Payment (steps 6–13) | pacs.008 → currency and member PSP checks (`AM03`, `AGNT`) → SAP review (simulated: FX provider account `IntrmyAgt2Acct` must exist `AC03` and hold the amount `AM04`, which is reserved) → PSP acceptance (simulated: creditor account must exist `AC03` and be open `AC04`) → settlement SAP → PSP and recipient credit → pacs.002 ACCC (with `FctvIntrBkSttlmDt`) or RJCT + reason, `InstgAgt` = whoever decided, `InstdAgt` = Source PSP. A rejection or cancellation moves no money. |
| Duplicates | Same Message ID: 202 `DUPLICATE`, not processed again. Same UETR under another Message ID: `DUPLICATE_UETR`, never credited twice. |
| Resolution | acmt.023 → simulated proxy directory → acmt.024 with real name (Pty/Nm) and display name (Acct/Nm: the holder's, or masked `W** L***`); not found `BE23` (proxy) / `AC01` (account verification); closed `AC04`. |
| Status request | pacs.028 → the payment's pacs.002 again; PDNG while in progress (NORM only); unknown UETR → admi.002 `AG09`. |
| Cancellation | camt.056 → payment stopped if not ended (reservation released, no pacs.002) and camt.029 `CNCL`; already ended → `RJCR`; unknown → admi.002 `AG09`. |
| NexusPay notices | admi.002 rejects recorded on the payment (`delivery: REJECTED_BY_NEXUS_<code>`); admi.004 events listed at `/ops/availability`; camt.054 and leg-5 pacs.002 journaled. |
| Undelivered answers | If the hub is not configured, unreachable or refuses, the message is kept at `/ops/outbox`; NexusPay's pacs.028 brings the status again. |

**Prototype stand-ins.** `destination-sap` and `destination-psp` have no code yet, so without `DESTINATION_SAP_URL` / `DESTINATION_PSP_URL` the operator simulates them from `nexuspay.simulation` in `application.yaml`: FX provider accounts `FXPSGD0001`–`0003` (SGD 1,000,000 each) and `FXPSGD0009` (SGD 10, to show `AM04`); recipient `1234567890` Tan Wei Ling (`+65-91234567`, display name "Wei Ling T."), `2234567890` Lim Ah Kow (`+65-81234567`, masked), `9999999999` closed. Setting a URL switches that participant to the real service.

**Modes** (every profile `local`, `mock`, `demo` uses the in-memory database):

| Mode | Marked by | Here |
|---|---|---|
| Mock | `X-Test-Mode: true` | Stubbed by the caller, so it never arrives; if it does: 400 `TE004 MOCK_NOT_ALLOWED`. |
| Demo | `X-Demo-Mode: true` | Real processing in a separate in-memory demo book; every message it causes (to NexusPay, SAP, PSP) is marked demo. |
| Live | no header | Real processing in the live book. |

**Settings**

| Variable | Default | Meaning |
|---|---|---|
| `NEXUSPAY_GATEWAY_URL` | empty | NexusPay destination gateway. Empty: answers go to `/ops/outbox`. |
| `NEXUSPAY_SSL_BUNDLE` | empty | Spring SSL bundle for mTLS to a real hub (it identifies the operator by certificate). |
| `DESTINATION_SAP_URL`, `DESTINATION_SAP_BIC` | empty, `DSTSSGSGXXX` | Real Destination SAP; empty = simulated. |
| `DESTINATION_PSP_URL` | empty | Real Destination PSP `DSTPSGSGXXX`; empty = simulated. More PSPs: `nexuspay.psps.<BIC>`. |
| `OPERATOR_BIC`, `CLEARING_SYSTEM`, `CURRENCY` | `DIPSSGSGXXX`, `FST`, `SGD` | This IPS. |

## 5. Data contract

Source of truth: **Nexus Message Specifications** (`2026-10-29-Nexus-Message-Specifications-final.xlsx`, Nexus Message Guidelines, all messages in draft), extracted to [`contracts/`](contracts/): `CONTRACTS.md` (required fields and reject rules per message) and one CSV per message and direction. The guidelines govern **IPSO ↔ Nexus** messages; for this PoC every IPSO also applies them to its own PSPs and SAPs, so all repos share one data model. Status legend (CPMI): **M** mandatory · **RC** recommended · **C** conditional · **O** optional · **N** must not be present (rejected).

| Message (spec sheet) | Direction | What it must do |
|---|---|---|
| `pacs.008` (Nexus to IPSO) | Receives | Transformed instruction: amounts in **destination currency**, `InstgAgt` = Destination SAP, `InstdAgt` = Destination PSP, `IntrmyAgt2` = Destination SAP, `PrvsInstgAgt1` = Source SAP, Nexus `MsgId`. Route to SAP review (step 7) and PSP acceptance (step 9) |
| `pacs.002` (IPSO to Nexus) | Sends | `TxSts` from Destination PSP / SAP: `ACCC`, `ACWP` (5-leg only), `BLCK`, `RJCT` (+ `Rsn/Cd`, mandatory), `PDNG` (**NORM only**). `OrgnlMsgId` + `OrgnlUETR` must match an open `pacs.008` (else `admi.002 AG09`). `FctvIntrBkSttlmDt/Dt` mandatory for `ACCC`/`ACWP`. `InstgAgt` = D-SAP or D-PSP, `InstdAgt` = Source PSP |
| `acmt.023` (Nexus to IPSO) / `acmt.024` (IPSO to Nexus) | Receives / sends | Proxy lookup or account verification against its proxy service (e.g. PayNow); boolean result is case-sensitive |
| `camt.056` (Nexus to IPSO) | Receives | Nexus cancels a **High-Priority** payment whose time limit expired (default reason `DS24`) |
| `camt.029` (IPSO to Nexus) | Sends (optional) | Confirms the cancellation (`Sts/Conf`, ExternalInvestigationExecutionConfirmation1Code) |
| `pacs.028` (Nexus to IPSO) | Receives | Nexus asks for the status of a payment whose time limit (TNNP) expired; answer with the `pacs.002` |
| `camt.054`, `admi.004`, `admi.002` | Receives / both | Daily reconciliation, availability (inbound codes `PIDN`/`SIDN`/`UIDN`/`EIDN`/`CIDN`; broadcasts `PNDN`… for Nexus and `PDDN`… for a destination, with `DESTINATION_IMPACTED`), technical rejects |

**Schemas and samples for this repo** (in [`contracts/xsd/`](contracts/xsd/) and [`contracts/samples/`](contracts/samples/); check a message with `python contracts/tools/validate.py inbound|outbound file.xml`):

| Schema | Direction | Used for |
|---|---|---|
| [`pacs.008.001.13_Nexus_outbound.xsd`](contracts/xsd/pacs.008.001.13_Nexus_outbound.xsd) · [sample](contracts/samples/pacs.008.001.13_outbound.xml) | Nexus → IPSO | Leg 2 transformed instruction (destination currency, destination agents) |
| [`pacs.002.001.15_Nexus_inbound.xsd`](contracts/xsd/pacs.002.001.15_Nexus_inbound.xsd) · [sample](contracts/samples/pacs.002.001.15_inbound.xml) | IPSO → Nexus | Leg 3 status from the destination side |
| [`acmt.023.001.04_Nexus_outbound.xsd`](contracts/xsd/acmt.023.001.04_Nexus_outbound.xsd) · [sample](contracts/samples/acmt.023.001.04_outbound.xml) | Nexus → IPSO | Request forwarded to the destination side |
| [`acmt.024.001.04_Nexus_inbound.xsd`](contracts/xsd/acmt.024.001.04_Nexus_inbound.xsd) · [sample](contracts/samples/acmt.024.001.04_inbound.xml) | IPSO → Nexus | Answer from the destination side |
| [`pacs.028.001.06_Nexus_outbound.xsd`](contracts/xsd/pacs.028.001.06_Nexus_outbound.xsd) · [sample](contracts/samples/pacs.028.001.06_outbound.xml) | Nexus → IPSO | Nexus asks the Destination IPS when no status arrived in time |
| [`camt.056.001.11_Nexus_outbound.xsd`](contracts/xsd/camt.056.001.11_Nexus_outbound.xsd) · [sample](contracts/samples/camt.056.001.11_outbound.xml) | Nexus → IPSO | Cancellation of an expired HIGH-priority payment (DS24) |
| [`camt.029.001.13_Nexus_inbound.xsd`](contracts/xsd/camt.029.001.13_Nexus_inbound.xsd) · [sample](contracts/samples/camt.029.001.13_inbound.xml) | IPSO → Nexus | Optional confirmation of that cancellation |
| [`camt.054.001.13_Nexus_outbound.xsd`](contracts/xsd/camt.054.001.13_Nexus_outbound.xsd) · [sample](contracts/samples/camt.054.001.13_outbound.xml) | Nexus → IPSO | Daily reconciliation report |
| [`admi.004.001.02_Nexus_inbound.xsd`](contracts/xsd/admi.004.001.02_Nexus_inbound.xsd) · [sample](contracts/samples/admi.004.001.02_inbound.xml) | IPSO → Nexus | Own downtime: PIDN, SIDN, UIDN, EIDN, CIDN |
| [`admi.004.001.02_Nexus_outbound.xsd`](contracts/xsd/admi.004.001.02_Nexus_outbound.xsd) · [sample](contracts/samples/admi.004.001.02_outbound.xml) | Nexus → IPSO | Downtime broadcast (Nexus or a destination IPS) |
| [`admi.002.001.01_Nexus_inbound.xsd`](contracts/xsd/admi.002.001.01_Nexus_inbound.xsd) · [sample](contracts/samples/admi.002.001.01_inbound.xml) | IPSO → Nexus | Technical reject of a message Nexus delivered |
| [`admi.002.001.01_Nexus_outbound.xsd`](contracts/xsd/admi.002.001.01_Nexus_outbound.xsd) · [sample](contracts/samples/admi.002.001.01_outbound.xml) | Nexus → IPSO | Technical reject of a message it sent |

An XSD failure is refused at the gateway with **HTTP 400**; after **HTTP 202**, rule failures come back as `admi.002` (`FF02`, `AG09`, `DS28`) and business failures as `pacs.002 RJCT` (payments) or a negative `acmt.024` (resolution).

**Rules from the XSDs that matter here:**

- **pacs.008 you receive (Leg 2):** amount already converted (source amount × rate, ROUND_HALF_UP), `UnitCcy`/`QtdCcy` always present, `ClrSys/Cd` = your clearing system, `InstgAgt` = Destination SAP, `InstdAgt` = Destination PSP, `PrvsInstgAgt1(Acct)` = Source SAP and FXP EUR account, `IntrmyAgt2(Acct)` = Destination SAP and FXP SGD account.
- **pacs.002 you send (Leg 3):** `OrgnlMsgId` + `OrgnlUETR` must match an open Leg 2 pacs.008 (`admi.002 AG09` otherwise); `PDNG` only for NORM payments; `StsRsnInf` mandatory for `RJCT`, optional for `PDNG`, absent otherwise; `FctvIntrBkSttlmDt/Dt` mandatory for `ACCC`/`ACWP`. `InstgAgt` = whoever decided (Destination SAP or PSP), `InstdAgt` = Source PSP.
- **acmt.023 you receive:** the Assignee is you, or, for an account verification after a proxy resolution, the creditor agent the proxy service returned. **acmt.024 you send:** `Rsn` only when `Vrfctn = false`; `UpdtdPtyAndAcctId` (name, account, agent) mandatory when `true`, or when `false` with `PN02`; `OrgnlId` = the request's Verification ID.
- **pacs.028 from Nexus** arrives when your status did not come within the time limit (TNNP); **camt.056** when a HIGH-priority payment expired (TNHP, default reason `DS24`): stop it and optionally confirm with **camt.029** (`Sts/Conf`, Message ID `…NXCA291…`).
- **admi.004 broadcasts** from Nexus: `PNDN`/`SNDN`/`UNDN`/`ENDN`/`CNDN` for Nexus itself, `PDDN`/`SDDN`/`UDDN`/`EDDN`/`CDDN` for a destination IPS, with `DESTINATION_IMPACTED=<country>`; hold or reject new payments to that destination while it is down.

## 6. Flows to implement

1. **Resolution:** `acmt.023` → PDO / PSP → `acmt.024` (account found, masked name; or reason code).
2. **Payment:** `pacs.008` (step 6) → SAP review (7) → SAP approves (8) → PSP for acceptance (9) → PSP accepts (10) → settle FXP account → PSP (11) → PSP credits Recipient (12) → `pacs.002 ACCC` → NexusPay (13).
3. **Reject:** PSP RJCT or validation failure → reverse → `pacs.002 RJCT` with ISO reason.
4. **Cancellation / status:** `camt.056`, `pacs.028`.

## 7. Data it owns

- Domestic settlement accounts (Destination SAP, Destination PSP).
- Message journal keyed by UETR.
- Proxy directory adapter configuration, masking rules.
- Code and format mapping tables.

## 8. Errors, exceptions and timeouts

- PSP does not answer in time → `pacs.002 RJCT` (`AB05`-type timeout) before the 60-second window closes.
- Insufficient FXP balance at Destination SAP → reject, never partially pay.
- Duplicate `pacs.008` (same UETR) → no second credit.

## 9. On NexusPay (Hyperledger Fabric)

- The Destination IPSO is a **Fabric organisation**; the chaincode delivers the transformed `pacs.008` (destination agents and currency) to its endpoint.
- Its `pacs.002` closes the payment on the ledger and triggers the FXP callback and the source-side `pacs.002`.

## Shared rules (apply to every repo)

| Rule | Requirement |
|---|---|
| Message standard | ISO 20022 2025 release: `pacs.008.001.13`, `pacs.002.001.15`, `acmt.023.001.04`, `acmt.024.001.04`, `pacs.028.001.06`, `camt.054.001.13`, `camt.056.001.11`, `camt.029.001.13`, `admi.002.001.01`, `admi.004.001.02` (`pacs.004.001.14` defined for future use only). Validate against the Nexus inbound/outbound XSDs. |
| Message ID | 35 characters: `YYYYMMDD` + `N` + `X` + type (`PS08`, `PS02`, `PS28`, `AC23`, `AC24`, `CA54`, `CA56`, `CA29`) + purpose digit (`1` default / proxy, `2` account verification) + 8-char sender sequence + 11-char sender ID (BIC-11 or Nexus-assigned) + `X`; date today or yesterday (UTC); unique per sender. |
| Payment ID | Every payment carries a **UETR** (UUID v4, RFC 4122), unchanged end to end and repeated in every `pacs.002` and any return. |
| Time | **UTC** in all messages, logs and APIs, millisecond precision `YYYY-MM-DDThh:mm:ss.sssZ`; numeric offsets are rejected. |
| Codes | ISO 20022 External Code Set only, in `<Cd>` (status, reason, proxy type, purpose). `<Prtry>` is rejected. |
| One payment per message | `NbOfTxs` = 1; `ChrgBr` = `DEBT`; two `ChrgsInf` lines (Source PSP fee, Destination PSP fee). |
| Character set | Restricted Latin set (CPMI). Identifiers must not start/end with `/` or contain `//`. |
| Timing | The NexusPay chaincode enforces a **60-second** end-to-end window for a payment. Every hop must respond well inside it. |
| Fees | Fully transparent: debit amount, effective FX rate, Destination PSP deducted fee (computed in advance) and credit amount are known before the Sender confirms. |
| Security (direct connections) | mTLS with OAuth2 client credentials bound to the certificate, per-API scopes, RFC 9421 message signatures (`rsa-pss-sha512`), `Content-Digest: sha-512`. On NexusPay the client certificate maps to a Fabric MSP identity. |
| Async semantics | `202 Accepted` means "received for processing", never "payment succeeded". The business answer arrives later as its own message. An XSD failure is refused with **HTTP 400**. |
| Personal data | Keep it out of logs and reports; operations APIs never return personal data. |

## 10. Technology stack and repository layout

Java 25 service; a direct Fabric participant. The stack is the same in every NexusPay participant repo, so code and people can move between them.

| Area | Choice |
|---|---|
| Language | **Java 25** (LTS); records, sealed types and virtual threads are fine to use. |
| Build | **Gradle 9.4** through the wrapper (`./gradlew`), Kotlin DSL, versions in `gradle/libs.versions.toml`. No Maven. |
| Framework | **Spring Boot 4** (Spring Framework 7): web, validation, actuator. |
| ISO 20022 | The `iso20022` package in the service (see below): Java classes generated from the 17 Nexus XSDs in `contracts/xsd` with JAXB 4, plus XSD validation and the Nexus rules. |
| Calls to NexusPay | JDK `HttpClient`, plain HTTP for the prototype; mTLS when `NEXUSPAY_SSL_BUNDLE` is set. No OAuth or RFC 9421 signatures in the prototype. |
| Fabric | Hyperledger **Fabric Gateway client for Java** `org.hyperledger.fabric:fabric-gateway` 1.7.x, with an explicit gRPC transport (`io.grpc:grpc-netty-shaded`), which recent releases require. Used with this organisation's MSP identity for ledger reads such as Track and Trace and quotes. Fabric CA issues the identities. |
| Data | In-memory H2 in every mode (`message_log` via Flyway; payments, balances and the proxy directory in memory). PostgreSQL (`compose.yaml`) only for a later live deployment. |
| Tests | JUnit 5: the whole service over HTTP against a fake NexusPay (and fake SAP/PSP), unit tests, contract tests over `contracts/samples` and `OpenApiContractTest`. No Docker needed. |
| Local run | `./buildAndRun.sh` (or `./gradlew :service:bootRun`). |

**Layout**

```text
destination-ips-operator/
├── settings.gradle.kts        # include("service")
├── build.gradle.kts           # plugin versions and group; no code
├── gradle/libs.versions.toml  # one place for versions
├── gradlew, gradlew.bat, gradle/wrapper/
├── compose.yaml               # local PostgreSQL 18 (started by bootRun)
├── Dockerfile, .dockerignore  # container image of the service for the cloud
├── .gitignore, .gitattributes
├── contracts/                 # contract files only (no code)
│   ├── xsd/                   # the 17 Nexus XSDs
│   ├── samples/               # one valid sample message per XSD
│   ├── CONTRACTS.md, csv/, nexus_message_spec.json   # rules from the Nexus Message Specifications
│   └── tools/                 # Python: validate.py, gen_samples.py (no JDK needed)
├── service/                   # Spring Boot 4 application
│   ├── build.gradle.kts
│   ├── src/main/java/com/nexuspay/destips/
│   │   ├── DestinationIpsOperatorApplication.java
│   │   ├── iso20022/       # Nexus ISO 20022 code (same in every repo): XsdValidator, IsoXml, MessageIds, ExchangeRates, ...
│   │   ├── config/         # XsdValidator bean
│   │   ├── nexus/          # GET /api/nexus/messages: wiring check
│   │   ├── endpoints/      # hosted ISO 20022 endpoints + heartbeat/health
│   │   ├── gatewayclient/  # replies + Operations API (mTLS, OAuth2, RFC 9421)
│   │   ├── proxy/          # PDO adapter, masking
│   │   ├── settlement/     # simulated domestic ledger (SAP, PSP)
│   │   └── translation/    # domestic <-> ISO 20022 mapping, code tables
│   ├── src/main/resources/
│   │   ├── application.yaml
│   │   └── db/migration/V1__message_log.sql   # audit log of every ISO 20022 message
│   └── src/test/java/...       # iso20022 tests over contracts/samples + full start with Testcontainers
└── docs/
```

**Build and run**

```bash
./gradlew build              # generates the classes from contracts/xsd, compiles, runs all tests
./gradlew :service:bootRun   # the service on http://localhost:8085 (in-memory database)
curl -X POST -H 'Content-Type: application/xml' --data-binary @contracts/samples/pacs.008.001.13_outbound.xml \
  localhost:8085/iso20022/pacs008                        # the worked example...
curl localhost:8085/ops/payments/3f2b1c9e-7a4d-4e8b-9c1a-5d6e7f8a9b0c   # ...settled: ACCC
curl localhost:8085/api/nexus/messages   # the 17 Nexus profiles, proves the wiring
```

**Run in the cloud.** `compose.yaml` is for local work only. For the cloud, the `Dockerfile` builds the service (JDK 25 + Gradle) into a small JRE 25 image that runs as a non-root user; push it to your registry and deploy it on any container platform. In EKS: `k8s/destination-ips-operator/` (one replica: the prototype keeps payments in memory; no public ingress, NexusPay calls the in-cluster service).

```bash
docker build -t destination-ips-operator .
docker run -p 8085:8085 -e NEXUSPAY_GATEWAY_URL=http://<hub>:8443 destination-ips-operator
```

| Setting | Environment variable | Default (local) |
|---|---|---|
| Database | in memory; `DB_URL` only for a later PostgreSQL | H2 in memory |
| HTTP port | `PORT` (set by platforms such as Cloud Run) | `8085` |
| Health probes | liveness `/actuator/health/liveness`, readiness `/actuator/health/readiness` | on |
| mTLS / Fabric identity | mount the client certificate, key and NexusPay CA from a secret and set `spring.ssl.bundle.pem.nexuspay.*` (commented in `application.yaml`) | none |

**Contract files and code.** `contracts/` holds only the contract files. The code that uses them is the `iso20022` package inside the service; the build generates Java classes from `contracts/xsd` and copies the XSDs into the jar. The package gives you:

- generated classes per XSD, e.g. `iso20022.pacs008.inbound.Document`, read and written with `IsoXml.read` / `IsoXml.write` (both validate against the XSD);
- `XsdValidator`: picks the XSD from the message namespace and direction (an invalid inbound message means HTTP 400);
- `MessageIds`, `VerificationIds`, `Uetrs`, `NexusTime`: the 35-character IDs, UUID v4 and UTC millisecond timestamps;
- `ExchangeRates`: exactly 8 decimals for `PreAgrdXchgRate`, and destination amount rounded half-up (EUR 98.50 × 1.37740000 = SGD 135.67);
- `PaymentStatus`: the pacs.002 statuses and how Nexus forwards them (ACWP becomes ACCC; PDNG is not forwarded).

The `contracts/` folder and the `iso20022` package are the same in every participant repo (only the package prefix differs). When the shared rules change, update all of them together.

## 11. Milestones

1. Hosted endpoints with security and XSD validation.
2. Proxy directory adapter + acmt.024.
3. Destination settlement and PSP delivery.
4. pacs.002 loop and exceptions.
5. Operations and reconciliation.

## 12. Acceptance criteria (definition of done)

- Every delivered `pacs.008` gets a `pacs.002` well inside 60 seconds.
- Masked names follow the masking rules.
- No credit without matching debit of the FXP account at the Destination SAP.

## 13. References

- NexusPay: Overview and Technical Specification (project document): https://claude.ai/artifact/K7BPGGMjGQBtAJqWFsUkBd
- Spec sections 11.2 (Addressing and proxy resolution, PDO), 11.4 (Payment processing), 11.6 (Messaging), 11.7 (API overview), 11.9 (Operation APIs)
- Nexus Payments Docs: https://docs.nexusglobalpayments.org
- Message guidelines and XSDs: https://docs.nexusglobalpayments.org/messaging-and-translation/message-guidelines-excel
- Data contract extract: [`contracts/CONTRACTS.md`](contracts/CONTRACTS.md), from `2026-10-29-Nexus-Message-Specifications-final.xlsx`
