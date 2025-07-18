package com.miaomc.verifier.crypto;

import com.miaomc.verifier.Verifier;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.OAEPParameterSpec;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.logging.Logger;

public class RSAManager {
    private final Verifier plugin;
    private final Logger logger;
    private final File keysDir;
    private final File privateKeyFile;
    private final File publicKeyFile;

    // 支持的RSA密钥位数
    private static final List<Integer> SUPPORTED_KEY_SIZES = Arrays.asList(1024, 2048, 3072, 4096);
    private static final int DEFAULT_KEY_SIZE = 2048;

    // RSA配置
    private static final String RSA_ALGORITHM = "RSA/ECB/OAEPPadding";

    private KeyPair keyPair;
    private boolean keysLoaded = false;
    private int currentKeySize = DEFAULT_KEY_SIZE;

    public RSAManager(Verifier plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.keysDir = new File(plugin.getDataFolder(), "keys");
        this.privateKeyFile = new File(keysDir, "private.key");
        this.publicKeyFile = new File(keysDir, "public.key");
    }

    public void initialize() {
        if (!keysDir.exists()) {
            keysDir.mkdirs();
        }

        if (privateKeyFile.exists() && publicKeyFile.exists()) {
            loadKeys();
        } else {
            logger.warning("RSA密钥文件不存在，请使用 /verifier keygen 生成密钥");
        }
    }

    public boolean generateKeyPair() {
        try {
            // 获取配置的密钥位数
            int configuredKeySize = plugin.getConfig().getInt("settings.rsa_key_size", DEFAULT_KEY_SIZE);
            int keySize = validateKeySize(configuredKeySize);

            if (keySize != configuredKeySize) {
                logger.warning("配置的RSA密钥位数 " + configuredKeySize + " 不被支持，使用默认值 " + keySize + " 位");
                logger.warning("支持的密钥位数: " + SUPPORTED_KEY_SIZES);
            }

            logger.info("正在生成 " + keySize + " 位RSA密钥对...");

            KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA");
            keyPairGenerator.initialize(keySize);
            keyPair = keyPairGenerator.generateKeyPair();
            currentKeySize = keySize;

            // 保存私钥
            byte[] privateKeyBytes = keyPair.getPrivate().getEncoded();
            String privateKeyBase64 = Base64.getEncoder().encodeToString(privateKeyBytes);
            writeKeyToFile(privateKeyFile, privateKeyBase64, "PRIVATE");

            // 保存公钥
            byte[] publicKeyBytes = keyPair.getPublic().getEncoded();
            String publicKeyBase64 = Base64.getEncoder().encodeToString(publicKeyBytes);
            writeKeyToFile(publicKeyFile, publicKeyBase64, "PUBLIC");

            keysLoaded = true;
            logger.info("RSA密钥对生成并保存成功 (" + keySize + " 位)");
            return true;

        } catch (Exception e) {
            logger.severe("生成RSA密钥对失败: " + e.getMessage());
            return false;
        }
    }

    private int validateKeySize(int keySize) {
        if (SUPPORTED_KEY_SIZES.contains(keySize)) {
            return keySize;
        }
        return DEFAULT_KEY_SIZE;
    }

    private void writeKeyToFile(File file, String keyData, String keyType) throws IOException {
        try (FileWriter writer = new FileWriter(file)) {
            writer.write("-----BEGIN RSA " + keyType + " KEY-----\n");
            // 每64个字符换行
            for (int i = 0; i < keyData.length(); i += 64) {
                int end = Math.min(i + 64, keyData.length());
                writer.write(keyData.substring(i, end) + "\n");
            }
            writer.write("-----END RSA " + keyType + " KEY-----\n");
        }
    }

    private void loadKeys() {
        try {
            // 读取私钥
            String privateKeyContent = readKeyFromFile(privateKeyFile);
            byte[] privateKeyBytes = Base64.getDecoder().decode(privateKeyContent);
            PKCS8EncodedKeySpec privateKeySpec = new PKCS8EncodedKeySpec(privateKeyBytes);
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            PrivateKey privateKey = keyFactory.generatePrivate(privateKeySpec);

            // 读取公钥
            String publicKeyContent = readKeyFromFile(publicKeyFile);
            byte[] publicKeyBytes = Base64.getDecoder().decode(publicKeyContent);
            X509EncodedKeySpec publicKeySpec = new X509EncodedKeySpec(publicKeyBytes);
            PublicKey publicKey = keyFactory.generatePublic(publicKeySpec);

            keyPair = new KeyPair(publicKey, privateKey);

            // 检测密钥位数
            currentKeySize = ((java.security.interfaces.RSAPublicKey) publicKey).getModulus().bitLength();

            keysLoaded = true;
            logger.info("RSA密钥加载成功 (" + currentKeySize + " 位)");

        } catch (Exception e) {
            logger.severe("加载RSA密钥失败: " + e.getMessage());
        }
    }

