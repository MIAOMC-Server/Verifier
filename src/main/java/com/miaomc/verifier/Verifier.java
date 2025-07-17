package com.miaomc.verifier;

import com.miaomc.verifier.commands.VerifierCommand;
import com.miaomc.verifier.controller.configVersionController;
import com.miaomc.verifier.crypto.RSAManager;
import com.miaomc.verifier.database.DatabaseManager;
import com.miaomc.verifier.managers.CooldownManager;
import com.miaomc.verifier.managers.TokenManager;
import com.miaomc.verifier.utils.MessageUtil;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;
import java.util.logging.Logger;

public final class Verifier extends JavaPlugin {

    private DatabaseManager databaseManager;
    private RSAManager rsaManager;
    private CooldownManager cooldownManager;
    private TokenManager tokenManager;
    private MessageUtil messageUtil;
    private Logger logger;
    private configVersionController configVersionController;

    @Override
    public void onEnable() {
        logger = getLogger();

        // 保存默认配置
        saveDefaultConfig();

        com.miaomc.verifier.controller.configVersionController.CheckConfigVersion();

        // 初始化消息工具
        messageUtil = new MessageUtil(this);

        // 初始化数据库
        databaseManager = new DatabaseManager(this);
        if (!databaseManager.initialize()) {
            logger.severe("数据库初始化失败，插件已禁用");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // 初始化RSA管理器
        rsaManager = new RSAManager(this);
        rsaManager.initialize();

        // 初始化管理器
        cooldownManager = new CooldownManager(this);
        tokenManager = new TokenManager(this);

        // 注册命令
        VerifierCommand commandExecutor = new VerifierCommand(this);
        Objects.requireNonNull(getCommand("verifier")).setExecutor(commandExecutor);
        Objects.requireNonNull(getCommand("verifier")).setTabCompleter(commandExecutor);

        logger.info("Verifier 插件已启用 (Bukkit 1.16.5-1.21)");
    }

    @Override
    public void onDisable() {
        if (databaseManager != null) {
            databaseManager.close();
        }

        if (cooldownManager != null) {
            cooldownManager.clearAllCooldowns();
        }

        if (messageUtil != null) {
            messageUtil.close();
        }

        logger.info("Verifier 插件已禁用");
    }

    public void reload() {
        // 重新初始化管理器
        if (cooldownManager != null) {
            cooldownManager.clearAllCooldowns();
        }

        cooldownManager = new CooldownManager(this);
        tokenManager = new TokenManager(this);

        // 重新加载RSA密钥
        if (rsaManager != null) {
            rsaManager.initialize();
        }

        logger.info("插件重载完成");
    }

    // Getter methods
    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public RSAManager getRsaManager() {
        return rsaManager;
    }

    public CooldownManager getCooldownManager() {
        return cooldownManager;
    }

    public TokenManager getTokenManager() {
        return tokenManager;
    }

    public MessageUtil getMessageUtil() {
        return messageUtil;
    }
}
