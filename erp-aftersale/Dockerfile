# ---------- 构建阶段 ----------
# 构建上下文为仓库根目录：docker build -f erp-aftersale/Dockerfile .
FROM eclipse-temurin:27-jdk AS build
WORKDIR /app

# 官方 maven 镜像暂无 JDK 27 tag，使用 JDK 27 基础镜像 + 发行版 Maven
RUN apt-get update \
    && apt-get install -y --no-install-recommends maven \
    && rm -rf /var/lib/apt/lists/*

COPY pom.xml .
COPY erp-aftersale ./erp-aftersale
RUN mvn -B -Pfast -f erp-aftersale/pom.xml package

# ---------- 运行阶段 ----------
FROM eclipse-temurin:27-jre
WORKDIR /app

COPY --from=build /app/erp-aftersale/erp-aftersale-starter/target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
