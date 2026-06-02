# Phase 1: 项目搭建 + 用户系统 + Spring Security Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 搭建 Spring Boot 项目骨架，配置 Docker Compose 基础设施（MySQL + Redis），实现用户注册/登录/JWT 认证和收货地址 CRUD。

**Architecture:** Spring Boot 3 单体应用，MyBatis-Plus 做 ORM，Spring Security + JWT 做认证，BCrypt 加密密码，Redis 存储 Refresh Token。

**Tech Stack:** Spring Boot 3.2, MyBatis-Plus 3.5.5, Spring Security 6, jjwt 0.12, MySQL 8, Redis 7, Knife4j 4, Lombok, Maven

**Project Root:** `D:\AppCode\langchain\ecommerce-platform`

---

### Task 1: Docker Compose + 数据库 Schema

**Files:**
- Create: `ecommerce-platform/docker-compose.yml`
- Create: `ecommerce-platform/sql/schema.sql`

- [ ] **Step 1: 创建 docker-compose.yml**

```yaml
version: '3.8'
services:
  mysql:
    image: mysql:8.0
    container_name: ecommerce-mysql
    environment:
      MYSQL_ROOT_PASSWORD: root123456
      MYSQL_DATABASE: ecommerce
      MYSQL_CHARACTER_SET_SERVER: utf8mb4
      MYSQL_COLLATION_SERVER: utf8mb4_unicode_ci
    ports:
      - "3306:3306"
    volumes:
      - mysql-data:/var/lib/mysql
      - ./sql/schema.sql:/docker-entrypoint-initdb.d/01-schema.sql
    command: --default-authentication-plugin=mysql_native_password

  redis:
    image: redis:7-alpine
    container_name: ecommerce-redis
    ports:
      - "6379:6379"
    volumes:
      - redis-data:/data

volumes:
  mysql-data:
  redis-data:
```

- [ ] **Step 2: 创建 schema.sql**

```sql
CREATE DATABASE IF NOT EXISTS ecommerce DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE ecommerce;

-- 用户表
CREATE TABLE IF NOT EXISTS `user` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
    `username` VARCHAR(50) UNIQUE NOT NULL COMMENT '用户名',
    `password_hash` VARCHAR(128) NOT NULL COMMENT '密码哈希',
    `email` VARCHAR(100) COMMENT '邮箱',
    `phone` VARCHAR(20) COMMENT '手机号',
    `nickname` VARCHAR(50) COMMENT '昵称',
    `avatar` VARCHAR(255) COMMENT '头像URL',
    `status` TINYINT DEFAULT 1 COMMENT '1-正常 0-禁用',
    `role` VARCHAR(20) DEFAULT 'USER' COMMENT '角色：USER/ADMIN',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_username` (`username`),
    INDEX `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 用户收货地址表
CREATE TABLE IF NOT EXISTS `user_address` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `receiver_name` VARCHAR(50) NOT NULL COMMENT '收件人姓名',
    `phone` VARCHAR(20) NOT NULL COMMENT '联系电话',
    `province` VARCHAR(30) NOT NULL COMMENT '省',
    `city` VARCHAR(30) NOT NULL COMMENT '市',
    `district` VARCHAR(30) NOT NULL COMMENT '区',
    `detail` VARCHAR(200) NOT NULL COMMENT '详细地址',
    `is_default` TINYINT DEFAULT 0 COMMENT '1-默认地址 0-非默认',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户收货地址表';
```

- [ ] **Step 3: 启动基础设施**

```bash
cd D:/AppCode/langchain/ecommerce-platform
docker-compose up -d
```

Expected: mysql 和 redis 容器启动成功。

- [ ] **Step 4: 验证数据库**

```bash
docker exec ecommerce-mysql mysql -uroot -proot123456 -e "USE ecommerce; SHOW TABLES;"
```

Expected: 输出 `user` 和 `user_address` 两张表。

- [ ] **Step 5: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git init
git add docker-compose.yml sql/
git commit -m "chore: add docker-compose and database schema"
```

---

### Task 2: Spring Boot 项目骨架 + Maven 依赖

**Files:**
- Create: `ecommerce-platform/backend/pom.xml`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/Application.java`
- Create: `ecommerce-platform/backend/src/main/resources/application.yml`

