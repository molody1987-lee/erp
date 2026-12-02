# ---------- 构建阶段 ----------
# 构建上下文为仓库根目录：docker build -f erp-mcp-gateway/Dockerfile .
FROM maven:3.9-eclipse-temurin-27 AS build
WORKDIR /app

COPY pom.xml .
COPY erp-mcp-gateway ./erp-mcp-gateway
RUN mvn -B -f erp-mcp-gateway/pom.xml package

# ---------- 运行阶段 ----------
FROM eclipse-temurin:27-jre
WORKDIR /app

COPY --from=build /app/erp-mcp-gateway/erp-mcp-gateway-starter/target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
