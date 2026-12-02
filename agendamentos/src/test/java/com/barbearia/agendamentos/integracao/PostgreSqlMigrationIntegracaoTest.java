
package com.barbearia.agendamentos.integracao;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(
        named = "ALQUIMISTA_TEST_DB_URL",
        matches = "jdbc:postgresql://127\\.0\\.0\\.1:55439/alquimista_test"
)
class PostgreSqlMigrationIntegracaoTest {

    private static final String URL_TESTE =
            "jdbc:postgresql://127.0.0.1:55439/alquimista_test";

    private static final String USUARIO_BANCO_TESTE = "postgres";

    private static final String SENHA_BANCO_TESTE = "";

    @Test
    void executaCadeiaCompletaDeMigrationsEmSchemaIsolado()
            throws Exception {

        validarAmbiente();

        Path diretorioMigrations = localizarDiretorioMigrations();

        String schema = "migration_it_"
                + UUID.randomUUID().toString().replace("-", "");

        boolean schemaCriado = false;

        try {
            try (Connection connection = DriverManager.getConnection(
                    URL_TESTE,
                    USUARIO_BANCO_TESTE,
                    SENHA_BANCO_TESTE
            );
                 Statement statement = connection.createStatement()) {

                confirmarIdentidadeDoBanco(connection);

                statement.execute("CREATE SCHEMA " + schema);

                schemaCriado = true;
            }

            Flyway flywayV1 = criarFlyway(
                    schema,
                    diretorioMigrations,
                    "1"
            );

            executarMigrationEsperada(flywayV1, 1);

            inserirDadosLegados(schema);

            Flyway flywayV2 = criarFlyway(
                    schema,
                    diretorioMigrations,
                    "2"
            );

            executarMigrationEsperada(flywayV2, 1);

            validarDuracaoAgendamentos(schema);

            Flyway flywayV45 = criarFlyway(
                    schema,
                    diretorioMigrations,
                    "4.5"
            );

            executarMigrationEsperada(flywayV45, 1);

            validarEstruturaFinal(schema);

            validarBloqueiosLegados(schema);

            validarHistoricoFlyway(schema);

        } finally {

            if (schemaCriado) {

                try (Connection connection = DriverManager.getConnection(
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
    }

    private static void validarAmbiente() {

        String urlMarcada = System.getenv("ALQUIMISTA_TEST_DB_URL");

        String urlDaAplicacao = System.getenv("DB_URL");

        String diretorioTeste = System.getenv("ALQUIMISTA_TEST_DB_DIR");

        assertEquals(
                URL_TESTE,
                urlMarcada,
                "ALQUIMISTA_TEST_DB_URL deve apontar exclusivamente para o banco temporário."
        );

        assertEquals(
                URL_TESTE,
                urlDaAplicacao,
                "DB_URL deve apontar exclusivamente para o banco temporário."
        );

        assertNotNull(
                diretorioTeste,
                "ALQUIMISTA_TEST_DB_DIR deve identificar o cluster temporário."
        );

        assertFalse(
                diretorioTeste.isBlank(),
                "ALQUIMISTA_TEST_DB_DIR não pode estar vazio."
        );

        Path temporario = Path.of(
                        System.getProperty("java.io.tmpdir"))
                .toAbsolutePath()
                .normalize();

        Path diretorio = Path.of(diretorioTeste)
                .toAbsolutePath()
                .normalize();

        assertTrue(
                diretorio.startsWith(temporario),
                "O cluster PostgreSQL precisa estar dentro do diretório TEMP."
        );

        assertNotNull(diretorio.getFileName());

        assertTrue(
                diretorio.getFileName()
                        .toString()
                        .startsWith("alquimista-"),
                "O diretório do cluster precisa ter prefixo alquimista-."
        );
    }

    private static void confirmarIdentidadeDoBanco(
            Connection connection
    ) throws Exception {

        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT current_database(), inet_server_port(), "
                             + "current_setting('data_directory'), version()"
             )) {

            assertTrue(result.next());

            assertEquals(
                    "alquimista_test",
                    result.getString(1)
            );

            assertEquals(
                    55439,
                    result.getInt(2)
            );

            String diretorioEsperado = Path.of(
                            System.getenv("ALQUIMISTA_TEST_DB_DIR"))
                    .toAbsolutePath()
                    .normalize()
                    .toString()
                    .replace('\\', '/');

            assertEquals(
                    diretorioEsperado.toLowerCase(),
                    result.getString(3)
                            .replace('\\', '/')
                            .toLowerCase()
            );

            assertTrue(
                    result.getString(4).contains("17.9"),
                    "O teste foi preparado para o PostgreSQL 17.9."
            );
        }
    }

    private static Path localizarDiretorioMigrations() {

        Path diretorioAtual = Path.of(
                        System.getProperty("user.dir"))
                .toAbsolutePath()
                .normalize();

        List<Path> candidatos = List.of(
                diretorioAtual.resolve("docs/migrations-proposta"),

                diretorioAtual.resolve(
                        "../docs/migrations-proposta"
                ).normalize(),

                diretorioAtual.resolve(
                        "../../docs/migrations-proposta"
                ).normalize()
        );

        for (Path candidato : candidatos) {

            if (Files.isRegularFile(
                    candidato.resolve("V1__estrutura_inicial.sql"))

                    && Files.isRegularFile(
                    candidato.resolve(
                            "V2__adiciona_duracao_agendamentos.sql"))

                    && Files.isRegularFile(
                    candidato.resolve(
                            "V4_5__bloqueios_intervalo_e_afetados.sql"))) {

                return candidato.toAbsolutePath().normalize();
            }
        }

        throw new IllegalStateException(
                "Não foi possível localizar os três arquivos em "
                        + "docs/migrations-proposta. Diretório de execução: "
                        + diretorioAtual
        );
    }

    private static Flyway criarFlyway(
            String schema,
            Path diretorioMigrations,
            String versaoAlvo
    ) {

        String caminhoMigrations = diretorioMigrations
                .toAbsolutePath()
                .normalize()
                .toString()
                .replace('\\', '/');

        return Flyway.configure()

                .dataSource(
                        URL_TESTE,
                        USUARIO_BANCO_TESTE,
                        SENHA_BANCO_TESTE
                )

                .schemas(schema)

                .defaultSchema(schema)

                .createSchemas(false)

                .locations("filesystem:" + caminhoMigrations)

                .target(versaoAlvo)

                .load();
    }

    private static void executarMigrationEsperada(
            Flyway flyway,
            int quantidadeEsperada
    ) {

        MigrateResult resultado = flyway.migrate();

        assertTrue(
                resultado.success,
                "O Flyway informou que a execução da migration falhou."
        );

        assertEquals(
                quantidadeEsperada,
                resultado.migrationsExecuted,
                "Quantidade inesperada de migrations executadas."
        );
    }

    private static void inserirDadosLegados(
            String schema
    ) throws Exception {

        try (Connection connection = DriverManager.getConnection(
                URL_TESTE,
                USUARIO_BANCO_TESTE,
                SENHA_BANCO_TESTE
        )) {

            long barbeiroId = inserirEObterId(
                    connection,

                    "INSERT INTO " + schema
                            + ".barbeiros (nome, telefone) "
                            + "VALUES (?, ?) RETURNING id",

                    "Barbeiro legado",
                    "86999990001"
            );

            long clienteId = inserirEObterId(
                    connection,

                    "INSERT INTO " + schema
                            + ".clientes (nome, telefone) "
                            + "VALUES (?, ?) RETURNING id",

                    "Cliente legado",
                    "86999990002"
            );

            long servicoId = inserirEObterId(
                    connection,

                    "INSERT INTO " + schema
                            + ".servicos (nome, preco, duracao_minutos) "
                            + "VALUES (?, 50.00, 45) RETURNING id",

                    "Serviço legado"
            );

            try (PreparedStatement statement =
                         connection.prepareStatement(
                                 "INSERT INTO " + schema
                                         + ".agendamentos "
                                         + "(cliente_id, barbeiro_id, "
                                         + "servico_id, data_hora) "
                                         + "VALUES (?, ?, ?, "
                                         + "TIMESTAMP '2030-02-03 09:30:00')"
                         )) {

                statement.setLong(1, clienteId);

                statement.setLong(2, barbeiroId);

                statement.setLong(3, servicoId);

                assertEquals(1, statement.executeUpdate());
            }

            try (PreparedStatement statement =
                         connection.prepareStatement(
                                 "INSERT INTO " + schema
                                         + ".bloqueios "
                                         + "(data, horario, barbeiro_id, motivo) "
                                         + "VALUES "
                                         + "(DATE '2030-02-03', "
                                         + "TIME '09:30', ?, "
                                         + "'legado específico'), "
                                         + "(DATE '2030-02-03', "
                                         + "NULL, NULL, "
                                         + "'legado dia inteiro')"
                         )) {

                statement.setLong(1, barbeiroId);

                assertEquals(2, statement.executeUpdate());
            }
        }
    }

    private static long inserirEObterId(
            Connection connection,
            String sql,
            String... valores
    ) throws Exception {

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            for (int i = 0; i < valores.length; i++) {

                statement.setString(
                        i + 1,
                        valores[i]
                );
            }

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                return result.getLong(1);
            }
        }
    }

