package cl.goldenoddjobs.bff.events;

import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Event published to Kafka. Same contract for every Golden-Oddjobs producer:
 * eventId, type, occurredAt, actor, entity and data. The log consumer stores it in DynamoDB.
 */
public record OperationEvent(String eventId,
                             String type,
                             Instant occurredAt,
                             Actor actor,
                             Entity entity,
                             Map<String, Object> data) {

    public record Actor(String sub, String email, String role) {

        /** The access token has no email claim; Cognito's username is used when email is absent. */
        public static Actor from(Jwt jwt) {
            List<String> groups = jwt.getClaimAsStringList("cognito:groups");
            String role = groups == null || groups.isEmpty() ? null : groups.get(0);
            String email = jwt.getClaimAsString("email");
            if (email == null) {
                email = jwt.getClaimAsString("username");
            }
            return new Actor(jwt.getSubject(), email, role);
        }
    }

    public record Entity(String type, String id) {
    }

    public static OperationEvent of(String type, Jwt jwt, String entityType, Object entityId, Map<String, Object> data) {
        return new OperationEvent(UUID.randomUUID().toString(), type, Instant.now(), Actor.from(jwt),
                new Entity(entityType, String.valueOf(entityId)), data);
    }

    /** For callers without a JWT (e.g. self-registration) or that already know the actor. */
    public static OperationEvent of(String type, Actor actor, String entityType, Object entityId, Map<String, Object> data) {
        return new OperationEvent(UUID.randomUUID().toString(), type, Instant.now(), actor,
                new Entity(entityType, String.valueOf(entityId)), data);
    }

    /** Builds the data map from key/value pairs, skipping null values. */
    public static Map<String, Object> data(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            if (keyValues[i + 1] != null) {
                map.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
            }
        }
        return map;
    }
}
