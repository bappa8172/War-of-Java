package m.mygame.test;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.content.ContextCompat;

import com.google.androidgamesdk.GameActivity;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import m.mygame.test.data.GameDatabase;
import m.mygame.test.data.PlayerDao;
import m.mygame.test.data.PlayerStats;
import m.mygame.test.data.QuestionBank;

public class MainActivity extends GameActivity {
    static {
        System.loadLibrary("test");
    }

    // UI Containers
    private FrameLayout puzzleRoot, startScreen, pauseOverlay;
    private LinearLayout codeBox, processingView;
    private View puzzleWindow, questionView;
    private TextView puzzleTitle, puzzleDescription, codeSnippet, selectedAnswerText, feedbackText, processingStatus;
    private TextView difficultyText, difficultyEmoji, pointsPreview;
    private GridLayout optionsGrid;
    private Button compileButton, btnInitialize, btnHack, btnResume, btnExit;
    private ImageButton btnPause;
    
    // 🎮 NEW: Enhanced UI Elements
    private TextView streakCount, puzzlesSolvedCount, hudLevel, motivationQuote;
    private View streakContainer, feedbackContainer, hintContainer;
    private TextView hintText, feedbackTitle, feedbackEncouragement, xpGainPopup;
    private TextView learningFact, xpEarnedText, successEmoji;
    private FrameLayout helperArea;
    
    // Joystick
    private RelativeLayout joystickArea;
    private ImageView joystickThumb;
    private boolean isJoystickActive = false;
    
    // HUD Elements
    private TextView hudRank, hudXp, hudLog;
    private View hudXpProgress, hackButtonContainer;
    private LinearLayout systemLogContainer;
    
    // Game State
    private QuestionBank.Question currentQuestion;
    private String userSelection = "";
    private int playerXp = 0;
    private final String[] ranks = {"SCRIPT KIDDIE", "DEBUGGER", "HACKER", "JAVA WARRIOR", "ARCHITECT", "AI GOD"};
    private final String[] rankEmojis = {"🌱", "🔧", "💻", "⚔️", "🏛️", "🤖"};
    private int currentRankIndex = 0;
    private int currentSector = 1;
    
    // 🔥 NEW: Streak & Achievement System
    private int currentStreak = 0;
    private int bestStreak = 0;
    private int totalPuzzlesSolved = 0;
    private final Random random = new Random();
    
    private PlayerDao playerDao;
    private PlayerStats currentStats;

    private static final String TAG = "MyGameJava";
    private Vibrator vibrator;
    private ToneGenerator toneGen;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        playerDao = GameDatabase.getDatabase(this).playerDao();
        loadPlayerStats();

        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        try {
            toneGen = new ToneGenerator(AudioManager.STREAM_MUSIC, 100);
        } catch (Exception e) {
            Log.e(TAG, "ToneGenerator failed", e);
        }

