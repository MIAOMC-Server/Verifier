const forge = require('node-forge');
const crypto = require('crypto');

/**
 * RSA-AES混合解密器
 * 用于解密Verifier插件生成的加密数据
 */
class VerifierDecryptor {
    constructor(privateKeyPem) {
        // 加载RSA私钥
        this.privateKey = forge.pki.privateKeyFromPem(privateKeyPem);
    }

    /**
     * 解密验证数据
     * @param {string} encryptedBase64 - Base64编码的加密数据包
     * @returns {Object} 解密后的验证数据
     */
    decrypt(encryptedBase64) {
        try {
            // 1. 解码外层Base64
            const jsonString = Buffer.from(encryptedBase64, 'base64').toString('utf8');

            // 2. 解析JSON数据包
            const dataPacket = JSON.parse(jsonString);

            // 3. 验证数据包格式
            this.validateDataPacket(dataPacket);

            // 4. 解密AES密钥
            const aesKey = this.decryptAESKey(dataPacket.encryptedKey);

            // 5. 解密数据
            const decryptedBase64 = this.decryptWithAES(
                dataPacket.encryptedData,
                aesKey,
                dataPacket.iv
            );

            // 6. 解码并解析最终数据
            const finalJsonString = Buffer.from(decryptedBase64, 'base64').toString('utf8');
            return JSON.parse(finalJsonString);

        } catch (error) {
            throw new Error(`解密失败: ${error.message}`);
        }
    }

    /**
     * 验证数据包格式
     * @param {Object} dataPacket - 数据包
     */
    validateDataPacket(dataPacket) {
        const requiredFields = ['encryptedData', 'iv', 'encryptedKey', 'algorithm'];

        for (const field of requiredFields) {
            if (!dataPacket[field]) {
                throw new Error(`缺少必需字段: ${field}`);
            }
        }

        if (dataPacket.algorithm !== 'RSA-AES-GCM') {
            throw new Error(`不支持的算法: ${dataPacket.algorithm}`);
        }
    }

    /**
     * 使用RSA解密AES密钥
     * @param {string} encryptedKeyBase64 - Base64编码的加密AES密钥
     * @returns {Buffer} AES密钥
     */
    decryptAESKey(encryptedKeyBase64) {
        try {
            // 解码Base64
            const encryptedKeyBytes = forge.util.decode64(encryptedKeyBase64);

            // RSA解密 (对应Java的RSA/ECB/OAEPWITHSHA-256ANDMGF1PADDING)
            const decryptedKey = this.privateKey.decrypt(encryptedKeyBytes, 'RSA-OAEP', {
                md: forge.md.sha256.create(),
                mgf1: {
                    md: forge.md.sha256.create()
                }
            });

            return Buffer.from(decryptedKey, 'binary');

        } catch (error) {
            throw new Error(`RSA解密AES密钥失败: ${error.message}`);
        }
    }

    /**
     * 使用AES-GCM解密数据
     * @param {string} encryptedDataBase64 - Base64编码的加密数据
     * @param {Buffer} aesKey - AES密钥
     * @param {string} ivBase64 - Base64编码的IV
     * @returns {string} 解密后的数据
     */
    decryptWithAES(encryptedDataBase64, aesKey, ivBase64) {
        try {
            // 解码Base64
            const encryptedData = Buffer.from(encryptedDataBase64, 'base64');
            const iv = Buffer.from(ivBase64, 'base64');

            // 分离加密数据和认证标签
            // GCM模式下，最后16字节是认证标签
            const authTagLength = 16;
            const ciphertext = encryptedData.slice(0, -authTagLength);
            const authTag = encryptedData.slice(-authTagLength);

            // 创建解密器
            const decipher = crypto.createDecipherGCM('aes-256-gcm');
            decipher.setAuthTag(authTag);

            // 解密
            let decrypted = decipher.update(ciphertext, null, 'utf8');
            decrypted += decipher.final('utf8');

            return decrypted;

        } catch (error) {
            throw new Error(`AES解密失败: ${error.message}`);
        }
    }
}

/**
 * 验证数据完整性
 * @param {Object} verificationData - 验证数据
 * @param {string} hash - 哈希值
 * @param {string} token - 令牌
 * @param {string} salt - 盐值
 * @returns {boolean} 验证结果
 */
function verifyHash(verificationData, hash, token, salt) {
    try {
        // 重建原始base64数据
        const jsonString = JSON.stringify(verificationData);
        const base64Data = Buffer.from(jsonString).toString('base64');

        // 计算哈希 (对应Java的SHA-256)
        const dataToHash = base64Data + token + salt;
        const calculatedHash = crypto.createHash('sha256')
            .update(dataToHash, 'utf8')
            .digest('hex');

        return calculatedHash === hash;

    } catch (error) {
        console.error('哈希验证失败:', error);
        return false;
    }
}

/**
 * 验证令牌是否过期
 * @param {Object} verificationData - 验证数据
 * @returns {boolean} 是否过期
 */
function isTokenExpired(verificationData) {
    const expiresAt = verificationData.expires_at;
    const now = Date.now();
    return now > expiresAt;
}

module.exports = {
    VerifierDecryptor,
    verifyHash,
    isTokenExpired
};
