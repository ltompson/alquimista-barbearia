package com.barbearia.agendamentos.integracao;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "ALQUIMISTA_TEST_DB_URL", matches = "jdbc:postgresql://127\\.0\\.0\\.1:55439/alquimista_test")
class FidelidadeMigrationPostgresTest {
    @Test
    void migracaoAditivaNaoInfereComparecimentoEConservaReservas() throws Exception {
        String url = System.getenv("ALQUIMISTA_TEST_DB_URL");
        assertEquals("jdbc:postgresql://127.0.0.1:55439/alquimista_test",url);
        String schema = "fidelidade_it_" + UUID.randomUUID().toString().replace("-","");
        String sql = Files.readString(Path.of("../docs/migrations-proposta/V11__cartao_fidelidade.sql"));
        try (var conn = DriverManager.getConnection(url,"postgres",""); var st = conn.createStatement()) {
            st.execute("CREATE SCHEMA " + schema);
            try {
                st.execute("SET search_path TO " + schema);
                st.execute("CREATE TABLE clientes (id bigint PRIMARY KEY)");
                st.execute("CREATE TABLE agendamentos (id bigint PRIMARY KEY, cliente_id bigint, data_hora timestamp, status varchar(20))");
                st.execute("INSERT INTO clientes VALUES (1)");
                st.execute("INSERT INTO agendamentos VALUES (1,1,'2025-01-01 10:00','AGENDADO'),(2,1,'2025-01-02 10:00','CANCELADO')");
                for (int i=0; i<2; i++) st.execute(sql);
                try (var rs=st.executeQuery("SELECT id,status,comparecimento,resgate_fidelidade FROM agendamentos ORDER BY id")) {
                    assertTrue(rs.next()); assertEquals(1L,rs.getLong(1)); assertEquals("AGENDADO",rs.getString(2));
                    assertEquals("PENDENTE",rs.getString(3)); assertFalse(rs.getBoolean(4));
                    assertTrue(rs.next()); assertEquals(2L,rs.getLong(1)); assertEquals("CANCELADO",rs.getString(2));
                    assertEquals("PENDENTE",rs.getString(3)); assertFalse(rs.getBoolean(4)); assertFalse(rs.next());
                }
                st.execute("INSERT INTO fidelidade_correcoes (agendamento_id,decisao_anterior,resgate_anterior,registrado_em_anterior,registrado_por_anterior,decisao_nova,resgate_novo,motivo,corrigido_em,corrigido_por) VALUES (1,'REALIZADO',false,now(),'qa','NAO_REALIZADO',false,'Justificativa QA',now(),'qa-admin')");
                try (var rs=st.executeQuery("SELECT count(*) FROM fidelidade_correcoes")) {
                    assertTrue(rs.next()); assertEquals(1,rs.getInt(1));
                }
                try (var rs=st.executeQuery("SELECT fidelidade_token_hash FROM clientes WHERE id=1")) {
                    assertTrue(rs.next()); assertNull(rs.getString(1));
                }
            } finally {
                st.execute("SET search_path TO public");
                st.execute("DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }
}
