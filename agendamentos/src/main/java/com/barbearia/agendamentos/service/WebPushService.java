package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.repository.AdminRepository;
import com.barbearia.agendamentos.entity.Admin;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.LoggerFactory;
import jakarta.annotation.PreDestroy;
import java.util.List;
import java.util.concurrent.*;

@Service
public class WebPushService {
    private final JdbcTemplate jdbc;
    private final AdminRepository admins;
    private final WebPushSender sender;
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(32), r -> { Thread t = new Thread(r, "web-push"); t.setDaemon(true); return t; });
    public record AgendaAlterada(long barbeiroId, long barbeiroAnteriorId, String tipo, String cliente, String servico, String profissional, java.time.LocalDateTime dataHora, int duracao) {}
    public record Dispositivo(long id, String nome, boolean novos, boolean cancelamentos, boolean reagendamentos, String ultimoStatus, boolean detalhesDisponiveis, boolean exibirCliente) {}
    public record Config(boolean habilitado, String chavePublica) {}
    private record Destino(long id, String endpoint, String p256dh, String auth, boolean exibirCliente) {}
    private final org.slf4j.Logger log = LoggerFactory.getLogger(WebPushService.class);
    // Limite por barbeiro; processamento adicional pode ser acionado por job autenticado.
    private final ConcurrentMap<Long, Long> ultimaVerificacaoRetorno = new ConcurrentHashMap<>();
    private final java.util.concurrent.atomic.AtomicBoolean jobRetornoEmExecucao = new java.util.concurrent.atomic.AtomicBoolean();
    private record Retorno(long id, String cliente, int dias, boolean marco) {}
    private static final String HOJE_LOCAL = "(now() AT TIME ZONE 'America/Fortaleza')::date";
    private static final String RETORNO_VENCIDO = """
            a.status = 'AGENDADO'
            AND (
                (a.frequencia_retorno_dias IS NOT NULL
                 AND COALESCE(a.retorno_notificado_em::date, a.data_hora::date) + a.frequencia_retorno_dias <= %s)
                OR (a.frequencia_retorno_dias IS NULL
                    AND (%s - a.data_hora::date) IN (15,20,25,30)
                    AND (a.retorno_notificado_em IS NULL OR a.retorno_notificado_em::date < %s))
            )
            AND NOT EXISTS (SELECT 1 FROM agendamentos posterior
                WHERE posterior.cliente_id = a.cliente_id
                  AND posterior.barbeiro_id = a.barbeiro_id
                  AND (posterior.data_hora,posterior.id) > (a.data_hora,a.id)
                  AND posterior.status <> 'CANCELADO')
            """.formatted(HOJE_LOCAL, HOJE_LOCAL, HOJE_LOCAL);
    private static final String RETORNO_ELEGIVEL = RETORNO_VENCIDO + """
            AND (a.retorno_tentativa_em IS NULL OR a.retorno_tentativa_em <= (now() AT TIME ZONE 'America/Fortaleza') - interval '6 hours')
            """;
    // Marcos têm janela de um dia: priorizar antes da recorrência que aceita atraso.
    private static final String ORDEM_RETORNO = "CASE WHEN a.frequencia_retorno_dias IS NULL THEN 0 ELSE 1 END";
    private static final String DATA_RETORNO = "COALESCE(COALESCE(a.retorno_notificado_em::date,a.data_hora::date) + a.frequencia_retorno_dias, " + HOJE_LOCAL + ")";

    public WebPushService(JdbcTemplate jdbc, AdminRepository admins, WebPushSender sender) {
        this.jdbc = jdbc; this.admins = admins; this.sender = sender;
        executor.allowCoreThreadTimeOut(true);
    }

    public Config config() { return new Config(sender.enabled(), sender.enabled() ? sender.publicKey() : ""); }
    private void requireEnabled() {
        if (!sender.enabled()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Notificações ainda não configuradas.");
    }
    private Admin owner(String usuario) {
        return admins.findByUsuario(usuario).filter(a -> Boolean.TRUE.equals(a.getAtivo()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }
    public List<Dispositivo> listar(String usuario) {
        requireEnabled();
        return jdbc.query("SELECT id,nome,novos,cancelamentos,reagendamentos,ultimo_status,p256dh IS NOT NULL AND auth_secret IS NOT NULL,exibir_cliente FROM push_dispositivos WHERE admin_id=? ORDER BY id",
                (rs,n) -> new Dispositivo(rs.getLong(1),rs.getString(2),rs.getBoolean(3),rs.getBoolean(4),rs.getBoolean(5),rs.getString(6),rs.getBoolean(7),rs.getBoolean(8)),owner(usuario).getId());
    }
    @org.springframework.transaction.annotation.Transactional
    public void cadastrar(String usuario, String endpoint, String nome, boolean novos, boolean cancelamentos, boolean reagendamentos, String p256dh, String auth, boolean exibirCliente) {
        requireEnabled();
        WebPushSender.validatedEndpoint(endpoint);
        if (p256dh != null || auth != null) WebPushEncryption.validate(p256dh, auth);
        if (p256dh == null) exibirCliente = false;
        if (nome == null || nome.isBlank() || nome.length() > 80) throw new IllegalArgumentException("Nome do dispositivo inválido.");
        long id = owner(usuario).getId();
        jdbc.queryForObject("SELECT id FROM admins WHERE id=? FOR UPDATE", Long.class, id);
        Integer count = jdbc.queryForObject("SELECT count(*) FROM push_dispositivos WHERE admin_id=? AND endpoint<>?", Integer.class,id,endpoint);
        if (count != null && count >= 3) throw new IllegalArgumentException("Limite de 3 dispositivos por conta.");
        int updated = jdbc.update("INSERT INTO push_dispositivos(admin_id,endpoint,nome,novos,cancelamentos,reagendamentos,p256dh,auth_secret,exibir_cliente) VALUES (?,?,?,?,?,?,?,?,?) "
                + "ON CONFLICT(endpoint) DO UPDATE SET nome=EXCLUDED.nome,novos=EXCLUDED.novos,cancelamentos=EXCLUDED.cancelamentos,reagendamentos=EXCLUDED.reagendamentos,p256dh=COALESCE(EXCLUDED.p256dh,push_dispositivos.p256dh),auth_secret=COALESCE(EXCLUDED.auth_secret,push_dispositivos.auth_secret),exibir_cliente=EXCLUDED.exibir_cliente "
                + "WHERE push_dispositivos.admin_id=EXCLUDED.admin_id", id,endpoint,nome.trim(),novos,cancelamentos,reagendamentos,p256dh,auth,exibirCliente);
        if (updated == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "Dispositivo vinculado a outra conta.");
    }
    public void remover(String usuario, long id) {
        requireEnabled();
        jdbc.update("DELETE FROM push_dispositivos WHERE id=? AND admin_id=?",id,owner(usuario).getId());
    }
    public void removerAtual(String usuario, String endpoint) {
        requireEnabled();
        jdbc.update("DELETE FROM push_dispositivos WHERE endpoint=? AND admin_id=?",endpoint,owner(usuario).getId());
    }
    public void testar(String usuario, long id) {
        requireEnabled();
        long adminId = owner(usuario).getId();
        int updated = jdbc.update("UPDATE push_dispositivos SET ultimo_teste=now(),ultimo_status='PENDENTE' WHERE id=? AND admin_id=? AND (ultimo_teste IS NULL OR ultimo_teste<now()-interval '30 seconds')",id,adminId);
        if (updated == 0) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Dispositivo indisponível ou teste recente.");
        if (!enfileirar(() -> {
            var destinos = jdbc.query("SELECT id,endpoint,p256dh,auth_secret,exibir_cliente FROM push_dispositivos WHERE id=? AND admin_id=?", (rs,n)->new Destino(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getBoolean(5)),id,adminId);
            destinos.forEach(d -> enviar(d,"Notificação de teste\nExemplo: Corte social · 04/12 às 10:00–10:45 (45 min)"));
        })) {
            jdbc.update("UPDATE push_dispositivos SET ultimo_status='FALHA' WHERE id=? AND admin_id=?",id,adminId);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        }
    }
    @EventListener
    public void agendaAlterada(AgendaAlterada e) {
        if (!sender.enabled()) return;
        String campo = switch(e.tipo()) {
            case "NOVO" -> "novos";
            case "CANCELADO" -> "cancelamentos";
            case "REAGENDADO" -> "reagendamentos";
            default -> null;
        };
        if (campo == null) return;
        enfileirar(() -> {
            // ADMIN mantém acesso gerencial, mas não recebe push de outros profissionais.
            var destinos = jdbc.query("SELECT p.id,p.endpoint,p.p256dh,p.auth_secret,p.exibir_cliente FROM push_dispositivos p JOIN admins a ON a.id=p.admin_id "
                    + "JOIN barbeiros b ON b.id=a.barbeiro_id "
                    + "WHERE a.ativo=true AND b.ativo=true AND a.role IN ('ADMIN','FUNCIONARIO') AND a.barbeiro_id=? AND p."+campo+"=true",
                    (rs,n)->new Destino(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getBoolean(5)),e.barbeiroId());
            destinos.forEach(d -> enviar(d, mensagem(e,d.exibirCliente())));
            processarRetornos(e.barbeiroId());
        });
    }
    public void verificarRetornosDoUsuario(String usuario) {
        if (!sender.enabled()) return;
        enfileirar(() -> {
            // Não processa agenda de terceiros, mesmo quando ADMIN pode visualizá-la.
            var ids = jdbc.query("SELECT a.barbeiro_id FROM admins a JOIN barbeiros b ON b.id=a.barbeiro_id "
                    + "WHERE a.usuario=? AND a.ativo=true AND b.ativo=true AND a.role IN ('ADMIN','FUNCIONARIO')",
                    (rs,n) -> rs.getLong(1), usuario);
            ids.forEach(this::processarRetornos);
        });
    }

    /** Somente o job autenticado chama este método; não retorna dados de clientes. */
    public boolean processarRetornosAgendados() {
        if (!sender.enabled() || !jobRetornoEmExecucao.compareAndSet(false, true)) return false;
        try {
            var ids = jdbc.query("SELECT a.barbeiro_id FROM agendamentos a JOIN barbeiros b ON b.id=a.barbeiro_id "
                    + "WHERE b.ativo=true AND " + RETORNO_ELEGIVEL
                    + " AND EXISTS (SELECT 1 FROM admins ad JOIN push_dispositivos p ON p.admin_id=ad.id "
                    + "WHERE ad.ativo=true AND ad.role IN ('ADMIN','FUNCIONARIO') AND ad.barbeiro_id=a.barbeiro_id) "
                    + "GROUP BY a.barbeiro_id ORDER BY min(" + ORDEM_RETORNO + "),min(" + DATA_RETORNO + "),a.barbeiro_id LIMIT 10",
                    (rs,n) -> rs.getLong(1));
            ids.forEach(this::processarRetornos);
            return true;
        } finally { jobRetornoEmExecucao.set(false); }
    }

    void processarRetornos(long barbeiroId) {
        long agora = System.currentTimeMillis();
        var adquiriu = new java.util.concurrent.atomic.AtomicBoolean();
        ultimaVerificacaoRetorno.compute(barbeiroId, (id, anterior) -> {
            if (anterior != null && agora - anterior < TimeUnit.MINUTES.toMillis(15)) return anterior;
            adquiriu.set(true);
            return agora;
        });
        if (!adquiriu.get()) return;
        var destinos = jdbc.query("SELECT p.id,p.endpoint,p.p256dh,p.auth_secret,p.exibir_cliente FROM push_dispositivos p "
                + "JOIN admins a ON a.id=p.admin_id JOIN barbeiros b ON b.id=a.barbeiro_id "
                + "WHERE a.barbeiro_id=? AND a.ativo=true AND b.ativo=true AND a.role IN ('ADMIN','FUNCIONARIO')",
                (rs,n)->new Destino(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getBoolean(5)),barbeiroId);
        if (destinos.isEmpty()) return;
        var retornos = jdbc.query("SELECT a.id,c.nome,COALESCE(a.frequencia_retorno_dias," + HOJE_LOCAL
                + " - a.data_hora::date),a.frequencia_retorno_dias IS NULL FROM agendamentos a "
                + "JOIN clientes c ON c.id=a.cliente_id WHERE a.barbeiro_id=? AND "
                + RETORNO_ELEGIVEL + " ORDER BY " + ORDEM_RETORNO + "," + DATA_RETORNO + ",a.id LIMIT 20",
                (rs,n)->new Retorno(rs.getLong(1),rs.getString(2),rs.getInt(3),rs.getBoolean(4)),barbeiroId);
        for (Retorno retorno : retornos) {
            // Claim persistente evita envio concorrente e limita nova tentativa em caso de falha.
            int claimed = jdbc.update("UPDATE agendamentos a SET retorno_tentativa_em=(now() AT TIME ZONE 'America/Fortaleza') "
                    + "WHERE a.id=? AND a.barbeiro_id=? AND " + RETORNO_ELEGIVEL,
                    retorno.id(),barbeiroId);
            if (claimed != 1) continue;
            boolean aceito = false;
            for (Destino destino : destinos) {
                // Reavaliar imediatamente antes de cada envio: reserva posterior pode ter sido criada após o claim.
                if (!Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM agendamentos a WHERE a.id=? AND a.barbeiro_id=? AND "
                        + RETORNO_VENCIDO + ")", Boolean.class, retorno.id(), barbeiroId))) break;
                String mensagem = retorno.marco()
                        ? mensagemMarco(retorno.cliente(), retorno.dias(), destino.exibirCliente())
                        : mensagemRetorno(retorno.cliente(), retorno.dias(), destino.exibirCliente());
                aceito |= enviar(destino, mensagem);
            }
            if (aceito) jdbc.update("UPDATE agendamentos SET retorno_notificado_em=(now() AT TIME ZONE 'America/Fortaleza') WHERE id=? AND barbeiro_id=?",
                    retorno.id(),barbeiroId);
        }
    }

    static String mensagemRetorno(String cliente, int dias, boolean nome) {
        return "Lembrete de retorno\n" + (nome ? limpar(cliente) + " · " : "")
                + "Frequência de corte: " + dias + " dias. Verifique a possibilidade de um novo agendamento.";
    }

    static String mensagemMarco(String cliente, int dias, boolean nome) {
        return "Lembrete de fidelização\n" + (nome ? limpar(cliente) + " · " : "")
                + "Completou " + dias + " dias desde a última data agendada, sem nova reserva.";
    }

    private boolean enfileirar(Runnable task) {
        try { executor.execute(() -> { try { task.run(); } catch (Exception e) { log.warn("Falha ao processar notificação push."); } }); return true; }
        catch (RejectedExecutionException e) { log.warn("Fila de push indisponível; agenda preservada."); return false; }
    }
    static String limpar(String valor) {
        if (valor == null) return "";
        return valor.replaceAll("[\\p{Cntrl}]", " ").strip().codePoints().limit(120).collect(StringBuilder::new,StringBuilder::appendCodePoint,StringBuilder::append).toString();
    }
    static String mensagem(AgendaAlterada e, boolean nome) {
        String titulo = switch(e.tipo()) {case "NOVO" -> "Novo agendamento"; case "CANCELADO" -> "Agendamento cancelado"; default -> "Agendamento reagendado";};
        var dia=java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
        var hora=java.time.format.DateTimeFormatter.ofPattern("HH:mm");
        return titulo+"\n"+(nome ? limpar(e.cliente())+" · " : "")+limpar(e.servico())+"\n"+e.dataHora().format(dia)+" · "+e.dataHora().format(hora)+"–"+e.dataHora().plusMinutes(e.duracao()).format(hora)+" ("+e.duracao()+" min)";
    }
    private boolean enviar(Destino destino, String mensagem) {
        try {
            int status = sender.send(destino.endpoint(), destino.p256dh(), destino.auth(), mensagem);
            if (status >= 500 && status <= 599) status = sender.send(destino.endpoint(), destino.p256dh(), destino.auth(), mensagem);
            if (status == 404 || status == 410) jdbc.update("DELETE FROM push_dispositivos WHERE id=?",destino.id());
            else jdbc.update("UPDATE push_dispositivos SET ultimo_status=? WHERE id=?",status>=200 && status<300?"ACEITO_PELO_PROVEDOR":"FALHA",destino.id());
            return status >= 200 && status < 300;
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            jdbc.update("UPDATE push_dispositivos SET ultimo_status='FALHA' WHERE id=?",destino.id());
            log.warn("Falha de entrega push.");
            return false;
        }
    }
    @PreDestroy public void close() { executor.shutdownNow(); }
}
