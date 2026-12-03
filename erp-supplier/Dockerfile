# ---------- 构建阶段 ----------
# 构建上下文为仓库根目录：docker build -f erp-supplier/Dockerfile .
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app

# 官方 maven 镜像暂无 JDK 25 tag，使用 JDK 25 基础镜像 + 发行版 Maven
RUN apt-get update \
    && apt-get install -y --no-install-recommends maven \
    && rm -rf /var/lib/apt/lists/*

COPY pom.xml .
COPY erp-supplier ./erp-supplier
RUN mvn -B -Pfast -f erp-supplier/pom.xml package

# ---------- 运行阶段 ----------
FROM eclipse-temurin:25-jre
WORKDIR /app

COPY --from=build /app/erp-supplier/erp-supplier-starter/target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
