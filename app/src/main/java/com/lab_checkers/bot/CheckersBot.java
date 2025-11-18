package com.lab_checkers.bot;

import com.lab_checkers.controller.GameController;
import com.lab_checkers.model.Board;
import com.lab_checkers.model.Checker;
import com.lab_checkers.utils.MoveGenerator;

import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

public class CheckersBot {

    private GameController controller;
    private boolean botIsWhite;
    private Random random = new Random();
    private BotLevel botLevel;

    // Оптимізації
    private final ExecutorService threadPool = Executors.newFixedThreadPool(
        Math.min(8, Runtime.getRuntime().availableProcessors())
    );
    private final Map<String, Integer> transpositionTable = new ConcurrentHashMap<>();
    private final int MAX_CACHE_SIZE = 100000;

    public CheckersBot(GameController controller, boolean botIsWhite, BotLevel botLevel) {
        this.controller = controller;
        this.botIsWhite = botIsWhite;
        this.botLevel = botLevel;
    }

    // --- Головний метод вибору ходу ---
    public Move getBestMove() {
        Board board = controller.getBoard();

        switch (botLevel) {
            case EASY:
                return getRandomMove(board);
            case MEDIUM:
                return getMinimaxMoveParallel(board, 6);
            case HARD:
                return getMinimaxMoveParallel(board, 8); // Знижена глибина для швидкості
            default:
                return getRandomMove(board);
        }
    }

    // --- EASY: випадковий хід ---
    private Move getRandomMove(Board board) {
        List<Move> allMoves = getAllPossibleMoves(board, botIsWhite);
        if (allMoves.isEmpty()) return null;
        return allMoves.get(random.nextInt(allMoves.size()));
    }

    // --- Паралельний мінімакс ---
    private Move getMinimaxMoveParallel(Board board, int depth) {
        List<Move> allMoves = getAllPossibleMoves(board, botIsWhite);
        if (allMoves.isEmpty()) return null;

        // Очищаємо кеш якщо він занадто великий
        if (transpositionTable.size() > MAX_CACHE_SIZE) {
            transpositionTable.clear();
        }

        // Швидке сортування ходів
        allMoves.sort((m1, m2) -> {
            int score1 = evaluateMoveQuickly(board, m1);
            int score2 = evaluateMoveQuickly(board, m2);
            return Integer.compare(score2, score1);
        });

        // Якщо мало ходів - виконуємо послідовно
        if (allMoves.size() <= 4) {
            return getMinimaxMove(board, depth, allMoves);
        }

        // Паралельне виконання для великої кількості ходів
        try {
            List<Future<MoveScore>> futures = new ArrayList<>();

            for (Move move : allMoves) {
                Future<MoveScore> future = threadPool.submit(() -> {
                    Board newBoard = copyBoard(board);
                    executeMoveOnBoard(newBoard, move);
                    int score = minimax(newBoard, depth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE, false);
                    return new MoveScore(move, score);
                });
                futures.add(future);
            }

            Move bestMove = null;
            int bestScore = Integer.MIN_VALUE;

            for (Future<MoveScore> future : futures) {
                try {
                    MoveScore result = future.get(1000, TimeUnit.MILLISECONDS); // Тайм-аут 1 секунда
                    if (result.score > bestScore) {
                        bestScore = result.score;
                        bestMove = result.move;
                    }
                } catch (TimeoutException e) {
                    future.cancel(true);
                } catch (Exception e) {
                    // Ігноруємо помилки окремих потоків
                }
            }

            return bestMove != null ? bestMove : allMoves.get(0);

        } catch (Exception e) {
            // Fallback до послідовного виконання
            return getMinimaxMove(board, depth, allMoves);
        }
    }

