# nexuspay-contracts (Java 25)

Java library for the NexusPay data contract, built from the 17 Nexus XSDs in `../xsd`.

```bash
./gradlew build        # JAXB classes from the XSDs, compile, tests against ../samples
```

Needs JDK 25; Gradle downloads it automatically if it is missing (foojay toolchain resolver).
From a service in the same repo: `includeBuild("contracts/java")` in `settings.gradle.kts`, then
`implementation("com.nexuspay:nexuspay-contracts:0.1.0")`.

| Class | What it does |
|---|---|
| `IsoXml` | Reads and writes messages as the generated classes (`com.nexuspay.contracts.iso.<message>.<direction>.Document`), validating against the XSD both ways |
| `XsdValidator` | XSD check using only the JDK; picks the XSD from the root namespace and direction |
| `NexusMessage` | The 17 profiles: name, direction, XSD file, namespace, Message ID type, Java package |
| `MessageIds` | 35-character Message ID: build, parse, today-or-yesterday (UTC) check |
| `VerificationIds` | 35-character acmt.023 Verification ID |
| `ExchangeRates` | Exactly 8 decimals for `PreAgrdXchgRate` (the XSD allows 10; Nexus rejects more than 8 with `admi.002 FF02`); destination amount ROUND_HALF_UP |
| `NexusTime` | UTC millisecond timestamps; rejects numeric offsets |
| `Uetrs` | UUID v4 UETRs |
| `PaymentStatus` | pacs.002 statuses and how Nexus forwards them to the source side |

The XSD covers structure and formats only. Runtime rules (duplicates, quote matching,
correlation, code-set membership) are checked by Nexus after HTTP 202 and need tests in each
service. The Python tools in `../tools` stay for quick checks without a JDK.
