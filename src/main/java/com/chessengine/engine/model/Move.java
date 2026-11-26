package com.chessengine.engine.model;

import java.util.Objects;

/** A source and destination only; promotion choice is not represented yet. */
public record Move(Position source, Position destination) {
    public Move {
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(destination, "destination must not be null");
        if (source.equals(destination)) {
            throw new IllegalArgumentException("Source and destination must be different");
        }
    }
}
