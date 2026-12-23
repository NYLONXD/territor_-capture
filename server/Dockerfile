# Scribblands online server.
#
# Build from the project root (the server shares the :core module with the app):
#   docker build -f server/Dockerfile -t territory-server .
#   docker run -p 8080:8080 territory-server
#
# The Android module is skipped (-PserverOnly=true), so no Android SDK is needed.

FROM eclipse-temurin:17-jdk AS build
WORKDIR /src
COPY . .
# A Windows checkout can leave CRLF line endings, which Linux can't run.
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew && ./gradlew --no-daemon -PserverOnly=true :server:installDist
# Gradle leaves the libraries readable by root only; the server runs as another user.
RUN chmod -R a+rX server/build/install/server

FROM eclipse-temurin:17-jre
RUN useradd --system --uid 10001 territory
WORKDIR /app
COPY --from=build /src/server/build/install/server /app
USER territory
ENV PORT=8080
EXPOSE 8080
CMD ["/app/bin/server"]
