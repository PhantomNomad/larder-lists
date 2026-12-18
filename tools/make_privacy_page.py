#!/usr/bin/env python3
"""Builds server/pb_hooks/pages/privacy.html from docs/PRIVACY.md.

The server fills in {{SERVER}} (its address) and {{CONTACT}} (LARDER_CONTACT) when it shows the page.
Run after changing docs/PRIVACY.md:  python3 tools/make_privacy_page.py   (needs python3-markdown)
"""
import pathlib
import re

import markdown

root = pathlib.Path(__file__).resolve().parent.parent
text = (root / "docs/PRIVACY.md").read_text()

# On a server, speak about that server: its own address in the examples, and who runs it.
text = text.replace("https://larder.example.com", "https://{{SERVER}}")
text = re.sub(
    r"Each server has its own copy of this policy at `/privacy`.*?for whoever runs it\.",
    "This copy is on **{{SERVER}}**. For questions about the data on it, contact {{CONTACT}}.",
    text,
    flags=re.S,
)
text = text.replace("(see its `/privacy` page)", "(for this server, {{CONTACT}})")

body = markdown.markdown(text, extensions=["extra"])
template = (root / "server/pb_hooks/pages/_template.html").read_text()
html = template.replace("{{TITLE}}", "Larder Lists privacy policy").replace("{{BODY}}", body)
(root / "server/pb_hooks/pages/privacy.html").write_text(html)
print("Wrote server/pb_hooks/pages/privacy.html")
