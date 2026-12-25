package com.itmecasey.oi.health;

/** The seven parts of a body, each with its health as a share of the whole body's maximum. */
public enum Part {
    HEAD(.35), CHEST(.85), STOMACH(.70), LEFT_ARM(.60), RIGHT_ARM(.60), LEFT_LEG(.65), RIGHT_LEG(.65);

    public final double share;

    Part(double share) {
        this.share = share;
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
