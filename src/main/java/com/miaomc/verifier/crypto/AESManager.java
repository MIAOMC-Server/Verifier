package com.miaomc.verifier.crypto;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * AES加密管理器
 * 提供AES-GCM模式的加密和解密功能
 */
public class AESManager {

    private static final String AES_ALGORITHM = "AES/GCM/NoPadding";
    private static final int AES_KEY_SIZE = 256;
    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_LENGTH = 16;

    private final SecureRandom secureRandom;

    public AESManager() {
        this.secureRandom = new SecureRandom();
    }

    /**
     * 生成AES密钥
     *
     * @return 生成的AES密钥
     * @throws Exception 密钥生成失败时抛出异常
     */
    public SecretKey generateKey() throws Exception {
        KeyGenerator keyGenerator = KeyGenerator.getInstance("AES");
        keyGenerator.init(AES_KEY_SIZE, secureRandom);
        return keyGenerator.generateKey();
    }

    /**
     * 使用AES加密数据
     *
     * @param plainText 要加密的明文
     * @param secretKey AES密钥
     * @return 加密结果，包含加密数据、IV和AuthTag
     * @throws Exception 加密失败时抛出异常
     */
    public AESEncryptionResult encrypt(String plainText, SecretKey secretKey) throws Exception {
        Cipher cipher = Cipher.getInstance(AES_ALGORITHM);

        // 生成随机IV
        byte[] iv = new byte[GCM_IV_LENGTH];
        secureRandom.nextBytes(iv);
        GCMParameterSpec parameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH * 8, iv);

        cipher.init(Cipher.ENCRYPT_MODE, secretKey, parameterSpec);
        byte[] encryptedWithTag = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

        // 分离加密数据和AuthTag
        // 在GCM模式下，AuthTag附加在加密数据的末尾
        int encryptedDataLength = encryptedWithTag.length - GCM_TAG_LENGTH;
        byte[] encryptedData = new byte[encryptedDataLength];
        byte[] authTag = new byte[GCM_TAG_LENGTH];

        System.arraycopy(encryptedWithTag, 0, encryptedData, 0, encryptedDataLength);
        System.arraycopy(encryptedWithTag, encryptedDataLength, authTag, 0, GCM_TAG_LENGTH);

        return new AESEncryptionResult(
                Base64.getEncoder().encodeToString(encryptedData),
                Base64.getEncoder().encodeToString(iv),
                Base64.getEncoder().encodeToString(authTag)
        );
    }

    /**
     * 使用AES解密数据
     *
     * @param encryptedData Base64编码的加密数据
     * @param secretKey     AES密钥
     * @param ivBase64      Base64编码的IV
     * @param authTagBase64 Base64编码的AuthTag
     * @return 解密后的明文
     * @throws Exception 解密失败时抛出异常
     */
    public String decrypt(String encryptedData, SecretKey secretKey, String ivBase64, String authTagBase64) throws Exception {
        Cipher cipher = Cipher.getInstance(AES_ALGORITHM);

        byte[] iv = Base64.getDecoder().decode(ivBase64);
        GCMParameterSpec parameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH * 8, iv);

        cipher.init(Cipher.DECRYPT_MODE, secretKey, parameterSpec);

        // 重新组合加密数据和AuthTag
        byte[] encryptedBytes = Base64.getDecoder().decode(encryptedData);
        byte[] authTag = Base64.getDecoder().decode(authTagBase64);

        byte[] encryptedWithTag = new byte[encryptedBytes.length + authTag.length];
        System.arraycopy(encryptedBytes, 0, encryptedWithTag, 0, encryptedBytes.length);
        System.arraycopy(authTag, 0, encryptedWithTag, encryptedBytes.length, authTag.length);

        byte[] decryptedBytes = cipher.doFinal(encryptedWithTag);

        return new String(decryptedBytes, StandardCharsets.UTF_8);
    }

    /**
     * 使用AES解密数据（兼容旧版本，不分离AuthTag）
     *
     * @param encryptedData Base64编码的加密数据（包含AuthTag）
     * @param secretKey     AES密钥
     * @param ivBase64      Base64编码的IV
     * @return 解密后的明文
     * @throws Exception 解密失败时抛出异常
     */
    public String decrypt(String encryptedData, SecretKey secretKey, String ivBase64) throws Exception {
        Cipher cipher = Cipher.getInstance(AES_ALGORITHM);

        byte[] iv = Base64.getDecoder().decode(ivBase64);
        GCMParameterSpec parameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH * 8, iv);

        cipher.init(Cipher.DECRYPT_MODE, secretKey, parameterSpec);
        byte[] encryptedBytes = Base64.getDecoder().decode(encryptedData);
        byte[] decryptedBytes = cipher.doFinal(encryptedBytes);

        return new String(decryptedBytes, StandardCharsets.UTF_8);
    }

    /**
     * 从字节数组创建AES密钥
     *
     * @param keyBytes 密钥字节数组
     * @return AES密钥
     */
    public SecretKey createKeyFromBytes(byte[] keyBytes) {
        return new SecretKeySpec(keyBytes, "AES");
    }

    /**
     * AES加密结果封装类
     */
    public static class AESEncryptionResult {
        private final String encryptedData;
        private final String iv;
        private final String authTag;

        public AESEncryptionResult(String encryptedData, String iv, String authTag) {
            this.encryptedData = encryptedData;
            this.iv = iv;
            this.authTag = authTag;
        }

        // 兼容旧版本构造函数
        public AESEncryptionResult(String encryptedData, String iv) {
            this.encryptedData = encryptedData;
            this.iv = iv;
            this.authTag = null;
        }

        public String getEncryptedData() {
            return encryptedData;
        }

        public String getIv() {
            return iv;
        }

        public String getAuthTag() {
            return authTag;
        }
    }
}
