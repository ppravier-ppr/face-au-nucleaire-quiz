#!/usr/bin/env python3
"""Scrape all published French fact sheets (idées reçues) from faceaunucleaire.fr."""

from __future__ import annotations

import html
import json
import re
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor, as_completed
from html.parser import HTMLParser
from pathlib import Path
from typing import Any

BASE_DIR = Path("/home/antigravity/face-au-nucleaire-quiz")
DATA_DIR = BASE_DIR / "tools" / "data"
BATCHES_DIR = DATA_DIR / "batches"
FIXTURES_DIR = BASE_DIR / "app" / "src" / "test" / "resources" / "fixtures"

API_BASE = "https://faceaunucleaire.fr/wp-json/wp/v2"
USER_AGENT = "Mozilla/5.0 (X11; Linux x86_64) FaceAuNucleaireQuizBuilder/1.0"

BLOCK_TAGS = {"p", "h1", "h2", "h3", "h4", "h5", "h6", "li", "blockquote", "figcaption", "tr"}
SKIP_TAGS = {"script", "style", "noscript"}


def clean_text(raw: str) -> str:
    """Unescape HTML entities and normalize exotic spaces while preserving paragraphs."""
    text = html.unescape(raw)
    # Replace non-breaking and thin spaces with standard space
    text = text.replace("\xa0", " ").replace("\u2009", " ").replace("\u202f", " ").replace("\u200b", "")
    # Normalize CRLF
    text = text.replace("\r\n", "\n").replace("\r", "\n")
    lines = []
    for line in text.split("\n"):
        collapsed = re.sub(r"[ \t]+", " ", line).strip()
        if collapsed:
            lines.append(collapsed)
    return "\n\n".join(lines)


class HtmlToTextParser(HTMLParser):
    """Minimal dependency-free HTML-to-paragraph-text extractor."""

    def __init__(self) -> None:
        super().__init__(convert_charrefs=True)
        self._parts: list[str] = []
        self._skip_depth = 0
        self._in_li = False

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        t = tag.lower()
        if t in SKIP_TAGS:
            self._skip_depth += 1
            return
        if self._skip_depth > 0:
            return
        if t in BLOCK_TAGS:
            self._parts.append("\n")
            if t == "li":
                self._parts.append("- ")
                self._in_li = True
        elif t == "br":
            self._parts.append("\n")

    def handle_endtag(self, tag: str) -> None:
        t = tag.lower()
        if t in SKIP_TAGS and self._skip_depth > 0:
            self._skip_depth -= 1
            return
        if self._skip_depth > 0:
            return
        if t in BLOCK_TAGS:
            self._parts.append("\n")
            if t == "li":
                self._in_li = False

    def handle_data(self, data: str) -> None:
        if self._skip_depth == 0:
            self._parts.append(data)

    def get_text(self) -> str:
        return clean_text("".join(self._parts))


def html_to_text(fragment: str) -> str:
    parser = HtmlToTextParser()
    parser.feed(fragment)
    parser.close()
    return parser.get_text()


class SectionDivExtractor(HTMLParser):
    """Extract the inner HTML of the <div class="prose ..."> following a specific <h2> heading."""

    def __init__(self, target_heading_prefix: str) -> None:
        super().__init__(convert_charrefs=False)
        self.target = target_heading_prefix.lower()
        self._in_h2 = False
        self._h2_buf: list[str] = []
        self._awaiting_prose_div = False
        self._capturing_div = False
        self._div_depth = 0
        self._captured: list[str] = []
        self.found = False

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        t = tag.lower()
        attr_dict = dict(attrs)
        if self._capturing_div:
            if t == "div":
                self._div_depth += 1
            self._captured.append(self.get_starttag_text() or f"<{tag}>")
            return
        if t == "h2":
            self._in_h2 = True
            self._h2_buf.clear()
        elif self._awaiting_prose_div and t == "div":
            cls = attr_dict.get("class") or ""
            if "prose" in cls.split():
                self._capturing_div = True
                self._awaiting_prose_div = False
                self._div_depth = 1
                self.found = True

    def handle_endtag(self, tag: str) -> None:
        t = tag.lower()
        if self._capturing_div:
            if t == "div":
                self._div_depth -= 1
                if self._div_depth == 0:
                    self._capturing_div = False
                    return
            self._captured.append(f"</{tag}>")
            return
        if t == "h2" and self._in_h2:
            self._in_h2 = False
            heading_text = clean_text(html.unescape("".join(self._h2_buf))).lower()
            if heading_text.startswith(self.target):
                self._awaiting_prose_div = True

    def handle_startendtag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        if self._capturing_div:
            self._captured.append(self.get_starttag_text() or f"<{tag}/>")

    def handle_data(self, data: str) -> None:
        if self._capturing_div:
            self._captured.append(data)
        elif self._in_h2:
            self._h2_buf.append(data)

    def handle_entityref(self, name: str) -> None:
        text = f"&{name};"
        if self._capturing_div:
            self._captured.append(text)
        elif self._in_h2:
            self._h2_buf.append(text)

    def handle_charref(self, name: str) -> None:
        text = f"&#{name};"
        if self._capturing_div:
            self._captured.append(text)
        elif self._in_h2:
            self._h2_buf.append(text)

    def get_inner_html(self) -> str:
        return "".join(self._captured)


