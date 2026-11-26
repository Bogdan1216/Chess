package com.chessengine.engine.model;

import java.util.Objects;

public record CastlingRights(boolean whiteKingside, boolean whiteQueenside,
                             boolean blackKingside, boolean blackQueenside) {
    public static CastlingRights all() {
        return new CastlingRights(true, true, true, true);
    }

    public static CastlingRights none() {
        return new CastlingRights(false, false, false, false);
    }

    public boolean allows(PieceColor color, boolean kingside) {
        Objects.requireNonNull(color, "color must not be null");
        return color == PieceColor.WHITE
                ? (kingside ? whiteKingside : whiteQueenside)
                : (kingside ? blackKingside : blackQueenside);
    }

    public CastlingRights without(PieceColor color) {
        return withoutRook(color, true).withoutRook(color, false);
    }

    public CastlingRights withoutRook(PieceColor color, boolean kingside) {
        Objects.requireNonNull(color, "color must not be null");
        return new CastlingRights(
                whiteKingside && !(color == PieceColor.WHITE && kingside),
                whiteQueenside && !(color == PieceColor.WHITE && !kingside),
                blackKingside && !(color == PieceColor.BLACK && kingside),
                blackQueenside && !(color == PieceColor.BLACK && !kingside));
    }
}
