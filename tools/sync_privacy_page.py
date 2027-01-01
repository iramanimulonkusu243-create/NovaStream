#!/usr/bin/env python3
"""Régénère backend/src/privacy-text.js à partir des textes de l'application.

La politique de confidentialité s'affiche dans l'app (écran d'acceptation et onglet « Moi ») ET sur la page web
publique /privacy du backend, que Google Play et YouTube exigent. Les deux doivent dire exactement la même chose :
la source unique est app/src/main/res/values/strings.xml (clés privacy_*).

Usage (depuis la racine du dépôt) :  python3 tools/sync_privacy_page.py
Après toute modification du texte : relancer ce script, redéployer le backend, puis augmenter
AppPreferences.CURRENT_POLICY_VERSION pour que l'app redemande l'acceptation.
"""
import json
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
STRINGS = ROOT / "app" / "src" / "main" / "res" / "values" / "strings.xml"
OUTPUT = ROOT / "backend" / "src" / "privacy-text.js"

# Mêmes adresses que ExternalLinks.kt
YOUTUBE_TERMS = "https://www.youtube.com/t/terms"
GOOGLE_PRIVACY = "https://policies.google.com/privacy"
GOOGLE_PERMISSIONS = "https://myaccount.google.com/permissions"


def load_strings() -> dict:
    values = {}
    for element in ET.parse(STRINGS).getroot():
        if element.tag == "string":
            text = "".join(element.itertext())
            if element.get("name", "").startswith("privacy_") and "\\" in text:
                raise SystemExit(f"Échappement « \\ » non géré dans {element.get('name')} : utiliser du texte brut.")
            values[element.get("name")] = text
    return values


def main() -> None:
    s = load_strings()

    def section(prefix: str, links=()):
        return {
            "title": s[f"{prefix}_title"],
            "body": s[f"{prefix}_body"],
            "links": [{"label": label, "url": url} for label, url in links],
        }

    policy = {
        "title": s["privacy_title"],
        "intro": s["privacy_intro"],
        "sections": [
            section("privacy_youtube", [(s["profile_youtube_terms"], YOUTUBE_TERMS), (s["profile_google_privacy"], GOOGLE_PRIVACY)]),
            section("privacy_server"),
            section("privacy_player"),
            section("privacy_none"),
            section("privacy_device"),
            section("privacy_whatsapp"),
            section("privacy_downloads"),
            section("privacy_third"),
            section("privacy_revoke", [(s["privacy_revoke_link"], GOOGLE_PERMISSIONS)]),
            section("privacy_age"),
            section("privacy_changes"),
        ],
        "contactTitle": s["privacy_contact_title"],
        # %1$s (Android) devient le marqueur {email} côté web
        "contactBody": s["privacy_contact_body"].replace("%1$s", "{email}"),
    }

    body = json.dumps(policy, ensure_ascii=False, indent=2)
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(
        "// FICHIER GÉNÉRÉ — ne pas modifier à la main.\n"
        "// Source : app/src/main/res/values/strings.xml (clés privacy_*).\n"
        "// Pour le régénérer : python3 tools/sync_privacy_page.py\n"
        f"export const POLICY = {body};\n",
        encoding="utf-8",
    )
    print(f"écrit : {OUTPUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
