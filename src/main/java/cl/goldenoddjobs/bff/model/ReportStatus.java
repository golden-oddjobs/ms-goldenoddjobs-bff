package cl.goldenoddjobs.bff.model;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ReportStatus {
    PENDING("PENDIENTE"),
    GENERATED("GENERADO"),
    ERROR("ERROR");

    private final String value;

    ReportStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    public static ReportStatus fromValue(String value) {
        for (ReportStatus status : values()) {
            if (status.value.equals(value)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown report status: " + value);
    }
}
