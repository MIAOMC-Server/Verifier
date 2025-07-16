package com.miaomc.verifier.managers;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.miaomc.verifier.Verifier;
import org.bukkit.entity.Player;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.util.Base64;
import java.util.UUID;

public class TokenManager {
    private final Verifier plugin;
    private final Gson gson;
    private final SecureRandom random;

    public TokenManager(Verifier plugin) {
        this.plugin = plugin;
        this.gson = new Gson();
        this.random = new SecureRandom();
    }

    public String generateAuthLink(Player player, String action) throws Exception {
        // 生成随机token
        String token = generateRandomToken();
        if (plugin.getConfig().getBoolean("settings.debug", false)) {
            plugin.getLogger().info("Generated token: \n" + token);
        }
        String tokenUuid = UUID.randomUUID().toString();

        // 计算过期时间
        long expiredTime = plugin.getConfig().getLong("settings.expired_time", 300);
        Timestamp expiresAt = new Timestamp(System.currentTimeMillis() + (expiredTime * 1000));

        // 插入数据库
        insertTokenToDatabase(tokenUuid, player.getUniqueId().toString(), action, token, expiresAt);

        // 生成JSON数据（不包含token）
        JsonObject jsonData = new JsonObject();
        jsonData.addProperty("token_uuid", tokenUuid);
        jsonData.addProperty("player_uuid", player.getUniqueId().toString());
        jsonData.addProperty("action", action);
        jsonData.addProperty("expires_at", expiresAt.getTime());
        if (plugin.getConfig().getBoolean("settings.debug", false)) {
            plugin.getLogger().info("Generated JSON data: \n" + jsonData.toString());
        }
        // 转换为Base64
        String jsonString = gson.toJson(jsonData);
        String base64Data = Base64.getEncoder().encodeToString(jsonString.getBytes(StandardCharsets.UTF_8));
        if (plugin.getConfig().getBoolean("settings.debug", false)) {
            plugin.getLogger().info("Base64 encoded data: \n" + base64Data);
        }

        // 计算hash：base64 + token + salt
        String hash = calculateHash(base64Data, token);
        if (plugin.getConfig().getBoolean("settings.debug", false)) {
            plugin.getLogger().info("Calculated hash: \n" + hash);
        }

        // RSA加密
        String encryptedData = plugin.getRsaManager().encryptWithPublicKey(base64Data);
        if (plugin.getConfig().getBoolean("settings.debug", false)) {
            plugin.getLogger().info("Encrypted data: \n" + encryptedData);
        }

        // 生成最终URL
        String endpoint = plugin.getConfig().getString("settings.endpoint", "https://localhost/verify?data={data}&hash={hash}");
        String finalUrl = endpoint
                .replace("{data}", Base64.getEncoder().encodeToString(encryptedData.getBytes(StandardCharsets.UTF_8)))
                .replace("{hash}", hash);

        return finalUrl;
    }

    private String generateRandomToken() {
        int tokenLength = plugin.getConfig().getInt("settings.token_length", 12);
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        StringBuilder token = new StringBuilder();

        for (int i = 0; i < tokenLength; i++) {
            token.append(chars.charAt(random.nextInt(chars.length())));
        }

        return token.toString();
    }

    private String calculateHash(String base64Data, String token) throws Exception {
        String salt = plugin.getConfig().getString("settings.salt", "abc123");
        String dataToHash = base64Data + token + salt;
        if (plugin.getConfig().getBoolean("settings.debug", false)) {
            plugin.getLogger().info("Data to hash: \n" + dataToHash);
        }

        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hashBytes = digest.digest(dataToHash.getBytes(StandardCharsets.UTF_8));

        StringBuilder hexString = new StringBuilder();
        for (byte b : hashBytes) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) {
                hexString.append('0');
            }
            hexString.append(hex);
        }

        return hexString.toString();
    }

    private void insertTokenToDatabase(String tokenUuid, String playerUuid, String action, String token, Timestamp expiresAt) throws Exception {
        String tableName = plugin.getConfig().getString("database.table_name", "verifier");
        String sql = "INSERT INTO " + tableName + " (token_uuid, player_uuid, action, token, status, is_used, expires_at) VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection connection = plugin.getDatabaseManager().getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setString(1, tokenUuid);
            stmt.setString(2, playerUuid);
            stmt.setString(3, action);
            stmt.setString(4, token);
            stmt.setString(5, "pending");
            stmt.setBoolean(6, false);
            stmt.setTimestamp(7, expiresAt);

            stmt.executeUpdate();
        }
    }

    public boolean validateToken(String tokenUuid, String token) throws Exception {
        String tableName = plugin.getConfig().getString("database.table_name", "verifier");
        String sql = "SELECT * FROM " + tableName + " WHERE token_uuid = ? AND token = ? AND is_used = FALSE AND expires_at > NOW()";

        try (Connection connection = plugin.getDatabaseManager().getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setString(1, tokenUuid);
            stmt.setString(2, token);

            return stmt.executeQuery().next();
        }
    }

    public void markTokenAsUsed(String tokenUuid) throws Exception {
        String tableName = plugin.getConfig().getString("database.table_name", "verifier");
        String sql = "UPDATE " + tableName + " SET is_used = TRUE, status = 'used', update_at = NOW() WHERE token_uuid = ?";

        try (Connection connection = plugin.getDatabaseManager().getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setString(1, tokenUuid);
            stmt.executeUpdate();
        }
    }
}
