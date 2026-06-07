# 配置文件生成引擎

基于 Spring Boot + Thymeleaf 模板引擎的配置文件自动生成系统。

## 核心技术点

- **Thymeleaf TEXT 模式模板引擎**：将结构化参数渲染为各类配置文件
- **策略模式**：多种配置文件生成器独立注册，按需组合
- **文件版本管理**：每次生成覆盖旧文件，支持版本号递增
- **ZIP 打包下载**：将生成的多个文件打包为 ZIP 供下载
- **条件生成**：根据参数开关决定是否生成某些文件（如 nginx.conf 仅在启用 HTTPS 时生成）

## 技术栈

| 组件 | 技术 |
|------|------|
| 框架 | Spring Boot 3.2 |
| ORM | MyBatis Plus 3.5 |
| 模板 | Thymeleaf (TEXT mode) |
| 数据库 | MySQL 8.0 |
| 构建 | Maven |

## 运行

### 1. 创建数据库

```sql
CREATE DATABASE IF NOT EXISTS config_generator CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
```

### 2. 修改配置

编辑 `src/main/resources/application.yml`，修改数据库连接信息：

```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/config_generator
    username: root
    password: "你的密码"
```

### 3. 启动

```bash
mvn spring-boot:run
```

服务启动在 http://localhost:8083

## API 接口

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /api/projects | 创建项目（含参数） |
| GET | /api/projects | 项目列表 |
| GET | /api/projects/:id | 项目详情 |
| POST | /api/projects/:id/preview | 预览生成结果（不写入磁盘） |
| POST | /api/projects/:id/generate | 生成配置文件（写入磁盘） |
| GET | /api/projects/:id/download | 下载 ZIP 包 |

## 请求示例

### 创建项目

```bash
curl -X POST http://localhost:8083/api/projects \
  -H "Content-Type: application/json" \
  -d '{
    "name": "my-service",
    "params": {
      "appName": "my-service",
      "port": 8080,
      "goVersion": "1.23",
      "workers": 4,
      "logLevel": "info",
      "enableDb": true,
      "dbHost": "127.0.0.1",
      "dbPort": 3306,
      "dbName": "app_db",
      "dbUser": "root",
      "enableRedis": true,
      "redisHost": "127.0.0.1",
      "redisPort": 6379,
      "enableHttps": false,
      "domain": "example.com"
    }
  }'
```

### 预览生成结果

```bash
curl -X POST http://localhost:8083/api/projects/{id}/preview
```

返回：
```json
[
  { "name": "Dockerfile", "content": "FROM golang:1.23-alpine AS builder..." },
  { "name": "docker-compose.yaml", "content": "version: \"3.8\"..." },
  { "name": "configs/config.yaml", "content": "server:\n  addr: ..." },
  { "name": "Makefile", "content": ".PHONY: build run..." }
]
```

### 生成并下载

```bash
# 生成文件到磁盘
curl -X POST http://localhost:8083/api/projects/{id}/generate

# 下载 ZIP
curl -O http://localhost:8083/api/projects/{id}/download
```

## 项目结构

```
src/main/java/com/example/configgen/
├── ConfigGenApplication.java       # 启动类
├── entity/
│   └── Project.java                # 项目实体
├── mapper/
│   └── ProjectMapper.java          # MyBatis Plus Mapper
├── service/
│   └── GeneratorService.java       # 核心生成逻辑
└── controller/
    └── GeneratorController.java    # REST 接口

src/main/resources/
├── application.yml                 # 应用配置
└── templates/                      # Thymeleaf 模板
    ├── Dockerfile.txt
    ├── docker-compose.txt
    ├── config.txt
    ├── nginx.txt
    └── Makefile.txt
```

## 生成的文件

| 文件 | 条件 | 说明 |
|------|------|------|
| Dockerfile | 始终生成 | 多阶段构建，含健康检查 |
| docker-compose.yaml | 始终生成 | 按需包含 db/redis 服务 |
| configs/config.yaml | 始终生成 | 应用运行配置 |
| Makefile | 始终生成 | 构建/运行/测试命令 |
| nginx.conf | enableHttps=true | HTTPS 反向代理 + WebSocket |

## 设计思路

1. **模板与数据分离**：配置文件的结构定义在 Thymeleaf 模板中，参数通过 Context 注入
2. **条件渲染**：使用 `th:if` 控制可选段落（如数据库配置仅在 enableDb=true 时生成）
3. **一次配置多文件输出**：一组参数生成完整的部署配置集合
4. **预览与生成分离**：preview 不写磁盘（用于前端展示），generate 写入磁盘并支持下载
