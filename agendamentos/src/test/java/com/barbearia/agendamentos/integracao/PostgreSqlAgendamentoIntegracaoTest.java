package com.barbearia.agendamentos.integracao;

import com.barbearia.agendamentos.dto.BloqueioAdminResponseDTO;
import com.barbearia.agendamentos.dto.BloqueioRequestDTO;
import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.entity.Agendamento;
import com.barbearia.agendamentos.entity.Barbeiro;
import com.barbearia.agendamentos.entity.Bloqueio;
import com.barbearia.agendamentos.entity.BloqueioContatoStatus;
import com.barbearia.agendamentos.entity.Cliente;
import com.barbearia.agendamentos.entity.DiaDisponivel;
import com.barbearia.agendamentos.entity.ModalidadeBloqueio;
import com.barbearia.agendamentos.entity.Servico;
import com.barbearia.agendamentos.repository.AdminRepository;
import com.barbearia.agendamentos.repository.AgendamentoRepository;
import com.barbearia.agendamentos.repository.BarbeiroRepository;
import com.barbearia.agendamentos.repository.BloqueioAgendamentoAfetadoRepository;
import com.barbearia.agendamentos.repository.BloqueioRepository;
import com.barbearia.agendamentos.repository.ClienteRepository;
import com.barbearia.agendamentos.repository.DiaDisponivelRepository;
import com.barbearia.agendamentos.repository.ServicoRepository;
import com.barbearia.agendamentos.service.AgendamentoService;
import com.barbearia.agendamentos.service.BloqueioService;
import com.barbearia.agendamentos.service.DiaDisponivelService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Testes reais, opt-in, contra o PostgreSQL temporário da Fase 4.
 *
 * A URL é validada antes do contexto abrir conexão.
 * Outras bases são recusadas.
 */
