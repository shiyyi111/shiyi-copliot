# 运行镜像：JRE 17（alpine 版，镜像约 180MB，2G 小机器别用 jdk-slim）
FROM eclipse-temurin:17-jre-alpine

ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms192m -Xmx384m"

RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone \
    && addgroup -S shyissh && adduser -S -G shyissh shyissh \
    && mkdir -p /app/data/log /data/log && chown -R shyissh:shyissh /app /data

# 先把 jar 构建好再拷进来（服务器上不装 Maven）：
#   本地：mvn -o -B -pl shyissh-server-app -am package -DskipTests
#   然后：scp shyissh-server-app/target/shyissh-server-app.jar docs/dev-ops/deploy-server/app/
COPY shyissh-server-app.jar /app/shyissh-server-app.jar

USER shyissh
WORKDIR /app
EXPOSE 8091

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/shyissh-server-app.jar"]