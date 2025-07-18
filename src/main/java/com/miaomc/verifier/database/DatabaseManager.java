package com.miaomc.verifier.database;

import com.miaomc.verifier.Verifier;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.sql.*;
import java.util.*;
import java.util.Date;
import java.util.logging.Logger;

public class DatabaseManager {
    private final Verifier plugin;
    private final Logger logger;
    private HikariDataSource dataSource;
    private final String tableName;

    private final Map<String, String> expectedColumns = new LinkedHashMap<>();

    public DatabaseManager(Verifier plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.tableName = plugin.getConfig().getString("database.table_name", "verifier");

        // 定义期望的表结构
        expectedColumns.put("token_uuid", "VARCHAR(36) NOT NULL PRIMARY KEY");
        expectedColumns.put("player_uuid", "VARCHAR(36) NOT NULL");
        expectedColumns.put("action", "VARCHAR(50) NOT NULL");
        expectedColumns.put("token", "VARCHAR(255) NOT NULL");
        expectedColumns.put("status", "VARCHAR(20) NOT NULL DEFAULT 'pending'");
        expectedColumns.put("is_used", "BOOLEAN NOT NULL DEFAULT FALSE");
        expectedColumns.put("create_at", "TIMESTAMP DEFAULT CURRENT_TIMESTAMP");
        expectedColumns.put("update_at", "TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP");
        expectedColumns.put("expire_at", "TIMESTAMP NOT NULL");
    }

    public boolean initialize() {
        try {
            setupDataSource();
            return checkAndValidateTable();
        } catch (SQLException e) {
            logger.severe("数据库初始化失败: " + e.getMessage());
            return false;
        }
    }

    private void setupDataSource() throws SQLException {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:mysql://" +
                plugin.getConfig().getString("database.host") + ":" +
                plugin.getConfig().getInt("database.port") + "/" +
                plugin.getConfig().getString("database.database") +
                "?useSSL=" + plugin.getConfig().getBoolean("database.ssl") +
                "&allowPublicKeyRetrieval=true&useUnicode=true&characterEncoding=UTF-8");
        config.setUsername(plugin.getConfig().getString("database.username"));
        config.setPassword(plugin.getConfig().getString("database.password"));
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(2);
        config.setConnectionTimeout(30000);
        config.setIdleTimeout(600000);
        config.setMaxLifetime(1800000);

        dataSource = new HikariDataSource(config);

