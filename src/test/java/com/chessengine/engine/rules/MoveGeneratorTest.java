package com.chessengine.engine.rules;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.chessengine.engine.model.PieceColor.*;
import static com.chessengine.engine.model.PieceType.*;
import static org.junit.jupiter.api.Assertions.*;

class MoveGeneratorTest {
    private final MoveGenerator generator = new MoveGenerator();

    @Test
    void rookMovesAlongOpenRankAndFile() {
        assertMoves(board("d4", ROOK, WHITE), "d4",
                "a4 b4 c4 e4 f4 g4 h4 d1 d2 d3 d5 d6 d7 d8");
    }

    @Test
    void rookStopsAtFriendlyPiecesAndAfterCaptures() {
        Board board = board("d4", ROOK, WHITE, Map.of(
                square("b4"), new Piece(PAWN, WHITE),
                square("f4"), new Piece(PAWN, BLACK),
                square("d3"), new Piece(PAWN, WHITE),
                square("d6"), new Piece(PAWN, BLACK)));
        assertMoves(board, "d4", "c4 e4 f4 d5 d6");
    }

    @Test
    void bishopMovesAlongOpenDiagonals() {
        assertMoves(board("d4", BISHOP, WHITE), "d4",
                "a1 b2 c3 e5 f6 g7 h8 a7 b6 c5 e3 f2 g1");
    }

    @Test
    void bishopStopsAtOccupiedSquares() {
        Board board = board("d4", BISHOP, WHITE, Map.of(
                square("c3"), new Piece(PAWN, WHITE),
                square("f6"), new Piece(PAWN, BLACK),
                square("b6"), new Piece(PAWN, WHITE),
                square("f2"), new Piece(PAWN, BLACK)));
        assertMoves(board, "d4", "e5 f6 c5 e3 f2");
    }

    @Test
    void bishopDoesNotWrapAcrossEdges() {
        assertMoves(board("h1", BISHOP, WHITE), "h1", "g2 f3 e4 d5 c6 b7 a8");
    }

    @Test
    void queenCombinesRankFileAndDiagonalMoves() {
        assertMoves(board("d4", QUEEN, WHITE), "d4",
                "a4 b4 c4 e4 f4 g4 h4 d1 d2 d3 d5 d6 d7 d8 "
                        + "a1 b2 c3 e5 f6 g7 h8 a7 b6 c5 e3 f2 g1");
    }

    @Test
    void queenRespectsStraightAndDiagonalBlockers() {
        Board board = board("a1", QUEEN, WHITE, Map.of(
                square("a3"), new Piece(PAWN, WHITE),
                square("c1"), new Piece(PAWN, BLACK),
                square("c3"), new Piece(PAWN, BLACK)));
        assertMoves(board, "a1", "a2 b1 c1 b2 c3");
    }

    @Test
    void knightGeneratesAllEightLShapedMoves() {
        assertMoves(board("d4", KNIGHT, WHITE), "d4", "b3 b5 c2 c6 e2 e6 f3 f5");
    }

    @Test
    void knightJumpsOverPiecesButRespectsLandingSquares() {
        Board board = board("a1", KNIGHT, WHITE, Map.of(
                square("a2"), new Piece(PAWN, WHITE),
                square("b1"), new Piece(PAWN, WHITE),
                square("b2"), new Piece(PAWN, BLACK),
                square("b3"), new Piece(PAWN, WHITE),
                square("c2"), new Piece(ROOK, BLACK)));
        assertMoves(board, "a1", "c2");
    }

    @Test
    void kingMovesOnlyToAdjacentSquaresWithoutCastling() {
        assertMoves(board("e1", KING, WHITE), "e1", "d1 f1 d2 e2 f2");
        assertMoves(board("d4", KING, WHITE), "d4", "c3 c4 c5 d3 d5 e3 e4 e5");
        assertMoves(board("h8", KING, BLACK), "h8", "g7 g8 h7");
    }

    @Test
    void kingExcludesFriendlySquaresAndMayCaptureOtherPieces() {
        Board board = board("a1", KING, WHITE, Map.of(
                square("a2"), new Piece(PAWN, WHITE),
                square("b2"), new Piece(PAWN, BLACK)));
        assertMoves(board, "a1", "b1 b2");
    }

