package com.miaomc.verifier.utils;

import com.miaomc.verifier.Verifier;

/**
 * Debug日志工具类
 * 用于在debug模式下输出详细的加密和验证过程信息
 */
public class DebugLogger {
    private final Verifier plugin;
    private static final String SEPARATOR = "========================";

    // ANSI颜色代码
    private static final String RESET = "\u001B[0m";
    private static final String RED = "\u001B[31m";
    private static final String GREEN = "\u001B[32m";
    private static final String YELLOW = "\u001B[33m";
    private static final String BLUE = "\u001B[34m";
    private static final String PURPLE = "\u001B[35m";
    private static final String CYAN = "\u001B[36m";
    private static final String WHITE = "\u001B[37m";
    private static final String BOLD = "\u001B[1m";

    public enum DebugType {
        TOKEN_GENERATION("令牌生成", CYAN),
        JSON_DATA("JSON数据", GREEN),
        BASE64_ENCODING("Base64编码", YELLOW),
        HASH_CALCULATION("哈希计算", PURPLE),
        ENCRYPTION("加密过程", BLUE),
        URL_GENERATION("URL生成", WHITE),
        DATABASE_OPERATION("数据库操作", RED),
        VALIDATION("验证过程", GREEN);

        private final String displayName;
        private final String color;

        DebugType(String displayName, String color) {
            this.displayName = displayName;
            this.color = color;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getColor() {
            return color;
        }
    }

    public DebugLogger(Verifier plugin) {
        this.plugin = plugin;
    }

    /**
     * 检查是否启用了debug模式
     */
    public boolean isDebugEnabled() {
        return plugin.getConfig().getBoolean("settings.debug_mode", false);
    }

    /**
     * 输出debug信息
     *
     * @param type debug类型
     * @param data 要输出的数据
     */
    public void debug(DebugType type, Object data) {
        if (!isDebugEnabled()) {
            return;
        }

        String coloredSeparator = type.getColor() + SEPARATOR + RESET;
        String coloredTitle = type.getColor() + BOLD + "[DEBUG - " + type.getDisplayName() + "]" + RESET;

        plugin.getLogger().info(coloredSeparator);
        plugin.getLogger().info(coloredTitle);

        switch (type) {
            case TOKEN_GENERATION:
                debugTokenGeneration(data);
                break;
            case JSON_DATA:
                debugJsonData(data);
                break;
            case BASE64_ENCODING:
                debugBase64Encoding(data);
                break;
            case HASH_CALCULATION:
                debugHashCalculation(data);
                break;
            case ENCRYPTION:
                debugEncryption(data);
                break;
            case URL_GENERATION:
                debugUrlGeneration(data);
                break;
            case DATABASE_OPERATION:
                debugDatabaseOperation(data);
                break;
            case VALIDATION:
                debugValidation(data);
                break;
        }

        plugin.getLogger().info(coloredSeparator);
    }

    /**
     * 输出简单的debug信息
     */
    public void debug(DebugType type, String message) {
        if (!isDebugEnabled()) {
            return;
        }

        String coloredMessage = type.getColor() + "[DEBUG - " + type.getDisplayName() + "] " + message + RESET;
        plugin.getLogger().info(coloredMessage);
    }

    private void debugTokenGeneration(Object data) {
        if (data instanceof TokenGenerationData) {
            TokenGenerationData tokenData = (TokenGenerationData) data;
            plugin.getLogger().info(GREEN + "玩家UUID: " + tokenData.playerUuid + RESET);
            plugin.getLogger().info(GREEN + "操作类型: " + tokenData.action + RESET);
            plugin.getLogger().info(GREEN + "令牌UUID: " + tokenData.tokenUuid + RESET);
            plugin.getLogger().info(YELLOW + "生成的令牌: " + tokenData.token + RESET);
            plugin.getLogger().info(BLUE + "过期时间: " + tokenData.expireAt + RESET);
        } else {
            plugin.getLogger().info(WHITE + data.toString() + RESET);
        }
    }

    private void debugJsonData(Object data) {
        if (data instanceof String) {
            String jsonString = (String) data;
            plugin.getLogger().info(GREEN + "明文JSON数据:" + RESET);
            // 简单的JSON格式化
            String formattedJson = formatJson(jsonString);
            plugin.getLogger().info(WHITE + formattedJson + RESET);
        } else {
            plugin.getLogger().info(WHITE + data.toString() + RESET);
        }
    }

    private void debugBase64Encoding(Object data) {
        if (data instanceof Base64Data) {
            Base64Data base64Data = (Base64Data) data;
            plugin.getLogger().info(YELLOW + "原始数据: " + base64Data.originalData + RESET);
            plugin.getLogger().info(YELLOW + "Base64编码后: " + base64Data.encodedData + RESET);
            plugin.getLogger().info(BLUE + "数据长度: " + base64Data.originalData.length() + " -> " + base64Data.encodedData.length() + RESET);
        } else {
            plugin.getLogger().info(WHITE + data.toString() + RESET);
        }
    }

