package com.chessengine.engine.model;

import java.util.Objects;
import java.util.Optional;

public record Move(Position source, Position destination, Optional<PieceType> promotion) {
    public Move(Position source, Position destination) {
        this(source, destination, Optional.empty());
    }

    public Move(Position source, Position destination, PieceType promotion) {
        this(source, destination, Optional.of(Objects.requireNonNull(promotion, "promotion must not be null")));
    }

    public Move {
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(destination, "destination must not be null");
        Objects.requireNonNull(promotion, "promotion must not be null");
        if (promotion.filter(type -> type == PieceType.KING || type == PieceType.PAWN).isPresent()) {
            throw new IllegalArgumentException("Promotion must be queen, rook, bishop, or knight");
        }
        if (source.equals(destination)) {
            throw new IllegalArgumentException("Source and destination must be different");
        }
    }
}
