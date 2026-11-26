package com.chessengine.engine.model;

import java.util.Objects;

public record Piece(PieceType type, PieceColor color) {
    public Piece {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(color, "color must not be null");
    }
}
