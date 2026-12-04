package br.edu.ifrs.vianto.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import br.edu.ifrs.vianto.model.Motorista;
import br.edu.ifrs.vianto.model.StatusViagem;
import br.edu.ifrs.vianto.model.Veiculo;
import br.edu.ifrs.vianto.model.Viagem;
import br.edu.ifrs.vianto.repository.BancoDados;
import br.edu.ifrs.vianto.repository.ViagemRepository;

class ViagemServiceTest {
    private static final LocalDate DATA = LocalDate.of(2026, 12, 8);

    @TempDir
    Path diretorioTemporario;

    private BancoDados banco;
    private MotoristaService motoristas;
    private VeiculoService veiculos;
    private ViagemService viagens;
    private Motorista ana;
    private Motorista bruno;
    private Veiculo van;
    private Veiculo onibus;

    @BeforeEach
    void abrirBanco() throws Exception {
        banco = BancoDados.abrir(diretorioTemporario.resolve("viagens.sqlite"));
        criarServicos();
        ana = motoristas.cadastrar("Ana Souza", "MOT-001", true);
        bruno = motoristas.cadastrar("Bruno Lima", "MOT-002", true);
        van = veiculos.cadastrar("ABC1234", "Van Acadêmica", true);
        onibus = veiculos.cadastrar("DEF1G23", "Ônibus Acadêmico", true);
    }

    @AfterEach
    void fecharBanco() {
        banco.close();
    }

    @Test
    void cadastraComoPlanejadaComVinculosERecuperaHistoricoAoReabrir() throws Exception {
        Viagem viagem = viagens.cadastrar("  Porto   Alegre  ", "  Ibirubá  ", DATA,
                ana.getId(), van.getId());

        assertNotNull(viagem.getId());
        assertEquals("Porto Alegre", viagem.getOrigem());
        assertEquals("Ibirubá", viagem.getDestino());
        assertEquals(DATA, viagem.getData());
        assertEquals(StatusViagem.PLANEJADA, viagem.getStatus());
        assertEquals(ana.getId(), viagem.getMotorista().getId());
        assertEquals(van.getId(), viagem.getVeiculo().getId());

        viagens.iniciar(viagem.getId());
        viagens.finalizar(viagem.getId());
        banco.close();
        banco = BancoDados.abrir(diretorioTemporario.resolve("viagens.sqlite"));
        criarServicos();

        Viagem recuperada = viagens.pesquisar(null, null).getFirst();
        assertEquals(viagem.getId(), recuperada.getId());
        assertEquals(StatusViagem.FINALIZADA, recuperada.getStatus());
        assertEquals("Porto Alegre", recuperada.getOrigem());
        assertEquals("Ibirubá", recuperada.getDestino());
        assertEquals(DATA, recuperada.getData());
        assertEquals("Ana Souza", recuperada.getMotorista().getNome());
        assertEquals("ABC1234", recuperada.getVeiculo().getPlaca());
    }

    @Test
    void pesquisaOrigemOuDestinoIgnorandoMaiusculasEFiltraStatus() {
        Viagem primeira = viagens.cadastrar("Porto Alegre", "Ibirubá", DATA, ana.getId(), van.getId());
        Viagem segunda = viagens.cadastrar("Ibirubá", "Cruz Alta", DATA.plusDays(1), bruno.getId(), onibus.getId());
        viagens.cadastrar("Santa Maria", "Passo Fundo", DATA.plusDays(2), ana.getId(), van.getId());
        viagens.cancelar(segunda.getId());

        assertEquals(List.of(primeira.getId()), ids(viagens.pesquisar("  PORTO  ", null)));
        assertEquals(List.of(primeira.getId()), ids(viagens.pesquisar("ibirubá", StatusViagem.PLANEJADA)));
        assertEquals(List.of(segunda.getId()), ids(viagens.pesquisar("IBIRUBÁ", StatusViagem.CANCELADA)));
        assertEquals(List.of(segunda.getId()), ids(viagens.pesquisar(null, StatusViagem.CANCELADA)));
        assertTrue(viagens.pesquisar("inexistente", null).isEmpty());
        assertTrue(viagens.pesquisar("", StatusViagem.EM_ANDAMENTO).isEmpty());
        assertEquals(3, viagens.pesquisar(null, null).size());
    }

