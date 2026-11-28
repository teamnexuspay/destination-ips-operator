"""Generate a schema-valid sample message for every Nexus XSD, using the 2024 worked
example from the spec (EUR -> SGD, EUR 100 debited, rate 1.3774, SGD 135 credited).
Only elements required by the XSD are emitted, plus the optional ones listed in OPTIONAL;
values come from VALUES (by element path suffix) or from a type-based default."""
import glob, os, re, sys
from lxml import etree

XS = "{http://www.w3.org/2001/XMLSchema}"
HERE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))  # repo root
XSD_DIR = os.path.join(HERE, "contracts", "src", "main", "resources", "nexus", "xsd")
OUT = os.path.join(HERE, "contracts", "src", "test", "resources", "samples")
os.makedirs(OUT, exist_ok=True)

UETR = "3f2b1c9e-7a4d-4e8b-9c1a-5d6e7f8a9b0c"
QUOTE = "a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d"
DATE = "2026-11-28"
TS = "2026-11-28T09:30:00.123Z"
SIPS, DIPS, NEXUS = "SIPSDEFFXXX", "DIPSSGSGXXX", "NXGWSGSGXXX"   # sender ids (BIC-11) used in Message IDs

def msgid(code, purpose="1", sender=SIPS, seq="00000001"):
    return f"20261128NX{code}{purpose}{seq}{sender}X"

