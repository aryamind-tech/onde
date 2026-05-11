# Onde demo video — script and storyboard

*2&ndash;3 minute screencast. Recording is deferred to operator;
this document is the script + storyboard the recording will follow.*

---

## Purpose

Embedded on the home page from Phase 1 onward, and on the Witness and
Store pages once they're added in Phase 2. The video has one job:
make the cryptographic verification primitive feel real to a buyer
who has read the homepage and is deciding whether to read further or
schedule a call.

It is not a product walkthrough. It is a demonstration of the
verification flow on a real proof file, followed by a tampered file
that fails with attribution, followed by a 30-second architecture
explanation, ending with the pilot CTA.

## Length

Total: **2 minutes 30 seconds &plusmn; 15 seconds.**
Hard cap at 3:00. Drop the architecture slides before sacrificing the
verification demo.

## Visual discipline

Match the rest of the site:

- Serif type (Georgia or Times New Roman) on any text overlays.
- Conservative palette &mdash; black on white, link colour `#1a73e8`
  for any callout if needed, verdict colours `#1e7c34` (verified) and
  `#c5221f` (failed) reserved for the actual verifier output.
- No animated transitions, no music with vocals, no stock footage.
  Cuts are hard cuts. If background audio is present, instrumental
  only, low.
- The browser chrome is Firefox or Chromium (not Safari, not Edge,
  to keep the visual generic).
- Cursor is visible and moves deliberately &mdash; no hidden cursor
  jumps.

## Recording environment

- Resolution: 1920&times;1080 source; encoded for 1080p delivery.
- Browser zoom: 125% so the verifier UI is readable on embed.
- OS top bar / dock: hidden.
- Browser tabs: only the verifier tab visible.
- Network panel: open in dev tools at the moment the video shows
  "no upload, no tracking".

## The script

### Beat 1 &mdash; the question (0:00&ndash;0:15)

**Visual:** Black screen, white serif text fades in (no animation
&mdash; cut from black to text, hold).

**Text on screen:**
> When something goes wrong, can you prove your records were never
> altered?

**Voiceover (15 seconds):**
> When something goes wrong &mdash; a disputed transaction, a
> regulator request, a litigation hold &mdash; can you prove your
> records were never altered? That's the question Onde answers.

**Cut at 0:15.**

### Beat 2 &mdash; verifier loads (0:15&ndash;0:25)

**Visual:** Cut to the browser at `verify.aryamind.ma`. The page is
already loaded. The drop zone is visible. The dev-tools network panel
is open and empty.

**Voiceover (10 seconds):**
> This is the open verification layer of Onde, running entirely in
> your browser. Drop a proof file onto the page; verification runs
> client-side. Nothing is uploaded.

**On-screen pointer briefly highlights the empty network panel.**

**Cut at 0:25.**

### Beat 3 &mdash; valid file passes (0:25&ndash;0:55)

**Visual:** Drag `sample-payments.owp` from the file manager onto the
drop zone. The verification flow runs &mdash; spinner, then the
evidence summary panel renders with a green VERIFIED verdict.

**Voiceover (30 seconds):**
> Here's a sample proof file containing a few hundred payment events
> signed by a producer key. Drop it. The verifier walks the
> cryptographic chain, validates every signature, recomputes the
> Merkle root, and verifies the external time anchor against the
> Time Stamping Authority's certificate chain. The verdict is
> VERIFIED. The chain of custody, the producer key fingerprint, and
> the time anchor are all visible on the evidence summary.

**On-screen pointer briefly highlights:**
- The verdict badge (green VERIFIED).
- The producer key fingerprint row.
- The time-anchor row.

**Cut at 0:55.**

### Beat 4 &mdash; tampered file fails (0:55&ndash;1:25)

**Visual:** Reset (refresh the page so the drop zone is empty again).
Drag `sample-payments-tampered.owp` onto the drop zone. The
verification flow runs &mdash; spinner, then the evidence summary
renders with a red FAILED verdict and an attribution line pointing
at the first failure.

**Voiceover (30 seconds):**
> Same file with one byte changed. Drop it. The verifier reports
> FAILED, with first-failure attribution: the chain breaks at this
> specific event, signature mismatch detected here. The verdict is
> not "looks suspicious" &mdash; it is a cryptographic statement
> that this file is not what was originally signed.

**On-screen pointer briefly highlights:**
- The verdict badge (red FAILED).
- The attribution line.

