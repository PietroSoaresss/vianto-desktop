package br.edu.ifrs.vianto.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import br.edu.ifrs.vianto.controller.PrincipalController;
import br.edu.ifrs.vianto.model.Motorista;
import br.edu.ifrs.vianto.model.StatusViagem;
import br.edu.ifrs.vianto.model.Veiculo;
import br.edu.ifrs.vianto.model.Viagem;
import br.edu.ifrs.vianto.repository.BancoDados;
import br.edu.ifrs.vianto.service.MotoristaService;
import br.edu.ifrs.vianto.service.VeiculoService;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;

@Timeout(90)
class FluxoAplicacaoTest {
    @TempDir
    Path diretorioTemporario;

    private BancoDados banco;
    private Stage janela;
    private BorderPane principal;

    @BeforeAll
    static void iniciarJavaFx() throws Exception {
        CountDownLatch iniciado = new CountDownLatch(1);
        Runnable iniciar = () -> {
            Platform.setImplicitExit(false);
            iniciado.countDown();
        };
        try {
            Platform.startup(iniciar);
        } catch (IllegalStateException jaIniciado) {
            Platform.runLater(iniciar);
        }
        assertTrue(iniciado.await(15, TimeUnit.SECONDS));
    }

    @BeforeEach
    void abrirAplicacao() throws Exception {
        banco = BancoDados.abrir(diretorioTemporario.resolve("fluxo-telas.sqlite"));
        naTela(() -> {
            carregarPrincipal();
            return null;
        });
    }

    @AfterEach
    void fecharAplicacao() throws Exception {
        try {
            naTela(() -> {
                fecharJanelas();
                return null;
            });
        } finally {
            if (banco != null) {
                banco.close();
            }
        }
    }

    @Test
    void cadastraPelasTelasExecutaViagemERecuperaHistoricoAoReabrir() throws Exception {
        long viagemId = naTela(() -> {
            navegar("Motoristas");
            campo("nome").setText("Ana Acadêmica");
            campo("identificacao").setText("MOT-TESTE-01");
            exigirInformacao(comAlertas(() -> botaoPorTexto("Salvar").fire(), ButtonType.OK).getFirst());
            assertEquals(1, tabela("tabela").getItems().size());
            campo("pesquisa").setText("inexistente");
            assertTrue(tabela("tabela").getItems().isEmpty());
            campo("pesquisa").setText("ACADÊMICA");
            assertEquals(1, tabela("tabela").getItems().size());

            navegar("Veículos");
            campo("placa").setText("abc-1234");
            campo("modelo").setText("Van Acadêmica");
            exigirInformacao(comAlertas(() -> botaoPorTexto("Salvar").fire(), ButtonType.OK).getFirst());
            assertEquals(1, tabela("tabela").getItems().size());
            campo("pesquisa").setText("abc-1");
            assertEquals(1, tabela("tabela").getItems().size());

            navegar("Viagens");
            assertTrue(botao("criar").isDisabled());
            combo("motorista").getSelectionModel().selectFirst();
            assertTrue(botao("criar").isDisabled());
            combo("veiculo").getSelectionModel().selectFirst();
            assertFalse(botao("criar").isDisabled());
            combo("motorista").getSelectionModel().clearSelection();
            assertTrue(botao("criar").isDisabled());
            combo("motorista").getSelectionModel().selectFirst();

            exigirAviso(comAlertas(() -> botao("criar").fire(), ButtonType.OK).getFirst(), "origem");
            assertTrue(tabela("historico").getItems().isEmpty());
            campo("origem").setText("Ibirubá");
            campo("destino").setText("Cruz Alta");
            exigirInformacao(comAlertas(() -> botao("criar").fire(), ButtonType.OK).getFirst());
            Viagem criada = (Viagem) tabela("historico").getItems().getFirst();
            assertEquals(StatusViagem.PLANEJADA, criada.getStatus());
            assertEquals("Ana Acadêmica", criada.getMotorista().getNome());
            assertEquals("ABC1234", criada.getVeiculo().getPlaca());
            assertTrue(botao("criar").isDisabled());

            exigirInformacao(comAlertas(() -> botao("iniciar").fire(), ButtonType.OK).getFirst());
            assertEquals(StatusViagem.EM_ANDAMENTO, selecionada().getStatus());
            exigirInformacao(comAlertas(() -> botao("finalizar").fire(), ButtonType.OK).getFirst());
            assertEquals(StatusViagem.FINALIZADA, selecionada().getStatus());
            assertTrue(rotulo("resumo").getText().contains("Finalizadas: 1"));

            campo("pesquisa").setText("CRUZ");
            assertEquals(1, tabela("historico").getItems().size());
            filtrarStatus("Planejada");
            assertTrue(tabela("historico").getItems().isEmpty());
            filtrarStatus("Finalizada");
            assertEquals(1, tabela("historico").getItems().size());
            campo("pesquisa").setText("inexistente");
            assertTrue(tabela("historico").getItems().isEmpty());
            campo("pesquisa").clear();
            filtrarStatus("Todos os status");
            navegar("Início");
            navegar("Viagens");
            assertEquals(1, tabela("historico").getItems().size());
            return criada.getId();
        });

        reabrirAplicacao();
        naTela(() -> {
            navegar("Viagens");
            Viagem recuperada = (Viagem) tabela("historico").getItems().getFirst();
            assertEquals(viagemId, recuperada.getId());
            assertEquals(StatusViagem.FINALIZADA, recuperada.getStatus());
            assertEquals("Ana Acadêmica", recuperada.getMotorista().getNome());
            assertEquals("ABC1234", recuperada.getVeiculo().getPlaca());
            assertTrue(rotulo("resumo").getText().contains("Finalizadas: 1"));
            return null;
        });
    }