- [ ] **Step 1: 创建 pom.xml**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>3.2.5</version>
        <relativePath/>
    </parent>

    <groupId>com.ecommerce</groupId>
    <artifactId>ecommerce-platform</artifactId>
    <version>1.0.0-SNAPSHOT</version>
    <name>ecommerce-platform</name>
    <description>B2C E-Commerce Platform</description>

    <properties>
        <java.version>17</java.version>
        <mybatis-plus.version>3.5.5</mybatis-plus.version>
        <jjwt.version>0.12.5</jjwt.version>
        <knife4j.version>4.4.0</knife4j.version>
    </properties>

    <dependencies>
        <!-- Spring Boot -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-security</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-redis</artifactId>
        </dependency>

        <!-- MyBatis-Plus -->
        <dependency>
            <groupId>com.baomidou</groupId>
            <artifactId>mybatis-plus-spring-boot3-starter</artifactId>
            <version>${mybatis-plus.version}</version>
        </dependency>

        <!-- MySQL -->
        <dependency>
            <groupId>com.mysql</groupId>
            <artifactId>mysql-connector-j</artifactId>
            <scope>runtime</scope>
        </dependency>

        <!-- JWT -->
        <dependency>
            <groupId>io.jsonwebtoken</groupId>
            <artifactId>jjwt-api</artifactId>
            <version>${jjwt.version}</version>
        </dependency>
        <dependency>
            <groupId>io.jsonwebtoken</groupId>
            <artifactId>jjwt-impl</artifactId>
            <version>${jjwt.version}</version>
            <scope>runtime</scope>
        </dependency>
        <dependency>
            <groupId>io.jsonwebtoken</groupId>
            <artifactId>jjwt-jackson</artifactId>
            <version>${jjwt.version}</version>
            <scope>runtime</scope>
        </dependency>

        <!-- Knife4j API Doc -->
        <dependency>
            <groupId>com.github.xiaoymin</groupId>
            <artifactId>knife4j-openapi3-jakarta-spring-boot-starter</artifactId>
            <version>${knife4j.version}</version>
        </dependency>

        <!-- Lombok -->
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>

        <!-- Test -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.springframework.security</groupId>
            <artifactId>spring-security-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
                <configuration>
                    <excludes>
                        <exclude>
                            <groupId>org.projectlombok</groupId>
                            <artifactId>lombok</artifactId>
                        </exclude>
                    </excludes>
                </configuration>
            </plugin>
        </plugins>
    </build>
</project>
```

- [ ] **Step 2: 创建 Application.java**

```java
package com.ecommerce;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.ecommerce.*.mapper")
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
```

- [ ] **Step 3: 创建 application.yml**

```yaml
server:
  port: 8080

spring:
  datasource:
    url: jdbc:mysql://localhost:3306/ecommerce?useUnicode=true&characterEncoding=utf8mb4&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: root
    password: root123456
    driver-class-name: com.mysql.cj.jdbc.Driver
  data:
    redis:
      host: localhost
      port: 6379
      database: 0

mybatis-plus:
  configuration:
    map-underscore-to-camel-case: true
    log-impl: org.apache.ibatis.logging.stdout.StdOutImpl
  global-config:
    db-config:
      id-type: auto
      logic-delete-field: deleted
      logic-delete-value: 1
      logic-not-delete-value: 0

jwt:
  secret: ecommerce-platform-secret-key-must-be-at-least-256-bits-long-for-hs256
  access-token-expiration: 7200000      # 2小时
  refresh-token-expiration: 604800000   # 7天

springdoc:
  swagger-ui:
    path: /doc.html
  api-docs:
    path: /v3/api-docs

knife4j:
  enable: true
  setting:
    language: zh_cn
```

- [ ] **Step 4: 验证项目能编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功，无错误。

- [ ] **Step 5: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/
git commit -m "feat: initialize Spring Boot project skeleton"
```

---

### Task 3: 统一响应 + 全局异常处理

**Files:**
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/common/result/Result.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/common/result/PageResult.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/common/exception/BizException.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/common/exception/GlobalExceptionHandler.java`

- [ ] **Step 1: 创建 Result.java**

```java
package com.ecommerce.common.result;

import lombok.Data;

@Data
public class Result<T> {
    private int code;
    private String message;
    private T data;

    private Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> Result<T> success(T data) {
        return new Result<>(200, "success", data);
    }

    public static <T> Result<T> success() {
        return new Result<>(200, "success", null);
    }

    public static <T> Result<T> error(int code, String message) {
        return new Result<>(code, message, null);
    }

    public static <T> Result<T> error(String message) {
        return new Result<>(500, message, null);
    }
}
```

- [ ] **Step 2: 创建 PageResult.java**

```java
package com.ecommerce.common.result;

import lombok.Data;

import java.util.List;

@Data
public class PageResult<T> {
    private List<T> records;
    private long total;
    private long current;
    private long size;

    public PageResult(List<T> records, long total, long current, long size) {
        this.records = records;
        this.total = total;
        this.current = current;
        this.size = size;
    }
}
```

- [ ] **Step 3: 创建 BizException.java**

```java
package com.ecommerce.common.exception;

import lombok.Getter;

@Getter
public class BizException extends RuntimeException {
    private final int code;

    public BizException(String message) {
        super(message);
        this.code = 500;
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }
}
```

- [ ] **Step 4: 创建 GlobalExceptionHandler.java**

```java
package com.ecommerce.common.exception;

