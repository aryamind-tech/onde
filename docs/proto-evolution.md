# Onde — Protocol Buffers Evolution Rules

How to evolve the `.proto` schemas in this repo without breaking live clusters,
archived data, or the week-5 `.owp` witness format. Read this before opening any
PR that touches a file under `onde-core/src/main/proto/` or
`onde-server/src/main/proto/`.

The rules are deliberately conservative. Onde stores cryptographically-anchored
chains: a single accidental field-number reuse silently changes the meaning of
every previously-written segment record, etcd payload, or archived `.owp` file
that contains that field. Recovery requires re-deriving every affected hash,
which is not possible after the producer's signing key has rotated.

---

## 1. Universal rules — apply to every `.proto` in this repo

These rules cover any change to any message in any `.proto` file.

1. **Field numbers are append-only.** Never renumber an existing field. Never
   reuse a field number that was previously occupied by a removed field. The
   field number is part of the wire format; protobuf identifies fields by
   number, not by name.

2. **Field types are frozen.** Changing `int32` to `int64`, `string` to `bytes`,
   `bool` to `enum`, or any non-trivial type substitution breaks wire
   compatibility even when the new type is "wider". Apparent exceptions
   ([scalar value type changes that are wire-compatible][protobuf-scalar])
   exist but are easier to get wrong than to use safely — treat all type
   changes as breaking and add a new field instead.

3. **Removing a field is allowed; deleting is not.** When a field becomes
   obsolete:
   - Mark it `[deprecated = true]` in the same release the deprecation lands.
   - Stop writing the field; new code reads it only for backward-compat.
   - In a *separate* later release, remove the field declaration **and**
     immediately add its number to a `reserved` clause on the message:
     ```protobuf
     message Foo {
       reserved 4;
       reserved "old_field_name";
       // ... remaining fields ...
     }
     ```
     The name reservation prevents accidental reuse of the identifier; the
     number reservation prevents accidental reuse of the wire slot.

4. **Enum values are append-only.** Never renumber an enum value. Never delete
   an enum value (mark it deprecated and `reserved` instead, same as fields).
   Always include a zero-valued sentinel (typically `<ENUM>_UNSPECIFIED = 0`)
   so unset proto3 fields have a defined meaning.

5. **New fields must be backward-compatible.** Adding an optional field
   (everything in proto3 is implicitly optional) is safe — old readers ignore
   unknown fields. Adding a `repeated` field is safe. Changing the meaning of
   an *existing* field number is never safe; ship a new field instead and
   migrate.

6. **Service RPCs follow the same rules.** Don't rename, don't change the
   request/response message, don't change semantics under a stable name. Add a
   new RPC if the contract needs to evolve.

[protobuf-scalar]: https://protobuf.dev/programming-guides/proto3/#updating

---

## 2. Strict rules — `.owp`-persisted messages

The week-5 `.owp` witness format archives a small set of messages on disk so a
verifier can reconstruct durability provenance without touching the live
cluster. **Any change to these messages affects every archived `.owp` file
ever produced.** Treat schema changes here as a major version bump and require
a paired migration plan.

The four `.owp`-persisted messages are:

| Message              | Defined in                                         | Used in `.owp` for                                  |
| -------------------- | -------------------------------------------------- | --------------------------------------------------- |
| `OndeEventProto`     | `onde-server/src/main/proto/onde_node.proto`       | The canonical event payload (one per chain entry)   |
| `SegmentMetadata`    | `onde-core/src/main/proto/segment_metadata.proto`  | Per-segment Merkle root + lifecycle timestamps      |
| `ActiveSetMetadata`  | `onde-core/src/main/proto/active_set_metadata.proto` | Per-event provenance (invariant I-AS-4)           |
| `DegradationMetadata`| `onde-core/src/main/proto/degradation_metadata.proto` | Per-event degradation-window record (T5 §10.3)   |

Each of these messages carries a `reserved 100 to 127;` clause and a comment
header marking it as `.owp` persisted. The reservation has two purposes:

- **Numbers ≥ 16** use a 2-byte varint tag, so the 100–127 range is the
  "expensive but safe" reservation — large enough that even a heavily-evolved
  schema can pull from it for years without colliding with anything.
- **Numbers 9–99** stay available for cheap (1-byte tag) near-term additions.
  When you add a new field to a `.owp`-persisted message, take the next
  unallocated number ≤ 99; only fall through to 100+ if the cheap range is
  exhausted.

### Per-change checklist for `.owp`-persisted messages

- [ ] Field number is strictly larger than all currently-allocated numbers and
      not inside the `reserved 100 to 127` range.
- [ ] Field is optional / repeated (proto3 default) — old verifiers must read
      the file with the new field absent and produce a meaningful answer.
- [ ] If the change semantically alters a field-by-field equality test that the
      verifier performs, document the migration in the same PR.
- [ ] PR description explicitly calls out that this is a `.owp`-persisted
      message change. Reviewers must approve the migration plan, not just the
      diff.

### What counts as breaking a `.owp` file

- Renumbering or repurposing any existing field number in the four messages
  above.
- Changing a field's type (even to a wire-compatible scalar — `.owp` files
  are persisted, not just transmitted, so the producer's interpretation is
  recorded too).
- Removing a field that older `.owp` files reference, *without* a paired
  reserved clause and a verifier-side compatibility shim.

---

## 3. Future versioning strategy

This repo currently has no top-level schema version. That works while the
schemas evolve only by addition. When the `.owp` format itself needs an
incompatible change (e.g., the on-disk Merkle layout switches from binary to
RFC-6962, or the chunking strategy changes), the witness file needs a
self-describing version header.

Plan for the week-5 `.owp` writer:

1. Add a top-level wrapper message `OwpFile` with `uint32 owp_format_version =
   1;` as field 1, where the version is the major number that the writer was
   built against.
2. The verifier reads `owp_format_version` first and routes to a per-version
   parser. Older verifiers must refuse files with a higher version rather than
   silently misinterpret them; comment this requirement on the field.
3. Bump `owp_format_version` only on schema-incompatible changes (renumberings,
   removals, type changes). Field additions on `.owp`-persisted messages do
   not bump the version — they ride proto3's natural backward-compat.

Until this lands in week 5, the four `.owp`-persisted messages are the
schema's stability surface. Treat them accordingly.

---

## 4. Tooling — recommended (not yet wired)

Two tools detect breaking changes at PR time. Either is sufficient; neither is
currently in CI:

- **[buf breaking](https://buf.build/docs/breaking/overview)** — runs against
  every PR, fails on any wire-compat-breaking change. Configured via
  `buf.yaml` at the repo root.
- **[protolock](https://github.com/nilslice/protolock)** — Git-friendly,
  produces a `proto.lock` file committed to the repo; CI fails on any
  unauthorised lock change.

When CI is wired, set the rule set to `WIRE` (the strictest level: catches
field-number reuse, type changes, enum renumbering). For `.owp`-persisted
messages, also enforce `WIRE_JSON` (catches JSON-name changes, since the
verifier may also need to read JSON-encoded `.owp` snapshots in the future).

---

## 5. When in doubt

Add a new field. Don't touch existing ones. The schema can absorb decades of
additive evolution without breaking anything; reuse breaks irreversibly.
