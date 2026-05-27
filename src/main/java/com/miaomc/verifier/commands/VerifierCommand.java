package com.miaomc.verifier.commands;

import com.miaomc.verifier.Verifier;
import com.miaomc.verifier.utils.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class VerifierCommand implements CommandExecutor, TabCompleter {

    private final Verifier plugin;
    private final MessageUtil messageUtil;
    private final long expiredTime;

    public VerifierCommand(Verifier plugin) {
        this.plugin = plugin;
        this.messageUtil = new MessageUtil(plugin);
        this.expiredTime = plugin.getConfig().getLong("settings.expired_time", 300);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            messageUtil.sendMessage(sender, "info.usage");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "gen":
                return handleGenCommand(sender, args);
            case "keygen":
                return handleKeygenCommand(sender);
            case "reload":
                return handleReloadCommand(sender);
            case "info":
                return handleInfoCommand(sender);
            case "help":
                return handleHelpCommand(sender);
            default:
                messageUtil.sendMessage(sender, "info.usage");
                return true;
        }
    }

    private boolean handleGenCommand(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            messageUtil.sendMessage(sender, "error.player_only");
            return true;
        }

        if (args.length < 2) {
            messageUtil.sendMessage(sender, "info.gen_usage");
            return true;
        }

        Player player = (Player) sender;
        String action = args[1];

        // 检查权限
        if (!hasActionPermission(player, action)) {
            messageUtil.sendMessage(sender, "error.no_permission");
            return true;
        }

        if (!plugin.getRsaManager().areKeysLoaded()) {
            messageUtil.sendMessage(sender, "error.keys_not_loaded");
            return true;
        }

        // 检查冷却时间
        if (plugin.getCooldownManager().isOnCooldown(player.getUniqueId())) {
            long remaining = plugin.getCooldownManager().getRemainingCooldown(player.getUniqueId());
            messageUtil.sendMessage(sender, "error.cooldown", "time", String.valueOf(remaining));
            return true;
        }

        try {
            String authUrl = plugin.getTokenManager().generateAuthLink(player, action);

            messageUtil.sendMessage(sender, "success.link_generated", "expire", expiredTime + "秒");
            messageUtil.sendMessage(sender, "success.click_to_open", "url", authUrl);

            plugin.getCooldownManager().setCooldown(player.getUniqueId());

        } catch (Exception e) {
            plugin.getLogger().severe("生成鉴权链接失败: " + e.getMessage());
            messageUtil.sendMessage(sender, "error.general_error");
        }

        return true;
    }

    private boolean hasActionPermission(Player player, String action) {
        // 检查是否有管理员权限
        if (player.hasPermission("miaomc.verifier.admin")) {
            return true;
        }

        // 检查是否有通配符权限
        if (player.hasPermission("miaomc.verifier.action.*")) {
            return true;
        }

        // 检查特定动作权限
        return player.hasPermission("miaomc.verifier.action." + action.toLowerCase());
    }

    private boolean handleKeygenCommand(CommandSender sender) {
        if (!sender.hasPermission("miaomc.verifier.admin")) {
            messageUtil.sendMessage(sender, "error.no_permission");
            return true;
        }

        if (plugin.getRsaManager().generateKeyPair()) {
            messageUtil.sendMessage(sender, "success.keygen_success", "keysize", String.valueOf(plugin.getRsaManager().getCurrentKeySize()));
        } else {
            messageUtil.sendMessage(sender, "error.keygen_failure");
        }

        return true;
    }

    private boolean handleReloadCommand(CommandSender sender) {
        if (!sender.hasPermission("miaomc.verifier.admin")) {
            messageUtil.sendMessage(sender, "error.no_permission");
            return true;
        }

        try {
            plugin.reloadConfig();
            plugin.reload();
            messageUtil.sendMessage(sender, "reload.success");
        } catch (Exception e) {
            plugin.getLogger().severe("重载插件失败: " + e.getMessage());
            messageUtil.sendMessage(sender, "reload.failure");
        }

        return true;
    }

    private boolean handleInfoCommand(CommandSender sender) {
        if (!sender.hasPermission("miaomc.verifier.info")) {
            messageUtil.sendMessage(sender, "error.no_permission");
            return true;
        }

        messageUtil.sendMessage(sender, "info.plugin_info");
        messageUtil.sendMessage(sender, "info.version", "version", plugin.getDescription().getVersion());
        messageUtil.sendMessage(sender, "info.database_type");
        messageUtil.sendMessage(sender, "info.table_name", "table", plugin.getConfig().getString("database.table_name"));

        if (plugin.getRsaManager().areKeysLoaded()) {
            messageUtil.sendMessage(sender, "info.keys_loaded");
            messageUtil.sendMessage(sender, "info.rsa_key_size", "keysize", String.valueOf(plugin.getRsaManager().getCurrentKeySize()));
            sender.sendMessage("RSA指纹: " + plugin.getRsaManager().getPublicKeyFingerprint());
        } else {
            messageUtil.sendMessage(sender, "info.keys_not_loaded");
            messageUtil.sendMessage(sender, "info.supported_key_sizes");
        }

        return true;
    }

    private boolean handleHelpCommand(CommandSender sender) {
        messageUtil.sendMessage(sender, "help.usage");
        messageUtil.sendMessage(sender, "help.gen_usage");
        messageUtil.sendMessage(sender, "help.keygen_usage");
        messageUtil.sendMessage(sender, "help.reload_usage");
        messageUtil.sendMessage(sender, "help.info_usage");
        messageUtil.sendMessage(sender, "help.available_actions");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            List<String> subCommands = Arrays.asList("gen", "keygen", "reload", "info", "help");
            for (String subCommand : subCommands) {
                if (subCommand.toLowerCase().startsWith(args[0].toLowerCase())) {
                    completions.add(subCommand);
                }
            }
        } else if (args.length == 2 && "gen".equalsIgnoreCase(args[0])) {
            Player player = (Player) sender;
            List<String> actions = plugin.getConfig().getStringList("settings.available_actions");
            if (actions == null || actions.isEmpty()) {
                actions = Arrays.asList("login", "register", "verify", "reset");
            }
            for (String action : actions) {
                if (action.toLowerCase().startsWith(args[1].toLowerCase()) && hasActionPermission(player, action)) {
                    completions.add(action);
                }
            }
        }

        return completions;
    }
}
