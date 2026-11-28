# contracts: the `nexuspay-contracts` library (Java 25)

The NexusPay data contract as a Gradle module of this repo, next to `service/`. The same module is in
every NexusPay participant repo.

```text
contracts/
├── build.gradle.kts
├── src/main/java/com/nexuspay/contracts/     # the library (table below)
├── src/main/resources/nexus/xsd/             # the 17 restrictive Nexus XSDs (inbound = IPSO → Nexus, outbound = Nexus → IPSO)
├── src/test/java/com/nexuspay/contracts/     # tests
└── src/test/resources/samples/               # one schema-valid sample message per XSD
```

```bash
./gradlew :contracts:build     # JAXB classes from the XSDs, compile, tests against the samples
```

The service depends on it with `implementation(project(":contracts"))`. The jar is named
`nexuspay-contracts` and carries the XSDs, so code validates with `XsdValidator.load()` and no file paths.
Field-by-field rules from the Nexus Message Specifications are in
[`docs/contracts/CONTRACTS.md`](../docs/contracts/CONTRACTS.md).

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

The XSD covers structure and formats only. Runtime rules (duplicates, quote matching, correlation,
code-set membership) are checked by Nexus after HTTP 202 and need tests in the service.
Quick checks without a JDK: `python tools/validate.py inbound|outbound file.xml`.