    private static void validarDuracaoAgendamentos(
            String schema
    ) throws Exception {

        try (Connection connection = DriverManager.getConnection(
                URL_TESTE,
                USUARIO_BANCO_TESTE,
                SENHA_BANCO_TESTE
        );
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT a.duracao_minutos, s.duracao_minutos "
                             + "FROM " + schema + ".agendamentos a "
                             + "JOIN " + schema + ".servicos s "
                             + "ON s.id = a.servico_id"
             )) {

            assertTrue(result.next());

            assertEquals(
                    30,
                    result.getInt(1),
                    "Agendamentos históricos devem receber duração fixa de 30 minutos."
            );

            assertEquals(
                    45,
                    result.getInt(2),
                    "A duração cadastrada do serviço não pode ser alterada."
            );

            assertFalse(result.next());
        }
    }

    private static void validarEstruturaFinal(
            String schema
    ) throws Exception {

        try (Connection connection = DriverManager.getConnection(
                URL_TESTE,
                USUARIO_BANCO_TESTE,
                SENHA_BANCO_TESTE
        )) {

            List<String> tabelasEsperadas = List.of(
                    "admins",
                    "agendamentos",
                    "barbeiros",
                    "bloqueios",
                    "clientes",
                    "dias_disponiveis",
                    "servicos",
                    "bloqueio_agendamentos"
            );

            for (String tabela : tabelasEsperadas) {

                try (PreparedStatement statement =
                             connection.prepareStatement(
                                     "SELECT COUNT(*) "
                                             + "FROM information_schema.tables "
                                             + "WHERE table_schema = ? "
                                             + "AND table_name = ?"
                             )) {

                    statement.setString(1, schema);

                    statement.setString(2, tabela);

                    try (ResultSet result = statement.executeQuery()) {

                        assertTrue(result.next());

                        assertEquals(
                                1,
                                result.getInt(1),
                                "Tabela ausente: " + tabela
                        );
                    }
                }
            }

            validarQuantidadeSequences(connection, schema);

            validarColuna(connection, schema, "agendamentos",
                    "duracao_minutos");

            validarColuna(connection, schema, "bloqueios",
                    "fim_horario");

            validarColuna(connection, schema, "bloqueios",
                    "modalidade");

            validarColuna(connection, schema, "bloqueios",
                    "turno");

            validarIndice(
                    connection,
                    schema,
                    "ix_bloqueios_data_barbeiro"
            );

            assertEquals(
                    1,
                    contarConstraint(
                            connection,
                            schema,
                            "uk_bloqueio_agendamento",
                            "u"
                    )
            );

            assertEquals(
                    2,
                    contarConstraintsPrefixo(
                            connection,
                            schema,
                            "fk_bloqueio_agendamentos_",
                            "f"
                    )
            );
        }
    }

    private static void validarQuantidadeSequences(
            Connection connection,
            String schema
    ) throws Exception {

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             "SELECT COUNT(*) "
                                     + "FROM pg_class c "
                                     + "JOIN pg_namespace n "
                                     + "ON n.oid = c.relnamespace "
                                     + "WHERE n.nspname = ? "
                                     + "AND c.relkind = 'S'"
                     )) {

            statement.setString(1, schema);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                assertEquals(
                        8,
                        result.getInt(1),
                        "Esperadas sete sequences iniciais "
                                + "e uma de bloqueio_agendamentos."
                );
            }
        }
    }

    private static void validarColuna(
            Connection connection,
            String schema,
            String tabela,
            String coluna
    ) throws Exception {

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             "SELECT COUNT(*) "
                                     + "FROM information_schema.columns "
                                     + "WHERE table_schema = ? "
                                     + "AND table_name = ? "
                                     + "AND column_name = ?"
                     )) {

            statement.setString(1, schema);

            statement.setString(2, tabela);

            statement.setString(3, coluna);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                assertEquals(
                        1,
                        result.getInt(1),
                        "Coluna ausente: " + tabela + "." + coluna
                );
            }
        }
    }

    private static void validarIndice(
            Connection connection,
            String schema,
            String indice
    ) throws Exception {

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             "SELECT COUNT(*) "
                                     + "FROM pg_indexes "
                                     + "WHERE schemaname = ? "
                                     + "AND indexname = ?"
                     )) {

            statement.setString(1, schema);

            statement.setString(2, indice);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                assertEquals(
                        1,
                        result.getInt(1),
                        "Índice ausente: " + indice
                );
            }
        }
    }

    private static int contarConstraint(
            Connection connection,
            String schema,
            String nome,
            String tipo
    ) throws Exception {

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             "SELECT COUNT(*) FROM pg_constraint c "
                                     + "JOIN pg_namespace n "
                                     + "ON n.oid = c.connamespace "
                                     + "WHERE n.nspname = ? "
                                     + "AND c.conname = ? "
                                     + "AND c.contype = ?"
                     )) {

            statement.setString(1, schema);

            statement.setString(2, nome);

            statement.setString(3, tipo);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                return result.getInt(1);
            }
        }
    }

    private static int contarConstraintsPrefixo(
            Connection connection,
            String schema,
            String prefixo,
            String tipo
    ) throws Exception {

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             "SELECT COUNT(*) FROM pg_constraint c "
                                     + "JOIN pg_namespace n "
                                     + "ON n.oid = c.connamespace "
                                     + "WHERE n.nspname = ? "
                                     + "AND c.conname LIKE ? "
                                     + "AND c.contype = ?"
                     )) {

            statement.setString(1, schema);

            statement.setString(2, prefixo + "%");

            statement.setString(3, tipo);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                return result.getInt(1);
            }
        }
    }

    private static void validarBloqueiosLegados(
            String schema
    ) throws Exception {

        try (Connection connection = DriverManager.getConnection(
                URL_TESTE,
                USUARIO_BANCO_TESTE,
                SENHA_BANCO_TESTE
        );
             PreparedStatement statement =
                     connection.prepareStatement(
                             "SELECT horario, fim_horario, "
                                     + "modalidade, barbeiro_id "
                                     + "FROM " + schema
                                     + ".bloqueios ORDER BY id"
                     );
             ResultSet result = statement.executeQuery()) {

            assertTrue(result.next());

            assertEquals(
                    "09:30:00",
                    result.getTime("horario").toString()
            );

            assertEquals(
                    "10:00:00",
                    result.getTime("fim_horario").toString()
            );

            assertEquals(
                    "HORARIO",
                    result.getString("modalidade")
            );

            assertNotNull(
                    result.getObject("barbeiro_id")
            );

            assertTrue(result.next());

            assertNull(result.getTime("horario"));

            assertNull(result.getTime("fim_horario"));

            assertEquals(
                    "DIA_INTEIRO",
                    result.getString("modalidade")
            );

            assertNull(
                    result.getObject("barbeiro_id")
            );

            assertFalse(result.next());
        }
    }

    private static void validarHistoricoFlyway(
            String schema
    ) throws Exception {

        try (Connection connection = DriverManager.getConnection(
                URL_TESTE,
                USUARIO_BANCO_TESTE,
                SENHA_BANCO_TESTE
        );
             PreparedStatement statement =
                     connection.prepareStatement(
                             "SELECT version, success "
                                     + "FROM " + schema
                                     + ".flyway_schema_history "
                                     + "WHERE version IS NOT NULL "
                                     + "ORDER BY installed_rank"
                     );
             ResultSet result = statement.executeQuery()) {

            List<String> versoes = new ArrayList<>();

            while (result.next()) {

                assertTrue(
                        result.getBoolean("success"),
                        "Migration registrada como malsucedida: "
                                + result.getString("version")
                );

                versoes.add(
                        result.getString("version")
                );
            }

            assertEquals(
                    List.of("1", "2", "4.5"),
                    versoes,
                    "O histórico deve registrar V1, V2 e V4.5, nessa ordem."
            );
        }
    }
}
