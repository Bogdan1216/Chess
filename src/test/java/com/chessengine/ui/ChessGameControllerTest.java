package com.chessengine.ui;

import com.chessengine.engine.model.*;
import com.chessengine.engine.rules.LegalMoveGenerator;
import com.chessengine.game.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.chessengine.ChessPositions.*;
import static com.chessengine.engine.model.PieceColor.*;
import static org.junit.jupiter.api.Assertions.*;

class ChessGameControllerTest {
    @Test
    void startsWithStandardPositionAndOnlyActivePlayersPiecesCanBeSelected() {
        ChessGameController controller = new ChessGameController();
        assertEquals("White to move", controller.statusText());
        assertEquals(GameState.initial().positionKey(), controller.state().positionKey());
        GameState original = controller.state();
        controller.clickSquare(square("e4"));
        controller.clickSquare(square("e7"));
        assertTrue(controller.selectedSquare().isEmpty());
        controller.clickSquare(square("e2"));
        assertEquals(square("e2"), controller.selectedSquare().orElseThrow());
        assertSame(original, controller.state());
    }

    @Test
    void selectionChangesAndCanBeCancelledWithoutChangingPosition() {
        ChessGameController controller = new ChessGameController();
        GameState original = controller.state();
        controller.clickSquare(square("e2"));
        controller.clickSquare(square("b1"));
        assertEquals(square("b1"), controller.selectedSquare().orElseThrow());
        controller.clickSquare(square("b1"));
        assertTrue(controller.selectedSquare().isEmpty());
        assertTrue(controller.selectedMoves().isEmpty());
        assertSame(original, controller.state());
    }

    @Test
    void legalHighlightsComeFromEngineAndInvalidDestinationDoesNotMove() {
        ChessGameController controller = new ChessGameController();
        controller.clickSquare(square("e2"));
        GameState original = controller.state();
        List<Move> expected = new LegalMoveGenerator().generateMoves(original.board(), WHITE,
                        original.castlingRights(), original.enPassantTarget()).stream()
                .filter(move -> move.source().equals(square("e2"))).toList();
        assertEquals(expected, controller.selectedMoves());
        assertThrows(UnsupportedOperationException.class, () -> controller.selectedMoves().clear());
        controller.clickSquare(square("e5"));
        assertSame(original, controller.state());
        assertEquals(square("e2"), controller.selectedSquare().orElseThrow());
    }

    @Test
    void ordinaryMovesAndCapturesUpdateStateTurnsAndClearSelection() {
        ChessGameController controller = new ChessGameController();
        GameState initial = controller.state();
        play(controller, "e2", "e4");
        assertEquals("Black to move", controller.statusText());
        assertTrue(controller.selectedSquare().isEmpty());
        assertTrue(controller.selectedMoves().isEmpty());
        play(controller, "d7", "d5");
        play(controller, "e4", "d5");
        assertEquals(new Piece(PieceType.PAWN, WHITE), controller.state().board().pieceAt(square("d5")).orElseThrow());
        assertTrue(controller.state().board().pieceAt(square("e4")).isEmpty());
        assertTrue(initial.board().pieceAt(square("e2")).isPresent());
        controller.clickSquare(square("d5"));
        assertTrue(controller.selectedSquare().isEmpty());
    }

    @Test
    void pinnedMovesAreNeverHighlighted() {
        ChessGameController controller = new ChessGameController(
                new GameState(board("wKe1", "wRe2", "bKa8", "bRe8"), WHITE));
        controller.clickSquare(square("e2"));
        assertFalse(controller.selectedMoves().contains(move("e2", "d2")));
        GameState original = controller.state();
        controller.clickSquare(square("d2"));
        assertSame(original, controller.state());
    }

    @ParameterizedTest
    @EnumSource(value = PieceType.class, names = {"QUEEN", "ROOK", "BISHOP", "KNIGHT"})
    void promotionIsPendingUntilExplicitChoiceAndCancellationPreservesState(PieceType type) {
        ChessGameController controller = new ChessGameController(new GameState(board("wKe1", "bKe8", "wPa7"), WHITE));
        GameState original = controller.state();
        play(controller, "a7", "a8");
        assertSame(original, controller.state());
        assertEquals(Set.of(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT),
                Set.copyOf(controller.promotionChoices()));
        controller.cancelPromotion();
        assertSame(original, controller.state());
        assertTrue(controller.promotionChoices().isEmpty());
        controller.clickSquare(square("a8"));
        controller.choosePromotion(type);
        assertEquals(new Piece(type, WHITE), controller.state().board().pieceAt(square("a8")).orElseThrow());
        assertEquals(BLACK, controller.state().activePlayer());
        assertTrue(controller.selectedSquare().isEmpty());
        assertTrue(controller.promotionChoices().isEmpty());
    }