# element-path suffix -> value (first match wins; paths use local names joined by '/')
COMMON = {
    "CreDtTm": TS, "AccptncDtTm": TS, "OrgnlCreDtTm": TS, "RjctnDtTm": TS, "EvtTm": TS,
    "IntrBkSttlmDt": DATE, "OrgnlIntrBkSttlmDt": DATE, "FctvIntrBkSttlmDt/Dt": DATE,
    "UETR": UETR, "OrgnlUETR": UETR, "QtId": QUOTE,
    "NbOfTxs": "1", "SttlmMtd": "CLRG", "ClrSys/Cd": "TIP", "ChrgBr": "DEBT",
    "EndToEndId": "E2E-20261128-0001", "OrgnlEndToEndId": "E2E-20261128-0001",
    "PreAgrdXchgRate": "1.37740000", "XchgRate": "1.37740000",
    "UnitCcy": "EUR", "QtdCcy": "SGD", "SrcCcy": "EUR", "TrgtCcy": "SGD",
    "Nm": "Anna Schmidt", "TwnNm": "Berlin", "Ctry": "DE",
    "IBAN": "DE89370400440532013000", "Othr/Id": "0123456789",
    "OrgnlMsgNmId": "pacs.008.001.13", "TxSts": "ACCC",
    "BICFI": "SRCPDEFFXXX",
}
DOCS = {
 "pacs.008.001.13_Nexus_inbound": dict(values={
    "GrpHdr/MsgId": msgid("PS08"),
    "IntrBkSttlmAmt": ("98.50", "EUR"), "InstdAmt": ("100.00", "EUR"),
    "InstgAgt/FinInstnId/BICFI": "SRCPDEFFXXX", "InstdAgt/FinInstnId/BICFI": "SRCSDEFFXXX",
    "DbtrAgt/FinInstnId/BICFI": "SRCPDEFFXXX", "CdtrAgt/FinInstnId/BICFI": "DSTPSGSGXXX",
    "IntrmyAgt1/FinInstnId/BICFI": "SRCSDEFFXXX", "IntrmyAgt2/FinInstnId/BICFI": "DSTSSGSGXXX",
    "FXAgt/FinInstnId/BICFI": "FXPRGB2LXXX", "IntrmyAgt1Acct/Id/Othr/Id": "FXPEUR0001", "IntrmyAgt2Acct/Id/Othr/Id": "FXPSGD0001", "PrvsInstgAgt1Acct/Id/Othr/Id": "FXPEUR0001",
    "Cdtr/Nm": "Tan Wei Ling", "Cdtr/PstlAdr/TwnNm": "Singapore", "Cdtr/PstlAdr/Ctry": "SG",
    "CdtrAcct/Id/Othr/Id": "1234567890",
  }, choose={"CdtrAcct/Id": "Othr", "IntrmyAgt1Acct/Id": "Othr", "IntrmyAgt2Acct/Id": "Othr", "PrvsInstgAgt1Acct/Id": "Othr"}, charges=[("1.50", "EUR", "SRCPDEFFXXX"), ("0.67", "SGD", "DSTPSGSGXXX")],
  optional=["QtId", "FXAgt", "UnitCcy", "QtdCcy", "IntrmyAgt1", "IntrmyAgt1Acct", "IntrmyAgt1Acct/Id", "IntrmyAgt2", "IntrmyAgt2Acct", "IntrmyAgt2Acct/Id", "PmtTpInf", "InstrPrty", "Purp", "RmtInf", "Ustrd"],
  extra={"InstrPrty": "NORM", "Purp/Cd": "GDDS", "Ustrd": "Invoice 4711"}),
 "pacs.008.001.13_Nexus_outbound": dict(values={
    "GrpHdr/MsgId": msgid("PS08", sender=NEXUS), "ClrSys/Cd": "FST",
    "IntrBkSttlmAmt": ("135.67", "SGD"), "InstdAmt": ("100.00", "EUR"),
    "InstgAgt/FinInstnId/BICFI": "DSTSSGSGXXX", "InstdAgt/FinInstnId/BICFI": "DSTPSGSGXXX",
    "DbtrAgt/FinInstnId/BICFI": "SRCPDEFFXXX", "CdtrAgt/FinInstnId/BICFI": "DSTPSGSGXXX",
    "PrvsInstgAgt1/FinInstnId/BICFI": "SRCSDEFFXXX", "IntrmyAgt2/FinInstnId/BICFI": "DSTSSGSGXXX",
    "FXAgt/FinInstnId/BICFI": "FXPRGB2LXXX", "IntrmyAgt1Acct/Id/Othr/Id": "FXPEUR0001", "IntrmyAgt2Acct/Id/Othr/Id": "FXPSGD0001", "PrvsInstgAgt1Acct/Id/Othr/Id": "FXPEUR0001",
    "Cdtr/Nm": "Tan Wei Ling", "Cdtr/PstlAdr/TwnNm": "Singapore", "Cdtr/PstlAdr/Ctry": "SG",
    "CdtrAcct/Id/Othr/Id": "1234567890",
  }, choose={"CdtrAcct/Id": "Othr", "IntrmyAgt1Acct/Id": "Othr", "IntrmyAgt2Acct/Id": "Othr", "PrvsInstgAgt1Acct/Id": "Othr"}, charges=[("1.50", "EUR", "SRCPDEFFXXX"), ("0.67", "SGD", "DSTPSGSGXXX")],
  optional=["QtId", "FXAgt", "UnitCcy", "QtdCcy", "QtnDtTm", "PrvsInstgAgt1", "PrvsInstgAgt1Acct", "IntrmyAgt2", "IntrmyAgt2Acct"]),
 "pacs.002.001.15_Nexus_inbound": dict(values={
    "GrpHdr/MsgId": msgid("PS02", sender=DIPS), "OrgnlMsgId": msgid("PS08", sender=NEXUS),
    "InstgAgt/FinInstnId/BICFI": "DSTPSGSGXXX", "InstdAgt/FinInstnId/BICFI": "SRCPDEFFXXX"},
  optional=["FctvIntrBkSttlmDt"]),
 "pacs.002.001.15_Nexus_outbound": dict(values={
    "GrpHdr/MsgId": msgid("PS02", sender=NEXUS), "OrgnlMsgId": msgid("PS08"),
    "InstgAgt/FinInstnId/BICFI": "NXGWSGSGXXX", "InstdAgt/FinInstnId/BICFI": "SRCPDEFFXXX"},
  optional=["FctvIntrBkSttlmDt"]),
 "acmt.023.001.04_Nexus_inbound": dict(values={"Assgnmt/MsgId": msgid("AC23"),
    "Assgnr/Agt/FinInstnId/BICFI": "SRCPDEFFXXX", "Assgne/Agt/FinInstnId/BICFI": "NXGWSGSGXXX",
    "Vrfctn/Id": "20261128SIPSDEFFXXXSRCPDEFFXXX00001", "Prxy/Tp/Cd": "MBNO", "Prxy/Id": "+65-91234567", "PtyAndAcctId/Agt/FinInstnId/PstlAdr/Ctry": "SG", "Cretr/Pty/Id/OrgId/Othr/Id": "SRCPDEFFXXX", "Cretr/Pty/Nm": "Source PSP AG", "SchmeNm/Cd": "BANK", "Ctry": "DE"},
  choose={"PtyAndAcctId/Acct": "Prxy"}, optional=["Agt/FinInstnId/PstlAdr", "Agt/FinInstnId/PstlAdr/Ctry"],
  drop=["PtyAndAcctId/Agt/FinInstnId/BICFI"]),   # proxy lookup: only the destination country is known
 "acmt.023.001.04_Nexus_outbound": dict(values={"Assgnmt/MsgId": msgid("AC23", sender=NEXUS),
    "Assgnr/Agt/FinInstnId/BICFI": "NXGWSGSGXXX", "Assgne/Agt/FinInstnId/BICFI": "DIPSSGSGXXX",
    "Vrfctn/Id": "20261128SIPSDEFFXXXSRCPDEFFXXX00001", "Prxy/Tp/Cd": "MBNO", "Prxy/Id": "+65-91234567", "PtyAndAcctId/Agt/FinInstnId/BICFI": "DIPSSGSGXXX", "PtyAndAcctId/Agt/FinInstnId/PstlAdr/Ctry": "SG", "Cretr/Pty/Id/OrgId/Othr/Id": "SRCPDEFFXXX", "Cretr/Pty/Nm": "Source PSP AG", "SchmeNm/Cd": "BANK", "Ctry": "DE"},
  choose={"PtyAndAcctId/Acct": "Prxy"}, optional=["Agt/FinInstnId/PstlAdr", "Agt/FinInstnId/PstlAdr/Ctry"]),
 "acmt.024.001.04_Nexus_inbound": dict(values={"Assgnmt/MsgId": msgid("AC24", sender=DIPS),
    "Assgnr/Agt/FinInstnId/BICFI": "DIPSSGSGXXX", "Assgne/Agt/FinInstnId/BICFI": "NXGWSGSGXXX",
    "OrgnlId": "20261128SIPSDEFFXXXSRCPDEFFXXX00001", "Vrfctn": "true", "Nm": "Tan Wei Ling", "Ctry": "SG", "BICFI": "DSTPSGSGXXX", "UpdtdPtyAndAcctId/Acct/Id/Othr/Id": "1234567890", "UpdtdPtyAndAcctId/Agt/FinInstnId/BICFI": "DSTPSGSGXXX"}, optional=["UpdtdPtyAndAcctId", "BICFI"], choose={"UpdtdPtyAndAcctId/Acct/Id": "Othr"}),
 "acmt.024.001.04_Nexus_outbound": dict(values={"Assgnmt/MsgId": msgid("AC24", sender=NEXUS),
    "Assgnr/Agt/FinInstnId/BICFI": "NXGWSGSGXXX", "Assgne/Agt/FinInstnId/BICFI": "SRCPDEFFXXX",
    "OrgnlId": "20261128SIPSDEFFXXXSRCPDEFFXXX00001", "Vrfctn": "true", "Nm": "Tan W*** L***", "Ctry": "SG", "BICFI": "DSTPSGSGXXX", "UpdtdPtyAndAcctId/Acct/Id/Othr/Id": "1234567890", "UpdtdPtyAndAcctId/Agt/FinInstnId/BICFI": "DSTPSGSGXXX"}, optional=["UpdtdPtyAndAcctId", "BICFI"], choose={"UpdtdPtyAndAcctId/Acct/Id": "Othr"}),
 "pacs.028.001.06_Nexus_inbound": dict(values={"GrpHdr/MsgId": msgid("PS28")}),
 "pacs.028.001.06_Nexus_outbound": dict(values={"GrpHdr/MsgId": msgid("PS28", sender=NEXUS),
    "InstgAgt/FinInstnId/BICFI": "NXGWSGSGXXX", "InstdAgt/FinInstnId/BICFI": "DIPSSGSGXXX",
    "DbtrAgt/FinInstnId/BICFI": "SRCPDEFFXXX", "CdtrAgt/FinInstnId/BICFI": "DSTPSGSGXXX"}),
 "camt.056.001.11_Nexus_outbound": dict(values={"Assgnmt/Id": msgid("CA56", sender=NEXUS),
    "Assgnr/Agt/FinInstnId/BICFI": "NXGWSGSGXXX", "Assgne/Agt/FinInstnId/BICFI": "DIPSSGSGXXX",
    "OrgnlMsgId": msgid("PS08", sender=NEXUS), "OrgnlIntrBkSttlmAmt": ("135.67", "SGD"), "Rsn/Cd": "DS24"}),
 "camt.029.001.13_Nexus_inbound": dict(values={"Assgnmt/Id": msgid("CA29", sender=DIPS),
    "Assgnr/Agt/FinInstnId/BICFI": "DIPSSGSGXXX", "Assgne/Agt/FinInstnId/BICFI": "NXGWSGSGXXX", "Conf": "CNCL"}),
 "camt.054.001.13_Nexus_outbound": dict(values={"GrpHdr/MsgId": msgid("CA54", sender=NEXUS),
    "Ntfctn/Id": "NXRECON-SIPSDEFF-20261127", "FrDtTm": "2026-11-27T00:00:00.000Z", "ToDtTm": "2026-11-27T23:59:59.999Z",
    "Acct/Id/Othr/Id": "SIPSDEFFXXX", "TtlNtries/NbOfNtries": "1", "TtlNtries/Sum": "98.50", "TtlCdtNtries/NbOfNtries": "0", "TtlCdtNtries/Sum": "0", "TtlDbtNtries/NbOfNtries": "1", "TtlDbtNtries/Sum": "98.50", "Ntry/Amt": ("98.50", "EUR"), "CdtDbtInd": "DBIT",
    "Sts/Prtry": "BOOK", "Domn/Cd": "PMNT", "Fmly/Cd": "IRCT", "SubFmlyCd": "XBCT",
    "Refs/MsgId": msgid("PS08"), "InstdAmt/Amt": ("100.00", "EUR"), "TxAmt/Amt": ("98.50", "EUR"),
    "Rcrd/Amt": ("1.50", "EUR"), "TxDtls/Chrgs/Rcrd/Agt/FinInstnId/BICFI": "SRCPDEFFXXX"},
  optional=["Ntry"]),
 "admi.002.001.01_Nexus_inbound": dict(values={"Ref": msgid("PS08", sender=NEXUS), "RjctgPtyRsn": "FF02",
    "RsnDesc": "Format: /Document/FIToFICstmrCdtTrf/CdtTrfTxInf/Cdtr/Nm - value exceeds 140 characters"}, optional=["RsnDesc"]),
 "admi.002.001.01_Nexus_outbound": dict(values={"Ref": msgid("PS02", sender=DIPS), "RjctgPtyRsn": "AG09",
    "RsnDesc": "Correlation: /Document/FIToFIPmtStsRpt/TxInfAndSts/OrgnlUETR - no outstanding pacs.008"}, optional=["RsnDesc"]),
 "admi.004.001.02_Nexus_inbound": dict(values={"EvtCd": "PIDN", "EvtParam": "EXPECTED_DURATION=PT2H",
    "EvtDesc": "Planned maintenance of the source IPS", "EvtTm": "2026-11-29T01:00:00.000Z"}, optional=["EvtParam", "EvtDesc"]),
 "admi.004.001.02_Nexus_outbound": dict(values={"EvtCd": "PDDN", "EvtParam": "EXPECTED_DURATION=PT2H",
    "EvtDesc": "Planned downtime of a destination IPS", "EvtTm": "2026-11-29T01:00:00.000Z"}, optional=["EvtParam", "EvtDesc"]),
}

