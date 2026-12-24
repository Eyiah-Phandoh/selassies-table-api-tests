package api.specs;

import api.utils.ConfigReader;
import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.config.HttpClientConfig;
import io.restassured.config.LogConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

public final class RequestSpecs {

    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";

    private RequestSpecs() {
    }

    /**
     * A JSON request to the API under test. A failed check prints the request and the response, and both are
     * attached to the Allure report.
     */
    public static RequestSpecification api() {
        return new RequestSpecBuilder()
                .setBaseUri(ConfigReader.baseUrl())
                .setContentType(ContentType.JSON)
                .setConfig(RestAssuredConfig.config()
                        .logConfig(LogConfig.logConfig().enableLoggingOfRequestAndResponseIfValidationFails())
                        .httpClient(HttpClientConfig.httpClientConfig()
                                .setParam("http.connection.timeout", ConfigReader.timeoutMillis())
                                .setParam("http.socket.timeout", ConfigReader.timeoutMillis())))
                .addFilter(new AllureRestAssured())
                .build();
    }

    public static RequestSpecification apiWithKey(String idempotencyKey) {
        return api().header(IDEMPOTENCY_KEY, idempotencyKey);
    }
}
