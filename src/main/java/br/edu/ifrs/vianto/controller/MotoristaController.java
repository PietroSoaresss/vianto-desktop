package br.edu.ifrs.vianto.controller;

import br.edu.ifrs.vianto.model.Motorista;
import br.edu.ifrs.vianto.service.MotoristaService;
import br.edu.ifrs.vianto.service.RegraNegocioException;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

public final class MotoristaController {
    private final MotoristaService servico;
    private final ObservableList<Motorista> motoristas = FXCollections.observableArrayList();

    @FXML
    private TextField pesquisa;
    @FXML
    private Label resumo;
    @FXML
    private TableView<Motorista> tabela;
    @FXML
    private TableColumn<Motorista, Long> colunaId;
    @FXML
    private TableColumn<Motorista, String> colunaNome;
    @FXML
    private TableColumn<Motorista, String> colunaIdentificacao;
    @FXML
    private TableColumn<Motorista, String> colunaStatus;
    @FXML
    private Label tituloFormulario;
    @FXML
    private TextField nome;
    @FXML
    private TextField identificacao;
    @FXML
    private CheckBox ativo;
    @FXML
    private Button excluir;

    public MotoristaController(MotoristaService servico) {
        this.servico = servico;
    }

    @FXML
    private void initialize() {
        colunaId.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getId()));
        colunaNome.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getNome()));
        colunaIdentificacao.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getIdentificacao()));
        colunaStatus.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().isAtivo() ? "Ativo" : "Inativo"));
        tabela.setItems(motoristas);

        var selecionado = tabela.getSelectionModel().selectedItemProperty();
        selecionado.addListener((obs, anterior, atual) -> preencher(atual));
        excluir.disableProperty().bind(selecionado.isNull());
        tituloFormulario.textProperty().bind(
                Bindings.when(selecionado.isNull()).then("Novo motorista").otherwise("Editar motorista"));
        resumo.textProperty().bind(Bindings.createStringBinding(() -> "%d motorista(s) · %d ativo(s)".formatted(
                motoristas.size(), motoristas.stream().filter(Motorista::isAtivo).count()), motoristas));
        pesquisa.textProperty().addListener((obs, anterior, termo) -> executar(this::recarregar));

        executar(this::recarregar);
    }

    @FXML
    private void novo() {
        tabela.getSelectionModel().clearSelection();
        preencher(null);
        nome.requestFocus();
    }

    @FXML
    private void salvar() {
        Motorista selecionado = tabela.getSelectionModel().getSelectedItem();
        executar(() -> {
            Motorista salvo = selecionado == null
                    ? servico.cadastrar(nome.getText(), identificacao.getText(), ativo.isSelected())
                    : servico.atualizar(selecionado.getId(), nome.getText(), identificacao.getText(), ativo.isSelected());
            recarregar();
            motoristas.stream()
                    .filter(m -> m.getId().equals(salvo.getId()))
                    .findFirst()
                    .ifPresentOrElse(tabela.getSelectionModel()::select, this::novo);
            alertar(Alert.AlertType.INFORMATION, "Motorista " + salvo.getNome() + " salvo.");
        });
    }

    @FXML
    private void excluir() {
        Motorista selecionado = tabela.getSelectionModel().getSelectedItem();
        if (selecionado == null) {
            return;
        }
        var confirmacao = new Alert(Alert.AlertType.CONFIRMATION,
                "Excluir o motorista " + selecionado + "? Esta ação não pode ser desfeita.",
                ButtonType.YES, ButtonType.NO);
        confirmacao.setHeaderText("Confirmar exclusão");
        confirmacao.initOwner(tabela.getScene().getWindow());
        if (confirmacao.showAndWait().filter(ButtonType.YES::equals).isPresent()) {
            executar(() -> {
                servico.excluir(selecionado.getId());
                recarregar();
                novo();
            });
        }
    }

    private void recarregar() {
        motoristas.setAll(servico.pesquisar(pesquisa.getText()));
    }

    private void preencher(Motorista motorista) {
        nome.setText(motorista == null ? "" : motorista.getNome());
        identificacao.setText(motorista == null ? "" : motorista.getIdentificacao());
        ativo.setSelected(motorista == null || motorista.isAtivo());
    }

    private void executar(Runnable operacao) {
        try {
            operacao.run();
        } catch (RegraNegocioException falha) {
            alertar(Alert.AlertType.WARNING, falha.getMessage());
        } catch (RuntimeException falha) {
            System.getLogger(MotoristaController.class.getName())
                    .log(System.Logger.Level.ERROR, "Falha na tela de motoristas.", falha);
            alertar(Alert.AlertType.ERROR, "Não foi possível concluir a operação. Tente novamente.");
        }
    }

    private void alertar(Alert.AlertType tipo, String mensagem) {
        var alerta = new Alert(tipo, mensagem);
        alerta.setHeaderText(null);
        alerta.setTitle("Motoristas");
        if (tabela.getScene() != null) {
            alerta.initOwner(tabela.getScene().getWindow());
        }
        alerta.showAndWait();
    }
}
