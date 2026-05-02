# Spec — Decisions Made Under Ambiguity

This document records decisions made by the autonomous transformer
during spec generation when prompt instructions encountered ambiguity,
missing host capabilities, or anchor-text mismatches with the source
docx. Decisions are appended in chronological order.

## Spec v2.3 — Modular Architecture (Onde Verify / Onde Witness separated)

Generated: 2026-05-02

### Source-of-truth redirection

The originating prompt was titled "Spec v2.2 — Modular Architecture
with Onde Verify and Onde Witness Separated" and named
`onde_technical_spec_v2.1.docx` as the source and
`onde_technical_spec_v2.2.docx` as the output. The user redirected
mid-execution: build from the existing v2.2 (which already carries the
week-3 Merkle work — T18.5, T22.5, Appendix M additions, Appendix C
row) and emit a new v2.3 so both the Merkle work and the modular-
architecture work ship together. The rest of the prompt — section
content, annotations, deployment models — was applied verbatim with
v2.2/v2.3 labels reconciled.

- Source: `onde_technical_spec_v2.2.docx` (untouched)
- Output: `onde_technical_spec_v2.3.docx`
- Changelog: `docs/audits/spec-v2.3-changelog.md`

### Appendix placement

The prompt instructed: "Insert a new appendix at the END of the spec
(not the beginning), titled 'Onde Modular Architecture.'" The end-of-
body in the v2.2 source contains a `<w:sectPr>` mid-document followed
by Appendix M and Appendix C (an artifact of the v2.1 transformer's
insertion sequence, not a real section break). The transformer
therefore anchors on `</w:body>` rather than `<w:sectPr>` to ensure
the Modular Architecture appendix lands AFTER Appendix M and Appendix
C, matching reader expectation that "end" means visually last.

### v2.2 ↔ v2.3 label reconciliation

Body text snippets in the prompt that read "(new in v2.2)" were
rewritten as "(new in v2.3)" so the document is self-consistent with
its own version label. The two new T5 / T30 subsections are titled
`Write Targets (v2.3)` and `Public Protocol Framing (v2.3)` so future
readers can grep for the v2.3 delta — same convention as the v2.2
`Cross-reference (v2.2):` markers and the v2.1 / week-2 anchors that
existed before.

### Tooling

Same as v2.1 and v2.2 — neither `python-docx` nor `npm` is installed
on this host, and the system Python has no `pip`. The transformer at
`/tmp/spec-v2.3-build.py` manipulates `word/document.xml` directly via
byte-anchored splicing and emits OOXML paragraphs using styles
(`Heading1`, `Heading2`, `Heading3`) already declared in
`word/styles.xml`. No styling additions to `styles.xml` were required.

### Onde Verify / Onde Witness — distinguished, not conflated

The prompt's success criterion: "Onde Verify and Onde Witness are
consistently separated (both names appear in the spec, never
conflated)." Verified: 8 occurrences of "Onde Verify" and 41 of "Onde
Witness" across v2.3. The only paragraph that names both is the .owp
framing paragraph in T30, which deliberately contrasts them
("Verification of .owp files MUST NOT require Onde Store, Onde
Witness, or any running infrastructure — it requires only the Onde
Verify library"). This is contrast, not conflation.

---

## Spec v2.1 — original decisions

Generated: 2026-04-30T12:04:46.737398+00:00

## Output path

The prompt requested output at `/mnt/user-data/outputs/onde_technical_spec_v2.1.docx`. That directory does not exist on this host and cannot be created without elevated permissions. Output was redirected to `/home/othman/projects/onde/docs/onde_technical_spec_v2.1.docx`, which is writable and lives alongside the source spec.

## Tooling

Neither `python-docx` nor a JavaScript generator script (`/home/othman/projects/onde/spec/generate_technical_spec.js`) was available. Pip is not installed and `apt install python3-docx` requires sudo. The transformer therefore manipulates `word/document.xml` directly: regex-driven textual replacement for in-paragraph edits, and emission of minimal OOXML `<w:p>` paragraphs for new sections, using styles (Heading1, Heading2, Heading3, ListParagraph) that already exist in the docx's `word/styles.xml`. This is robust for Word/LibreOffice rendering but does not preserve every micro-style of the original document.

## Anchor-text deviations

- Phase 1 (T6 §10.2): inserted a new sub-section '10.2a Generation-CAS Fencing' before the existing '10.2 Fencing Token — Primary Self-Check' table rather than overwriting the table cells. The table preserves design history; the new section makes generation-CAS canonical. The earlier 'etcd lease' table cell becomes a historical alternative.
- Phase 3 (T34 §30.1): exact 'Backup nodes: 1 per primary' anchor not found; inserted a freestanding clarification paragraph after the T34 heading instead.

## Verification

- `unzip -l <output>.docx` confirms the produced archive carries all original parts plus the modified `word/document.xml`.
- LibreOffice/Word can be used to render and proofread the new sections.
