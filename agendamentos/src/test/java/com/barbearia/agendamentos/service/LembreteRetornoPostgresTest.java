package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.repository.AdminRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@EnabledIfEnvironmentVariable(named = "ALQUIMISTA_RETORNO_QA", matches = "1")
class LembreteRetornoPostgresTest {
    @Test
    void processaLembretesComBancoRealEProvedorSimulado() throws Exception {
        String url = System.getenv("ALQUIMISTA_RETORNO_QA_URL");
        String dir = System.getenv("ALQUIMISTA_RETORNO_QA_DIR");
        assertNotNull(url);
        assertTrue(url.matches("jdbc:postgresql://127\\.0\\.0\\.1:[0-9]+/alquimista_retorno_qa"));
        assertNotNull(dir);
        assertTrue(Path.of(dir).getFileName().toString().startsWith("alquimista-retorno-qa-"));
        assertTrue(Files.isRegularFile(Path.of(dir, "pgdata", "PG_VERSION")));
        var ds = new DriverManagerDataSource(url, "postgres", "");
        var jdbc = new JdbcTemplate(ds);
        assertEquals("alquimista_retorno_qa", jdbc.queryForObject("select current_database()", String.class));
        assertEquals(Path.of(dir, "pgdata").toRealPath(),
                Path.of(jdbc.queryForObject("show data_directory", String.class)).toRealPath());
        jdbc.execute("CREATE TABLE barbeiros(id bigint primary key, ativo boolean)");
        jdbc.execute("CREATE TABLE admins(id bigint primary key, usuario text, barbeiro_id bigint, ativo boolean, role text)");
        jdbc.execute("CREATE TABLE clientes(id bigint primary key, nome text)");
        jdbc.execute("CREATE TABLE agendamentos(id bigint primary key, cliente_id bigint, barbeiro_id bigint, data_hora timestamp, status text)");
        jdbc.execute("CREATE TABLE push_dispositivos(id bigint primary key, admin_id bigint, endpoint text, p256dh text, auth_secret text, exibir_cliente boolean, ultimo_status text, novos boolean, cancelamentos boolean, reagendamentos boolean)");
        jdbc.execute(Files.readString(Path.of("../docs/migrations-proposta/V10__lembretes_retorno.sql")));
        jdbc.execute("INSERT INTO barbeiros VALUES (1,true),(2,true)");
        jdbc.execute("INSERT INTO admins VALUES (1,'qa-a',1,true,'ADMIN'),(2,'qa-b',2,true,'FUNCIONARIO')");
        jdbc.execute("INSERT INTO clientes VALUES (1,'Cliente Ficticio A'),(2,'Cliente Ficticio B'),(3,'Cliente Ficticio C'),(4,'Cliente Ficticio D'),(5,'Cliente Ficticio E'),(6,'Cliente Ficticio F')");
        jdbc.execute("INSERT INTO push_dispositivos VALUES (1,1,'qa:a','key','auth',true,null,true,true,true),(2,2,'qa:b','key','auth',false,null,true,true,true)");
        var hoje = LocalDate.now(ZoneId.of("America/Fortaleza"));
        var passado = hoje.minusDays(30).atTime(9,0);
        var recente = hoje.minusDays(1).atTime(9,0);
        var futuro = hoje.plusDays(1).atTime(9,0);
        String insert = "INSERT INTO agendamentos(id,cliente_id,barbeiro_id,data_hora,status,frequencia_retorno_dias) VALUES (?,?,?,?,?,?)";
        jdbc.update(insert,1,1,1,passado,"AGENDADO",15);
        jdbc.update(insert,2,2,1,passado,"CANCELADO",15);
        jdbc.update(insert,3,3,1,recente,"AGENDADO",15);
        jdbc.update(insert,4,4,1,passado,"AGENDADO",20);
        jdbc.update(insert,5,4,1,futuro,"AGENDADO",null);
        jdbc.update(insert,6,5,2,passado,"AGENDADO",30);
        jdbc.update(insert,7,6,1,passado.minusDays(1),"AGENDADO",null);
        var sender = mock(WebPushSender.class);
        when(sender.enabled()).thenReturn(true);
        when(sender.send(anyString(),anyString(),anyString(),anyString())).thenReturn(201);
        var admins = mock(AdminRepository.class);
        var service = new WebPushService(jdbc, admins, sender);
        try {
            service.verificarRetornosDoUsuario("qa-a");
            awaitNotificado(jdbc,1);
            verify(sender, times(1)).send(eq("qa:a"),eq("key"),eq("auth"),contains("Cliente Ficticio A"));
            verify(sender, never()).send(eq("qa:b"),anyString(),anyString(),anyString());
            assertEquals(1, jdbc.queryForObject("select count(*) from agendamentos where retorno_notificado_em is not null", Integer.class));
        } finally { service.close(); }
        var novo = new WebPushService(jdbc, admins, sender);
        try {
            novo.verificarRetornosDoUsuario("qa-a");
            novo.verificarRetornosDoUsuario("qa-b");
            awaitNotificado(jdbc,6);
            verify(sender, times(1)).send(eq("qa:a"),anyString(),anyString(),anyString());
            verify(sender, times(1)).send(eq("qa:b"),anyString(),anyString(),argThat(s -> s.contains("30 dias") && !s.contains("Cliente Ficticio")));
            assertEquals(2,jdbc.queryForObject("select count(*) from agendamentos where retorno_notificado_em is not null",Integer.class));
            assertEquals(7,jdbc.queryForObject("select count(*) from agendamentos",Integer.class));
            assertEquals("CANCELADO",jdbc.queryForObject("select status from agendamentos where id=2",String.class));
        } finally { novo.close(); }

        // Simular a passagem de dias somente nas marcas de controle do banco descartável.
        jdbc.update(insert,8,6,1,passado.plusDays(1),"AGENDADO",20);
        clearInvocations(sender);
        processar(jdbc,admins,sender);
        verify(sender,times(1)).send(eq("qa:a"),anyString(),anyString(),contains("20 dias"));
        verify(sender,never()).send(eq("qa:b"),anyString(),anyString(),anyString());
        jdbc.update("UPDATE agendamentos SET retorno_notificado_em=CAST(? AS date), retorno_tentativa_em=NULL WHERE id=1",hoje.minusDays(14));
        jdbc.update("UPDATE agendamentos SET retorno_notificado_em=CAST(? AS date), retorno_tentativa_em=NULL WHERE id=8",hoje.minusDays(19));
        jdbc.update("UPDATE agendamentos SET retorno_notificado_em=CAST(? AS date), retorno_tentativa_em=NULL WHERE id=6",hoje.minusDays(29));
        clearInvocations(sender);
        processar(jdbc,admins,sender);
        verify(sender,never()).send(anyString(),anyString(),anyString(),anyString());

        // Segundo ciclo exatamente no vencimento dos três intervalos.
        jdbc.update("UPDATE agendamentos SET retorno_notificado_em=CAST(? AS date) WHERE id=1",hoje.minusDays(15));
        jdbc.update("UPDATE agendamentos SET retorno_notificado_em=CAST(? AS date) WHERE id=8",hoje.minusDays(20));
        jdbc.update("UPDATE agendamentos SET retorno_notificado_em=CAST(? AS date) WHERE id=6",hoje.minusDays(30));
        processar(jdbc,admins,sender);
        verify(sender,times(1)).send(eq("qa:a"),anyString(),anyString(),contains("15 dias"));
        verify(sender,times(1)).send(eq("qa:a"),anyString(),anyString(),contains("20 dias"));
        verify(sender,times(1)).send(eq("qa:b"),anyString(),anyString(),contains("30 dias"));
        clearInvocations(sender);
        processar(jdbc,admins,sender);
        verify(sender,never()).send(anyString(),anyString(),anyString(),anyString());

        // Atraso de vários ciclos: apenas um aviso, sem rajada ou envio no dia seguinte.
        jdbc.update("UPDATE agendamentos SET retorno_notificado_em=CAST(? AS date), retorno_tentativa_em=NULL WHERE id=1",hoje.minusDays(75));
        processar(jdbc,admins,sender);
        verify(sender,times(1)).send(eq("qa:a"),anyString(),anyString(),contains("15 dias"));
        clearInvocations(sender);
        processar(jdbc,admins,sender);
        verify(sender,never()).send(anyString(),anyString(),anyString(),anyString());

        // Novo agendamento, cancelamento e falha de entrega em um ciclo posterior.
        jdbc.update(insert,9,1,1,futuro,"AGENDADO",null);
        jdbc.update("UPDATE agendamentos SET status='CANCELADO' WHERE id=8");
        jdbc.update("UPDATE agendamentos SET retorno_notificado_em=CAST(? AS date), retorno_tentativa_em=NULL WHERE id IN (1,6,8)",hoje.minusDays(60));
        when(sender.send(anyString(),anyString(),anyString(),anyString())).thenReturn(400);
        processar(jdbc,admins,sender);
        verify(sender,never()).send(eq("qa:a"),anyString(),anyString(),anyString());
        verify(sender,times(1)).send(eq("qa:b"),anyString(),anyString(),contains("30 dias"));
        assertEquals(hoje.minusDays(60),jdbc.queryForObject("select retorno_notificado_em::date from agendamentos where id=6",java.sql.Date.class).toLocalDate());
        clearInvocations(sender);
        processar(jdbc,admins,sender);
        verify(sender,never()).send(anyString(),anyString(),anyString(),anyString());
        jdbc.update("UPDATE agendamentos SET retorno_tentativa_em=(now() AT TIME ZONE 'America/Fortaleza') - interval '7 hours' WHERE id=6");
        when(sender.send(anyString(),anyString(),anyString(),anyString())).thenReturn(201);
        processar(jdbc,admins,sender);
        verify(sender,times(1)).send(eq("qa:b"),anyString(),anyString(),contains("30 dias"));
        assertEquals(hoje,jdbc.queryForObject("select retorno_notificado_em::date from agendamentos where id=6",java.sql.Date.class).toLocalDate());
        assertEquals(9,jdbc.queryForObject("select count(*) from agendamentos",Integer.class));

        // A reserva posterior inicia seu próprio ciclo com a nova frequência.
        jdbc.update("UPDATE agendamentos SET data_hora=?, frequencia_retorno_dias=20 WHERE id=9",hoje.minusDays(19).atTime(9,0));
        clearInvocations(sender);
        processar(jdbc,admins,sender);
        verify(sender,never()).send(anyString(),anyString(),anyString(),anyString());
        jdbc.update("UPDATE agendamentos SET data_hora=? WHERE id=9",hoje.minusDays(20).atTime(9,0));
        processar(jdbc,admins,sender);
        verify(sender,times(1)).send(eq("qa:a"),anyString(),anyString(),contains("20 dias"));
        verify(sender,never()).send(eq("qa:a"),anyString(),anyString(),contains("15 dias"));
        assertEquals(hoje,jdbc.queryForObject("select retorno_notificado_em::date from agendamentos where id=9",java.sql.Date.class).toLocalDate());
        assertEquals(hoje.minusDays(60),jdbc.queryForObject("select retorno_notificado_em::date from agendamentos where id=1",java.sql.Date.class).toLocalDate());
        clearInvocations(sender);
        processar(jdbc,admins,sender);
        verify(sender,never()).send(anyString(),anyString(),anyString(),anyString());
        // O cron não depende de login; busca somente ciclos elegíveis e dispositivos vinculados.
        jdbc.update("UPDATE agendamentos SET retorno_notificado_em=CAST(? AS date), retorno_tentativa_em=NULL WHERE id IN (6,9)",hoje.minusDays(60));
        var agendado = new WebPushService(jdbc,admins,sender);
        try {
            assertTrue(agendado.processarRetornosAgendados());
            verify(sender,times(1)).send(eq("qa:a"),anyString(),anyString(),contains("20 dias"));
            verify(sender,times(1)).send(eq("qa:b"),anyString(),anyString(),argThat(s -> s.contains("30 dias") && !s.contains("Cliente Ficticio")));
            clearInvocations(sender);
            assertTrue(agendado.processarRetornosAgendados());
            verify(sender,never()).send(anyString(),anyString(),anyString(),anyString());
        } finally { agendado.close(); }

        // Marcos exatos sem frequência: banco real, sem dependência de login.
        jdbc.execute("INSERT INTO clientes VALUES (10,'Marco 15'),(11,'Marco 20'),(12,'Marco 25'),(13,'Marco 30'),(14,'Marco perdido'),(15,'Marco substituido'),(16,'Marco cancelado'),(17,'Marco encerrado'),(18,'Marco repetido'),(19,'Marco com falha')");
        int[] dias = {15,20,25,30,16,20,25,31,15,20};
        for (int i=0; i<dias.length; i++) {
            int id = 10+i;
            jdbc.update(insert,id,id,id==12?2:1,hoje.minusDays(dias[i]).atTime(10,0),id==16?"CANCELADO":"AGENDADO",null);
        }
        jdbc.update(insert,20,15,1,futuro,"AGENDADO",null);
        // Mesmo horário, ID posterior válido deve invalidar o anterior.
        jdbc.update(insert,21,18,1,hoje.minusDays(15).atTime(10,0),"AGENDADO",null);
        jdbc.update("UPDATE agendamentos SET retorno_notificado_em=CAST(? AS date) WHERE id=21",hoje);
        jdbc.update("UPDATE agendamentos SET retorno_tentativa_em=(now() AT TIME ZONE 'America/Fortaleza') WHERE id=19");
        clearInvocations(sender);
        var marcos = new WebPushService(jdbc,admins,sender);
        try {
            assertTrue(marcos.processarRetornosAgendados());
            verify(sender,times(1)).send(eq("qa:a"),anyString(),anyString(),contains("Marco 15 · Completou 15 dias"));
            verify(sender,times(1)).send(eq("qa:a"),anyString(),anyString(),contains("Marco 20 · Completou 20 dias"));
            verify(sender,times(1)).send(eq("qa:a"),anyString(),anyString(),contains("Marco 30 · Completou 30 dias"));
            verify(sender,times(1)).send(eq("qa:b"),anyString(),anyString(),argThat(s -> s.contains("Completou 25 dias") && !s.contains("Marco 25")));
            verify(sender,times(4)).send(anyString(),anyString(),anyString(),anyString());
        } finally { marcos.close(); }
        assertEquals(4,jdbc.queryForObject("select count(*) from agendamentos where id between 10 and 19 and retorno_notificado_em::date=?",Integer.class,hoje));
        clearInvocations(sender);
        processar(jdbc,admins,sender);
        verify(sender,never()).send(anyString(),anyString(),anyString(),anyString());

        // Simulação de novo marco cinco dias depois: não repetir o marco anterior.
        jdbc.update("UPDATE agendamentos SET data_hora=data_hora-interval '5 days', retorno_notificado_em=CAST(? AS date), retorno_tentativa_em=NULL WHERE id=10",hoje.minusDays(5));
        clearInvocations(sender);
        processar(jdbc,admins,sender);
        verify(sender,times(1)).send(eq("qa:a"),anyString(),anyString(),contains("Marco 15 · Completou 20 dias"));
        clearInvocations(sender);
        processar(jdbc,admins,sender);
        verify(sender,never()).send(anyString(),anyString(),anyString(),anyString());
        // Falha liberada para nova tentativa no mesmo dia, sem acumular avisos anteriores.
        jdbc.update("UPDATE agendamentos SET retorno_tentativa_em=(now() AT TIME ZONE 'America/Fortaleza') - interval '7 hours' WHERE id=19");
        when(sender.send(anyString(),anyString(),anyString(),anyString())).thenReturn(400);
        processar(jdbc,admins,sender);
        verify(sender,times(1)).send(eq("qa:a"),anyString(),anyString(),contains("Marco com falha · Completou 20 dias"));
        assertNull(jdbc.queryForObject("select retorno_notificado_em from agendamentos where id=19",java.sql.Timestamp.class));
        clearInvocations(sender);
        processar(jdbc,admins,sender);
        verify(sender,never()).send(anyString(),anyString(),anyString(),anyString());
        jdbc.update("UPDATE agendamentos SET retorno_tentativa_em=(now() AT TIME ZONE 'America/Fortaleza') - interval '7 hours' WHERE id=19");
        when(sender.send(anyString(),anyString(),anyString(),anyString())).thenReturn(201);
        processar(jdbc,admins,sender);
        verify(sender,times(1)).send(eq("qa:a"),anyString(),anyString(),contains("Marco com falha · Completou 20 dias"));
        assertEquals(hoje,jdbc.queryForObject("select retorno_notificado_em::date from agendamentos where id=19",java.sql.Date.class).toLocalDate());
        assertEquals(12,jdbc.queryForObject("select count(*) from agendamentos where id>=10",Integer.class));
    }
    private static void processar(JdbcTemplate jdbc, AdminRepository admins, WebPushSender sender) {
        var service = new WebPushService(jdbc,admins,sender);
        try {
            service.processarRetornos(1);
            service.processarRetornos(2);
        } finally { service.close(); }
    }
    private static void awaitNotificado(JdbcTemplate jdbc,long id) throws InterruptedException {
        long fim = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        do {
            if (Boolean.TRUE.equals(jdbc.queryForObject("select retorno_notificado_em is not null from agendamentos where id=?",Boolean.class,id))) return;
            Thread.sleep(50);
        } while (System.nanoTime() < fim);
        fail("Lembrete nao confirmado pelo provedor simulado: " + id);
    }
}