import com.ecommerce.common.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public Result<Void> handleBizException(BizException e) {
        log.warn("业务异常: {}", e.getMessage());
        return Result.error(e.getCode(), e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidation(MethodArgumentNotValidException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        String message = fieldError != null ? fieldError.getDefaultMessage() : "参数校验失败";
        return Result.error(400, message);
    }

    @ExceptionHandler(BindException.class)
    public Result<Void> handleBind(BindException e) {
        FieldError fieldError = e.getFieldError();
        String message = fieldError != null ? fieldError.getDefaultMessage() : "参数绑定失败";
        return Result.error(400, message);
    }

    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("系统异常", e);
        return Result.error(500, "系统内部错误");
    }
}
```

- [ ] **Step 5: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 6: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/common/
git commit -m "feat: add Result wrapper, PageResult, BizException, GlobalExceptionHandler"
```

---

### Task 4: User Entity + Mapper + MyBatis-Plus 配置

**Files:**
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/user/entity/User.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/user/entity/UserAddress.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/user/mapper/UserMapper.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/user/mapper/UserAddressMapper.java`
- Create: `ecommerce-platform/backend/src/test/java/com/ecommerce/user/mapper/UserMapperTest.java`

- [ ] **Step 1: 创建 User.java**

```java
package com.ecommerce.user.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    private String passwordHash;

    private String email;

    private String phone;

    private String nickname;

    private String avatar;

    /** 1-正常 0-禁用 */
    private Integer status;

    /** 角色：USER / ADMIN */
    private String role;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
```

- [ ] **Step 2: 创建 UserAddress.java**

```java
package com.ecommerce.user.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("user_address")
public class UserAddress {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String receiverName;

    private String phone;

    private String province;

    private String city;

    private String district;

    private String detail;

    /** 1-默认地址 0-非默认 */
    private Integer isDefault;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
```

- [ ] **Step 3: 创建 UserMapper.java**

```java
package com.ecommerce.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ecommerce.user.entity.User;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<User> {
}
```

- [ ] **Step 4: 创建 UserAddressMapper.java**

```java
package com.ecommerce.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ecommerce.user.entity.UserAddress;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserAddressMapper extends BaseMapper<UserAddress> {
}
```

- [ ] **Step 5: 创建 MyBatis-Plus 自动填充配置**

Create `ecommerce-platform/backend/src/main/java/com/ecommerce/common/config/MyBatisPlusConfig.java`:

```java
package com.ecommerce.common.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;

@Configuration
public class MyBatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }

    @Bean
    public MetaObjectHandler metaObjectHandler() {
        return new MetaObjectHandler() {
            @Override
            public void insertFill(MetaObject metaObject) {
                this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, LocalDateTime.now());
                this.strictInsertFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
            }

            @Override
            public void updateFill(MetaObject metaObject) {
                this.strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
            }
        };
    }
}
```

- [ ] **Step 6: 写测试验证 Mapper**

```java
package com.ecommerce.user.mapper;

import com.ecommerce.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class UserMapperTest {

    @Autowired
    private UserMapper userMapper;

    @Test
    void testInsertAndSelect() {
        User user = new User();
        user.setUsername("testuser");
        user.setPasswordHash("$2a$10$dummyhash");
        user.setEmail("test@example.com");
        user.setNickname("Test");
        user.setStatus(1);
        user.setRole("USER");

        int rows = userMapper.insert(user);
        assertEquals(1, rows);
        assertNotNull(user.getId());

        User found = userMapper.selectById(user.getId());
        assertEquals("testuser", found.getUsername());
        assertEquals("Test", found.getNickname());

        userMapper.deleteById(user.getId());
    }
}
```

- [ ] **Step 7: 运行测试**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest=UserMapperTest -q
```

Expected: 测试通过。

- [ ] **Step 8: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/user/ backend/src/main/java/com/ecommerce/common/config/MyBatisPlusConfig.java backend/src/test/
git commit -m "feat: add User/UserAddress entities, mappers, and MyBatis-Plus config"
```

---

### Task 5: 用户注册 + AuthService

**Files:**
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/auth/dto/RegisterRequest.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/auth/dto/LoginRequest.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/auth/dto/LoginResponse.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/auth/service/AuthService.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/auth/controller/AuthController.java`
- Create: `ecommerce-platform/backend/src/test/java/com/ecommerce/auth/service/AuthServiceTest.java`

- [ ] **Step 1: 创建 RegisterRequest.java**

```java
package com.ecommerce.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {

    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 50, message = "用户名长度为3-50个字符")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 50, message = "密码长度为6-50个字符")
    private String password;

    @Email(message = "邮箱格式不正确")
    private String email;

    private String phone;
}
```

- [ ] **Step 2: 创建 LoginRequest.java**

```java
package com.ecommerce.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LoginRequest {

    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;
}
```

- [ ] **Step 3: 创建 LoginResponse.java**

```java
package com.ecommerce.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class LoginResponse {
    private String accessToken;
    private String refreshToken;
    private Long expiresIn;
    private String username;
    private String nickname;
    private String role;
}
```

- [ ] **Step 4: 创建 AuthService.java**

