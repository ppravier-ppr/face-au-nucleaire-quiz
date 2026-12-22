#!/usr/bin/env python3
"""Merge, validate, and build quiz_catalog.json + docs/draft_questions_review.md."""

from __future__ import annotations

import argparse
import json
import re
from collections import Counter, defaultdict
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

BASE_DIR = Path("/home/antigravity/face-au-nucleaire-quiz")
FACT_SHEETS_PATH = BASE_DIR / "tools" / "data" / "fact_sheets.json"
QCM_BATCH_DIR = BASE_DIR / "tools" / "data" / "qcm_batches"
CATALOG_OUT_PATH = BASE_DIR / "app" / "src" / "main" / "assets" / "quiz_catalog.json"
WEB_CATALOG_OUT_PATH = BASE_DIR / "web" / "data" / "quiz_catalog.json"
REVIEW_MD_PATH = BASE_DIR / "docs" / "draft_questions_review.md"

HTML_TAG_RE = re.compile(r"<[a-zA-Z/][^>]*>")
HTML_ENTITY_RE = re.compile(r"&(?:#\d+|#x[0-9a-fA-F]+|[a-zA-Z]{2,8});")
META_PHRASES = [
    "selon la fiche",
    "d'après la fiche",
    "d’après la fiche",
    "selon l'article",
    "selon l’article",
    "d'après l'article",
    "d’après l’article",
    "dans la fiche",
    "dans cet article",
]
BAD_OPTION_PHRASES = [
    "toutes les réponses",
    "aucune de ces réponses",
    "aucune des réponses",
    "les deux à la fois",
]


def load_inputs() -> tuple[list[dict[str, Any]], list[dict[str, Any]]]:
    fact_sheets = json.loads(FACT_SHEETS_PATH.read_text(encoding="utf-8"))
    questions: list[dict[str, Any]] = []
    for k in range(1, 6):
        batch_path = QCM_BATCH_DIR / f"qcm_batch_{k}.json"
        if not batch_path.exists():
            raise FileNotFoundError(f"Missing batch file: {batch_path}")
        batch_items = json.loads(batch_path.read_text(encoding="utf-8"))
        questions.extend(batch_items)
    return fact_sheets, questions


def validate_all(
    fact_sheets: list[dict[str, Any]],
    questions: list[dict[str, Any]],
) -> tuple[list[str], list[str], Counter[int]]:
    hard_errors: list[str] = []
    length_flags: list[str] = []
    index_dist: Counter[int] = Counter()

    sheets_by_id = {int(s["id"]): s for s in fact_sheets}
    seen_q_ids: set[str] = set()
    q_per_sheet: Counter[int] = Counter()

    for q in questions:
        qid = str(q.get("id", "")).strip()
        if not qid:
            hard_errors.append(f"Question missing id: {q}")
            continue
        if qid in seen_q_ids:
            hard_errors.append(f"Duplicate question id: {qid}")
        seen_q_ids.add(qid)

        fs_id = q.get("factSheetId")
        if fs_id not in sheets_by_id:
            hard_errors.append(f"{qid}: invalid factSheetId={fs_id}")
        else:
            q_per_sheet[fs_id] += 1

        prompt = str(q.get("question", "")).strip()
        explanation = str(q.get("explanation", "")).strip()
        choices = q.get("choices")
        correct_idx = q.get("correctIndex")

        if not prompt:
            hard_errors.append(f"{qid}: empty question text")
        if not explanation:
            hard_errors.append(f"{qid}: empty explanation")
        if not isinstance(choices, list) or len(choices) != 4:
            hard_errors.append(f"{qid}: choices must have exactly 4 items (got {choices!r})")
            continue
        if not isinstance(correct_idx, int) or correct_idx not in (0, 1, 2, 3):
            hard_errors.append(f"{qid}: invalid correctIndex={correct_idx!r}")
            continue

        index_dist[correct_idx] += 1

        cleaned_choices = [str(c).strip() for c in choices]
        if any(not c for c in cleaned_choices):
            hard_errors.append(f"{qid}: empty choice in {cleaned_choices!r}")
        if len(set(c.lower() for c in cleaned_choices)) != 4:
            hard_errors.append(f"{qid}: duplicate choices in {cleaned_choices!r}")

        all_texts = [prompt, explanation, *cleaned_choices]
        for txt in all_texts:
            if HTML_TAG_RE.search(txt):
                hard_errors.append(f"{qid}: HTML tag detected in {txt[:80]!r}")
            if HTML_ENTITY_RE.search(txt):
                hard_errors.append(f"{qid}: HTML entity detected in {txt[:80]!r}")

        prompt_lower = prompt.lower()
        for phrase in META_PHRASES:
            if phrase in prompt_lower:
                hard_errors.append(f"{qid}: forbidden meta phrase '{phrase}' in prompt: {prompt!r}")

        for c in cleaned_choices:
            cl = c.lower()
            for bp in BAD_OPTION_PHRASES:
                if bp in cl:
                    hard_errors.append(f"{qid}: forbidden meta option '{bp}' in choice {c!r}")

        correct_len = len(cleaned_choices[correct_idx])
        distractor_lens = [len(cleaned_choices[i]) for i in range(4) if i != correct_idx]
        avg_dist = sum(distractor_lens) / 3.0 if distractor_lens else 1.0
        if avg_dist > 0:
            ratio = correct_len / avg_dist
            if ratio > 1.8 or ratio < 0.45:
                length_flags.append(
                    f"{qid} (fs={fs_id}, ratio={ratio:.2f}, correct_len={correct_len}, avg_dist={avg_dist:.1f}): "
                    f"correct='{cleaned_choices[correct_idx]}' | distractors={ [cleaned_choices[i] for i in range(4) if i != correct_idx] }"
                )

    for fs_id in sheets_by_id:
        cnt = q_per_sheet[fs_id]
        if cnt != 2:
            hard_errors.append(f"FactSheet {fs_id}: expected 2 questions, found {cnt}")

    if len(questions) != 2 * len(fact_sheets):
        hard_errors.append(
            f"Total questions {len(questions)} != 2 * factSheets ({2 * len(fact_sheets)})"
        )

    return hard_errors, length_flags, index_dist


