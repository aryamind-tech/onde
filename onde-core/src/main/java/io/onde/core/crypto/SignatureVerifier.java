/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.core.crypto;

import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.Signature;
import java.security.SignatureException;
import java.util.Objects;

/**
 * Verifies an ECDSA P-256 signature produced by {@link EventSigner}. Returns {@code false} for any
 * failure — wrong key, modified preimage, malformed DER — without exposing internal exception text.
 * This is the intentional contract of {@link Signature#verify}: callers should use the boolean for
 * branching, not parse exception strings.
 *
 * <p>Stateless and thread-safe at construction.
 */
public final class SignatureVerifier {

    private static final String SIG_ALGORITHM = "SHA256withECDSA";

    private final PublicKey publicKey;

    public SignatureVerifier(PublicKey publicKey) {
        this.publicKey = Objects.requireNonNull(publicKey, "publicKey");
    }

    /**
     * @return {@code true} iff {@code signature} is a valid ECDSA P-256 signature over {@code
     *     SHA-256(hashPreimage)} under the public key supplied at construction
     */
    public boolean verify(byte[] hashPreimage, byte[] signature) {
        Objects.requireNonNull(hashPreimage, "hashPreimage");
        Objects.requireNonNull(signature, "signature");
        try {
            Signature verifier = Signature.getInstance(SIG_ALGORITHM, KeyManager.BC_PROVIDER);
            verifier.initVerify(publicKey);
            verifier.update(hashPreimage);
            return verifier.verify(signature);
        } catch (SignatureException e) {
            // Malformed DER, wrong curve, etc. Per JCA convention this
            // counts as a verification failure rather than a hard error.
            return false;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("ECDSA verify failed", e);
        }
    }
}
