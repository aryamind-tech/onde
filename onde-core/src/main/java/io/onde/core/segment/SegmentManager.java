/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.core.segment;

import io.onde.core.cas.CasStore;
import io.onde.core.cas.proto.SegmentMetadata;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NavigableMap;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Owns the chain of {@link OndeSegment} files for one producer/shard. Rotates onto a fresh segment
 * when the active one signals {@link SegmentFullException} on append, and persists the segment list
 * (id, size, event count, lifecycle timestamps) into {@link CasStore}'s {@code cf_segments} column
 * family so the chain survives restart.
 *
 * <p>File naming convention: {@code <dataDir>/<producerId>-<shardId>-<segmentId>.ondelog} where
 * {@code segmentId} is monotonically increasing from 0. Older segments are immutable; only the
 * highest-id segment is open for writing.
 *
 * <p>Threading: same single-writer contract as {@link OndeSegment}. Multiple reader threads may
 * call {@link #records()} concurrently with the writer, but only one writer at a time may invoke
 * {@link #append(byte[])}.
 */
public final class SegmentManager implements AutoCloseable {

    private final CasStore cas;
    private final String producerId;
    private final int shardId;
    private final long segmentSize;
    private final Path dataDir;

    /** Closed (read-only) segments keyed by their segment id. Sorted ascending. */
    private final NavigableMap<Long, OndeSegment> closedSegments = new TreeMap<>();

    /** Currently-active (read-write) segment. Never null between open and close. */
    private OndeSegment active;

    private long activeSegmentId;
    private long activeEventCount;
    private final long activeCreatedAt;
    private boolean closed;

    private SegmentManager(
            CasStore cas,
            String producerId,
            int shardId,
            long segmentSize,
            Path dataDir,
            OndeSegment active,
            long activeSegmentId,
            long activeEventCount,
            long activeCreatedAt) {
        this.cas = cas;
        this.producerId = producerId;
        this.shardId = shardId;
        this.segmentSize = segmentSize;
        this.dataDir = dataDir;
        this.active = active;
        this.activeSegmentId = activeSegmentId;
        this.activeEventCount = activeEventCount;
        this.activeCreatedAt = activeCreatedAt;
    }

    /**
     * Open or create a segment manager rooted at {@code dataDir}. Recovers the existing segment
     * list from {@code cas}, opens every prior segment read-only, and prepares the highest-id one
     * as the active read-write segment. If no segments exist, segment 0 is created.
     *
     * <p>{@code cas} is borrowed, not owned — the caller is responsible for closing it.
     */
    public static SegmentManager open(
            Path dataDir, String producerId, int shardId, long segmentSize, CasStore cas)
            throws IOException {
        Objects.requireNonNull(dataDir, "dataDir");
        Objects.requireNonNull(producerId, "producerId");
        Objects.requireNonNull(cas, "cas");
        Files.createDirectories(dataDir);

        List<SegmentMetadata> existing = cas.listSegments(producerId, shardId);

        long activeId;
        long activeEventCount;
        long activeCreatedAt;
        OndeSegment activeSegment;
        SegmentManager mgr;
        if (existing.isEmpty()) {
            activeId = 0L;
            activeEventCount = 0L;
            activeCreatedAt = System.currentTimeMillis();
            activeSegment =
                    new OndeSegment(fileFor(dataDir, producerId, shardId, activeId), segmentSize);
            mgr =
                    new SegmentManager(
                            cas,
                            producerId,
                            shardId,
                            segmentSize,
                            dataDir,
                            activeSegment,
                            activeId,
                            activeEventCount,
                            activeCreatedAt);
            mgr.persistActiveMetadata();
            return mgr;
        }

        // Existing segments — open the closed ones read-only, claim the highest as active.
        // Order matters: the iteration order from CasStore.listSegments is ascending segment id.
        SegmentMetadata last = existing.get(existing.size() - 1);
        activeId = last.getSegmentId();
        activeEventCount = last.getEventCount();
        activeCreatedAt = last.getCreatedAt();
        activeSegment =
                new OndeSegment(fileFor(dataDir, producerId, shardId, activeId), segmentSize);
        mgr =
                new SegmentManager(
                        cas,
                        producerId,
                        shardId,
                        segmentSize,
                        dataDir,
                        activeSegment,
                        activeId,
                        activeEventCount,
                        activeCreatedAt);
        for (int i = 0; i < existing.size() - 1; i++) {
            SegmentMetadata md = existing.get(i);
            OndeSegment seg =
                    new OndeSegment(
                            fileFor(dataDir, producerId, shardId, md.getSegmentId()), segmentSize);
            mgr.closedSegments.put(md.getSegmentId(), seg);
        }
        return mgr;
    }

    /**
     * Append {@code eventBytes} to the active segment. If the active segment is full, rotates onto
     * a new one (new {@code segment_id = current + 1}, new file, fresh {@code SegmentHeader}) and
     * retries the append. Returns the per-segment offset of the appended record.
     *
     * @return the byte offset within the (possibly post-rotation) active segment
     */
    public long append(byte[] eventBytes) throws IOException {
        ensureOpen();
        try {
            long offset = active.append(eventBytes);
            activeEventCount++;
            return offset;
        } catch (SegmentFullException firstFail) {
            rotate();
            try {
                long offset = active.append(eventBytes);
                activeEventCount++;
                return offset;
            } catch (SegmentFullException secondFail) {
                // Event larger than a whole segment — caller mistake.
                throw new IOException(
                        "Event of "
                                + eventBytes.length
                                + " bytes does not fit in a segment of "
                                + segmentSize
                                + " bytes",
                        secondFail);
            }
        }
    }

    /**
     * Iterate every record across every segment owned by this manager, in chronological
     * (segment-then-offset) order. Single-threaded use only — same contract as {@link
     * OndeSegment#records()}.
     */
    public Iterator<byte[]> records() {
        ensureOpen();
        List<Iterator<byte[]>> chain = new ArrayList<>(closedSegments.size() + 1);
        for (OndeSegment seg : closedSegments.values()) {
            chain.add(seg.records());
        }
        chain.add(active.records());
        return concat(chain);
    }

    /** fsync the active segment AND persist the latest metadata for it. */
    public void fsync() throws IOException {
        ensureOpen();
        active.fsync();
        persistActiveMetadata();
    }

    /** Currently-active segment — package-visible accessor for tests and the codec. */
    public OndeSegment activeSegment() {
        return active;
    }

    /** Id of the currently-active segment. */
    public long activeSegmentId() {
        return activeSegmentId;
    }

    /** Event count appended to the currently-active segment. */
    public long activeEventCount() {
        return activeEventCount;
    }

    /** Number of closed (immutable) segments preceding the active one. */
    public int closedSegmentCount() {
        return closedSegments.size();
    }

    /** All segment ids, ascending — closed segments first, then the active one. */
    public List<Long> segmentIds() {
        List<Long> out = new ArrayList<>(closedSegments.size() + 1);
        out.addAll(closedSegments.keySet());
        out.add(activeSegmentId);
        return List.copyOf(out);
    }

    /**
     * Ascending list of closed (immutable) segment ids. Excludes the currently-active segment.
     * Stable ordering: order matches chronological append order because closed segments arrive in
     * increasing-id order during {@link #rotate()}.
     */
    public List<Long> closedSegmentIds() {
        return List.copyOf(closedSegments.keySet());
    }

    /**
     * Filesystem path for the segment with id {@code segmentId}. Exposed so the read cache can pull
     * bytes from closed segments without going through {@link OndeSegment} (which would mmap them
     * again).
     */
    public Path segmentFile(long segmentId) {
        return fileFor(dataDir, producerId, shardId, segmentId);
    }

    @Override
    public void close() throws IOException {
        if (closed) {
            return;
        }
        closed = true;
        IOException firstFail = null;
        try {
            active.fsync();
            persistActiveMetadata();
        } catch (IOException e) {
            firstFail = e;
        }
        try {
            active.close();
        } catch (IOException e) {
            if (firstFail == null) {
                firstFail = e;
            }
        }
        for (OndeSegment seg : closedSegments.values()) {
            try {
                seg.close();
            } catch (IOException e) {
                if (firstFail == null) {
                    firstFail = e;
                }
            }
        }
        if (firstFail != null) {
            throw firstFail;
        }
    }

    private void rotate() throws IOException {
        // Mark the current active segment as closed in metadata.
        active.fsync();
        SegmentMetadata closedMd =
                SegmentMetadata.newBuilder()
                        .setSegmentId(activeSegmentId)
                        .setByteSize(active.size())
                        .setEventCount(activeEventCount)
                        .setCreatedAt(activeCreatedAt)
                        .setClosedAt(System.currentTimeMillis())
                        .build();
        cas.putSegmentMetadata(producerId, shardId, activeSegmentId, closedMd);
        closedSegments.put(activeSegmentId, active);

        // Open the next segment.
        long nextId = activeSegmentId + 1;
        OndeSegment next =
                new OndeSegment(fileFor(dataDir, producerId, shardId, nextId), segmentSize);
        this.active = next;
        this.activeSegmentId = nextId;
        this.activeEventCount = 0L;
        // The "active" record gets created_at and closed_at = 0 to signal "still open".
        SegmentMetadata openMd =
                SegmentMetadata.newBuilder()
                        .setSegmentId(nextId)
                        .setByteSize(next.size())
                        .setEventCount(0)
                        .setCreatedAt(System.currentTimeMillis())
                        .setClosedAt(0L)
                        .build();
        cas.putSegmentMetadata(producerId, shardId, nextId, openMd);
    }

    /** Update the cf_segments record for the currently-active segment. */
    private void persistActiveMetadata() {
        SegmentMetadata md =
                SegmentMetadata.newBuilder()
                        .setSegmentId(activeSegmentId)
                        .setByteSize(active.size())
                        .setEventCount(activeEventCount)
                        .setCreatedAt(activeCreatedAt)
                        .setClosedAt(0L)
                        .build();
        cas.putSegmentMetadata(producerId, shardId, activeSegmentId, md);
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("SegmentManager is closed");
        }
    }

    static Path fileFor(Path dataDir, String producerId, int shardId, long segmentId) {
        return dataDir.resolve(
                producerId + "-" + shardId + "-" + String.format("%016d", segmentId) + ".ondelog");
    }

    private static Iterator<byte[]> concat(List<Iterator<byte[]>> iterators) {
        return new Iterator<byte[]>() {
            private int idx = 0;

            @Override
            public boolean hasNext() {
                while (idx < iterators.size()) {
                    if (iterators.get(idx).hasNext()) {
                        return true;
                    }
                    idx++;
                }
                return false;
            }

            @Override
            public byte[] next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                return iterators.get(idx).next();
            }
        };
    }
}