def default_for(tname, types):
    """Pick a value for a simple type by name/pattern."""
    t = types.get(tname)
    base = tname
    pats, enums = [], []
    while t is not None:
        r = t.find(f"{XS}restriction")
        if r is None: break
        enums += [e.get("value") for e in r.findall(f"{XS}enumeration")]
        pats += [p.get("value") for p in r.findall(f"{XS}pattern")]
        base = r.get("base", "")
        t = types.get(base.split(":")[-1])
    if enums: return enums[0]
    n = tname.lower()
    if "uuid" in n: return UETR
    if "bic" in n: return "SRCPDEFFXXX"
    if "lei" in n: return "529900T8BM49AURSDO55"
    if "iban" in n: return "DE89370400440532013000"
    if "currencycode" in n: return "EUR"
    if "countrycode" in n: return "DE"
    if "utcdatetime" in n or base.endswith("dateTime"): return TS
    if "utcdate" in n or base.endswith("date"): return DATE
    if "boolean" in base or "indicator" in n: return "true"
    if base.endswith("decimal") or "rate" in n or "number" in n: return "1"
    for p in pats:
        m = re.fullmatch(r"\[0-9\]\{8\}NX([A-Z0-9]{4})([0-9])\[A-Z0-9\]\{8\}\[A-Z0-9\]\{11\}X", p)
        if m: return msgid(m.group(1), m.group(2))
    if "max4" in n or "4alpha" in n or "code" in n: return "TEST"
    return "TEST"

