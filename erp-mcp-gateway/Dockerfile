# ---------- 运行阶段 ----------
# 构建上下文为仓库根目录：docker build -f erp-mcp-gateway/Dockerfile --build-arg JAR_FILE=<jar> .
FROM eclipse-temurin:25-jre
WORKDIR /app

ARG JAR_FILE
COPY ${JAR_FILE} app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
