package com.chessengine.ui;

import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.Position;
import com.chessengine.game.GameState;
import javafx.css.PseudoClass;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

import java.util.Optional;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/** Renders engine state; the button grid contains no independent gameplay state. */
public final class ChessBoardView extends Region {
    private static final int BOARD_SIZE = 8;
    private static final double COORDINATE_GUTTER = 24;
    private static final double PIECE_SCALE = 0.66;
    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");
    private static final PseudoClass CAPTURE = PseudoClass.getPseudoClass("capture");
    private final Button[][] squares = new Button[BOARD_SIZE][BOARD_SIZE];
    private final Text[][] pieces = new Text[BOARD_SIZE][BOARD_SIZE];
    private final Circle[][] destinations = new Circle[BOARD_SIZE][BOARD_SIZE];
    private final Label[] files = new Label[BOARD_SIZE];
    private final Label[] ranks = new Label[BOARD_SIZE];

    public ChessBoardView(Consumer<Position> onSquareClicked) {
        Objects.requireNonNull(onSquareClicked, "onSquareClicked must not be null");
        getStyleClass().add("chess-board");
        setMinSize(0, 0);
        setPrefSize(624, 624);
        for (int file = 0; file < BOARD_SIZE; file++) {
            files[file] = coordinateLabel(String.valueOf((char) ('a' + file)));
            ranks[file] = coordinateLabel(String.valueOf(file + 1));
            getChildren().addAll(files[file], ranks[file]);
            for (int rank = 0; rank < BOARD_SIZE; rank++) {
                Position position = new Position(file, rank);
                Text piece = new Text();
                piece.getStyleClass().add("piece");
                Circle dot = new Circle(5);
                dot.getStyleClass().add("destination-dot");
                StackPane graphic = new StackPane(piece, dot);
                graphic.setMouseTransparent(true);
                Button square = new Button();
                square.setGraphic(graphic);
                square.getStyleClass().addAll("square", (file + rank) % 2 == 0 ? "dark-square" : "light-square");
                square.setMinSize(0, 0);
                square.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
                square.setOnAction(event -> onSquareClicked.accept(position));
                squares[file][rank] = square;
                pieces[file][rank] = piece;
                destinations[file][rank] = dot;
                getChildren().add(square);
            }
        }
    }

    public void render(GameState state, Optional<Position> selected, Set<Position> legalDestinations,
                       boolean interactionDisabled) {
        for (int file = 0; file < BOARD_SIZE; file++) {
            for (int rank = 0; rank < BOARD_SIZE; rank++) {
                Position position = new Position(file, rank);
                Piece piece = state.board().pieceAt(position).orElse(null);
                Button square = squares[file][rank];
                Text symbol = pieces[file][rank];
                symbol.setText(piece == null ? "" : symbolFor(piece));
                symbol.getStyleClass().removeAll("white-piece", "black-piece");
                if (piece != null) {
                    symbol.getStyleClass().add(piece.color() == PieceColor.WHITE ? "white-piece" : "black-piece");
                }
                boolean destination = legalDestinations.contains(position);
                boolean isSelected = selected.filter(position::equals).isPresent();
                square.pseudoClassStateChanged(SELECTED, isSelected);
                square.pseudoClassStateChanged(CAPTURE, destination && piece != null);
                destinations[file][rank].setVisible(destination && piece == null);
                square.setDisable(interactionDisabled);
                String name = "" + (char) ('a' + file) + (rank + 1);
                square.setAccessibleText(name + (piece == null ? ", empty" : ", " + piece.color() + " " + piece.type())
                        + (isSelected ? ", selected" : "") + (destination ? ", legal destination" : ""));
            }
        }
    }

    @Override
    protected void layoutChildren() {
        double side = Math.max(0, Math.min(getWidth(), getHeight()) - COORDINATE_GUTTER);
        double squareSize = side / BOARD_SIZE;
        double left = (getWidth() - side - COORDINATE_GUTTER) / 2 + COORDINATE_GUTTER;
        double top = (getHeight() - side - COORDINATE_GUTTER) / 2;
        Font font = Font.font("Segoe UI Symbol", squareSize * PIECE_SCALE);
        for (int file = 0; file < BOARD_SIZE; file++) {
            files[file].resizeRelocate(left + file * squareSize, top + side, squareSize, COORDINATE_GUTTER);
            ranks[file].resizeRelocate(left - COORDINATE_GUTTER, top + (BOARD_SIZE - 1 - file) * squareSize,
                    COORDINATE_GUTTER, squareSize);
            for (int rank = 0; rank < BOARD_SIZE; rank++) {
                pieces[file][rank].setFont(font);
                destinations[file][rank].setRadius(squareSize * 0.09);
                squares[file][rank].resizeRelocate(left + file * squareSize,
                        top + (BOARD_SIZE - 1 - rank) * squareSize, squareSize, squareSize);
            }
        }
    }

    private Label coordinateLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("coordinate");
        label.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        return label;
    }

    private String symbolFor(Piece piece) {
        return switch (piece.type()) {
            case KING -> "♚";
            case QUEEN -> "♛";
            case ROOK -> "♜";
            case BISHOP -> "♝";
            case KNIGHT -> "♞";
            case PAWN -> "♟";
        };
    }
}
