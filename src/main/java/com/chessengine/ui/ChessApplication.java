package com.chessengine.ui;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.Objects;

public class ChessApplication extends Application {
    private static final int INITIAL_WIDTH = 760;
    private static final int INITIAL_HEIGHT = 840;
    private static final int MINIMUM_WIDTH = 520;
    private static final int MINIMUM_HEIGHT = 620;
    private ChessGameView gameView;

    @Override
    public void start(Stage stage) {
        gameView = new ChessGameView();
        Scene scene = new Scene(gameView, INITIAL_WIDTH, INITIAL_HEIGHT);
        scene.getStylesheets().add(Objects.requireNonNull(
                ChessApplication.class.getResource("chess.css"), "Missing chess.css").toExternalForm());
        stage.setTitle("Chess");
        stage.setMinWidth(MINIMUM_WIDTH);
        stage.setMinHeight(MINIMUM_HEIGHT);
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        if (gameView != null) {
            gameView.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