    @Test
    void kingMovesAreNotFilteredForSafety() {
        Board board = board("a1", KING, WHITE,
                Map.of(square("b8"), new Piece(ROOK, BLACK)));
        assertMoves(board, "a1", "a2 b1 b2");
    }

    @ParameterizedTest
    @EnumSource(PieceColor.class)
    void pawnAdvancesOneOrTwoSquaresFromStartingRank(PieceColor color) {
        String source = color == WHITE ? "d2" : "d7";
        assertMoves(board(source, PAWN, color), source, color == WHITE ? "d3 d4" : "d6 d5");
    }

    @ParameterizedTest
    @EnumSource(PieceColor.class)
    void pawnCannotJumpOverOrCaptureForwardBlocker(PieceColor color) {
        String source = color == WHITE ? "d2" : "d7";
        String ahead = color == WHITE ? "d3" : "d6";
        for (PieceColor blockerColor : PieceColor.values()) {
            Board board = board(source, PAWN, color,
                    Map.of(square(ahead), new Piece(ROOK, blockerColor)));
            assertMoves(board, source, "");
        }
    }

    @ParameterizedTest
    @EnumSource(PieceColor.class)
    void pawnCanAdvanceOnceWhenSecondSquareIsBlocked(PieceColor color) {
        String source = color == WHITE ? "d2" : "d7";
        String secondSquare = color == WHITE ? "d4" : "d5";
        Board board = board(source, PAWN, color,
                Map.of(square(secondSquare), new Piece(ROOK, BLACK)));
        assertMoves(board, source, color == WHITE ? "d3" : "d6");
    }

    @ParameterizedTest
    @EnumSource(PieceColor.class)
    void pawnCapturesOnlyForwardDiagonallyAndNeverMovesBackward(PieceColor color) {
        boolean white = color == WHITE;
        PieceColor opponent = white ? BLACK : WHITE;
        String source = white ? "d4" : "d5";
        Board board = board(source, PAWN, color, Map.of(
                square(white ? "c5" : "c4"), new Piece(ROOK, opponent),
                square(white ? "e5" : "e4"), new Piece(PAWN, color),
                square(white ? "c3" : "c6"), new Piece(ROOK, opponent),
                square(white ? "e3" : "e6"), new Piece(ROOK, opponent)));
        assertMoves(board, source, white ? "d5 c5" : "d4 c4");
    }

    @Test
    void pawnsDoNotCaptureEmptyDiagonalsOrPerformEnPassant() {
        Board board = board("e5", PAWN, WHITE,
                Map.of(square("d5"), new Piece(PAWN, BLACK)));
        assertMoves(board, "e5", "e6");
    }

    @Test
    void pawnMayCaptureOnEitherForwardDiagonal() {
        Board board = board("d4", PAWN, WHITE, Map.of(
                square("c5"), new Piece(ROOK, BLACK),
                square("e5"), new Piece(KNIGHT, BLACK)));
        assertMoves(board, "d4", "c5 d5 e5");
    }

    @Test
    void pawnsRespectEdgesAndGenerateFourPromotionChoices() {
        assertPromotionMoves(board("a7", PAWN, WHITE), "a7", "a8");
        assertPromotionMoves(board("h2", PAWN, BLACK), "h2", "h1");
        assertMoves(board("a8", PAWN, WHITE), "a8", "");
        assertMoves(board("h1", PAWN, BLACK), "h1", "");
        assertMoves(board("a1", PAWN, WHITE), "a1", "a2");
        assertMoves(board("h8", PAWN, BLACK), "h8", "h7");
    }

    private void assertPromotionMoves(Board board, String source, String target) {
        Position from = square(source);
        Position to = square(target);
        assertEquals(Set.of(new Move(from, to, QUEEN), new Move(from, to, ROOK),
                new Move(from, to, BISHOP), new Move(from, to, KNIGHT)),
                Set.copyOf(generator.generateMoves(board, from)));
    }

