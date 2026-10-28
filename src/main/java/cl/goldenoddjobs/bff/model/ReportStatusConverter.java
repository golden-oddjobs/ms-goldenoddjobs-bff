package cl.goldenoddjobs.bff.model;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class ReportStatusConverter implements AttributeConverter<ReportStatus, String> {

    @Override
    public String convertToDatabaseColumn(ReportStatus status) {
        return status == null ? null : status.getValue();
    }

    @Override
    public ReportStatus convertToEntityAttribute(String value) {
        return value == null ? null : ReportStatus.fromValue(value);
    }
}
