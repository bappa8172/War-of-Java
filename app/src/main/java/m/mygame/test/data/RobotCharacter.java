package m.mygame.test.data;

public class RobotCharacter {
    private String name;
    private int powerLevel;
    private boolean isCloakActive;
    private String armorType;
    private String weapon;

    public RobotCharacter() {
        this.name = "Aura Sentinel";
        this.powerLevel = 100;
        this.isCloakActive = true;
        this.armorType = "Titanium-Chrome";
        this.weapon = "Energy Staff";
    }

    public String getName() { return name; }
    public int getPowerLevel() { return powerLevel; }
    public boolean isCloakActive() { return isCloakActive; }
    public String getArmorType() { return armorType; }
    public String getWeapon() { return weapon; }

    // Function to handle energy usage
    public boolean useStaffAbility() {
        if (powerLevel >= 10) {
            powerLevel -= 10;
            return true;
        }
        return false;
    }
    
    public void recharge() {
        if (powerLevel < 100) {
            powerLevel += 5;
            if (powerLevel > 100) powerLevel = 100;
        }
    }
}