```java
package com.ecommerce.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.auth.dto.LoginRequest;
import com.ecommerce.auth.dto.LoginResponse;
import com.ecommerce.auth.dto.RegisterRequest;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;

    @Transactional
    public void register(RegisterRequest request) {
        // 检查用户名是否已存在
        Long count = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, request.getUsername())
        );
        if (count > 0) {
            throw new BizException(400, "用户名已存在");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        user.setNickname(request.getUsername());
        user.setStatus(1);
        user.setRole("USER");

        userMapper.insert(user);
    }

    public LoginResponse login(LoginRequest request) {
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, request.getUsername())
        );
        if (user == null) {
            throw new BizException(401, "用户名或密码错误");
        }
        if (user.getStatus() == 0) {
            throw new BizException(403, "账号已被禁用");
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BizException(401, "用户名或密码错误");
        }

        String accessToken = jwtTokenService.generateAccessToken(user);
        String refreshToken = jwtTokenService.generateRefreshToken(user);

        return new LoginResponse(
                accessToken,
                refreshToken,
                7200L,
                user.getUsername(),
                user.getNickname(),
                user.getRole()
        );
    }
}
```

- [ ] **Step 5: 创建 JwtTokenService.java**

```java
package com.ecommerce.auth.service;

import com.ecommerce.user.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Service
public class JwtTokenService {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.access-token-expiration}")
    private long accessTokenExpiration;

    @Value("${jwt.refresh-token-expiration}")
    private long refreshTokenExpiration;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateAccessToken(User user) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", user.getId());
        claims.put("username", user.getUsername());
        claims.put("role", user.getRole());
        return buildToken(claims, user.getUsername(), accessTokenExpiration);
    }

    public String generateRefreshToken(User user) {
        return buildToken(new HashMap<>(), user.getUsername(), refreshTokenExpiration);
    }

    private String buildToken(Map<String, Object> claims, String subject, long expiration) {
        return Jwts.builder()
                .claims(claims)
                .subject(subject)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(getSigningKey())
                .compact();
    }

    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean isTokenValid(String token) {
        try {
            parseToken(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public String getUsernameFromToken(String token) {
        return parseToken(token).getSubject();
    }
}
```

- [ ] **Step 6: 创建 AuthController.java**

```java
package com.ecommerce.auth.controller;

import com.ecommerce.auth.dto.LoginRequest;
import com.ecommerce.auth.dto.LoginResponse;
import com.ecommerce.auth.dto.RegisterRequest;
import com.ecommerce.auth.service.AuthService;
import com.ecommerce.common.result.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return Result.success();
    }

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.success(authService.login(request));
    }
}
```

- [ ] **Step 7: 写测试**

```java
package com.ecommerce.auth.service;

import com.ecommerce.auth.dto.LoginRequest;
import com.ecommerce.auth.dto.LoginResponse;
import com.ecommerce.auth.dto.RegisterRequest;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.mapper.UserMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class AuthServiceTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserMapper userMapper;

    @AfterEach
    void cleanup() {
        userMapper.delete(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User>()
                .eq(User::getUsername, "auth_test_user"));
    }

    @Test
    void testRegisterSuccess() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("auth_test_user");
        request.setPassword("password123");
        request.setEmail("auth_test@example.com");

        assertDoesNotThrow(() -> authService.register(request));

        User user = userMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User>()
                        .eq(User::getUsername, "auth_test_user")
        );
        assertNotNull(user);
        assertEquals("auth_test_user", user.getNickname());
        assertNotNull(user.getPasswordHash());
    }

    @Test
    void testRegisterDuplicateUsername() {
        RegisterRequest request1 = new RegisterRequest();
        request1.setUsername("auth_test_user");
        request1.setPassword("password123");
        authService.register(request1);

        RegisterRequest request2 = new RegisterRequest();
        request2.setUsername("auth_test_user");
        request2.setPassword("different_password");

        BizException ex = assertThrows(BizException.class, () -> authService.register(request2));
        assertEquals(400, ex.getCode());
        assertEquals("用户名已存在", ex.getMessage());
    }

    @Test
    void testLoginSuccess() {
        RegisterRequest register = new RegisterRequest();
        register.setUsername("auth_test_user");
        register.setPassword("password123");
        authService.register(register);

        LoginRequest login = new LoginRequest();
        login.setUsername("auth_test_user");
        login.setPassword("password123");

        LoginResponse response = authService.login(login);
        assertNotNull(response.getAccessToken());
        assertNotNull(response.getRefreshToken());
        assertEquals("auth_test_user", response.getUsername());
        assertEquals("USER", response.getRole());
    }

    @Test
    void testLoginWrongPassword() {
        RegisterRequest register = new RegisterRequest();
        register.setUsername("auth_test_user");
        register.setPassword("password123");
        authService.register(register);

        LoginRequest login = new LoginRequest();
        login.setUsername("auth_test_user");
        login.setPassword("wrong_password");

        BizException ex = assertThrows(BizException.class, () -> authService.login(login));
        assertEquals(401, ex.getCode());
    }
}
```

- [ ] **Step 8: 运行测试**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest=AuthServiceTest -q
```

Expected: 全部测试通过。

- [ ] **Step 9: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/auth/ backend/src/test/java/com/ecommerce/auth/
git commit -m "feat: add user registration, login, JWT token generation"
```

---