**Cut at 1:25.**

### Beat 5 &mdash; architecture (1:25&ndash;2:05)

**Visual:** Cut to a single full-screen slide. White background, serif
type, simple block diagram (no colour beyond the link/verdict
palette).

**Slide content (one slide, static, no animation):**

```
                    [ Your application(s) ]
                              |
                              v
                    [ Your Kafka / event bus ]
                              |
                              v
                  [ Onde Witness or Onde Store ]
                              |
                              v
                  [ .owp proof files ]
                              |
                              v
        [ Open verifiers — Java / Python / WebAssembly ]
                              |
                              v
                  [ Auditor / regulator / counterparty
                          verifies independently ]
```

**Voiceover (40 seconds):**
> Onde produces these proof files in two ways. Onde Witness sits
> next to your existing Kafka cluster and produces verifiable proof
> of every event without changing application code. Onde Store is
> the event store for greenfield builds where causal ordering and
> lineage matter from day one. Both produce the same OWP proof
> format, verifiable by the same open verifier &mdash; the one you
> just saw. Auditors and regulators do not need a license to verify.
> The trust root is open source.

**Cut at 2:05.**

### Beat 6 &mdash; CTA (2:05&ndash;2:30)

**Visual:** Cut to a single slide. White background, serif type. Three
lines stacked centre.

**Slide content:**

```
        Onde — Cryptographic Evidence Infrastructure

        Pilot inquiries: pilots@onde.io
        Schedule a call: onde.io/contact

        verify.aryamind.ma — try it now
```

**Voiceover (25 seconds):**
> If your situation needs cryptographic evidence of event history,
> the fastest path to a conversation is the pilot inquiry form at
> onde dot io slash contact. Witness pilots are a week and start at
> fifteen thousand euros. Store deployments are scoped through a
> longer discovery call. Or try the verifier yourself, right now,
> at verify dot aryamind dot ma. Thank you for watching.

**Hold the slide on screen for 3 seconds after voiceover ends, then
fade to black.**

**End at 2:30.**

## Storyboard summary table

| Beat | Time | Visual | Audio |
| --- | --- | --- | --- |
| 1 | 0:00&ndash;0:15 | Black, then anchor question text | VO: anchor question |
| 2 | 0:15&ndash;0:25 | Verifier page, empty, network panel | VO: "open verification layer" |
| 3 | 0:25&ndash;0:55 | Drop valid `.owp`, VERIFIED verdict | VO: chain, signatures, anchor |
| 4 | 0:55&ndash;1:25 | Drop tampered `.owp`, FAILED verdict | VO: cryptographic statement |
| 5 | 1:25&ndash;2:05 | Architecture slide | VO: Witness vs Store, open verifier |
| 6 | 2:05&ndash;2:30 | CTA slide | VO: pilot inquiry, contact, verifier URL |

## Recording checklist (operator)

- [ ] `sample-payments.owp` and `sample-payments-tampered.owp` are
      bundled at `verify.aryamind.ma` (verified during 07.03 / 09.17).
- [ ] Recording at 1920&times;1080, 60fps source, encoded to 1080p
      H.264 for the embed.
- [ ] Voiceover recorded against this script verbatim. If you
      change wording, keep the meaning and the timing.
- [ ] No music with vocals. Optional instrumental bed at &minus;24 dB
      under voice.
- [ ] Captions burned in or shipped as a separate `.vtt` track for
      accessibility. The captions follow the voiceover verbatim.
- [ ] Final encode is &le; 30 MB so the home-page embed loads quickly
      on mobile bandwidth.
- [ ] Hosted at `assets/onde-demo.mp4` (or via a privacy-respecting
      embed &mdash; not YouTube; YouTube tracks viewers and the site
      explicitly does not).
- [ ] Hash the final encode and include the SHA-256 in the home-page
      embed caption (so a viewer can confirm the file they watched
      matches the file we published).

## Why we are not recording on a stage with a designer

Two reasons. First, the buyer for this product is a compliance lead
or a data platform architect who would correctly read a glossy
production as marketing fluff and discount the underlying claim.
Second, the visual discipline of the rest of the surface (the spec,
the verifier UI, the marketing site) is conservative on purpose; a
glossy demo video would jar against everything else and leak
"different team made this" energy. The recording should look like
the same hand made it as everything else.

A laptop, a lavalier mic, a quiet room, a single monitor recording
&mdash; that is the production budget.
