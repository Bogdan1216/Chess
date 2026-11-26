package com.chessengine.engine.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MoveTest {
    @Test
    void promotionIsPartOfValueEqualityAndOnlyFourTypesAreAccepted() {
        Position from = new Position(0, 6);
        Position to = new Position(0, 7);
        assertNotEquals(new Move(from, to, PieceType.QUEEN), new Move(from, to, PieceType.KNIGHT));
        assertNotEquals(new Move(from, to), new Move(from, to, PieceType.QUEEN));
        assertEquals(new Move(from, to, PieceType.QUEEN), new Move(from, to, PieceType.QUEEN));
        assertThrows(IllegalArgumentException.class, () -> new Move(from, to, PieceType.KING));
        assertThrows(IllegalArgumentException.class, () -> new Move(from, to, PieceType.PAWN));
        assertThrows(NullPointerException.class, () -> new Move(from, to, (PieceType) null));
        assertThrows(NullPointerException.class, () -> new Move(from, to, (java.util.Optional<PieceType>) null));
    }

    @Test
    void rejectsMissingOrIdenticalPositions() {
        Position a1 = new Position(0, 0);
        assertThrows(NullPointerException.class, () -> new Move(null, a1));
        assertThrows(NullPointerException.class, () -> new Move(a1, null));
        assertThrows(IllegalArgumentException.class, () -> new Move(a1, new Position(0, 0)));
    }

    @Test
    void equalityUsesSourceAndDestination() {
        Position a1 = new Position(0, 0);
        Position a2 = new Position(0, 1);
        Move move = new Move(a1, a2);
        assertEquals(move, new Move(a1, a2));
        assertEquals(move.hashCode(), new Move(a1, a2).hashCode());
        assertNotEquals(move, new Move(a2, a1));
        assertNotEquals(move, new Move(a1, new Position(0, 2)));
    }
}
