/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.core.chain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import io.onde.core.event.EventHash;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class HashComputerTest {

    private static byte[] filled(int len, int value) {
        byte[] b = new byte[len];
        Arrays.fill(b, (byte) value);
        return b;
    }

    /**
     * Known-answer test 1: all-zero parent and schema, hlc=1, no intended_after, payload "hello".
     * Hash computed independently with Python's {@code hashlib.sha256} over the documented preimage
     * layout.
     *
     * <pre>
     *   import hashlib
     *   pre = bytes(32) + (1).to_bytes(8,'big') + bytes(32)
     *       + (0).to_bytes(4,'big') + (5).to_bytes(4,'big') + b'hello'
     *   hashlib.sha256(pre).hexdigest()
     *   # 19c1dde6e6e6779133a991dd7e56a04b32043058981004e9cd551d63c98fc1c4
     * </pre>
     */
    @Test
    void knownAnswerEmptyIntendedAfter() {
        EventHash got =
                HashComputer.computeHash(
                        EventHash.GENESIS,
                        1L,
                        new byte[EventHash.LENGTH],
                        "hello".getBytes(),
                        List.of());
        assertEquals(
                "19c1dde6e6e6779133a991dd7e56a04b32043058981004e9cd551d63c98fc1c4", got.toHex());
    }

    /**
     * Known-answer test 2: parent=0x11..., schema=0x22..., hlc=0xDEADBEEFCAFEBABE, one
     * intended_after entry of 0xAA..., payload "world". Expected hash computed via Python's {@code
     * hashlib.sha256}.
     */
    @Test
    void knownAnswerOneIntendedAfter() {
        EventHash got =
                HashComputer.computeHash(
                        new EventHash(filled(32, 0x11)),
                        0xDEADBEEFCAFEBABEL,
                        filled(32, 0x22),
                        "world".getBytes(),
                        List.of(new EventHash(filled(32, 0xAA))));
        assertEquals(
                "2f0bb2a03c77be7e9220c37881a721e079d2ed95651356b26bb7c74a206b18ca", got.toHex());
    }

    /**
     * Known-answer test 3: same as test 2 but with two intended_after entries — verifies the list
     * iterates in order.
     */
    @Test
    void knownAnswerTwoIntendedAfter() {
        EventHash got =
                HashComputer.computeHash(
                        new EventHash(filled(32, 0x11)),
                        0xDEADBEEFCAFEBABEL,
                        filled(32, 0x22),
                        "world".getBytes(),
                        List.of(new EventHash(filled(32, 0xAA)), new EventHash(filled(32, 0xBB))));
        assertEquals(
                "218a42ed341a35443a8d76a2175c23b13a2a013fe9777d08212b7a91a8ae0001", got.toHex());
    }

    /**
     * Empty vs one vs many intended_after entries must each produce a distinct hash — this is the
     * property that makes I5 (no undetected tampering) hold for causal references.
     */
    @Test
    void distinctIntendedAfterListsProduceDistinctHashes() {
        EventHash parent = new EventHash(filled(32, 0x11));
        long hlc = 0xDEADBEEFCAFEBABEL;
        byte[] schema = filled(32, 0x22);
        byte[] payload = "world".getBytes();

        EventHash empty = HashComputer.computeHash(parent, hlc, schema, payload, List.of());
        EventHash one =
                HashComputer.computeHash(
                        parent, hlc, schema, payload, List.of(new EventHash(filled(32, 0xAA))));
        EventHash two =
                HashComputer.computeHash(
                        parent,
                        hlc,
                        schema,
                        payload,
                        List.of(new EventHash(filled(32, 0xAA)), new EventHash(filled(32, 0xBB))));

        assertNotEquals(empty, one);
        assertNotEquals(one, two);
        assertNotEquals(empty, two);

        // Cross-check: matches the KAT4 we generated independently.
        assertEquals(
                "f749dbb3ed24076b1d22b29a10a7bfc7ec1dbbe650e35670b6cfda96e57b9e0a", empty.toHex());
    }

    /** Order of intended_after entries is part of the preimage. */
    @Test
    void intendedAfterOrderMatters() {
        EventHash parent = EventHash.GENESIS;
        byte[] schema = new byte[EventHash.LENGTH];
        byte[] payload = "x".getBytes();
        EventHash a = new EventHash(filled(32, 0xAA));
        EventHash b = new EventHash(filled(32, 0xBB));

        EventHash ab = HashComputer.computeHash(parent, 0L, schema, payload, List.of(a, b));
        EventHash ba = HashComputer.computeHash(parent, 0L, schema, payload, List.of(b, a));
        assertNotEquals(ab, ba);
    }

    @Test
    void identicalInputsProduceIdenticalHash() {
        EventHash a =
                HashComputer.computeHash(
                        EventHash.GENESIS, 42L, new byte[32], "abc".getBytes(), List.of());
        EventHash b =
                HashComputer.computeHash(
                        EventHash.GENESIS, 42L, new byte[32], "abc".getBytes(), List.of());
        assertEquals(a, b);
    }
}
