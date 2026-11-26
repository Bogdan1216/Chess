package com.chessengine.engine.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class PositionTest {
    @ParameterizedTest
    @CsvSource({"-1,0", "8,0", "0,-1", "0,8", "-2147483648,0", "0,2147483647"})
    void rejectsCoordinatesOutsideBoard(int file, int rank) {
        assertThrows(IllegalArgumentException.class, () -> new Position(file, rank));
    }

    @Test
    void acceptsEveryBoardSquare() {
        for (int file = 0; file < 8; file++) {
            for (int rank = 0; rank < 8; rank++) {
                Position position = new Position(file, rank);
                assertEquals(file, position.file());
                assertEquals(rank, position.rank());
            }
        }
    }

    @Test
    void equalityUsesBothCoordinates() {
        Position position = new Position(3, 4);
        assertEquals(position, new Position(3, 4));
        assertEquals(position.hashCode(), new Position(3, 4).hashCode());
        assertNotEquals(position, new Position(4, 4));
        assertNotEquals(position, new Position(3, 3));
    }
}
