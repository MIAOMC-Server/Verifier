package com.miaomc.verifier.controller;

import com.miaomc.verifier.Verifier;

public class configVersionController {
    public static void CheckConfigVersion() {
        String currentVersion = configVersionController.class.getPackage().getImplementationVersion();
        String configVersion = Verifier.getPlugin(Verifier.class).getConfig().getString("config-version", currentVersion);

        if (configVersion == null || !configVersion.equals(currentVersion)) {
            Verifier.getPlugin(Verifier.class).getLogger().warning("配置文件版本不匹配，当前版本: " + currentVersion + ", 配置文件版本: " + configVersion);
            Verifier.getPlugin(Verifier.class).getLogger().warning("正在尝试修复，请稍后");
            Verifier.getPlugin(Verifier.class).getConfig().set("config-version", currentVersion);
            Verifier.getPlugin(Verifier.class).saveConfig();
            Verifier.getPlugin(Verifier.class).reloadConfig();
        } else {
            Verifier.getPlugin(Verifier.class).getLogger().info("配置文件版本已匹配: " + currentVersion);
        }
    }

}
