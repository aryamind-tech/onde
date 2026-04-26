/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.core.chain;

import io.onde.core.event.EventHash;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Objects;

/**
 * Deterministic SHA-256 hashing of an {@link io.onde.core.event.OndeEvent}'s preimage. Implements
 * the binding between an event's identity and its content that underpins invariants I2 and I5.
 *
 * <h2>Canonical preimage layout</h2>
 *
 * All multi-byte integers are big-endian. {@code ||} denotes concatenation.
 *
 * <pre>
 *   parent_hash               (32 bytes)
 *   hlc                       ( 8 bytes, big-endian long)
 *   schema_hash               (32 bytes)
 *   intended_after_byte_len   ( 4 bytes, big-endian int — equals N * 32)
 *   intended_after            (N * 32 bytes, each entry's raw hash)
 *   payload_byte_len          ( 4 bytes, big-endian int)
 *   payload                   (payload_byte_len bytes)
 * </pre>
 *
 * <p>The byte length (not entry count) is used as the prefix for both variable-length fields so
 * that both follow the same wire convention. With fixed 32-byte hashes the entry count is
 * recoverable by dividing.
 *
 * <p>This format is a wire contract: it must never change incompatibly without bumping a version
 * field somewhere in the chain (see prompt 03.x when schema versioning is introduced).
 */
public final class HashComputer {

    private static final int LONG_BYTES = 8;
    private static final int INT_BYTES = 4;

    private HashComputer() {}

    /**
     * Compute the SHA-256 of the canonical preimage assembled from the given components. The
     * producer signature is not part of the preimage — signatures are computed over the resulting
     * hash, not folded into it.
     */
    public static EventHash computeHash(
            EventHash parentHash,
            long hlc,
            byte[] schemaHash,
            byte[] payload,
            List<EventHash> intendedAfter) {
        Objects.requireNonNull(parentHash, "parentHash");
        Objects.requireNonNull(schemaHash, "schemaHash");
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(intendedAfter, "intendedAfter");
        if (schemaHash.length != EventHash.LENGTH) {
            throw new IllegalArgumentException(
                    "schemaHash must be " + EventHash.LENGTH + " bytes, got " + schemaHash.length);
        }

        MessageDigest digest = newSha256();
        parentHash.updateDigest(digest);
        digest.update(longToBigEndian(hlc));
        digest.update(schemaHash);

        long intendedBytesLong = (long) intendedAfter.size() * EventHash.LENGTH;
        if (intendedBytesLong > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(
                    "intendedAfter list too large: " + intendedAfter.size());
        }
        digest.update(intToBigEndian((int) intendedBytesLong));
        for (EventHash h : intendedAfter) {
            h.updateDigest(digest);
        }

        digest.update(intToBigEndian(payload.length));
        digest.update(payload);

        return new EventHash(digest.digest());
    }

    static MessageDigest newSha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is required by every conforming JRE.
            throw new IllegalStateException("SHA-256 unavailable in this JRE", e);
        }
    }

    private static byte[] longToBigEndian(long value) {
        return ByteBuffer.allocate(LONG_BYTES).putLong(value).array();
    }

    private static byte[] intToBigEndian(int value) {
        return ByteBuffer.allocate(INT_BYTES).putInt(value).array();
    }
}
