package com.miaomc.verifier.utils;

import com.miaomc.verifier.Verifier;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.platform.bukkit.BukkitAudiences;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;

import java.util.HashMap;
import java.util.Map;

public class MessageUtil {
    private final Verifier plugin;
    private final MiniMessage miniMessage;
    private final BukkitAudiences audiences;

    public MessageUtil(Verifier plugin) {
        this.plugin = plugin;
        this.miniMessage = MiniMessage.miniMessage();
        this.audiences = BukkitAudiences.create(plugin);
    }

    public void sendMessage(CommandSender sender, String messagePath) {
        sendMessage(sender, messagePath, new HashMap<>());
    }

    public void sendMessage(CommandSender sender, String messagePath, String placeholder, String value) {
        Map<String, String> actualMessage = new HashMap<>();
        actualMessage.put(placeholder, value);
        sendMessage(sender, messagePath, actualMessage);
    }

    public void sendMessage(CommandSender sender, String messagePath, Map<String, String> placeholders) {
        String prefixString = plugin.getConfig().getString("messages.prefix", "<gradient:#ff6b6b:#4ecdc4>[Verifier]</gradient> ");
        String messageString = plugin.getConfig().getString("messages." + messagePath, "消息未找到: " + messagePath);

        // 替换占位符
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            messageString = messageString.replace("{" + entry.getKey() + "}", entry.getValue());
        }

        // 分别处理prefix和消息，避免格式冲突
        Component prefixComponent = miniMessage.deserialize(prefixString);
        Component messageComponent = miniMessage.deserialize(messageString);

        // 组合组件
        Component finalComponent = prefixComponent.append(messageComponent);

        Audience audience = audiences.sender(sender);
        audience.sendMessage(finalComponent);
    }

    public String getMessage(String messagePath) {
        return getMessage(messagePath, new HashMap<>());
    }

    public String getMessage(String messagePath, Map<String, String> placeholders) {
        String message = plugin.getConfig().getString("messages." + messagePath, "消息未找到: " + messagePath);

        // 只替换占位符，不添加prefix（避免格式冲突）
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            message = message.replace("{" + entry.getKey() + "}", entry.getValue());
        }

        return message;
    }

    // 直接发送消息，只进行占位符替换，不添加前缀
    public void sendDirectMessage(CommandSender sender, String messagePath) {
        sendDirectMessage(sender, messagePath, new HashMap<>());
    }

    public void sendDirectMessage(CommandSender sender, String messagePath, String placeholder, String value) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put(placeholder, value);
        sendDirectMessage(sender, messagePath, placeholders);
    }

    public void sendDirectMessage(CommandSender sender, String messagePath, Map<String, String> placeholders) {
        String messageString = plugin.getConfig().getString("messages." + messagePath, "消息未找到: " + messagePath);

        // 只替换占位符
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            messageString = messageString.replace("{" + entry.getKey() + "}", entry.getValue());
        }

        // 直接渲染并发送
        Component messageComponent = miniMessage.deserialize(messageString);
        Audience audience = audiences.sender(sender);
        audience.sendMessage(messageComponent);
    }

    public void close() {
        if (audiences != null) {
            audiences.close();
        }
    }
}
