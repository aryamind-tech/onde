/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.core.schema;

/**
 * Thrown by {@link SchemaEvolutionValidator#validate} when a proposed schema breaks
 * backward-compatibility against its predecessor — the producer must amend the schema before
 * publishing, since once a schema event lands on the chain its bytes are immutable. This is the
 * "fail at publish, not at decode time" guarantee from the prompt.
 */
public class SchemaEvolutionException extends RuntimeException {

    public SchemaEvolutionException(String message) {
        super(message);
    }

    public SchemaEvolutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
