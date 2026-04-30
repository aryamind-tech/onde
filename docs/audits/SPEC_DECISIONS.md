# Spec v2.1 — Decisions Made Under Ambiguity

Generated: 2026-04-30T12:04:46.737398+00:00

This document records decisions made by the autonomous transformer during spec v2.1 generation when prompt instructions encountered ambiguity, missing host capabilities, or anchor-text mismatches with the source docx.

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
