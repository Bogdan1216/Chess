package com.chessengine.game;

import com.chessengine.engine.model.*;
import com.chessengine.engine.rules.LegalMoveGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static com.chessengine.ChessPositions.*;
import static com.chessengine.engine.model.PieceColor.*;
import static org.junit.jupiter.api.Assertions.*;

class PromotionTest {
    private final MoveExecutor executor = new MoveExecutor();

    @ParameterizedTest
    @EnumSource(value = PieceType.class, names = {"QUEEN", "ROOK", "BISHOP", "KNIGHT"})
    void promotesBothColorsWithQuietMovesAndCaptures(PieceType type) {
        for (PieceColor color : PieceColor.values()) {
            String pawn = color == WHITE ? "wPa7" : "bPa2";
            String source = color == WHITE ? "a7" : "a2";
            for (boolean capture : new boolean[]{false, true}) {
                String target = (capture ? "b" : "a") + (color == WHITE ? "8" : "1");
                GameState state = new GameState(capture
                        ? board("wKe1", "bKe8", pawn, color == WHITE ? "bRb8" : "wRb1")
                        : board("wKe1", "bKe8", pawn), color);
                PositionKey before = state.positionKey();
                Move promotion = new Move(square(source), square(target), type);
                List<Move> moves = new LegalMoveGenerator().generateMoves(state.board(), color);
                assertEquals(4, moves.stream().filter(move -> move.destination().equals(square(target))).count());
                GameState result = executor.applyMove(state, promotion);
                assertEquals(new Piece(type, color), result.board().pieceAt(square(target)).orElseThrow());
                assertTrue(result.board().pieceAt(square(source)).isEmpty());
                assertEquals(0, result.halfmoveClock());
                assertEquals(before, state.positionKey());
            }
        }
    }

    @Test
    void rejectsMissingChoiceInvalidTypesAndMetadataOnOrdinaryMoves() {
        GameState state = new GameState(board("wKe1", "bKe8", "wPa7"), WHITE);
        assertThrows(IllegalArgumentException.class, () -> executor.applyMove(state, move("a7", "a8")));
        for (PieceType type : List.of(PieceType.KING, PieceType.PAWN)) {
            assertThrows(IllegalArgumentException.class, () -> new Move(square("a7"), square("a8"), type));
        }
        assertThrows(IllegalArgumentException.class, () -> executor.applyMove(GameState.initial(),
                new Move(square("e2"), square("e4"), PieceType.QUEEN)));
        assertThrows(IllegalArgumentException.class, () -> executor.applyMove(GameState.initial(),
                new Move(square("b1"), square("c3"), PieceType.QUEEN)));
    }
}
