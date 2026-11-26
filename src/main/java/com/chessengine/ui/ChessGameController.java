package com.chessengine.ui;

import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;
import com.chessengine.engine.rules.LegalMoveGenerator;
import com.chessengine.game.DrawClaim;
import com.chessengine.game.DrawClaimService;
import com.chessengine.game.GameState;
import com.chessengine.game.GameStatus;
import com.chessengine.game.GameStatusEvaluator;
import com.chessengine.game.MoveExecutor;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Toolkit-free interaction state; all chess decisions are delegated to the engine. */
public final class ChessGameController {
    private final LegalMoveGenerator moveGenerator = new LegalMoveGenerator();
    private final MoveExecutor executor = new MoveExecutor();
    private final GameStatusEvaluator evaluator = new GameStatusEvaluator();
    private final DrawClaimService drawClaims = new DrawClaimService();
    private GameState state;
    private Position selected;
    private List<Move> pendingPromotions = List.of();

    public ChessGameController() {
        this(GameState.initial());
    }

    ChessGameController(GameState state) {
        this.state = Objects.requireNonNull(state, "state must not be null");
    }

    public GameState state() {
        return state;
    }

    public Optional<Position> selectedSquare() {
        return Optional.ofNullable(selected);
    }

    public List<Move> selectedMoves() {
        if (selected == null || status().isFinished()) {
            return List.of();
        }
        return moveGenerator.generateMoves(state.board(), state.activePlayer(),
                        state.castlingRights(), state.enPassantTarget()).stream()
                .filter(move -> move.source().equals(selected)).toList();
    }

    public void clickSquare(Position square) {
        Objects.requireNonNull(square, "square must not be null");
        if (status().isFinished() || !pendingPromotions.isEmpty()) {
            return;
        }
        if (square.equals(selected)) {
            clearSelection();
            return;
        }
        List<Move> matching = selectedMoves().stream()
                .filter(move -> move.destination().equals(square)).toList();
        if (!matching.isEmpty()) {
            if (matching.getFirst().promotion().isPresent()) {
                pendingPromotions = matching;
            } else {
                execute(matching.getFirst());
            }
            return;
        }
        if (state.board().pieceAt(square).filter(piece -> piece.color() == state.activePlayer()).isPresent()) {
            selected = square;
        }
    }

    public List<PieceType> promotionChoices() {
        return pendingPromotions.stream().map(move -> move.promotion().orElseThrow()).toList();
    }

    public void choosePromotion(PieceType type) {
        Objects.requireNonNull(type, "type must not be null");
        Move move = pendingPromotions.stream().filter(candidate -> candidate.promotion().orElseThrow() == type)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("No pending promotion for " + type));
        execute(move);
    }

    public void cancelPromotion() {
        pendingPromotions = List.of();
    }

    public Set<DrawClaim> availableDrawClaims() {
        return evaluator.availableDrawClaims(state);
    }

    public void claimDraw(DrawClaim claim) {
        state = drawClaims.claimDraw(state, claim);
        clearSelection();
    }

    public void newGame() {
        state = GameState.initial();
        clearSelection();
    }

    public GameStatus status() {
        return evaluator.evaluate(state);
    }

    public String statusText() {
        return switch (status()) {
            case IN_PROGRESS -> playerName(state.activePlayer()) + " to move";
            case CHECK -> playerName(state.activePlayer()) + " is in check";
            case CHECKMATE -> "Checkmate — " + playerName(evaluator.winner(state).orElseThrow()) + " wins";
            case STALEMATE -> "Draw — Stalemate";
            case DRAW_DEAD_POSITION -> "Draw — Dead position";
            case DRAW_FIVEFOLD_REPETITION -> "Draw — Fivefold repetition";
            case DRAW_SEVENTY_FIVE_MOVE -> "Draw — Seventy-five-move rule";
            case DRAW_FIFTY_MOVE_CLAIM -> "Draw — Fifty-move rule claimed";
            case DRAW_THREEFOLD_REPETITION_CLAIM -> "Draw — Threefold repetition claimed";
        };
    }

    private String playerName(PieceColor color) {
        return color == PieceColor.WHITE ? "White" : "Black";
    }

    private void execute(Move move) {
        state = executor.applyMove(state, move);
        clearSelection();
    }

    private void clearSelection() {
        selected = null;
        pendingPromotions = List.of();
    }
}
