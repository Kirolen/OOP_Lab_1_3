package com.lab_checkers.utils;

import com.lab_checkers.model.Board;
import com.lab_checkers.model.Checker;

public class MoveValidator {

    public static boolean isValidMove(Board board, Checker checker, int toRow, int toCol) {
        return checker != null && (checker.isKing() ?
                kingMoveValid(board, checker, toRow, toCol) :
                normalMoveValid(board, checker, toRow, toCol));
    }

    private static boolean normalMoveValid(Board board, Checker checker, int toRow, int toCol) {
        Checker[][] b = board.getBoard();
        if (toRow < 0 || toRow >= 8 || toCol < 0 || toCol >= 8) return false;
        if (b[toRow][toCol] != null) return false;

        int dRow = toRow - checker.getRow();
        int dCol = toCol - checker.getCol();

        if (Math.abs(dRow) == 1 && Math.abs(dCol) == 1) {
            int dir = checker.isWhite() ? -1 : 1;
            return dRow == dir;
        }

        if (Math.abs(dRow) == 2 && Math.abs(dCol) == 2) {
            int midRow = (checker.getRow() + toRow) / 2;
            int midCol = (checker.getCol() + toCol) / 2;
            Checker mid = b[midRow][midCol];
            return mid != null && mid.isWhite() != checker.isWhite();
        }

        return false;
    }

    private static boolean kingMoveValid(Board board, Checker checker, int toRow, int toCol) {
        return MoveGenerator.isValidKingMove(board, checker, toRow, toCol);
    }

    public static int executeMove(Board board, Checker checker, int toRow, int toCol) {
        if (!isValidMove(board, checker, toRow, toCol)) return Board.MOVE_INVALID;

        Checker[][] b = board.getBoard();
        int fromRow = checker.getRow();
        int fromCol = checker.getCol();
        boolean wasCapture = false;

        if (Math.abs(toRow - fromRow) == 2) {
            int midRow = (fromRow + toRow) / 2;
            int midCol = (fromCol + toCol) / 2;
            b[midRow][midCol] = null;
            wasCapture = true;
        }

        if (checker.isKing() && Math.abs(toRow - fromRow) > 1) {
            MoveGenerator.removeKingCapture(board, checker, fromRow, fromCol, toRow, toCol);
            wasCapture = true;
        }

        b[fromRow][fromCol] = null;
        board.setChecker(toRow, toCol, checker);

        if (!checker.isKing() && ((checker.isWhite() && toRow == 0) || (!checker.isWhite() && toRow == 7))) {
            checker.makeKing();
        }

        if (wasCapture) {
            return MoveGenerator.getCapturingMoves(board, checker).isEmpty() ?
                    Board.MOVE_CAPTURE_END : Board.MOVE_CAPTURE_CONTINUE;
        }

        return Board.MOVE_NORMAL;
    }
}
