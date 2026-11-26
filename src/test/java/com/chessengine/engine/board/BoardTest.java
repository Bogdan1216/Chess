package com.chessengine.engine.board;

import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class BoardTest {
    @Test
    void boardTransformationRejectsNullMoveAndEmptySource() {
        Board board = Board.initialPosition();
        assertThrows(NullPointerException.class, () -> board.withPieceMoved(null));
        assertThrows(IllegalArgumentException.class, () -> board.withPieceMoved(
                new Move(new Position(0, 2), new Position(0, 3))));
    }

    @Test
    void customBoardCopiesPlacementsAndLeavesOtherSquaresEmpty() {
        Position a1 = new Position(0, 0);
        Piece rook = new Piece(PieceType.ROOK, PieceColor.WHITE);
        Map<Position, Piece> placements = new HashMap<>();
        placements.put(a1, rook);
        Board first = Board.fromPieces(placements);
        Board second = Board.fromPieces(placements);
        placements.clear();
        placements.put(a1, new Piece(PieceType.QUEEN, PieceColor.BLACK));

        assertEquals(rook, first.pieceAt(a1).orElseThrow());
        assertEquals(rook, second.pieceAt(a1).orElseThrow());
        assertTrue(first.pieceAt(new Position(1, 0)).isEmpty());
        assertTrue(Board.fromPieces(Map.of()).pieceAt(a1).isEmpty());
    }

    @Test
    void customBoardRejectsNullPlacementsKeysAndValues() {
        assertThrows(NullPointerException.class, () -> Board.fromPieces(null));
        Map<Position, Piece> placements = new HashMap<>();
        placements.put(null, new Piece(PieceType.ROOK, PieceColor.WHITE));
        assertThrows(NullPointerException.class, () -> Board.fromPieces(placements));
        placements.clear();
        placements.put(new Position(0, 0), null);
        assertThrows(NullPointerException.class, () -> Board.fromPieces(placements));
    }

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
