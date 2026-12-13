FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY discovery-server/pom.xml discovery-server/pom.xml
COPY discovery-server/src discovery-server/src
RUN mvn -B -q -f discovery-server/pom.xml package -DskipTests && mkdir -p /jars && cp discovery-server/target/app.jar /jars/discovery-server.jar
COPY api-gateway/pom.xml api-gateway/pom.xml
COPY api-gateway/src api-gateway/src
RUN mvn -B -q -f api-gateway/pom.xml package -DskipTests && mkdir -p /jars && cp api-gateway/target/app.jar /jars/api-gateway.jar
COPY product-service/pom.xml product-service/pom.xml
COPY product-service/src product-service/src
RUN mvn -B -q -f product-service/pom.xml package -DskipTests && mkdir -p /jars && cp product-service/target/app.jar /jars/product-service.jar
COPY customer-service/pom.xml customer-service/pom.xml
COPY customer-service/src customer-service/src
RUN mvn -B -q -f customer-service/pom.xml package -DskipTests && mkdir -p /jars && cp customer-service/target/app.jar /jars/customer-service.jar
COPY order-service/pom.xml order-service/pom.xml
COPY order-service/src order-service/src
RUN mvn -B -q -f order-service/pom.xml package -DskipTests && mkdir -p /jars && cp order-service/target/app.jar /jars/order-service.jar
COPY payment-service/pom.xml payment-service/pom.xml
COPY payment-service/src payment-service/src
RUN mvn -B -q -f payment-service/pom.xml package -DskipTests && mkdir -p /jars && cp payment-service/target/app.jar /jars/payment-service.jar
COPY inventory-service/pom.xml inventory-service/pom.xml
COPY inventory-service/src inventory-service/src
RUN mvn -B -q -f inventory-service/pom.xml package -DskipTests && mkdir -p /jars && cp inventory-service/target/app.jar /jars/inventory-service.jar

FROM eclipse-temurin:17-jre-alpine
RUN apk add --no-cache bash tini && addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /jars/ ./
COPY docker/start-services.sh ./
RUN sed -i 's/\r$//' start-services.sh
USER app
EXPOSE 8080 8761
ENTRYPOINT ["/sbin/tini","--","/bin/bash","/app/start-services.sh"]
