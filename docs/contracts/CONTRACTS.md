# Nexus message contracts

Generated from **Nexus Message Specifications** (`2026-10-29-Nexus-Message-Specifications-final.xlsx`). These guidelines cover messages between an **IPS operator and Nexus**; IPSOs may also adopt them towards their own PSPs and SAPs. All messages are marked draft by Nexus.

**Status legend (CPMI):** M mandatory · RC recommended · C conditional · O optional (forwarded unaltered) · N not to be included (message is rejected if present).

**Column meaning in this summary:** "Required fields" lists elements that are M *and* sit under M parents only, so they must appear in every message. Conditional, recommended and optional elements are in the CSV and JSON.

## Rules that apply to every message

- One transaction per message (`NbOfTxs = 1`).
- Timestamps in **UTC**, millisecond precision `YYYY-MM-DDThh:mm:ss.sssZ`; numeric offsets are rejected.
- Character set: CPMI Latin; identifiers must not start/end with `/` or contain `//`.
- External ISO 20022 codes only, in `<Cd>`; `<Prtry>` is not allowed.
- Message ID (35 chars): `YYYYMMDD` + `N` + `X` + 4-char type (`PS08`, `PS02`, `PS28`, `AC23`, `AC24`, `CA54`, `CA56`, `CA29`) + purpose digit (`1` default / proxy resolution, `2` account verification) + 8-char sender sequence + 11-char sender ID (BIC-11 or Nexus-assigned) + `X`. Date must be today or yesterday (UTC).
- acmt.023 Verification ID (35 chars): `YYYYMMDD` + sending IPSO ID (11) + sending PSP ID (11) + sequence (5); unique across the network; echoed as `OrgnlId` in the acmt.024.
- Local instrument codes: `INST` (instant payment), `RTR` (return), `POS` (point of sale / QR).
- XSD failures: **HTTP 400** at the gateway. After **HTTP 202**: rule failures come back as `admi.002` (`FF02`), correlation failures as `AG09`, processing errors as `DS28`; business failures of a payment as `pacs.002 RJCT` with an ISO reason code; failed resolution requests as a negative `acmt.024`.

## XSD schemas (17) and sample messages

The restrictive Nexus XSDs are in [`contracts/src/main/resources/nexus/xsd/`](../../contracts/src/main/resources/nexus/xsd/). **inbound** = IPSO → Nexus, **outbound** = Nexus → IPSO. Each one has a schema-valid sample in [`contracts/src/test/resources/samples/`](../../contracts/src/test/resources/samples/), built from the spec's worked example (EUR → SGD, €100 debited, €1.50 Source PSP fee, rate 1.37740000, S$135.67 converted, S$0.67 Destination PSP fee, S$135 credited). Validate any message with `python tools/validate.py inbound|outbound file.xml`; rebuild the samples with `python tools/gen_samples.py`. From Java 25 code, use the `nexuspay-contracts` library in [`contracts/`](../../contracts/README.md): generated JAXB classes, XSD validation, and the ID, rate, timestamp and status rules.

| Schema | Direction | Leg / use | Message ID type + purpose | Sample | Published |
|---|---|---|---|---|---|
| [`pacs.008.001.13_Nexus_inbound.xsd`](../../contracts/src/main/resources/nexus/xsd/pacs.008.001.13_Nexus_inbound.xsd) | IPSO → Nexus | Leg 1: Source IPS sends the payment | `PS081` | [pacs.008.001.13_inbound.xml](../../contracts/src/test/resources/samples/pacs.008.001.13_inbound.xml) | 2026-10-27 |
| [`pacs.008.001.13_Nexus_outbound.xsd`](../../contracts/src/main/resources/nexus/xsd/pacs.008.001.13_Nexus_outbound.xsd) | Nexus → IPSO | Leg 2: Nexus delivers the transformed payment to the Destination IPS | `PS081` | [pacs.008.001.13_outbound.xml](../../contracts/src/test/resources/samples/pacs.008.001.13_outbound.xml) | 2026-10-27 |
| [`pacs.002.001.15_Nexus_inbound.xsd`](../../contracts/src/main/resources/nexus/xsd/pacs.002.001.15_Nexus_inbound.xsd) | IPSO → Nexus | Leg 3: Destination IPS returns the status | `PS021` | [pacs.002.001.15_inbound.xml](../../contracts/src/test/resources/samples/pacs.002.001.15_inbound.xml) | 2026-10-09 |
| [`pacs.002.001.15_Nexus_outbound.xsd`](../../contracts/src/main/resources/nexus/xsd/pacs.002.001.15_Nexus_outbound.xsd) | Nexus → IPSO | Leg 4 (to Source IPS / Source PSP), Leg 5 (confirmation to Destination PSP), Nexus-generated negatives | `PS021` | [pacs.002.001.15_outbound.xml](../../contracts/src/test/resources/samples/pacs.002.001.15_outbound.xml) | 2026-10-12 |
| [`acmt.023.001.04_Nexus_inbound.xsd`](../../contracts/src/main/resources/nexus/xsd/acmt.023.001.04_Nexus_inbound.xsd) | IPSO → Nexus | Proxy resolution (Prox) or account verification (Acct) request | `AC231 / AC232` | [acmt.023.001.04_inbound.xml](../../contracts/src/test/resources/samples/acmt.023.001.04_inbound.xml) | 2026-10-09 |
| [`acmt.023.001.04_Nexus_outbound.xsd`](../../contracts/src/main/resources/nexus/xsd/acmt.023.001.04_Nexus_outbound.xsd) | Nexus → IPSO | Legs P2 / A2: request forwarded to the Destination IPS (or PDO-resolved creditor agent) | `AC231 / AC232` | [acmt.023.001.04_outbound.xml](../../contracts/src/test/resources/samples/acmt.023.001.04_outbound.xml) | 2026-10-12 |
| [`acmt.024.001.04_Nexus_inbound.xsd`](../../contracts/src/main/resources/nexus/xsd/acmt.024.001.04_Nexus_inbound.xsd) | IPSO → Nexus | Legs P3 / A3: Destination IPS answers | `AC241 / AC242` | [acmt.024.001.04_inbound.xml](../../contracts/src/test/resources/samples/acmt.024.001.04_inbound.xml) | 2026-10-09 |
| [`acmt.024.001.04_Nexus_outbound.xsd`](../../contracts/src/main/resources/nexus/xsd/acmt.024.001.04_Nexus_outbound.xsd) | Nexus → IPSO | Legs P4 / A4: answer (or Nexus-generated negative) to the Source IPS | `AC241 / AC242` | [acmt.024.001.04_outbound.xml](../../contracts/src/test/resources/samples/acmt.024.001.04_outbound.xml) | 2026-10-12 |
| [`pacs.028.001.06_Nexus_inbound.xsd`](../../contracts/src/main/resources/nexus/xsd/pacs.028.001.06_Nexus_inbound.xsd) | IPSO → Nexus | Leg I1: source-initiated investigation | `PS281` | [pacs.028.001.06_inbound.xml](../../contracts/src/test/resources/samples/pacs.028.001.06_inbound.xml) | 2026-10-27 |
| [`pacs.028.001.06_Nexus_outbound.xsd`](../../contracts/src/main/resources/nexus/xsd/pacs.028.001.06_Nexus_outbound.xsd) | Nexus → IPSO | Leg PI-1 / Q2: Nexus asks the Destination IPS when no status arrives in time (TNNP expiry) | `PS281` | [pacs.028.001.06_outbound.xml](../../contracts/src/test/resources/samples/pacs.028.001.06_outbound.xml) | 2026-10-12 |
| [`camt.056.001.11_Nexus_outbound.xsd`](../../contracts/src/main/resources/nexus/xsd/camt.056.001.11_Nexus_outbound.xsd) | Nexus → IPSO | Leg C1: Nexus cancels a HIGH-priority payment on TNHP expiry (reason DS24) | `CA561` | [camt.056.001.11_outbound.xml](../../contracts/src/test/resources/samples/camt.056.001.11_outbound.xml) | 2026-10-12 |
| [`camt.029.001.13_Nexus_inbound.xsd`](../../contracts/src/main/resources/nexus/xsd/camt.029.001.13_Nexus_inbound.xsd) | IPSO → Nexus | Leg C2: Destination IPS confirms the cancellation (optional) | `CA291` | [camt.029.001.13_inbound.xml](../../contracts/src/test/resources/samples/camt.029.001.13_inbound.xml) | 2026-10-09 |
| [`camt.054.001.13_Nexus_outbound.xsd`](../../contracts/src/main/resources/nexus/xsd/camt.054.001.13_Nexus_outbound.xsd) | Nexus → IPSO | Daily reconciliation report to one IPSO | `CA541` | [camt.054.001.13_outbound.xml](../../contracts/src/test/resources/samples/camt.054.001.13_outbound.xml) |  |
| [`admi.004.001.02_Nexus_inbound.xsd`](../../contracts/src/main/resources/nexus/xsd/admi.004.001.02_Nexus_inbound.xsd) | IPSO → Nexus | IPSO downtime notice: PIDN, SIDN, UIDN, EIDN, CIDN | `—` | [admi.004.001.02_inbound.xml](../../contracts/src/test/resources/samples/admi.004.001.02_inbound.xml) | 2026-10-09 |
| [`admi.004.001.02_Nexus_outbound.xsd`](../../contracts/src/main/resources/nexus/xsd/admi.004.001.02_Nexus_outbound.xsd) | Nexus → IPSO | Downtime broadcast: Nexus PNDN/SNDN/UNDN/ENDN/CNDN, destination PDDN/SDDN/UDDN/EDDN/CDDN | `—` | [admi.004.001.02_outbound.xml](../../contracts/src/test/resources/samples/admi.004.001.02_outbound.xml) | 2026-10-12 |
| [`admi.002.001.01_Nexus_inbound.xsd`](../../contracts/src/main/resources/nexus/xsd/admi.002.001.01_Nexus_inbound.xsd) | IPSO → Nexus | IPSO technically rejects a message Nexus delivered (FF01, FF02, AG09, DS28) | `—` | [admi.002.001.01_inbound.xml](../../contracts/src/test/resources/samples/admi.002.001.01_inbound.xml) | 2026-10-19 |
| [`admi.002.001.01_Nexus_outbound.xsd`](../../contracts/src/main/resources/nexus/xsd/admi.002.001.01_Nexus_outbound.xsd) | Nexus → IPSO | Nexus technically rejects an inbound message after HTTP 202 (FF02, AG09, DS28) | `—` | [admi.002.001.01_outbound.xml](../../contracts/src/test/resources/samples/admi.002.001.01_outbound.xml) | 2026-10-12 |

**How failures are reported.** An XSD failure is rejected at the Nexus gateway with **HTTP 400** (no ISO message). A message that passes the XSD gets **HTTP 202**; a runtime-rule failure is then reported with `admi.002` (`FF02` format/rule, `AG09` correlation, `DS28` processing), a business failure of a `pacs.008` with `pacs.002 RJCT` + reason, and a failed `acmt.023` with an `acmt.024` (`Vrfctn = false`, e.g. `AGNT`, `DS28`). Nexus itself never sends `FF01`. An `admi.002` sent by an IPSO is terminal: if Nexus cannot correlate it, it is discarded with an operational alert.

**Points where the XSD is looser than the workbook** (enforced at runtime, so test them in code): `PreAgrdXchgRate` must have **exactly 8 decimals** (`^\d+\.\d{8}$`, otherwise `admi.002 FF02`), as the workbook says. The XSD type `BaseOneRate` is left as it is and accepts up to 10 decimals, so a 9- or 10-decimal rate passes the XSD but is rejected at runtime; `ChrgBr` allows all ISO codes in the XSD but must be `DEBT`; Message-ID dates must be today or yesterday (UTC); External Code Set membership is checked at runtime; `admi.004` `EXPECTED_DURATION` must be whole hours (`PT2H`).

### Runtime rules per schema

**`pacs.008.001.13_Nexus_inbound`** · Runtime checks by Nexus:

- MsgId date (positions 1-8) today or yesterday in UTC.
- MsgId and UETR not already in the Nexus journal.
- InstrPrty HIGH only if the Destination IPS supports High Priority.
- SttlmInf/ClrSys/Cd = Source clearing system.
- ISO External Code Set membership.
- IntrBkSttlmAmt within the Source and Destination IPS limits; with a Quote ID, equal to the Quote amount.
- Currencies match the Source / Destination Country configuration or the Quote.
- AccptncDtTm + NNPMET (NORM) / NHPMET (HIGH) later than receipt.
- With a Quote ID: PreAgrdXchgRate, FXAgt and intermediary agents and accounts equal to the Quote; D-PSP fee equal to the Quote.
- QtId references an unexpired Nexus quote.
- ChrgBr = DEBT.
- Debtor Agent registered and active; without a Quote ID, active FX Registration; Creditor Agent registered and active; Destination IPS not in downtime.
- RmtInf/Strd at most 9,000 characters.

