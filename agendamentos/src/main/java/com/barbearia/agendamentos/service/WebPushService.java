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
    private record Destino(long id, String endpoint, String p256dh, String auth, boolean exibirCliente, boolean detalhesPermitidos) {}
    private final org.slf4j.Logger log = LoggerFactory.getLogger(WebPushService.class);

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
            var destinos = jdbc.query("SELECT id,endpoint,p256dh,auth_secret,exibir_cliente FROM push_dispositivos WHERE id=? AND admin_id=?", (rs,n)->new Destino(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getBoolean(5),true),id,adminId);
            destinos.forEach(d -> enviar(d,"Notificação de teste\nExemplo: Corte social · 04/12 às 10:00–10:45 (45 min) · Profissional A"));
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
            var destinos = jdbc.query("SELECT p.id,p.endpoint,p.p256dh,p.auth_secret,p.exibir_cliente,(a.role='ADMIN' OR a.barbeiro_id=?) FROM push_dispositivos p JOIN admins a ON a.id=p.admin_id "
                    + "WHERE a.ativo=true AND (a.role='ADMIN' OR (a.role='FUNCIONARIO' AND a.barbeiro_id IN (?,?))) AND p."+campo+"=true",
                    (rs,n)->new Destino(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getBoolean(5),rs.getBoolean(6)),e.barbeiroId(),e.barbeiroId(),e.barbeiroAnteriorId());
            destinos.forEach(d -> enviar(d, d.detalhesPermitidos() ? mensagem(e,d.exibirCliente()) : null));
        });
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
        return titulo+"\n"+(nome ? limpar(e.cliente())+" · " : "")+limpar(e.servico())+"\n"+e.dataHora().format(dia)+" · "+e.dataHora().format(hora)+"–"+e.dataHora().plusMinutes(e.duracao()).format(hora)+" ("+e.duracao()+" min)\n"+limpar(e.profissional());
    }
    private void enviar(Destino destino, String mensagem) {
        try {
            int status = sender.send(destino.endpoint(), destino.p256dh(), destino.auth(), mensagem);
            if (status >= 500 && status <= 599) status = sender.send(destino.endpoint(), destino.p256dh(), destino.auth(), mensagem);
            if (status == 404 || status == 410) jdbc.update("DELETE FROM push_dispositivos WHERE id=?",destino.id());
            else jdbc.update("UPDATE push_dispositivos SET ultimo_status=? WHERE id=?",status>=200 && status<300?"ACEITO_PELO_PROVEDOR":"FALHA",destino.id());
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            jdbc.update("UPDATE push_dispositivos SET ultimo_status='FALHA' WHERE id=?",destino.id());
            log.warn("Falha de entrega push.");
        }
    }
    @PreDestroy public void close() { executor.shutdownNow(); }
}
