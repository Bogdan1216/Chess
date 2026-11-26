package com.chessengine.ui;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class ChessApplication extends Application {

    @Override
    public void start(Stage stage) {
        StackPane root = new StackPane(new Label("Welcome to Chess!"));
        stage.setTitle("Chess");
        stage.setScene(new Scene(root, 640, 480));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
