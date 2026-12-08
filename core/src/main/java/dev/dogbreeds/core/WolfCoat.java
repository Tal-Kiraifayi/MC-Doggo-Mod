package dev.dogbreeds.core;

import java.util.Locale;
import java.util.Objects;

public enum WolfCoat {
    PALE, WOODS, ASHEN, BLACK, CHESTNUT, RUSTY, SPOTTED, STRIPED, SNOWY;

    public String vanillaId() {
        return "minecraft:" + name().toLowerCase(Locale.ROOT);
    }

    /**
     * Accepts a vanilla registry ID or its unqualified path, such as "minecraft:pale" or "pale".
     */
    public static WolfCoat fromVanillaId(String id) {
        Objects.requireNonNull(id, "id");
        String qualified = id.indexOf(':') < 0 ? "minecraft:" + id : id;
        for (WolfCoat coat : values()) {
            if (coat.vanillaId().equals(qualified)) {
                return coat;
            }
        }
        throw new IllegalArgumentException("Unsupported wolf coat: " + id);
    }
}
