package br.edu.ifrs.vianto.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.edu.ifrs.vianto.model.StatusViagem;
import br.edu.ifrs.vianto.model.Viagem;
import br.edu.ifrs.vianto.repository.BancoDados;
import br.edu.ifrs.vianto.service.MotoristaService;
import br.edu.ifrs.vianto.service.VeiculoService;
import br.edu.ifrs.vianto.service.ViagemService;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import javafx.stage.Window;

class ViagemControllerTest {
    @TempDir
    Path diretorioTemporario;

    @BeforeAll
    static void iniciarJavaFx() throws InterruptedException {
        var iniciado = new CountDownLatch(1);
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

    @Test
    void criaViagemComRecursosAtivosECombinaFiltrosSemAlterarTotais() throws Exception {
        try (BancoDados banco = BancoDados.abrir(diretorioTemporario.resolve("viagens.sqlite"))) {
            var motoristas = new MotoristaService(banco);
            var veiculos = new VeiculoService(banco);
            var motorista = motoristas.cadastrar("Ana Fictícia", "M-01", true);
            motoristas.cadastrar("Bruno Fictício", "M-02", false);
            var veiculo = veiculos.cadastrar("ABC1D23", "Furgão", true);
            veiculos.cadastrar("XYZ9A87", "Van", false);
            var viagens = new ViagemService(banco);
            var cancelada = viagens.cadastrar("Pelotas", "Canoas", LocalDate.of(2026, 11, 1),
                    motorista.getId(), veiculo.getId());
            viagens.cancelar(cancelada.getId());

            naTela(banco, tela -> {
                var criar = controle(tela, "criar", Button.class);
                ComboBox<?> escolhaMotorista = controle(tela, "motorista", ComboBox.class);
                ComboBox<?> escolhaVeiculo = controle(tela, "veiculo", ComboBox.class);
                assertEquals(1, escolhaMotorista.getItems().size());
                assertEquals(1, escolhaVeiculo.getItems().size());
                assertTrue(criar.isDisabled());
                escolhaMotorista.getSelectionModel().selectFirst();
                assertTrue(criar.isDisabled());
                escolhaVeiculo.getSelectionModel().selectFirst();
                assertFalse(criar.isDisabled());
                escolhaMotorista.getSelectionModel().clearSelection();
                assertTrue(criar.isDisabled());
                escolhaMotorista.getSelectionModel().selectFirst();

                controle(tela, "origem", TextField.class).setText("Canoas");
                controle(tela, "destino", TextField.class).setText("Osório");
                controle(tela, "data", DatePicker.class).setValue(LocalDate.of(2026, 12, 1));
                assertTrue(acionarComAlerta(criar).estilos().contains("information"));
                var tabela = tabela(tela);
                assertEquals(List.of(StatusViagem.PLANEJADA, StatusViagem.CANCELADA),
                        tabela.getItems().stream().map(Viagem::getStatus).toList());

                var pesquisa = controle(tela, "pesquisa", TextField.class);
                pesquisa.setText(" cAnOaS ");
                assertEquals(2, tabela.getItems().size());
                ComboBox<?> filtro = controle(tela, "filtroStatus", ComboBox.class);
                int canceladas = filtro.getItems().stream().map(Object::toString).toList().indexOf("Cancelada");
                assertTrue(canceladas >= 0);
                filtro.getSelectionModel().select(canceladas);
                assertEquals(List.of(cancelada.getId()), tabela.getItems().stream().map(Viagem::getId).toList());
                String resumo = controle(tela, "resumo", Label.class).getText();
                assertTrue(resumo.contains("Planejadas: 1") && resumo.contains("Canceladas: 1"), resumo);
                pesquisa.setText("Osório");
                assertTrue(tabela.getItems().isEmpty());
                filtro.getSelectionModel().selectFirst();
                assertEquals("Osório", tabela.getItems().getFirst().getDestino());
            });
        }
    }

    @Test
    void mostraConflitoDoServicoEAtualizaHistoricoAposTransicoes() throws Exception {
        try (BancoDados banco = BancoDados.abrir(diretorioTemporario.resolve("viagens.sqlite"))) {
            var motorista = new MotoristaService(banco).cadastrar("Ana Fictícia", "M-01", true);
            var veiculos = new VeiculoService(banco);
            var primeiro = veiculos.cadastrar("ABC1D23", "Furgão", true);
            var segundo = veiculos.cadastrar("XYZ9A87", "Van", true);
            var viagens = new ViagemService(banco);
            var dia = LocalDate.of(2026, 11, 1);
            var ocupada = viagens.cadastrar("Canoas", "Osório", dia, motorista.getId(), primeiro.getId());
            var planejada = viagens.cadastrar("Canoas", "Pelotas", dia, motorista.getId(), segundo.getId());

            naTela(banco, tela -> {
                var iniciar = controle(tela, "iniciar", Button.class);
                var tabela = tabela(tela);
                assertTrue(iniciar.isDisabled());
                selecionar(tabela, ocupada);
                assertTrue(acionarComAlerta(iniciar).estilos().contains("information"));
                assertEquals(StatusViagem.EM_ANDAMENTO, tabela.getSelectionModel().getSelectedItem().getStatus());

                selecionar(tabela, planejada);
                var alerta = acionarComAlerta(iniciar);
                assertTrue(alerta.estilos().contains("warning"));
                assertEquals("Motorista já está em outra viagem em andamento.", alerta.mensagem());
                assertEquals(StatusViagem.PLANEJADA, tabela.getSelectionModel().getSelectedItem().getStatus());

                selecionar(tabela, ocupada);
                acionarComAlerta(controle(tela, "finalizar", Button.class));
                assertEquals(StatusViagem.FINALIZADA, tabela.getSelectionModel().getSelectedItem().getStatus());
                selecionar(tabela, planejada);
                acionarComAlerta(iniciar);
                acionarComAlerta(controle(tela, "cancelar", Button.class));
                assertEquals(StatusViagem.CANCELADA, tabela.getSelectionModel().getSelectedItem().getStatus());
            });
        }
    }

    private void naTela(BancoDados banco, Consumer<Node> teste) throws Exception {
        var tarefa = new FutureTask<Void>(() -> {
            var loader = new FXMLLoader(getClass().getResource("/br/edu/ifrs/vianto/view/principal.fxml"));
            loader.setControllerFactory(tipo -> new PrincipalController(banco));
            BorderPane raiz = loader.load();
            Stage janela = new Stage();
            try {
                janela.setScene(new Scene(raiz, 1000, 620));
                janela.show();
                controle(raiz, "navegarViagens", Button.class).fire();
                raiz.applyCss();
                raiz.layout();
                teste.accept(raiz.getCenter());
            } finally {
                janela.close();
            }
            return null;
        });
        Platform.runLater(tarefa);
        tarefa.get(25, TimeUnit.SECONDS);
    }

    private static <T extends Node> T controle(Node raiz, String id, Class<T> tipo) {
        Node controle = raiz.lookup("#" + id);
        assertNotNull(controle, "Controle ausente: " + id);
        return tipo.cast(controle);
    }

    @SuppressWarnings("unchecked")
    private static TableView<Viagem> tabela(Node raiz) {
        return controle(raiz, "historico", TableView.class);
    }

    private static void selecionar(TableView<Viagem> tabela, Viagem viagem) {
        tabela.getSelectionModel().select(tabela.getItems().stream()
                .filter(item -> item.getId().equals(viagem.getId()))
                .findFirst().orElseThrow());
    }

    private static Dialogo acionarComAlerta(Button botao) {
        var recebido = new AtomicReference<Dialogo>();
        Platform.runLater(() -> List.copyOf(Window.getWindows()).stream()
                .map(Window::getScene)
                .filter(cena -> cena != null && cena.getRoot() instanceof DialogPane)
                .map(cena -> (DialogPane) cena.getRoot())
                .findFirst()
                .ifPresent(painel -> {
                    recebido.set(new Dialogo(painel.getContentText(), List.copyOf(painel.getStyleClass())));
                    ((Button) painel.lookupButton(ButtonType.OK)).fire();
                }));
        botao.fire();
        assertNotNull(recebido.get(), "A ação deve mostrar um alerta.");
        return recebido.get();
    }

    private record Dialogo(String mensagem, List<String> estilos) {
    }
}