**`pacs.008.001.13_Nexus_outbound`** · What Nexus guarantees when it builds this message:

- MsgId new, unique, dated today (UTC), Nexus sender identifier.
- CreDtTm in UTC.
- SttlmInf/ClrSys/Cd = destination clearing system.
- InstgAgt = Destination SAP; InstdAgt = Destination PSP.
- IntrBkSttlmAmt = source amount x exchange rate, ROUND_HALF_UP; @Ccy = destination currency.
- AgrdRate/UnitCcy and QtdCcy always present.
- PreAgrdXchgRate / QtnDtTm / FXAgt and IntrmyAgt2 / IntrmyAgt2Acct enriched when absent on Leg 1.
- PrvsInstgAgt1 / PrvsInstgAgt1Acct taken from Leg 1 IntrmyAgt1 / IntrmyAgt1Acct.
- Fields the outbound specification marks Not Used are removed; copied accounts carry Id.
- Exactly one of BICFI / ClrSysMmbId / LEI on every agent.
- ChrgBr = DEBT.
- QtId present when a Quote is used.
- ISO External Code Set membership.
- RmtInf/Strd at most 9,000 characters.

**`pacs.002.001.15_Nexus_inbound`** · Runtime checks by Nexus:

- MsgId date (positions 1-8) today or yesterday in UTC; sender (positions 24-34) = BIC-11 of the sending IPSO or a Nexus-assigned identifier (admi.002 / FF02).
- OrgnlUETR and OrgnlMsgId match an outstanding, not yet finalised pacs.008 (admi.002 / AG09).
- TxSts = PDNG only for a NORM-priority pacs.008 (admi.002 / FF02).
- StsRsnInf mandatory when TxSts = RJCT, optional when PDNG, otherwise absent; Rsn mandatory when RJCT (admi.002 / FF02).
- FctvIntrBkSttlmDt mandatory when TxSts = ACCC or ACWP, absent when RJCT (admi.002 / FF02).
- ISO External Code Set membership (admi.002 / FF02).

**`pacs.002.001.15_Nexus_outbound`** · What Nexus guarantees when it builds this message:

- MsgId new per leg, unique, dated today (UTC), Nexus sender identifier; reused on retries.
- CreDtTm in UTC.
- InstgAgt / InstdAgt: Leg 4 = Source Gateway / Source PSP; Leg 5 = Nexus Gateway / Destination PSP.
- TxSts: Leg 3 ACWP sent as ACCC; PDNG not forwarded.
- StsRsnInf mandatory when RJCT, optional when PDNG, otherwise absent; Rsn mandatory when RJCT; FctvIntrBkSttlmDt present for ACCC, absent for RJCT.
- Original references re-correlated to the original pacs.008.
- Exactly one of BICFI / ClrSysMmbId / LEI on every agent.
- ISO External Code Set membership.

**`acmt.023.001.04_Nexus_inbound`** · Runtime checks by Nexus:

- Assigner Agent registered, lifecycle-active (acmt.024 / AGNT) and not in downtime (acmt.024 / DS28).
- Assignee Agent BICFI = Nexus Gateway BIC (acmt.024 / AGNT).
- MsgId and Verification Id unique across the Nexus network.
- ISO External Code Set membership.
- Party Agent Country Code mandatory for Proxy Resolution only (the schema requires it for both).

**`acmt.023.001.04_Nexus_outbound`** · What Nexus guarantees when it builds this message:

- Assigner Agent BICFI = Nexus Gateway BIC.
- Assignee Agent = Destination IPSO, or the PDO-resolved Creditor Agent after a Proxy Resolution.
- FirstAgent = Source PSP agent from the inbound Assgnr/Agt.
- MsgId new, unique, dated today (UTC); purpose 1 = Proxy Resolution, 2 = Account Verification.
- CreDtTm in UTC with milliseconds.
- Vrfctn/Id copied from the inbound acmt.023, or new with the Nexus BIC-11 in positions 9-19 after a Proxy Resolution.
- Agents copied from an acmt.024 reduced to exactly one of BICFI / ClrSysMmbId / LEI.
- Proxy Resolution only: Creditor Agent PostalAddress/Country mandatory.
- ISO External Code Set membership.

**`acmt.024.001.04_Nexus_inbound`** · Runtime checks by Nexus:

- Assigner Agent exists in reference data and is active (admi.002 / FF02).
- Assignee Agent BICFI = Nexus Gateway BIC (admi.002 / FF02).
- Rpt/OrgnlId matches the Vrfctn/Id of an outstanding acmt.023 (admi.002 / AG09).
- Rpt/Rsn mandatory when Rpt/Vrfctn = false, absent when true (admi.002 / FF02).
- Rpt/UpdtdPtyAndAcctId mandatory when Rpt/Vrfctn = true, or false with Rpt/Rsn/Cd = PN02 (admi.002 / FF02).
- MsgId date (positions 1-8) today or yesterday in UTC (admi.002 / FF02).
- ISO External Code Set membership (admi.002 / FF02).

**`acmt.024.001.04_Nexus_outbound`** · What Nexus guarantees when it builds this message:

- MsgId new, unique, dated today (UTC), Nexus sender identifier; purpose 1 = Proxy Resolution, 2 = Account Verification.
- CreDtTm in UTC with milliseconds.
- Assigner Agent BICFI = Nexus Gateway BIC.
- Assignee Agent = Source PSP agent from the original acmt.023.
- Rpt/OrgnlId = Vrfctn/Id of the original acmt.023.
- Rpt/Rsn present only when Rpt/Vrfctn = false; Rpt/UpdtdPtyAndAcctId present when Rpt/Vrfctn = true, or false with Rsn/Cd = PN02.
- ISO External Code Set membership.

**`pacs.028.001.06_Nexus_inbound`** · Runtime checks by Nexus:

- MsgId date (positions 1-8) today or yesterday in UTC; sender (positions 24-34) = BIC-11 of the sending IPSO or a Nexus-assigned identifier.
- OrgnlUETR references a pacs.008 in the Nexus journal.
- ISO External Code Set membership.

**`pacs.028.001.06_Nexus_outbound`** · What Nexus guarantees when it builds this message:

- MsgId new per emission, unique, dated today (UTC), Nexus sender identifier; reused on retries.
- CreDtTm in UTC with milliseconds.
- InstgAgt = Nexus Gateway; InstdAgt = Destination IPS.
- Original-payment fields copied from the Leg 2 pacs.008; OrgnlTxRef with DbtrAcct, DbtrAgt, CdtrAgt and CdtrAcct always present.
- Exactly one TxInf for one UETR.
- ISO External Code Set membership.
- RmtInf/Strd at most 9,000 characters.

**`camt.056.001.11_Nexus_outbound`** · What Nexus guarantees when it builds this message:

- Assgnmt/Id new, unique, dated today (UTC), Nexus sender identifier; reused on retries.
- Assgnmt/CreDtTm in UTC; reused on retries.
- Assgnr/Agt = Nexus Gateway BIC; Assgne/Agt = Destination IPS.
- Original-payment fields copied from the Leg 2 pacs.008.
- CxlRsnInf/Rsn/Cd = configured cancellation reason (default DS24).
- ISO External Code Set membership.
- One camt.056 per UETR.

**`camt.029.001.13_Nexus_inbound`** · Runtime checks by Nexus:

- Assgnmt/Id date (positions 1-8) today or yesterday in UTC (admi.002 / FF02).
- Assgnmt/Id sender (positions 24-34) = BIC-11 of the sending IPSO or a Nexus-assigned identifier (admi.002 / FF02).
- Assgnr/Agt = the Destination IPS that received the camt.056, active in reference data (admi.002 / FF02).
- Assgne/Agt = Nexus Gateway BIC (admi.002 / FF02).
- Sts/Conf in ExternalInvestigationExecutionConfirmation1Code (admi.002 / FF02).
- OrgnlUETR correlates to an outstanding camt.056 (admi.002 / AG09).

**`camt.054.001.13_Nexus_outbound`** · What Nexus guarantees when it builds this message:



**`admi.004.001.02_Nexus_inbound`** · Runtime checks by Nexus:

- EvtParam EXPECTED_DURATION exactly once when EvtCd is PIDN or SIDN (admi.002 / FF02).
- EXPECTED_DURATION value = PT[0-9]+H, integer hours (admi.002 / FF02); required before deployment.
- EvtTm is the expected or actual event time (admi.002 / FF02).
- Caller identity and self-notification scope checked by mTLS / authorisation (admi.002 / FF02).

**`admi.004.001.02_Nexus_outbound`** · What Nexus guarantees when it builds this message:

- EvtCd mapped from the CAP event.
- EvtParam: EXPECTED_DURATION once for PNDN / SNDN / PDDN / SDDN; DESTINATION_IMPACTED once for PDDN / SDDN / UDDN / EDDN / CDDN; no parameter repeated.
- EXPECTED_DURATION value = PT[0-9]+H (integer hours).
- EvtTm in UTC with milliseconds and Z.

**`admi.002.001.01_Nexus_inbound`** · Runtime checks by Nexus:

- RltdRef/Ref must match the MsgId of a message Nexus sent to this IPS (correlation).
- The sender must be the IPS to which the referenced message was delivered.
- RjctnDtTm in UTC with milliseconds and Z is an IPSO producer obligation, not a Nexus check.
- RsnDesc content / format is not validated by Nexus.

**`admi.002.001.01_Nexus_outbound`** · What Nexus guarantees when it builds this message:

- RltdRef/Ref = MsgId of the rejected message; Nexus generates the reference for admi.004.
- RjctgPtyRsn: FF02 technical, AG09 correlation (acmt.024 / pacs.002 / camt.029), DS28 internal error.
- RjctnDtTm in UTC with milliseconds and Z.
- RsnDesc format "<Validation Category>: <Full XPath> — <Explanation>", at most 350 characters.
- One admi.002 per rejected message, to the sender's admi.002 endpoint.


## Messages

| Message | Name | Purpose | Directions in the spec |
|---|---|---|---|
| `pacs.008` | FI to FI Customer Credit Transfer | Payment instruction | IPSO to Nexus; Nexus to IPSO |
| `pacs.002` | FI to FI Payment Status Report | Payment status (ACCC / ACWP / BLCK / RJCT / PDNG) | IPSO to Nexus; Nexus to IPSO |
| `acmt.023` | Identification Verification Request | Proxy resolution or account verification request | IPSO to Nexus - Prox; IPSO to Nexus - Acct; Nexus to IPSO - Prox; Nexus to IPSO - Acct |
| `acmt.024` | Identification Verification Report | Proxy resolution or account verification response | IPSO to Nexus; Nexus to IPSO |
| `camt.054` | Bank to Customer Debit Credit Notification | Daily reconciliation report, Nexus to one IPSO (no personal data) | Nexus to IPSO |
| `pacs.028` | FI to FI Payment Status Request | Investigation / status request (the two directions are independent) | IPSO to Nexus; Nexus to IPSO |
| `camt.056` | FI to FI Payment Cancellation Request | Cancellation sent by the Nexus Gateway on timeout | Nexus to IPSO |
| `camt.029` | Resolution of Investigation | Optional result from the Destination IPSO to Nexus after a camt.056 | IPSO to Nexus |
| `admi.004` | System Event Notification | IPSO availability: planned/unplanned downtime start, end, cancellation | IPSO to Nexus; Nexus to IPSO |
| `admi.002` | Message Reject | Technical reject after HTTP 202 (FF01, FF02, AG09, DS28) | Nexus to IPSO; IPSO to Nexus |
| `pacs.004` | Payment Return | Defined for future use: not used in the current release | IPSO to Nexus |

### pacs.008 - IPSO to Nexus

