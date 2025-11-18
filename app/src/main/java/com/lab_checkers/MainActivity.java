
package com.lab_checkers;

import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.lab_checkers.bot.BotLevel;
import com.lab_checkers.bot.CheckersBot;
import com.lab_checkers.controller.GameController;
import com.lab_checkers.model.Board;
import com.lab_checkers.model.Checker;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private GridLayout boardGrid;
    private GameController gameController;
    private int cellSize;
    private int[][] highlightedMoves = new int[8][8];
    private CheckersBot bot;
    private BotLevel botLevel = BotLevel.HARD;

    // Для асинхронної роботи бота
    private ExecutorService botExecutor = Executors.newSingleThreadExecutor();
    private Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean botThinking = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        boardGrid = findViewById(R.id.boardGrid);
        gameController = new GameController();
        bot = new CheckersBot(gameController, false, botLevel);

        cellSize = getResources().getDisplayMetrics().widthPixels / 10;

        drawBoard();

        Button newGameButton = findViewById(R.id.newGameButton);
        newGameButton.setOnClickListener(v -> restartGame());
    }

    private void drawBoard() {
        boardGrid.removeAllViews();
        Board board = gameController.getBoard();

        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                FrameLayout cell = new FrameLayout(this);
                GridLayout.LayoutParams params = new GridLayout.LayoutParams();
                params.width = cellSize;
                params.height = cellSize;
                cell.setLayoutParams(params);

                if ((row + col) % 2 == 0)
                    cell.setBackgroundColor(Color.parseColor("#D7CCC8")); // світла
                else
                    cell.setBackgroundColor(Color.parseColor("#8D6E63")); // темна

                if (highlightedMoves[row][col] == 1) {
                    cell.setBackgroundColor(Color.parseColor("#FFEB3B")); // жовта підсвітка
                }

                Checker checker = board.getChecker(row, col);
                if (checker != null) {
                    ImageView img = new ImageView(this);
                    img.setImageResource(checker.isWhite() ? R.drawable.white_checker : R.drawable.black_checker);
                    FrameLayout.LayoutParams imgParams = new FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                    );
                    imgParams.setMargins(8, 8, 8, 8);
                    img.setLayoutParams(imgParams);
                    img.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                    cell.addView(img);
                }

                final int r = row;
                final int c = col;
                cell.setOnClickListener(v -> {
                    if (!botThinking) {
                        onCellClick(r, c);
                    }
                });

                boardGrid.addView(cell);
            }
        }
    }

    private void onCellClick(int row, int col) {
        if (botThinking) return; // Блокуємо ходи поки бот думає

        Board board = gameController.getBoard();
        Checker checker = board.getChecker(row, col);

        if (gameController.getSelectedChecker() == null) {
            if (checker == null || checker.isWhite() != gameController.isWhiteTurn()) {
                Toast.makeText(this, "Хід " + (gameController.isWhiteTurn() ? "білих" : "чорних"), Toast.LENGTH_SHORT).show();
                return;
            }

            if (board.hasAnyCapture(gameController.isWhiteTurn()) &&
                    gameController.getAvailableMoves(checker).isEmpty()) {
                Toast.makeText(this, "Треба бити!", Toast.LENGTH_SHORT).show();
                return;
            }

            gameController.selectChecker(checker);
            highlightMoves(checker);
        } else {
            Checker selected = gameController.getSelectedChecker();
            int moveResult = gameController.moveChecker(selected, row, col);

            switch (moveResult) {
                case Board.MOVE_INVALID:
                    Toast.makeText(this, "Неможливий хід!", Toast.LENGTH_SHORT).show();
                    gameController.clearSelection();
                    clearHighlights();
                    break;
                case Board.MOVE_NORMAL:
                case Board.MOVE_CAPTURE_END:
                    gameController.clearSelection();
                    clearHighlights();
                    break;
                case Board.MOVE_CAPTURE_CONTINUE:
                    Toast.makeText(this, "Продовжуй бити!", Toast.LENGTH_SHORT).show();
                    highlightMoves(selected);
                    break;
            }
        }

        drawBoard();
        if (!gameController.isWhiteTurn() && !botThinking) { // бот грає чорними
            makeBotMoveAsync();
        }
    }

    private void makeBotMoveAsync() {
        botThinking = true;

        // Показуємо індикатор думання
        mainHandler.post(() -> {
            Toast.makeText(this, "Бот думає...", Toast.LENGTH_SHORT).show();
        });

        botExecutor.execute(() -> {
            try {
                Board board = gameController.getBoard();
                CheckersBot.Move move = bot.getBestMove();

                mainHandler.post(() -> {
                    if (move != null) {
                        executeBotMove(move);
                    }
                    botThinking = false;
                });

            } catch (Exception e) {
                mainHandler.post(() -> {
                    botThinking = false;
                    Toast.makeText(this, "Помилка бота", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void executeBotMove(CheckersBot.Move move) {
        Board board = gameController.getBoard();
        Checker checker = board.getChecker(move.fromRow, move.fromCol);

        if (checker != null) {
            int result = gameController.moveChecker(checker, move.toRow, move.toCol);
            drawBoard();

            // Серія ударів бота
            while (result == Board.MOVE_CAPTURE_CONTINUE) {
                CheckersBot.Move nextMove = bot.getBestMove();
                if (nextMove == null) break;

                checker = board.getChecker(nextMove.fromRow, nextMove.fromCol);
                if (checker == null) break;

                result = gameController.moveChecker(checker, nextMove.toRow, nextMove.toCol);
                drawBoard();

                // Невелика затримка для візуального ефекту
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    break;
                }
            }
        }
    }

    private void highlightMoves(Checker checker) {
        clearHighlights();
        List<int[]> moves = gameController.getAvailableMoves(checker);

        for (int[] move : moves) {
            highlightedMoves[move[0]][move[1]] = 1;
        }

        drawBoard();
    }

    private void clearHighlights() {
        highlightedMoves = new int[8][8];
    }

    private void restartGame() {
        botThinking = false;
        gameController.restartGame();
        clearHighlights();
        drawBoard();
    }
}