def build(xsd_path, cfg):
    doc = etree.parse(xsd_path)
    root = doc.getroot()
    ns = root.get("targetNamespace")
    ctypes = {c.get("name"): c for c in root.findall(f"{XS}complexType")}
    stypes = {s.get("name"): s for s in root.findall(f"{XS}simpleType")}
    vals = dict(COMMON); vals.update(cfg.get("values", {})); vals.update(cfg.get("extra", {}))
    opt = set(cfg.get("optional", [])) | set(cfg.get("extra", {}).keys())
    choose = cfg.get("choose", {})

    def lookup(path):
        for k in sorted(vals, key=lambda k: -len(k)):
            if path == k or path.endswith("/" + k): return vals[k]
        return None

    def emit(parent, name, tname, path):
        el = etree.SubElement(parent, f"{{{ns}}}{name}")
        tn = tname.split(":")[-1]
        if tn in ctypes:
            fill(el, ctypes[tn], path)
        else:
            v = lookup(path)
            el.text = v if isinstance(v, str) else (v[0] if v else default_for(tn, stypes))
        return el

    def fill(el, ct, path):
        sc = ct.find(f"{XS}simpleContent")
        if sc is not None:
            ext = sc.find(f"{XS}extension")
            v = lookup(path)
            el.text = v[0] if isinstance(v, tuple) else (v or "1.00")
            for a in ext.findall(f"{XS}attribute"):
                el.set(a.get("name"), v[1] if isinstance(v, tuple) else "EUR")
            return
        for grp in ct:
            walk(el, grp, path)

    def walk(el, grp, path):
        tag = grp.tag.replace(XS, "")
        if tag == "sequence":
            for ch in grp: walk(el, ch, path)
        elif tag == "choice":
            opts = [c for c in grp if c.tag == f"{XS}element"]
            pick = opts[0]
            forced = next((v for k, v in choose.items() if path.endswith(k)), None)
            for c in opts:
                if forced and c.get("name") == forced: pick = c; break
                if not forced and lookup(path + "/" + c.get("name")) is not None and c.get("name") in ("Prxy", "BICFI", "IBAN", "Cd", "Prtry", "Dt"): pick = c
            walk(el, pick, path)
        elif tag == "element":
            name = grp.get("name"); p = f"{path}/{name}" if path else name
            mn = int(grp.get("minOccurs", "1"))
            if mn == 0 and name not in opt and not any(p.endswith("/" + o) for o in opt):
                return
            if name == "ChrgsInf" and cfg.get("charges"):
                for amt, ccy, bic in cfg["charges"]:
                    c = etree.SubElement(el, f"{{{ns}}}ChrgsInf")
                    a = etree.SubElement(c, f"{{{ns}}}Amt"); a.text = amt; a.set("Ccy", ccy)
                    g = etree.SubElement(c, f"{{{ns}}}Agt"); f_ = etree.SubElement(g, f"{{{ns}}}FinInstnId")
                    b = etree.SubElement(f_, f"{{{ns}}}BICFI"); b.text = bic
                return
            for _ in range(max(mn, 1)):
                emit(el, name, grp.get("type"), p)

    rootel = etree.Element(f"{{{ns}}}Document", nsmap={None: ns})
    fill(rootel, ctypes["Document"], "")
    return etree.ElementTree(rootel)

ok = True
for name, cfg in DOCS.items():
    xsd = os.path.join(XSD_DIR, name + ".xsd")
    tree = build(xsd, cfg)
    for path in cfg.get("drop", []):   # optional elements the generator would otherwise fill
        for e in tree.getroot().iter("{*}" + path.split("/")[-1]):
            if "/".join(a.tag.split("}")[1] for a in reversed(list(e.iterancestors()))).endswith("/".join(path.split("/")[:-1])):
                e.getparent().remove(e)
    schema = etree.XMLSchema(etree.parse(xsd))
    out = os.path.join(OUT, name.replace("_Nexus_", "_") + ".xml")
    tree.write(out, pretty_print=True, xml_declaration=True, encoding="UTF-8")
    if schema.validate(tree):
        print("valid  ", os.path.basename(out))
    else:
        ok = False
        print("INVALID", os.path.basename(out))
        for e in list(schema.error_log)[:6]: print("   ", e.line, e.message[:180])
sys.exit(0 if ok else 1)
