"""Validate Nexus ISO 20022 messages against the restrictive Nexus XSDs.

Usage:  python tools/validate.py <inbound|outbound> file.xml [file2.xml ...]
  inbound  = IPSO -> Nexus (what an IPS operator sends)
  outbound = Nexus -> IPSO (what an IPS operator receives)
The schema is picked from the message namespace (e.g. urn:...:pacs.008.001.13).
XSD checks cover structure and formats only; the runtime rules listed in each XSD header
(duplicates, quote matching, correlation, code-set membership) need application tests."""
import os, sys
from lxml import etree

XSD_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "contracts", "src", "main", "resources", "nexus", "xsd")

def main(direction, files):
    rc = 0
    for f in files:
        doc = etree.parse(f)
        ns = etree.QName(doc.getroot()).namespace
        msg = ns.rsplit(":", 1)[-1]                       # e.g. pacs.008.001.13
        xsd = os.path.join(XSD_DIR, f"{msg}_Nexus_{direction}.xsd")
        if not os.path.exists(xsd):
            print(f"NO XSD   {f}: no {direction} schema for {msg}"); rc = 1; continue
        schema = etree.XMLSchema(etree.parse(xsd))
        if schema.validate(doc):
            print(f"valid    {f} ({msg}, {direction})")
        else:
            rc = 1; print(f"INVALID  {f} ({msg}, {direction})")
            for e in schema.error_log: print(f"   line {e.line}: {e.message}")
    return rc

if __name__ == "__main__":
    if len(sys.argv) < 3 or sys.argv[1] not in ("inbound", "outbound"):
        print(__doc__); sys.exit(2)
    sys.exit(main(sys.argv[1], sys.argv[2:]))
