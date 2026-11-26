package com.chessengine.engine.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PieceTest {
    @Test
    void rejectsNullTypeOrColor() {
        assertThrows(NullPointerException.class, () -> new Piece(null, PieceColor.WHITE));
        assertThrows(NullPointerException.class, () -> new Piece(PieceType.KING, null));
    }

    @Test
    void equalityUsesBothTypeAndColor() {
        Piece king = new Piece(PieceType.KING, PieceColor.WHITE);
        Piece equalKing = new Piece(PieceType.KING, PieceColor.WHITE);
        assertEquals(king, equalKing);
        assertEquals(king.hashCode(), equalKing.hashCode());
        assertNotEquals(king, new Piece(PieceType.QUEEN, PieceColor.WHITE));
        assertNotEquals(king, new Piece(PieceType.KING, PieceColor.BLACK));
    }
}