    private String readKeyFromFile(File file) throws IOException {
        StringBuilder content = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.startsWith("-----")) {
                    content.append(line);
                }
            }
        }
        return content.toString();
    }

    /**
     * 使用RSA加密AES密钥
     *
     * @param aesKey 要加密的AES密钥
     * @return Base64编码的加密密钥
     * @throws Exception 加密失败时抛出异常
     */
    public String encryptAESKey(SecretKey aesKey) throws Exception {
        if (!keysLoaded || keyPair == null) {
            throw new IllegalStateException("RSA密钥未加载");
        }

        Cipher cipher = Cipher.getInstance(RSA_ALGORITHM);
        OAEPParameterSpec oaepSpec = new OAEPParameterSpec(
                "SHA-256",
                "MGF1",
                MGF1ParameterSpec.SHA256,
                new javax.crypto.spec.PSource.PSpecified(new byte[0])   // 空 label
        );
        cipher.init(Cipher.ENCRYPT_MODE, keyPair.getPublic(), oaepSpec);

        byte[] encryptedKey = cipher.doFinal(aesKey.getEncoded());
        return Base64.getEncoder().encodeToString(encryptedKey);
    }

    /**
     * 使用RSA解密AES密钥
     *
     * @param encryptedAESKey Base64编码的加密AES密钥
     * @return 解密后的AES密钥
     * @throws Exception 解密失败时抛出异常
     */
    public SecretKey decryptAESKey(String encryptedAESKey) throws Exception {
        if (!keysLoaded || keyPair == null) {
            throw new IllegalStateException("RSA密钥未加载");
        }

        Cipher cipher = Cipher.getInstance(RSA_ALGORITHM);
        cipher.init(Cipher.DECRYPT_MODE, keyPair.getPrivate());
        byte[] encryptedKeyBytes = Base64.getDecoder().decode(encryptedAESKey);
        byte[] decryptedKeyBytes = cipher.doFinal(encryptedKeyBytes);

        // 使用AESManager创建密钥
        AESManager aesManager = new AESManager();
        return aesManager.createKeyFromBytes(decryptedKeyBytes);
    }

    // 保留原有的不安全方法用于向后兼容（标记为已弃用）
    @Deprecated
    public String encryptWithPublicKey(String plainText) throws Exception {
        logger.warning("使用已弃用的不安全RSA加密方法，建议升级到混合加密");
        if (!keysLoaded || keyPair == null) {
            throw new IllegalStateException("RSA密钥未加载");
        }

        Cipher cipher = Cipher.getInstance("RSA");
        cipher.init(Cipher.ENCRYPT_MODE, keyPair.getPublic());
        byte[] encryptedBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(encryptedBytes);
    }

    @Deprecated
    public String decryptWithPrivateKey(String encryptedText) throws Exception {
        logger.warning("使用已弃用的不安全RSA解密方法，建议升级到混合加密");
        if (!keysLoaded || keyPair == null) {
            throw new IllegalStateException("RSA密钥未加载");
        }

        Cipher cipher = Cipher.getInstance("RSA");
        cipher.init(Cipher.DECRYPT_MODE, keyPair.getPrivate());
        byte[] encryptedBytes = Base64.getDecoder().decode(encryptedText);
        byte[] decryptedBytes = cipher.doFinal(encryptedBytes);
        return new String(decryptedBytes, StandardCharsets.UTF_8);
    }

    public boolean areKeysLoaded() {
        return keysLoaded;
    }

    public String getPublicKeyFingerprint() {
        if (!keysLoaded || keyPair == null) {
            return "未加载";
        }

        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(keyPair.getPublic().getEncoded());

            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }

            return hexString.toString().substring(0, 16).toUpperCase();
        } catch (Exception e) {
            return "计算失败";
        }
    }

    public int getCurrentKeySize() {
        return currentKeySize;
    }

    public String getKeyInfo() {
        if (!keysLoaded) {
            return "密钥未加载";
        }
        return String.format("%d 位 RSA 密钥，指纹: %s", currentKeySize, getPublicKeyFingerprint());
    }
}
