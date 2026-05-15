# Part 1: Project Scaffold — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Create a runnable Maven multi-module skeleton with all three services, Docker Compose with PostgreSQL, and verified `mvn install` passing.

**Architecture:** One parent `pom.xml` manages Spring Boot BOM and shared dependency versions. Three child modules (`game-engine-service`, `game-session-service`, `ui-service`) each have their own `pom.xml`. A single `docker-compose.yml` at the repo root spins up PostgreSQL with two databases.

**Tech Stack:** Java 17, Spring Boot 3.2.5, Maven multi-module, PostgreSQL 16, Docker Compose, Flyway 9, Testcontainers 1.19.7

---

## File Map

```
flamingo/
├── pom.xml                          ← parent, Spring Boot BOM
├── .gitignore
├── docker-compose.yml
├── init-db.sql
├── game-engine-service/
│   ├── pom.xml
│   └── src/main/java/com/flamingo/engine/GameEngineApplication.java
│   └── src/main/resources/application.properties
├── game-session-service/
│   ├── pom.xml
│   └── src/main/java/com/flamingo/session/GameSessionApplication.java
│   └── src/main/resources/application.properties
└── ui-service/
    ├── pom.xml
    └── src/main/java/com/flamingo/ui/UiApplication.java
    └── src/main/resources/application.properties
```

---

## Task 1: Git init + .gitignore

**Files:**
- Create: `.gitignore`

- [ ] **Step 1: Init git repo**

```bash
cd C:/Users/Andrii_Kachur/IdeaProjects/flamingo
git init
```

Expected output: `Initialized empty Git repository in .../flamingo/.git/`

- [ ] **Step 2: Create `.gitignore`**

```
target/
*.class
*.jar
*.war
*.iml
.idea/
.vscode/
*.DS_Store
.env
.superpowers/
```

---

## Task 2: Parent POM

**Files:**
- Create: `pom.xml`

- [ ] **Step 1: Create `pom.xml`**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
         https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>3.2.5</version>
        <relativePath/>
    </parent>

    <groupId>com.flamingo</groupId>
    <artifactId>flamingo</artifactId>
    <version>1.0.0-SNAPSHOT</version>
    <packaging>pom</packaging>

    <modules>
        <module>game-engine-service</module>
        <module>game-session-service</module>
        <module>ui-service</module>
    </modules>

    <properties>
        <java.version>17</java.version>
    </properties>

    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>org.testcontainers</groupId>
                <artifactId>testcontainers-bom</artifactId>
                <version>1.19.7</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
        </dependencies>
    </dependencyManagement>