        // 测试连接
        try (Connection connection = dataSource.getConnection()) {
            logger.info("数据库连接成功");
        }
    }

    private boolean checkAndValidateTable() throws SQLException {
        File confirmFile = new File(plugin.getDataFolder(), "db_confirm");

        try (Connection connection = dataSource.getConnection()) {
            if (!tableExists(connection)) {
                logger.warning("数据表 " + tableName + " 不存在，需要创建");

                // 检查是否已有确认文件且已确认
                if (confirmFile.exists() && isOperationConfirmed(confirmFile, "CREATE_TABLE")) {
                    boolean success = createTable(connection);
                    if (success) {
                        confirmFile.delete(); // 成功后删除确认文件
                        logger.info("数据表创建成功，确认文件已删除");
                    }
                    return success;
                }

                return createConfirmationFile("CREATE_TABLE");
            }

            Map<String, String> currentColumns = getCurrentTableStructure(connection);
            List<String> differences = compareTableStructure(currentColumns);

            if (!differences.isEmpty()) {
                logger.warning("数据表结构不匹配，需要修改:");
                differences.forEach(logger::warning);

                // 检查是否已有确认文件且已确认
                if (confirmFile.exists() && isOperationConfirmed(confirmFile, "MODIFY_TABLE")) {
                    boolean success = modifyTable(connection);
                    if (success) {
                        confirmFile.delete(); // 成功后删除确认文件
                        logger.info("数据表修改成功，确认文件已删除");
                    }
                    return success;
                }

                return createConfirmationFile("MODIFY_TABLE");
            }

            logger.info("数据表结构验证通过");
            return true;
        }
    }

    private boolean tableExists(Connection connection) throws SQLException {
        String query = "SHOW TABLES LIKE ?";
        try (PreparedStatement stmt = connection.prepareStatement(query)) {
            stmt.setString(1, tableName);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private Map<String, String> getCurrentTableStructure(Connection connection) throws SQLException {
        Map<String, String> columns = new LinkedHashMap<>();
        String query = "DESCRIBE " + tableName;

        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(query)) {

            while (rs.next()) {
                String columnName = rs.getString("Field");
                String columnType = rs.getString("Type");
                String nullable = rs.getString("Null");
                String key = rs.getString("Key");
                String defaultValue = rs.getString("Default");
                String extra = rs.getString("Extra");

                StringBuilder definition = new StringBuilder(columnType.toUpperCase());
                if ("NO".equals(nullable)) {
                    definition.append(" NOT NULL");
                }
                if ("PRI".equals(key)) {
                    definition.append(" PRIMARY KEY");
                }
                if (defaultValue != null) {
                    definition.append(" DEFAULT ").append(defaultValue);
                }
                if (extra != null && !extra.isEmpty()) {
                    definition.append(" ").append(extra.toUpperCase());
                }

                columns.put(columnName, definition.toString());
            }
        }

        return columns;
    }

    private List<String> compareTableStructure(Map<String, String> currentColumns) {
        List<String> differences = new ArrayList<>();

        // 检查缺失的列
        for (String expectedColumn : expectedColumns.keySet()) {
            if (!currentColumns.containsKey(expectedColumn)) {
                differences.add("缺失列: " + expectedColumn + " " + expectedColumns.get(expectedColumn));
            }
        }

        // 检查多余的列
        for (String currentColumn : currentColumns.keySet()) {
            if (!expectedColumns.containsKey(currentColumn)) {
                differences.add("多余列: " + currentColumn);
            }
        }

        return differences;
    }

    private boolean createConfirmationFile(String action) {
        try {
            File confirmFile = new File(plugin.getDataFolder(), "db_confirm");
            if (confirmFile.exists()) {
                confirmFile.delete();
            }

            try (FileWriter writer = new FileWriter(confirmFile)) {
                writer.write("# Verifier 数据库确认文件\n");
                writer.write("# 操作类型: " + action + "\n");
                writer.write("# 生成时间: " + new Date() + "\n");
                writer.write("# \n");

                if ("CREATE_TABLE".equals(action)) {
                    writer.write("# 将创建数据表: " + tableName + "\n");
                    writer.write("# 表结构:\n");
                    for (Map.Entry<String, String> entry : expectedColumns.entrySet()) {
                        writer.write("#   " + entry.getKey() + " " + entry.getValue() + "\n");
                    }
                } else if ("MODIFY_TABLE".equals(action)) {
                    writer.write("# 将修改数据表: " + tableName + "\n");
                    writer.write("# 修改内容: 使表结构与期望结构一致\n");
                }

                writer.write("# \n");
                writer.write("# 请仔细检查上述信息，如果确认无误，请将下面的 allow 设置为 true 并重启插件\n");
                writer.write("# 如果不同意，请保留 allow=false，插件将不会启动\n");
                writer.write("allow=false\n");
            }

            logger.severe("====================================");
            logger.severe("数据库结构需要确认!");
            logger.severe("请检查 " + confirmFile.getAbsolutePath());
            logger.severe("确认无误后将文件中的 allow 改为 true 并重启插件");
            logger.severe("====================================");

            return false;

        } catch (IOException e) {
            logger.severe("无法创建确认文件: " + e.getMessage());
            return false;
        }
    }

    private boolean isOperationConfirmed(File confirmFile, String expectedAction) {
        try {
            List<String> lines = Files.readAllLines(confirmFile.toPath());
            boolean allowFound = false;
            boolean actionMatches = false;

            for (String line : lines) {
                line = line.trim();
                if (line.startsWith("# 操作类型: ") && line.contains(expectedAction)) {
                    actionMatches = true;
                }
                if (line.equals("allow=true")) {
                    allowFound = true;
                }
            }

            return allowFound && actionMatches;
        } catch (IOException e) {
            logger.warning("读取确认文件失败: " + e.getMessage());
            return false;
        }
    }

    private boolean createTable(Connection connection) throws SQLException {
        StringBuilder createTableSQL = new StringBuilder();
        createTableSQL.append("CREATE TABLE ").append(tableName).append(" (");

        List<String> columnDefinitions = new ArrayList<>();
        for (Map.Entry<String, String> entry : expectedColumns.entrySet()) {
            columnDefinitions.add(entry.getKey() + " " + entry.getValue());
        }

        createTableSQL.append(String.join(", ", columnDefinitions));
        createTableSQL.append(")");

        try (Statement stmt = connection.createStatement()) {
            stmt.executeUpdate(createTableSQL.toString());
            logger.info("数据表 " + tableName + " 创建成功");
            return true;
        }
    }

    private boolean modifyTable(Connection connection) throws SQLException {
        Map<String, String> currentColumns = getCurrentTableStructure(connection);

        // 添加缺失的列
        for (Map.Entry<String, String> expectedEntry : expectedColumns.entrySet()) {
            if (!currentColumns.containsKey(expectedEntry.getKey())) {
                String alterSQL = "ALTER TABLE " + tableName + " ADD COLUMN " +
                        expectedEntry.getKey() + " " + expectedEntry.getValue();

                try (Statement stmt = connection.createStatement()) {
                    stmt.executeUpdate(alterSQL);
                    logger.info("添加列: " + expectedEntry.getKey());
                }
            }
        }

        logger.info("数据表 " + tableName + " 结构修改完成");
        return true;
    }

    public Connection getConnection() throws SQLException {
        if (dataSource == null) {
            throw new SQLException("数据源未初始化");
        }
        return dataSource.getConnection();
    }

    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            logger.info("数据库连接已关闭");
        }
    }
}