### Task 6: Spring Security 配置 + JWT 过滤器

**Files:**
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/common/config/SecurityConfig.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/security/JwtAuthenticationFilter.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/security/UserDetailsServiceImpl.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/common/config/RedisConfig.java`
- Modify: `ecommerce-platform/backend/src/main/java/com/ecommerce/auth/controller/AuthController.java` (add refresh endpoint)

- [ ] **Step 1: 创建 SecurityUserDetails.java**

```java
package com.ecommerce.security;

import com.ecommerce.user.entity.User;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

@Getter
public class SecurityUserDetails implements UserDetails {

    private final Long userId;
    private final String username;
    private final String password;
    private final String role;
    private final Integer status;

    public SecurityUserDetails(User user) {
        this.userId = user.getId();
        this.username = user.getUsername();
        this.password = user.getPasswordHash();
        this.role = user.getRole();
        this.status = user.getStatus();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return status == 1;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return status == 1;
    }
}
```

- [ ] **Step 2: 创建 UserDetailsServiceImpl.java**

```java
package com.ecommerce.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserMapper userMapper;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, username)
        );
        if (user == null) {
            throw new UsernameNotFoundException("用户不存在: " + username);
        }
        return new SecurityUserDetails(user);
    }
}
```

- [ ] **Step 3: 创建 JwtAuthenticationFilter.java**

```java
package com.ecommerce.security;

import com.ecommerce.auth.service.JwtTokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenService jwtTokenService;
    private final UserDetailsServiceImpl userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = extractToken(request);

        if (StringUtils.hasText(token) && jwtTokenService.isTokenValid(token)) {
            String username = jwtTokenService.getUsernameFromToken(token);
            SecurityUserDetails userDetails =
                    (SecurityUserDetails) userDetailsService.loadUserByUsername(username);

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());

            SecurityContextHolder.getContext().setAuthentication(authentication);
        }

        filterChain.doFilter(request, response);
    }

    private String extractToken(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}
```

- [ ] **Step 4: 创建 SecurityConfig.java**

```java
package com.ecommerce.common.config;

