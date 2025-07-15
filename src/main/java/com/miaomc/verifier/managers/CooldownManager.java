package com.miaomc.verifier.managers;

import com.miaomc.verifier.Verifier;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CooldownManager {
    private final Verifier plugin;
    private final Map<UUID, Long> cooldowns;
    private final long cooldownDuration;

    public CooldownManager(Verifier plugin) {
        this.plugin = plugin;
        this.cooldowns = new HashMap<>();
        this.cooldownDuration = plugin.getConfig().getLong("settings.cooldown", 120) * 1000; // 转换为毫秒
    }

    public boolean isOnCooldown(UUID playerUUID) {
        if (!cooldowns.containsKey(playerUUID)) {
            return false;
        }

        long lastUsed = cooldowns.get(playerUUID);
        long currentTime = System.currentTimeMillis();

        if (currentTime - lastUsed >= cooldownDuration) {
            cooldowns.remove(playerUUID);
            return false;
        }

        return true;
    }

    public void setCooldown(UUID playerUUID) {
        cooldowns.put(playerUUID, System.currentTimeMillis());
    }

    public long getRemainingCooldown(UUID playerUUID) {
        if (!cooldowns.containsKey(playerUUID)) {
            return 0;
        }

        long lastUsed = cooldowns.get(playerUUID);
        long currentTime = System.currentTimeMillis();
        long elapsed = currentTime - lastUsed;

        return Math.max(0, (cooldownDuration - elapsed) / 1000); // 返回秒数
    }

    public void clearCooldown(UUID playerUUID) {
        cooldowns.remove(playerUUID);
    }

    public void clearAllCooldowns() {
        cooldowns.clear();
    }
}
