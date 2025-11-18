package com.lab_checkers.utils;

import com.lab_checkers.model.Board;
import com.lab_checkers.model.Checker;

import java.util.ArrayList;
import java.util.List;

public class MoveGenerator {
    public static List<int[]> getAvailableMoves(Board board, Checker checker) {
        List<int[]> moves = new ArrayList<>();
        if (checker.isKing())
            return getKingMoves(board, checker);

        int[] dirs = checker.isWhite() ? new int[] { -1 } : new int[] { 1 };
        int[][] dCols = { { -1, 1 } };
        for (int dRow : dirs) {
            for (int dCol : dCols[0]) {
                int r = checker.getRow() + dRow;
                int c = checker.getCol() + dCol;
                if (r >= 0 && r < 8 && c >= 0 && c < 8 && board.getChecker(r, c) == null) {
                    moves.add(new int[] { r, c });
                }
            }
        }

        moves.addAll(getCapturingMoves(board, checker));
        return moves;
    }

    public static List<int[]> getCapturingMoves(Board board, Checker checker) {
        if (checker.isKing())
            return getKingCaptures(board, checker);

        List<int[]> captures = new ArrayList<>();
        int[] dRows = { -1, -1, 1, 1 };
        int[] dCols = { -1, 1, -1, 1 };

        for (int i = 0; i < 4; i++) {
            int midRow = checker.getRow() + dRows[i];
            int midCol = checker.getCol() + dCols[i];
            int jumpRow = checker.getRow() + 2 * dRows[i];
            int jumpCol = checker.getCol() + 2 * dCols[i];

            if (jumpRow < 0 || jumpRow >= 8 || jumpCol < 0 || jumpCol >= 8)
                continue;
            if (board.getChecker(jumpRow, jumpCol) != null)
                continue;

            Checker enemy = board.getChecker(midRow, midCol);
            if (enemy != null && enemy.isWhite() != checker.isWhite()) {
                captures.add(new int[] { jumpRow, jumpCol });
            }
        }
        return captures;
    }

    public static List<int[]> getKingMoves(Board board, Checker checker) {
        List<int[]> moves = new ArrayList<>();
        int[] dRows = { -1, -1, 1, 1 };
        int[] dCols = { -1, 1, -1, 1 };

        for (int i = 0; i < 4; i++) {
            int r = checker.getRow() + dRows[i];
            int c = checker.getCol() + dCols[i];
            boolean enemyFound = false;

            while (r >= 0 && r < 8 && c >= 0 && c < 8) {
                if (board.getChecker(r, c) == null) {
                    moves.add(new int[] { r, c });
                } else {
                    if (board.getChecker(r, c).isWhite() == checker.isWhite())
                        break;
                    if (enemyFound)
                        break;
                    enemyFound = true;
                }
                r += dRows[i];
                c += dCols[i];
            }
        }
        return moves;
    }

    public static List<int[]> getKingCaptures(Board board, Checker checker) {
        List<int[]> captures = new ArrayList<>();
        int[] dRows = { -1, -1, 1, 1 };
        int[] dCols = { -1, 1, -1, 1 };

        for (int i = 0; i < 4; i++) {
            int r = checker.getRow() + dRows[i];
            int c = checker.getCol() + dCols[i];

            while (r >= 0 && r < 8 && c >= 0 && c < 8) {
                Checker piece = board.getChecker(r, c);
                if (piece == null) {
                    r += dRows[i];
                    c += dCols[i];
                } else {
                    // Якщо знайдено шашку супротивника і наступна клітинка пуста
                    int jumpRow = r + dRows[i];
                    int jumpCol = c + dCols[i];
                    if (piece.isWhite() != checker.isWhite() &&
                            jumpRow >= 0 && jumpRow < 8 &&
                            jumpCol >= 0 && jumpCol < 8 &&
                            board.getChecker(jumpRow, jumpCol) == null) {
                        captures.add(new int[] { jumpRow, jumpCol });
                    }
                    break; // дамка не може стрибати через кілька шашок
                }
            }
        }

        return captures;
    }

    public static void removeKingCapture(Board board, Checker checker, int fromRow, int fromCol, int toRow, int toCol) {
        int dRow = toRow - fromRow;
        int dCol = toCol - fromCol;
        int stepRow = dRow > 0 ? 1 : -1;
        int stepCol = dCol > 0 ? 1 : -1;

        int r = fromRow + stepRow;
        int c = fromCol + stepCol;

        // Видаляємо лише першу зустрінути шашку супротивника на шляху
        while (r != toRow && c != toCol) {
            Checker mid = board.getChecker(r, c);
            if (mid != null && mid.isWhite() != checker.isWhite()) {
                board.setChecker(r, c, null);
                break; // тільки одна шашка
            }
            r += stepRow;
            c += stepCol;
        }
    }

    public static boolean isValidKingMove(Board board, Checker checker, int toRow, int toCol) {
        return getKingMoves(board, checker).stream()
                .anyMatch(move -> move[0] == toRow && move[1] == toCol);
    }
}