@EnabledIfEnvironmentVariable(
        named = "ALQUIMISTA_TEST_DB_URL",
        matches = "jdbc:postgresql://127\\.0\\.0\\.1:55439/alquimista_test"
)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PostgreSqlAgendamentoIntegracaoTest {

    private static final String URL_TESTE =
            "jdbc:postgresql://127.0.0.1:55439/alquimista_test";

    private static final String USUARIO_BANCO_TESTE = "postgres";

    private static final String SENHA_BANCO_TESTE = "";

    private static final String SENHA_TESTE =
            "senha-ficticia-integra-4-2";

    private static final LocalDate DATA_TESTE =
            LocalDate.now().plusDays(3);

    @DynamicPropertySource
    static void configurarSomenteBancoTemporario(
            DynamicPropertyRegistry registry
    ) {
        String urlMarcada = System.getenv("ALQUIMISTA_TEST_DB_URL");
        String diretorioTeste = System.getenv("ALQUIMISTA_TEST_DB_DIR");
        String urlDaAplicacao = System.getenv("DB_URL");
        String segredoJwt = System.getenv("JWT_SECRET");

        if (!URL_TESTE.equals(urlMarcada)
                || !URL_TESTE.equals(urlDaAplicacao)) {

            throw new IllegalStateException(
                    "Teste PostgreSQL recusado: ALQUIMISTA_TEST_DB_URL "
                            + "e DB_URL devem ser "
                            + URL_TESTE
            );
        }

        validarDiretorioTemporario(diretorioTeste);

        if (segredoJwt == null
                || segredoJwt.getBytes(StandardCharsets.UTF_8).length < 32) {

            throw new IllegalStateException(
                    "JWT_SECRET temporário deve ter pelo menos 32 bytes."
            );
        }

        registry.add(
                "spring.datasource.url",
                () -> URL_TESTE
        );

        registry.add(
                "spring.datasource.username",
                () -> USUARIO_BANCO_TESTE
        );

        registry.add(
                "spring.datasource.password",
                () -> SENHA_BANCO_TESTE
        );

        registry.add(
                "spring.jpa.hibernate.ddl-auto",
                () -> "create-drop"
        );

        registry.add(
                "spring.jpa.show-sql",
                () -> "false"
        );

        registry.add(
                "server.port",
                () -> "0"
        );

        registry.add(
                "jwt.secret",
                () -> segredoJwt
        );
    }

    private static void validarDiretorioTemporario(
            String diretorioTeste
    ) {
        if (diretorioTeste == null || diretorioTeste.isBlank()) {
            throw new IllegalStateException(
                    "ALQUIMISTA_TEST_DB_DIR deve identificar "
                            + "o cluster PostgreSQL temporário."
            );
        }

        Path temporario = Path.of(
                        System.getProperty("java.io.tmpdir"))
                .toAbsolutePath()
                .normalize();

        Path diretorio = Path.of(diretorioTeste)
                .toAbsolutePath()
                .normalize();

        if (!diretorio.startsWith(temporario)
                || diretorio.getFileName() == null
                || !diretorio.getFileName()
                        .toString()
                        .startsWith("alquimista-")) {

            throw new IllegalStateException(
                    "Teste PostgreSQL recusado: o cluster precisa "
                            + "estar em TEMP e ter nome alquimista-*."
            );
        }
    }

    @LocalServerPort
    private int porta;

    private final HttpClient http = HttpClient.newHttpClient();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private DataSource dataSource;

    @Autowired
    private Environment environment;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AdminRepository adminRepository;

    @Autowired
    private AgendamentoRepository agendamentoRepository;

    @Autowired
    private BarbeiroRepository barbeiroRepository;

    @Autowired
    private BloqueioRepository bloqueioRepository;

    @Autowired
    private BloqueioAgendamentoAfetadoRepository afetadosRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private DiaDisponivelRepository diaDisponivelRepository;

    @Autowired
    private ServicoRepository servicoRepository;

    @Autowired
    private AgendamentoService agendamentoService;

    @Autowired
    private BloqueioService bloqueioService;

    @Autowired
    private DiaDisponivelService diaDisponivelService;

    private Barbeiro barbeiroA;

    private Barbeiro barbeiroB;

    private Servico servico30;

    private Servico servico45;

    private Cliente clienteA;

    private Cliente clienteB;

    @BeforeEach
    void confirmarBancoEPrepararFixtures() throws Exception {
        confirmarIdentidadeDaConexao();

        limparDadosDaBaseTemporaria();

        barbeiroA = barbeiroRepository.save(
                barbeiro(
                        "Barbeiro Fictício A",
                        "11900000001"
                )
        );

        barbeiroB = barbeiroRepository.save(
                barbeiro(
                        "Barbeiro Fictício B",
                        "11900000002"
                )
        );

        servico30 = servicoRepository.save(
                servico(
                        "Serviço de 30 min",
                        30
                )
        );

        servico45 = servicoRepository.save(
                servico(
                        "Serviço de 45 min",
                        45
                )
        );

        clienteA = clienteRepository.save(
                cliente(
                        "Cliente Fictício A",
                        "11900000101"
                )
        );

        clienteB = clienteRepository.save(
                cliente(
                        "Cliente Fictício B",
                        "11900000102"
                )
        );

        diaDisponivelRepository.save(
                disponibilidade(
                        DATA_TESTE,
                        barbeiroA.getId(),
                        null
                )
        );

        diaDisponivelRepository.save(
                disponibilidade(
                        DATA_TESTE,
                        barbeiroB.getId(),
                        null
                )
        );
    }

    @AfterEach
    void limparFixturesDaBaseTemporaria() {
        limparDadosDaBaseTemporaria();
    }

    @Test
    void expedienteSemanalFuncionaSemLiberacaoManualNoPostgres() throws Exception {
        LocalDate segunda = LocalDate.now().with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.MONDAY));
        if (segunda.equals(DATA_TESTE)) segunda = segunda.plusWeeks(1);
        List<LocalTime> slots = agendamentoService.getHorariosDisponiveis(segunda, barbeiroA.getId(), servico30.getId());
        assertEquals(11, slots.size());
        assertTrue(slots.contains(LocalTime.of(9, 0)));
        assertFalse(slots.contains(LocalTime.of(12, 30)));
        assertFalse(slots.contains(LocalTime.of(18, 15)));
        assertTrue(slots.contains(LocalTime.of(18, 30)));
        assertFalse(slots.contains(LocalTime.of(18, 35)));
        LocalDateTime inicio = segunda.atTime(11, 15);
        HttpResult criada = criarReserva(barbeiroA.getId(), servico30.getId(), inicio, "11900000991");
        assertEquals(200, criada.statusCode(), criada.body());
        assertEquals(1, contagemReservas(barbeiroA, segunda));
        assertFalse(agendamentoService.getHorariosDisponiveis(segunda, barbeiroA.getId(), servico30.getId()).contains(inicio.toLocalTime()));
        assertFalse(agendamentoService.getHorariosDisponiveis(segunda, barbeiroA.getId(), servico30.getId()).contains(LocalTime.of(11, 0)));
        HttpResult conflito = criarReserva(barbeiroA.getId(), servico30.getId(), inicio, "11900000992");
        assertEquals(409, conflito.statusCode(), conflito.body());
        HttpResult intervalo = criarReserva(barbeiroA.getId(), servico30.getId(), segunda.atTime(12, 30), "11900000993");
        assertEquals(400, intervalo.statusCode(), intervalo.body());
        assertEquals(1, contagemReservas(barbeiroA, segunda));
    }

    @Test
    void cicloHttpCriaConsultaCancelaReagendaEDeliberaHorarios()
            throws Exception {

        String tokenAdmin = emitirToken(
                "admin-ciclo",
                "ADMIN",
                null
        );

        LocalDateTime primeiroHorario =
                DATA_TESTE.atTime(10, 15);

        HttpResult criada = criarReserva(
                barbeiroA.getId(),
                servico30.getId(),
                primeiroHorario,
                "11900000201"
        );

        assertEquals(200, criada.statusCode(), criada.body());

        JsonNode respostaPublica = json(criada);

        assertEquals(
                primeiroHorario,
                LocalDateTime.parse(
                        respostaPublica.path("dataHora").asText()
                )
        );

        assertEquals(
                "AGENDADO",
                respostaPublica.path("status").asText()
        );

        assertFalse(respostaPublica.has("id"));
        assertFalse(respostaPublica.has("cliente"));

        Agendamento original = buscarReserva(
                barbeiroA.getId(),
                primeiroHorario
        );

        assertNotNull(original.getId());

        HttpResult consulta = requisitar(
                HttpMethod.GET,
                "/api/agendamentos/" + original.getId(),
                null,
                tokenAdmin
        );

        assertEquals(200, consulta.statusCode());

        assertEquals(
                original.getId(),
                json(consulta).path("id").asLong()
        );

        assertEquals(
                "AGENDADO",
                agendamentoRepository.findById(original.getId())
                        .orElseThrow()
                        .getStatus()
        );

        HttpResult cancelada = requisitar(
                HttpMethod.PATCH,
                "/api/agendamentos/" + original.getId() + "/cancelar",
                null,
                tokenAdmin
        );

        assertEquals(200, cancelada.statusCode(), cancelada.body());

        assertEquals(
                "CANCELADO",
                agendamentoRepository.findById(original.getId())
                        .orElseThrow()
                        .getStatus()
        );

        assertTrue(
                horariosDisponiveis(barbeiroA, servico30)
                        .contains(primeiroHorario.toLocalTime())
        );

        HttpResult reutilizada = criarReserva(
                barbeiroA.getId(),
                servico30.getId(),
                primeiroHorario,
                "11900000202"
        );

        assertEquals(200, reutilizada.statusCode(), reutilizada.body());

        Agendamento reservaReutilizada = buscarReserva(
                barbeiroA.getId(),
                primeiroHorario
        );

        LocalDateTime novoHorario =
                DATA_TESTE.atTime(11, 45);

        HttpResult reagendada = requisitar(
                HttpMethod.POST,
                "/api/agendamentos/" + reservaReutilizada.getId()
                        + "/reagendar",
                objectMapper.writeValueAsString(
                        Map.of(
                                "barbeiroId", barbeiroA.getId(),
                                "servicoId", servico45.getId(),
                                "dataHora", novoHorario.toString()
                        )
                ),
                tokenAdmin
        );

        assertEquals(200, reagendada.statusCode(), reagendada.body());

        Long novaReservaId = json(reagendada)
                .path("id")
                .asLong();

        assertEquals(
                "CANCELADO",
                agendamentoRepository.findById(reservaReutilizada.getId())
                        .orElseThrow()
                        .getStatus()
        );

        Agendamento novaReserva = agendamentoRepository
                .findById(novaReservaId)
                .orElseThrow();

        assertEquals("AGENDADO", novaReserva.getStatus());
        assertEquals(45, novaReserva.getDuracaoMinutos());
        assertEquals(45, novaReserva.getServico().getDuracaoMinutos());

        assertTrue(
                horariosDisponiveis(barbeiroA, servico30)
                        .contains(primeiroHorario.toLocalTime())
        );

        assertFalse(
                horariosDisponiveis(barbeiroA, servico30)
                        .contains(novoHorario.toLocalTime())
        );

        assertTrue(
                horariosDisponiveis(barbeiroA, servico45)
                        .contains(LocalTime.of(11, 0))
        );
    }

    @Test
    void agendamentosOcupamDuracaoRealDoServico()
            throws Exception {

        LocalDateTime inicio45 =
                DATA_TESTE.atTime(9, 0);

        HttpResult resposta = criarReserva(
                barbeiroA.getId(),
                servico45.getId(),
                inicio45,
                "11900000301"
        );

        assertEquals(200, resposta.statusCode(), resposta.body());

        assertEquals(45, json(resposta).path("duracaoMinutos").asInt());
        assertEquals(45, buscarReserva(barbeiroA.getId(), inicio45).getDuracaoMinutos());
        List<LocalTime> horarios30 =
                horariosDisponiveis(barbeiroA, servico30);

        assertFalse(horarios30.contains(LocalTime.of(9, 0)));
        assertFalse(horarios30.contains(LocalTime.of(9, 30)));
        assertTrue(horarios30.contains(LocalTime.of(10, 15)));
        assertFalse(horarios30.contains(LocalTime.of(10, 0)));

        List<LocalTime> horarios45 =
                horariosDisponiveis(barbeiroB, servico45);

        assertTrue(horarios45.contains(LocalTime.of(17, 45)));
        assertFalse(horarios45.contains(LocalTime.of(18, 30)));
        assertFalse(horarios45.contains(LocalTime.of(18, 15)));

        HttpResult foraDoExpediente = criarReserva(
                barbeiroB.getId(),
                servico30.getId(),
                DATA_TESTE.atTime(19, 0),
                "11900000302"
        );

        assertEquals(400, foraDoExpediente.statusCode());
    }

    @Test
    void bloqueiosPorIntervaloTurnoDiaInteiroLegadoEBarbeiroIsolado()
            throws Exception {

        BloqueioRequestDTO intervalo = new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroA.getId(),
                ModalidadeBloqueio.HORARIO,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                null,
                "Fixture falsa"
        );

        bloqueioService.criar(intervalo);

        bloqueioService.criar(new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroA.getId(),
                ModalidadeBloqueio.HORARIO,
                LocalTime.of(11, 30),
                LocalTime.NOON,
                null,
                "Segundo intervalo"
        ));

        List<LocalTime> slotsA =
                horariosDisponiveis(barbeiroA, servico30);

        assertFalse(slotsA.contains(LocalTime.of(10, 0)));
        assertFalse(slotsA.contains(LocalTime.of(10, 30)));

        assertTrue(
                slotsA.contains(LocalTime.of(11, 0)),
                "Fim exclusivo deixa o próximo horário livre."
        );

        assertFalse(slotsA.contains(LocalTime.of(11, 30)));

        assertTrue(
                slotsA.contains(LocalTime.of(12, 30)),
                "O fim do segundo intervalo é exclusivo."
        );

        assertTrue(
                horariosDisponiveis(barbeiroB, servico30)
                        .contains(LocalTime.of(10, 15)),
                "Bloqueio individual não afeta outro barbeiro."
        );

        bloqueioService.criar(new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroB.getId(),
                ModalidadeBloqueio.TURNO,
                null,
                null,
                "MANHA",
                "Turno manhã"
        ));

        List<LocalTime> slotsB =
                horariosDisponiveis(barbeiroB, servico30);

        assertFalse(slotsB.contains(LocalTime.of(8, 0)));
        assertFalse(slotsB.contains(LocalTime.of(11, 30)));
        assertTrue(slotsB.contains(LocalTime.of(12, 30)));

        bloqueioService.criar(new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroB.getId(),
                ModalidadeBloqueio.TURNO,
                null,
                null,
                "TARDE",
                "Turno tarde"
        ));

        assertTrue(
                horariosDisponiveis(barbeiroB, servico30).isEmpty()
        );

        diaDisponivelRepository.save(
                disponibilidade(
                        DATA_TESTE.plusDays(1),
                        barbeiroA.getId(),
                        null
                )
        );

        diaDisponivelRepository.save(
                disponibilidade(
                        DATA_TESTE.plusDays(1),
                        barbeiroB.getId(),
                        null
                )
        );

        bloqueioService.criar(new BloqueioRequestDTO(
                DATA_TESTE.plusDays(1),
                barbeiroA.getId(),
                ModalidadeBloqueio.DIA_INTEIRO,
                null,
                null,
                null,
                "Dia inteiro"
        ));

        assertTrue(
                horariosDisponiveisNaData(
                        barbeiroA,
                        servico30,
                        DATA_TESTE.plusDays(1)
                ).isEmpty()
        );

        Bloqueio legadoNulo = new Bloqueio();

        legadoNulo.setData(DATA_TESTE.plusDays(1));
        legadoNulo.setBarbeiroId(null);
        legadoNulo.setHorario(null);
        legadoNulo.setFimHorario(null);
        legadoNulo.setModalidade(ModalidadeBloqueio.DIA_INTEIRO);
        legadoNulo.setMotivo("Registro legado sem barbeiro");

        bloqueioRepository.saveAndFlush(legadoNulo);

        assertTrue(
                horariosDisponiveisNaData(
                        barbeiroB,
                        servico30,
                        DATA_TESTE.plusDays(1)
                ).contains(LocalTime.of(8, 0)),
                "Registro legado sem barbeiro não é global."
        );

        assertNull(
                bloqueioRepository.findById(legadoNulo.getId())
                        .orElseThrow()
                        .getBarbeiroId()
        );
    }

    @Test
    void validacaoRejeitaIntervaloCurtoDesalinhadoEforaDoExpediente()
            throws Exception {

        String token = emitirToken(
                "admin-bloqueios-validacao",
                "ADMIN",
                null
        );

        assertEquals(
                400,
                enviarBloqueio(
                        new BloqueioRequestDTO(
                                DATA_TESTE,
                                barbeiroA.getId(),
                                ModalidadeBloqueio.HORARIO,
                                LocalTime.of(10, 0),
                                LocalTime.of(10, 15),
                                null,
                                null
                        ),
                        token
                ).statusCode()
        );

        assertEquals(
                400,
                enviarBloqueio(
                        new BloqueioRequestDTO(
                                DATA_TESTE,
                                barbeiroA.getId(),
                                ModalidadeBloqueio.HORARIO,
                                LocalTime.of(10, 15),
                                LocalTime.of(10, 45),
                                null,
                                null
                        ),
                        token
                ).statusCode()
        );

        assertEquals(
                400,
                enviarBloqueio(
                        new BloqueioRequestDTO(
                                DATA_TESTE,
                                barbeiroA.getId(),
                                ModalidadeBloqueio.HORARIO,
                                LocalTime.of(18, 30),
                                LocalTime.of(19, 30),
                                null,
                                null
                        ),
                        token
                ).statusCode()
        );

        assertEquals(
                400,
                enviarBloqueio(
                        new BloqueioRequestDTO(
                                DATA_TESTE,
                                barbeiroA.getId(),
                                ModalidadeBloqueio.TURNO,
                                null,
                                null,
                                "NOITE",
                                null
                        ),
                        token
                ).statusCode()
        );
    }

    @Test
    void sobreposicoesSaoRecusadasNaPreviaECriacaoMasAdjacenciaTurnoDiaEOutroBarbeiroSaoCorretos()
            throws Exception {

        String token = emitirToken(
                "admin-sobreposicao",
                "ADMIN",
                null
        );

        BloqueioRequestDTO primeiro = new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroA.getId(),
                ModalidadeBloqueio.HORARIO,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                null,
                null
        );

        assertEquals(200, enviarBloqueio(primeiro, token).statusCode());

        BloqueioRequestDTO duplicado = new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroA.getId(),
                ModalidadeBloqueio.HORARIO,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                null,
                null
        );

        assertEquals(
                409,
                requisitar(
                        HttpMethod.POST,
                        "/api/bloqueios/previa",
                        serializar(duplicado),
                        token
                ).statusCode()
        );

        assertEquals(409, enviarBloqueio(duplicado, token).statusCode());

        BloqueioRequestDTO parcial = new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroA.getId(),
                ModalidadeBloqueio.HORARIO,
                LocalTime.of(10, 30),
                LocalTime.of(11, 30),
                null,
                null
        );

        assertEquals(
                409,
                requisitar(
                        HttpMethod.POST,
                        "/api/bloqueios/previa",
                        serializar(parcial),
                        token
                ).statusCode()
        );

        assertEquals(409, enviarBloqueio(parcial, token).statusCode());

        BloqueioRequestDTO adjacente = new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroA.getId(),
                ModalidadeBloqueio.HORARIO,
                LocalTime.of(11, 0),
                LocalTime.of(11, 30),
                null,
                null
        );

        assertEquals(
                200,
                requisitar(
                        HttpMethod.POST,
                        "/api/bloqueios/previa",
                        serializar(adjacente),
                        token
                ).statusCode()
        );

        assertEquals(200, enviarBloqueio(adjacente, token).statusCode());

        BloqueioRequestDTO mesmoHorarioOutroBarbeiro =
                new BloqueioRequestDTO(
                        DATA_TESTE,
                        barbeiroB.getId(),
                        ModalidadeBloqueio.HORARIO,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        null,
                        null
                );

        assertEquals(
                200,
                enviarBloqueio(
                        mesmoHorarioOutroBarbeiro,
                        token
                ).statusCode()
        );

        BloqueioRequestDTO turnoManha = new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroA.getId(),
                ModalidadeBloqueio.TURNO,
                null,
                null,
                "MANHA",
                null
        );

        BloqueioRequestDTO diaInteiro = new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroA.getId(),
                ModalidadeBloqueio.DIA_INTEIRO,
                null,
                null,
                null,
                null
        );

        assertEquals(
                409,
                requisitar(
                        HttpMethod.POST,
                        "/api/bloqueios/previa",
                        serializar(turnoManha),
                        token
                ).statusCode()
        );

        assertEquals(409, enviarBloqueio(turnoManha, token).statusCode());

        assertEquals(
                409,
                requisitar(
                        HttpMethod.POST,
                        "/api/bloqueios/previa",
                        serializar(diaInteiro),
                        token
                ).statusCode()
        );

        assertEquals(409, enviarBloqueio(diaInteiro, token).statusCode());

        BloqueioRequestDTO turnoTarde = new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroA.getId(),
                ModalidadeBloqueio.TURNO,
                null,
                null,
                "TARDE",
                null
        );

        assertEquals(200, enviarBloqueio(turnoTarde, token).statusCode());
    }

    @Test
    void migrationAdicionaIntervalosEPreservaRegistrosLegados()
            throws Exception {

        String schema = "fase45_migration_"
                + java.util.UUID.randomUUID()
                        .toString()
                        .replace("-", "");

        String migration = Files.readString(
                Path.of(
                        "src/main/resources/db/migration/"
                                + "V4_5__bloqueios_intervalo_e_afetados.sql"
                )
        );

        try {
            try (Connection connection =
                         java.sql.DriverManager.getConnection(
                                 URL_TESTE,
                                 USUARIO_BANCO_TESTE,
                                 SENHA_BANCO_TESTE
                         );
                 Statement statement = connection.createStatement()) {

                statement.execute("CREATE SCHEMA " + schema);

                statement.execute("SET search_path TO " + schema);

                statement.execute(
                        "CREATE TABLE bloqueios ("
                                + "id BIGSERIAL PRIMARY KEY, "
                                + "data DATE NOT NULL, "
                                + "horario TIME, "
                                + "barbeiro_id BIGINT, "
                                + "motivo VARCHAR(255))"
                );

                statement.execute(
                        "CREATE TABLE agendamentos ("
                                + "id BIGINT PRIMARY KEY)"
                );

                statement.execute(
                        "INSERT INTO bloqueios("
                                + "data, horario, barbeiro_id, motivo"
                                + ") VALUES "
                                + "('2030-02-03', '09:30', 71, "
                                + "'legado específico'), "
                                + "('2030-02-03', NULL, NULL, "
                                + "'legado dia inteiro')"
                );

                for (String sql : migration
                        .replaceAll("(?m)--.*$", "")
                        .split(";")) {

                    if (!sql.isBlank()) {
                        statement.execute(sql.trim());
                    }
                }

                try (ResultSet rows = statement.executeQuery(
                        "SELECT id, horario, fim_horario, "
                                + "modalidade, barbeiro_id "
                                + "FROM bloqueios ORDER BY id")) {

                    assertTrue(rows.next());

                    assertEquals(
                            LocalTime.of(9, 30),
                            rows.getTime("horario").toLocalTime()
                    );

                    assertEquals(
                            LocalTime.of(10, 0),
                            rows.getTime("fim_horario").toLocalTime()
                    );

                    assertEquals(
                            "HORARIO",
                            rows.getString("modalidade")
                    );

                    assertEquals(
                            71L,
                            rows.getLong("barbeiro_id")
                    );

                    assertTrue(rows.next());

                    assertNull(rows.getTime("horario"));
                    assertNull(rows.getTime("fim_horario"));

                    assertEquals(
                            "DIA_INTEIRO",
                            rows.getString("modalidade")
                    );

                    assertNull(rows.getObject("barbeiro_id"));

                    assertFalse(rows.next());
                }

                try (ResultSet table = statement.executeQuery(
                        "SELECT to_regclass('bloqueio_agendamentos')")) {

                    assertTrue(table.next());

                    assertEquals(
                            "bloqueio_agendamentos",
                            table.getString(1)
                    );
                }
            }

        } finally {
            try (Connection connection =
                         java.sql.DriverManager.getConnection(
                                 URL_TESTE,
                                 USUARIO_BANCO_TESTE,
                                 SENHA_BANCO_TESTE
                         );
                 Statement statement = connection.createStatement()) {

                statement.execute(
                        "DROP SCHEMA IF EXISTS " + schema + " CASCADE"
                );
            }
        }
    }

    @Test
    void bloqueioSobreReservaIdentificaContatoSemMudarReservaERegistraAcaoManual()
            throws Exception {

        Agendamento reserva = criarReservaDireta(
                clienteA,
                barbeiroA,
                servico45,
                DATA_TESTE.atTime(9, 0)
        );

        String token = emitirToken(
                "admin-bloqueios-afetados",
                "ADMIN",
                null
        );

        BloqueioRequestDTO request = new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroA.getId(),
                ModalidadeBloqueio.HORARIO,
                LocalTime.of(9, 30),
                LocalTime.of(10, 0),
                null,
                null
        );

        HttpResult previa = requisitar(
                HttpMethod.POST,
                "/api/bloqueios/previa",
                serializar(request),
                token
        );

        assertEquals(200, previa.statusCode(), previa.body());
        assertEquals(1, json(previa).size());

        assertEquals(
                "Cliente Fictício A",
                json(previa).get(0)
                        .path("nomeCliente")
                        .asText()
        );

        HttpResult criado = requisitar(
                HttpMethod.POST,
                "/api/bloqueios",
                serializar(request),
                token
        );

        assertEquals(200, criado.statusCode(), criado.body());

        long bloqueioId = json(criado)
                .path("id")
                .asLong();

        assertEquals(
                1,
                json(criado)
                        .path("agendamentosAfetados")
                        .size()
        );

        assertEquals(
                "PENDENTE_CONTATO",
                json(criado)
                        .path("agendamentosAfetados")
                        .get(0)
                        .path("statusContato")
                        .asText()
        );

        assertEquals(
                "AGENDADO",
                agendamentoRepository.findById(reserva.getId())
                        .orElseThrow()
                        .getStatus()
        );

        HttpResult atualizado = requisitar(
                HttpMethod.PATCH,
                "/api/bloqueios/" + bloqueioId
                        + "/agendamentos/" + reserva.getId()
                        + "/contato",
                objectMapper.writeValueAsString(
                        Map.of(
                                "status",
                                "WHATSAPP_ABERTO"
                        )
                ),
                token
        );

        assertEquals(200, atualizado.statusCode());

        assertEquals(
                BloqueioContatoStatus.WHATSAPP_ABERTO,
                afetadosRepository
                        .findByBloqueioIdAndAgendamentoId(
                                bloqueioId,
                                reserva.getId()
                        )
                        .orElseThrow()
                        .getStatus()
        );

        assertEquals(
                "AGENDADO",
                agendamentoRepository.findById(reserva.getId())
                        .orElseThrow()
                        .getStatus()
        );

        String proprio = emitirToken("func-bloqueios-afetados", "FUNCIONARIO", barbeiroA.getId());
        String alheio = emitirToken("func-bloqueios-alheios", "FUNCIONARIO", barbeiroB.getId());
        String path = "/api/bloqueios/" + bloqueioId;
        HttpResult consultaPropria = requisitar(HttpMethod.GET, path + "/afetados", null, proprio);
        assertEquals(200, consultaPropria.statusCode(), consultaPropria.body());
        assertEquals(1, json(consultaPropria).size());
        assertEquals(403, requisitar(HttpMethod.GET, path + "/afetados", null, alheio).statusCode());
        assertEquals(403, requisitar(HttpMethod.DELETE, path, null, alheio).statusCode());
        assertEquals(403, requisitar(HttpMethod.PATCH, path + "/agendamentos/" + reserva.getId() + "/contato",
                objectMapper.writeValueAsString(Map.of("status", "REAGENDADO")), alheio).statusCode());
        assertEquals(200, requisitar(HttpMethod.PATCH, path + "/agendamentos/" + reserva.getId() + "/contato",
                objectMapper.writeValueAsString(Map.of("status", "REAGENDADO")), proprio).statusCode());
    }

    @Test
    void cancelamentoAntesDaConsultaDeAfetadosNaoIncluiReservaCancelada() {
        criarConta(
                "admin-cancelamento-afetados",
                "ADMIN",
                null
        );

        Agendamento reserva = criarReservaDireta(
                clienteA,
                barbeiroA,
                servico30,
                DATA_TESTE.atTime(9, 0)
        );

        agendamentoService.cancelar(
                reserva.getId(),
                "admin-cancelamento-afetados"
        );

        BloqueioRequestDTO request = new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroA.getId(),
                ModalidadeBloqueio.HORARIO,
                LocalTime.of(9, 0),
                LocalTime.of(9, 30),
                null,
                null
        );

        assertTrue(
                bloqueioService.visualizarAfetados(request).isEmpty()
        );

        BloqueioAdminResponseDTO criado =
                bloqueioService.criar(request);

        assertTrue(criado.agendamentosAfetados().isEmpty());

        assertEquals(
                "CANCELADO",
                agendamentoRepository.findById(reserva.getId())
                        .orElseThrow()
                        .getStatus()
        );

        assertFalse(
                afetadosRepository.existsByBloqueioId(criado.id())
        );
    }

    @Test
    void cancelamentoEIdentificacaoDoBloqueioSaoSerializadosNasDuasOrdens()
            throws Exception {

        Agendamento canceladaPrimeiro = criarReservaDireta(
                clienteA,
                barbeiroA,
                servico30,
                DATA_TESTE.atTime(9, 0)
        );

        Agendamento bloqueioPrimeiro = criarReservaDireta(
                clienteB,
                barbeiroA,
                servico30,
                DATA_TESTE.atTime(10, 0)
        );

        BloqueioRequestDTO pedidoCancelamentoPrimeiro =
                new BloqueioRequestDTO(
                        DATA_TESTE,
                        barbeiroA.getId(),
                        ModalidadeBloqueio.HORARIO,
                        LocalTime.of(9, 0),
                        LocalTime.of(9, 30),
                        null,
                        null
                );

        BloqueioRequestDTO pedidoBloqueioPrimeiro =
                new BloqueioRequestDTO(
                        DATA_TESTE,
                        barbeiroA.getId(),
                        ModalidadeBloqueio.HORARIO,
                        LocalTime.of(10, 0),
                        LocalTime.of(10, 30),
                        null,
                        null
                );

        String usuarioAdmin =
                "admin-cancelamento-bloqueio-concorrente";

        String token = emitirToken(
                usuarioAdmin,
                "ADMIN",
                null
        );

        ExecutorService executor =
                Executors.newFixedThreadPool(3);

        CountDownLatch cancelamentoExecutado =
                new CountDownLatch(1);

        CountDownLatch liberarCancelamento =
                new CountDownLatch(1);

        CountDownLatch previaTentando =
                new CountDownLatch(1);

        try {
            Future<?> cancelarPrimeiro = executor.submit(
                    () -> new TransactionTemplate(transactionManager)
                            .execute(status -> {

                                agendamentoService.cancelar(
                                        canceladaPrimeiro.getId(),
                                        usuarioAdmin
                                );

                                cancelamentoExecutado.countDown();

                                aguardar(liberarCancelamento);

                                return null;
                            })
            );

            assertTrue(
                    cancelamentoExecutado.await(10, TimeUnit.SECONDS)
            );

            Future<HttpResult> previaAguardando = executor.submit(() -> {
                previaTentando.countDown();

                try {
                    return requisitar(
                            HttpMethod.POST,
                            "/api/bloqueios/previa",
                            serializar(pedidoCancelamentoPrimeiro),
                            token
                    );

                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });

            assertTrue(previaTentando.await(10, TimeUnit.SECONDS));

            assertTrue(
                    aguardarTransacaoEsperandoLock(),
                    "A prévia deve esperar o lock retido pelo cancelamento "
                            + "antes de ler reservas afetadas."
            );

            liberarCancelamento.countDown();

            cancelarPrimeiro.get(20, TimeUnit.SECONDS);

            HttpResult previa =
                    previaAguardando.get(20, TimeUnit.SECONDS);

            assertEquals(200, previa.statusCode(), previa.body());
            assertTrue(json(previa).isEmpty());

            BloqueioAdminResponseDTO criadoDepoisDoCancelamento =
                    bloqueioService.criar(pedidoCancelamentoPrimeiro);

            assertTrue(
                    criadoDepoisDoCancelamento
                            .agendamentosAfetados()
                            .isEmpty()
            );

            assertEquals(
                    "CANCELADO",
                    agendamentoRepository
                            .findById(canceladaPrimeiro.getId())
                            .orElseThrow()
                            .getStatus()
            );

            CountDownLatch bloqueioExecutado =
                    new CountDownLatch(1);

            CountDownLatch liberarBloqueio =
                    new CountDownLatch(1);

            CountDownLatch cancelamentoTentando =
                    new CountDownLatch(1);

            Future<BloqueioAdminResponseDTO> bloquearPrimeiro =
                    executor.submit(
                            () -> new TransactionTemplate(transactionManager)
                                    .execute(status -> {

                                        BloqueioAdminResponseDTO resultado =
                                                bloqueioService.criar(
                                                        pedidoBloqueioPrimeiro
                                                );

                                        assertEquals(
                                                1,
                                                resultado.agendamentosAfetados()
                                                        .size()
                                        );

                                        assertEquals(
                                                "AGENDADO",
                                                agendamentoRepository
                                                        .findById(
                                                                bloqueioPrimeiro.getId()
                                                        )
                                                        .orElseThrow()
                                                        .getStatus()
                                        );

                                        bloqueioExecutado.countDown();

                                        aguardar(liberarBloqueio);

                                        return resultado;
                                    })
                    );

            assertTrue(
                    bloqueioExecutado.await(10, TimeUnit.SECONDS)
            );

            Future<?> cancelarDepois = executor.submit(() -> {
                cancelamentoTentando.countDown();

                return new TransactionTemplate(transactionManager)
                        .execute(status ->
                                agendamentoService.cancelar(
                                        bloqueioPrimeiro.getId(),
                                        usuarioAdmin
                                )
                        );
            });

            assertTrue(
                    cancelamentoTentando.await(10, TimeUnit.SECONDS)
            );

            assertTrue(
                    aguardarTransacaoEsperandoLock(),
                    "O cancelamento deve aguardar a identificação e "
                            + "gravação atômica dos afetados."
            );

            liberarBloqueio.countDown();

            BloqueioAdminResponseDTO criadoAntesDoCancelamento =
                    bloquearPrimeiro.get(20, TimeUnit.SECONDS);

            cancelarDepois.get(20, TimeUnit.SECONDS);

            assertEquals(
                    1,
                    criadoAntesDoCancelamento
                            .agendamentosAfetados()
                            .size()
            );

            assertEquals(
                    "CANCELADO",
                    agendamentoRepository
                            .findById(bloqueioPrimeiro.getId())
                            .orElseThrow()
                            .getStatus()
            );

            assertEquals(
                    BloqueioContatoStatus.PENDENTE_CONTATO,
                    afetadosRepository
                            .findByBloqueioIdAndAgendamentoId(
                                    criadoAntesDoCancelamento.id(),
                                    bloqueioPrimeiro.getId()
                            )
                            .orElseThrow()
                            .getStatus()
            );

        } finally {
            liberarCancelamento.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void cancelamentoConcorrenteComNovaReservaRevalidaDepoisDoLock()
            throws Exception {

        String usuarioAdmin =
                "admin-cancelamento-concorrente";

        criarConta(
                usuarioAdmin,
                "ADMIN",
                null
        );

        LocalDateTime horario =
                DATA_TESTE.atTime(12, 0);

        Agendamento antiga = criarReservaDireta(
                clienteA,
                barbeiroA,
                servico30,
                horario
        );

        CountDownLatch cancelamentoExecutado =
                new CountDownLatch(1);

        CountDownLatch liberarCancelamento =
                new CountDownLatch(1);

        CountDownLatch reservaTentando =
                new CountDownLatch(1);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        try {
            Future<?> cancelar = executor.submit(
                    () -> new TransactionTemplate(transactionManager)
                            .execute(status -> {

                                agendamentoService.cancelar(
                                        antiga.getId(),
                                        usuarioAdmin
                                );

                                cancelamentoExecutado.countDown();

                                aguardar(liberarCancelamento);

                                return null;
                            })
            );

            assertTrue(
                    cancelamentoExecutado.await(10, TimeUnit.SECONDS)
            );

            Future<TransactionResult> reservar = executor.submit(() -> {
                reservaTentando.countDown();

                return executarTransacaoIndependente(() ->
                        agendamentoService.agendar(
                                clienteB.getId(),
                                barbeiroA.getId(),
                                servico30.getId(),
                                horario
                        )
                );
            });

            assertTrue(reservaTentando.await(10, TimeUnit.SECONDS));

            assertTrue(
                    aguardarTransacaoEsperandoLock(),
                    "A nova reserva deve aguardar o cancelamento "
                            + "da reserva anterior do mesmo barbeiro."
            );

            liberarCancelamento.countDown();

            cancelar.get(20, TimeUnit.SECONDS);

            TransactionResult resultado =
                    reservar.get(20, TimeUnit.SECONDS);

            assertTrue(resultado.commit(), resultado.erro());

            assertEquals(
                    "CANCELADO",
                    agendamentoRepository.findById(antiga.getId())
                            .orElseThrow()
                            .getStatus()
            );

            assertEquals(
                    1,
                    contagemReservas(barbeiroA, DATA_TESTE)
            );

            assertEquals(
                    clienteB.getId(),
                    buscarReserva(
                            barbeiroA.getId(),
                            horario
                    ).getCliente().getId()
            );

        } finally {
            liberarCancelamento.countDown();
            executor.shutdownNow();
        }
    }

    private HttpResult enviarBloqueio(
            BloqueioRequestDTO request,
            String token
    ) throws Exception {

        return requisitar(
                HttpMethod.POST,
                "/api/bloqueios",
                serializar(request),
                token
        );
    }

    private String serializar(
            BloqueioRequestDTO request
    ) throws Exception {

        com.fasterxml.jackson.databind.node.ObjectNode json =
                objectMapper.createObjectNode();

        json.put("data", request.data().toString());
        json.put("barbeiroId", request.barbeiroId());
        json.put("modalidade", request.modalidade().name());

        if (request.inicio() != null) {
            json.put("inicio", request.inicio().toString());
        }

        if (request.fim() != null) {
            json.put("fim", request.fim().toString());
        }

        if (request.turno() != null) {
            json.put("turno", request.turno());
        }

        if (request.motivo() != null) {
            json.put("motivo", request.motivo());
        }

        return objectMapper.writeValueAsString(json);
    }

    @Test
    void falhaHttpNaCriacaoNaoDeveDeixarClienteSemAgendamento()
            throws Exception {

        long clientesAntes = clienteRepository.count();

        LocalDateTime foraDoExpediente =
                DATA_TESTE.atTime(7, 30);

        HttpResult resposta = criarReserva(
                barbeiroA.getId(),
                servico30.getId(),
                foraDoExpediente,
                "11900000401"
        );

        assertEquals(400, resposta.statusCode());

        assertEquals(
                clientesAntes,
                clienteRepository.count(),
                "A falha da reserva deve reverter também "
                        + "a criação do cliente fictício."
        );

        assertEquals(0, agendamentoRepository.count());
    }

    @Test
    void duasTransacoesPostgresComReservasSobrepostasConfirmamSomenteUma()
            throws Exception {

        List<TransactionResult> resultados =
                executarDuasTransacoes(
                        () -> agendamentoService.agendar(
                                clienteA.getId(),
                                barbeiroA.getId(),
                                servico30.getId(),
                                DATA_TESTE.atTime(10, 0)
                        ),
                        () -> agendamentoService.agendar(
                                clienteB.getId(),
                                barbeiroA.getId(),
                                servico30.getId(),
                                DATA_TESTE.atTime(10, 0)
                        )
                );

        assertTransacoesIndependentes(resultados);

        assertEquals(
                1,
                resultados.stream()
                        .filter(TransactionResult::commit)
                        .count()
        );

        assertEquals(
                1,
                resultados.stream()
                        .filter(r -> !r.commit())
                        .count()
        );

        assertEquals(
                1,
                contagemReservas(barbeiroA, DATA_TESTE)
        );

        assertTrue(
                resultados.stream()
                        .filter(r -> !r.commit())
                        .allMatch(r ->
                                "ConflitoNegocioException".equals(r.erro()))
        );
    }

    @Test
    void duasTransacoesPostgresComHorariosCompativeisConfirmamAmbas()
            throws Exception {

        List<TransactionResult> resultados =
                executarDuasTransacoes(
                        () -> agendamentoService.agendar(
                                clienteA.getId(),
                                barbeiroA.getId(),
                                servico30.getId(),
                                DATA_TESTE.atTime(10, 0)
                        ),
                        () -> agendamentoService.agendar(
                                clienteB.getId(),
                                barbeiroA.getId(),
                                servico30.getId(),
                                DATA_TESTE.atTime(10, 30)
                        )
                );

        assertTransacoesIndependentes(resultados);

        assertEquals(
                2,
                resultados.stream()
                        .filter(TransactionResult::commit)
                        .count()
        );

        assertEquals(
                2,
                contagemReservas(barbeiroA, DATA_TESTE)
        );
    }

    @Test
    void duasTransacoesPostgresParaBarbeirosDiferentesConfirmamAmbas()
            throws Exception {

        List<TransactionResult> resultados =
                executarDuasTransacoes(
                        () -> agendamentoService.agendar(
                                clienteA.getId(),
                                barbeiroA.getId(),
                                servico30.getId(),
                                DATA_TESTE.atTime(10, 0)
                        ),
                        () -> agendamentoService.agendar(
                                clienteB.getId(),
                                barbeiroB.getId(),
                                servico30.getId(),
                                DATA_TESTE.atTime(10, 0)
                        )
                );

        assertTransacoesIndependentes(resultados);

        assertEquals(
                2,
                resultados.stream()
                        .filter(TransactionResult::commit)
                        .count()
        );

        assertEquals(
                1,
                contagemReservas(barbeiroA, DATA_TESTE)
        );

        assertEquals(
                1,
                contagemReservas(barbeiroB, DATA_TESTE)
        );
    }

    @Test
    void requisicoesHttpSimultaneasSobrepostasRetornamUmaCriacaoEUmConflito()
            throws Exception {

        LocalDateTime horario =
                DATA_TESTE.atTime(13, 0);

        CountDownLatch prontas =
                new CountDownLatch(2);

        CountDownLatch liberar =
                new CountDownLatch(1);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        try {
            CompletableFuture<HttpResult> primeira =
                    CompletableFuture.supplyAsync(
                            () -> requisitarDepoisDaBarreira(
                                    prontas,
                                    liberar,
                                    horario,
                                    "11900000501"
                            ),
                            executor
                    );

            CompletableFuture<HttpResult> segunda =
                    CompletableFuture.supplyAsync(
                            () -> requisitarDepoisDaBarreira(
                                    prontas,
                                    liberar,
                                    horario,
                                    "11900000502"
                            ),
                            executor
                    );

            assertTrue(prontas.await(10, TimeUnit.SECONDS));

            liberar.countDown();

            List<Integer> status = List.of(
                    primeira.get(30, TimeUnit.SECONDS).statusCode(),
                    segunda.get(30, TimeUnit.SECONDS).statusCode()
            );

            assertEquals(
                    1,
                    status.stream()
                            .filter(s -> s == 200)
                            .count(),
                    status.toString()
            );

            assertEquals(
                    1,
                    status.stream()
                            .filter(s -> s == 409)
                            .count(),
                    status.toString()
            );

            assertEquals(
                    1,
                    contagemReservas(barbeiroA, DATA_TESTE)
            );

        } finally {
            liberar.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void concorrenciaEntreReservaEBloqueioComLockComum()
            throws Exception {

        LocalDateTime inicio =
                DATA_TESTE.atTime(14, 0);

        BloqueioRequestDTO pedido = new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroA.getId(),
                ModalidadeBloqueio.HORARIO,
                LocalTime.of(14, 0),
                LocalTime.of(14, 30),
                null,
                "Bloqueio ficticio de integracao"
        );

        CountDownLatch reservaCriada =
                new CountDownLatch(1);

        CountDownLatch permitirCommitReserva =
                new CountDownLatch(1);

        CountDownLatch bloqueioTentando =
                new CountDownLatch(1);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        try {
            Future<?> reservaVencedora = executor.submit(
                    () -> new TransactionTemplate(transactionManager)
                            .execute(status -> {

                                agendamentoService.agendar(
                                        clienteA.getId(),
                                        barbeiroA.getId(),
                                        servico30.getId(),
                                        inicio
                                );

                                reservaCriada.countDown();

                                aguardar(permitirCommitReserva);

                                return null;
                            })
            );

            assertTrue(reservaCriada.await(10, TimeUnit.SECONDS));

            Future<?> bloqueioAguardando = executor.submit(() -> {
                bloqueioTentando.countDown();

                return new TransactionTemplate(transactionManager)
                        .execute(status ->
                                bloqueioService.criar(pedido)
                        );
            });

            assertTrue(bloqueioTentando.await(10, TimeUnit.SECONDS));

            assertTrue(
                    aguardarTransacaoEsperandoLock(),
                    "O bloqueio deve esperar pelo lock da reserva no PostgreSQL."
            );

            permitirCommitReserva.countDown();

            reservaVencedora.get(20, TimeUnit.SECONDS);

            BloqueioAdminResponseDTO criado =
                    (BloqueioAdminResponseDTO)
                            bloqueioAguardando.get(20, TimeUnit.SECONDS);

            assertEquals(
                    1,
                    criado.agendamentosAfetados().size()
            );

            assertEquals(
                    "AGENDADO",
                    buscarReserva(
                            barbeiroA.getId(),
                            inicio
                    ).getStatus()
            );

            assertEquals(
                    1,
                    contagemReservas(barbeiroA, DATA_TESTE)
            );

        } finally {
            permitirCommitReserva.countDown();
            executor.shutdownNow();
        }

        Agendamento reservaAnterior =
                buscarReserva(
                        barbeiroA.getId(),
                        inicio
                );

        reservaAnterior.setStatus("CANCELADO");

        agendamentoRepository.saveAndFlush(reservaAnterior);

        LocalDateTime inicioSegundoCenario =
                DATA_TESTE.atTime(15, 0);

        BloqueioRequestDTO pedidoSegundoCenario =
                new BloqueioRequestDTO(
                        DATA_TESTE,
                        barbeiroA.getId(),
                        ModalidadeBloqueio.HORARIO,
                        LocalTime.of(15, 0),
                        LocalTime.of(15, 30),
                        null,
                        "Bloqueio fictício do segundo cenário"
                );

        CountDownLatch bloqueioCriado =
                new CountDownLatch(1);

        CountDownLatch permitirCommitBloqueio =
                new CountDownLatch(1);

        CountDownLatch reservaTentando =
                new CountDownLatch(1);

        ExecutorService segundoExecutor =
                Executors.newFixedThreadPool(2);

        try {
            Future<?> bloqueioVencedor =
                    segundoExecutor.submit(
                            () -> new TransactionTemplate(transactionManager)
                                    .execute(status -> {

                                        bloqueioService.criar(
                                                pedidoSegundoCenario
                                        );

                                        bloqueioCriado.countDown();

                                        aguardar(permitirCommitBloqueio);

                                        return null;
                                    })
                    );

            assertTrue(
                    bloqueioCriado.await(10, TimeUnit.SECONDS)
            );

            Future<TransactionResult> reservaAguardando =
                    segundoExecutor.submit(() -> {
                        reservaTentando.countDown();

                        return executarTransacaoIndependente(() ->
                                agendamentoService.agendar(
                                        clienteB.getId(),
                                        barbeiroA.getId(),
                                        servico30.getId(),
                                        inicioSegundoCenario
                                )
                        );
                    });

            assertTrue(
                    reservaTentando.await(10, TimeUnit.SECONDS)
            );

            assertTrue(
                    aguardarTransacaoEsperandoLock(),
                    "A reserva deve esperar pelo lock do bloqueio no PostgreSQL."
            );

            permitirCommitBloqueio.countDown();

            bloqueioVencedor.get(20, TimeUnit.SECONDS);

            TransactionResult resultado =
                    reservaAguardando.get(20, TimeUnit.SECONDS);

            assertFalse(
                    resultado.commit(),
                    resultado.erro()
            );

            assertEquals(
                    0,
                    contagemReservas(barbeiroA, DATA_TESTE)
            );

        } finally {
            permitirCommitBloqueio.countDown();
            segundoExecutor.shutdownNow();
        }

        System.out.println(
                "Concorrencia real reserva/bloqueio: "
                        + "reserva-first manteve reserva e registrou afetado; "
                        + "bloqueio-first rejeitou reserva conflitante."
        );
    }

    @Test
    void concorrenciaEntreBloqueiosSobrepostosPermiteSomenteUmaCriacao()
            throws Exception {

        BloqueioRequestDTO primeira = new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroA.getId(),
                ModalidadeBloqueio.HORARIO,
                LocalTime.of(16, 0),
                LocalTime.of(17, 0),
                null,
                "Primeiro bloqueio fictício"
        );

        BloqueioRequestDTO sobreposta = new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroA.getId(),
                ModalidadeBloqueio.HORARIO,
                LocalTime.of(16, 30),
                LocalTime.of(17, 30),
                null,
                "Segundo bloqueio fictício"
        );

        CountDownLatch primeiraCriada =
                new CountDownLatch(1);

        CountDownLatch liberarCommit =
                new CountDownLatch(1);

        CountDownLatch segundaTentando =
                new CountDownLatch(1);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        try {
            Future<?> vencedora = executor.submit(
                    () -> new TransactionTemplate(transactionManager)
                            .execute(status -> {

                                bloqueioService.criar(primeira);

                                primeiraCriada.countDown();

                                aguardar(liberarCommit);

                                return null;
                            })
            );

            assertTrue(primeiraCriada.await(10, TimeUnit.SECONDS));

            Future<Boolean> perdedora = executor.submit(() -> {
                segundaTentando.countDown();

                try {
                    new TransactionTemplate(transactionManager)
                            .execute(status -> {
                                bloqueioService.criar(sobreposta);
                                return null;
                            });

                    return false;

                } catch (com.barbearia.agendamentos.exception.ConflitoNegocioException esperado) {
                    return true;
                }
            });

            assertTrue(segundaTentando.await(10, TimeUnit.SECONDS));

            assertTrue(
                    aguardarTransacaoEsperandoLock(),
                    "A segunda criação deve aguardar o lock "
                            + "do mesmo barbeiro no PostgreSQL."
            );

            liberarCommit.countDown();

            vencedora.get(20, TimeUnit.SECONDS);

            assertTrue(
                    perdedora.get(20, TimeUnit.SECONDS),
                    "A segunda criação deve reler o primeiro bloqueio "
                            + "e rejeitar a sobreposição."
            );

            assertEquals(
                    1,
                    bloqueioRepository.findByDataAndBarbeiroId(
                            DATA_TESTE,
                            barbeiroA.getId()
                    ).size()
            );

        } finally {
            liberarCommit.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void operacoesDeAgendaDeBarbeirosDiferentesNaoCompartilhamLock()
            throws Exception {

        BloqueioRequestDTO pedidoA = new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroA.getId(),
                ModalidadeBloqueio.HORARIO,
                LocalTime.of(17, 0),
                LocalTime.of(17, 30),
                null,
                "Bloqueio fictício barbeiro A"
        );

        BloqueioRequestDTO pedidoB = new BloqueioRequestDTO(
                DATA_TESTE,
                barbeiroB.getId(),
                ModalidadeBloqueio.HORARIO,
                LocalTime.of(17, 0),
                LocalTime.of(17, 30),
                null,
                "Bloqueio fictício barbeiro B"
        );

        CountDownLatch bloqueioAExecutado =
                new CountDownLatch(1);

        CountDownLatch liberarA =
                new CountDownLatch(1);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        try {
            Future<?> transacaoA = executor.submit(
                    () -> new TransactionTemplate(transactionManager)
                            .execute(status -> {

                                bloqueioService.criar(pedidoA);

                                bloqueioAExecutado.countDown();

                                aguardar(liberarA);

                                return null;
                            })
            );

            assertTrue(
                    bloqueioAExecutado.await(10, TimeUnit.SECONDS)
            );

            Future<BloqueioAdminResponseDTO> transacaoB =
                    executor.submit(
                            () -> new TransactionTemplate(transactionManager)
                                    .execute(status ->
                                            bloqueioService.criar(pedidoB)
                                    )
                    );

            BloqueioAdminResponseDTO criadoB =
                    transacaoB.get(5, TimeUnit.SECONDS);

            assertEquals(
                    barbeiroB.getId(),
                    criadoB.barbeiroId()
            );

            liberarA.countDown();

            transacaoA.get(20, TimeUnit.SECONDS);

            assertEquals(
                    1,
                    bloqueioRepository.findByDataAndBarbeiroId(
                            DATA_TESTE,
                            barbeiroA.getId()
                    ).size()
            );

            assertEquals(
                    1,
                    bloqueioRepository.findByDataAndBarbeiroId(
                            DATA_TESTE,
                            barbeiroB.getId()
                    ).size()
            );

        } finally {
            liberarA.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void reagendamentosCruzadosAdquiremLocksEmOrdemEstavelSemDeadlock()
            throws Exception {

        String usuarioAdmin =
                "admin-reagendamentos-cruzados";

        criarConta(
                usuarioAdmin,
                "ADMIN",
                null
        );

        LocalDateTime horarioAntigo =
                DATA_TESTE.atTime(14, 0);

        LocalDateTime horarioNovo =
                DATA_TESTE.atTime(15, 0);

        Agendamento reservaA = criarReservaDireta(
                clienteA,
                barbeiroA,
                servico30,
                horarioAntigo
        );

        Agendamento reservaB = criarReservaDireta(
                clienteB,
                barbeiroB,
                servico30,
                horarioAntigo
        );

        CountDownLatch prontas =
                new CountDownLatch(2);

        CountDownLatch iniciar =
                new CountDownLatch(1);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        try {
            Future<Agendamento> reagendarAParaB =
                    executor.submit(() -> {
                        prontas.countDown();

                        aguardar(iniciar);

                        return new TransactionTemplate(transactionManager)
                                .execute(status ->
                                        agendamentoService.reagendar(
                                                reservaA.getId(),
                                                barbeiroB.getId(),
                                                servico30.getId(),
                                                horarioNovo,
                                                usuarioAdmin
                                        )
                                );
                    });

            Future<Agendamento> reagendarBParaA =
                    executor.submit(() -> {
                        prontas.countDown();

                        aguardar(iniciar);

                        return new TransactionTemplate(transactionManager)
                                .execute(status ->
                                        agendamentoService.reagendar(
                                                reservaB.getId(),
                                                barbeiroA.getId(),
                                                servico30.getId(),
                                                horarioNovo,
                                                usuarioAdmin
                                        )
                                );
                    });

            assertTrue(prontas.await(10, TimeUnit.SECONDS));

            iniciar.countDown();

            Agendamento novoA =
                    reagendarAParaB.get(20, TimeUnit.SECONDS);

            Agendamento novoB =
                    reagendarBParaA.get(20, TimeUnit.SECONDS);

            assertEquals(
                    "CANCELADO",
                    agendamentoRepository.findById(reservaA.getId())
                            .orElseThrow()
                            .getStatus()
            );

            assertEquals(
                    "CANCELADO",
                    agendamentoRepository.findById(reservaB.getId())
                            .orElseThrow()
                            .getStatus()
            );

            assertEquals(
                    1,
                    contagemReservas(barbeiroA, DATA_TESTE)
            );

            assertEquals(
                    1,
                    contagemReservas(barbeiroB, DATA_TESTE)
            );

            assertEquals(horarioNovo, novoA.getDataHora());
            assertEquals(horarioNovo, novoB.getDataHora());

            assertEquals(30, novoA.getDuracaoMinutos());
            assertEquals(30, novoB.getDuracaoMinutos());

        } finally {
            iniciar.countDown();
            executor.shutdownNow();
        }
    }

    private boolean aguardarTransacaoEsperandoLock()
            throws Exception {

        long limite = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(8);

        while (System.nanoTime() < limite) {

            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement();
                 ResultSet resultado = statement.executeQuery(
                         "select count(*) "
                                 + "from pg_stat_activity "
                                 + "where datname = current_database() "
                                 + "and wait_event_type = 'Lock' "
                                 + "and pid <> pg_backend_pid()")) {

                if (resultado.next()
                        && resultado.getInt(1) > 0) {

                    return true;
                }
            }

            Thread.sleep(50);
        }

        return false;
    }

    @Test
    void concorrenciaEntreReservaERemocaoDeDisponibilidadeRegistraEstadoTransacionalReal()
            throws Exception {

        // A remoção deve fechar uma data excepcional, não o expediente semanal.
        LocalDate dataExcecao = DATA_TESTE.with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.SUNDAY));
        DiaDisponivel disponibilidade = diaDisponivelRepository.save(
                disponibilidade(dataExcecao, barbeiroA.getId(), null));

        criarConta(
                "admin-disponibilidade",
                "ADMIN",
                null
        );

        CountDownLatch disponibilidadeRemovida =
                new CountDownLatch(1);

        CountDownLatch permitirCommitRemocao =
                new CountDownLatch(1);

        CountDownLatch reservaTentando =
                new CountDownLatch(1);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        LocalDateTime inicio =
                dataExcecao.atTime(15, 0);

        try {
            Future<Boolean> transacaoRemocao =
                    executor.submit(
                            () -> new TransactionTemplate(transactionManager)
                                    .execute(status -> {

                                        boolean ativa =
                                                TransactionSynchronizationManager
                                                        .isActualTransactionActive();

                                        diaDisponivelService.deletar(
                                                disponibilidade.getId(),
                                                "admin-disponibilidade"
                                        );

                                        disponibilidadeRemovida.countDown();

                                        aguardar(permitirCommitRemocao);

                                        return ativa;
                                    })
                    );

            assertTrue(
                    disponibilidadeRemovida.await(
                            10,
                            TimeUnit.SECONDS
                    ),
                    "A remoção deveria alcançar o ponto de espera."
            );

            /*
             * A reserva precisa executar em outra thread.
             *
             * A remoção mantém o lock pessimista do barbeiro até o commit.
             * Se a reserva fosse executada nesta thread principal, ela
             * bloquearia aqui e impediria a liberação do commit da remoção.
             */
            Future<TransactionResult> transacaoReserva =
                    executor.submit(() -> {
                        reservaTentando.countDown();

                        return executarTransacaoIndependente(() ->
                                agendamentoService.agendar(
                                        clienteA.getId(),
                                        barbeiroA.getId(),
                                        servico30.getId(),
                                        inicio
                                )
                        );
                    });

            assertTrue(
                    reservaTentando.await(
                            10,
                            TimeUnit.SECONDS
                    ),
                    "A tentativa de reserva deveria ter sido iniciada."
            );

            assertTrue(
                    aguardarTransacaoEsperandoLock(),
                    "A reserva deveria aguardar o lock da remoção "
                            + "no PostgreSQL."
            );

            /*
             * A remoção confirma primeiro.
             * Depois disso, a reserva consegue adquirir o lock e
             * precisa revalidar a disponibilidade já removida.
             */
            permitirCommitRemocao.countDown();

            assertTrue(
                    transacaoRemocao.get(20, TimeUnit.SECONDS),
                    "A transação de remoção deveria confirmar."
            );

            TransactionResult reserva =
                    transacaoReserva.get(20, TimeUnit.SECONDS);

            assertTrue(
                    reserva.transacaoAtiva(),
                    "A reserva deveria executar dentro de uma transação ativa."
            );

            assertFalse(
                    reserva.commit(),
                    "A reserva não poderia confirmar após a remoção "
                            + "da disponibilidade."
            );

            assertEquals(
                    0,
                    contagemReservas(barbeiroA, dataExcecao),
                    "Não deveria existir reserva confirmada."
            );

            assertTrue(
                    diaDisponivelRepository.findByDataAndBarbeiroId(
                            dataExcecao,
                            barbeiroA.getId()
                    ).isEmpty(),
                    "A disponibilidade deveria permanecer removida."
            );

            System.out.println(
                    "Concorrência reserva/disponibilidade: "
                            + "remoção commit=true, "
                            + "reserva commit=false, "
                            + "linhas finais=0 reservas + "
                            + "0 disponibilidades; "
                            + "espera pelo lock confirmada no PostgreSQL."
            );

        } finally {
            permitirCommitRemocao.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void tokensReaisAplicamEscopoDeBarbeiroERespostasRespeitamDtos()
            throws Exception {

        Admin admin = criarConta(
                "admin-seguranca",
                "ADMIN",
                null
        );

        criarConta(
                "func-seguranca",
                "FUNCIONARIO",
                barbeiroA.getId()
        );

        criarReservaDireta(
                clienteA,
                barbeiroA,
                servico30,
                DATA_TESTE.atTime(9, 0)
        );

        criarReservaDireta(
                clienteB,
                barbeiroB,
                servico30,
                DATA_TESTE.atTime(9, 0)
        );

        String tokenAdmin = emitirToken(
                "admin-seguranca",
                "ADMIN",
                null
        );

        String tokenFuncionario = emitirToken(
                "func-seguranca",
                "FUNCIONARIO",
                barbeiroA.getId()
        );

        HttpResult barbeirosPublicos = requisitar(
                HttpMethod.GET,
                "/api/barbeiros",
                null,
                null
        );

        assertEquals(200, barbeirosPublicos.statusCode());

        JsonNode barbeiroPublico =
                json(barbeirosPublicos).get(0);

        assertFalse(barbeiroPublico.has("telefone"));
        assertFalse(barbeiroPublico.has("ativo"));

        HttpResult barbeiroAdmin = requisitar(
                HttpMethod.GET,
                "/api/barbeiros/" + barbeiroB.getId(),
                null,
                tokenAdmin
        );

        assertEquals(200, barbeiroAdmin.statusCode());

        assertTrue(json(barbeiroAdmin).has("telefone"));

        HttpResult barbeiroProprio = requisitar(
                HttpMethod.GET,
                "/api/barbeiros/" + barbeiroA.getId(),
                null,
                tokenFuncionario
        );

        assertEquals(200, barbeiroProprio.statusCode());

        assertFalse(json(barbeiroProprio).has("telefone"));

        assertEquals(
                403,
                requisitar(
                        HttpMethod.GET,
                        "/api/barbeiros/" + barbeiroB.getId(),
                        null,
                        tokenFuncionario
                ).statusCode()
        );

        assertEquals(
                403,
                requisitar(
                        HttpMethod.GET,
                        "/api/barbeiros/todos",
                        null,
                        tokenFuncionario
                ).statusCode()
        );

        HttpResult servicosPublicos = requisitar(
                HttpMethod.GET,
                "/api/servicos",
                null,
                null
        );

        assertEquals(200, servicosPublicos.statusCode());

        assertFalse(json(servicosPublicos).get(0).has("ativo"));

        assertEquals(
                200,
                requisitar(
                        HttpMethod.GET,
                        "/api/servicos/todos",
                        null,
                        tokenAdmin
                ).statusCode()
        );

        assertEquals(
                403,
                requisitar(
                        HttpMethod.GET,
                        "/api/servicos/todos",
                        null,
                        tokenFuncionario
                ).statusCode()
        );

        HttpResult disponibilidadePublica = requisitar(
                HttpMethod.GET,
                "/api/dias-disponiveis/barbeiro/"
                        + barbeiroA.getId(),
                null,
                null
        );

        assertEquals(200, disponibilidadePublica.statusCode());

        assertFalse(json(disponibilidadePublica).get(0).has("id"));
        assertFalse(json(disponibilidadePublica).get(0).has("motivo"));

        JsonNode listaAdmin = json(
                requisitar(
                        HttpMethod.GET,
                        "/api/agendamentos",
                        null,
                        tokenAdmin
                )
        );

        JsonNode listaFuncionario = json(
                requisitar(
                        HttpMethod.GET,
                        "/api/agendamentos",
                        null,
                        tokenFuncionario
                )
        );

        assertEquals(2, listaAdmin.size());
        assertEquals(1, listaFuncionario.size());

        assertTrue(
                listaAdmin.get(0)
                        .path("cliente")
                        .has("telefone")
        );

        assertFalse(listaAdmin.get(0).has("senha"));

        assertNotNull(admin.getId());
    }

    @Test
    void jwtEmitidoEInvalidadoAposDesativacaoEAlteracaoDePapel()
            throws Exception {

        Admin desativavel = criarConta(
                "admin-desativavel",
                "ADMIN",
                null
        );

        String tokenDesativavel = emitirToken(
                "admin-desativavel",
                "ADMIN",
                null
        );

        desativavel.setAtivo(false);

        adminRepository.saveAndFlush(desativavel);

        assertEquals(
                403,
                requisitar(
                        HttpMethod.GET,
                        "/api/admin",
                        null,
                        tokenDesativavel
                ).statusCode()
        );

        Admin alteravel = criarConta(
                "admin-alteravel",
                "ADMIN",
                null
        );

        String tokenAntigo = emitirToken(
                "admin-alteravel",
                "ADMIN",
                null
        );

        alteravel.setRole("FUNCIONARIO");
        alteravel.setBarbeiroId(barbeiroA.getId());

        adminRepository.saveAndFlush(alteravel);

        assertEquals(
                403,
                requisitar(
                        HttpMethod.GET,
                        "/api/admin",
                        null,
                        tokenAntigo
                ).statusCode()
        );
    }

    @Test
    void administradorVinculadoVeSomenteAgendaPropriaEManutencaoMantemAcessoGlobal() throws Exception {
        Agendamento propria = criarReservaDireta(clienteA, barbeiroA, servico45, DATA_TESTE.atTime(9, 0));
        Agendamento alheia = criarReservaDireta(clienteB, barbeiroB, servico30, DATA_TESTE.atTime(9, 0));
        String geral = emitirToken("qa-manutencao-global", "ADMIN", null);
        String vinculado = emitirToken("qa-admin-vinculado", "ADMIN", barbeiroA.getId());
        String outro = emitirToken("qa-outro-barbeiro", "FUNCIONARIO", barbeiroB.getId());
        HttpResult lista = requisitar(HttpMethod.GET, "/api/agendamentos", null, vinculado);
        assertEquals(200, lista.statusCode(), lista.body());
        assertEquals(1, json(lista).size());
        assertEquals(propria.getId().longValue(), json(lista).get(0).path("id").asLong());
        HttpResult listaOutro = requisitar(HttpMethod.GET, "/api/agendamentos", null, outro);
        assertEquals(200, listaOutro.statusCode());
        assertEquals(1, json(listaOutro).size());
        assertEquals(alheia.getId().longValue(), json(listaOutro).get(0).path("id").asLong());
        assertEquals(2, json(requisitar(HttpMethod.GET, "/api/agendamentos", null, geral)).size());
        assertEquals(403, requisitar(HttpMethod.GET, "/api/agendamentos/barbeiro/" + barbeiroB.getId(), null, vinculado).statusCode());
        assertEquals(403, requisitar(HttpMethod.GET, "/api/agendamentos/" + alheia.getId(), null, vinculado).statusCode());
        assertEquals(403, requisitar(HttpMethod.PATCH, "/api/agendamentos/" + alheia.getId() + "/cancelar", null, vinculado).statusCode());
        assertEquals(403, requisitar(HttpMethod.POST, "/api/agendamentos/" + alheia.getId() + "/reagendar",
                objectMapper.writeValueAsString(Map.of("barbeiroId", barbeiroA.getId(), "servicoId", servico45.getId(), "dataHora", DATA_TESTE.atTime(11, 0).toString())), vinculado).statusCode());
        assertEquals(403, requisitar(HttpMethod.GET, "/api/dias-disponiveis/gerenciar/barbeiro/" + barbeiroB.getId(), null, vinculado).statusCode());
        assertEquals(403, requisitar(HttpMethod.GET, "/api/servicos/todos", null, vinculado).statusCode());
        assertEquals(200, requisitar(HttpMethod.GET, "/api/servicos/meus", null, vinculado).statusCode());
        assertEquals("AGENDADO", agendamentoRepository.findById(alheia.getId()).orElseThrow().getStatus());
        Admin conta = adminRepository.findByUsuario("qa-manutencao-global").orElseThrow();
        conta.setBarbeiroId(barbeiroA.getId());
        adminRepository.saveAndFlush(conta);
        assertEquals(403, requisitar(HttpMethod.GET, "/api/agendamentos", null, geral).statusCode());
    }

    @Test
    void recuperacaoDeContaECriacaoDeAdminComAutorizacaoReal() throws Exception {
        String token = emitirToken("admin-conta", "ADMIN", null);
        String staff = emitirToken("staff-conta", "FUNCIONARIO", barbeiroA.getId());
        String senhaNova = "senha-ficticia-nova-conta";
        String bodyNovaConta = objectMapper.writeValueAsString(Map.of(
                "nome", "Manutenção QA", "usuario", "manutencao-qa",
                "senha", senhaNova, "senhaAtual", SENHA_TESTE));
        assertEquals(403, requisitar(HttpMethod.POST, "/api/auth/conta/administradores", bodyNovaConta, null).statusCode());
        assertEquals(403, requisitar(HttpMethod.POST, "/api/auth/conta/administradores", bodyNovaConta, staff).statusCode());
        assertEquals(200, requisitar(HttpMethod.POST, "/api/auth/conta/administradores", bodyNovaConta, token).statusCode());
        HttpResult loginNovo = requisitar(HttpMethod.POST, "/api/auth/login",
                objectMapper.writeValueAsString(Map.of("usuario", "manutencao-qa", "senha", senhaNova)), null);
        assertEquals(200, loginNovo.statusCode());
        String tokenNovo = json(loginNovo).path("token").asText();
        assertEquals(200, requisitar(HttpMethod.GET, "/api/admin", null, tokenNovo).statusCode());
        Long idOriginal = adminRepository.findByUsuario("admin-conta").orElseThrow().getId();
        assertEquals(403, requisitar(HttpMethod.DELETE, "/api/admin/" + idOriginal, null, tokenNovo).statusCode());

        String gerar = objectMapper.writeValueAsString(Map.of("senhaAtual", SENHA_TESTE));
        assertEquals(403, requisitar(HttpMethod.POST, "/api/auth/conta/recuperacao", gerar, null).statusCode());
        HttpResult gerado = requisitar(HttpMethod.POST, "/api/auth/conta/recuperacao", gerar, token);
        assertEquals(200, gerado.statusCode());
        String codigo = json(gerado).path("codigo").asText();
        assertEquals(43, codigo.length());
        String recuperar = objectMapper.writeValueAsString(Map.of("usuario", "admin-conta", "codigo", codigo, "novaSenha", senhaNova));
        // Duas requisições reais: o lock e o consumo devem permitir apenas uma.
        var executor = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch inicio = new CountDownLatch(1);
            Future<Integer> primeira = executor.submit(() -> { inicio.await(); return requisitar(HttpMethod.POST, "/api/auth/recuperar-senha", recuperar, null).statusCode(); });
            Future<Integer> segunda = executor.submit(() -> { inicio.await(); return requisitar(HttpMethod.POST, "/api/auth/recuperar-senha", recuperar, null).statusCode(); });
            inicio.countDown();
            List<Integer> status = new ArrayList<>(List.of(primeira.get(20, TimeUnit.SECONDS), segunda.get(20, TimeUnit.SECONDS)));
            status.sort(Integer::compareTo);
            assertEquals(List.of(204, 400), status);
        } finally {
            executor.shutdownNow();
        }
        assertEquals(403, requisitar(HttpMethod.GET, "/api/admin", null, token).statusCode());
        assertEquals(401, requisitar(HttpMethod.POST, "/api/auth/login", objectMapper.writeValueAsString(Map.of("usuario", "admin-conta", "senha", SENHA_TESTE)), null).statusCode());
        HttpResult loginRecuperado = requisitar(HttpMethod.POST, "/api/auth/login", objectMapper.writeValueAsString(Map.of("usuario", "admin-conta", "senha", senhaNova)), null);
        assertEquals(200, loginRecuperado.statusCode());
        String tokenRecuperado = json(loginRecuperado).path("token").asText();
        assertEquals(204, requisitar(HttpMethod.POST, "/api/auth/conta/senha",
                objectMapper.writeValueAsString(Map.of("senhaAtual", senhaNova, "novaSenha", SENHA_TESTE)), tokenRecuperado).statusCode());
        assertEquals(403, requisitar(HttpMethod.GET, "/api/admin", null, tokenRecuperado).statusCode());
        assertEquals(200, requisitar(HttpMethod.GET, "/api/admin", null, tokenNovo).statusCode());
    }

    private void confirmarIdentidadeDaConexao()
            throws Exception {

        assertEquals(
                URL_TESTE,
                environment.getProperty("spring.datasource.url")
        );

        String diretorioEsperado = Path.of(
                        System.getenv("ALQUIMISTA_TEST_DB_DIR"))
                .toAbsolutePath()
                .normalize()
                .toString()
                .replace('\\', '/');

        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "select current_database(), inet_server_port(), "
                             + "current_setting('data_directory'), version()")) {

            assertTrue(result.next());

            assertEquals(
                    "alquimista_test",
                    result.getString(1)
            );

            assertEquals(
                    55439,
                    result.getInt(2)
            );

            assertEquals(
                    diretorioEsperado.toLowerCase(),
                    result.getString(3)
                            .replace('\\', '/')
                            .toLowerCase()
            );

            assertTrue(
                    result.getString(4).contains("17.9")
            );
        }
    }

    private void limparDadosDaBaseTemporaria() {
        afetadosRepository.deleteAllInBatch();
        agendamentoRepository.deleteAllInBatch();
        bloqueioRepository.deleteAllInBatch();
        diaDisponivelRepository.deleteAllInBatch();
        adminRepository.deleteAllInBatch();
        clienteRepository.deleteAllInBatch();
        servicoRepository.deleteAllInBatch();
        barbeiroRepository.deleteAllInBatch();
    }

    private List<TransactionResult> executarDuasTransacoes(
            Supplier<Agendamento> primeira,
            Supplier<Agendamento> segunda
    ) throws Exception {

        CountDownLatch prontas =
                new CountDownLatch(2);

        CountDownLatch liberar =
                new CountDownLatch(1);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        try {
            Future<TransactionResult> f1 =
                    executor.submit(
                            () -> executarTransacaoComBarreira(
                                    primeira,
                                    prontas,
                                    liberar
                            )
                    );

            Future<TransactionResult> f2 =
                    executor.submit(
                            () -> executarTransacaoComBarreira(
                                    segunda,
                                    prontas,
                                    liberar
                            )
                    );

            assertTrue(
                    prontas.await(10, TimeUnit.SECONDS),
                    "As duas transações precisam iniciar."
            );

            liberar.countDown();

            return List.of(
                    f1.get(30, TimeUnit.SECONDS),
                    f2.get(30, TimeUnit.SECONDS)
            );

        } finally {
            liberar.countDown();
            executor.shutdownNow();
        }
    }

    private TransactionResult executarTransacaoComBarreira(
            Supplier<Agendamento> reserva,
            CountDownLatch prontas,
            CountDownLatch liberar
    ) {

        return new TransactionTemplate(transactionManager)
                .execute(status -> {

                    boolean ativa =
                            TransactionSynchronizationManager
                                    .isActualTransactionActive();

                    prontas.countDown();

                    aguardar(liberar);

                    try {
                        Agendamento salvo = reserva.get();

                        return new TransactionResult(
                                ativa,
                                true,
                                salvo.getId(),
                                null
                        );

                    } catch (RuntimeException falha) {
                        status.setRollbackOnly();

                        return new TransactionResult(
                                ativa,
                                false,
                                null,
                                falha.getClass().getSimpleName()
                        );
                    }
                });
    }

    private TransactionResult executarTransacaoIndependente(
            Supplier<Agendamento> reserva
    ) {

        return new TransactionTemplate(transactionManager)
                .execute(status -> {

                    boolean ativa =
                            TransactionSynchronizationManager
                                    .isActualTransactionActive();

                    try {
                        Agendamento salvo = reserva.get();

                        return new TransactionResult(
                                ativa,
                                true,
                                salvo.getId(),
                                null
                        );

                    } catch (RuntimeException falha) {
                        status.setRollbackOnly();

                        return new TransactionResult(
                                ativa,
                                false,
                                null,
                                falha.getClass().getSimpleName()
                        );
                    }
                });
    }

    private void assertTransacoesIndependentes(
            List<TransactionResult> resultados
    ) {

        assertEquals(2, resultados.size());

        assertTrue(
                resultados.stream()
                        .allMatch(TransactionResult::transacaoAtiva)
        );
    }

    private HttpResult requisitarDepoisDaBarreira(
            CountDownLatch prontas,
            CountDownLatch liberar,
            LocalDateTime horario,
            String telefone
    ) {

        prontas.countDown();

        aguardar(liberar);

        return criarReserva(
                barbeiroA.getId(),
                servico30.getId(),
                horario,
                telefone
        );
    }

    private HttpResult criarReserva(
            Long barbeiroId,
            Long servicoId,
            LocalDateTime horario,
            String telefone
    ) {

        try {
            String body = objectMapper.writeValueAsString(
                    Map.of(
                            "nomeCliente",
                            "Cliente Fictício API",
                            "telefoneCliente",
                            telefone,
                            "barbeiroId",
                            barbeiroId,
                            "servicoId",
                            servicoId,
                            "dataHora",
                            horario.toString()
                    )
            );

            return requisitar(
                    HttpMethod.POST,
                    "/api/agendamentos",
                    body,
                    null
            );

        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private HttpResult requisitar(
            HttpMethod metodo,
            String caminho,
            String body,
            String token
    ) {

        HttpRequest.Builder builder =
                HttpRequest.newBuilder()
                        .uri(
                                URI.create(
                                        "http://127.0.0.1:"
                                                + porta
                                                + caminho
                                )
                        );

        if (body != null) {
            builder.header(
                    "Content-Type",
                    "application/json"
            );
        }

        if (token != null) {
            builder.header(
                    "Authorization",
                    "Bearer " + token
            );
        }

        builder.method(
                metodo.name(),
                body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body)
        );

        try {
            HttpResponse<String> response = http.send(
                    builder.build(),
                    HttpResponse.BodyHandlers.ofString()
            );

            return new HttpResult(
                    response.statusCode(),
                    response.body()
            );

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Falha ao chamar a API de teste.",
                    e
            );
        }
    }

    private String emitirToken(
            String usuario,
            String role,
            Long barbeiroId
    ) throws Exception {

        Admin admin = adminRepository.findByUsuario(usuario)
                .orElseGet(() ->
                        criarConta(
                                usuario,
                                role,
                                barbeiroId
                        )
                );

        assertTrue(admin.getAtivo());

        HttpResult resposta = requisitar(
                HttpMethod.POST,
                "/api/auth/login",
                objectMapper.writeValueAsString(
                        Map.of(
                                "usuario",
                                usuario,
                                "senha",
                                SENHA_TESTE
                        )
                ),
                null
        );

        assertEquals(
                200,
                resposta.statusCode(),
                resposta.body()
        );

        String token = json(resposta)
                .path("token")
                .asText();

        assertFalse(token.isBlank());

        return token;
    }

    private Admin criarConta(
            String usuario,
            String role,
            Long barbeiroId
    ) {

        Admin admin = new Admin();

        admin.setNome(
                "Conta Fictícia " + usuario
        );

        admin.setUsuario(usuario);

        admin.setSenha(
                passwordEncoder.encode(SENHA_TESTE)
        );

        admin.setRole(role);
        admin.setAtivo(true);
        admin.setBarbeiroId(barbeiroId);

        return adminRepository.saveAndFlush(admin);
    }

    private Agendamento criarReservaDireta(
            Cliente cliente,
            Barbeiro barbeiro,
            Servico servico,
            LocalDateTime inicio
    ) {

        Agendamento agendamento = new Agendamento();

        agendamento.setCliente(cliente);
        agendamento.setBarbeiro(barbeiro);
        agendamento.setServico(servico);

        // Snapshot da duração vigente no momento da criação da reserva.
        agendamento.setDuracaoMinutos(
                servico.getDuracaoMinutos()
        );

        agendamento.setDataHora(inicio);
        agendamento.setStatus("AGENDADO");

        return agendamentoRepository.saveAndFlush(agendamento);
    }

    private Agendamento buscarReserva(
            Long barbeiroId,
            LocalDateTime inicio
    ) {

        return agendamentoRepository
                .findByBarbeiroIdAndDataHoraBetweenAndStatusNot(
                        barbeiroId,
                        inicio.minusSeconds(1),
                        inicio.plusSeconds(1),
                        "CANCELADO"
                )
                .stream()
                .findFirst()
                .orElseThrow();
    }

    private List<LocalTime> horariosDisponiveis(
            Barbeiro barbeiro,
            Servico servico
    ) throws Exception {

        return horariosDisponiveisNaData(
                barbeiro,
                servico,
                DATA_TESTE
        );
    }

    private List<LocalTime> horariosDisponiveisNaData(
            Barbeiro barbeiro,
            Servico servico,
            LocalDate data
    ) throws Exception {

        String caminho =
                "/api/agendamentos/disponiveis?data=" + data
                        + "&barbeiroId=" + barbeiro.getId()
                        + "&servicoId=" + servico.getId();

        HttpResult resposta = requisitar(
                HttpMethod.GET,
                caminho,
                null,
                null
        );

        assertEquals(
                200,
                resposta.statusCode(),
                resposta.body()
        );

        List<LocalTime> horarios =
                new ArrayList<>();

        for (JsonNode horario : json(resposta)) {
            horarios.add(
                    LocalTime.parse(horario.asText())
            );
        }

        return horarios;
    }

    private long contagemReservas(
            Barbeiro barbeiro,
            LocalDate data
    ) {

        return agendamentoRepository
                .findByBarbeiroIdAndDataHoraGreaterThanEqualAndDataHoraLessThanAndStatusNot(
                        barbeiro.getId(),
                        data.atStartOfDay(),
                        data.plusDays(1).atStartOfDay(),
                        "CANCELADO"
                )
                .size();
    }

    private JsonNode json(
            HttpResult resposta
    ) throws Exception {

        assertNotNull(resposta.body());

        return objectMapper.readTree(resposta.body());
    }

    private Barbeiro barbeiro(
            String nome,
            String telefone
    ) {

        Barbeiro barbeiro = new Barbeiro();

        barbeiro.setNome(nome);
        barbeiro.setTelefone(telefone);
        barbeiro.setAtivo(true);

        return barbeiro;
    }

    private Servico servico(
            String nome,
            int duracao
    ) {

        Servico servico = new Servico();

        servico.setNome(nome);
        servico.setPreco(new BigDecimal("35.00"));
        servico.setDuracaoMinutos(duracao);
        servico.setAtivo(true);

        return servico;
    }

    private Cliente cliente(
            String nome,
            String telefone
    ) {

        Cliente cliente = new Cliente();

        cliente.setNome(nome);
        cliente.setTelefone(telefone);

        return cliente;
    }

    private DiaDisponivel disponibilidade(
            LocalDate data,
            Long barbeiroId,
            LocalTime horario
    ) {

        DiaDisponivel dia = new DiaDisponivel();

        dia.setData(data);
        dia.setBarbeiroId(barbeiroId);
        dia.setHorario(horario);
        dia.setMotivo("Fixture fictícia de teste");

        return dia;
    }

    private void aguardar(
            CountDownLatch latch
    ) {

        try {
            if (!latch.await(20, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Timeout na sincronização do teste concorrente."
                );
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "Thread de teste interrompida.",
                    e
            );
        }
    }

    private record TransactionResult(
            boolean transacaoAtiva,
            boolean commit,
            Long agendamentoId,
            String erro
    ) { }

    private record HttpResult(
            int statusCode,
            String body
    ) { }
}