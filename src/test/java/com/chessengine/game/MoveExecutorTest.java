package com.chessengine.game;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashMap;
import java.util.Map;

import static com.chessengine.engine.model.PieceColor.*;
import static com.chessengine.engine.model.PieceType.*;
import static org.junit.jupiter.api.Assertions.*;

class MoveExecutorTest {
    private final MoveExecutor executor = new MoveExecutor();

    @Test
    void consecutivePawnAndKnightMovesAlternateTurnsAndPreserveEarlierStates() {
        GameState initial = GameState.initial();
        Map<Position, Piece> original = snapshot(initial.board());
        GameState afterWhite = executor.applyMove(initial, move("e2", "e4"));
        Map<Position, Piece> whitePosition = snapshot(afterWhite.board());
        GameState afterBlack = executor.applyMove(afterWhite, move("e7", "e5"));
        Map<Position, Piece> blackPosition = snapshot(afterBlack.board());
        GameState afterKnight = executor.applyMove(afterBlack, move("g1", "f3"));

        assertNotSame(initial, afterWhite);
        assertNotSame(initial.board(), afterWhite.board());
        assertNotSame(afterWhite, afterBlack);
        assertNotSame(afterBlack, afterKnight);
        assertEquals(BLACK, afterWhite.activePlayer());
        assertEquals(WHITE, afterBlack.activePlayer());
        assertEquals(BLACK, afterKnight.activePlayer());
        assertEquals(WHITE, initial.activePlayer());
        assertTrue(afterKnight.board().pieceAt(square("e2")).isEmpty());
        assertTrue(afterKnight.board().pieceAt(square("e7")).isEmpty());
        assertTrue(afterKnight.board().pieceAt(square("g1")).isEmpty());
        assertPiece(afterKnight, "e4", PAWN, WHITE);
        assertPiece(afterKnight, "e5", PAWN, BLACK);
        assertPiece(afterKnight, "f3", KNIGHT, WHITE);
        assertEquals(32, snapshot(afterKnight.board()).size());
        assertEquals(original, snapshot(initial.board()));
        assertEquals(whitePosition, snapshot(afterWhite.board()));
        assertEquals(blackPosition, snapshot(afterBlack.board()));
    }

    @ParameterizedTest
    @EnumSource(PieceColor.class)
    void captureReplacesOpponentAndPreservesOriginalBoard(PieceColor activePlayer) {
        PieceColor opponent = activePlayer == WHITE ? BLACK : WHITE;
        GameState state = new GameState(Board.fromPieces(Map.of(
                square("a1"), new Piece(ROOK, activePlayer),
                square("a4"), new Piece(BISHOP, opponent),
                square("h1"), new Piece(KING, activePlayer),
                square("h8"), new Piece(KING, opponent))), activePlayer);
        Map<Position, Piece> before = snapshot(state.board());

        GameState result = executor.applyMove(state, move("a1", "a4"));

        assertTrue(result.board().pieceAt(square("a1")).isEmpty());
        assertPiece(result, "a4", ROOK, activePlayer);
        assertPiece(result, "h8", KING, opponent);
        assertEquals(3, snapshot(result.board()).size());
        assertEquals(opponent, result.activePlayer());
        assertEquals(before, snapshot(state.board()));
        assertEquals(activePlayer, state.activePlayer());
    }

    @Test
    void separateMovesFromSameStateProduceIndependentBranches() {
        GameState initial = GameState.initial();
        GameState kingPawn = executor.applyMove(initial, move("e2", "e4"));
        Map<Position, Piece> kingPawnPosition = snapshot(kingPawn.board());
        GameState queenPawn = executor.applyMove(initial, move("d2", "d4"));
        GameState reply = executor.applyMove(queenPawn, move("d7", "d5"));

        assertNotSame(kingPawn.board(), queenPawn.board());
        assertEquals(kingPawnPosition, snapshot(kingPawn.board()));
        assertPiece(kingPawn, "d2", PAWN, WHITE);
        assertPiece(queenPawn, "e2", PAWN, WHITE);
        assertPiece(queenPawn, "d7", PAWN, BLACK);
        assertPiece(reply, "d5", PAWN, BLACK);
        assertEquals(BLACK, queenPawn.activePlayer());
        assertEquals(WHITE, reply.activePlayer());
    }