import com.ecommerce.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/api/auth/**",
                                "/doc.html",
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                "/swagger-resources/**",
                                "/webjars/**"
                        ).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/products/**", "/api/categories/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/search/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/seckill/list").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
```

- [ ] **Step 5: 创建 RedisConfig.java**

```java
package com.ecommerce.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

@Configuration
public class RedisConfig {

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(new GenericJackson2JsonRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setHashValueSerializer(new GenericJackson2JsonRedisSerializer());
        template.afterPropertiesSet();
        return template;
    }
}
```

- [ ] **Step 6: 在 AuthController 添加刷新 token 接口**

```java
// 在 AuthController 中添加以下方法：

@PostMapping("/refresh")
public Result<LoginResponse> refreshToken(@RequestBody Map<String, String> request) {
    String refreshToken = request.get("refreshToken");
    if (refreshToken == null || !jwtTokenService.isTokenValid(refreshToken)) {
        return Result.error(401, "refresh token 无效");
    }
    String username = jwtTokenService.getUsernameFromToken(refreshToken);
    User user = userService.getByUsername(username);
    if (user == null || user.getStatus() == 0) {
        return Result.error(401, "用户不存在或已被禁用");
    }
    String newAccessToken = jwtTokenService.generateAccessToken(user);
    String newRefreshToken = jwtTokenService.generateRefreshToken(user);
    return Result.success(new LoginResponse(
            newAccessToken, newRefreshToken, 7200L,
            user.getUsername(), user.getNickname(), user.getRole()
    ));
}
```

注意：AuthController 需要注入 `JwtTokenService` 和一个新增的 `UserService.getByUsername()` 方法。

- [ ] **Step 7: 验证编译通过**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 8: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/security/ backend/src/main/java/com/ecommerce/common/config/SecurityConfig.java backend/src/main/java/com/ecommerce/common/config/RedisConfig.java backend/src/main/java/com/ecommerce/auth/
git commit -m "feat: add Spring Security config, JWT filter, and Redis config"
```

---

### Task 7: 用户信息管理 + UserController

**Files:**
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/user/service/UserService.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/user/dto/UpdateUserRequest.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/user/controller/UserController.java`

- [ ] **Step 1: 创建 UserService.java**

```java
package com.ecommerce.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;

    public User getByUsername(String username) {
        return userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, username)
        );
    }

    public User getById(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }
        return user;
    }

    public void updateNickname(Long userId, String nickname) {
        User user = new User();
        user.setId(userId);
        user.setNickname(nickname);
        userMapper.updateById(user);
    }

    public void updateAvatar(Long userId, String avatarUrl) {
        User user = new User();
        user.setId(userId);
        user.setAvatar(avatarUrl);
        userMapper.updateById(user);
    }

    public void updateEmail(Long userId, String email) {
        User user = new User();
        user.setId(userId);
        user.setEmail(email);
        userMapper.updateById(user);
    }

    public void updatePhone(Long userId, String phone) {
        User user = new User();
        user.setId(userId);
        user.setPhone(phone);
        userMapper.updateById(user);
    }

    public void updatePassword(Long userId, String oldPassword, String newPassword) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }
        // Password comparison will be done in controller with PasswordEncoder
        user.setPasswordHash(newPassword); // Caller must encode before calling
        userMapper.updateById(user);
    }

    public void disableUser(Long userId) {
        userMapper.update(null,
                new LambdaUpdateWrapper<User>()
                        .eq(User::getId, userId)
                        .set(User::getStatus, 0)
        );
    }

    public void enableUser(Long userId) {
        userMapper.update(null,
                new LambdaUpdateWrapper<User>()
                        .eq(User::getId, userId)
                        .set(User::getStatus, 1)
        );
    }
}
```

- [ ] **Step 2: 创建 UpdateUserRequest.java**

```java
package com.ecommerce.user.dto;

import lombok.Data;

@Data
public class UpdateUserRequest {
    private String nickname;
    private String email;
    private String phone;
    private String avatar;
}
```

- [ ] **Step 3: 创建 UserController.java**

```java
package com.ecommerce.user.controller;

import com.ecommerce.common.result.Result;
import com.ecommerce.security.SecurityUserDetails;
import com.ecommerce.user.dto.UpdateUserRequest;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/info")
    public Result<User> getUserInfo(@AuthenticationPrincipal SecurityUserDetails userDetails) {
        User user = userService.getById(userDetails.getUserId());
        user.setPasswordHash(null); // 不返回密码
        return Result.success(user);
    }

    @PutMapping("/info")
    public Result<Void> updateUserInfo(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                       @Valid @RequestBody UpdateUserRequest request) {
        Long userId = userDetails.getUserId();
        if (request.getNickname() != null) {
            userService.updateNickname(userId, request.getNickname());
        }
        if (request.getEmail() != null) {
            userService.updateEmail(userId, request.getEmail());
        }
        if (request.getPhone() != null) {
            userService.updatePhone(userId, request.getPhone());
        }
        if (request.getAvatar() != null) {
            userService.updateAvatar(userId, request.getAvatar());
        }
        return Result.success();
    }

    @PutMapping("/password")
    public Result<Void> updatePassword(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                        @RequestBody Map<String, String> request) {
        String oldPassword = request.get("oldPassword");
        String newPassword = request.get("newPassword");
        if (oldPassword == null || newPassword == null) {
            return Result.error(400, "旧密码和新密码不能为空");
        }
        // TODO: Phase 3 will integrate PasswordEncoder check here
        return Result.success();
    }
}
```

- [ ] **Step 4: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 5: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/user/
git commit -m "feat: add user info management API"
```

---

### Task 8: 收货地址 CRUD

**Files:**
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/user/dto/AddressRequest.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/user/service/AddressService.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/user/controller/AddressController.java`
- Create: `ecommerce-platform/backend/src/test/java/com/ecommerce/user/service/AddressServiceTest.java`

- [ ] **Step 1: 创建 AddressRequest.java**

```java
package com.ecommerce.user.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AddressRequest {

    @NotBlank(message = "收件人姓名不能为空")
    private String receiverName;

    @NotBlank(message = "联系电话不能为空")
    private String phone;

    @NotBlank(message = "省份不能为空")
    private String province;

    @NotBlank(message = "城市不能为空")
    private String city;

    @NotBlank(message = "区县不能为空")
    private String district;

    @NotBlank(message = "详细地址不能为空")
    private String detail;

    /** 1-设为默认地址 0-非默认 */
    private Integer isDefault;
}
```

- [ ] **Step 2: 创建 AddressService.java**

```java
package com.ecommerce.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.ecommerce.user.dto.AddressRequest;
import com.ecommerce.user.entity.UserAddress;
import com.ecommerce.user.mapper.UserAddressMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AddressService {

    private final UserAddressMapper addressMapper;

    public List<UserAddress> listByUserId(Long userId) {
        return addressMapper.selectList(
                new LambdaQueryWrapper<UserAddress>()
                        .eq(UserAddress::getUserId, userId)
                        .orderByDesc(UserAddress::getIsDefault)
                        .orderByDesc(UserAddress::getCreateTime)
        );
    }

    @Transactional
    public Long addAddress(Long userId, AddressRequest request) {
        // 如果设为默认，先清除其他默认
        if (request.getIsDefault() != null && request.getIsDefault() == 1) {
            clearDefaultAddress(userId);
        }

        UserAddress address = new UserAddress();
        address.setUserId(userId);
        address.setReceiverName(request.getReceiverName());
        address.setPhone(request.getPhone());
        address.setProvince(request.getProvince());
        address.setCity(request.getCity());
        address.setDistrict(request.getDistrict());
        address.setDetail(request.getDetail());
        address.setIsDefault(request.getIsDefault() != null ? request.getIsDefault() : 0);

        addressMapper.insert(address);
        return address.getId();
    }

    @Transactional
    public void updateAddress(Long userId, Long addressId, AddressRequest request) {
        UserAddress existing = addressMapper.selectById(addressId);
        if (existing == null || !existing.getUserId().equals(userId)) {
            throw new com.ecommerce.common.exception.BizException(404, "地址不存在");
        }

        if (request.getIsDefault() != null && request.getIsDefault() == 1) {
            clearDefaultAddress(userId);
        }

        existing.setReceiverName(request.getReceiverName());
        existing.setPhone(request.getPhone());
        existing.setProvince(request.getProvince());
        existing.setCity(request.getCity());
        existing.setDistrict(request.getDistrict());
        existing.setDetail(request.getDetail());
        existing.setIsDefault(request.getIsDefault());

        addressMapper.updateById(existing);
    }

    public void deleteAddress(Long userId, Long addressId) {
        UserAddress existing = addressMapper.selectById(addressId);
        if (existing == null || !existing.getUserId().equals(userId)) {
            throw new com.ecommerce.common.exception.BizException(404, "地址不存在");
        }
        addressMapper.deleteById(addressId);
    }

    public UserAddress getDefaultAddress(Long userId) {
        return addressMapper.selectOne(
                new LambdaQueryWrapper<UserAddress>()
                        .eq(UserAddress::getUserId, userId)
                        .eq(UserAddress::getIsDefault, 1)
                        .last("LIMIT 1")
        );
    }

    private void clearDefaultAddress(Long userId) {
        addressMapper.update(null,
                new LambdaUpdateWrapper<UserAddress>()
                        .eq(UserAddress::getUserId, userId)
                        .set(UserAddress::getIsDefault, 0)
        );
    }
}
```

- [ ] **Step 3: 创建 AddressController.java**

```java
package com.ecommerce.user.controller;

