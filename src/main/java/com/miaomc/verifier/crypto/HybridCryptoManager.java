package com.miaomc.verifier.crypto;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 混合加密管理器
 * 提供RSA-AES混合加密解决方案
 */
public class HybridCryptoManager {

    private final RSAManager rsaManager;
    private final AESManager aesManager;

    public HybridCryptoManager(RSAManager rsaManager) {
        this.rsaManager = rsaManager;
        this.aesManager = new AESManager();
    }

    /**
     * 使用RSA-AES混合加密数据
     *
     * @param plainText 要加密的明文
     * @return 包含加密数据和加密密钥的Base64编码JSON字符串
     * @throws Exception 加密失败时抛出异常
     */
    public String encrypt(String plainText) throws Exception {
        if (!rsaManager.areKeysLoaded()) {
            throw new IllegalStateException("RSA密钥未加载");
        }

        // 1. 生成AES密钥
        SecretKey aesKey = aesManager.generateKey();

        // 2. 使用AES加密数据
        AESManager.AESEncryptionResult aesResult = aesManager.encrypt(plainText, aesKey);

        // 3. 使用RSA加密AES密钥
        String encryptedAESKey = rsaManager.encryptAESKey(aesKey);

        // 4. 创建JSON包装，包含分离的AuthTag
        JsonObject jsonWrapper = new JsonObject();
        jsonWrapper.addProperty("encryptedData", aesResult.getEncryptedData());
        jsonWrapper.addProperty("encryptedKey", encryptedAESKey);
        jsonWrapper.addProperty("iv", aesResult.getIv());
        jsonWrapper.addProperty("authTag", aesResult.getAuthTag());
        jsonWrapper.addProperty("algorithmVersion", "1.0");
        jsonWrapper.addProperty("pluginVersion", this.getClass().getPackage().getImplementationVersion());

        // 5. 返回Base64编码的JSON
        String jsonString = jsonWrapper.toString();
        return Base64.getEncoder().encodeToString(jsonString.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 解密RSA-AES混合加密的数据
     *
     * @param encryptedBase64 Base64编码的加密JSON数据
     * @return 解密后的明文
     * @throws Exception 解密失败时抛出异常
     */
    public String decrypt(String encryptedBase64) throws Exception {
        if (!rsaManager.areKeysLoaded()) {
            throw new IllegalStateException("RSA密钥未加载");
        }

        // 1. 解码Base64并解析JSON
        String jsonString = new String(Base64.getDecoder().decode(encryptedBase64), StandardCharsets.UTF_8);
        JsonObject jsonObject = JsonParser.parseString(jsonString).getAsJsonObject();

        // 2. 验证算法和版本
        String algorithm = jsonObject.get("algorithm").getAsString();
        if (!"RSA-AES-GCM".equals(algorithm)) {
            throw new IllegalArgumentException("不支持的加密算法: " + algorithm);
        }

        // 3. 提取数据
        String encryptedData = jsonObject.get("encryptedData").getAsString();
        String iv = jsonObject.get("iv").getAsString();
        String encryptedAESKey = jsonObject.get("encryptedKey").getAsString();

        // 4. 使用RSA解密AES密钥
        SecretKey aesKey = rsaManager.decryptAESKey(encryptedAESKey);

        // 5. 检查是否有分离的AuthTag
        String authTag = null;
        if (jsonObject.has("authTag")) {
            authTag = jsonObject.get("authTag").getAsString();
        }

        // 6. 使用AES解密数据
        if (authTag != null) {
            // 新格式：使用分离的AuthTag
            return aesManager.decrypt(encryptedData, aesKey, iv, authTag);
        } else {
            // 旧格式：AuthTag包含在加密数据中（向后兼容）
            return aesManager.decrypt(encryptedData, aesKey, iv);
        }
    }

    /**
     * 检查是否可以进行加密操作
     *
     * @return 如果RSA密钥已加载则返回true
     */
    public boolean isReady() {
        return rsaManager.areKeysLoaded();
    }

    /**
     * 获取加密信息
     *
     * @return 加密配置信息
     */
    public String getEncryptionInfo() {
        return String.format("RSA-AES混合加密 (RSA: %s, AES: 256位GCM)",
                rsaManager.getKeyInfo());
    }
}
