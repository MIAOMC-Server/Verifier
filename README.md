# Verifier

一个基于Java的验证插件项目。

## 重要更新说明

### RSA加密填充方式更改

**注意：** 从Node.js 17.0.0开始，`RSA_PKCS1_PADDING` 已被弃用并不再支持。如果您的项目中有Node.js客户端需要与此Java服务端进行RSA加密通信，请确保：

1. **Java端（本项目）**：使用 `RSA/ECB/OAEPWithSHA-256AndMGF1Padding` 进行加密
2. **Node.js端**：使用 `RSA_PKCS1_OAEP_PADDING` 替代已弃用的 `RSA_PKCS1_PADDING`

#### 示例代码对比

**Node.js旧版本（已弃用）：**

```javascript
crypto.publicEncrypt({
    key: publicKey,
    padding: crypto.constants.RSA_PKCS1_PADDING
}, buffer);
```

**Node.js新版本（推荐）：**

```javascript
crypto.publicEncrypt({
    key: publicKey,
    padding: crypto.constants.RSA_PKCS1_OAEP_PADDING,
    oaepHash: 'sha256'
}, buffer);
```

**Java端（本项目）：**

```java
Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
```

这确保了Java端和Node.js端的加密兼容性。

## 📋 项目简介

Verifier 是一个专为 Minecraft 服务器设计的验证插件，提供安全的用户验证链接生成功能。该插件使用 RSA
加密技术确保数据安全，支持多种验证操作，并具有完善的权限系统和冷却机制。

## ✨ 主要功能

- 🔐 **RSA 加密**: 支持 1024、2048、3072、4096 位 RSA 密钥
- 🔗 **验证链接生成**: 支持登录、注册、验证、重置等多种操作
- 🗄️ **数据库管理**: 使用 HikariCP 连接池，支持 MySQL 数据库
- ⏱️ **冷却系统**: 防止恶意请求，可配置冷却时间
- 🎨 **美观消息**: 支持 MiniMessage 格式的彩色消息
- 🔑 **权限系统**: 完善的权限节点管理
- 🔄 **热重载**: 支持配置文件热重载

## 🛠️ 安装要求

- **Minecraft 版本**: 1.16+
- **服务端**: Spigot/Paper
- **Java 版本**: 8+
- **数据库**: MySQL 5.7+

## 📦 安装步骤

1. 下载最新版本的 `Verifier-1.0.0.jar`
2. 将插件文件放入服务器的 `plugins` 文件夹
3. 启动服务器以生成配置文件
4. 配置数据库连接信息
5. 重启服务器或使用 `/verifier reload` 重载配置

## ⚙️ 配置说明

### config.yml

```yaml
database:
  host: "localhost"          # 数据库地址
  port: 3306                 # 数据库端口
  database: "authlinker"     # 数据库名称
  username: "root"           # 数据库用户名
  password: "password"       # 数据库密码
  ssl: false                 # 是否启用SSL
  table_name: "verifier"     # 数据表名称

settings:
  salt: "abc123"                    # 加密盐值
  token_length: 12                  # 令牌长度
  endpoint: "https://localhost/verify?data={data}&hash={hash}"  # 验证端点
  cooldown: 120                     # 冷却时间（秒）
  expired_time: 300                 # 令牌过期时间（秒）
  rsa_key_size: 2048               # RSA密钥位数
```

## 🎮 使用方法

### 基础命令

```
/verifier help              # 显示帮助信息
/verifier info              # 显示插件信息
/verifier keygen            # 生成RSA密钥对
/verifier reload            # 重载配置文件
```

### 生成验证链接

```
/verifier gen login         # 生成登录验证链接
/verifier gen register      # 生成注册验证链接
/verifier gen verify        # 生成验证链接
/verifier gen reset         # 生成重置验证链接
```

### 命令别名

- `/verify`
- `/auth`

## 🔐 权限节点

| 权限节点                              | 描述       | 默认值  |
|-----------------------------------|----------|------|
| `miaomc.verifier.admin`           | 管理员权限    | op   |
| `miaomc.verifier.info`            | 查看插件信息   | op   |
| `miaomc.verifier.action.*`        | 使用所有验证操作 | op   |
| `miaomc.verifier.action.login`    | 生成登录链接   | true |
| `miaomc.verifier.action.register` | 生成注册链接   | true |
| `miaomc.verifier.action.verify`   | 生成验证链接   | true |
| `miaomc.verifier.action.reset`    | 生成重置链接   | true |

## 🏗️ 项目结构

```
src/main/java/com/miaomc/verifier/
├── Verifier.java              # 主类
├── commands/
│   └── VerifierCommand.java   # 命令处理
├── crypto/
│   └── RSAManager.java        # RSA加密管理
├── database/
│   └── DatabaseManager.java   # 数据库管理
├── managers/
│   ├── CooldownManager.java   # 冷却管理
│   └── TokenManager.java      # 令牌管理
└── utils/
    └── MessageUtil.java       # 消息工具
```

## 🔧 开发环境

### 构建要求

- Maven 3.6+
- Java 8+

### 构建步骤

```bash
git clone <repository-url>
cd Verifier
mvn clean package
```

编译完成后，插件 jar 文件将在 `target/` 目录下生成。

### 依赖库

- **Spigot API 1.16.5**: Minecraft 服务端 API
- **Adventure API**: 现代化消息系统
- **HikariCP**: 高性能数据库连接池
- **MySQL Connector**: MySQL 数据库驱动
- **Gson**: JSON 数据处理

## 🐛 故障排除

### 常见问题

1. **数据库连接失败**
    - 检查数据库配置信息
    - 确认数据库服务正在运行
    - 验证用户名和密码

2. **RSA密钥加载失败**
    - 使用 `/verifier keygen` 重新生成密钥
    - 检查服务器权限设置

3. **冷却时间问题**
    - 在配置文件中调整 `cooldown` 值
    - 使用 `/verifier reload` 重载配置

## 📝 更新日志

### v1.0.0

- 初始版本发布
- 支持基础验证功能
- RSA 加密支持
- 数据库管理
- 权限系统
- 冷却机制

## 👥 贡献

欢迎提交 Issue 和 Pull Request 来改进这个项目！

## 📄 许可证

本项目使用 MIT 许可证 - 查看 [LICENSE](LICENSE) 文件了解详情。

## 👨‍💻 作者

- **KumaKorin** - [网站](https://Korin.im)

## 🆘 支持

如果你遇到任何问题或需要帮助，请：

1. 查看本 README 的故障排除部分
2. 提交 Issue 描述你的问题
3. 访问作者网站获取更多支持

---

**感谢使用 Verifier 插件！** 🎉