    @Test
    void apresentaConflitosELiberaRecursosPeloFluxoDeViagens() throws Exception {
        Motorista ana = new MotoristaService(banco).cadastrar("Ana Acadêmica", "MOT-01", true);
        new MotoristaService(banco).cadastrar("Bruno Acadêmico", "MOT-02", true);
        Veiculo van = new VeiculoService(banco).cadastrar("ABC1234", "Van", true);
        new VeiculoService(banco).cadastrar("DEF1G23", "Ônibus", true);

        naTela(() -> {
            navegar("Viagens");
            long primeira = criarViagemNaTela(0, 0);
            comAlertas(() -> botao("iniciar").fire(), ButtonType.OK);

            long mesmoMotorista = criarViagemNaTela(0, 1);
            exigirAviso(comAlertas(() -> botao("iniciar").fire(), ButtonType.OK).getFirst(), "Motorista");
            assertEquals(StatusViagem.PLANEJADA, selecionada().getStatus());

            long mesmoVeiculo = criarViagemNaTela(1, 0);
            exigirAviso(comAlertas(() -> botao("iniciar").fire(), ButtonType.OK).getFirst(), "Veículo");
            assertEquals(StatusViagem.PLANEJADA, selecionada().getStatus());
            assertTrue(rotulo("resumo").getText().contains("Em andamento: 1"));

            selecionarViagem(primeira);
            exigirInformacao(comAlertas(() -> botao("finalizar").fire(), ButtonType.OK).getFirst());
            selecionarViagem(mesmoMotorista);
            exigirInformacao(comAlertas(() -> botao("iniciar").fire(), ButtonType.OK).getFirst());
            exigirInformacao(comAlertas(() -> botao("cancelar").fire(), ButtonType.OK).getFirst());
            selecionarViagem(mesmoVeiculo);
            exigirInformacao(comAlertas(() -> botao("iniciar").fire(), ButtonType.OK).getFirst());
            assertEquals(StatusViagem.EM_ANDAMENTO, selecionada().getStatus());
            assertTrue(rotulo("resumo").getText().contains("Canceladas: 1"));
            assertTrue(rotulo("resumo").getText().contains("Finalizadas: 1"));
            exigirAviso(comAlertas(() -> botao("iniciar").fire(), ButtonType.OK).getFirst(), "planejada");

            navegar("Motoristas");
            selecionarCadastro(ana.getId());
            List<Dialogo> exclusaoMotorista = comAlertas(() -> botao("excluir").fire(), ButtonType.YES, ButtonType.OK);
            exigirAviso(exclusaoMotorista.getLast(), "Inative");
            assertEquals(2, tabela("tabela").getItems().size());
            navegar("Veículos");
            selecionarCadastro(van.getId());
            List<Dialogo> exclusaoVeiculo = comAlertas(() -> botao("excluir").fire(), ButtonType.YES, ButtonType.OK);
            exigirAviso(exclusaoVeiculo.getLast(), "Inative");
            assertEquals(2, tabela("tabela").getItems().size());
            return null;
        });
    }

