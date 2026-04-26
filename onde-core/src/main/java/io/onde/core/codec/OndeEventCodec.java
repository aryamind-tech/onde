/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.core.codec;

import io.onde.core.chain.HashComputer;
import io.onde.core.event.EventHash;
import io.onde.core.event.OndeEvent;
import io.onde.core.segment.OndeSegment;
import io.onde.core.segment.SegmentManager;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * Wire format for persisting an {@link OndeEvent} into an {@link io.onde.core.segment.OndeSegment}
 * record. The format is the canonical hash preimage produced by {@link HashComputer#preimage}, plus
 * a length-prefixed signature, plus the 32-byte event hash:
 *
 * <pre>
 *   preimage_bytes        (variable — see HashComputer)
 *   signature_byte_len    ( 4 bytes, big-endian int)
 *   signature_bytes       (signature_byte_len bytes — DER ECDSA)
 *   event_hash            (32 bytes — SHA-256 of the preimage above)
 * </pre>
 *
 * <p>Storing the hash explicitly lets a downstream verifier (see {@code ChainVerifier}) check each
 * event's identity in one recompute-and-compare step without having to keep a separate index.
 * {@link #decode(byte[])} itself does <strong>not</strong> recompute or verify the hash — that is
 * the verifier's job; the codec only round-trips bytes.
 *
 * <p>Big-endian throughout, matching {@link HashComputer}. Pure stdlib.
 */
public final class OndeEventCodec {

    private static final int INT_BYTES = 4;

    private OndeEventCodec() {}

    /** Serialise an event to its self-contained byte representation. */
    public static byte[] encode(OndeEvent event) {
        Objects.requireNonNull(event, "event");
        byte[] preimage =
                HashComputer.preimage(
                        event.parentHash(),
                        event.hlc(),
                        event.schemaHash(),
                        event.producerKeyFingerprint(),
                        event.payload(),
                        event.intendedAfter());
        byte[] signature = event.producerSignature();
        byte[] hashBytes = event.hash().toByteArray();

        ByteBuffer buf =
                ByteBuffer.allocate(
                        preimage.length + INT_BYTES + signature.length + EventHash.LENGTH);
        buf.order(ByteOrder.BIG_ENDIAN);
        buf.put(preimage);
        buf.putInt(signature.length);
        buf.put(signature);
        buf.put(hashBytes);
        return buf.array();
    }

    /** Inverse of {@link #encode(OndeEvent)}. */
    public static OndeEvent decode(byte[] bytes) {
        Objects.requireNonNull(bytes, "bytes");
        ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN);

        byte[] parent = readBytes(buf, EventHash.LENGTH);
        long hlc = buf.getLong();
        byte[] schema = readBytes(buf, EventHash.LENGTH);
        byte[] producerKeyFingerprint =
                readBytes(buf, HashComputer.PRODUCER_KEY_FINGERPRINT_LENGTH);
        int intendedBytes = buf.getInt();
        if (intendedBytes < 0 || intendedBytes % EventHash.LENGTH != 0) {
            throw new IllegalArgumentException("Invalid intended_after_byte_len " + intendedBytes);
        }
        int intendedCount = intendedBytes / EventHash.LENGTH;
        List<EventHash> intendedAfter = new ArrayList<>(intendedCount);
        for (int i = 0; i < intendedCount; i++) {
            intendedAfter.add(new EventHash(readBytes(buf, EventHash.LENGTH)));
        }
        int payloadLen = buf.getInt();
        if (payloadLen < 0) {
            throw new IllegalArgumentException("Negative payload length: " + payloadLen);
        }
        byte[] payload = readBytes(buf, payloadLen);
        int sigLen = buf.getInt();
        if (sigLen < 0) {
            throw new IllegalArgumentException("Negative signature length: " + sigLen);
        }
        byte[] signature = readBytes(buf, sigLen);
        byte[] hashBytes = readBytes(buf, EventHash.LENGTH);

        return new OndeEvent(
                new EventHash(hashBytes),
                new EventHash(parent),
                hlc,
                schema,
                producerKeyFingerprint,
                payload,
                signature,
                intendedAfter);
    }

    /**
     * Decode every record in {@code segment} as an {@link OndeEvent}. Useful for whole-chain
     * verification, replay, and recovery — not suitable for hot reads.
     */
    public static Iterator<OndeEvent> events(OndeSegment segment) {
        Objects.requireNonNull(segment, "segment");
        return decoded(segment.records());
    }

    /**
     * Decode every record across every segment owned by {@code manager}, in chain order. Used by
     * the producer to walk the entire chain (closed segments + active) for verification or
     * recovery.
     */
    public static Iterator<OndeEvent> events(SegmentManager manager) {
        Objects.requireNonNull(manager, "manager");
        return decoded(manager.records());
    }

    private static Iterator<OndeEvent> decoded(Iterator<byte[]> raw) {
        return new Iterator<OndeEvent>() {
            @Override
            public boolean hasNext() {
                return raw.hasNext();
            }

            @Override
            public OndeEvent next() {
                return decode(raw.next());
            }
        };
    }

    private static byte[] readBytes(ByteBuffer buf, int n) {
        if (buf.remaining() < n) {
            throw new IllegalArgumentException(
                    "Truncated event record: need " + n + " bytes, have " + buf.remaining());
        }
        byte[] out = new byte[n];
        buf.get(out);
        return out;
    }
}