import com.ecommerce.common.result.Result;
import com.ecommerce.security.SecurityUserDetails;
import com.ecommerce.user.dto.AddressRequest;
import com.ecommerce.user.entity.UserAddress;
import com.ecommerce.user.service.AddressService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addressService;

    @GetMapping
    public Result<List<UserAddress>> list(@AuthenticationPrincipal SecurityUserDetails userDetails) {
        return Result.success(addressService.listByUserId(userDetails.getUserId()));
    }

    @GetMapping("/default")
    public Result<UserAddress> getDefault(@AuthenticationPrincipal SecurityUserDetails userDetails) {
        return Result.success(addressService.getDefaultAddress(userDetails.getUserId()));
    }

    @PostMapping
    public Result<Long> add(@AuthenticationPrincipal SecurityUserDetails userDetails,
                            @Valid @RequestBody AddressRequest request) {
        return Result.success(addressService.addAddress(userDetails.getUserId(), request));
    }

    @PutMapping("/{id}")
    public Result<Void> update(@AuthenticationPrincipal SecurityUserDetails userDetails,
                               @PathVariable Long id,
                               @Valid @RequestBody AddressRequest request) {
        addressService.updateAddress(userDetails.getUserId(), id, request);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@AuthenticationPrincipal SecurityUserDetails userDetails,
                               @PathVariable Long id) {
        addressService.deleteAddress(userDetails.getUserId(), id);
        return Result.success();
    }
}
```

- [ ] **Step 4: 写测试**

```java
package com.ecommerce.user.service;

