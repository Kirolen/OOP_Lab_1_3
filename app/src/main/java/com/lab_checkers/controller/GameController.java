package com.lab_checkers.controller;

import com.lab_checkers.model.Board;
import com.lab_checkers.model.Checker;
import com.lab_checkers.utils.MoveGenerator;

import java.util.List;

public class GameController {

    private final Board board;
    private Checker selectedChecker = null;
    private boolean isWhiteTurn = true;

    public GameController() {
        board = new Board();
    }

    public Board getBoard() {
        return board;
    }

    public boolean isWhiteTurn() {
        return isWhiteTurn;
    }

    public Checker getSelectedChecker() {
        return selectedChecker;
    }

    public void selectChecker(Checker checker) {
        selectedChecker = checker;
    }

    public void clearSelection() {
        selectedChecker = null;
    }

    public List<int[]> getAvailableMoves(Checker checker) {
        if (board.hasAnyCapture(isWhiteTurn)) {
            return MoveGenerator.getCapturingMoves(board, checker);
        }
        return MoveGenerator.getAvailableMoves(board, checker);
    }

    public int moveChecker(Checker checker, int row, int col) {
        int result = board.moveChecker(checker, row, col);
        if (result == Board.MOVE_NORMAL || result == Board.MOVE_CAPTURE_END) {
            isWhiteTurn = !isWhiteTurn;
            selectedChecker = null;
        }
        return result;
    }

    public void restartGame() {
        board.reset();
        selectedChecker = null;
        isWhiteTurn = true;
    }

    public void switchTurn() {
        isWhiteTurn = !isWhiteTurn;
    }
}