Payment instruction. Full field list: [`csv/pacs_008_IPSO_to_Nexus.csv`](csv/pacs_008_IPSO_to_Nexus.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `GrpHdr` | GroupHeader131__1 |  |  |
| `GrpHdr/MsgId` | Nexus_Pacs008MessageIdentification |  | YYYYMMDD + NXPS081 + sequence(8) + sender identifier(11) + X Below is the Format for generating the Msg ID. Pos 1-8 YYYYMMDD Year, Month and Date 20221211 Pos 9… |
| `GrpHdr/CreDtTm` | Nexus_UTCDateTime | Source IPSO | Usage: Date and time at which the message was created i.e. Calendar Date/time in UTC. Set by: Source IPSO |
| `GrpHdr/NbOfTxs` | Nexus_NumberOfTransactions | Source PSP | Usage: FixedValue as 1. Notes: There will always be 1 transaction per pacs.008 message in Nexus. Set by: Source PSP |
| `GrpHdr/SttlmInf` | SettlementInstruction15__1 |  | Parent tag |
| `GrpHdr/SttlmInf/SttlmMtd` | Nexus_SettlementMethod | Source PSP | Usage: Method used to settle the payment instructions. FixedValue as CLRG as Settlement is done through a payment clearing system. Set by: Source PSP |
| `GrpHdr/SttlmInf/ClrSys` | ClearingSystemIdentification3Choic |  | Mandatory in Nexus Parent tag |
| `GrpHdr/SttlmInf/ClrSys/Cd` | ExternalCashClearingSystem1Code | Source PSP | Mandatory in Nexus Usage: Channel through which the payment instruction is processed. This tag will be used for identifying the source payment scheme. Set by: S… |
| `CdtTrfTxInf` | CreditTransferTransaction70__1 |  | Parent tag Only 1 payment per message allowed in Nexus |
| `CdtTrfTxInf/PmtId` | PaymentIdentification13__1 |  | Parent tag |
| `CdtTrfTxInf/PmtId/EndToEndId` | Nexus_Max35Id_CPMI | Initiating Party | Usage: Unique identification, as assigned by the initiating party, to unambiguously identify the transaction. This identification must be passed on, unchanged, … |
| `CdtTrfTxInf/PmtId/UETR` | UUIDv4Identifier | Source PSP (or possibly Source IPS in the case the domestic message format does not accommodate UETR) | Mandatory in Nexus Usage: Universally unique identifier (UUID) to provide an end-to-end reference of a payment transaction. In production, will be Mandatory for… |
| `CdtTrfTxInf/IntrBkSttlmAmt` | ActiveCurrencyAndAmount | Source PSP | Usage: Amount to be transferred from the Source PSP to the Source Settlement Account Provider, denominated in the Source Currency. Set by: Source PSP |
| `CdtTrfTxInf/IntrBkSttlmAmt/@Ccy` | ActiveCurrencyCode | Source PSP | Usage : Currency Set by: Source PSP |
| `CdtTrfTxInf/IntrBkSttlmDt` | Nexus_UTCDate |  | Mandatory in Nexus to align with CPMI recommendations Defined in UTC |
| `CdtTrfTxInf/AddtlDtTm` | AdditionalDateTime1__1 |  |  |
| `CdtTrfTxInf/AddtlDtTm/AccptncDtTm` | Nexus_UTCDateTime | Source PSP | Mandatory in Nexus Usage: For purpose of a scheme, certain SLAs need to be met. Within a scheme, we need a timestamp that gets set when clock starts. This will … |
| `CdtTrfTxInf/InstdAmt` | ActiveOrHistoricCurrencyAndAmount | Source PSP | Mandatory in Nexus in line with CPMI recommendations Usage: Amount instructed by the Sender in either Source Currency (amount debited from the Sender) or Destin… |
| `CdtTrfTxInf/InstdAmt/@Ccy` | ActiveOrHistoricCurrencyCode |  | Required whenever the containing element is present. XML attribute of InstdAmt. |
| `CdtTrfTxInf/AgrdRate` | CurrencyExchange26__1 |  | Mandatory in Nexus |
| `CdtTrfTxInf/AgrdRate/PreAgrdXchgRate` | BaseOneRate |  | The value of one currency expressed in relation to another currency. ExchangeRate expresses the ratio between UnitCurrency and QuotedCurrency. (Amount in UnitCu… |
| `CdtTrfTxInf/ChrgBr` | ChargeBearerType1Code | Source PSP | Usage: Fixed Value "DEBT" Set by: Source PSP |
| `CdtTrfTxInf/ChrgsInf` | Charges16__1 | Source PSP based on the fees deducted for the S-PSP fee and the information provided in the response to the Nexus GET /quotes/ API (or the Nexus GET /creditorAgentfees/ API in the case that the Source PSP provides their own FX) for the D-PSP fee | Mandatory in Nexus Usage: Contains the charges deducted by both the S-PSP and the D-PSP. This only concerns the embedded charges, fees levied separately (either… |
| `CdtTrfTxInf/ChrgsInf/Amt` | ActiveOrHistoricCurrencyAndAmount |  | Mandatory in Nexus Amount deducted by the S-PSP (for the S-PSP fee), or to be deducted by the Creditor Agent before crediting the Creditor Account, in the Desti… |
| `CdtTrfTxInf/ChrgsInf/Amt/@Ccy` | ActiveOrHistoricCurrencyCode |  | Mandatory in Nexus Currency code. |
| `CdtTrfTxInf/ChrgsInf/Agt` | BranchAndFinancialInstitutionIdent |  | Usage: S-PSP for the declaration of the S-PSP embedded fee and D-PSP for the declaration of the D-PSP embedded fee. Either BICFI, Clearing System Member Identif… |
| `CdtTrfTxInf/ChrgsInf/Agt/FinInstnId` | FinancialInstitutionIdentification |  |  |
| `CdtTrfTxInf/InstgAgt` | BranchAndFinancialInstitutionIdent | Source PSP | Mandatory in Nexus in line with CPMI recommendations Set to: Source PSP |
| `CdtTrfTxInf/InstgAgt/FinInstnId` | FinancialInstitutionIdentification |  |  |
| `CdtTrfTxInf/InstdAgt` | BranchAndFinancialInstitutionIdent | Source SAP | Mandatory in Nexus in line with CPMI recommendations Set to: Source SAP |
| `CdtTrfTxInf/InstdAgt/FinInstnId` | FinancialInstitutionIdentification |  |  |
| `CdtTrfTxInf/Dbtr` | PartyIdentification272__13 | Source PSP | Usage: Used to identify the Party Who Initiated the Transaction i.e. the Account owner at source side. Set by: Source PSP |
| `CdtTrfTxInf/Dbtr/Nm` | Nexus_Max140Text_CPMI | Source PSP | Usage: Name of the Account owner at source side. Set by: Source PSP |
| `CdtTrfTxInf/Dbtr/PstlAdr` | PostalAddress27__6 | Source PSP | Usage: Address of the Account owner at source side. Mandatory to fill in line with CPMI recommendations Set by: Source PSP |
| `CdtTrfTxInf/Dbtr/PstlAdr/TwnNm` | Nexus_Max140Text_CPMI |  | Mandatory in line with CPMI |
| `CdtTrfTxInf/Dbtr/PstlAdr/Ctry` | CountryCode |  | Mandatory in line with CPMI |
| `CdtTrfTxInf/DbtrAcct` | CashAccount40__1 | Source PSP | Mandatory for Nexus Usage: Used to identify the Account of the Debtor. Set by: Source PSP |
| `CdtTrfTxInf/DbtrAcct/Id` | AccountIdentification4Choice__1 |  |  |
| `CdtTrfTxInf/DbtrAgt` | BranchAndFinancialInstitutionIdent | Source PSP | Usage: Used to identify the Financial Institution where the debtor's Account is maintained i.e. the Source PSP. Set by: Source PSP |
| `CdtTrfTxInf/DbtrAgt/FinInstnId` | FinancialInstitutionIdentification |  |  |
| `CdtTrfTxInf/CdtrAgt` | BranchAndFinancialInstitutionIdent | Source PSP | Usage: Used to identify the Financial Institution where the Creditor's Account is maintained i.e. the Destination PSP. Set by: Source PSP |
| `CdtTrfTxInf/CdtrAgt/FinInstnId` | FinancialInstitutionIdentification |  | See comments above |
| `CdtTrfTxInf/Cdtr` | PartyIdentification272__4 | Source PSP | Usage: Used to identify the Party whose Account needs to be credited. Set by: Source PSP |
| `CdtTrfTxInf/Cdtr/Nm` | Nexus_Max140Text_CPMI | Source PSP | Usage: Used to identify the Party's name whose Account needs to be credited. Set by: Source PSP |
| `CdtTrfTxInf/Cdtr/PstlAdr` | PostalAddress27__6 | Source PSP | Usage: Used to identify the Party's address whose Account needs to be credited. Mandatory in line with CPMI. Set by: Source PSP |
| `CdtTrfTxInf/Cdtr/PstlAdr/TwnNm` | Nexus_Max140Text_CPMI |  | Mandatory in line with CPMI |
| `CdtTrfTxInf/Cdtr/PstlAdr/Ctry` | CountryCode |  | Mandatory in line with CPMI |
| `CdtTrfTxInf/CdtrAcct` | CashAccount40__1 | Source PSP | Mandatory in Nexus Usage: Used to identify the Account of the Creditor. Set by: Source PSP |
| `CdtTrfTxInf/CdtrAcct/Id` | AccountIdentification4Choice__1 |  |  |

**Business validations by Nexus (reject codes)**

| Path | Rule |
|---|---|
| `GrpHdr/MsgId` | Pos 1-8: UTC date \d{8} (YYYYMMDD); must be today or yesterday (UTC). Pos 9: fixed N (Nexus transaction). Pos 10: fixed X (reserved). Pos 11-14: fixed PS08 (pacs.008). Pos 15: usage purpose fixed 1 (default payment usage). Pos 16-23: sender sequence [A-Z0-9]{8}. Pos 24-34: sender id [A-Z0-9]{11} (BIC-11 of the sending IPSO where available). Pos 35: fixed X (reserved). Must not duplicate the MsgId of a pacs.008 alread… |
| `CdtTrfTxInf/PmtId/UETR` | Must not duplicate the UETR of a pacs.008 already in the Nexus journal → **pacs.002 RJCT/DUPL** |
| `CdtTrfTxInf/PmtTpInf/InstrPrty` | HIGH allowed only when the Destination IPS supports High Priority payments → **pacs.002 RJCT/AG02** |
| `CdtTrfTxInf/IntrBkSttlmAmt` | Must be within the Source IPS min/max amount limit → **pacs.002 RJCT/AM02**; When AgrdRate/QtId is present, must equal the Quote debtorAgent.interbankSettlementAmount → **pacs.002 RJCT/AM09**; Converted destination amount must be within the Destination IPS min/max amount limit → **pacs.002 RJCT/AM02** |
| `CdtTrfTxInf/IntrBkSttlmAmt/@Ccy` | Must be a currency configured for the Source Country in CAP → **pacs.002 RJCT/CURR**; When AgrdRate/QtId is present, must equal the Quote sourceCurrency → **pacs.002 RJCT/CURR** |
| `CdtTrfTxInf/AddtlDtTm/AccptncDtTm` | Regex: ^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{1,3})?Z?$ Acceptance Date Time + NNPMET (NORM) or NHPMET (HIGH) must be later than the time Nexus received the payment → **pacs.002 RJCT/AB06** |
| `CdtTrfTxInf/AgrdRate/UnitCcy` | Must be a currency configured for the Source Country in CAP → **pacs.002 RJCT/CURR**; When AgrdRate/QtId is present, must equal the Quote sourceCurrency → **pacs.002 RJCT/CURR**; When AgrdRate/QtId is absent, must equal IntrBkSttlmAmt/@Ccy → **pacs.002 RJCT/CURR** |
| `CdtTrfTxInf/AgrdRate/QtdCcy` | Must be a currency configured for the Destination Country in CAP → **pacs.002 RJCT/CURR**; When AgrdRate/QtId is present, must equal the Quote destinationCurrency → **pacs.002 RJCT/CURR** |
| `CdtTrfTxInf/AgrdRate/PreAgrdXchgRate` | When AgrdRate/QtId is present, must equal the Quote exchangeRate → **pacs.002 RJCT/AM09** |
| `CdtTrfTxInf/AgrdRate/QtId` | When present, must reference a Nexus quote held in the quote store → **pacs.002 RJCT/FF02**; Quote must not be expired when the pacs.008 is received → **pacs.002 RJCT/DS04** |
| `CdtTrfTxInf/AgrdRate/FXAgt/FinInstnId` | When AgrdRate/QtId is present, must match the Quote fxpFinInstId → **pacs.002 RJCT/AGNT** |
| `CdtTrfTxInf/ChrgBr` | Fixed value - must be DEBT → **pacs.002 RJCT/BE19** |
| `CdtTrfTxInf/IntrmyAgt1` | When AgrdRate/QtId is present, must match the Quote intermediaryAgent1 → **pacs.002 RJCT/RC11** |
| `CdtTrfTxInf/IntrmyAgt1Acct` | When AgrdRate/QtId is present, must match the Quote intermediaryAgent1Account → **pacs.002 RJCT/RC11** |
| `CdtTrfTxInf/IntrmyAgt2` | When AgrdRate/QtId is present, must match the Quote intermediaryAgent2 → **pacs.002 RJCT/RC11** |
| `CdtTrfTxInf/IntrmyAgt2Acct` | When AgrdRate/QtId is present, must match the Quote intermediaryAgent2Account → **pacs.002 RJCT/RC11** |
| `CdtTrfTxInf/DbtrAgt/FinInstnId` | Source PSP must be registered and lifecycle-active (not suspended, terminated or withdrawn) → **pacs.002 RJCT/DNOR**; When AgrdRate/QtId is absent, must hold an active FX Registration in CAP for the Source to Destination currency corridor → **pacs.002 RJCT/AGNT** |
| `CdtTrfTxInf/CdtrAgt/FinInstnId` | Destination PSP must be registered and lifecycle-active (not suspended, terminated or withdrawn) → **pacs.002 RJCT/CNOR**; Destination IPS resolved from this agent must not be in a CAP-confirmed downtime window → **pacs.002 RJCT/AB08** |

### pacs.008 - Nexus to IPSO

Payment instruction. Full field list: [`csv/pacs_008_Nexus_to_IPSO.csv`](csv/pacs_008_Nexus_to_IPSO.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `GrpHdr` | GroupHeader131__2 |  |  |
| `GrpHdr/MsgId` | Nexus_Pacs008MessageIdentification |  | YYYYMMDD + NXPS081 + sequence(8) + sender identifier(11) + X Below is the Format for generating the Msg ID. Pos 1-8 YYYYMMDD Year, Month and Date 20221211 Pos 9… |
| `GrpHdr/CreDtTm` | Nexus_UTCDateTime | Nexus Gateway | Usage: Date and time at which the message was created i.e. Calendar Date/time in UTC. Set by: Nexus Gateway |
| `GrpHdr/NbOfTxs` | Nexus_NumberOfTransactions | Source PSP | Usage: FixedValue as 1. Notes: There will always be 1 transaction per pacs.008 message in Nexus. Set by: Source PSP Transformation: NA |
| `GrpHdr/SttlmInf` | SettlementInstruction15__1 |  | Parent tag |
| `GrpHdr/SttlmInf/SttlmMtd` | Nexus_SettlementMethod | Source PSP | Usage: Method used to settle the payment instructions. FixedValue as CLRG as Settlement is done through a payment clearing system. Set by: Source PSP |
| `GrpHdr/SttlmInf/ClrSys` | ClearingSystemIdentification3Choic |  | Mandatory in Nexus Parent tag |
| `GrpHdr/SttlmInf/ClrSys/Cd` | ExternalCashClearingSystem1Code | Nexus Gateway | Mandatory in Nexus Usage: Channel through which the payment instruction is processed. Updated to the payment Clearing system at the destination side. Set by: Ne… |
| `CdtTrfTxInf` | CreditTransferTransaction70__2 |  | Parent tag Only 1 payment per message allowed in Nexus |
| `CdtTrfTxInf/PmtId` | PaymentIdentification13__1 |  | Parent tag |
| `CdtTrfTxInf/PmtId/EndToEndId` | Nexus_Max35Id_CPMI | Initiating Party | Usage: Unique identification, as assigned by the initiating party, to unambiguously identify the transaction. This identification must be passed on, unchanged, … |
| `CdtTrfTxInf/PmtId/UETR` | UUIDv4Identifier | Source PSP (or possibly Source IPS in the case the domestic message format does not accommodate UETR) | Mandatory in Nexus Usage: Universally unique identifier (UUID) to provide an end-to-end reference of a payment transaction. In production, will be Mandatory for… |
| `CdtTrfTxInf/IntrBkSttlmAmt` | ActiveCurrencyAndAmount | Nexus Gateway | Usage: Amount to be transferred from the Destination SAP to the Creditor PSP, denominated in the Destination Currency. Nexus will use the FX Quote Id to convert… |
| `CdtTrfTxInf/IntrBkSttlmAmt/@Ccy` | ActiveCurrencyCode | Nexus Gateway | Usage : Currency. Converted by Nexus to Destination Currency Set by: Nexus Gateway |
| `CdtTrfTxInf/IntrBkSttlmDt` | Nexus_UTCDate |  | Mandatory in Nexus to align with CPMI recommendations Defined in UTC |
| `CdtTrfTxInf/AddtlDtTm` | AdditionalDateTime1__1 |  |  |
| `CdtTrfTxInf/AddtlDtTm/AccptncDtTm` | Nexus_UTCDateTime | Source PSP | Mandatory in Nexus Copied from pacs.008 received from Source IPSO. Set by: Source PSP |
| `CdtTrfTxInf/InstdAmt` | ActiveOrHistoricCurrencyAndAmount | Source PSP | Mandatory in Nexus in line with CPMI recommendations Usage: Amount instructed by the Sender in either Source Currency (amount debited from the Sender) or Destin… |
| `CdtTrfTxInf/InstdAmt/@Ccy` | ActiveOrHistoricCurrencyCode |  | Required whenever the containing element is present. XML attribute of InstdAmt. XML Schema base: xs:string. XSD pattern: [A-Z]{3,3} |
| `CdtTrfTxInf/AgrdRate` | CurrencyExchange26__2 |  | Mandatory in Nexus |
| `CdtTrfTxInf/AgrdRate/UnitCcy` | ActiveOrHistoricCurrencyCode |  | Currency in which the rate of exchange is expressed in a currency exchange. In the example GBP 1.00 = USD 1.30, the unit currency is GBP Nexus populates the man… |
| `CdtTrfTxInf/AgrdRate/QtdCcy` | ActiveOrHistoricCurrencyCode |  | Currency into which the base (unit) currency is converted. In the example GBP 1.00 = USD 1.30, the quoted currency is USD. Nexus populates the mandatory currenc… |
| `CdtTrfTxInf/AgrdRate/PreAgrdXchgRate` | BaseOneRate |  | The value of one currency expressed in relation to another currency. ExchangeRate expresses the ratio between UnitCurrency and QuotedCurrency. (Amount in UnitCu… |
| `CdtTrfTxInf/ChrgBr` | ChargeBearerType1Code | Source PSP | Usage: Fixed Value "DEBT" Set by: Source PSP |
| `CdtTrfTxInf/ChrgsInf` | Charges16__1 | Source PSP based on the fees deducted for the S-PSP fee and the information provided in the response to the Nexus GET /quotes/ API (or the Nexus GET /creditorAgentfees/ API in the case that the Source PSP provides their own FX) for the D-PSP fee | Mandatory in Nexus Usage: Contains the charges deducted by both the S-PSP and the D-PSP. This only concerns the embedded charges, fees levied separately (either… |
| `CdtTrfTxInf/ChrgsInf/Amt` | ActiveOrHistoricCurrencyAndAmount |  | Mandatory in Nexus Amount deducted by the S-PSP (for the S-PSP fee), or to be deducted by the Creditor Agent before crediting the Creditor Account, in the Desti… |
| `CdtTrfTxInf/ChrgsInf/Amt/@Ccy` | ActiveOrHistoricCurrencyCode |  | Mandatory in Nexus Currency code. |
| `CdtTrfTxInf/ChrgsInf/Agt` | BranchAndFinancialInstitutionIdent |  | Usage: S-PSP for the declaration of the S-PSP embedded fee and D-PSP for the declaration of the D-PSP embedded fee. Either BICFI, Clearing System Member Identif… |
| `CdtTrfTxInf/ChrgsInf/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Exactly one of BICFI, ClrSysMmbId or LEI must be present |
| `CdtTrfTxInf/PrvsInstgAgt1` | BranchAndFinancialInstitutionIdent | Source SAP | If not present in the Source Leg, Nexus will retrieve this using the Quote ID. Usage: Used to Identify the Parties between the Debtor and the Creditor Agent at … |
| `CdtTrfTxInf/PrvsInstgAgt1/FinInstnId` | FinancialInstitutionIdentification |  | Exactly one of BICFI, ClrSysMmbId or LEI must be present |
| `CdtTrfTxInf/PrvsInstgAgt1Acct` | CashAccount40__6 | FX Provider Account at Source SAP | If not present in the Source Leg, Nexus will retrieve this using the Quote ID. Usage: Used to Identify the Forex Provider's Account Maintained at the Source SAP… |
| `CdtTrfTxInf/PrvsInstgAgt1Acct/Id` | AccountIdentification4Choice__1 |  |  |
| `CdtTrfTxInf/InstgAgt` | BranchAndFinancialInstitutionIdent | Destination SAP | Mandatory in Nexus in line with CPMI recommendations Usage: Used to Identify the Instructing Party at the Destination Leg of the Transaction. Set to: Destinatio… |
| `CdtTrfTxInf/InstgAgt/FinInstnId` | FinancialInstitutionIdentification |  | Exactly one of BICFI, ClrSysMmbId or LEI must be present |
| `CdtTrfTxInf/InstdAgt` | BranchAndFinancialInstitutionIdent | Destination PSP | Mandatory in Nexus in line with CPMI recommendations Usage: Used to Identify the Instructed Party at the Destination Leg of the Transaction. Set to: Destination… |
| `CdtTrfTxInf/InstdAgt/FinInstnId` | FinancialInstitutionIdentification |  | Exactly one of BICFI, ClrSysMmbId or LEI must be present |
| `CdtTrfTxInf/IntrmyAgt2` | BranchAndFinancialInstitutionIdent | Destination SAP | If not present in the Source Leg, Nexus will retrieve this using the Quote ID. Usage: Used to Identify the Destination SAP. Set to: Destination SAP. |
| `CdtTrfTxInf/IntrmyAgt2/FinInstnId` | FinancialInstitutionIdentification |  | Exactly one of BICFI, ClrSysMmbId or LEI must be present |
| `CdtTrfTxInf/IntrmyAgt2Acct` | CashAccount40__7 | FX Provider Account at Destination SAP | If not present in the Source Leg, Nexus will retrieve this using the Quote ID. Usage: Used to Identify the Forex Provider's Account Maintained at the SAP. Set t… |
| `CdtTrfTxInf/IntrmyAgt2Acct/Id` | AccountIdentification4Choice__1 |  |  |
| `CdtTrfTxInf/Dbtr` | PartyIdentification272__3 | Source PSP | Usage: Used to identify the Party Who Initiated the Transaction i.e. the Account owner at source side. Set by: Source PSP |
| `CdtTrfTxInf/Dbtr/Nm` | Nexus_Max140Text_CPMI | Source PSP | Usage: Name of the Account owner at source side. Set by: Source PSP |
| `CdtTrfTxInf/Dbtr/PstlAdr` | PostalAddress27__6 | Source PSP | Usage: Address of the Account owner at source side. Set by: Source PSP Transformation: NA |
| `CdtTrfTxInf/Dbtr/PstlAdr/TwnNm` | Nexus_Max140Text_CPMI |  | Mandatory in line with CPMI |
| `CdtTrfTxInf/Dbtr/PstlAdr/Ctry` | CountryCode |  | Mandatory in line with CPMI |
| `CdtTrfTxInf/DbtrAcct` | CashAccount40__1 | Source PSP | Mandatory for Nexus Usage: Used to identify the Account of the Debtor. Set by: Source PSP |
| `CdtTrfTxInf/DbtrAcct/Id` | AccountIdentification4Choice__1 |  |  |
| `CdtTrfTxInf/DbtrAgt` | BranchAndFinancialInstitutionIdent | Source PSP | Usage: Used to identify the Financial Institution where the debtor's Account is maintained i.e. the Source PSP. Set by: Source PSP |
| `CdtTrfTxInf/DbtrAgt/FinInstnId` | FinancialInstitutionIdentification |  | Exactly one of BICFI, ClrSysMmbId or LEI must be present |
| `CdtTrfTxInf/CdtrAgt` | BranchAndFinancialInstitutionIdent | Source PSP | Usage: Used to identify the Financial Institution where the Creditor's Account is maintained i.e. the Destination PSP. Set by: Source PSP |
| `CdtTrfTxInf/CdtrAgt/FinInstnId` | FinancialInstitutionIdentification |  | Exactly one of BICFI, ClrSysMmbId or LEI must be present |
| `CdtTrfTxInf/Cdtr` | PartyIdentification272__4 | Source PSP | Usage: Used to identify the Party whose Account needs to be credited. Set by: Source PSP |
| `CdtTrfTxInf/Cdtr/Nm` | Nexus_Max140Text_CPMI | Source PSP | Usage: Used to identify the Party's name whose Account needs to be credited. Set by: Source PSP |
| `CdtTrfTxInf/Cdtr/PstlAdr` | PostalAddress27__6 | Source PSP | Usage: Used to identify the Party's address whose Account needs to be credited. Set by: Source PSP |
| `CdtTrfTxInf/Cdtr/PstlAdr/TwnNm` | Nexus_Max140Text_CPMI |  | Mandatory when <PstlAdr> is present. |
| `CdtTrfTxInf/Cdtr/PstlAdr/Ctry` | CountryCode |  | Mandatory when <PstlAdr> is present. |
| `CdtTrfTxInf/CdtrAcct` | CashAccount40__1 | Source PSP | Mandatory in Nexus Usage: Used to identify the Account of the Creditor. Set by: Source PSP |
| `CdtTrfTxInf/CdtrAcct/Id` | AccountIdentification4Choice__1 |  |  |

### pacs.002 - IPSO to Nexus

Payment status (ACCC / ACWP / BLCK / RJCT / PDNG). Full field list: [`csv/pacs_002_IPSO_to_Nexus.csv`](csv/pacs_002_IPSO_to_Nexus.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `GrpHdr` | GroupHeader120__1 |  | Parent tag |
| `GrpHdr/MsgId` | Nexus_Pacs002MessageIdentification |  | YYYYMMDD + NXPS021 + sequence(8) + sender identifier(11) + X Below is the Format for generating the Msg ID. Pos 1-8 YYYYMMDD Year, Month and Date 20221211 Pos 9… |
| `GrpHdr/CreDtTm` | Nexus_UTCDateTime | Sending Party | Usage: Date and time at which the message was created i.e. Calendar Date/time. Must be in UTC. Set by: Sending Party. |
| `TxInfAndSts` | PaymentTransaction164__1 |  | Mandatory in Nexus, only 1 repetition allowed |
| `TxInfAndSts/OrgnlGrpInf` | OriginalGroupInformation29__1 |  |  |
| `TxInfAndSts/OrgnlGrpInf/OrgnlMsgId` | Nexus_Max35Id_CPMI |  | Usage: Used to Identify the Original pacs.008 Message received to which this pacs.002 Report is being sent to. |
| `TxInfAndSts/OrgnlGrpInf/OrgnlMsgNmId` | Nexus_OriginalMessageNameIdentific | Destination IPS | Usage: Contains the Message Name Identifier to which this pacs.002 Status Report is being sent. Set by: Destination IPS. |
| `TxInfAndSts/OrgnlEndToEndId` | Nexus_Max35Id_CPMI | Destination IPS | Usage: EndToEndId of the original pacs.008 message This will be used for reporting/reconciliation purpose to be sent to all parties from destination IPS Set by:… |
| `TxInfAndSts/OrgnlUETR` | UUIDv4Identifier | Destination IPS | Mandatory in Nexus Usage: Used to identify the Original Message unambiguously. Carries the UETR of the Original Message to which Status Report is being sent. No… |
| `TxInfAndSts/TxSts` | Nexus_TransactionStatus | Destination PSP / Destination SAP | Mandatory in Nexus Usage: Specifies the status of an original transaction received. Set by: Destination PSP / Destination SAP Eg: ACWP AcceptedWithoutPosting (5… |
| `TxInfAndSts/InstgAgt` | BranchAndFinancialInstitutionIdent | D SAP or D PSP based on who sends the pacs.002 to IPS to be forwarded to Source Leg | Mandatory in Nexus Usage: Used to Identify the instructing Party for this status report which is the sender of this pacs.002 Message. Set to: D SAP or D PSP bas… |
| `TxInfAndSts/InstgAgt/FinInstnId` | FinancialInstitutionIdentification |  |  |
| `TxInfAndSts/InstdAgt` | BranchAndFinancialInstitutionIdent | Source PSP | Mandatory in Nexus Usage: Used to Identify the instructed Party for this status report which is the Receiver of this pacs.002 Message. Set to: Source PSP |
| `TxInfAndSts/InstdAgt/FinInstnId` | FinancialInstitutionIdentification |  |  |

**Business validations by Nexus (reject codes)**

| Path | Rule |
|---|---|
| `TxInfAndSts/OrgnlGrpInf/OrgnlMsgId` | Must correlate to an outstanding pacs.008 (OrgnlUETR = UETR and OrgnlMsgId = MsgId) not already finalised by an earlier pacs.002 → **admi.002/AG09** |
| `TxInfAndSts/OrgnlUETR` | Must correlate to an outstanding pacs.008 (OrgnlUETR = UETR and OrgnlMsgId = MsgId) not already finalised by an earlier pacs.002 → **admi.002/AG09** |

### pacs.002 - Nexus to IPSO

Payment status (ACCC / ACWP / BLCK / RJCT / PDNG). Full field list: [`csv/pacs_002_Nexus_to_IPSO.csv`](csv/pacs_002_Nexus_to_IPSO.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `GrpHdr` | GroupHeader120__1 |  | Parent tag |
| `GrpHdr/MsgId` | Nexus_Pacs002MessageIdentification |  | YYYYMMDD + NXPS021 + sequence(8) + sender identifier(11) + X Below is the Format for generating the Msg ID. Pos 1-8 YYYYMMDD Year, Month and Date 20221211 Pos 9… |
| `GrpHdr/CreDtTm` | Nexus_UTCDateTime | Sending Party | Usage: Date and time at which the message was created i.e. Calendar Date/time. Must be in UTC. Set by: Sending Party. |
| `TxInfAndSts` | PaymentTransaction164__2 |  | Mandatory in Nexus, only 1 repetition allowed |
| `TxInfAndSts/OrgnlGrpInf` | OriginalGroupInformation29__1 |  | Will be enriched by Nexus if not provided by IPSO. |
| `TxInfAndSts/OrgnlGrpInf/OrgnlMsgId` | Nexus_Max35Id_CPMI |  | Usage: Used to Identify the Original pacs.008 Message received to which this pacs.002 Report is being sent to. Note: will be copied from the Original pacs.008 |
| `TxInfAndSts/OrgnlGrpInf/OrgnlMsgNmId` | Nexus_OriginalMessageNameIdentific |  | Usage: Contains the Message Name Identifier to which this pacs.002 Status Report is being sent. Note: Contains "pacs.008.001.13" as per the Agreed Nexus Schema. |
| `TxInfAndSts/OrgnlEndToEndId` | Nexus_Max35Id_CPMI | Destination IPS | Usage: EndToEndId of the original pacs.008 message This will be used for reporting/reconciliation purpose to be sent to all parties from destination IPS Set by:… |
| `TxInfAndSts/OrgnlUETR` | UUIDv4Identifier | Destination IPS | Mandatory in Nexus Usage: Used to identify the Original Message unambiguously. Carries the UETR of the Original Message to which Status Report is being sent. No… |
| `TxInfAndSts/TxSts` | Nexus_OutboundTransactionStatus | Destination PSP / Destination SAP | Mandatory in Nexus Usage: Specifies the status of an original transaction received. Set by: Destination PSP / Destination SAP Eg: ACCC AcceptedSettlementComplet… |
| `TxInfAndSts/InstgAgt` | BranchAndFinancialInstitutionIdent | Source Gateway for Leg 4 and Nexus Gateway for Leg 5 | Mandatory in Nexus Usage: Used to Identify the instructing Party for this status report which is the sender of this pacs.002 Message. Set to: Source Gateway for… |
| `TxInfAndSts/InstgAgt/FinInstnId` | FinancialInstitutionIdentification |  | Exactly one of BICFI, ClrSysMmbId or LEI must be present |
| `TxInfAndSts/InstdAgt` | BranchAndFinancialInstitutionIdent | Source PSP for Source Leg and Destination PSP for Destination Leg (additional confirmation, specifically for HIGH priority payments) | Mandatory in Nexus Usage: Used to Identify the instructed Party for this status report which is the Receiver of this pacs.002 Message. Set to: Source PSP for So… |
| `TxInfAndSts/InstdAgt/FinInstnId` | FinancialInstitutionIdentification |  | Exactly one of BICFI, ClrSysMmbId or LEI must be present |

### acmt.023 - IPSO to Nexus - Prox

Proxy resolution or account verification request. Full field list: [`csv/acmt_023_IPSO_to_Nexus_Prox.csv`](csv/acmt_023_IPSO_to_Nexus_Prox.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `Assgnmt` | IdentificationAssignment4__1 |  | Mandatory when its parent is present. |
| `Assgnmt/MsgId` | Nexus_Acmt023MessageIdentification |  | 35 characters: YYYYMMDD + NX + AC23 + usage purpose (1 for Proxy Resolution) + sender sequence (8 characters) + sender identifier (11 characters) + X. The seque… |
| `Assgnmt/CreDtTm` | Nexus_UTCDateTime |  | UTC date and time. A trailing Z or no timezone suffix is permitted; numeric timezone offsets are rejected. Fractional seconds are optional with 1-3 digits. |
| `Assgnmt/Cretr` | Party50Choice__6 |  | This block contains details of the Debtor (the account holder who has provided the account details or proxy of the Creditor for the purposes of initiating a pay… |
| `Assgnmt/Cretr/Pty` | PartyIdentification272__1 |  | Mandatory when its parent is present. |
| `Assgnmt/Cretr/Pty/Nm` | Nexus_Max140Text_CPMI |  | Name of the Debtor, as verified by the Source PSP and recorded on the Debtor's account. |
| `Assgnmt/Cretr/Pty/Id` | Party52Choice__3 |  | Either the Debtor's Organisation ID (for companies) or Private Identification (for individuals) should be provided |
| `Assgnmt/Assgnr` | Party50Choice__5 |  | Mandatory when its parent is present. |
| `Assgnmt/Assgnr/Agt` | BranchAndFinancialInstitutionIdent |  | Mandatory when its parent is present. |
| `Assgnmt/Assgnr/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Source PSP agent; it must be registered, active and not in downtime. |
| `Assgnmt/Assgne` | Party50Choice__3 | Source Nexus Gateway | Set to Source Nexus Gateway |
| `Assgnmt/Assgne/Agt` | BranchAndFinancialInstitutionIdent |  | Mandatory when its parent is present. |
| `Assgnmt/Assgne/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Source Nexus Gateway; BICFI must identify the Nexus Gateway. |
| `Assgnmt/Assgne/Agt/FinInstnId/BICFI` | BICFIDec2014Identifier |  | BIC of the Nexus Gateway |
| `Vrfctn` | IdentificationVerification5__1 |  | Mandatory when its parent is present. |
| `Vrfctn/Id` | Nexus_VerificationIdentification |  | 35 characters: YYYYMMDD + sending IPSO identifier (11 characters) + sending PSP identifier (11 characters) + sequence (5 characters). Identifiers and sequence u… |
| `Vrfctn/PtyAndAcctId` | IdentificationInformation5__2 |  | Creditor details supplied for Proxy Resolution, including the Creditor proxy. |
| `Vrfctn/PtyAndAcctId/Pty` | PartyIdentification272__2 |  | Mandatory when its parent is present. |
| `Vrfctn/PtyAndAcctId/Acct` | CashAccount40__4 |  | Mandatory when its parent is present. |
| `Vrfctn/PtyAndAcctId/Acct/Prxy` | ProxyAccountIdentification1__2 |  | Required for Proxy Resolution. |
| `Vrfctn/PtyAndAcctId/Acct/Prxy/Tp` | ProxyAccountType1Choice__1 |  | Mandatory when its parent is present. |
| `Vrfctn/PtyAndAcctId/Acct/Prxy/Tp/Cd` | ExternalProxyAccountType1Code |  | Must use ExternalProxyAccountType1Code eg NIDN, MBNO - no custom or proprietary codes. |
| `Vrfctn/PtyAndAcctId/Acct/Prxy/Id` | Nexus_Max2048Id_CPMI |  | The proxy value (eg a mobile number or email address) |
| `Vrfctn/PtyAndAcctId/Agt` | BranchAndFinancialInstitutionIdent |  | Mandatory as Country is mandatory in proxy resolution. |
| `Vrfctn/PtyAndAcctId/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Mandatory when its parent is present. |

### acmt.023 - IPSO to Nexus - Acct

Proxy resolution or account verification request. Full field list: [`csv/acmt_023_IPSO_to_Nexus_Acct.csv`](csv/acmt_023_IPSO_to_Nexus_Acct.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `Assgnmt` | IdentificationAssignment4__1 |  | Mandatory when its parent is present. |
| `Assgnmt/MsgId` | Nexus_Acmt023MessageIdentification |  | 35 characters: YYYYMMDD + NX + AC23 + usage purpose (2 for Account Verification) + sender sequence (8 characters) + sender identifier (11 characters) + X. The s… |
| `Assgnmt/CreDtTm` | Nexus_UTCDateTime |  | UTC date and time. A trailing Z or no timezone suffix is permitted; numeric timezone offsets are rejected. Fractional seconds are optional with 1-3 digits. |
| `Assgnmt/Cretr` | Party50Choice__6 |  | This block contains details of the Debtor (the account holder who has provided the account details or proxy of the Creditor for the purposes of initiating a pay… |
| `Assgnmt/Cretr/Pty` | PartyIdentification272__1 |  | Mandatory when its parent is present. |
| `Assgnmt/Cretr/Pty/Nm` | Nexus_Max140Text_CPMI |  | Name of the Debtor, as verified by the Source PSP and recorded on the Debtor's account. |
| `Assgnmt/Cretr/Pty/Id` | Party52Choice__3 |  | Either the Debtor's Organisation ID (for companies) or Private Identification (for individuals) should be provided |
| `Assgnmt/Assgnr` | Party50Choice__5 |  | Mandatory when its parent is present. |
| `Assgnmt/Assgnr/Agt` | BranchAndFinancialInstitutionIdent |  | Mandatory when its parent is present. |
| `Assgnmt/Assgnr/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Source PSP agent; it must be registered, active and not in downtime. |
| `Assgnmt/Assgne` | Party50Choice__3 | Source Nexus Gateway | Set to Source Nexus Gateway |
| `Assgnmt/Assgne/Agt` | BranchAndFinancialInstitutionIdent |  | Mandatory when its parent is present. |
| `Assgnmt/Assgne/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Source Nexus Gateway; BICFI must identify the Nexus Gateway. |
| `Assgnmt/Assgne/Agt/FinInstnId/BICFI` | BICFIDec2014Identifier |  | BIC of the Nexus Gateway |
| `Vrfctn` | IdentificationVerification5__1 |  | Mandatory when its parent is present. |
| `Vrfctn/Id` | Nexus_VerificationIdentification |  | 35 characters: YYYYMMDD + sending IPSO identifier (11 characters) + sending PSP identifier (11 characters) + sequence (5 characters). Identifiers and sequence u… |
| `Vrfctn/PtyAndAcctId` | IdentificationInformation5__2 |  | Creditor details supplied for Account Verification, including the Creditor account identifier. |
| `Vrfctn/PtyAndAcctId/Pty` | PartyIdentification272__2 |  | Mandatory when its parent is present. |
| `Vrfctn/PtyAndAcctId/Acct` | CashAccount40__4 |  | Mandatory when its parent is present. |
| `Vrfctn/PtyAndAcctId/Acct/Id` | AccountIdentification4Choice__1 |  | Required for Account Verification. |
| `Vrfctn/PtyAndAcctId/Agt` | BranchAndFinancialInstitutionIdent |  | Destination account-holding agent. Mandatory for account verification service. |
| `Vrfctn/PtyAndAcctId/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Mandatory when its parent is present. |

### acmt.023 - Nexus to IPSO - Prox

Proxy resolution or account verification request. Full field list: [`csv/acmt_023_Nexus_to_IPSO_Prox.csv`](csv/acmt_023_Nexus_to_IPSO_Prox.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `Assgnmt` | IdentificationAssignment4__2 |  | Mandatory when its parent is present. |
| `Assgnmt/MsgId` | Nexus_Acmt023MessageIdentification |  | 35 characters: YYYYMMDD + NX + AC23 + usage purpose (1 for Proxy Resolution) + sender sequence (8 characters) + sender identifier (11 characters) + X. The seque… |
| `Assgnmt/CreDtTm` | Nexus_UTCDateTime |  | UTC date and time. A trailing Z or no timezone suffix is permitted; numeric timezone offsets are rejected. Fractional seconds are optional with 1-3 digits. Nexu… |
| `Assgnmt/Cretr` | Party50Choice__6 |  | This block contains details of the Debtor (the account holder who has provided the account details or proxy of the Creditor for the purposes of initiating a pay… |
| `Assgnmt/Cretr/Pty` | PartyIdentification272__1 |  | Mandatory when its parent is present. |
| `Assgnmt/Cretr/Pty/Nm` | Nexus_Max140Text_CPMI |  | Name of the Debtor, as verified by the Source PSP and recorded on the Debtor's account. |
| `Assgnmt/Cretr/Pty/Id` | Party52Choice__3 |  | Either the Debtor's Organisation ID (for companies) or Private Identification (for individuals) should be provided |
| `Assgnmt/FrstAgt` | BranchAndFinancialInstitutionIdent |  | Source PSP agent copied from Assgnmt/Assgnr/Agt in the inbound acmt.023. |
| `Assgnmt/FrstAgt/FinInstnId` | FinancialInstitutionIdentification |  | Mandatory when its parent is present. |
| `Assgnmt/Assgnr` | Party50Choice__2 |  | Mandatory when its parent is present. |
| `Assgnmt/Assgnr/Agt` | BranchAndFinancialInstitutionIdent |  | Mandatory when its parent is present. |
| `Assgnmt/Assgnr/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Nexus Gateway; BICFI must identify the Nexus Gateway. |
| `Assgnmt/Assgnr/Agt/FinInstnId/BICFI` | BICFIDec2014Identifier |  | BIC Code of the Nexus Gateway |
| `Assgnmt/Assgne` | Party50Choice__14 |  | Set (by Nexus) to the Destination IPSO |
| `Assgnmt/Assgne/Agt` | BranchAndFinancialInstitutionIdent |  | Mandatory when its parent is present. |
| `Assgnmt/Assgne/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Destination IPSO or the resolved Creditor Agent for Account Verification following Proxy Resolution. Exactly one of BICFI, ClrSysMmbId or LEI is required. |
| `Assgnmt/Assgne/Agt/FinInstnId/PstlAdr` | PostalAddress27__2 |  | Optional |
| `Vrfctn` | IdentificationVerification5__2 |  | Mandatory when its parent is present. |
| `Vrfctn/Id` | Nexus_VerificationIdentification |  | 35 characters: YYYYMMDD + sending IPSO identifier (11 characters) + sending PSP identifier (11 characters) + sequence (5 characters). Identifiers and sequence u… |
| `Vrfctn/PtyAndAcctId` | IdentificationInformation5__3 |  | Creditor details supplied for Proxy Resolution, including the Creditor proxy. |
| `Vrfctn/PtyAndAcctId/Pty` | PartyIdentification272__2 |  | Mandatory when its parent is present. |
| `Vrfctn/PtyAndAcctId/Acct` | CashAccount40__4 |  | Mandatory when its parent is present. |
| `Vrfctn/PtyAndAcctId/Acct/Prxy` | ProxyAccountIdentification1__2 |  | Required for Proxy Resolution. |
| `Vrfctn/PtyAndAcctId/Acct/Prxy/Tp` | ProxyAccountType1Choice__1 |  | Mandatory when its parent is present. |
| `Vrfctn/PtyAndAcctId/Acct/Prxy/Tp/Cd` | ExternalProxyAccountType1Code |  | Must use ExternalProxyAccountType1Code eg NIDN, MBNO - no custom or proprietary codes. |
| `Vrfctn/PtyAndAcctId/Acct/Prxy/Id` | Nexus_Max2048Id_CPMI |  | The proxy value (eg a mobile number or email address) |
| `Vrfctn/PtyAndAcctId/Agt` | BranchAndFinancialInstitutionIdent |  | Destination account-holding agent. The supplied XSD requires exactly one of BICFI, ClrSysMmbId or LEI within FinInstnId. Postal address and country requirements… |
| `Vrfctn/PtyAndAcctId/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Mandatory when its parent is present. |

### acmt.023 - Nexus to IPSO - Acct

Proxy resolution or account verification request. Full field list: [`csv/acmt_023_Nexus_to_IPSO_Acct.csv`](csv/acmt_023_Nexus_to_IPSO_Acct.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `Assgnmt` | IdentificationAssignment4__2 |  | Mandatory when its parent is present. |
| `Assgnmt/MsgId` | Nexus_Acmt023MessageIdentification |  | 35 characters: YYYYMMDD + NX + AC23 + usage purpose (2 for Account Verification) + sender sequence (8 characters) + sender identifier (11 characters) + X. The s… |
| `Assgnmt/CreDtTm` | Nexus_UTCDateTime |  | UTC date and time. A trailing Z or no timezone suffix is permitted; numeric timezone offsets are rejected. Fractional seconds are optional with 1-3 digits. Nexu… |
| `Assgnmt/Cretr` | Party50Choice__6 |  | This block contains details of the Debtor (the account holder who has provided the account details or proxy of the Creditor for the purposes of initiating a pay… |
| `Assgnmt/Cretr/Pty` | PartyIdentification272__1 |  | Mandatory when its parent is present. |
| `Assgnmt/Cretr/Pty/Nm` | Nexus_Max140Text_CPMI |  | Name of the Debtor, as verified by the Source PSP and recorded on the Debtor's account. |
| `Assgnmt/Cretr/Pty/Id` | Party52Choice__3 |  | Either the Debtor's Organisation ID (for companies) or Private Identification (for individuals) should be provided |
| `Assgnmt/FrstAgt` | BranchAndFinancialInstitutionIdent |  | Source PSP agent copied from Assgnmt/Assgnr/Agt in the inbound acmt.023. |
| `Assgnmt/FrstAgt/FinInstnId` | FinancialInstitutionIdentification |  | Mandatory when its parent is present. |
| `Assgnmt/Assgnr` | Party50Choice__2 |  | Mandatory when its parent is present. |
| `Assgnmt/Assgnr/Agt` | BranchAndFinancialInstitutionIdent |  | Mandatory when its parent is present. |
| `Assgnmt/Assgnr/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Nexus Gateway; BICFI must identify the Nexus Gateway. |
| `Assgnmt/Assgnr/Agt/FinInstnId/BICFI` | BICFIDec2014Identifier |  | BIC Code of the Nexus Gateway |
| `Assgnmt/Assgne` | Party50Choice__14 |  | Set (by Nexus) to the Destination IPSO |
| `Assgnmt/Assgne/Agt` | BranchAndFinancialInstitutionIdent |  | Mandatory when its parent is present. |
| `Assgnmt/Assgne/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Destination IPSO or the resolved Creditor Agent for Account Verification following Proxy Resolution. Exactly one of BICFI, ClrSysMmbId or LEI is required. |
| `Vrfctn` | IdentificationVerification5__2 |  | Mandatory when its parent is present. |
| `Vrfctn/Id` | Nexus_VerificationIdentification |  | 35 characters: YYYYMMDD + sending IPSO identifier (11 characters) + sending PSP identifier (11 characters) + sequence (5 characters). Identifiers and sequence u… |
| `Vrfctn/PtyAndAcctId` | IdentificationInformation5__3 |  | Creditor details supplied for Account Verification, including the Creditor account identifier. |
| `Vrfctn/PtyAndAcctId/Pty` | PartyIdentification272__2 |  | Mandatory when its parent is present. |
| `Vrfctn/PtyAndAcctId/Acct` | CashAccount40__4 |  | Mandatory when its parent is present. |
| `Vrfctn/PtyAndAcctId/Acct/Id` | AccountIdentification4Choice__1 |  | Required for Account Verification. |
| `Vrfctn/PtyAndAcctId/Agt` | BranchAndFinancialInstitutionIdent |  | Destination account-holding agent. The supplied XSD requires exactly one of BICFI, ClrSysMmbId or LEI within FinInstnId. Postal address and country requirements… |
| `Vrfctn/PtyAndAcctId/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Mandatory when its parent is present. |

### acmt.024 - IPSO to Nexus

Proxy resolution or account verification response. Full field list: [`csv/acmt_024_IPSO_to_Nexus.csv`](csv/acmt_024_IPSO_to_Nexus.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `Assgnmt` | IdentificationAssignment4__3 |  | Mandatory when its parent is present. |
| `Assgnmt/MsgId` | Nexus_Acmt024MessageIdentification |  | 35 characters: YYYYMMDD + NX + AC24 + usage purpose (1 for Proxy Resolution and 2 for Account Verification) + sender sequence (8 characters) + sender identifier… |
| `Assgnmt/CreDtTm` | Nexus_UTCDateTime |  | UTC date and time. A trailing Z or no timezone suffix is permitted; numeric timezone offsets are rejected. Fractional seconds are optional with 1-3 digits. |
| `Assgnmt/Assgnr` | Party50Choice__7 |  | Identifies the proxy directory or IPS responding to the proxy lookup request. |
| `Assgnmt/Assgnr/Agt` | BranchAndFinancialInstitutionIdent |  | Identifier of the participant who is responding to the request - either the proxy directory, IPSO or the CreditorAgent (if the CreditorAgent has been contacted) |
| `Assgnmt/Assgnr/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Responding institution. Exactly one of BICFI, ClrSysMmbId or LEI is required, with preference in that order. It must resolve to an active institution in referen… |
| `Assgnmt/Assgne` | Party50Choice__2 |  | Nexus Gateway |
| `Assgnmt/Assgne/Agt` | BranchAndFinancialInstitutionIdent |  | Mandatory when its parent is present. |
| `Assgnmt/Assgne/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Nexus Gateway; BICFI must identify the Nexus Gateway. |
| `Assgnmt/Assgne/Agt/FinInstnId/BICFI` | BICFIDec2014Identifier |  | Nexus Gateway BIC, copied from acmt.023 |
| `Rpt` | VerificationReport5__1 |  | Information concerning the verification of the identification data for which verification was requested. |
| `Rpt/OrgnlId` | Nexus_Max35Id_CPMI |  | The Verification Identification (Vrfctn/Id) of the original acmt.023 request. It must match an outstanding request. |
| `Rpt/Vrfctn` | IdentificationVerificationIndicato |  | Use lowercase true for a successful verification and false for an unsuccessful verification. The XSD boolean lexical space also accepts 1 and 0; Nexus messages … |

### acmt.024 - Nexus to IPSO

Proxy resolution or account verification response. Full field list: [`csv/acmt_024_Nexus_to_IPSO.csv`](csv/acmt_024_Nexus_to_IPSO.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `Assgnmt` | IdentificationAssignment4__4 |  | Mandatory when its parent is present. |
| `Assgnmt/MsgId` | Nexus_Acmt024MessageIdentification |  | 35 characters: YYYYMMDD + NX + AC24 + usage purpose (1 for Proxy Resolution and 2 for Account Verification) + sender sequence (8 characters) + sender identifier… |
| `Assgnmt/CreDtTm` | Nexus_UTCDateTime |  | UTC date and time. A trailing Z or no timezone suffix is permitted; numeric timezone offsets are rejected. Fractional seconds are optional with 1-3 digits. Nexu… |
| `Assgnmt/Assgnr` | Party50Choice__8 |  | Mandatory when its parent is present. |
| `Assgnmt/Assgnr/Agt` | BranchAndFinancialInstitutionIdent |  | Mandatory when its parent is present. |
| `Assgnmt/Assgnr/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Nexus Gateway; BICFI must identify the Nexus Gateway. |
| `Assgnmt/Assgnr/Agt/FinInstnId/BICFI` | BICFIDec2014Identifier |  | BIC Code of Nexus |
| `Assgnmt/Assgne` | Party50Choice__11 |  | Mandatory when its parent is present. |
| `Assgnmt/Assgne/Agt` | BranchAndFinancialInstitutionIdent |  | The original Agent of the Sender |
| `Assgnmt/Assgne/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Source PSP agent restored from the original acmt.023 Assgnmt/Assgnr/Agt/FinInstnId. Exactly one identifier is required. |
| `Rpt` | VerificationReport5__2 |  | Information concerning the verification of the identification data for which verification was requested. |
| `Rpt/OrgnlId` | Nexus_VerificationIdentification |  | The Verification Identification (Vrfctn/Id) of the original acmt.023 request. Correlated, restored or copied by Nexus from the original request. |
| `Rpt/Vrfctn` | IdentificationVerificationIndicato |  | Use lowercase true for a successful verification and false for an unsuccessful verification. The XSD boolean lexical space also accepts 1 and 0; Nexus messages … |

### camt.054 - Nexus to IPSO

Daily reconciliation report, Nexus to one IPSO (no personal data). Full field list: [`csv/camt_054_Nexus_to_IPSO.csv`](csv/camt_054_Nexus_to_IPSO.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `MsgId` | Nexus_Camt054MessageIdentification |  | Nexus message identifier: exactly 35 characters. Positions 1-8: YYYYMMDD; 9-15: NXCA541; 16-23: eight uppercase letters or digits; 24-34: eleven uppercase lette… |
| `CreDtTm` | Nexus_UTCDateTime |  |  |
| `Id` | Nexus_Max35Id_CPMI |  | Identifier generated by the Nexus Gateway. Must satisfy Nexus_Max35Id_CPMI (1-35 characters). A 36-character hyphenated UUID does not fit this type. |
| `CreDtTm` | Nexus_UTCDateTime |  | Filled by Nexus. Date and time at which the notification was created |
| `FrToDt` | DateTimePeriod1__1 |  | Range of time between a start date and an end date for which the account notification is issued. Within Nexus, this report is generated daily at 00:00 SGT |
| `FrToDt/FrDtTm` | Nexus_UTCDateTime |  |  |
| `FrToDt/ToDtTm` | Nexus_UTCDateTime |  |  |
| `Acct` | CashAccount43__1 |  |  |
| `Acct/Id` | AccountIdentification4Choice__2 |  |  |
| `Acct/Id/Othr` | GenericAccountIdentification1__2 |  |  |
| `Acct/Id/Othr/Id` | Nexus_Max34Id_CPMI |  | Filled by Nexus with the ExternalCashClearingSystem1Code |
| `TxsSummry` | TotalTransactions6__1 |  | Filled by Nexus |
| `TxsSummry/TtlNtries` | NumberAndSumOfTransactions4__1 |  |  |
| `TxsSummry/TtlNtries/NbOfNtries` | Max15NumericText |  | Number of individual entries included in the report. |
| `TxsSummry/TtlNtries/Sum` | DecimalNumber |  | Total of all individual entries included in the report. |
| `TxsSummry/TtlCdtNtries` | NumberAndSumOfTransactions1__1 |  | Specifies the total number and sum of credit entries. |
| `TxsSummry/TtlCdtNtries/NbOfNtries` | Max15NumericText |  | Filled by Nexus |
| `TxsSummry/TtlCdtNtries/Sum` | DecimalNumber |  | Filled by Nexus |
| `TxsSummry/TtlDbtNtries` | NumberAndSumOfTransactions1__1 |  | Specifies the total number and sum of debit entries. |
| `TxsSummry/TtlDbtNtries/NbOfNtries` | Max15NumericText |  | Filled by Nexus |
| `TxsSummry/TtlDbtNtries/Sum` | DecimalNumber |  | Filled by Nexus |

### pacs.028 - IPSO to Nexus

Investigation / status request (the two directions are independent). Full field list: [`csv/pacs_028_IPSO_to_Nexus.csv`](csv/pacs_028_IPSO_to_Nexus.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `GrpHdr` | GroupHeader109__1 |  | Group-header InstgAgt and InstdAgt Not Used. |
| `GrpHdr/MsgId` | Nexus_Pacs028MessageIdentification |  | 35 characters: YYYYMMDD + NXPS281 + 8-character sequence + 11-character sender identifier + X. Embedded date must be today or yesterday in UTC (runtime); use th… |
| `GrpHdr/CreDtTm` | Nexus_UTCDateTime |  | ISODateTime constrained to UTC: trailing Z or no timezone offset only; numeric offsets rejected; fractional seconds optional (1-3 digits; TS-01). Values without… |
| `TxInf` | PaymentTransaction158__1 |  | Single transaction (TxInf exactly once). OrgnlUETR mandatory in Nexus; it must reference a pacs.008 held in the Nexus payment journal, otherwise negative pacs.0… |
| `TxInf/OrgnlUETR` | UUIDv4Identifier |  | Mandatory UUIDv4 referencing a pacs.008 held in the Nexus payment journal. Journal existence is checked at runtime. |

### pacs.028 - Nexus to IPSO

Investigation / status request (the two directions are independent). Full field list: [`csv/pacs_028_Nexus_to_IPSO.csv`](csv/pacs_028_Nexus_to_IPSO.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `GrpHdr` | GroupHeader109__1 |  | MsgId and CreDtTm newly set by Nexus for every emission (FR-PI-001 Table 1 #1-#2). Group-header InstgAgt and InstdAgt Not Used. |
| `GrpHdr/MsgId` | Nexus_Pacs028MessageIdentification |  | 35 characters: YYYYMMDD + NXPS281 + 8-character sequence + 11-character sender identifier + X. Set a new identifier for every emission, dated today in UTC, usin… |
| `GrpHdr/CreDtTm` | Nexus_UTCDateTime | Nexus: UTC creation time of this emission, with millisecond precision (generator obligation) | ISODateTime constrained to UTC: trailing Z or no timezone offset only; numeric offsets rejected; fractional seconds optional (1-3 digits; TS-01). Values without… |
| `TxInf` | PaymentTransaction158__2 |  | Single transaction (TxInf exactly once). OrgnlInstrId, OrgnlEndToEndId, OrgnlTxId and OrgnlUETR mandatory (spec rows 11-14), copied from the Leg 2 pacs.008 PmtI… |
| `TxInf/OrgnlEndToEndId` | Nexus_Max35Id_CPMI |  | Mandatory. Copy the journaled Leg 2 pacs.008 PmtId/EndToEndId. |
| `TxInf/OrgnlUETR` | UUIDv4Identifier |  | Base UUIDv4 pattern, unchanged. OrgnlUETR is copied from the journaled Leg 2 pacs.008 PmtId/UETR (FR-PI-001 Table 1 #7), the correlation key for the Leg 3 pacs.… |

### camt.056 Nexus to IPSO

Cancellation sent by the Nexus Gateway on timeout. Full field list: [`csv/camt_056_Nexus_to_IPSO.csv`](csv/camt_056_Nexus_to_IPSO.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `Assgnmt` | CaseAssignment6__2 | Nexus for the cancellation request | Set by Nexus for the cancellation request. Reuse the assignment identification and creation time on retries. |
| `Assgnmt/Id` | Nexus_Camt056MessageIdentification |  | 35 characters: YYYYMMDD + NXCA561 + 8-character sequence + 11-character sender identifier + X. Set a new unique identification per cancellation case, dated toda… |
| `Assgnmt/Assgnr` | Party50Choice__1 | Nexus: Nexus Gateway | Set by Nexus: Nexus Gateway. |
| `Assgnmt/Assgnr/Agt` | BranchAndFinancialInstitutionIdent | Nexus: Nexus Gateway | Set by Nexus: Nexus Gateway. |
| `Assgnmt/Assgnr/Agt/FinInstnId` | FinancialInstitutionIdentification | Nexus: Nexus Gateway | Set by Nexus: Nexus Gateway. The XSD requires exactly one of BICFI, ClrSysMmbId or LEI. Generator obligation: use the Nexus Gateway BIC. The XSD structure also … |
| `Assgnmt/Assgne` | Party50Choice__1 | Nexus: Destination IPS from the Nexus Registry | Set by Nexus: Destination IPS from the Nexus Registry. |
| `Assgnmt/Assgne/Agt` | BranchAndFinancialInstitutionIdent | Nexus: Destination IPS from the Nexus Registry | Set by Nexus: Destination IPS from the Nexus Registry. |
| `Assgnmt/Assgne/Agt/FinInstnId` | FinancialInstitutionIdentification | Nexus: Destination IPS from the Nexus Registry | Set by Nexus: Destination IPS from the Nexus Registry. The XSD requires exactly one of BICFI, ClrSysMmbId or LEI. |
| `Assgnmt/CreDtTm` | Nexus_UTCDateTime | Nexus to the UTC creation time of this cancellation request | UTC date-time. Fractional seconds are optional with 1-3 digits. Use trailing Z or no timezone suffix; a missing suffix means UTC. Numeric timezone offsets are p… |
| `Undrlyg` | UnderlyingTransaction34__1 |  | Exactly one occurrence in this Nexus profile. |
| `Undrlyg/TxInf` | PaymentTransaction155__1 |  | Exactly one occurrence in this Nexus profile. |
| `Undrlyg/TxInf/OrgnlGrpInf` | OriginalGroupInformation29__3 |  | Populate from the journaled Leg 2 pacs.008 group header. |
| `Undrlyg/TxInf/OrgnlGrpInf/OrgnlMsgId` | Nexus_OriginalPacs008MessageIdenti |  | Copy Leg 2 pacs.008 GrpHdr/MsgId, in the Nexus PS08 format with usage purpose 1. |
| `Undrlyg/TxInf/OrgnlGrpInf/OrgnlMsgNmId` | Nexus_OriginalMessageNameIdentific |  | Fixed value: pacs.008.001.13. |
| `Undrlyg/TxInf/OrgnlGrpInf/OrgnlCreDtTm` | Nexus_UTCDateTime |  | UTC date-time. Fractional seconds are optional with 1-3 digits. Use trailing Z or no timezone suffix; a missing suffix means UTC. Numeric timezone offsets are p… |
| `Undrlyg/TxInf/OrgnlEndToEndId` | Nexus_Max35Id_CPMI |  | Copy Leg 2 pacs.008 PmtId/EndToEndId. Mandatory in this Nexus profile. |
| `Undrlyg/TxInf/OrgnlUETR` | UUIDv4Identifier |  | Copy Leg 2 pacs.008 PmtId/UETR. Mandatory in this Nexus profile. Correlation key for the responding camt.029. Generator obligation: one cancellation request per… |
| `Undrlyg/TxInf/OrgnlIntrBkSttlmAmt` | ActiveOrHistoricCurrencyAndAmount |  | Copy the original Leg 2 pacs.008 interbank settlement amount and its currency attribute. The XSD permits zero, at most 18 total digits and at most 5 fractional … |
| `Undrlyg/TxInf/OrgnlIntrBkSttlmAmt/@Ccy` | ActiveOrHistoricCurrencyCode |  | Required XML currency attribute of OrgnlIntrBkSttlmAmt. |
| `Undrlyg/TxInf/OrgnlIntrBkSttlmDt` | Nexus_UTCDate |  | Copy the original Leg 2 pacs.008 settlement date. Format YYYY-MM-DD with optional Z; numeric timezone offsets are prohibited. |
| `Undrlyg/TxInf/CxlRsnInf` | PaymentCancellationReason6__1 |  | Exactly one occurrence in this Nexus profile. |
| `Undrlyg/TxInf/CxlRsnInf/Rsn` | CancellationReason33Choice__1 |  |  |
| `Undrlyg/TxInf/CxlRsnInf/Rsn/Cd` | ExternalCancellationReason1Code |  | Set the configured cancellation reason for the TNHP-expiry scenario, default DS24. DS24 is a generator default, not an XSD fixed value or enumeration. |

### camt.029 IPSO to Nexus

Optional result from the Destination IPSO to Nexus after a camt.056. Full field list: [`csv/camt_029_IPSO_to_Nexus.csv`](csv/camt_029_IPSO_to_Nexus.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `Assgnmt` | CaseAssignment6__1 |  |  |
| `Assgnmt/Id` | Nexus_Camt029MessageIdentification |  | 35 characters: YYYYMMDD + NXCA291 + 8-character sequence + 11-character sender identifier + X. The embedded date must be today or yesterday in UTC. Sender ident… |
| `Assgnmt/Assgnr` | Party50Choice__1 |  | Runtime identity check: Destination IPS that received the corresponding camt.056. The identified Destination IPS must exist in reference data and be active. |
| `Assgnmt/Assgnr/Agt` | BranchAndFinancialInstitutionIdent |  | Runtime identity check: Destination IPS that received the corresponding camt.056. The identified Destination IPS must exist in reference data and be active. |
| `Assgnmt/Assgnr/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Runtime identity check: Destination IPS that received the corresponding camt.056. The identified Destination IPS must exist in reference data and be active. The… |
| `Assgnmt/Assgne` | Party50Choice__13 |  | Runtime identity check: configured Nexus Gateway. |
| `Assgnmt/Assgne/Agt` | BranchAndFinancialInstitutionIdent |  | Runtime identity check: configured Nexus Gateway. |
| `Assgnmt/Assgne/Agt/FinInstnId` | FinancialInstitutionIdentification |  | Runtime identity check: configured Nexus Gateway. The XSD requires exactly one of BICFI, ClrSysMmbId or LEI. Identifier preference: BICFI, then ClrSysMmbId, the… |
| `Assgnmt/CreDtTm` | Nexus_UTCDateTime |  | UTC date-time. Fractional seconds are optional with 1-3 digits. Use trailing Z or no timezone suffix; a missing suffix means UTC. Numeric timezone offsets are p… |
| `Sts` | InvestigationStatus6Choice__1 |  |  |
| `Sts/Conf` | ExternalInvestigationExecutionConf |  | Use a member of ExternalInvestigationExecutionConfirmation1Code. The XSD checks 1-4 characters; membership is checked at runtime. |
| `CxlDtls` | UnderlyingTransaction32__1 |  | Exactly one occurrence in this Nexus profile. |
| `CxlDtls/TxInfAndSts` | PaymentTransaction152__1 |  | Exactly one occurrence in this Nexus profile. |
| `CxlDtls/TxInfAndSts/OrgnlUETR` | UUIDv4Identifier |  | Must correlate to an outstanding camt.056 cancellation request. Correlation is checked at runtime; failure: admi.002 / AG09. |

### admi.004 IPSO to Nexus

IPSO availability: planned/unplanned downtime start, end, cancellation. Full field list: [`csv/admi_004_IPSO_to_Nexus.csv`](csv/admi_004_IPSO_to_Nexus.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `EvtInf` | Event2__1 |  | One system event per notification. |
| `EvtInf/EvtCd` | Nexus_EventCode |  | PIDN: pre-notification of future planned scheduled IPSO downtime. SIDN: actual start of previously notified scheduled IPSO downtime. UIDN: start of unscheduled … |
| `EvtInf/EvtTm` | Nexus_UTCDateTime |  | XSD: UTC date-time with optional fractional seconds of 1-3 digits. Trailing Z or no timezone suffix is permitted; no suffix means UTC. Numeric timezone offsets … |

### admi.004 Nexus to IPSO

IPSO availability: planned/unplanned downtime start, end, cancellation. Full field list: [`csv/admi_004_Nexus_to_IPSO.csv`](csv/admi_004_Nexus_to_IPSO.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `EvtInf` | Event2__2 |  | One system event per notification. |
| `EvtInf/EvtCd` | Nexus_OutboundEventCode |  | Nexus-system events: PNDN: planned downtime pre-notification. SNDN: actual scheduled start. UNDN: unscheduled start. ENDN: end of scheduled or unscheduled downt… |
| `EvtInf/EvtTm` | Nexus_UTCDateTime |  | XSD: UTC date-time with optional fractional seconds of 1-3 digits. Trailing Z or no timezone suffix is permitted; no suffix means UTC. Numeric timezone offsets … |

### admi.002 Nexus to IPSO

Technical reject after HTTP 202 (FF01, FF02, AG09, DS28). Full field list: [`csv/admi_002_Nexus_to_IPSO.csv`](csv/admi_002_Nexus_to_IPSO.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `RltdRef` | MessageReference |  | Copy the rejected message identification verbatim. For a rejected admi.004, which has no message identification, Nexus generates the reference. Max35Text delibe… |
| `RltdRef/Ref` | Max35Text |  | Copy the rejected message identification verbatim. For a rejected admi.004, which has no message identification, Nexus generates the reference. Max35Text delibe… |
| `Rsn` | RejectionReason2__1 |  |  |
| `Rsn/RjctgPtyRsn` | Nexus_RejectingPartyReason |  | FF02: SyntaxError, for technical validation failures after HTTP 202. AG09: PaymentNotReceived, for correlation failure on inbound acmt.024, pacs.002 or camt.029… |
| `Rsn/RjctnDtTm` | Nexus_UTCDateTime |  | XSD: UTC date-time with optional fractional seconds of 1-3 digits. Trailing Z or no timezone suffix is permitted; no suffix means UTC. Numeric timezone offsets … |

### admi.002 IPSO to Nexus

Technical reject after HTTP 202 (FF01, FF02, AG09, DS28). Full field list: [`csv/admi_002_IPSO_to_Nexus.csv`](csv/admi_002_IPSO_to_Nexus.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `RltdRef` | MessageReference |  | Copy the rejected message identification verbatim. Max35Text deliberately permits a reference that failed the original message format or character-set check. |
| `RltdRef/Ref` | Max35Text |  | Copy the rejected message identification verbatim. For a rejected admi.004, which has no message identification, Nexus generates the reference. Max35Text delibe… |
| `Rsn` | RejectionReason2__2 |  |  |
| `Rsn/RjctgPtyRsn` | Nexus_InboundRejectingPartyReason |  | FF01: File error FF02: SyntaxError, for technical validation failures after HTTP 202. AG09: PaymentNotReceived, for correlation failure on inbound acmt.024, pac… |
| `Rsn/RjctnDtTm` | Nexus_UTCDateTime |  | XSD: UTC date-time with optional fractional seconds of 1-3 digits. Trailing Z or no timezone suffix is permitted; no suffix means UTC. Numeric timezone offsets … |

### pacs.004 IPSO to Nexus

Defined for future use: not used in the current release. Full field list: [`csv/pacs_004_IPSO_to_Nexus.csv`](csv/pacs_004_IPSO_to_Nexus.csv).

**Required fields**

| Path | Type | Set by | Nexus rule |
|---|---|---|---|
| `MsgId` |  |  |  |
| `CreDtTm` |  |  |  |
| `NbOfTxs` |  |  | Always 1 |
| `SttlmInf` |  |  |  |
| `SttlmInf/SttlmMtd` |  |  |  |
| `SttlmInf/ClrSys` |  |  | Mandatory in Nexus |
| `SttlmInf/ClrSys/Cd` |  |  |  |
| `OrgnlEndToEndId` |  |  | Mandatory in line with CPMI |
| `OrgnlUETR` |  |  | Mandatory in line with CPMI |
| `RtrdIntrBkSttlmAmt` |  |  |  |
| `IntrBkSttlmDt` |  |  | Mandatory in line with CPMI |
| `RtrdInstdAmt` |  |  | Mandatory in line with CPMI |
| `AgrdRate` |  |  |  |
| `AgrdRate/PreAgrdXchgRate` |  |  |  |
| `AgrdRate/QtId` |  |  |  |
| `ChrgBr` | ChargeBearerType1Code |  |  |
| `ChrgsInf` |  |  |  |
| `ChrgsInf/Amt` |  |  | To be determiend as part of the dispute process |
| `ChrgsInf/Agt` |  |  |  |
| `InstgAgt` |  |  | Mandatory in line with CPMI |
| `InstgAgt/FinInstnId` |  |  |  |
| `InstdAgt` |  |  | Mandatory in line with CPMI |
| `InstdAgt/FinInstnId` |  |  |  |
| `RtrChain` |  |  | Mandatory in line with CPMI |
| `RtrChain/Dbtr` |  |  | Usage: Used to identify the Party Who Initiated the Transaction i.e. the Account owner at source side. Set By: Source PSP |
| `RtrChain/Dbtr/Nm` | Max140text |  | Usage: Name of the Account owner at source side. Set By: Source PSP |
| `RtrChain/Dbtr/PstlAdr` |  |  | Usage: Address of the Account owner at source side. Mandatory to fill in line with CPMI recommendations Set By: Source PSP |
| `RtrChain/Dbtr/PstlAdr/TwnNm` | text{1,35} |  | Mandatory in line with CPMI |
| `RtrChain/Dbtr/PstlAdr/Ctry` | text_x000D_
[A-Z]{2,2} |  | Mandatory in line with CPMI |
| `RtrChain/DbtrAcct` |  |  | Mandatory for Nexus |
| `RtrChain/DbtrAcct/Id` | Choice |  |  |
| `RtrChain/DbtrAgt` |  |  |  |
| `RtrChain/DbtrAgt/FinInstnId` |  |  |  |
| `RtrChain/CdtrAgt` |  |  |  |
| `RtrChain/CdtrAgt/FinInstnId` |  |  | See comments above |
| `RtrChain/Cdtr` |  |  |  |
| `RtrChain/Cdtr/Nm` | Max140text |  |  |
| `RtrChain/Cdtr/PstlAdr` |  |  |  |
| `RtrChain/Cdtr/PstlAdr/TwnNm` | text{1,35} |  | Mandatory in line with CPMI |
| `RtrChain/Cdtr/PstlAdr/Ctry` | text_x000D_
[A-Z]{2,2} |  | Mandatory in line with CPMI |
| `RtrChain/CdtrAcct` |  |  |  |
| `RtrChain/CdtrAcct/Id` | Choice |  |  |
| `RtrRsnInf` |  |  | Mandatory in line with CPMI |
| `RtrRsnInf/Rsn` |  |  | Mandatory in line with CPMI |
| `RtrRsnInf/Rsn/Cd` |  |  |  |
