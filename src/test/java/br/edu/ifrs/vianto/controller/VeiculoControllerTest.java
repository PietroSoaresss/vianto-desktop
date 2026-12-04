package br.edu.ifrs.vianto.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

import br.edu.ifrs.vianto.model.Veiculo;
import br.edu.ifrs.vianto.repository.BancoDados;
import br.edu.ifrs.vianto.service.VeiculoService;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import javafx.stage.Window;

@Timeout(45)
class VeiculoControllerTest {
    @TempDir
    Path diretorioTemporario;

    private BancoDados banco;
    private Stage janela;
    private Map<String, Object> controles;

    @BeforeAll
    static void iniciarJavaFx() throws Exception {
        CountDownLatch iniciado = new CountDownLatch(1);
        Runnable iniciar = () -> {
            Platform.setImplicitExit(false);
            iniciado.countDown();
        };
        try {
            Platform.startup(iniciar);
        } catch (IllegalStateException iniciadoAnteriormente) {
            Platform.runLater(iniciar);
        }
        assertTrue(iniciado.await(15, TimeUnit.SECONDS));
    }

    @BeforeEach
    void carregarTela() throws Exception {
        banco = BancoDados.abrir(diretorioTemporario.resolve("veiculos-tela.sqlite"));
        naTela(() -> {
            FXMLLoader carregador = new FXMLLoader(getClass().getResource("/br/edu/ifrs/vianto/view/veiculos.fxml"));
            carregador.setControllerFactory(tipo -> new VeiculoController(new VeiculoService(banco)));
            Parent raiz = carregador.load();
            controles = new HashMap<>(carregador.getNamespace());
            janela = new Stage();
            janela.setScene(new Scene(raiz, 1000, 620));
            janela.show();
            return null;
        });
    }

    @AfterEach
    void fecharTelaEBanco() throws Exception {
        try {
            naTela(() -> {
                List.copyOf(Window.getWindows()).forEach(Window::hide);
                return null;
            });
        } finally {
            if (banco != null) {
                banco.close();
            }
        }
    }

    @Test
    void abreVeiculosPelaNavegacaoPrincipal() throws Exception {
        naTela(() -> {
            FXMLLoader carregador = new FXMLLoader(getClass().getResource("/br/edu/ifrs/vianto/view/principal.fxml"));
            carregador.setControllerFactory(tipo -> new PrincipalController(banco));
            BorderPane raiz = carregador.load();
            janela.setScene(new Scene(raiz, 1000, 620));

            Button navegacao = raiz.lookupAll(".item-navegacao").stream()
                    .map(Button.class::cast)
                    .filter(botao -> botao.getText().equals("Veículos"))
                    .findFirst()
                    .orElseThrow();
            navegacao.fire();

            assertInstanceOf(TableView.class, raiz.getCenter().lookup("#tabela"));
            assertEquals("Pesquisar por placa", ((TextField) raiz.getCenter().lookup("#pesquisa")).getPromptText());
            return null;
        });
    }

    @Test
    void cadastraEditaPesquisaEExcluiComConfirmacaoNaTela() throws Exception {
        naTela(() -> {
            campo("placa").setText(" abc-1234 ");
            campo("modelo").setText("  Furgão Acadêmico  ");

            Dialogo cadastro = acionarComAlerta(() -> botao("salvar").fire(), ButtonType.OK);

            assertTrue(cadastro.estilos().contains("information"));
            assertTrue(cadastro.mensagem().contains("ABC1234"));
            assertEquals(1, tabela().getItems().size());
            assertNotNull(tabela().getItems().getFirst().getId());
            assertEquals("Furgão Acadêmico", tabela().getItems().getFirst().getModelo());
            assertEquals("1 veículo(s) · 1 ativo(s)", rotulo("resumo").getText());

            campo("modelo").setText("Furgão Local");
            ((CheckBox) controles.get("ativo")).setSelected(false);
            acionarComAlerta(() -> botao("salvar").fire(), ButtonType.OK);

            assertEquals("Furgão Local", tabela().getItems().getFirst().getModelo());
            assertFalse(tabela().getItems().getFirst().isAtivo());
            assertEquals("1 veículo(s) · 0 ativo(s)", rotulo("resumo").getText());

            campo("pesquisa").setText("ZZZ");
            assertTrue(tabela().getItems().isEmpty());
            campo("pesquisa").setText("ABC");
            assertEquals(1, tabela().getItems().size());
            campo("pesquisa").clear();
            tabela().getSelectionModel().selectFirst();
            assertEquals("Editar veículo", rotulo("tituloFormulario").getText());

            Dialogo cancelamento = acionarComAlerta(() -> botao("excluir").fire(), ButtonType.NO);
            assertTrue(cancelamento.estilos().contains("confirmation"));
            assertTrue(cancelamento.mensagem().contains("ABC1234"));
            assertEquals(1, tabela().getItems().size());

            acionarComAlerta(() -> botao("excluir").fire(), ButtonType.YES);
            assertTrue(tabela().getItems().isEmpty());
            assertTrue(botao("excluir").isDisabled());
            assertTrue(campo("placa").getText().isEmpty());
            assertEquals("Novo veículo", rotulo("tituloFormulario").getText());
            return null;
        });
        assertTrue(new VeiculoService(banco).pesquisar("").isEmpty());
    }

