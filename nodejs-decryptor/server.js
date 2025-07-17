const express = require('express');
const {VerifierDecryptor, verifyHash, isTokenExpired} = require('./verifier-decryptor');
const fs = require('fs');

const app = express();
app.use(express.urlencoded({extended: true}));
app.use(express.json());

// 配置
const CONFIG = {
    // 从配置文件或环境变量读取
    SALT: process.env.VERIFIER_SALT || 'abc123',
    PRIVATE_KEY_PATH: process.env.PRIVATE_KEY_PATH || './keys/private.key'
};

// 初始化解密器
let decryptor;
try {
    const privateKeyPem = fs.readFileSync(CONFIG.PRIVATE_KEY_PATH, 'utf8');
    decryptor = new VerifierDecryptor(privateKeyPem);
    console.log('解密器初始化成功');
} catch (error) {
    console.error('解密器初始化失败:', error.message);
    process.exit(1);
}

/**
 * 验证端点 - 处理来自Minecraft插件的验证请求
 */
app.get('/verify', async (req, res) => {
    try {
        const {data, hash} = req.query;

        if (!data || !hash) {
            return res.status(400).json({
                success: false,
                message: '缺少必需参数 data 或 hash'
            });
        }

        // 1. 解密数据
        console.log('开始解密数据...');
        const verificationData = decryptor.decrypt(data);
        console.log('解密成功:', verificationData);

        // 2. 检查令牌是否过期
        if (isTokenExpired(verificationData)) {
            return res.status(400).json({
                success: false,
                message: '验证链接已过期',
                error_code: 'TOKEN_EXPIRED'
            });
        }

        // 3. 从数据库获取令牌信息（这里需要你的数据库逻辑）
        const tokenData = await getTokenFromDatabase(verificationData.token_uuid);

        if (!tokenData) {
            return res.status(400).json({
                success: false,
                message: '无效的验证令牌',
                error_code: 'INVALID_TOKEN'
            });
        }

        // 4. 验证哈希
        const hashValid = verifyHash(verificationData, hash, tokenData.token, CONFIG.SALT);

        if (!hashValid) {
            return res.status(400).json({
                success: false,
                message: '数据完整性验证失败',
                error_code: 'HASH_MISMATCH'
            });
        }

        // 5. 检查令牌是否已使用
        if (tokenData.is_used) {
            return res.status(400).json({
                success: false,
                message: '验证令牌已被使用',
                error_code: 'TOKEN_USED'
            });
        }

        // 6. 处理不同的验证操作
        const result = await handleVerificationAction(verificationData, tokenData);

        // 7. 标记令牌为已使用
        await markTokenAsUsed(verificationData.token_uuid);

        res.json({
            success: true,
            message: '验证成功',
            data: result,
            action: verificationData.action
        });

    } catch (error) {
        console.error('验证处理失败:', error);
        res.status(500).json({
            success: false,
            message: '服务器内部错误',
            error_code: 'INTERNAL_ERROR'
        });
    }
});

/**
 * 处理不同的验证操作
 */
async function handleVerificationAction(verificationData, tokenData) {
    const {action, player_uuid} = verificationData;

    switch (action) {
        case 'login':
            return await handleLogin(player_uuid);

        case 'register':
            return await handleRegister(player_uuid);

        case 'verify':
            return await handleEmailVerify(player_uuid);

        case 'reset':
            return await handlePasswordReset(player_uuid);

        default:
            throw new Error(`不支持的操作类型: ${action}`);
    }
}

/**
 * 处理登录验证
 */
async function handleLogin(playerUuid) {
    // 实现你的登录逻辑
    console.log(`处理玩家登录: ${playerUuid}`);

    // 例如：生成JWT令牌，设置会话等
    return {
        redirect_url: '/dashboard',
        session_token: 'generated-jwt-token'
    };
}

/**
 * 处理注册验证
 */
async function handleRegister(playerUuid) {
    // 实现你的注册逻辑
    console.log(`处理玩家注册: ${playerUuid}`);

    return {
        redirect_url: '/welcome',
        message: '注册成功'
    };
}

/**
 * 处理邮箱验证
 */
async function handleEmailVerify(playerUuid) {
    // 实现你的邮箱验证逻辑
    console.log(`处理邮箱验证: ${playerUuid}`);

    return {
        redirect_url: '/profile',
        message: '邮箱验证成功'
    };
}

/**
 * 处理密码重置
 */
async function handlePasswordReset(playerUuid) {
    // 实现你的密码重置逻辑
    console.log(`处理密码重置: ${playerUuid}`);

    return {
        redirect_url: '/reset-password',
        reset_token: 'password-reset-token'
    };
}

/**
 * 从数据库获取令牌信息
 * 这里需要根据你的数据库实现
 */
async function getTokenFromDatabase(tokenUuid) {
    // 示例实现 - 请替换为你的数据库查询
    // const query = 'SELECT * FROM verifier WHERE token_uuid = ? AND is_used = FALSE AND expires_at > NOW()';
    // return await db.query(query, [tokenUuid]);

    // 临时模拟数据
    return {
        token_uuid: tokenUuid,
        token: 'example-token',
        is_used: false,
        expires_at: new Date(Date.now() + 300000) // 5分钟后过期
    };
}

/**
 * 标记令牌为已使用
 */
async function markTokenAsUsed(tokenUuid) {
    // 示例实现 - 请替换为你的数据库更新
    // const query = 'UPDATE verifier SET is_used = TRUE, status = "used", updated_at = NOW() WHERE token_uuid = ?';
    // return await db.query(query, [tokenUuid]);

    console.log(`标记令牌为已使用: ${tokenUuid}`);
}

/**
 * 测试端点 - 用于验证解密功能
 */
app.post('/test-decrypt', (req, res) => {
    try {
        const {data} = req.body;

        if (!data) {
            return res.status(400).json({
                success: false,
                message: '缺少 data 参数'
            });
        }

        const decryptedData = decryptor.decrypt(data);

        res.json({
            success: true,
            decrypted_data: decryptedData
        });

    } catch (error) {
        res.status(400).json({
            success: false,
            message: error.message
        });
    }
});

const PORT = process.env.PORT || 3000;
app.listen(PORT, () => {
    console.log(`验证服务器运行在端口 ${PORT}`);
    console.log(`验证端点: http://localhost:${PORT}/verify`);
    console.log(`测试端点: http://localhost:${PORT}/test-decrypt`);
});

module.exports = app;
