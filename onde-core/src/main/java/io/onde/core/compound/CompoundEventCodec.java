/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.core.compound;

import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import io.onde.core.compound.proto.CompoundPayload;
import io.onde.core.compound.proto.SubEvent;
import io.onde.core.event.EventHash;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Encode/decode the {@link CompoundPayload} bytes carried inside an OndeEvent's payload field (T22,
 * prompt 03.05). Owns the magic-prefix detection that lets a consumer recognise a compound without
 * parsing protobuf, and the merkle-root computation that integrity-protects the sub-events.
 *
 * <h2>Wire layout of the payload bytes</h2>
 *
 * <pre>
 *   offset 0..3 : MAGIC ("OCP1") — distinguishes a compound payload from regular event payload
 *                                  bytes. Without this guard, proto3 parsers happily parse
 *                                  arbitrary bytes as CompoundPayload (unknown fields are kept
 *                                  silently), so we'd false-positive every regular event.
 *   offset 4..N : protobuf-serialised CompoundPayload (merkle_root + sub_events list)
 * </pre>
 *
 * <h2>Sub-event identity</h2>
 *
 * <p>Each sub-event's {@code sub_hash} is {@code SHA-256(event_type_utf8 || 0x00 || payload)}. The
 * 0x00 separator prevents a length-extension trick where a different (type, payload) split could
 * collide on the same sub_hash. Tree leaves are the sub_hash values; internal nodes are {@code
 * SHA-256(left || right)}; an odd-count level promotes the unpaired right-most node unchanged.
 * {@code merkle_root} is the root of that tree, or 32 zero bytes for an empty compound.
 */
public final class CompoundEventCodec {

    /** Magic prefix that marks a compound payload. UTF-8 of {@code "OCP1"}. 4 bytes. */
    public static final byte[] MAGIC = {0x4F, 0x43, 0x50, 0x31};

    /** Length of the magic prefix. */
    public static final int MAGIC_LENGTH = MAGIC.length;

    /** Domain separator inside the sub-event hash preimage. */
    private static final byte[] SUB_HASH_SEPARATOR = {0x00};

    private CompoundEventCodec() {
        // utility class — not instantiable
    }

    /**
     * Encode a list of (eventType, payload) pairs into compound payload bytes — magic + proto.
     * Computes each sub-event's {@code sub_hash} and the overall merkle root deterministically.
     *
     * @param subEvents ordered list of sub-events; iteration order is preserved end-to-end
     */
    public static byte[] encode(List<SubEventInput> subEvents) {
        Objects.requireNonNull(subEvents, "subEvents");
        if (subEvents.isEmpty()) {
            throw new IllegalArgumentException(
                    "compound must contain at least one sub-event — empty compounds break the"
                            + " atomicity contract by representing nothing");
        }

        List<SubEvent> protoSubs = new ArrayList<>(subEvents.size());
        List<byte[]> subHashes = new ArrayList<>(subEvents.size());
        for (SubEventInput in : subEvents) {
            byte[] subHash = subHash(in.eventType(), in.payload());
            subHashes.add(subHash);
            protoSubs.add(
                    SubEvent.newBuilder()
                            .setEventType(in.eventType())
                            .setPayload(ByteString.copyFrom(in.payload()))
                            .setSubHash(ByteString.copyFrom(subHash))
                            .build());
        }
        byte[] merkleRoot = merkleRoot(subHashes);

        CompoundPayload payload =
                CompoundPayload.newBuilder()
                        .setMerkleRoot(ByteString.copyFrom(merkleRoot))
                        .addAllSubEvents(protoSubs)
                        .build();

        byte[] proto = payload.toByteArray();
        byte[] out = new byte[MAGIC_LENGTH + proto.length];
        System.arraycopy(MAGIC, 0, out, 0, MAGIC_LENGTH);
        System.arraycopy(proto, 0, out, MAGIC_LENGTH, proto.length);
        return out;
    }

