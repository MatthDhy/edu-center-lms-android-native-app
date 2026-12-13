FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests -B

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends \
    texlive-latex-base \
    texlive-pictures \
    texlive-latex-extra \
    texlive-lang-other \
    poppler-utils \
    && rm -rf /var/lib/apt/lists/*
RUN groupadd -r celehub && useradd -r -g celehub celehub && mkdir -p /app/uploads && chown -R celehub:celehub /app
USER celehub
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]