def extract_section_html(page_html: str, heading_prefix: str) -> str:
    parser = SectionDivExtractor(heading_prefix)
    parser.feed(page_html)
    parser.close()
    return parser.get_inner_html()


def fetch_url(url: str, retries: int = 3) -> tuple[str, dict[str, str]]:
    last_err: Exception | None = None
    for attempt in range(retries):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
            with urllib.request.urlopen(req, timeout=25) as resp:
                hdrs = {k.lower(): v for k, v in resp.headers.items()}
                return resp.read().decode("utf-8", errors="replace"), hdrs
        except (urllib.error.URLError, TimeoutError, OSError) as err:
            last_err = err
            time.sleep(1.0 * (attempt + 1))
    raise RuntimeError(f"Failed fetching {url}: {last_err}")


def normalize_verdict(raw: str) -> str:
    v = clean_text(raw).rstrip("! ").strip()
    mapping = {
        "faux": "Faux",
        "vrai": "Vrai",
        "biaisé": "Biaisé",
        "biaise": "Biaisé",
        "trompeur": "Trompeur",
        "incomplet": "Incomplet",
        "nuancé": "Nuancé",
        "plutôt faux": "Plutôt faux",
        "plutôt vrai": "Plutôt vrai",
    }
    return mapping.get(v.lower(), v)


def extract_claim_review(page_html: str) -> dict[str, Any] | None:
    for block in re.findall(r'<script[^>]*type=["\']application/ld\+json["\'][^>]*>(.*?)</script>', page_html, re.S):
        if '"ClaimReview"' not in block and "'ClaimReview'" not in block:
            continue
        try:
            parsed = json.loads(block)
        except json.JSONDecodeError:
            continue
        if isinstance(parsed, dict):
            if parsed.get("@type") == "ClaimReview":
                return parsed
            for g in parsed.get("@graph", []):
                if isinstance(g, dict) and g.get("@type") == "ClaimReview":
                    return g
    return None


def extract_verdict_from_html(page_html: str) -> str:
    m = re.search(r'<p\s+class="text-2xl font-bold"[^>]*>(.*?)</p>', page_html, re.S)
    if m:
        return normalize_verdict(html_to_text(m.group(1)))
    return ""


def extract_sources(page_html: str) -> list[str]:
    src_html = extract_section_html(page_html, "Sources")
    if not src_html:
        return []
    # Extract individual paragraphs or list items, preserving anchor URLs where present
    blocks = re.findall(r"<(?:p|li)[^>]*>(.*?)</(?:p|li)>", src_html, re.S | re.I)
    if not blocks:
        blocks = [src_html]
    sources: list[str] = []
    for blk in blocks:
        # Append href URL if anchor text doesn't already contain the URL
        def repl_link(match: re.Match[str]) -> str:
            href = html.unescape(match.group(1)).strip()
            label = html_to_text(match.group(2))
            if not label:
                return href
            if href.startswith("http") and href not in label:
                return f"{label} ({href})"
            return label

        blk_with_urls = re.sub(r'<a[^>]*href=["\']([^"\']+)["\'][^>]*>(.*?)</a>', repl_link, blk, flags=re.S | re.I)
        txt = html_to_text(blk_with_urls).strip()
        if txt and not re.fullmatch(r"[\[\]\d\s.]+", txt):
            sources.append(txt)
    return sources


