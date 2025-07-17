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
     * @return 加密结果，包含加密数据和IV
     * @throws Exception 加密失败时抛出异常
     */
    public AESEncryptionResult encrypt(String plainText, SecretKey secretKey) throws Exception {
        Cipher cipher = Cipher.getInstance(AES_ALGORITHM);

        // 生成随机IV
        byte[] iv = new byte[GCM_IV_LENGTH];
        secureRandom.nextBytes(iv);
        GCMParameterSpec parameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH * 8, iv);

        cipher.init(Cipher.ENCRYPT_MODE, secretKey, parameterSpec);
        byte[] encryptedBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

        return new AESEncryptionResult(
                Base64.getEncoder().encodeToString(encryptedBytes),
                Base64.getEncoder().encodeToString(iv)
        );
    }

    /**
     * 使用AES解密数据
     *
     * @param encryptedData Base64编码的加密数据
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

        public AESEncryptionResult(String encryptedData, String iv) {
            this.encryptedData = encryptedData;
            this.iv = iv;
        }

        public String getEncryptedData() {
            return encryptedData;
        }

        public String getIv() {
            return iv;
        }
    }
}