    @Test
    void atualizaRecursosNaNavegacaoERevalidaCadastroInativadoComTelaAberta() throws Exception {
        Motorista ana = new MotoristaService(banco).cadastrar("Ana Acadêmica", "MOT-01", true);
        Veiculo van = new VeiculoService(banco).cadastrar("ABC1234", "Van", true);
        naTela(() -> {
            navegar("Viagens");
            long viagem = criarViagemNaTela(0, 0);
            new MotoristaService(banco).atualizar(ana.getId(), ana.getNome(), ana.getIdentificacao(), false);
            exigirAviso(comAlertas(() -> botao("iniciar").fire(), ButtonType.OK).getFirst(), "inativo");
            assertEquals(StatusViagem.PLANEJADA, selecionada().getStatus());

            navegar("Início");
            navegar("Viagens");
            assertTrue(combo("motorista").getItems().isEmpty());
            assertEquals(1, combo("veiculo").getItems().size());
            assertTrue(botao("criar").isDisabled());

            navegar("Motoristas");
            selecionarCadastro(ana.getId());
            ((CheckBox) controle("ativo")).setSelected(true);
            exigirInformacao(comAlertas(() -> botaoPorTexto("Salvar").fire(), ButtonType.OK).getFirst());
            navegar("Veículos");
            selecionarCadastro(van.getId());
            ((CheckBox) controle("ativo")).setSelected(false);
            comAlertas(() -> botaoPorTexto("Salvar").fire(), ButtonType.OK);
            navegar("Viagens");
            assertEquals(1, combo("motorista").getItems().size());
            assertTrue(combo("veiculo").getItems().isEmpty());
            selecionarViagem(viagem);
            exigirAviso(comAlertas(() -> botao("iniciar").fire(), ButtonType.OK).getFirst(), "Veículo inativo");
            return null;
        });
    }

    @Test
    void limpaFormularioDeMotoristaAoPedirNovoESalvarForaDoFiltro() throws Exception {
        naTela(() -> {
            navegar("Motoristas");
            campo("nome").setText("Rascunho");
            campo("identificacao").setText("MOT-RASCUNHO");
            botaoPorTexto("Novo").fire();
            assertTrue(campo("nome").getText().isEmpty());
            assertTrue(campo("identificacao").getText().isEmpty());

            campo("pesquisa").setText("Bruno");
            campo("nome").setText("Ana Acadêmica");
            campo("identificacao").setText("MOT-01");
            comAlertas(() -> botaoPorTexto("Salvar").fire(), ButtonType.OK);
            assertTrue(tabela("tabela").getItems().isEmpty());
            assertTrue(campo("nome").getText().isEmpty());
            campo("pesquisa").clear();
            assertEquals(1, tabela("tabela").getItems().size());
            botaoPorTexto("Novo").fire();
            campo("nome").setText("Bruno Acadêmico");
            campo("identificacao").setText("MOT-02");
            comAlertas(() -> botaoPorTexto("Salvar").fire(), ButtonType.OK);
            assertEquals(2, tabela("tabela").getItems().size());
            comAlertas(() -> botao("excluir").fire(), ButtonType.YES);
            assertEquals(1, tabela("tabela").getItems().size());
            assertTrue(tabela("tabela").getSelectionModel().isEmpty());
            assertTrue(campo("nome").getText().isEmpty());
            assertTrue(botao("excluir").isDisabled());
            return null;
        });
    }

    private void carregarPrincipal() throws Exception {
        FXMLLoader carregador = new FXMLLoader(getClass().getResource("/br/edu/ifrs/vianto/view/principal.fxml"));
        carregador.setControllerFactory(tipo -> new PrincipalController(banco));
        principal = carregador.load();
        janela = new Stage();
        janela.setTitle("Vianto Desktop - validação acadêmica");
        janela.setScene(new Scene(principal, 1000, 620));
        janela.show();
    }

    private void reabrirAplicacao() throws Exception {
        naTela(() -> {
            fecharJanelas();
            return null;
        });
        banco.close();
        banco = BancoDados.abrir(diretorioTemporario.resolve("fluxo-telas.sqlite"));
        naTela(() -> {
            carregarPrincipal();
            return null;
        });
    }

    private void fecharJanelas() {
        List.copyOf(Window.getWindows()).stream()
                .filter(outra -> outra == janela || outra instanceof Stage stage && stage.getOwner() == janela)
                .forEach(Window::hide);
    }

    private void navegar(String tela) {
        principal.lookupAll(".item-navegacao").stream().map(Button.class::cast)
                .filter(botao -> botao.getText().equals(tela)).findFirst().orElseThrow().fire();
        principal.applyCss();
        principal.layout();
    }

    private Node controle(String id) {
        Node controle = principal.getCenter().lookup("#" + id);
        assertNotNull(controle, "Controle esperado na tela: " + id);
        return controle;
    }

    private TextField campo(String id) {
        return (TextField) controle(id);
    }

    private Button botao(String id) {
        return (Button) controle(id);
    }

    private Button botaoPorTexto(String texto) {
        return principal.getCenter().lookupAll(".button").stream().map(Button.class::cast)
                .filter(botao -> botao.getText().equals(texto)).findFirst().orElseThrow();
    }

    private ComboBox<?> combo(String id) {
        return (ComboBox<?>) controle(id);
    }

    private TableView<?> tabela(String id) {
        return (TableView<?>) controle(id);
    }