    /** True iff {@code payload} starts with the compound magic prefix. */
    public static boolean isCompoundPayload(byte[] payload) {
        if (payload == null || payload.length < MAGIC_LENGTH) {
            return false;
        }
        for (int i = 0; i < MAGIC_LENGTH; i++) {
            if (payload[i] != MAGIC[i]) {
                return false;
            }
        }
        return true;
    }

    /**
     * Decode compound payload bytes back into the {@link CompoundPayload} protobuf, or empty if
     * {@code payload} doesn't carry the magic prefix or fails to parse cleanly. Lenient on extra
     * bytes after the proto (proto3 parser handles those).
     */
    public static Optional<CompoundPayload> tryDecode(byte[] payload) {
        if (!isCompoundPayload(payload)) {
            return Optional.empty();
        }
        try {
            CompoundPayload parsed =
                    CompoundPayload.parseFrom(
                            Arrays.copyOfRange(payload, MAGIC_LENGTH, payload.length));
            return Optional.of(parsed);
        } catch (InvalidProtocolBufferException e) {
            return Optional.empty();
        }
    }

    /**
     * Recompute the merkle root from a {@link CompoundPayload}'s sub-events and verify that it
     * matches the stored {@code merkle_root} field. Used by integrity tests; ChainVerifier itself
     * does not need to call this because tampering with any sub-event also tampers with the
     * compound's payload bytes, which the chain hash already protects.
     */
    public static boolean merkleRootMatches(CompoundPayload payload) {
        Objects.requireNonNull(payload, "payload");
        List<byte[]> hashes = new ArrayList<>(payload.getSubEventsCount());
        for (SubEvent sub : payload.getSubEventsList()) {
            hashes.add(sub.getSubHash().toByteArray());
        }
        byte[] expected = merkleRoot(hashes);
        return Arrays.equals(expected, payload.getMerkleRoot().toByteArray());
    }

    // -------------------------------------------------------------------------
    // Hashing primitives
    // -------------------------------------------------------------------------

    /** Domain-separated sub-event hash: {@code SHA-256(event_type_utf8 || 0x00 || payload)}. */
    public static byte[] subHash(String eventType, byte[] payload) {
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(payload, "payload");
        MessageDigest md = sha256();
        md.update(eventType.getBytes(StandardCharsets.UTF_8));
        md.update(SUB_HASH_SEPARATOR);
        md.update(payload);
        return md.digest();
    }

    /**
     * Build a binary merkle tree over {@code leafHashes} and return the root. Empty input yields 32
     * zero bytes (the GENESIS hash), so the merkle_root field is always exactly 32 bytes regardless
     * of sub-event count.
     */
    public static byte[] merkleRoot(List<byte[]> leafHashes) {
        Objects.requireNonNull(leafHashes, "leafHashes");
        if (leafHashes.isEmpty()) {
            return new byte[EventHash.LENGTH];
        }
        List<byte[]> level = new ArrayList<>(leafHashes);
        while (level.size() > 1) {
            List<byte[]> next = new ArrayList<>((level.size() + 1) / 2);
            for (int i = 0; i < level.size(); i += 2) {
                if (i + 1 < level.size()) {
                    MessageDigest md = sha256();
                    md.update(level.get(i));
                    md.update(level.get(i + 1));
                    next.add(md.digest());
                } else {
                    // Odd-count level: the lone right-most node promotes unchanged. RFC 6962
                    // takes the same approach — duplicating the node would produce a different
                    // root than promoting it, but neither is wrong; we pick promotion for
                    // determinism with the smallest constant.
                    next.add(level.get(i));
                }
            }
            level = next;
        }
        return level.get(0);
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /**
     * Input pair for {@link #encode(List)} — type tag plus opaque payload bytes. Defensive copy of
     * {@code payload} on construction so the caller cannot mutate the encoded compound.
     */
    public record SubEventInput(String eventType, byte[] payload) {
        public SubEventInput {
            Objects.requireNonNull(eventType, "eventType");
            if (eventType.isEmpty()) {
                throw new IllegalArgumentException("eventType must not be empty");
            }
            Objects.requireNonNull(payload, "payload");
            payload = payload.clone();
        }

        @Override
        public byte[] payload() {
            return payload.clone();
        }
    }
}
