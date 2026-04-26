/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.core.producer;

import io.onde.core.cas.CasStore;
import io.onde.core.chain.HashComputer;
import io.onde.core.codec.OndeEventCodec;
import io.onde.core.crypto.EventSigner;
import io.onde.core.event.EventHash;
import io.onde.core.event.OndeEvent;
import io.onde.core.segment.OndeSegment;
import io.onde.core.time.HybridLogicalClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PrivateKey;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * Minimum viable wiring of the four week-1 subsystems — segment, CAS, HLC, signer — into the
 * happy-path producer write described in T5.
 *
 * <p>This is deliberately not a "framework". It is the smallest amount of glue that lets an
 * integration test exercise all the pieces together. It does not implement segment rotation,
 * sharding, replication, schema resolution, or causal context propagation — those live in later
 * prompts.
 *
 * <h2>Write sequence (per the prompt)</h2>
 *
 * <ol>
 *   <li>Read current head from {@link CasStore#getHead}.
 *   <li>{@link HybridLogicalClock#now()} for the timestamp.
 *   <li>Build canonical preimage with {@link HashComputer#preimage}.
 *   <li>Hash and sign that preimage.
 *   <li>{@link OndeSegment#append} the encoded event (gets segment offset).
 *   <li>{@link CasStore#compareAndSwap} from {@code currentHead} to the new hash. On loss, retry —
 *       the segment append left an orphan record, which is fine (segment is append-only; orphan is
 *       harmless and skippable on read).
 * </ol>
 */
public final class ProducerContext implements AutoCloseable {

    /** Default size of the active segment file: 128 MiB. */
    public static final long DEFAULT_SEGMENT_SIZE = OndeSegment.DEFAULT_MAX_SIZE;

    /** Default batch size for {@link FsyncMode#PER_BATCH}. */
    public static final int DEFAULT_BATCH_SIZE = 1000;

    private final String producerId;
    private final int shardId;
    private final OndeSegment segment;
    private final CasStore cas;
    private final HybridLogicalClock clock;
    private final EventSigner signer;
    private final byte[] schemaHash;
    private final String headKey;
    private final FsyncMode fsyncMode;
    private final int batchSize;
    private long writesSinceFsync;

    private ProducerContext(
            String producerId,
            int shardId,
            OndeSegment segment,
            CasStore cas,
            HybridLogicalClock clock,
            EventSigner signer,
            byte[] schemaHash,
            FsyncMode fsyncMode,
            int batchSize) {
        this.producerId = producerId;
        this.shardId = shardId;
        this.segment = segment;
        this.cas = cas;
        this.clock = clock;
        this.signer = signer;
        this.schemaHash = schemaHash;
        this.headKey = CasStore.headKey(producerId, shardId);
        this.fsyncMode = fsyncMode;
        this.batchSize = batchSize;
        this.writesSinceFsync = 0L;
    }

    /**
     * Open or create a producer context rooted at {@code dataDir}.
     *
     * <p>Creates / opens:
     *
     * <ul>
     *   <li>{@code dataDir/<producerId>-<shardId>.ondelog} — single active segment
     *   <li>{@code dataDir/cas/} — RocksDB compare-and-swap store
     * </ul>
     *
     * <p>If the segment already contains events, the HLC is recovered by locating the chain head
     * (per CAS) inside the segment and seeding the clock with that event's HLC, satisfying the
     * "must survive process restart" constraint without persisting a separate clock file.
     */
    public static ProducerContext open(
            Path dataDir, String producerId, int shardId, long segmentSize, PrivateKey privateKey)
            throws IOException {
        return open(
                dataDir,
                producerId,
                shardId,
                segmentSize,
                privateKey,
                FsyncMode.OS,
                DEFAULT_BATCH_SIZE);
    }

    /**
     * Open with an explicit fsync mode. {@code batchSize} is honoured only for {@link
     * FsyncMode#PER_BATCH} — for the other modes it is ignored.
     */
    public static ProducerContext open(
            Path dataDir,
            String producerId,
            int shardId,
            long segmentSize,
            PrivateKey privateKey,
            FsyncMode fsyncMode,
            int batchSize)
            throws IOException {
        Objects.requireNonNull(dataDir, "dataDir");
        Objects.requireNonNull(producerId, "producerId");
        Objects.requireNonNull(privateKey, "privateKey");
        Objects.requireNonNull(fsyncMode, "fsyncMode");
        if (batchSize <= 0) {
            throw new IllegalArgumentException("batchSize must be positive, got " + batchSize);
        }

        Files.createDirectories(dataDir);
        Path segmentFile = dataDir.resolve(producerId + "-" + shardId + ".ondelog");
        Path casPath = dataDir.resolve("cas");

        OndeSegment segment = new OndeSegment(segmentFile, segmentSize);
        CasStore cas = new CasStore(casPath);

        long initialHlc = recoverHlc(segment, cas, producerId, shardId);
        HybridLogicalClock clock = new HybridLogicalClock(initialHlc);
        EventSigner signer = new EventSigner(privateKey);
        byte[] schemaHash = new byte[EventHash.LENGTH]; // placeholder — schema registry lands later

        return new ProducerContext(
                producerId, shardId, segment, cas, clock, signer, schemaHash, fsyncMode, batchSize);
    }

    /**
     * Append, sign, and CAS-commit a new event with the given payload. Retries on CAS conflict — a
     * typical single-writer integration test never sees a conflict, but the retry is the correct
     * semantics.
     */
    public OndeEvent writeEvent(byte[] payload) throws IOException {
        Objects.requireNonNull(payload, "payload");
        while (true) {
            EventHash currentHead = cas.getHead(producerId, shardId);
            long hlc = clock.now();
            byte[] preimage =
                    HashComputer.preimage(currentHead, hlc, schemaHash, payload, List.of());
            EventHash newHash = new EventHash(sha256(preimage));
            byte[] signature = signer.sign(preimage);
            OndeEvent event =
                    new OndeEvent(
                            newHash, currentHead, hlc, schemaHash, payload, signature, List.of());
            byte[] encoded = OndeEventCodec.encode(event);
            segment.append(encoded);
            if (cas.compareAndSwap(headKey, currentHead, newHash)) {
                applyFsyncPolicy();
                return event;
            }
            // CAS lost — head moved underneath us. Loop and rebuild against
            // the new head. The just-appended record is now an orphan in
            // the segment; future readers skip orphans because the chain
            // walk follows hashes, not file offsets.
        }
    }

    /** Honour the configured {@link FsyncMode} after a successful CAS commit. */
    private void applyFsyncPolicy() throws IOException {
        switch (fsyncMode) {
            case PER_WRITE -> flush();
            case PER_BATCH -> {
                writesSinceFsync++;
                if (writesSinceFsync >= batchSize) {
                    flush();
                    writesSinceFsync = 0L;
                }
            }
            case OS -> {
                // No-op — durability deferred until explicit flush() or OS page-cache flush.
            }
        }
    }

    /** Iterate every event currently visible in the segment, in chain order. */
    public Iterator<OndeEvent> events() {
        return OndeEventCodec.events(segment);
    }

    /** Force segment + CAS WAL to disk. Establishes a durability barrier. */
    public void flush() throws IOException {
        segment.fsync();
        cas.flush();
    }

    public OndeSegment segment() {
        return segment;
    }

    public CasStore cas() {
        return cas;
    }

    public String producerId() {
        return producerId;
    }

    public int shardId() {
        return shardId;
    }

    public EventHash currentHead() {
        return cas.getHead(producerId, shardId);
    }

    public FsyncMode fsyncMode() {
        return fsyncMode;
    }

    public int batchSize() {
        return batchSize;
    }

    @Override
    public void close() throws IOException {
        IOException firstFailure = null;
        try {
            flush();
        } catch (IOException e) {
            firstFailure = e;
        }
        try {
            segment.close();
        } catch (IOException e) {
            if (firstFailure == null) {
                firstFailure = e;
            }
        }
        try {
            cas.close();
        } catch (RuntimeException e) {
            if (firstFailure == null) {
                firstFailure = new IOException("CasStore close failed", e);
            }
        }
        if (firstFailure != null) {
            throw firstFailure;
        }
    }

    private static long recoverHlc(
            OndeSegment segment, CasStore cas, String producerId, int shardId) {
        EventHash head = cas.getHead(producerId, shardId);
        if (head.equals(EventHash.GENESIS)) {
            return 0L;
        }
        // Linear scan to find the head event. O(N) — acceptable on startup.
        Iterator<OndeEvent> it = OndeEventCodec.events(segment);
        long lastSeen = 0L;
        while (it.hasNext()) {
            OndeEvent e = it.next();
            if (e.hlc() > lastSeen) {
                lastSeen = e.hlc();
            }
            if (e.hash().equals(head)) {
                return e.hlc();
            }
        }
        // Head hash exists in CAS but not in segment — probably a torn
        // segment after a crash. Fall back to the largest HLC we did see;
        // monotonicity is preserved on the next now() call.
        return lastSeen;
    }

    private static byte[] sha256(byte[] in) {
        try {
            return java.security.MessageDigest.getInstance("SHA-256").digest(in);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