</project>
```

---

## Task 3: game-engine-service module

**Files:**
- Create: `game-engine-service/pom.xml`
- Create: `game-engine-service/src/main/java/com/flamingo/engine/GameEngineApplication.java`
- Create: `game-engine-service/src/main/resources/application.properties`
- Create: `game-engine-service/src/main/resources/db/migration/V1__create_games.sql`

- [ ] **Step 1: Create `game-engine-service/pom.xml`**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
         https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>com.flamingo</groupId>
        <artifactId>flamingo</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>

    <artifactId>game-engine-service</artifactId>

    <dependencies>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-jpa</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>
        <dependency>
            <groupId>org.flywaydb</groupId>
            <artifactId>flyway-core</artifactId>
        </dependency>
        <dependency>
            <groupId>org.postgresql</groupId>
            <artifactId>postgresql</artifactId>
            <scope>runtime</scope>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>
        <!-- test -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-testcontainers</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.testcontainers</groupId>
            <artifactId>junit-jupiter</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.testcontainers</groupId>
            <artifactId>postgresql</artifactId>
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

- [ ] **Step 2: Create `game-engine-service/src/main/java/com/flamingo/engine/GameEngineApplication.java`**

```java
package com.flamingo.engine;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class GameEngineApplication {
    public static void main(String[] args) {
        SpringApplication.run(GameEngineApplication.class, args);
    }
}
```

- [ ] **Step 3: Create `game-engine-service/src/main/resources/application.properties`**

```properties
server.port=8081
spring.datasource.url=jdbc:postgresql://localhost:5432/game_engine_db
spring.datasource.username=flamingo
spring.datasource.password=flamingo
spring.jpa.hibernate.ddl-auto=validate
spring.jpa.open-in-view=false
spring.flyway.enabled=true
```

- [ ] **Step 4: Create `game-engine-service/src/main/resources/db/migration/V1__create_games.sql`**

```sql
CREATE TABLE games (
    id             VARCHAR(36) PRIMARY KEY,
    board_state    VARCHAR(9)  NOT NULL,
    current_player VARCHAR(1),
    status         VARCHAR(20) NOT NULL,
    created_at     TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMP   NOT NULL DEFAULT NOW()
);
```

---

## Task 4: game-session-service module

**Files:**
- Create: `game-session-service/pom.xml`
- Create: `game-session-service/src/main/java/com/flamingo/session/GameSessionApplication.java`
- Create: `game-session-service/src/main/resources/application.properties`
- Create: `game-session-service/src/main/resources/db/migration/V1__create_sessions_and_moves.sql`

- [ ] **Step 1: Create `game-session-service/pom.xml`**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
         https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>com.flamingo</groupId>
        <artifactId>flamingo</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>

    <artifactId>game-session-service</artifactId>

    <dependencies>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-jpa</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>
        <dependency>
            <groupId>org.flywaydb</groupId>
            <artifactId>flyway-core</artifactId>
        </dependency>
        <dependency>
            <groupId>org.postgresql</groupId>
            <artifactId>postgresql</artifactId>
            <scope>runtime</scope>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>
        <!-- test -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-testcontainers</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.testcontainers</groupId>
            <artifactId>junit-jupiter</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.testcontainers</groupId>
            <artifactId>postgresql</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-webflux</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.wiremock</groupId>
            <artifactId>wiremock</artifactId>
            <version>3.5.4</version>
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

- [ ] **Step 2: Create `game-session-service/src/main/java/com/flamingo/session/GameSessionApplication.java`**

```java
package com.flamingo.session;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class GameSessionApplication {
    public static void main(String[] args) {
        SpringApplication.run(GameSessionApplication.class, args);
    }
}
```

- [ ] **Step 3: Create `game-session-service/src/main/resources/application.properties`**

```properties
server.port=8082
spring.datasource.url=jdbc:postgresql://localhost:5432/game_session_db
spring.datasource.username=flamingo
spring.datasource.password=flamingo
spring.jpa.hibernate.ddl-auto=validate
spring.jpa.open-in-view=false
spring.flyway.enabled=true
game.engine.url=http://localhost:8081
simulation.executor.core-pool-size=5
simulation.executor.max-pool-size=10
```

- [ ] **Step 4: Create `game-session-service/src/main/resources/db/migration/V1__create_sessions_and_moves.sql`**

```sql
CREATE TABLE sessions (
    id            VARCHAR(36) PRIMARY KEY,
    game_id       VARCHAR(36) NOT NULL,
    difficulty    VARCHAR(20) NOT NULL,
    move_delay_ms INTEGER     NOT NULL,
    status        VARCHAR(20) NOT NULL,
    created_at    TIMESTAMP   NOT NULL DEFAULT NOW()
);

CREATE TABLE moves (
    id          BIGSERIAL    PRIMARY KEY,
    session_id  VARCHAR(36)  NOT NULL REFERENCES sessions(id),
    move_number INTEGER      NOT NULL,
    player      VARCHAR(1)   NOT NULL,
    row_pos     INTEGER      NOT NULL,
    col_pos     INTEGER      NOT NULL,
    board_state VARCHAR(9)   NOT NULL,
    game_status VARCHAR(20)  NOT NULL,
    played_at   TIMESTAMP    NOT NULL DEFAULT NOW()
);
```

---

## Task 5: ui-service module

**Files:**
- Create: `ui-service/pom.xml`
- Create: `ui-service/src/main/java/com/flamingo/ui/UiApplication.java`
- Create: `ui-service/src/main/resources/application.properties`

- [ ] **Step 1: Create `ui-service/pom.xml`**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
         https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>com.flamingo</groupId>
        <artifactId>flamingo</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>

    <artifactId>ui-service</artifactId>

    <dependencies>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
```