    @Test
    void rejeitaOrigemDestinoEDataInvalidosSemGravar() {
        assertThrows(RegraNegocioException.class,
                () -> viagens.cadastrar(null, "Destino", DATA, ana.getId(), van.getId()));
        assertThrows(RegraNegocioException.class,
                () -> viagens.cadastrar("  ", "Destino", DATA, ana.getId(), van.getId()));
        assertThrows(RegraNegocioException.class,
                () -> viagens.cadastrar("Origem", null, DATA, ana.getId(), van.getId()));
        assertThrows(RegraNegocioException.class,
                () -> viagens.cadastrar("Origem", "  ", DATA, ana.getId(), van.getId()));
        assertThrows(RegraNegocioException.class,
                () -> viagens.cadastrar("Origem", "Destino", null, ana.getId(), van.getId()));
        assertThrows(RegraNegocioException.class,
                () -> viagens.cadastrar("O".repeat(1000), "Destino", DATA, ana.getId(), van.getId()));
        assertThrows(RegraNegocioException.class,
                () -> viagens.cadastrar("Origem", "D".repeat(1000), DATA, ana.getId(), van.getId()));

        assertTrue(viagens.pesquisar(null, null).isEmpty());
    }

    @Test
    void exigeMotoristaEVeiculoExistentesSemCriarVinculosParciais() {
        assertThrows(RegraNegocioException.class,
                () -> viagens.cadastrar("Origem", "Destino", DATA, null, van.getId()));
        assertThrows(RegraNegocioException.class,
                () -> viagens.cadastrar("Origem", "Destino", DATA, ana.getId(), null));
        assertThrows(RegraNegocioException.class,
                () -> viagens.cadastrar("Origem", "Destino", DATA, 9999L, van.getId()));
        assertThrows(RegraNegocioException.class,
                () -> viagens.cadastrar("Origem", "Destino", DATA, ana.getId(), 9999L));

        assertTrue(viagens.pesquisar(null, null).isEmpty());
        assertEquals(2, motoristas.pesquisar(null).size());
        assertEquals(2, veiculos.pesquisar(null).size());
    }

    @Test
    void permitePlanejarMaisDeUmaViagemComOsMesmosRecursos() {
        Viagem primeira = planejar(ana, van);
        Viagem segunda = planejar(ana, van);

        assertFalse(primeira.getId().equals(segunda.getId()));
        assertEquals(2, viagens.pesquisar(null, StatusViagem.PLANEJADA).size());
    }

    @Test
    void bloqueiaConflitoDeMotoristaMesmoComVeiculoDiferente() {
        Viagem primeira = planejar(ana, van);
        Viagem segunda = planejar(ana, onibus);
        viagens.iniciar(primeira.getId());

        RegraNegocioException conflito = assertThrows(RegraNegocioException.class,
                () -> viagens.iniciar(segunda.getId()));

        assertTrue(conflito.getMessage().contains("Motorista"));
        assertEquals(StatusViagem.EM_ANDAMENTO, statusDe(primeira.getId()));
        assertEquals(StatusViagem.PLANEJADA, statusDe(segunda.getId()));
        Viagem independente = planejar(bruno, onibus);
        assertEquals(StatusViagem.EM_ANDAMENTO, viagens.iniciar(independente.getId()).getStatus());
    }

