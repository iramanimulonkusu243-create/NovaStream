// Page web publique /privacy : exigée par Google Play et par les règles de l'API YouTube.
// Le texte vient de privacy-text.js, généré à partir des textes de l'application (tools/sync_privacy_page.py).
import { POLICY } from "./privacy-text.js";

const EMAIL_PATTERN = /^[^\s@<>"']+@[^\s@<>"']+\.[^\s@<>"']+$/;

export function escapeHtml(text) {
  return String(text)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function contactHtml(contactEmail) {
  const email = (contactEmail || "").trim();
  if (!email) return "";

  const safe = escapeHtml(email);
  const link = EMAIL_PATTERN.test(email) ? `<a href="mailto:${safe}">${safe}</a>` : safe;
  const [before, after = ""] = escapeHtml(POLICY.contactBody).split("{email}");
  return `<h2>${escapeHtml(POLICY.contactTitle)}</h2>\n<p>${before}${link}${after}</p>`;
}

function sectionHtml(section) {
  const links = section.links
    .map((link) => `<li><a href="${escapeHtml(link.url)}" rel="noopener noreferrer">${escapeHtml(link.label)}</a></li>`)
    .join("");
  return [
    `<h2>${escapeHtml(section.title)}</h2>`,
    `<p>${escapeHtml(section.body)}</p>`,
    links ? `<ul>${links}</ul>` : "",
  ]
    .filter(Boolean)
    .join("\n");
}

/** Page HTML complète. `contactEmail` vient de la variable CONTACT_EMAIL du Worker (facultative). */
export function renderPrivacyPage(contactEmail) {
  return `<!doctype html>
<html lang="fr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>NovaStream — ${escapeHtml(POLICY.title)}</title>
<style>
  :root { color-scheme: light dark; --bg: #f4f4f6; --fg: #17171c; --muted: #5a5a66; --link: #c2202d; }
  @media (prefers-color-scheme: dark) { :root { --bg: #101014; --fg: #ececf1; --muted: #a8a8b5; --link: #ff7b84; } }
  body { margin: 0; background: var(--bg); color: var(--fg); font: 16px/1.6 system-ui, sans-serif; }
  main { max-width: 42rem; margin: 0 auto; padding: 1.5rem 1rem 3rem; }
  h1 { font-size: 1.6rem; margin: 0 0 .25rem; }
  h2 { font-size: 1.1rem; margin: 1.75rem 0 .25rem; }
  p, li { margin: .25rem 0; }
  .muted { color: var(--muted); }
  a { color: var(--link); }
</style>
</head>
<body>
<main>
<h1>NovaStream — ${escapeHtml(POLICY.title)}</h1>
<p class="muted">${escapeHtml(POLICY.intro)}</p>
${POLICY.sections.map(sectionHtml).join("\n")}
${contactHtml(contactEmail)}
</main>
</body>
</html>
`;
}