    @ParameterizedTest
    @EnumSource(PieceType.class)
    void neverCapturesOpponentKing(PieceType type) {
        // Use a destination each piece could otherwise capture, including a knight jump.
        String source = type == KNIGHT ? "d3" : "d4";
        String kingSquare = type == ROOK ? "d5" : "e5";
        Board board = board(source, type, WHITE,
                Map.of(square(kingSquare), new Piece(KING, BLACK)));
        List<Move> moves = generator.generateMoves(board, square(source));
        assertFalse(moves.stream().anyMatch(move -> move.destination().equals(square(kingSquare))));
        if (type == ROOK || type == BISHOP || type == QUEEN) {
            String beyondKing = type == ROOK ? "d6" : "f6";
            assertFalse(moves.stream().anyMatch(move -> move.destination().equals(square(beyondKing))));
        }
    }

    @Test
    void emptySourceReturnsNoMovesAndNullInputsAreRejected() {
        Board board = Board.fromPieces(Map.of());
        assertTrue(generator.generateMoves(board, square("a1")).isEmpty());
        assertThrows(NullPointerException.class, () -> generator.generateMoves(null, square("a1")));
        assertThrows(NullPointerException.class, () -> generator.generateMoves(board, null));
    }

    @ParameterizedTest
    @EnumSource(PieceType.class)
    void allSourcesStayWithinBoardAndProduceDistinctMoves(PieceType type) {
        for (PieceColor color : PieceColor.values()) {
            for (int file = 0; file < 8; file++) {
                for (int rank = 0; rank < 8; rank++) {
                    Position source = new Position(file, rank);
                    Board board = Board.fromPieces(Map.of(source, new Piece(type, color)));
                    List<Move> moves = generator.generateMoves(board, source);
                    assertEquals(moves.size(), new HashSet<>(moves).size());
                    for (Move move : moves) {
                        assertEquals(source, move.source());
                        assertNotEquals(source, move.destination());
                        assertTrue(move.destination().file() >= 0 && move.destination().file() < 8);
                        assertTrue(move.destination().rank() >= 0 && move.destination().rank() < 8);
                    }
                }
            }
        }
    }

    @Test
    void generationPreservesEverySquareAndResultsCannotBeModified() {
        Board board = board("d4", QUEEN, WHITE, Map.of(
                square("d6"), new Piece(ROOK, BLACK),
                square("b4"), new Piece(BISHOP, WHITE),
                square("f6"), new Piece(KING, BLACK),
                square("b1"), new Piece(KNIGHT, WHITE)));
        Map<Position, Piece> before = new HashMap<>();
        for (int file = 0; file < 8; file++) {
            for (int rank = 0; rank < 8; rank++) {
                Position position = new Position(file, rank);
                board.pieceAt(position).ifPresent(piece -> before.put(position, piece));
            }
        }
        List<Move> knightMoves = generator.generateMoves(board, square("b1"));
        assertThrows(UnsupportedOperationException.class, knightMoves::clear);
        for (Position position : before.keySet()) {
            generator.generateMoves(board, position);
        }
        for (int file = 0; file < 8; file++) {
            for (int rank = 0; rank < 8; rank++) {
                Position position = new Position(file, rank);
                assertEquals(before.get(position), board.pieceAt(position).orElse(null));
            }
        }
        assertEquals(knightMoves, generator.generateMoves(board, square("b1")));
    }

    private void assertMoves(Board board, String source, String expectedSquares) {
        Position position = square(source);
        Set<Move> expected = expectedSquares.isBlank() ? Set.of()
                : java.util.Arrays.stream(expectedSquares.split(" "))
                .map(destination -> new Move(position, square(destination)))
                .collect(Collectors.toSet());
        List<Move> actual = generator.generateMoves(board, position);
        assertEquals(expected, new HashSet<>(actual));
        assertEquals(expected.size(), actual.size(), "Duplicate moves");
    }

    private static Board board(String source, PieceType type, PieceColor color) {
        return board(source, type, color, Map.of());
    }

    private static Board board(String source, PieceType type, PieceColor color,
                               Map<Position, Piece> others) {
        Map<Position, Piece> pieces = new HashMap<>(others);
        pieces.put(square(source), new Piece(type, color));
        return Board.fromPieces(pieces);
    }

    private static Position square(String notation) {
        return new Position(notation.charAt(0) - 'a', notation.charAt(1) - '1');
    }
}