    private Label rotulo(String id) {
        return (Label) controle(id);
    }

    private void filtrarStatus(String rotulo) {
        ComboBox<?> filtro = combo("filtroStatus");
        for (int i = 0; i < filtro.getItems().size(); i++) {
            if (filtro.getItems().get(i).toString().equals(rotulo)) {
                filtro.getSelectionModel().select(i);
                return;
            }
        }
        throw new AssertionError("Filtro não encontrado: " + rotulo);
    }

    private long criarViagemNaTela(int motorista, int veiculo) {
        campo("origem").setText("Ibirubá");
        campo("destino").setText("Cruz Alta");
        combo("motorista").getSelectionModel().select(motorista);
        combo("veiculo").getSelectionModel().select(veiculo);
        exigirInformacao(comAlertas(() -> botao("criar").fire(), ButtonType.OK).getFirst());
        return selecionada().getId();
    }

    private void selecionarViagem(long id) {
        TableView<?> tabela = tabela("historico");
        for (int i = 0; i < tabela.getItems().size(); i++) {
            if (((Viagem) tabela.getItems().get(i)).getId() == id) {
                tabela.getSelectionModel().select(i);
                return;
            }
        }
        throw new AssertionError("Viagem ausente no histórico: " + id);
    }

    private void selecionarCadastro(long id) {
        TableView<?> tabela = tabela("tabela");
        for (int i = 0; i < tabela.getItems().size(); i++) {
            Object recurso = tabela.getItems().get(i);
            long encontrado = recurso instanceof Motorista motorista ? motorista.getId() : ((Veiculo) recurso).getId();
            if (encontrado == id) {
                tabela.getSelectionModel().select(i);
                return;
            }
        }
        throw new AssertionError("Cadastro ausente: " + id);
    }

    private Viagem selecionada() {
        return (Viagem) tabela("historico").getSelectionModel().getSelectedItem();
    }

    private List<Dialogo> comAlertas(Runnable acao, ButtonType... respostas) {
        List<Dialogo> recebidos = new ArrayList<>();
        AtomicReference<Throwable> falha = new AtomicReference<>();
        PauseTransition limite = new PauseTransition(Duration.seconds(8));
        limite.setOnFinished(evento -> {
            falha.set(new AssertionError("Tempo esgotado ao responder os alertas da operação."));
            List.copyOf(Window.getWindows()).stream()
                    .filter(outra -> outra instanceof Stage stage && stage.getOwner() == janela)
                    .forEach(Window::hide);
        });
        limite.play();
        responderAlerta(respostas, 0, recebidos, falha);
        try {
            acao.run();
        } finally {
            limite.stop();
        }
        assertTrue(falha.get() == null, () -> String.valueOf(falha.get()));
        assertEquals(respostas.length, recebidos.size(), "Quantidade de alertas da operação");
        return recebidos;
    }

    private void responderAlerta(ButtonType[] respostas, int indice, List<Dialogo> recebidos,
            AtomicReference<Throwable> falha) {
        Platform.runLater(() -> {
            Stage dialogo = null;
            try {
                dialogo = Window.getWindows().stream()
                        .filter(outra -> outra instanceof Stage stage && stage.getOwner() == janela
                                && stage.getScene().getRoot() instanceof DialogPane)
                        .map(Stage.class::cast).findFirst().orElseThrow();
                DialogPane painel = (DialogPane) dialogo.getScene().getRoot();
                recebidos.add(new Dialogo(painel.getContentText(), List.copyOf(painel.getStyleClass())));
                if (indice + 1 < respostas.length) {
                    responderAlerta(respostas, indice + 1, recebidos, falha);
                }
                ((Button) painel.lookupButton(respostas[indice])).fire();
            } catch (Throwable erro) {
                falha.set(erro);
                if (dialogo != null) {
                    dialogo.hide();
                }
            }
        });
    }

    private static void exigirInformacao(Dialogo dialogo) {
        assertTrue(dialogo.estilos().contains("information"), dialogo.mensagem());
    }

    private static void exigirAviso(Dialogo dialogo, String trecho) {
        assertTrue(dialogo.estilos().contains("warning"), dialogo.mensagem());
        assertTrue(dialogo.mensagem().contains(trecho), dialogo.mensagem());
    }

    private static <T> T naTela(Callable<T> operacao) throws Exception {
        FutureTask<T> tarefa = new FutureTask<>(operacao);
        Platform.runLater(tarefa);
        try {
            return tarefa.get(45, TimeUnit.SECONDS);
        } catch (ExecutionException falha) {
            if (falha.getCause() instanceof Error erro) {
                throw erro;
            }
            throw (Exception) falha.getCause();
        }
    }

    private record Dialogo(String mensagem, List<String> estilos) {
    }
}
