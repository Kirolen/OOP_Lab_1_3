package com.lab_checkers.model;

import com.lab_checkers.utils.MoveGenerator;
import com.lab_checkers.utils.MoveValidator;

import java.util.List;

public class Board {

    public static final int MOVE_INVALID = 0;
    public static final int MOVE_NORMAL = 1;
    public static final int MOVE_CAPTURE_CONTINUE = 2;
    public static final int MOVE_CAPTURE_END = 3;

    private final Checker[][] board;

    public Board() {
        board = new Checker[8][8];
        setupBoard();
    }

    public void setupBoard() {
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                if ((row + col) % 2 != 0) {
                    if (row < 3) board[row][col] = new Checker(false, row, col);
                    else if (row > 4) board[row][col] = new Checker(true, row, col);
                    else board[row][col] = null;
                } else board[row][col] = null;
            }
        }
    }

    public Checker getChecker(int row, int col) {
        return board[row][col];
    }

    public void setChecker(int row, int col, Checker checker) {
        board[row][col] = checker;
        if (checker != null) checker.setPosition(row, col);
    }

    public void reset() {
        setupBoard();
    }

    public boolean hasAnyCapture(boolean forWhite) {
        for (Checker[] row : board) {
            for (Checker ch : row) {
                if (ch != null && ch.isWhite() == forWhite) {
                    if (!MoveGenerator.getCapturingMoves(this, ch).isEmpty()) return true;
                }
            }
        }
        return false;
    }

    public int moveChecker(Checker checker, int toRow, int toCol) {
        return MoveValidator.executeMove(this, checker, toRow, toCol);
    }

    public Checker[][] getBoard() {
        return board;
    }
}