    // --- Послідовний мінімакс ---
    private Move getMinimaxMove(Board board, int depth, List<Move> moves) {
        Move bestMove = null;
        int bestScore = Integer.MIN_VALUE;
        int alpha = Integer.MIN_VALUE;
        int beta = Integer.MAX_VALUE;

        for (Move move : moves) {
            Board newBoard = copyBoard(board);
            executeMoveOnBoard(newBoard, move);
            int score = minimax(newBoard, depth - 1, alpha, beta, false);
            if (score > bestScore) {
                bestScore = score;
                bestMove = move;
            }
            alpha = Math.max(alpha, bestScore);
            if (beta <= alpha) break;
        }

        return bestMove;
    }

    // --- Швидка оцінка ходу ---
    private int evaluateMoveQuickly(Board board, Move move) {
        int score = 0;
        Checker checker = board.getChecker(move.fromRow, move.fromCol);
        if (checker == null) return 0;

        // Взяття
        if (Math.abs(move.toRow - move.fromRow) > 1) {
            score += 100;
        }

        // Просування до дамки
        if (!checker.isKing()) {
            int promotionRow = checker.isWhite() ? 0 : 7;
            int currentDistance = Math.abs(move.fromRow - promotionRow);
            int newDistance = Math.abs(move.toRow - promotionRow);
            if (newDistance < currentDistance) score += 20;
        }

        // Центр
        int centerBonus = 4 - Math.abs(move.toRow - 3) - Math.abs(move.toCol - 3);
        score += centerBonus * 2;

        return score;
    }

    // --- Мінімакс з кешуванням ---
    private int minimax(Board board, int depth, int alpha, int beta, boolean maximizingPlayer) {
        // Перевірка кешу
        String boardKey = getBoardKey(board, depth, maximizingPlayer);
        Integer cachedScore = transpositionTable.get(boardKey);
        if (cachedScore != null) {
            return cachedScore;
        }

        if (depth == 0 || isGameOver(board)) {
            int score = evaluateBoardFast(board);
            transpositionTable.put(boardKey, score);
            return score;
        }

        boolean currentIsWhite = maximizingPlayer ? botIsWhite : !botIsWhite;
        List<Move> moves = getAllPossibleMoves(board, currentIsWhite);

        if (moves.isEmpty()) {
            int score = maximizingPlayer ? -10000 + (8 - depth) : 10000 - (8 - depth);
            transpositionTable.put(boardKey, score);
            return score;
        }

        // Обмежуємо кількість ходів для глибоких рівнів
        if (depth > 4 && moves.size() > 8) {
            moves.sort((m1, m2) -> {
                int score1 = evaluateMoveQuickly(board, m1);
                int score2 = evaluateMoveQuickly(board, m2);
                return maximizingPlayer ?
                    Integer.compare(score2, score1) : Integer.compare(score1, score2);
            });
            moves = moves.subList(0, 8); // Берemo тільки 8 найкращих ходів
        }

        int result;
        if (maximizingPlayer) {
            int maxEval = Integer.MIN_VALUE;
            for (Move move : moves) {
                Board newBoard = copyBoard(board);
                executeMoveOnBoard(newBoard, move);
                int eval = minimax(newBoard, depth - 1, alpha, beta, false);
                maxEval = Math.max(maxEval, eval);
                alpha = Math.max(alpha, eval);
                if (beta <= alpha) break;
            }
            result = maxEval;
        } else {
            int minEval = Integer.MAX_VALUE;
            for (Move move : moves) {
                Board newBoard = copyBoard(board);
                executeMoveOnBoard(newBoard, move);
                int eval = minimax(newBoard, depth - 1, alpha, beta, true);
                minEval = Math.min(minEval, eval);
                beta = Math.min(beta, eval);
                if (beta <= alpha) break;
            }
            result = minEval;
        }

        transpositionTable.put(boardKey, result);
        return result;
    }

