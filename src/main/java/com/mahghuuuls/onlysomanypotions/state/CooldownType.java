package com.mahghuuuls.onlysomanypotions.state;

import java.util.Locale;

public enum CooldownType {
    DRINKING("drinking"),
    HEALING("healing"),
    MANA("mana");

    private final String key;

    CooldownType(String key) {
        this.key = key;
    }

    public String getKey() {
        return key;
    }

    public static CooldownType fromKey(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        for (CooldownType type : values()) {
            if (type.key.equals(normalized)) {
                return type;
            }
        }
        return null;
    }
}