def scrape_one(item: dict[str, Any], cat_map: dict[int, str]) -> dict[str, Any]:
    post_id = int(item["id"])
    url = item["link"]
    page_html, _ = fetch_url(url)

    cr = extract_claim_review(page_html)
    verdict = ""
    summary_short = ""
    if cr:
        verdict = normalize_verdict(str(cr.get("reviewRating", {}).get("alternateName", "")))
        summary_short = clean_text(str(cr.get("itemReviewed", {}).get("description", "")))

    if not verdict:
        verdict = extract_verdict_from_html(page_html)
    if not summary_short:
        en_bref_html = extract_section_html(page_html, "En bref")
        summary_short = html_to_text(en_bref_html)

    en_detail_html = extract_section_html(page_html, "En détail")
    detail_text = html_to_text(en_detail_html) if en_detail_html else html_to_text(item["content"]["rendered"])
    sources = extract_sources(page_html)

    cats = [cat_map[cid] for cid in item.get("categorie", []) if cid in cat_map]

    return {
        "id": post_id,
        "slug": item["slug"],
        "title": clean_text(item["title"]["rendered"]),
        "verdict": verdict,
        "categories": cats,
        "summaryShort": summary_short,
        "detailText": detail_text,
        "sources": sources,
        "url": url,
        "modifiedAt": item.get("modified_gmt", ""),
        "_raw_html": page_html,
    }


def main() -> None:
    DATA_DIR.mkdir(parents=True, exist_ok=True)
    BATCHES_DIR.mkdir(parents=True, exist_ok=True)
    FIXTURES_DIR.mkdir(parents=True, exist_ok=True)

    cats_raw, _ = fetch_url(f"{API_BASE}/categorie?per_page=100")
    cat_map = {int(c["id"]): clean_text(c["name"]) for c in json.loads(cats_raw)}

    first_raw, hdrs = fetch_url(f"{API_BASE}/idee-recue?per_page=100&page=1")
    total_expected = int(hdrs.get("x-wp-total", "0"))
    total_pages = int(hdrs.get("x-wp-totalpages", "1"))
    posts = json.loads(first_raw)
    for page in range(2, total_pages + 1):
        more_raw, _ = fetch_url(f"{API_BASE}/idee-recue?per_page=100&page={page}")
        posts.extend(json.loads(more_raw))

    print(f"Fetched {len(posts)} posts from WP REST API (expected X-WP-Total={total_expected}).")

    results: list[dict[str, Any]] = []
    saved_faux = False
    saved_biaise = False

    with ThreadPoolExecutor(max_workers=6) as pool:
        futs = {pool.submit(scrape_one, post, cat_map): post["id"] for post in posts}
        for fut in as_completed(futs):
            sheet = fut.result()
            raw_html = sheet.pop("_raw_html")
            if not saved_faux and sheet["verdict"] == "Faux":
                (FIXTURES_DIR / "sample_fact_sheet_faux.html").write_text(raw_html, encoding="utf-8")
                saved_faux = True
            elif not saved_biaise and sheet["verdict"] == "Biaisé":
                (FIXTURES_DIR / "sample_fact_sheet_biaise.html").write_text(raw_html, encoding="utf-8")
                saved_biaise = True
            results.append(sheet)

    results.sort(key=lambda s: s["id"])

    # Validation checks
    verdict_counts: dict[str, int] = {}
    empty_fields = []
    for s in results:
        v = s["verdict"]
        verdict_counts[v] = verdict_counts.get(v, 0) + 1
        for k in ("title", "verdict", "summaryShort", "detailText", "url"):
            if not str(s[k]).strip():
                empty_fields.append((s["id"], k))

    out_path = DATA_DIR / "fact_sheets.json"
    out_path.write_text(json.dumps(results, ensure_ascii=False, indent=2), encoding="utf-8")

    # Split into 5 roughly equal batches (~20-21 per batch)
    n_batches = 5
    chunk_size = (len(results) + n_batches - 1) // n_batches
    for i in range(n_batches):
        batch = results[i * chunk_size : (i + 1) * chunk_size]
        batch_path = BATCHES_DIR / f"batch_{i + 1}.json"
        batch_path.write_text(json.dumps(batch, ensure_ascii=False, indent=2), encoding="utf-8")
        print(f"Wrote {batch_path.name}: {len(batch)} sheets")

    print("Verdict distribution:", verdict_counts)
    print("Empty critical fields:", empty_fields)
    assert len(results) == total_expected, f"Expected {total_expected}, got {len(results)}"
    assert not empty_fields, f"Found empty fields: {empty_fields}"
    assert saved_faux and saved_biaise, "Missing HTML test fixtures"
    print(f"Successfully scraped and validated all {len(results)} fact sheets!")


if __name__ == "__main__":
    main()
