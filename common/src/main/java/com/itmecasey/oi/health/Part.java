package com.itmecasey.oi.health;

/** The seven parts of a body, each with its health as a share of the whole body's maximum. */
public enum Part {
    HEAD, CHEST, STOMACH, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG;

    /** This part's health as a share of the whole body's maximum. */
    public double share() {
        return switch (this) {
            case HEAD -> Tuning.headHealth.getAsDouble();
            case CHEST -> Tuning.chestHealth.getAsDouble();
            case STOMACH -> Tuning.stomachHealth.getAsDouble();
            case LEFT_ARM, RIGHT_ARM -> Tuning.armHealth.getAsDouble();
            case LEFT_LEG, RIGHT_LEG -> Tuning.legHealth.getAsDouble();
        };
    }

    /** Death when one of these is at zero. */
    public boolean vital() {
        return this == HEAD || this == CHEST;
    }

    public boolean arm() {
        return this == LEFT_ARM || this == RIGHT_ARM;
    }

    public boolean leg() {
        return this == LEFT_LEG || this == RIGHT_LEG;
    }

    public String key() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
