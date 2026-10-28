package cl.goldenoddjobs.bff.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReportStatusTest {

    @Test
    void keepsTheStoredAndJsonValuesOfTheExistingContract() {
        assertEquals("PENDIENTE", ReportStatus.PENDING.getValue());
        assertEquals("GENERADO", ReportStatus.GENERATED.getValue());
        assertEquals("ERROR", ReportStatus.ERROR.getValue());
    }

    @Test
    void converterMapsBetweenEnumAndColumnValue() {
        ReportStatusConverter converter = new ReportStatusConverter();
        assertEquals("GENERADO", converter.convertToDatabaseColumn(ReportStatus.GENERATED));
        assertEquals(ReportStatus.PENDING, converter.convertToEntityAttribute("PENDIENTE"));
        assertNull(converter.convertToDatabaseColumn(null));
        assertNull(converter.convertToEntityAttribute(null));
    }

    @Test
    void rejectsUnknownValues() {
        assertThrows(IllegalArgumentException.class, () -> ReportStatus.fromValue("NOPE"));
    }
}
