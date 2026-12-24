# The test suite, with everything it needs already downloaded.
FROM node:24-slim AS allure
RUN npm install --prefix /opt/allure --no-audit --no-fund allure@3.33.0

FROM maven:3.9-eclipse-temurin-21
COPY --from=allure /usr/local/bin/node /usr/local/bin/node
COPY --from=allure /opt/allure /opt/allure
WORKDIR /tests
COPY pom.xml .
COPY src src
# Runs the one class that needs no API, so that Maven downloads all it needs while the image is built.
RUN mvn -B -q test -Dtest=ContractValidatorTest && rm -r target
COPY docker/allurerc.mjs docker/run-tests.sh ./
CMD ["bash", "run-tests.sh"]