    @Test
    void castlingAndEnPassantUseStateMetadataThroughNormalClicks() {
        ChessGameController castling = new ChessGameController(new GameState(board("wKe1", "wRh1", "bKa8"),
                WHITE, CastlingRights.all(), Optional.empty(), 0));
        play(castling, "e1", "g1");
        assertEquals(PieceType.KING, castling.state().board().pieceAt(square("g1")).orElseThrow().type());
        assertEquals(PieceType.ROOK, castling.state().board().pieceAt(square("f1")).orElseThrow().type());
        ChessGameController enPassant = new ChessGameController(new GameState(board("wKe1", "bKe8", "wPe5", "bPd7"), BLACK));
        play(enPassant, "d7", "d5");
        play(enPassant, "e5", "d6");
        assertTrue(enPassant.state().board().pieceAt(square("d5")).isEmpty());
        assertEquals(WHITE, enPassant.state().board().pieceAt(square("d6")).orElseThrow().color());
    }

    @Test
    void checkmateStopsClicksAndNewGameRestoresAllState() {
        ChessGameController controller = new ChessGameController();
        play(controller, "f2", "f3");
        play(controller, "e7", "e5");
        play(controller, "g2", "g4");
        play(controller, "d8", "h4");
        assertEquals("Checkmate — Black wins", controller.statusText());
        GameState mate = controller.state();
        play(controller, "a2", "a3");
        assertSame(mate, controller.state());
        assertTrue(controller.selectedSquare().isEmpty());
        controller.newGame();
        assertEquals(GameState.initial().positionKey(), controller.state().positionKey());
        assertEquals("White to move", controller.statusText());
        assertEquals(0, controller.state().halfmoveClock());
        assertEquals(1, controller.state().currentPositionOccurrences());
        assertTrue(controller.availableDrawClaims().isEmpty());
        assertTrue(controller.selectedMoves().isEmpty());
    }

    @Test
    void newGameAlsoClearsAnUnfinishedPromotion() {
        ChessGameController controller = new ChessGameController(new GameState(board("wKe1", "bKe8", "wPa7"), WHITE));
        play(controller, "a7", "a8");
        controller.newGame();
        assertTrue(controller.promotionChoices().isEmpty());
        assertTrue(controller.selectedSquare().isEmpty());
        assertEquals(GameState.initial().positionKey(), controller.state().positionKey());
    }

    @Test
    void drawClaimsAreOfferedWithoutAutomaticAcceptanceAndResultStopsPlay() {
        ChessGameController controller = new ChessGameController();
        for (int cycle = 0; cycle < 2; cycle++) {
            play(controller, "g1", "f3");
            play(controller, "g8", "f6");
            play(controller, "f3", "g1");
            play(controller, "f6", "g8");
        }
        assertEquals(Set.of(DrawClaim.THREEFOLD_REPETITION), controller.availableDrawClaims());
        assertFalse(controller.status().isFinished());
        controller.claimDraw(DrawClaim.THREEFOLD_REPETITION);
        assertEquals("Draw — Threefold repetition claimed", controller.statusText());
        GameState drawn = controller.state();
        play(controller, "e2", "e4");
        assertSame(drawn, controller.state());
        controller.newGame();
        assertTrue(controller.availableDrawClaims().isEmpty());
    }

    @Test
    void statusUsesEngineForCheckStalemateAndAutomaticDraws() {
        assertEquals("White is in check", new ChessGameController(
                new GameState(board("wKe1", "bKa8", "bRe8"), WHITE)).statusText());
        assertEquals("Draw — Stalemate", new ChessGameController(
                new GameState(board("bKa8", "wKc6", "wQb6"), BLACK)).statusText());
        assertEquals("Draw — Dead position", new ChessGameController(
                new GameState(board("wKe1", "bKe8"), WHITE)).statusText());
    }

    private static void play(ChessGameController controller, String source, String destination) {
        controller.clickSquare(square(source));
        controller.clickSquare(square(destination));
    }
}
