package cl.goldenoddjobs.bff.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;


@Component
public class ReportGenerator {

    private final JdbcTemplate jdbc;

    public ReportGenerator(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public String generalSummary() {
        long requests = count("solicitud");
        long proposals = count("postulacion");
        return "Solicitudes en la plataforma: " + requests + ". Postulaciones recibidas: " + proposals + ".";
    }

    private long count(String table) {
        try {
            Long total = jdbc.queryForObject("select count(*) from " + table, Long.class);
            return total == null ? 0 : total;
        } catch (RuntimeException e) {
            return 0;
        }
    }
}