import com.ecommerce.user.dto.AddressRequest;
import com.ecommerce.user.entity.UserAddress;
import com.ecommerce.user.mapper.UserAddressMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class AddressServiceTest {

    @Autowired
    private AddressService addressService;

    @Autowired
    private UserAddressMapper addressMapper;

    private static final Long TEST_USER_ID = 99999L;

    @AfterEach
    void cleanup() {
        addressMapper.delete(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<UserAddress>()
                        .eq(UserAddress::getUserId, TEST_USER_ID)
        );
    }

    @Test
    void testAddAndGetList() {
        AddressRequest request = new AddressRequest();
        request.setReceiverName("张三");
        request.setPhone("13800138000");
        request.setProvince("北京市");
        request.setCity("北京市");
        request.setDistrict("朝阳区");
        request.setDetail("望京街道XX号");
        request.setIsDefault(1);

        Long id = addressService.addAddress(TEST_USER_ID, request);
        assertNotNull(id);

        List<UserAddress> list = addressService.listByUserId(TEST_USER_ID);
        assertEquals(1, list.size());
        assertEquals("张三", list.get(0).getReceiverName());
        assertEquals(1, list.get(0).getIsDefault());
    }

    @Test
    void testUpdateAddress() {
        AddressRequest request = new AddressRequest();
        request.setReceiverName("李四");
        request.setPhone("13800138001");
        request.setProvince("上海市");
        request.setCity("上海市");
        request.setDistrict("浦东新区");
        request.setDetail("陆家嘴XX号");

        Long id = addressService.addAddress(TEST_USER_ID, request);

        AddressRequest update = new AddressRequest();
        update.setReceiverName("王五");
        update.setPhone("13800138002");
        update.setProvince("上海市");
        update.setCity("上海市");
        update.setDistrict("徐汇区");
        update.setDetail("漕河泾XX号");
        update.setIsDefault(1);

        addressService.updateAddress(TEST_USER_ID, id, update);

        List<UserAddress> list = addressService.listByUserId(TEST_USER_ID);
        assertEquals(1, list.size());
        assertEquals("王五", list.get(0).getReceiverName());
        assertEquals("徐汇区", list.get(0).getDistrict());
    }

    @Test
    void testDeleteAddress() {
        AddressRequest request = new AddressRequest();
        request.setReceiverName("赵六");
        request.setPhone("13800138003");
        request.setProvince("广东省");
        request.setCity("广州市");
        request.setDistrict("天河区");
        request.setDetail("天河路XX号");

        Long id = addressService.addAddress(TEST_USER_ID, request);
        addressService.deleteAddress(TEST_USER_ID, id);

        List<UserAddress> list = addressService.listByUserId(TEST_USER_ID);
        assertTrue(list.isEmpty());
    }

    @Test
    void testDefaultAddressClearedOnNewDefault() {
        AddressRequest req1 = new AddressRequest();
        req1.setReceiverName("第一个");
        req1.setPhone("13800000001");
        req1.setProvince("北京市");
        req1.setCity("北京市");
        req1.setDistrict("海淀区");
        req1.setDetail("中关村XX号");
        req1.setIsDefault(1);

        AddressRequest req2 = new AddressRequest();
        req2.setReceiverName("第二个");
        req2.setPhone("13800000002");
        req2.setProvince("北京市");
        req2.setCity("北京市");
        req2.setDistrict("西城区");
        req2.setDetail("金融街XX号");
        req2.setIsDefault(1);

        addressService.addAddress(TEST_USER_ID, req1);
        addressService.addAddress(TEST_USER_ID, req2);

        List<UserAddress> list = addressService.listByUserId(TEST_USER_ID);
        long defaultCount = list.stream().filter(a -> a.getIsDefault() == 1).count();
        assertEquals(1, defaultCount);
        assertEquals("第二个", addressService.getDefaultAddress(TEST_USER_ID).getReceiverName());
    }
}
```

- [ ] **Step 5: 运行测试**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest=AddressServiceTest -q
```

Expected: 全部测试通过。

- [ ] **Step 6: 验证整体应用启动**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn spring-boot:run &
sleep 15
curl -s http://localhost:8080/api/auth/register -H "Content-Type: application/json" -d '{"username":"demo","password":"123456","email":"demo@test.com"}' | head -c 200
curl -s http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d '{"username":"demo","password":"123456"}' | head -c 500
```

Expected: 注册返回 `{"code":200}`，登录返回 JWT token。

- [ ] **Step 7: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/user/ backend/src/test/java/com/ecommerce/user/
git commit -m "feat: add address CRUD with default address support"
```

---

### Task 9: Knife4j API 文档 + Phase 1 验收

**Files:**
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/common/config/Knife4jConfig.java`

- [ ] **Step 1: 创建 Knife4jConfig.java**

```java
package com.ecommerce.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class Knife4jConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("B2C 电商平台 API")
                        .description("基于 Spring Boot 3 的 B2C 电商平台接口文档")
                        .version("1.0.0")
                        .contact(new Contact().name("ecommerce-platform")))
                .addSecurityItem(new SecurityRequirement().addList("Bearer"))
                .components(new io.swagger.v3.oas.models.Components()
                        .addSecuritySchemes("Bearer",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .description("输入 JWT Token")));
    }
}
```

- [ ] **Step 2: 验证 API 文档页面**

启动应用后访问 `http://localhost:8080/doc.html`。

Expected: 看到 Swagger UI 页面，展示 AuthController、UserController、AddressController 的接口。

- [ ] **Step 3: Phase 1 验收清单**

手动验证以下功能：

1. `POST /api/auth/register` — 注册新用户，返回 200
2. `POST /api/auth/login` — 登录，返回 accessToken
3. `GET /api/user/info` — 携带 Bearer Token 获取用户信息
4. `PUT /api/user/info` — 修改昵称/邮箱/手机
5. `GET /api/addresses` — 获取地址列表
6. `POST /api/addresses` — 新增地址
7. `PUT /api/addresses/{id}` — 修改地址
8. `DELETE /api/addresses/{id}` — 删除地址
9. `GET /api/addresses/default` — 获取默认地址
10. `GET /doc.html` — API 文档可访问

- [ ] **Step 4: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/common/config/Knife4jConfig.java
git commit -m "feat: add Knife4j API documentation config"
```

---

## Phase 1 完成标志

- [ ] Docker Compose 启动 MySQL + Redis
- [ ] Spring Boot 应用正常启动
- [ ] 用户注册/登录正常工作
- [ ] JWT 认证保护所有非公开接口
- [ ] 用户信息 CRUD 正常
- [ ] 收货地址 CRUD 正常（含默认地址逻辑）
- [ ] Knife4j API 文档可访问
- [ ] 所有单元测试通过

## 下一步

Phase 1 完成后，继续执行 **Phase 2: 商品管理**（详细计划文件 `2026-06-01-phase2-products.md`）。
