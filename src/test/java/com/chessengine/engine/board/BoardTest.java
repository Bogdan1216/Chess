package com.chessengine.engine.board;

import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class BoardTest {
    @Test
    void startsWith32Pieces16PerPlayerAndTwoKings() {
        Board board = Board.initialPosition();
        List<Piece> pieces = IntStream.range(0, 64)
                .mapToObj(square -> new Position(square % 8, square / 8))
                .flatMap(position -> board.pieceAt(position).stream())
                .toList();

        assertEquals(32, pieces.size());
        for (PieceColor color : PieceColor.values()) {
            assertEquals(16, pieces.stream().filter(piece -> piece.color() == color).count());
        }
        assertEquals(2, pieces.stream().filter(piece -> piece.type() == PieceType.KING).count());
    }

    @Test
    void placesBackRanksIncludingKingsOnEFilesAndQueensOnDFiles() {
        Board board = Board.initialPosition();
        List<PieceType> expected = List.of(
                PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP, PieceType.QUEEN,
                PieceType.KING, PieceType.BISHOP, PieceType.KNIGHT, PieceType.ROOK);

        for (int file = 0; file < 8; file++) {
            assertPiece(board, file, 0, expected.get(file), PieceColor.WHITE);
            assertPiece(board, file, 7, expected.get(file), PieceColor.BLACK);
        }
    }

    @Test
    void placesPawnsOnSecondAndSeventhRanks() {
        Board board = Board.initialPosition();
        for (int file = 0; file < 8; file++) {
            assertPiece(board, file, 1, PieceType.PAWN, PieceColor.WHITE);
            assertPiece(board, file, 6, PieceType.PAWN, PieceColor.BLACK);
        }
    }

    @Test
    void leavesMiddleRanksEmpty() {
        Board board = Board.initialPosition();
        for (int file = 0; file < 8; file++) {
            for (int rank = 2; rank <= 5; rank++) {
                assertTrue(board.pieceAt(new Position(file, rank)).isEmpty());
            }
        }
    }

    @Test
    void rejectsNullPosition() {
        assertThrows(NullPointerException.class, () -> Board.initialPosition().pieceAt(null));
    }

    @Test
    void lookupReturnsImmutableValuesWithoutChangingEitherBoard() {
        Board first = Board.initialPosition();
        Board second = Board.initialPosition();
        Position a1 = new Position(0, 0);
        Piece original = first.pieceAt(a1).orElseThrow();

        // Transforming the returned Optional creates a separate value, not a board update.
        Piece replacement = first.pieceAt(a1)
                .map(piece -> new Piece(PieceType.QUEEN, piece.color())).orElseThrow();

        assertNotSame(first, second);
        assertNotEquals(original, replacement);
        assertEquals(original, first.pieceAt(a1).orElseThrow());
        assertEquals(original, second.pieceAt(a1).orElseThrow());
        for (int file = 0; file < 8; file++) {
            for (int rank = 0; rank < 8; rank++) {
                Position position = new Position(file, rank);
                assertEquals(first.pieceAt(position), second.pieceAt(position));
            }
        }
    }

    private static void assertPiece(Board board, int file, int rank,
                                    PieceType type, PieceColor color) {
        Position position = new Position(file, rank);
        assertEquals(new Piece(type, color), board.pieceAt(position).orElseThrow(),
                "Unexpected piece at " + position);
    }
}
