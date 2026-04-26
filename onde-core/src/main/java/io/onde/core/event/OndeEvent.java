/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.core.event;

import io.onde.core.chain.HashComputer;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Immutable event record. Every Onde event carries its own SHA-256 hash, the hash of its
 * predecessor on the same shard, an HLC timestamp, the schema identifier of its payload, the
 * 32-byte SHA-256 fingerprint of the producer's public key, the payload bytes, the producer's ECDSA
 * signature, and an optional list of causal references ({@code intended_after} — see L2 in T2.5.3
 * Consistency Hierarchy).
 *
 * <p>This class enforces invariants I2 (no chain break after ack) and I5 (no undetected tampering)
 * by construction: {@link #parentHash()} links events into a chain, and {@link #hash()} is the
 * SHA-256 of the canonical preimage over all other fields including {@link
 * #producerKeyFingerprint()}. Verification lives in {@code io.onde.core.chain.ChainVerifier}.
 *
 * <p>Implemented as a Java {@code record} with a compact constructor that defensively copies all
 * mutable fields and an explicit {@link #equals(Object)} / {@link #hashCode()} that compares byte
 * content (not array identity).
 *
 * @param hash this event's SHA-256 hash
 * @param parentHash hash of the predecessor on this shard, or {@link EventHash#GENESIS} for the
 *     first event
 * @param hlc hybrid logical clock timestamp (see prompt 01.04)
 * @param schemaHash 32-byte SHA-256 of the schema descriptor
 * @param producerKeyFingerprint 32-byte SHA-256 of the producer's DER {@code SubjectPublicKeyInfo}
 *     (see {@link io.onde.core.crypto.KeyFingerprint#fingerprint}) — binds the event's identity to
 *     the producer that emitted it
 * @param payload event body bytes
 * @param producerSignature ECDSA signature over the canonical preimage (see prompt 01.05)
 * @param intendedAfter causal references — empty until prompt 03.x wires causal context propagation
 */
public record OndeEvent(
        EventHash hash,
        EventHash parentHash,
        long hlc,
        byte[] schemaHash,
        byte[] producerKeyFingerprint,
        byte[] payload,
        byte[] producerSignature,
        List<EventHash> intendedAfter) {

    public OndeEvent {
        Objects.requireNonNull(hash, "hash");
        Objects.requireNonNull(parentHash, "parentHash");
        Objects.requireNonNull(schemaHash, "schemaHash");
        Objects.requireNonNull(producerKeyFingerprint, "producerKeyFingerprint");
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(producerSignature, "producerSignature");
        Objects.requireNonNull(intendedAfter, "intendedAfter");
        if (schemaHash.length != EventHash.LENGTH) {
            throw new IllegalArgumentException(
                    "schemaHash must be " + EventHash.LENGTH + " bytes, got " + schemaHash.length);
        }
        if (producerKeyFingerprint.length != HashComputer.PRODUCER_KEY_FINGERPRINT_LENGTH) {
            throw new IllegalArgumentException(
                    "producerKeyFingerprint must be "
                            + HashComputer.PRODUCER_KEY_FINGERPRINT_LENGTH
                            + " bytes, got "
                            + producerKeyFingerprint.length);
        }
        // Defensive copies so the record is structurally immutable.
        schemaHash = schemaHash.clone();
        producerKeyFingerprint = producerKeyFingerprint.clone();
        payload = payload.clone();
        producerSignature = producerSignature.clone();
        intendedAfter = List.copyOf(intendedAfter);
    }

    /** Defensive copy — the returned array is owned by the caller. */
    @Override
    public byte[] schemaHash() {
        return schemaHash.clone();
    }

    /** Defensive copy — the returned array is owned by the caller. */
    @Override
    public byte[] producerKeyFingerprint() {
        return producerKeyFingerprint.clone();
    }

    /** Defensive copy — the returned array is owned by the caller. */
    @Override
    public byte[] payload() {
        return payload.clone();
    }

    /** Defensive copy — the returned array is owned by the caller. */
    @Override
    public byte[] producerSignature() {
        return producerSignature.clone();
    }

    /**
     * Override the record-generated {@code equals} so byte-array fields are compared by content
     * rather than by reference identity.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OndeEvent other)) {
            return false;
        }
        return hlc == other.hlc
                && hash.equals(other.hash)
                && parentHash.equals(other.parentHash)
                && Arrays.equals(schemaHash, other.schemaHash)
                && Arrays.equals(producerKeyFingerprint, other.producerKeyFingerprint)
                && Arrays.equals(payload, other.payload)
                && Arrays.equals(producerSignature, other.producerSignature)
                && intendedAfter.equals(other.intendedAfter);
    }

    @Override
    public int hashCode() {
        int result = hash.hashCode();
        result = 31 * result + parentHash.hashCode();
        result = 31 * result + Long.hashCode(hlc);
        result = 31 * result + Arrays.hashCode(schemaHash);
        result = 31 * result + Arrays.hashCode(producerKeyFingerprint);
        result = 31 * result + Arrays.hashCode(payload);
        result = 31 * result + Arrays.hashCode(producerSignature);
        result = 31 * result + intendedAfter.hashCode();
        return result;
    }

    @Override
    public String toString() {
        return "OndeEvent[hash="
                + hash
                + ", parent="
                + parentHash
                + ", hlc="
                + hlc
                + ", payloadBytes="
                + payload.length
                + ", intendedAfter="
                + intendedAfter.size()
                + "]";
    }
}
