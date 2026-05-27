package com.miaomc.verifier.managers;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.miaomc.verifier.Verifier;
import com.miaomc.verifier.crypto.HybridCryptoManager;
import com.miaomc.verifier.utils.DebugLogger;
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
    private final HybridCryptoManager hybridCryptoManager;
    private final DebugLogger debugLogger;

    public TokenManager(Verifier plugin) {
        this.plugin = plugin;
        this.gson = new Gson();
        this.random = new SecureRandom();
        this.hybridCryptoManager = new HybridCryptoManager(plugin.getRsaManager());
        this.debugLogger = new DebugLogger(plugin);
    }

    public String generateAuthLink(Player player, String action) throws Exception {
        // 检查加密组件是否准备就绪
        if (!hybridCryptoManager.isReady()) {
            throw new IllegalStateException("加密系统未准备就绪，请先生成RSA密钥");
        }

        // 生成随机token
        String token = generateRandomToken();
        String tokenUuid = UUID.randomUUID().toString();

        // 计算过期时间
        long expiredTime = plugin.getConfig().getLong("settings.expired_time", 300);
        Timestamp expireAt = new Timestamp(System.currentTimeMillis() + (expiredTime * 1000));

        // Debug: 令牌生成信息
        debugLogger.debug(DebugLogger.DebugType.TOKEN_GENERATION,
                new DebugLogger.TokenGenerationData(
                        player.getUniqueId().toString(),
                        action,
                        tokenUuid,
                        token,
                        expireAt.toString()
                ));

        // 插入数据库
        insertTokenToDatabase(tokenUuid, player.getUniqueId().toString(), action, token, expireAt);

        // 生成JSON数据（不包含token）
        JsonObject jsonData = new JsonObject();
        jsonData.addProperty("token_uuid", tokenUuid);
        jsonData.addProperty("player_name", player.getName());
        jsonData.addProperty("player_uuid", player.getUniqueId().toString());
        jsonData.addProperty("action", action);
        jsonData.addProperty("expire_at", expireAt.getTime());

        // 转换为Base64
        String jsonString = gson.toJson(jsonData);

        // Debug: JSON数据
        debugLogger.debug(DebugLogger.DebugType.JSON_DATA, jsonString);

        String base64Data = Base64.getEncoder().encodeToString(jsonString.getBytes(StandardCharsets.UTF_8));

        // Debug: Base64编码
        debugLogger.debug(DebugLogger.DebugType.BASE64_ENCODING,
                new DebugLogger.Base64Data(jsonString, base64Data));

        // 计算hash
        String hash = calculateHash(base64Data, token);

        // 使用新的RSA-AES混合加密
        String encryptedData = hybridCryptoManager.encrypt(base64Data);

        // Debug: 加密过程
        debugLogger.debug(DebugLogger.DebugType.ENCRYPTION,
                new DebugLogger.EncryptionData("RSA-AES混合加密", base64Data, encryptedData));

        // 生成最终URL - 现在{data}直接是加密后的Base64 JSON
        String endpoint = plugin.getConfig().getString("settings.endpoint", "https://localhost/verify?data={data}&hash={hash}");
        String finalUrl = endpoint
                .replace("{data}", encryptedData)  // 直接使用加密后的Base64 JSON
                .replace("{hash}", hash);

        // Debug: URL生成
        debugLogger.debug(DebugLogger.DebugType.URL_GENERATION,
                new DebugLogger.UrlGenerationData(endpoint, encryptedData, hash, finalUrl));

        return finalUrl;
    }

    /**
     * 解密验证数据（用于服务端验证）
     *
     * @param encryptedData 加密的数据
     * @return 解密后的JSON字符串
     * @throws Exception 解密失败时抛出异常
     */
    public String decryptVerificationData(String encryptedData) throws Exception {
        String decryptedData = hybridCryptoManager.decrypt(encryptedData);

        // Debug: 解密过程
        debugLogger.debug(DebugLogger.DebugType.ENCRYPTION,
                new DebugLogger.EncryptionData("RSA-AES混合解密", encryptedData, decryptedData));

        return decryptedData;
    }

    /**
     * 获取加密信息
     *
     * @return 当前使用的加密配置信息
     */
    public String getEncryptionInfo() {
        return hybridCryptoManager.getEncryptionInfo();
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

        String hashResult = hexString.toString();

        // Debug: 哈希计算
        debugLogger.debug(DebugLogger.DebugType.HASH_CALCULATION,
                new DebugLogger.HashCalculationData(base64Data, token, salt, dataToHash, hashResult));

        return hashResult;
    }

    private void insertTokenToDatabase(String tokenUuid, String playerUuid, String action, String token, Timestamp expiresAt) throws Exception {
        String tableName = plugin.getConfig().getString("database.table_name", "verifier");
        String sql = "INSERT INTO " + tableName + " (token_uuid, player_uuid, action, token, status, is_used, expire_at) VALUES (?, ?, ?, ?, ?, ?, ?)";

        // Debug: 数据库操作
        debugLogger.debug(DebugLogger.DebugType.DATABASE_OPERATION,
                new DebugLogger.DatabaseOperationData("INSERT", sql,
                        String.format("tokenUuid=%s, playerUuid=%s, action=%s, token=%s",
                                tokenUuid, playerUuid, action, token)));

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

            // Debug: 数据库操作结果
            debugLogger.debug(DebugLogger.DebugType.DATABASE_OPERATION, "Token插入数据库成功: " + tokenUuid);
        }
    }

    public boolean validateToken(String tokenUuid, String token) throws Exception {
        String tableName = plugin.getConfig().getString("database.table_name", "verifier");
        String sql = "SELECT * FROM " + tableName + " WHERE token_uuid = ? AND token = ? AND is_used = FALSE AND expire_at > NOW()";

        // Debug: 数据库验证操作
        debugLogger.debug(DebugLogger.DebugType.DATABASE_OPERATION,
                new DebugLogger.DatabaseOperationData("SELECT", sql,
                        String.format("tokenUuid=%s, token=%s", tokenUuid, token)));

        try (Connection connection = plugin.getDatabaseManager().getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setString(1, tokenUuid);
            stmt.setString(2, token);

            boolean isValid = stmt.executeQuery().next();

            // Debug: 验证结果
            debugLogger.debug(DebugLogger.DebugType.VALIDATION,
                    new DebugLogger.ValidationData("Token验证", isValid,
                            String.format("tokenUuid: %s, token: %s", tokenUuid, token)));

            return isValid;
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
