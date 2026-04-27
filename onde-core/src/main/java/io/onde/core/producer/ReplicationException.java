/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.core.producer;

/**
 * Thrown when a replicated event cannot be appended to a follower's chain. Two failure modes:
 *
 * <ul>
 *   <li>The event's {@code parent_hash} does not match the follower's local head — the primary and
 *       follower have diverged. This is invariant I2's contract being enforced at the follower: the
 *       chain must be append-only and continuous.
 *   <li>The follower's CAS swap fails — another writer (which should not exist on a healthy
 *       follower) raced with us. Indicates the follower role is being violated.
 * </ul>
 */
public final class ReplicationException extends Exception {

    private static final long serialVersionUID = 1L;

    public ReplicationException(String message) {
        super(message);
    }
}