        LayoutInflater inflater = LayoutInflater.from(this);
        View hudView = inflater.inflate(R.layout.game_hud, null);
        addContentView(hudView, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
        ));
        
        hudRank = hudView.findViewById(R.id.hud_rank);
        hudXp = hudView.findViewById(R.id.hud_xp);
        hudLog = hudView.findViewById(R.id.hud_log);
        hudXpProgress = hudView.findViewById(R.id.hud_xp_progress);
        hackButtonContainer = hudView.findViewById(R.id.hack_button_container);
        systemLogContainer = hudView.findViewById(R.id.system_log_container);
        startScreen = hudView.findViewById(R.id.start_screen);
        btnInitialize = hudView.findViewById(R.id.btn_initialize);
        btnHack = hudView.findViewById(R.id.btn_hack);
        btnPause = hudView.findViewById(R.id.btn_pause);
        
        // 🎮 NEW: Enhanced HUD Elements
        streakContainer = hudView.findViewById(R.id.streak_container);
        streakCount = hudView.findViewById(R.id.streak_count);
        puzzlesSolvedCount = hudView.findViewById(R.id.puzzles_solved_count);
        hudLevel = hudView.findViewById(R.id.hud_level);
        motivationQuote = hudView.findViewById(R.id.motivation_quote);
        xpGainPopup = hudView.findViewById(R.id.xp_gain_popup);
        helperArea = hudView.findViewById(R.id.helper_area);
        
        joystickArea = hudView.findViewById(R.id.joystick_area);
        joystickThumb = hudView.findViewById(R.id.joystick_thumb);
        
        setupJoystick();
        updateHud();
        updateVisualsForSector();
        updateMotivationalQuote();

        btnInitialize.setOnClickListener(v -> initializeGame());
        
        // Pause Button logic
        btnPause.setOnClickListener(v -> togglePause(true));
        
        btnHack.setOnClickListener(v -> {
            showPuzzle();
        });

        // Pause Menu
        View pauseView = inflater.inflate(R.layout.pause_menu, null);
        addContentView(pauseView, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
        ));
        pauseOverlay = pauseView.findViewById(R.id.pause_overlay);
        btnResume = pauseView.findViewById(R.id.btn_resume);
        btnExit = pauseView.findViewById(R.id.btn_exit);
        
        btnResume.setOnClickListener(v -> togglePause(false));
        btnExit.setOnClickListener(v -> finish()); // Exit Game

        View puzzleOverlay = inflater.inflate(R.layout.puzzle_overlay, null);
        addContentView(puzzleOverlay, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
        ));

        puzzleRoot = puzzleOverlay.findViewById(R.id.puzzle_root);
        puzzleWindow = puzzleOverlay.findViewById(R.id.puzzle_window);
        questionView = puzzleOverlay.findViewById(R.id.question_view);
        processingView = puzzleOverlay.findViewById(R.id.processing_view);
        processingStatus = puzzleOverlay.findViewById(R.id.processing_status);
        codeBox = puzzleOverlay.findViewById(R.id.code_box);
        puzzleTitle = puzzleOverlay.findViewById(R.id.puzzle_title);
        puzzleDescription = puzzleOverlay.findViewById(R.id.puzzle_description);
        codeSnippet = puzzleOverlay.findViewById(R.id.code_snippet);
        selectedAnswerText = puzzleOverlay.findViewById(R.id.selected_answer);
        optionsGrid = puzzleOverlay.findViewById(R.id.options_grid);
        compileButton = puzzleOverlay.findViewById(R.id.btn_compile);
        feedbackText = puzzleOverlay.findViewById(R.id.feedback_text);
        feedbackContainer = puzzleOverlay.findViewById(R.id.feedback_container);
        
        // 🎮 NEW: Enhanced puzzle elements
        difficultyText = puzzleOverlay.findViewById(R.id.difficulty_text);
        difficultyEmoji = puzzleOverlay.findViewById(R.id.difficulty_emoji);
        pointsPreview = puzzleOverlay.findViewById(R.id.points_preview);
        hintContainer = puzzleOverlay.findViewById(R.id.hint_container);
        hintText = puzzleOverlay.findViewById(R.id.hint_text);
        feedbackTitle = puzzleOverlay.findViewById(R.id.feedback_title);
        feedbackEncouragement = puzzleOverlay.findViewById(R.id.feedback_encouragement);
        learningFact = puzzleOverlay.findViewById(R.id.learning_fact);
        xpEarnedText = puzzleOverlay.findViewById(R.id.xp_earned_text);
        successEmoji = puzzleOverlay.findViewById(R.id.success_emoji);

        compileButton.setOnClickListener(v -> checkAnswer());
        
        puzzleRoot.setVisibility(View.GONE);
    }
    
    private void togglePause(boolean paused) {
        playTypeSound();
        vibrate(15);
        if (paused) {
            pauseOverlay.setVisibility(View.VISIBLE);
            Animation enterAnim = AnimationUtils.loadAnimation(this, R.anim.popup_enter);
            pauseOverlay.startAnimation(enterAnim);
            joystickArea.setVisibility(View.INVISIBLE);
        } else {
            Animation exitAnim = AnimationUtils.loadAnimation(this, R.anim.popup_exit);
            exitAnim.setAnimationListener(new Animation.AnimationListener() {
                @Override public void onAnimationStart(Animation animation) {}
                @Override public void onAnimationRepeat(Animation animation) {}
                @Override public void onAnimationEnd(Animation animation) {
                    pauseOverlay.setVisibility(View.GONE);
                }
            });
            pauseOverlay.startAnimation(exitAnim);
            joystickArea.setVisibility(View.VISIBLE);
        }
    }
    
    private void setupJoystick() {
        joystickArea.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_MOVE:
                    float x = event.getX();
                    float y = event.getY();
                    float centerX = v.getWidth() / 2f;
                    float centerY = v.getHeight() / 2f;
                    
                    // Clamping
                    float dx = x - centerX;
                    float dy = y - centerY;
                    float distance = (float) Math.sqrt(dx * dx + dy * dy);
                    float maxRadius = centerX - 40; 
                    
                    if (distance > maxRadius) {
                        float scale = maxRadius / distance;
                        dx *= scale;
                        dy *= scale;
                    }
                    
                    joystickThumb.setTranslationX(dx);
                    joystickThumb.setTranslationY(dy);
                    
                    nativeSetJoystickState(dx / maxRadius, dy / maxRadius);
                    isJoystickActive = true;
                    return true;
                    
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    joystickThumb.setTranslationX(0);
                    joystickThumb.setTranslationY(0);
                    nativeSetJoystickState(0, 0);
                    isJoystickActive = false;
                    return true;
            }
            v.performClick();
            return false;
        });
    }
    
    // NATIVE Methods
    public native void nativeSetJoystickState(float x, float y);
    public native void nativeOnPuzzleSolved();
    public native void nativeSetWorldColor(float r, float g, float b);

    // ... (Remaining methods identical to previous phase)
    
    private void loadPlayerStats() {
        currentStats = playerDao.getStats();
        if (currentStats == null) {
            currentStats = new PlayerStats();
            playerDao.insert(currentStats);
        }
        playerXp = currentStats.xp;
        currentRankIndex = currentStats.rankIndex;
        currentSector = currentStats.currentSector;
        totalPuzzlesSolved = currentStats.puzzlesSolved;
        bestStreak = currentStats.bestStreak;
    }

    private void savePlayerStats() {
        currentStats.xp = playerXp;
        currentStats.rankIndex = currentRankIndex;
        currentStats.currentSector = currentSector;
        currentStats.puzzlesSolved = totalPuzzlesSolved;
        currentStats.bestStreak = bestStreak;
        playerDao.update(currentStats);
    }
    
    private void updateHud() {
        hudXp.setText(getString(R.string.hud_xp_format, playerXp));
        hudRank.setText(getString(R.string.hud_rank_format, rankEmojis[Math.min(currentRankIndex, ranks.length - 1)], ranks[Math.min(currentRankIndex, ranks.length - 1)]));
        
        // Update level display
        int level = (playerXp / 100) + 1;
        if (hudLevel != null) {
            hudLevel.setText(getString(R.string.hud_level_format, level));
        }
        
        // Update puzzles solved counter
        if (puzzlesSolvedCount != null) {
            puzzlesSolvedCount.setText(String.valueOf(totalPuzzlesSolved));
        }
        
        // Update XP progress bar
        int xpInCurrentLevel = playerXp % 100;
        float progress = xpInCurrentLevel / 100f;
        if (hudXpProgress != null) {
            hudXpProgress.post(() -> {
                int parentWidth = ((View) hudXpProgress.getParent()).getWidth();
                int newWidth = (int) (parentWidth * progress);
                hudXpProgress.getLayoutParams().width = newWidth;
                hudXpProgress.requestLayout();
            });
        }
        
        // Update rank color based on level
        int rankColor = getRankColor(currentRankIndex);
        hudRank.setTextColor(rankColor);
        
        // Update streak display
        updateStreakDisplay();
    }
    
    // 🔥 NEW: Streak display management
    private void updateStreakDisplay() {
        if (streakContainer != null && streakCount != null) {
            if (currentStreak >= 2) {
                streakContainer.setVisibility(View.VISIBLE);
                streakCount.setText(String.valueOf(currentStreak));
                
                // Animate streak on update
                Animation pulseAnim = AnimationUtils.loadAnimation(this, R.anim.streak_fire_pulse);
                streakContainer.startAnimation(pulseAnim);
            } else {
                streakContainer.setVisibility(View.GONE);
            }
        }
    }
    
    // 🎉 NEW: Show floating XP gain animation
    private void showXpGainAnimation(int xpGained) {
        if (xpGainPopup != null) {
            xpGainPopup.setText(getString(R.string.xp_gain_format, xpGained));
            xpGainPopup.setVisibility(View.VISIBLE);
            
            Animation floatUp = AnimationUtils.loadAnimation(this, R.anim.xp_float_up);
            floatUp.setAnimationListener(new Animation.AnimationListener() {
                @Override public void onAnimationStart(Animation animation) {}
                @Override public void onAnimationRepeat(Animation animation) {}
                @Override public void onAnimationEnd(Animation animation) {
                    xpGainPopup.setVisibility(View.GONE);
                }
            });
            xpGainPopup.startAnimation(floatUp);
        }
    }
    
    // 💡 NEW: Update motivational quote
    private void updateMotivationalQuote() {
        if (motivationQuote != null) {
            String[] quotes = getResources().getStringArray(R.array.motivational_quotes);
            String randomQuote = quotes[random.nextInt(quotes.length)];
            motivationQuote.setText(randomQuote);
        }
    }
    
    // 🎲 NEW: Get random encouraging message
    private String getEncouragingMessage(boolean correct) {
        String[] messages;
        if (correct) {
            messages = getResources().getStringArray(R.array.encouragement_correct);
        } else {
            messages = getResources().getStringArray(R.array.encouragement_wrong);
        }
        return messages[random.nextInt(messages.length)];
    }
    
    // 📚 NEW: Get random fun fact
    private String getRandomFunFact() {
        String[] facts = getResources().getStringArray(R.array.fun_facts);
        return facts[random.nextInt(facts.length)];
    }
    
    private int getRankColor(int rankIndex) {
        switch (rankIndex) {
            case 0: return ContextCompat.getColor(this, R.color.rank_script_kiddie);
            case 1: return ContextCompat.getColor(this, R.color.rank_debugger);
            case 2: return ContextCompat.getColor(this, R.color.rank_hacker);
            case 3: return ContextCompat.getColor(this, R.color.rank_warrior);
            case 4: return ContextCompat.getColor(this, R.color.rank_architect);
            case 5: return ContextCompat.getColor(this, R.color.rank_ai_god);
            default: return ContextCompat.getColor(this, R.color.cyber_cyan);
        }
    }

    private void updateVisualsForSector() {
        float r = 0, g = 1, b = 0;
        if (currentSector == 2) { r=0; g=1; b=1; }
        if (currentSector == 3) { r=1; g=0; b=1; }
        nativeSetWorldColor(r, g, b);
    }
    
    private void initializeGame() {
        playBootSequence();
        vibrate(50);
        btnInitialize.setEnabled(false);
        btnInitialize.setText(getString(R.string.btn_initialize_loading));
        
        mainHandler.postDelayed(() -> {
            startScreen.animate()
                .alpha(0f)
                .scaleX(1.05f)
                .scaleY(1.05f)
                .setDuration(600)
                .withEndAction(() -> {
                    startScreen.setVisibility(View.GONE);
                    // Animate HUD elements in
                    animateHudEntrance();
                });
                
            logToHud(getString(R.string.log_boot_bios));
            mainHandler.postDelayed(() -> logToHud(String.format(getString(R.string.log_boot_sector), currentSector)), 200);
            mainHandler.postDelayed(() -> logToHud(String.format(getString(R.string.log_boot_welcome), ranks[currentRankIndex])), 400);
            updateVisualsForSector();
        }, 500);
    }
    
    private void animateHudEntrance() {
        // Fade in system log
        if (systemLogContainer != null) {
            systemLogContainer.setAlpha(0f);
            systemLogContainer.setTranslationY(50f);
            systemLogContainer.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(400)
                .setStartDelay(200)
                .start();
        }
    }

    private void logToHud(String msg) {
        hudLog.setText(getString(R.string.log_format, msg, hudLog.getText()));
    }

    private void updateRankAndSector() {
        int newRankIndex = Math.min(playerXp / 100, ranks.length - 1);
        if (newRankIndex > currentRankIndex) {
            currentRankIndex = newRankIndex;
            playLevelUpSequence();
            vibrate(100);
            logToHud(String.format(getString(R.string.log_rank_up), rankEmojis[currentRankIndex] + " " + ranks[currentRankIndex]));
            
            // 🎉 Epic rank up animation
            hudRank.animate()
                .scaleX(1.5f)
                .scaleY(1.5f)
                .setDuration(300)
                .withEndAction(() -> hudRank.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(200)
                    .start())
                .start();
                
            // Show level up toast
            Toast.makeText(this, getString(R.string.toast_level_up, rankEmojis[currentRankIndex], ranks[currentRankIndex]), Toast.LENGTH_LONG).show();
        }
        int newSector = (playerXp / 250) + 1;
        if (newSector > 3) newSector = 3;
        if (newSector > currentSector) {
            currentSector = newSector;
            logToHud(String.format(getString(R.string.log_sector_unlock), currentSector));
            updateVisualsForSector();
            playSuccessSequence();
            vibrate(150);
            Toast.makeText(this, getString(R.string.toast_sector_unlocked), Toast.LENGTH_LONG).show();
        }
        updateHud();
        savePlayerStats();
    }
    
    public void showHackButton(boolean show) {
        runOnUiThread(() -> {
            if (show) {
                hackButtonContainer.setVisibility(View.VISIBLE);
                Animation pulseAnim = AnimationUtils.loadAnimation(this, R.anim.pulse);
                btnHack.startAnimation(pulseAnim);
            } else {
                btnHack.clearAnimation();
                hackButtonContainer.setVisibility(View.INVISIBLE);
            }
        });
    }

    public void showPuzzle() {
        Log.d(TAG, "showPuzzle called");
        playPuzzleOpenSound();
        runOnUiThread(() -> {
            loadNewQuestion();
            fadeInPuzzle();
            logToHud(getString(R.string.robo_attack_alert));
            btnHack.setVisibility(View.INVISIBLE);
        });
    }

    private void fadeInPuzzle() {
        puzzleRoot.setVisibility(View.VISIBLE);
        puzzleRoot.bringToFront();
        
        // Backdrop fade
        puzzleRoot.setAlpha(0f);
        puzzleRoot.animate().alpha(1f).setDuration(200).start();
        
        // Window slide up with bounce
        puzzleWindow.setTranslationY(100f);
        puzzleWindow.setAlpha(0f);
        puzzleWindow.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(350)
            .setStartDelay(100)
            .setInterpolator(new android.view.animation.DecelerateInterpolator())
            .start();
    }
    
    private void fadeOutPuzzle() {
        puzzleWindow.animate()
            .translationY(50f)
            .alpha(0f)
            .setDuration(200)
            .start();
            
        puzzleRoot.animate()
            .alpha(0f)
            .setDuration(250)
            .setStartDelay(100)
            .withEndAction(() -> puzzleRoot.setVisibility(View.GONE))
            .start();
    }
    
    private void loadNewQuestion() {
        userSelection = "";
        selectedAnswerText.setText("");
        if (feedbackContainer != null) feedbackContainer.setVisibility(View.GONE);
        if (hintContainer != null) hintContainer.setVisibility(View.GONE);
        compileButton.setEnabled(true);
        compileButton.setText(getString(R.string.robo_solve_command));

        questionView.setVisibility(View.VISIBLE);
        processingView.setVisibility(View.GONE);

        currentQuestion = QuestionBank.getQuestionForSector(currentSector);
        if (currentQuestion == null) {
            Toast.makeText(this, getString(R.string.error_no_questions), Toast.LENGTH_SHORT).show();
            return;
        }

        // 🎮 Enhanced puzzle header with emojis
        puzzleTitle.setText(getString(R.string.puzzle_header_format, currentQuestion.id.toUpperCase()));
        
        // Update difficulty with stars
        if (difficultyText != null) {
            difficultyText.setText(currentQuestion.difficulty);
        }
        if (difficultyEmoji != null) {
            int stars = getDifficultyStars(currentQuestion.difficulty);
            StringBuilder starStr = new StringBuilder();
            for (int i = 0; i < stars; i++) starStr.append("⭐");
            difficultyEmoji.setText(starStr.toString());
        }
        
        // Show XP reward preview
        if (pointsPreview != null) {
            int xpReward = getXpForDifficulty(currentQuestion.difficulty);
            pointsPreview.setText(getString(R.string.xp_preview_format, xpReward));
        }
        
        puzzleDescription.setText(currentQuestion.description);

        if (currentQuestion.isTheory) {
            codeBox.setVisibility(View.GONE);
        } else {
            codeBox.setVisibility(View.VISIBLE);
            codeSnippet.setText(currentQuestion.codeSnippet);
        }
        setupOptions(currentQuestion.options);
    }
    
    private int getDifficultyStars(String difficulty) {
        switch (difficulty.toUpperCase()) {
            case "JUNIOR": return 1;
            case "DEBUGGER": return 2;
            case "HACKER": return 3;
            case "WARRIOR": return 4;
            case "ARCHITECT": return 5;
            default: return 1;
        }
    }
    
    private int getXpForDifficulty(String difficulty) {
        switch (difficulty.toUpperCase()) {
            case "JUNIOR": return 50;
            case "DEBUGGER": return 75;
            case "HACKER": return 100;
            case "WARRIOR": return 150;
            case "ARCHITECT": return 200;
            default: return 50;
        }
    }
    
    private void setupOptions(String[] options) {
        optionsGrid.removeAllViews();
        List<String> shuffledOptions = Arrays.asList(options);
        Collections.shuffle(shuffledOptions);
        
        // Option letters for visual appeal
        String[] optionLetters = {"🅰️", "🅱️", "🅲", "🅳"};

        int optionIndex = 0;
        for (String option : shuffledOptions) {
            Button btn = new Button(this);
            
            // Add option letter prefix
            String prefix = optionIndex < optionLetters.length ? optionLetters[optionIndex] + " " : "";
            btn.setText(prefix + option);
            btn.setTag(option); // Store original answer for checking
            
            btn.setTextSize(15);
            btn.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            btn.setBackgroundResource(R.drawable.btn_option);
            btn.setAllCaps(false);
            btn.setTypeface(android.graphics.Typeface.MONOSPACE);
            
            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = 0;
            params.height = (int) getResources().getDimension(R.dimen.option_btn_height);
            params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            int margin = (int) getResources().getDimension(R.dimen.option_btn_margin);
            params.setMargins(margin, margin, margin, margin);
            btn.setLayoutParams(params);
            
            // Staggered animation for each option - slide from different directions
            int index = optionsGrid.getChildCount();
            btn.setAlpha(0f);
            btn.setScaleX(0.8f);
            btn.setScaleY(0.8f);
            float startX = (index % 2 == 0) ? -100f : 100f;
            btn.setTranslationX(startX);
            btn.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .translationX(0f)
                .setDuration(400)
                .setStartDelay(index * 100L)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.2f))
                .start();
            
            final int finalIndex = optionIndex;
            btn.setOnClickListener(v -> {
                playTypeSound();
                vibrate(15);
                
                // Clear previous selection styling
                for (int i = 0; i < optionsGrid.getChildCount(); i++) {
                    View child = optionsGrid.getChildAt(i);
                    child.setSelected(false);
                    child.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
                }
                
                // Select this button with celebration
                btn.setSelected(true);
                userSelection = (String) btn.getTag();
                selectedAnswerText.setText(getString(R.string.selected_answer_format, userSelection));
                
                // Enhanced button press animation with bounce
                btn.animate()
                    .scaleX(1.1f)
                    .scaleY(1.1f)
                    .setDuration(100)
                    .withEndAction(() -> btn.animate()
                        .scaleX(1.05f)
                        .scaleY(1.05f)
                        .setDuration(100)
                        .start())
                    .start();
                
                if (!currentQuestion.isTheory && currentQuestion.codeSnippet != null) {
                    String preview = currentQuestion.codeSnippet.replace("___", userSelection);
                    codeSnippet.setText(preview);
                }
            });
            optionsGrid.addView(btn);
            optionIndex++;
        }
    }
    
    private void checkAnswer() {
        if (userSelection.isEmpty()) {
            Toast.makeText(this, getString(R.string.toast_select_answer), Toast.LENGTH_SHORT).show();
            playErrorSound();
            return;
        }

        if (userSelection.equals(currentQuestion.expectedAnswer)) {
            // 🎉 CORRECT ANSWER - Full celebration!
            playComputingSound();
            
            // Update streak system
            currentStreak++;
            totalPuzzlesSolved++;
            if (currentStreak > bestStreak) {
                bestStreak = currentStreak;
            }
            updateStreakDisplay();
            
            // Calculate XP based on difficulty + streak bonus
            int baseXp = getXpForDifficulty(currentQuestion.difficulty);
            int streakBonus = Math.min(currentStreak * 5, 50); // Max 50 bonus
            int totalXp = baseXp + streakBonus;
            
            // Animate out question, animate in processing
            questionView.animate().alpha(0f).setDuration(200).withEndAction(() -> {
                questionView.setVisibility(View.GONE);
                processingView.setVisibility(View.VISIBLE);
                processingView.setAlpha(0f);
                processingView.animate().alpha(1f).setDuration(300).start();
            }).start();
            
            processingStatus.setText(getString(R.string.processing_patching));
            
            playerXp += totalXp;
            updateRankAndSector(); 
            
            // Show XP gain animation
            showXpGainAnimation(totalXp);
            
            // Update puzzles solved counter
            if (puzzlesSolvedCount != null) {
                puzzlesSolvedCount.setText(String.valueOf(totalPuzzlesSolved));
            }
            
            // Log with fun message
            String streakMsg = currentStreak > 1 ? " 🔥 STREAK x" + currentStreak + "!" : "";
            logToHud("✅ +" + totalXp + " XP" + streakMsg);

            puzzleRoot.postDelayed(() -> {
                playSuccessSequence();
                
                // Show success feedback with encouraging message
                showSuccessFeedback();
                
                fadeOutPuzzle();
                nativeOnPuzzleSolved();
            }, 1500);

        } else {
            // ❌ WRONG ANSWER - Encouraging feedback
            playErrorSound();
            vibrate(200);
            
            // Reset streak
            currentStreak = 0;
            updateStreakDisplay();
            
            // Show error feedback with animation
            if (feedbackContainer != null) {
                feedbackContainer.setVisibility(View.VISIBLE);
                feedbackContainer.setAlpha(0f);
                feedbackContainer.setTranslationY(-20f);
                
                // Play shake animation from resources
                Animation shakeAnim = AnimationUtils.loadAnimation(this, R.anim.shake_error);
                feedbackContainer.startAnimation(shakeAnim);
                
                feedbackContainer.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(300)
                    .start();
            }
            
            // Set encouraging title
            if (feedbackTitle != null) {
                feedbackTitle.setText(getString(R.string.feedback_title_wrong));
            }
            
            // Show explanation
            feedbackText.setText(currentQuestion.explanation);
            
            // Show encouragement
            if (feedbackEncouragement != null) {
                feedbackEncouragement.setText(getEncouragingMessage(false));
            }
            
            // Shake animation on compile button
            compileButton.animate()
                .translationX(10f)
                .setDuration(50)
                .withEndAction(() -> compileButton.animate()
                    .translationX(-10f)
                    .setDuration(50)
                    .withEndAction(() -> compileButton.animate()
                        .translationX(0f)
                        .setDuration(50)
                        .start())
                    .start())
                .start();
                
            logToHud("❌ " + getString(R.string.log_compile_failed) + " - TRY AGAIN!");
            
            // Show motivational toast
            Toast.makeText(this, getEncouragingMessage(false), Toast.LENGTH_SHORT).show();
        }
    }
    
    private void showSuccessFeedback() {
        // Show enhanced success feedback
        if (feedbackContainer != null) {
            feedbackContainer.setVisibility(View.VISIBLE);
            feedbackContainer.setBackgroundResource(R.drawable.bg_correct_answer);
            
            // Play celebration animation
            Animation celebrateAnim = AnimationUtils.loadAnimation(this, R.anim.celebration_pop);
            feedbackContainer.startAnimation(celebrateAnim);
        }
        
        // Update title with celebration
        if (feedbackTitle != null) {
            feedbackTitle.setText(getString(R.string.feedback_title_correct));
        }
        
        // Show encouraging message
        if (feedbackEncouragement != null) {
            feedbackEncouragement.setText(getEncouragingMessage(true));
        }
        
        // Show fun fact
        if (learningFact != null) {
            learningFact.setVisibility(View.VISIBLE);
            learningFact.setText(getString(R.string.learning_fact_format, getRandomFunFact()));
        }
        
        // Show success emoji animation
        if (successEmoji != null) {
            successEmoji.setVisibility(View.VISIBLE);
            String[] emojis = {"🌟", "⭐", "🏆", "💪", "🚀", "🎯", "💎"};
            successEmoji.setText(emojis[random.nextInt(emojis.length)]);
            Animation bounceAnim = AnimationUtils.loadAnimation(this, R.anim.correct_bounce);
            successEmoji.startAnimation(bounceAnim);
        }
    }
    
    private void playTone(int type, int duration) { if (toneGen != null) toneGen.startTone(type, duration); }
    private void playBootSequence() { if (toneGen == null) return; new Thread(() -> { try { toneGen.startTone(ToneGenerator.TONE_DTMF_C, 150); Thread.sleep(150); toneGen.startTone(ToneGenerator.TONE_DTMF_5, 150); Thread.sleep(150); toneGen.startTone(ToneGenerator.TONE_DTMF_9, 300); } catch (InterruptedException e) {} }).start(); }
    private void playLevelUpSequence() { if (toneGen == null) return; new Thread(() -> { try { toneGen.startTone(ToneGenerator.TONE_DTMF_1, 100); Thread.sleep(100); toneGen.startTone(ToneGenerator.TONE_DTMF_5, 100); Thread.sleep(100); toneGen.startTone(ToneGenerator.TONE_DTMF_8, 100); Thread.sleep(100); toneGen.startTone(ToneGenerator.TONE_DTMF_0, 400); } catch (InterruptedException e) {} }).start(); }
    private void playSuccessSequence() { if (toneGen != null) toneGen.startTone(ToneGenerator.TONE_CDMA_ALERT_INCALL_LITE, 300); }
    private void playPuzzleOpenSound() { if (toneGen != null) toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 100); }
    private void playTypeSound() { if (toneGen != null) toneGen.startTone(ToneGenerator.TONE_CDMA_KEYPAD_VOLUME_KEY_LITE, 20); }
    private void playErrorSound() { if (toneGen != null) toneGen.startTone(ToneGenerator.TONE_SUP_ERROR, 300); }
    private void playComputingSound() { if (toneGen == null) return; new Thread(() -> { try { for(int i=0; i<3; i++) { toneGen.startTone(ToneGenerator.TONE_DTMF_1, 40); Thread.sleep(60); } } catch (InterruptedException e) {} }).start(); }

    private void vibrate(long ms) {
        if (vibrator != null && vibrator.hasVibrator()) {
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vibrator.vibrate(ms);
            }
        }
    }
    public int[] loadTexture(String path) {
        try {
            InputStream is = getAssets().open(path);
            Bitmap bitmap = BitmapFactory.decodeStream(is);
            is.close();

            if (bitmap == null) {
                Log.e(TAG, "Failed to decode bitmap: " + path);
                return null;
            }

            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            int[] pixels = new int[width * height + 2];
            pixels[0] = width;
            pixels[1] = height;

            bitmap.getPixels(pixels, 2, width, 0, 0, width, height);
            
            return pixels;
        } catch (IOException e) {
            Log.e(TAG, "Failed to load texture: " + path, e);
            return null;
        }
    }
    @Override public void onWindowFocusChanged(boolean hasFocus) { super.onWindowFocusChanged(hasFocus); if (hasFocus) hideSystemUi(); }
    private void hideSystemUi() { 
        View decorView = getWindow().getDecorView();
        decorView.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
        );
    }
}
