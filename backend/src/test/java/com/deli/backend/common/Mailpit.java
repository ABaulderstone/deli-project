package com.deli.backend.common;

import static io.restassured.RestAssured.given;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Helpers for inspecting emails captured by the local Mailpit container.
 */
public final class Mailpit {

    private static final String BASE_URI = "http://localhost:8025";
    private static final Pattern RESET_TOKEN = Pattern.compile("token=([\\w-]+)");

    private Mailpit() {
    }

    public static void clear() {
        given().baseUri(BASE_URI).when().delete("/api/v1/messages");
    }

    public static String latestRecipient() {
        return given()
                .baseUri(BASE_URI)
                .when().get("/api/v1/messages")
                .then()
                .statusCode(200)
                .extract()
                .path("messages[0].To[0].Address");
    }

    public static String latestSubject() {
        return given()
                .baseUri(BASE_URI)
                .when().get("/api/v1/messages")
                .then()
                .statusCode(200)
                .extract()
                .path("messages[0].Subject");
    }

    /** How many emails Mailpit holds (0 after {@link #clear()}). */
    public static int count() {
        Integer total = given()
                .baseUri(BASE_URI)
                .when().get("/api/v1/messages")
                .then()
                .statusCode(200)
                .extract()
                .path("messages_count");
        return total == null ? 0 : total;
    }

    public static String latestResetToken() {
        String messageId = given()
                .baseUri(BASE_URI)
                .when().get("/api/v1/messages")
                .then()
                .extract()
                .path("messages[0].ID");

        String emailBody = given()
                .baseUri(BASE_URI)
                .when().get("/api/v1/message/" + messageId)
                .then()
                .extract()
                .path("Text");

        Matcher matcher = RESET_TOKEN.matcher(emailBody);
        if (!matcher.find()) {
            throw new IllegalStateException("No token found in email body: " + emailBody);
        }
        return matcher.group(1);
    }

    /** How many emails were sent to {@code address}. */
    public static int countTo(String address) {
        Integer total = given()
                .baseUri(BASE_URI)
                .queryParam("query", "to:\"" + address + "\"")
                .when().get("/api/v1/search")
                .then()
                .statusCode(200)
                .extract()
                .path("messages_count");
        return total == null ? 0 : total;
    }

    /** The subject of the newest email sent to {@code address}. */
    public static String latestSubjectTo(String address) {
        return given()
                .baseUri(BASE_URI)
                .queryParam("query", "to:\"" + address + "\"")
                .when().get("/api/v1/search")
                .then()
                .statusCode(200)
                .extract()
                .path("messages[0].Subject");
    }

    /** The {@code token=} value in the newest email sent to {@code address}. */
    public static String latestTokenTo(String address) {
        String messageId = given()
                .baseUri(BASE_URI)
                .queryParam("query", "to:\"" + address + "\"")
                .when().get("/api/v1/search")
                .then()
                .statusCode(200)
                .extract()
                .path("messages[0].ID");
        if (messageId == null) {
            throw new IllegalStateException("No email to " + address);
        }
        return tokenIn(messageId);
    }

    /** The newest email sent to {@code address}: sender, subject and plain-text body. */
    public record Message(String fromAddress, String fromName, String subject, String text) {
    }

    public static Message latestMessageTo(String address) {
        String messageId = given()
                .baseUri(BASE_URI)
                .queryParam("query", "to:\"" + address + "\"")
                .when().get("/api/v1/search")
                .then()
                .statusCode(200)
                .extract()
                .path("messages[0].ID");
        if (messageId == null) {
            throw new IllegalStateException("No email to " + address);
        }
        var message = given()
                .baseUri(BASE_URI)
                .when().get("/api/v1/message/" + messageId)
                .then()
                .statusCode(200)
                .extract();
        String text = message.path("Text");
        // SMTP carries CRLF line endings; compare text with \n like the rest of the code
        return new Message(message.path("From.Address"), message.path("From.Name"), message.path("Subject"),
                text == null ? null : text.replace("\r\n", "\n"));
    }

    private static String tokenIn(String messageId) {
        String emailBody = given()
                .baseUri(BASE_URI)
                .when().get("/api/v1/message/" + messageId)
                .then()
                .extract()
                .path("Text");
        Matcher matcher = RESET_TOKEN.matcher(emailBody);
        if (!matcher.find()) {
            throw new IllegalStateException("No token found in email body: " + emailBody);
        }
        return matcher.group(1);
    }
}