    // --- Швидка оцінка позиції ---
    private int evaluateBoardFast(Board board) {
        int score = 0;
        Checker[][] b = board.getBoard();

        int botPieces = 0, opponentPieces = 0;
        int botKings = 0, opponentKings = 0;

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Checker ch = b[r][c];
                if (ch != null) {
                    boolean isBot = (ch.isWhite() == botIsWhite);
                    int val = ch.isKing() ? 50 : 10;

                    // Лічимо фігури
                    if (isBot) {
                        botPieces++;
                        if (ch.isKing()) botKings++;
                    } else {
                        opponentPieces++;
                        if (ch.isKing()) opponentKings++;
                    }

                    // Позиційні бонуси (спрощені)
                    if (c == 0 || c == 7) val += 3; // Краї
                    if (r >= 2 && r <= 5 && c >= 2 && c <= 5) val += 2; // Центр

                    // Прогрес до дамки
                    if (!ch.isKing()) {
                        int promotionRow = ch.isWhite() ? 0 : 7;
                        val += (7 - Math.abs(r - promotionRow));
                    }

                    score += isBot ? val : -val;
                }
            }
        }

        // Матеріальна перевага
        score += (botPieces - opponentPieces) * 15;
        score += (botKings - opponentKings) * 35;

        return score;
    }

    // --- Генерація ключа для кешування ---
    private String getBoardKey(Board board, int depth, boolean maximizing) {
        StringBuilder sb = new StringBuilder();
        Checker[][] b = board.getBoard();

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Checker ch = b[r][c];
                if (ch == null) {
                    sb.append('.');
                } else {
                    sb.append(ch.isWhite() ? (ch.isKing() ? 'W' : 'w') : (ch.isKing() ? 'B' : 'b'));
                }
            }
        }

        sb.append('_').append(depth).append('_').append(maximizing ? 'T' : 'F');
        return sb.toString();
    }

    // --- Решта методів залишаються без змін ---
    private boolean isGameOver(Board board) {
        return getAllPossibleMoves(board, true).isEmpty() ||
               getAllPossibleMoves(board, false).isEmpty();
    }

    private List<Move> getAllPossibleMoves(Board board, boolean forWhite) {
        List<Move> capturingMoves = new ArrayList<>();
        List<Move> normalMoves = new ArrayList<>();
        Checker[][] b = board.getBoard();

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Checker checker = b[r][c];
                if (checker != null && checker.isWhite() == forWhite) {
                    List<int[]> available = MoveGenerator.getAvailableMoves(board, checker);
                    for (int[] m : available) {
                        Move move = new Move(r, c, m[0], m[1]);
                        if (Math.abs(m[0] - r) > 1) {
                            capturingMoves.add(move);
                        } else {
                            normalMoves.add(move);
                        }
                    }
                }
            }
        }

        return !capturingMoves.isEmpty() ? capturingMoves : normalMoves;
    }

    private void executeMoveOnBoard(Board board, Move move) {
        Checker checker = board.getChecker(move.fromRow, move.fromCol);
        if (checker != null) {
            board.moveChecker(checker, move.toRow, move.toCol);
        }
    }

    private Board copyBoard(Board board) {
        Board copy = new Board();
        Checker[][] b = board.getBoard();
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Checker ch = b[r][c];
                if (ch != null) {
                    Checker chCopy = new Checker(ch.isWhite(), r, c);
                    if (ch.isKing()) chCopy.makeKing();
                    copy.setChecker(r, c, chCopy);
                } else {
                    copy.setChecker(r, c, null);
                }
            }
        }
        return copy;
    }

    // --- Очищення ресурсів ---
    public void shutdown() {
        threadPool.shutdown();
        try {
            if (!threadPool.awaitTermination(1, TimeUnit.SECONDS)) {
                threadPool.shutdownNow();
            }
        } catch (InterruptedException e) {
            threadPool.shutdownNow();
        }
    }

    // --- Класи ---
    public static class Move {
        public int fromRow, fromCol, toRow, toCol;

        public Move(int fr, int fc, int tr, int tc) {
            fromRow = fr; fromCol = fc; toRow = tr; toCol = tc;
        }

        @Override
        public String toString() {
            return String.format("(%d,%d) -> (%d,%d)", fromRow, fromCol, toRow, toCol);
        }
    }

    private static class MoveScore {
        Move move;
        int score;

        public MoveScore(Move move, int score) {
            this.move = move;
            this.score = score;
        }
    }
}