- [ ] **Step 2: Create `ui-service/src/main/java/com/flamingo/ui/UiApplication.java`**

```java
package com.flamingo.ui;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class UiApplication {
    public static void main(String[] args) {
        SpringApplication.run(UiApplication.class, args);
    }
}
```

- [ ] **Step 3: Create `ui-service/src/main/resources/application.properties`**

```properties
server.port=8080
```

---

## Task 6: Docker Compose + infrastructure files

**Files:**
- Create: `docker-compose.yml`
- Create: `init-db.sql`

- [ ] **Step 1: Create `init-db.sql`**

```sql
CREATE DATABASE game_engine_db;
CREATE DATABASE game_session_db;
```

- [ ] **Step 2: Create `docker-compose.yml`**

```yaml
services:
  postgres:
    image: postgres:16-alpine
    container_name: flamingo-postgres
    environment:
      POSTGRES_USER: flamingo
      POSTGRES_PASSWORD: flamingo
    ports:
      - "5432:5432"
    volumes:
      - postgres_data:/var/lib/postgresql/data
      - ./init-db.sql:/docker-entrypoint-initdb.d/init-db.sql
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U flamingo"]
      interval: 5s
      timeout: 5s
      retries: 5

  game-engine-service:
    build:
      context: .
      dockerfile: game-engine-service/Dockerfile
    container_name: flamingo-game-engine
    profiles: ["full"]
    ports:
      - "8081:8081"
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/game_engine_db
      SPRING_DATASOURCE_USERNAME: flamingo
      SPRING_DATASOURCE_PASSWORD: flamingo
    depends_on:
      postgres:
        condition: service_healthy
    restart: on-failure

  game-session-service:
    build:
      context: .
      dockerfile: game-session-service/Dockerfile
    container_name: flamingo-game-session
    profiles: ["full"]
    ports:
      - "8082:8082"
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/game_session_db
      SPRING_DATASOURCE_USERNAME: flamingo
      SPRING_DATASOURCE_PASSWORD: flamingo
      GAME_ENGINE_URL: http://game-engine-service:8081
    depends_on:
      postgres:
        condition: service_healthy
    restart: on-failure

  ui-service:
    build:
      context: .
      dockerfile: ui-service/Dockerfile
    container_name: flamingo-ui
    profiles: ["full"]
    ports:
      - "8080:8080"
    depends_on:
      - game-session-service

volumes:
  postgres_data:
```

---

## Task 7: Verify build + initial commit

- [ ] **Step 1: Start PostgreSQL**

```bash
docker compose up postgres -d
```

Expected: container `flamingo-postgres` starts, healthcheck passes.

- [ ] **Step 2: Verify Maven build compiles**

```bash
mvn install -DskipTests
```

Expected output ends with: `BUILD SUCCESS`  
All three modules should appear: `game-engine-service`, `game-session-service`, `ui-service`.

- [ ] **Step 3: Verify engine starts**

```bash
mvn spring-boot:run -pl game-engine-service
```

Expected: `Started GameEngineApplication` on port 8081. Flyway runs `V1__create_games.sql`. No errors.  
Stop with Ctrl+C.

- [ ] **Step 4: Verify session service starts**

```bash
mvn spring-boot:run -pl game-session-service
```

Expected: `Started GameSessionApplication` on port 8082. Flyway runs `V1__create_sessions_and_moves.sql`. No errors.  
Stop with Ctrl+C.

- [ ] **Step 5: Verify UI starts**

```bash
mvn spring-boot:run -pl ui-service
```

Expected: `Started UiApplication` on port 8080. No errors.  
Stop with Ctrl+C.

- [ ] **Step 6: Initial commit**

```bash
git add pom.xml .gitignore docker-compose.yml init-db.sql \
  game-engine-service/pom.xml game-engine-service/src \
  game-session-service/pom.xml game-session-service/src \
  ui-service/pom.xml ui-service/src
git commit -m "feat: initial project scaffold — 3-module Maven monorepo with Docker Compose"
```