    @ParameterizedTest
    @CsvSource({
            "e3,e4,Source square is empty",
            "e7,e5,Piece does not belong to the active player",
            "a1,a3,Move is not pseudo-legal",
            "b1,d2,Move is not pseudo-legal",
            "e2,e5,Move is not pseudo-legal",
            "b1,b3,Move is not pseudo-legal"
    })
    void rejectsInvalidMovesWithoutChangingState(String source, String destination, String reason) {
        assertRejected(GameState.initial(), move(source, destination), IllegalArgumentException.class, reason);
    }

    @Test
    void rejectsKingCaptureWithoutChangingState() {
        GameState state = new GameState(Board.fromPieces(Map.of(
                square("a1"), new Piece(ROOK, WHITE),
                square("h1"), new Piece(KING, WHITE),
                square("a8"), new Piece(KING, BLACK))), WHITE);
        assertRejected(state, move("a1", "a8"), IllegalArgumentException.class, "Move is not pseudo-legal");
    }

    @ParameterizedTest
    @CsvSource({"WHITE,a7,a8", "WHITE,a7,b8", "BLACK,h2,h1", "BLACK,h2,g1"})
    void rejectsMissingChoiceForForwardAndCapturePromotions(PieceColor color, String source, String destination) {
        PieceColor opponent = color == WHITE ? BLACK : WHITE;
        Map<Position, Piece> pieces = new HashMap<>();
        pieces.put(square("e1"), new Piece(KING, WHITE));
        pieces.put(square("e8"), new Piece(KING, BLACK));
        pieces.put(square(source), new Piece(PAWN, color));
        if (square(source).file() != square(destination).file()) {
            pieces.put(square(destination), new Piece(ROOK, opponent));
        }
        GameState state = new GameState(Board.fromPieces(pieces), color);
        assertRejected(state, move(source, destination), IllegalArgumentException.class,
                "Promotion choice is required");
    }

    @Test
    void rejectsNullInputs() {
        assertThrows(NullPointerException.class, () -> executor.applyMove(null, move("e2", "e4")));
        assertRejected(GameState.initial(), null, NullPointerException.class, "move must not be null");
    }

    @Test
    void rejectsPseudoLegalMoveWhenKingIsExposed() {
        GameState state = new GameState(Board.fromPieces(Map.of(
                square("e1"), new Piece(KING, WHITE),
                square("e2"), new Piece(ROOK, WHITE),
                square("e8"), new Piece(ROOK, BLACK),
                square("a8"), new Piece(KING, BLACK))), WHITE);
        assertRejected(state, move("e2", "d2"), IllegalArgumentException.class,
                "Move leaves the king in check");
    }

    private <T extends Throwable> void assertRejected(GameState state, Move move,
                                                     Class<T> exceptionType, String reason) {
        Board board = state.board();
        PieceColor activePlayer = state.activePlayer();
        Map<Position, Piece> before = snapshot(board);
        T error = assertThrows(exceptionType, () -> executor.applyMove(state, move));
        assertEquals(reason, error.getMessage());
        assertSame(board, state.board());
        assertEquals(activePlayer, state.activePlayer());
        assertEquals(before, snapshot(state.board()));
    }

    private static Map<Position, Piece> snapshot(Board board) {
        Map<Position, Piece> pieces = new HashMap<>();
        for (int file = 0; file < 8; file++) {
            for (int rank = 0; rank < 8; rank++) {
                Position position = new Position(file, rank);
                board.pieceAt(position).ifPresent(piece -> pieces.put(position, piece));
            }
        }
        return pieces;
    }

    private static void assertPiece(GameState state, String square, PieceType type, PieceColor color) {
        assertEquals(new Piece(type, color), state.board().pieceAt(square(square)).orElseThrow());
    }

    private static Move move(String source, String destination) {
        return new Move(square(source), square(destination));
    }

    private static Position square(String notation) {
        return new Position(notation.charAt(0) - 'a', notation.charAt(1) - '1');
    }
}