    @Test
    void bloqueiaConflitoDeVeiculoMesmoComMotoristaDiferente() {
        Viagem primeira = planejar(ana, van);
        Viagem segunda = planejar(bruno, van);
        viagens.iniciar(primeira.getId());

        RegraNegocioException conflito = assertThrows(RegraNegocioException.class,
                () -> viagens.iniciar(segunda.getId()));

        assertTrue(conflito.getMessage().contains("Veículo"));
        assertEquals(StatusViagem.EM_ANDAMENTO, statusDe(primeira.getId()));
        assertEquals(StatusViagem.PLANEJADA, statusDe(segunda.getId()));
        Viagem independente = planejar(bruno, onibus);
        assertEquals(StatusViagem.EM_ANDAMENTO, viagens.iniciar(independente.getId()).getStatus());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void revalidaRecursoInativadoAposPlanejar(boolean motoristaInativo) {
        Viagem viagem = planejar(ana, van);
        if (motoristaInativo) {
            motoristas.atualizar(ana.getId(), ana.getNome(), ana.getIdentificacao(), false);
        } else {
            veiculos.atualizar(van.getId(), van.getPlaca(), van.getModelo(), false);
        }

        RegraNegocioException falha = assertThrows(RegraNegocioException.class,
                () -> viagens.iniciar(viagem.getId()));

        assertTrue(falha.getMessage().contains(motoristaInativo ? "Motorista" : "Veículo"));
        assertEquals(StatusViagem.PLANEJADA, statusDe(viagem.getId()));

        motoristas.atualizar(ana.getId(), ana.getNome(), ana.getIdentificacao(), true);
        veiculos.atualizar(van.getId(), van.getPlaca(), van.getModelo(), true);
        assertEquals(StatusViagem.EM_ANDAMENTO, viagens.iniciar(viagem.getId()).getStatus());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void naoConfirmaDuasAlocacoesConcorrentesDoMesmoRecurso(boolean compartilharMotorista) throws Exception {
        Viagem primeira = planejar(ana, van);
        Viagem segunda = compartilharMotorista ? planejar(ana, onibus) : planejar(bruno, van);
        CountDownLatch prontas = new CountDownLatch(2);
        CountDownLatch partida = new CountDownLatch(1);

        try (BancoDados outroBanco = BancoDados.abrir(diretorioTemporario.resolve("viagens.sqlite"));
                ExecutorService executor = Executors.newFixedThreadPool(2)) {
            ViagemService outroServico = new ViagemService(outroBanco);
            Future<RuntimeException> resultadoPrimeira = executor.submit(
                    () -> tentarIniciar(viagens, primeira.getId(), prontas, partida));
            Future<RuntimeException> resultadoSegunda = executor.submit(
                    () -> tentarIniciar(outroServico, segunda.getId(), prontas, partida));

            assertTrue(prontas.await(10, TimeUnit.SECONDS));
            partida.countDown();
            RuntimeException falhaPrimeira = resultadoPrimeira.get(20, TimeUnit.SECONDS);
            RuntimeException falhaSegunda = resultadoSegunda.get(20, TimeUnit.SECONDS);

            assertEquals(1, (falhaPrimeira == null ? 1 : 0) + (falhaSegunda == null ? 1 : 0));
            assertEquals(1, viagens.pesquisar(null, StatusViagem.EM_ANDAMENTO).size());
            assertEquals(1, viagens.pesquisar(null, StatusViagem.PLANEJADA).size());

            long vencedora = falhaPrimeira == null ? primeira.getId() : segunda.getId();
            long pendente = falhaPrimeira == null ? segunda.getId() : primeira.getId();
            viagens.finalizar(vencedora);
            assertEquals(StatusViagem.EM_ANDAMENTO, viagens.iniciar(pendente).getStatus());
            assertEquals(StatusViagem.FINALIZADA, statusDe(vencedora));
        } finally {
            partida.countDown();
        }
    }

    @ParameterizedTest
    @CsvSource({
        "PLANEJADA, iniciar, EM_ANDAMENTO, true",
        "PLANEJADA, finalizar, PLANEJADA, false",
        "PLANEJADA, cancelar, CANCELADA, true",
        "EM_ANDAMENTO, iniciar, EM_ANDAMENTO, false",
        "EM_ANDAMENTO, finalizar, FINALIZADA, true",
        "EM_ANDAMENTO, cancelar, CANCELADA, true",
        "FINALIZADA, iniciar, FINALIZADA, false",
        "FINALIZADA, finalizar, FINALIZADA, false",
        "FINALIZADA, cancelar, FINALIZADA, false",
        "CANCELADA, iniciar, CANCELADA, false",
        "CANCELADA, finalizar, CANCELADA, false",
        "CANCELADA, cancelar, CANCELADA, false"
    })
    void respeitaTodasAsTransicoes(StatusViagem inicial, String acao, StatusViagem esperado, boolean permitida) {
        Viagem viagem = criarNoStatus(inicial);

        if (permitida) {
            assertEquals(esperado, executar(acao, viagem.getId()).getStatus());
        } else {
            assertThrows(RegraNegocioException.class, () -> executar(acao, viagem.getId()));
        }

        assertEquals(esperado, statusDe(viagem.getId()));
        assertEquals(1, viagens.pesquisar(null, null).size());
    }

    @ParameterizedTest
    @EnumSource(value = StatusViagem.class, names = {"FINALIZADA", "CANCELADA"})
    void liberaMotoristaEVeiculoAoEncerrarViagemEmAndamento(StatusViagem encerramento) {
        Viagem primeira = planejar(ana, van);
        Viagem segunda = planejar(ana, van);
        viagens.iniciar(primeira.getId());

        if (encerramento == StatusViagem.FINALIZADA) {
            viagens.finalizar(primeira.getId());
        } else {
            viagens.cancelar(primeira.getId());
        }

        assertEquals(StatusViagem.EM_ANDAMENTO, viagens.iniciar(segunda.getId()).getStatus());
        assertEquals(encerramento, statusDe(primeira.getId()));
        assertEquals(2, viagens.pesquisar(null, null).size());
    }

    @Test
    void cancelarPlanejadaNaoLiberaRecursosDeOutraEmAndamento() {
        Viagem emAndamento = planejar(ana, van);
        Viagem planejada = planejar(ana, van);
        viagens.iniciar(emAndamento.getId());
        viagens.cancelar(planejada.getId());

        Viagem proxima = planejar(ana, van);
        assertThrows(RegraNegocioException.class, () -> viagens.iniciar(proxima.getId()));
        assertEquals(StatusViagem.EM_ANDAMENTO, statusDe(emAndamento.getId()));
        assertEquals(StatusViagem.CANCELADA, statusDe(planejada.getId()));
        assertEquals(StatusViagem.PLANEJADA, statusDe(proxima.getId()));
    }

    @ParameterizedTest
    @EnumSource(StatusViagem.class)
    void bloqueiaExclusaoDeRecursosVinculadosEPermiteInativacao(StatusViagem status) {
        Viagem viagem = criarNoStatus(status);

        RegraNegocioException motoristaVinculado = assertThrows(RegraNegocioException.class,
                () -> motoristas.excluir(ana.getId()));
        RegraNegocioException veiculoVinculado = assertThrows(RegraNegocioException.class,
                () -> veiculos.excluir(van.getId()));

        assertTrue(motoristaVinculado.getMessage().toLowerCase().contains("inativ"));
        assertTrue(veiculoVinculado.getMessage().toLowerCase().contains("inativ"));
        assertFalse(motoristas.atualizar(ana.getId(), ana.getNome(), ana.getIdentificacao(), false).isAtivo());
        assertFalse(veiculos.atualizar(van.getId(), van.getPlaca(), van.getModelo(), false).isAtivo());

        Viagem preservada = viagens.pesquisar(null, status).getFirst();
        assertEquals(viagem.getId(), preservada.getId());
        assertEquals(ana.getId(), preservada.getMotorista().getId());
        assertEquals(van.getId(), preservada.getVeiculo().getId());
        assertFalse(preservada.getMotorista().isAtivo());
        assertFalse(preservada.getVeiculo().isAtivo());

        motoristas.excluir(bruno.getId());
        veiculos.excluir(onibus.getId());
        assertEquals(1, motoristas.pesquisar(null).size());
        assertEquals(1, veiculos.pesquisar(null).size());
    }

    @Test
    void rejeitaOperacoesSobreViagemInexistente() {
        assertThrows(RegraNegocioException.class, () -> viagens.iniciar(9999));
        assertThrows(RegraNegocioException.class, () -> viagens.finalizar(9999));
        assertThrows(RegraNegocioException.class, () -> viagens.cancelar(9999));

        assertTrue(viagens.pesquisar(null, null).isEmpty());
    }

    @Test
    void desfazMudancaJaEnviadaAoSqliteQuandoTransacaoFalha() {
        Viagem viagem = planejar(ana, van);
        IllegalStateException falha = new IllegalStateException("Falha simulada após flush");

        IllegalStateException recebida = assertThrows(IllegalStateException.class, () -> banco.transacao(em -> {
            Viagem alterada = em.find(Viagem.class, viagem.getId());
            alterada.setStatus(StatusViagem.EM_ANDAMENTO);
            em.flush();
            throw falha;
        }));

        assertSame(falha, recebida);
        assertEquals(StatusViagem.PLANEJADA, statusDe(viagem.getId()));
        assertTrue(viagens.pesquisar(null, StatusViagem.EM_ANDAMENTO).isEmpty());
        assertEquals(StatusViagem.EM_ANDAMENTO, viagens.iniciar(viagem.getId()).getStatus());
    }

    private void criarServicos() {
        motoristas = new MotoristaService(banco);
        veiculos = new VeiculoService(banco);
        viagens = new ViagemService(banco);
    }

    private Viagem planejar(Motorista motorista, Veiculo veiculo) {
        return viagens.cadastrar("Ibirubá", "Cruz Alta", DATA, motorista.getId(), veiculo.getId());
    }

    private Viagem criarNoStatus(StatusViagem status) {
        Viagem viagem = planejar(ana, van);
        if (status == StatusViagem.EM_ANDAMENTO || status == StatusViagem.FINALIZADA) {
            viagens.iniciar(viagem.getId());
        }
        if (status == StatusViagem.FINALIZADA) {
            viagens.finalizar(viagem.getId());
        } else if (status == StatusViagem.CANCELADA) {
            viagens.cancelar(viagem.getId());
        }
        return viagem;
    }

    private Viagem executar(String acao, long id) {
        return switch (acao) {
            case "iniciar" -> viagens.iniciar(id);
            case "finalizar" -> viagens.finalizar(id);
            case "cancelar" -> viagens.cancelar(id);
            default -> throw new IllegalArgumentException(acao);
        };
    }

    private StatusViagem statusDe(long id) {
        return banco.consultar(em -> new ViagemRepository().buscar(em, id).orElseThrow().getStatus());
    }

    private static List<Long> ids(List<Viagem> registros) {
        return registros.stream().map(Viagem::getId).toList();
    }

    private static RuntimeException tentarIniciar(ViagemService servico, long id,
            CountDownLatch prontas, CountDownLatch partida) throws InterruptedException {
        prontas.countDown();
        if (!partida.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("As tentativas concorrentes não foram liberadas.");
        }
        try {
            servico.iniciar(id);
            return null;
        } catch (RuntimeException falha) {
            return falha;
        }
    }
}
