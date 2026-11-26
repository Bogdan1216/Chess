package com.chessengine.ui;

public enum GameMode {
    HUMAN_VS_HUMAN("Human vs Human"),
    HUMAN_VS_AI("Human vs AI");

    private final String label;

    GameMode(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