def build_review_markdown(
    fact_sheets: list[dict[str, Any]],
    questions: list[dict[str, Any]],
) -> str:
    q_by_sheet: dict[int, list[dict[str, Any]]] = defaultdict(list)
    for q in questions:
        q_by_sheet[int(q["factSheetId"])].append(q)

    by_category: dict[str, list[dict[str, Any]]] = defaultdict(list)
    for sheet in fact_sheets:
        cats = sheet.get("categories") or ["Sans catégorie"]
        primary_cat = cats[0]
        by_category[primary_cat].append(sheet)

    lines: list[str] = [
        "# Brouillon de la banque de questions QCM — Quiz Face au Nucléaire",
        "",
        "> **Association Les Voix du Nucléaire** — Document généré par IA (mode raisonnement élevé) à partir des fiches publiques de [faceaunucleaire.fr](https://faceaunucleaire.fr/) pour relecture scientifique et validation par les bénévoles.",
        "",
        f"- **Nombre total de fiches couvertes :** {len(fact_sheets)}",
        f"- **Nombre total de questions QCM :** {len(questions)} (2 questions par fiche)",
        "- **Statut de relecture :** `draft_ai`",
        "",
        "---",
        "",
    ]

    for category in sorted(by_category.keys()):
        sheets = sorted(by_category[category], key=lambda s: int(s["id"]))
        lines.append(f"## Catégorie : {category} ({len(sheets)} fiches)")
        lines.append("")
        for sheet in sheets:
            sid = int(sheet["id"])
            lines.append(f"### [{sheet['title']}]({sheet['url']})")
            lines.append(f"- **ID Fiche :** `{sid}` | **Verdict :** `{sheet['verdict']}`")
            lines.append(f"- **En bref :** {sheet['summaryShort']}")
            lines.append("")
            for idx, q in enumerate(sorted(q_by_sheet[sid], key=lambda x: x["id"]), start=1):
                lines.append(f"#### Question {idx} (`{q['id']}`)")
                lines.append(f"**{q['question']}**")
                lines.append("")
                for c_idx, choice in enumerate(q["choices"]):
                    marker = "✅" if c_idx == q["correctIndex"] else "❌"
                    letter = ["A", "B", "C", "D"][c_idx]
                    lines.append(f"- {marker} **{letter}.** {choice}")
                lines.append("")
                lines.append(f"*Explication :* {q['explanation']}")
                lines.append("")
            lines.append("---")
            lines.append("")

    return "\n".join(lines)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--validate", action="store_true", help="Fail if any hard errors or length bias flags remain.")
    args = parser.parse_args()

    fact_sheets, questions = load_inputs()
    fact_sheets_sorted = sorted(fact_sheets, key=lambda s: int(s["id"]))
    questions_sorted = sorted(questions, key=lambda q: (int(q["factSheetId"]), str(q["id"])))

    hard_errors, length_flags, index_dist = validate_all(fact_sheets_sorted, questions_sorted)

    print(f"Fact sheets: {len(fact_sheets_sorted)}")
    print(f"Questions:   {len(questions_sorted)}")
    print(f"correctIndex distribution: {dict(sorted(index_dist.items()))}")
    print(f"Hard validation errors: {len(hard_errors)}")
    for err in hard_errors:
        print("  [ERROR]", err)
    print(f"Length-bias flags (>1.8x or <0.45x): {len(length_flags)}")
    for flag in length_flags:
        print("  [LENGTH_FLAG]", flag)

    if hard_errors:
        raise SystemExit(1)
    if args.validate and length_flags:
        raise SystemExit(2)

    catalog = {
        "schemaVersion": 1,
        "catalogVersion": "2026-12-12-draft-v1",
        "generatedAt": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "sourceSite": "https://faceaunucleaire.fr/",
        "factSheets": fact_sheets_sorted,
        "questions": questions_sorted,
    }

    catalog_text = json.dumps(catalog, ensure_ascii=False, indent=2)

    CATALOG_OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    CATALOG_OUT_PATH.write_text(catalog_text, encoding="utf-8")

    WEB_CATALOG_OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    WEB_CATALOG_OUT_PATH.write_text(catalog_text, encoding="utf-8")

    REVIEW_MD_PATH.parent.mkdir(parents=True, exist_ok=True)
    REVIEW_MD_PATH.write_text(
        build_review_markdown(fact_sheets_sorted, questions_sorted),
        encoding="utf-8",
    )

    print(f"Wrote {CATALOG_OUT_PATH} ({CATALOG_OUT_PATH.stat().st_size} bytes)")
    print(f"Wrote {WEB_CATALOG_OUT_PATH} ({WEB_CATALOG_OUT_PATH.stat().st_size} bytes)")
    print(f"Wrote {REVIEW_MD_PATH} ({REVIEW_MD_PATH.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
