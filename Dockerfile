# Imagem da aplicação (RNF02), em três estágios: só o último vai para a imagem final.
# Uso: docker compose -f compose.yaml -f compose.prod.yaml up -d --build (ver IMPLANTACAO.md)

# 1) Build do front-end (React + Vite) -> /front/dist
FROM node:24 AS front
WORKDIR /front
# Primeiro só os arquivos de dependências: se eles não mudarem, o Docker reaproveita esta camada
COPY frontend/package.json frontend/package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY frontend/ ./
RUN npm run build

# 2) Build do back-end (Maven), com o front dentro de static/ para o Spring servir
FROM eclipse-temurin:25-jdk AS back
WORKDIR /back
COPY backend/ ./
COPY --from=front /front/dist/ src/main/resources/static/
# Os testes ficam fora do build da imagem: precisam de Docker (Testcontainers). Rode "mvnw test" antes.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -q package -DskipTests \
    && cp target/*.jar app.jar

# 3) Imagem final: só o Java (JRE) e o jar
FROM eclipse-temurin:25-jre
# Fontes para o Java2D desenhar texto nas imagens (etiqueta de promoção)
RUN apt-get update \
    && apt-get install -y --no-install-recommends fonts-dejavu-core \
    && rm -rf /var/lib/apt/lists/*
ENV TZ=America/Sao_Paulo
# A aplicação não roda como root
RUN useradd --system --create-home erp
USER erp
WORKDIR /app
COPY --from=back /back/app.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
