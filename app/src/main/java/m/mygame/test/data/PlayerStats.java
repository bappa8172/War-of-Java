package m.mygame.test.data;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "player_stats")
public class PlayerStats {
    @PrimaryKey
    public int id = 1;

    public int xp;
    public int rankIndex;
    public int puzzlesSolved;
    public int currentSector; // 1 = Basics, 2 = Logic, 3 = Loops
    
    // 🏆 New gamification fields
    public int bestStreak;
    public int totalGamesPlayed;
    public int achievementsUnlocked;
    
    public boolean soundEnabled;
    public boolean vibrationEnabled;

    public PlayerStats() {
        this.xp = 0;
        this.rankIndex = 0;
        this.puzzlesSolved = 0;
        this.currentSector = 1;
        this.bestStreak = 0;
        this.totalGamesPlayed = 0;
        this.achievementsUnlocked = 0;
        this.soundEnabled = true;
        this.vibrationEnabled = true;
    }
}