    @Test
    void mostraAlertasDeValidacaoEDuplicidadeSemAlterarALista() throws Exception {
        naTela(() -> {
            Dialogo camposVazios = acionarComAlerta(() -> botao("salvar").fire(), ButtonType.OK);
            assertTrue(camposVazios.estilos().contains("warning"));
            assertFalse(camposVazios.mensagem().isBlank());
            assertTrue(tabela().getItems().isEmpty());

            campo("placa").setText("A");
            campo("modelo").setText("Furgão");
            Dialogo placaInvalida = acionarComAlerta(() -> botao("salvar").fire(), ButtonType.OK);
            assertTrue(placaInvalida.estilos().contains("warning"));
            assertTrue(tabela().getItems().isEmpty());

            campo("placa").setText("ABC1D23");
            acionarComAlerta(() -> botao("salvar").fire(), ButtonType.OK);
            botao("novo").fire();
            assertTrue(campo("placa").getText().isEmpty());
            assertTrue(campo("modelo").getText().isEmpty());
            assertTrue(((CheckBox) controles.get("ativo")).isSelected());
            assertTrue(botao("excluir").isDisabled());

            campo("placa").setText("abc1d23");
            campo("modelo").setText("Outro modelo");
            Dialogo duplicada = acionarComAlerta(() -> botao("salvar").fire(), ButtonType.OK);
            assertTrue(duplicada.estilos().contains("warning"));
            assertTrue(duplicada.mensagem().contains("ABC1D23"));
            assertEquals(1, tabela().getItems().size());
            assertEquals("Furgão", tabela().getItems().getFirst().getModelo());

            botao("novo").fire();
            campo("placa").setText("XYZ9A87");
            botao("novo").fire();
            assertTrue(campo("placa").getText().isEmpty());
            return null;
        });
        assertEquals(1, new VeiculoService(banco).pesquisar("").size());
    }

    @Test
    void limpaModoDeEdicaoAoExcluirEFormularioAoSalvarForaDaPesquisa() throws Exception {
        naTela(() -> {
            campo("placa").setText("ABC1234");
            campo("modelo").setText("Van");
            acionarComAlerta(() -> botao("salvar").fire(), ButtonType.OK);

            botao("novo").fire();
            campo("placa").setText("DEF1G23");
            campo("modelo").setText("Ônibus");
            acionarComAlerta(() -> botao("salvar").fire(), ButtonType.OK);
            acionarComAlerta(() -> botao("excluir").fire(), ButtonType.YES);

            assertEquals(1, tabela().getItems().size());
            assertTrue(tabela().getSelectionModel().isEmpty());
            assertTrue(botao("excluir").isDisabled());
            assertEquals("Novo veículo", rotulo("tituloFormulario").getText());

            campo("pesquisa").setText("ABC");
            campo("placa").setText("XYZ1234");
            campo("modelo").setText("Carro");
            acionarComAlerta(() -> botao("salvar").fire(), ButtonType.OK);

            assertEquals(1, tabela().getItems().size());
            assertTrue(campo("placa").getText().isEmpty());
            assertTrue(campo("modelo").getText().isEmpty());
            campo("pesquisa").clear();
            assertEquals(2, tabela().getItems().size());
            return null;
        });
    }

    private Dialogo acionarComAlerta(Runnable acao, ButtonType resposta) {
        AtomicReference<Dialogo> recebido = new AtomicReference<>();
        Platform.runLater(() -> {
            List.copyOf(Window.getWindows()).stream()
                    .map(Window::getScene)
                    .filter(cena -> cena != null && cena.getRoot() instanceof DialogPane)
                    .map(cena -> (DialogPane) cena.getRoot())
                    .findFirst()
                    .ifPresent(painel -> {
                        recebido.set(new Dialogo(painel.getContentText(), List.copyOf(painel.getStyleClass())));
                        ((Button) painel.lookupButton(resposta)).fire();
                    });
        });
        acao.run();
        assertNotNull(recebido.get(), "A operação deve mostrar um alerta.");
        return recebido.get();
    }

    private TextField campo(String id) {
        return (TextField) controles.get(id);
    }

    private Button botao(String id) {
        return (Button) controles.get(id);
    }

    private Label rotulo(String id) {
        return (Label) controles.get(id);
    }

    @SuppressWarnings("unchecked")
    private TableView<Veiculo> tabela() {
        return (TableView<Veiculo>) controles.get("tabela");
    }

    private static <T> T naTela(Callable<T> operacao) throws Exception {
        FutureTask<T> tarefa = new FutureTask<>(operacao);
        Platform.runLater(tarefa);
        try {
            return tarefa.get(20, TimeUnit.SECONDS);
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
