package com.chessengine.ui;

import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.game.DrawClaim;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Connects desktop controls to the toolkit-free interaction controller. */
public final class ChessGameView extends BorderPane implements AutoCloseable {
    private final ChessGameController controller;
    private final ChessBoardView board;
    private final Label status = new Label();
    private final Label instructions = new Label();
    private final MenuButton claimDraw = new MenuButton("Claim Draw");
    private final ComboBox<GameMode> mode = new ComboBox<>();
    private final ComboBox<PieceColor> humanColor = new ComboBox<>();
    private final ComboBox<Difficulty> difficulty = new ComboBox<>();
    private final AiMoveCoordinator ai;

    public ChessGameView() {
        this(new ChessGameController());
    }

    ChessGameView(ChessGameController controller) {
        this.controller = Objects.requireNonNull(controller, "controller must not be null");
        ai = new AiMoveCoordinator(controller, Platform::runLater, this::refresh);
        board = new ChessBoardView(this::clickSquare);
        getStyleClass().add("game-view");
        setPadding(new Insets(20));

        Label title = new Label("Chess");
        title.getStyleClass().add("title");
        Label subtitle = new Label("LOCAL CHESS");
        subtitle.getStyleClass().add("subtitle");
        VBox heading = new VBox(2, title, subtitle);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button newGame = new Button("New Game");
        newGame.setOnAction(event -> {
            controller.newGame();
            refreshAndRequestAi();
        });
        HBox header = new HBox(12, heading, spacer, newGame);
        header.setAlignment(Pos.CENTER_LEFT);
        mode.getItems().setAll(GameMode.values());
        mode.setValue(controller.mode());
        mode.setAccessibleText("Game mode");
        humanColor.getItems().setAll(PieceColor.values());
        humanColor.setValue(controller.humanColor());
        humanColor.setAccessibleText("Human color");
        difficulty.getItems().setAll(Difficulty.values());
        difficulty.setValue(controller.difficulty());
        difficulty.setAccessibleText("AI difficulty");
        mode.setOnAction(event -> changeSettings());
        humanColor.setOnAction(event -> changeSettings());
        difficulty.setOnAction(event -> changeSettings());
        FlowPane settings = new FlowPane(12, 8,
                new VBox(3, new Label("Game mode"), mode),
                new VBox(3, new Label("Human plays"), humanColor),
                new VBox(3, new Label("Difficulty"), difficulty));
        setTop(new VBox(12, header, settings));
        setCenter(board);
        BorderPane.setMargin(board, new Insets(16, 0, 10, 0));

        status.getStyleClass().add("status");
        status.setWrapText(true);
        instructions.getStyleClass().add("instructions");
        instructions.setWrapText(true);
        VBox messages = new VBox(5, status, instructions);
        HBox.setHgrow(messages, Priority.ALWAYS);
        HBox footer = new HBox(16, messages, claimDraw);
        footer.setAlignment(Pos.CENTER_LEFT);
        setBottom(footer);
        refreshAndRequestAi();
    }

    private void clickSquare(Position square) {
        controller.clickSquare(square);
        refreshAndRequestAi();
        if (!controller.promotionChoices().isEmpty()) {
            choosePromotion();
            refreshAndRequestAi();
        }
    }

    private void changeSettings() {
        controller.configure(mode.getValue(), humanColor.getValue(), difficulty.getValue());
        refreshAndRequestAi();
    }

    private void refreshAndRequestAi() {
        ai.requestMove();
        refresh();
    }

    @Override
    public void close() {
        ai.close();
    }

    private void choosePromotion() {
        Dialog<PieceType> dialog = new Dialog<>();
        dialog.initOwner(getScene().getWindow());
        dialog.setTitle("Pawn promotion");
        dialog.setHeaderText("Choose a piece for your pawn");
        dialog.setContentText("The move is applied only after you choose. Cancel keeps the position unchanged.");
        Map<ButtonType, PieceType> choices = new LinkedHashMap<>();
        for (PieceType type : controller.promotionChoices()) {
            String label = type.name().charAt(0) + type.name().substring(1).toLowerCase(Locale.ROOT);
            ButtonType button = new ButtonType(label, ButtonBar.ButtonData.OTHER);
            choices.put(button, type);
            dialog.getDialogPane().getButtonTypes().add(button);
        }
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CANCEL);
        dialog.setResultConverter(choices::get);
        dialog.showAndWait().ifPresentOrElse(controller::choosePromotion, controller::cancelPromotion);
    }

    private void refresh() {
        Set<Position> destinations = controller.selectedMoves().stream().map(Move::destination)
                .collect(Collectors.toUnmodifiableSet());
        boolean finished = controller.status().isFinished();
        board.render(controller.state(), controller.selectedSquare(), destinations, !controller.humanInputAllowed());
        status.setText(controller.statusText());
        humanColor.setDisable(controller.mode() != GameMode.HUMAN_VS_AI);
        difficulty.setDisable(controller.mode() != GameMode.HUMAN_VS_AI);
        Set<DrawClaim> claims = controller.availableDrawClaims();
        claimDraw.getItems().clear();
        for (DrawClaim claim : DrawClaim.values()) {
            if (claims.contains(claim)) {
                MenuItem item = new MenuItem(claim == DrawClaim.FIFTY_MOVE
                        ? "Fifty-move rule" : "Threefold repetition");
                item.setOnAction(event -> {
                    controller.claimDraw(claim);
                    refresh();
                });
                claimDraw.getItems().add(item);
            }
        }
        claimDraw.setVisible(!claims.isEmpty());
        claimDraw.setManaged(!claims.isEmpty());
        instructions.setText(instructionText(finished, !claims.isEmpty()));
    }

    private String instructionText(boolean finished, boolean claimAvailable) {
        if (controller.aiError().isPresent()) {
            return controller.aiError().orElseThrow();
        }
        if (finished) {
            return "Game over. Start a new game to play again.";
        }
        if (claimAvailable) {
            return "A draw is available to claim. Play continues until you claim it.";
        }
        if (controller.aiThinking()) {
            return "The AI is choosing a move. You can start a new game or change settings.";
        }
        if (controller.selectedSquare().isPresent()) {
            return "Choose a highlighted destination. Click the selected piece to cancel.";
        }
        return "Select a piece to see its legal moves.";
    }
}