    private void debugHashCalculation(Object data) {
        if (data instanceof HashCalculationData) {
            HashCalculationData hashData = (HashCalculationData) data;
            plugin.getLogger().info(PURPLE + "Base64数据: " + hashData.base64Data + RESET);
            plugin.getLogger().info(PURPLE + "令牌: " + hashData.token + RESET);
            plugin.getLogger().info(PURPLE + "盐值: " + hashData.salt + RESET);
            plugin.getLogger().info(YELLOW + "待哈希字符串: " + hashData.dataToHash + RESET);
            plugin.getLogger().info(RED + "SHA-256哈希值: " + hashData.hashResult + RESET);
        } else {
            plugin.getLogger().info(WHITE + data.toString() + RESET);
        }
    }

    private void debugEncryption(Object data) {
        if (data instanceof EncryptionData) {
            EncryptionData encData = (EncryptionData) data;
            plugin.getLogger().info(BLUE + "加密算法: " + encData.algorithm + RESET);
            plugin.getLogger().info(BLUE + "明文数据: " + encData.plainText + RESET);
            plugin.getLogger().info(CYAN + "密文数据: " + encData.cipherText + RESET);
            plugin.getLogger().info(GREEN + "数据长度: " + encData.plainText.length() + " -> " + encData.cipherText.length() + RESET);
        } else {
            plugin.getLogger().info(WHITE + data.toString() + RESET);
        }
    }

    private void debugUrlGeneration(Object data) {
        if (data instanceof UrlGenerationData) {
            UrlGenerationData urlData = (UrlGenerationData) data;
            plugin.getLogger().info(WHITE + "URL模板: " + urlData.template + RESET);
            plugin.getLogger().info(CYAN + "加密数据: " + urlData.encryptedData + RESET);
            plugin.getLogger().info(PURPLE + "哈希值: " + urlData.hash + RESET);
            plugin.getLogger().info(GREEN + "最终URL: " + urlData.finalUrl + RESET);
        } else {
            plugin.getLogger().info(WHITE + data.toString() + RESET);
        }
    }

    private void debugDatabaseOperation(Object data) {
        if (data instanceof DatabaseOperationData) {
            DatabaseOperationData dbData = (DatabaseOperationData) data;
            plugin.getLogger().info(RED + "操作类型: " + dbData.operation + RESET);
            plugin.getLogger().info(RED + "SQL语句: " + dbData.sql + RESET);
            plugin.getLogger().info(YELLOW + "参数: " + dbData.parameters + RESET);
        } else {
            plugin.getLogger().info(WHITE + data.toString() + RESET);
        }
    }

    private void debugValidation(Object data) {
        if (data instanceof ValidationData) {
            ValidationData valData = (ValidationData) data;
            plugin.getLogger().info(GREEN + "验证类型: " + valData.validationType + RESET);
            plugin.getLogger().info(GREEN + "验证结果: " + (valData.result ? "通过" : "失败") + RESET);
            plugin.getLogger().info(WHITE + "详细信息: " + valData.details + RESET);
        } else {
            plugin.getLogger().info(WHITE + data.toString() + RESET);
        }
    }

    /**
     * 简单的JSON格式化
     */
    private String formatJson(String json) {
        // 简单的JSON美化，添加换行和缩进
        return json.replace(",", ",\n  ")
                .replace("{", "{\n  ")
                .replace("}", "\n}");
    }

    // 数据类定义
    public static class TokenGenerationData {
        public final String playerUuid;
        public final String action;
        public final String tokenUuid;
        public final String token;
        public final String expireAt;

        public TokenGenerationData(String playerUuid, String action, String tokenUuid, String token, String expireAt) {
            this.playerUuid = playerUuid;
            this.action = action;
            this.tokenUuid = tokenUuid;
            this.token = token;
            this.expireAt = expireAt;
        }
    }

    public static class Base64Data {
        public final String originalData;
        public final String encodedData;

        public Base64Data(String originalData, String encodedData) {
            this.originalData = originalData;
            this.encodedData = encodedData;
        }
    }

    public static class HashCalculationData {
        public final String base64Data;
        public final String token;
        public final String salt;
        public final String dataToHash;
        public final String hashResult;

        public HashCalculationData(String base64Data, String token, String salt, String dataToHash, String hashResult) {
            this.base64Data = base64Data;
            this.token = token;
            this.salt = salt;
            this.dataToHash = dataToHash;
            this.hashResult = hashResult;
        }
    }

    public static class EncryptionData {
        public final String algorithm;
        public final String plainText;
        public final String cipherText;

        public EncryptionData(String algorithm, String plainText, String cipherText) {
            this.algorithm = algorithm;
            this.plainText = plainText;
            this.cipherText = cipherText;
        }
    }

    public static class UrlGenerationData {
        public final String template;
        public final String encryptedData;
        public final String hash;
        public final String finalUrl;

        public UrlGenerationData(String template, String encryptedData, String hash, String finalUrl) {
            this.template = template;
            this.encryptedData = encryptedData;
            this.hash = hash;
            this.finalUrl = finalUrl;
        }
    }

    public static class DatabaseOperationData {
        public final String operation;
        public final String sql;
        public final String parameters;

        public DatabaseOperationData(String operation, String sql, String parameters) {
            this.operation = operation;
            this.sql = sql;
            this.parameters = parameters;
        }
    }

    public static class ValidationData {
        public final String validationType;
        public final boolean result;
        public final String details;

        public ValidationData(String validationType, boolean result, String details) {
            this.validationType = validationType;
            this.result = result;
            this.details = details;
        }
    }
}
