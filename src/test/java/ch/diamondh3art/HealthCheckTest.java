package ch.diamondh3art;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;

/**
 * The health endpoints are used by the container platform (Azure Container Apps) as liveness and
 * readiness probes, so they have to be reachable without a login and report the database and the
 * search index.
 */
@QuarkusTest
class HealthCheckTest {

    @Test
    void livenessIsUp() {
        RestAssured.given()
                .when().get("/q/health/live")
                .then()
                .statusCode(200)
                .body("status", is("UP"));
    }

    @Test
    void readinessIsUpAndChecksDatabaseAndSearchIndex() {
        RestAssured.given()
                .when().get("/q/health/ready")
                .then()
                .statusCode(200)
                .body("status", is("UP"))
                .body("checks.name", hasItem("Database connections health check"))
                .body("checks.name", hasItem("Elasticsearch search index health check"));
    }
}
