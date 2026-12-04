package br.edu.ifrs.vianto.controller;

import br.edu.ifrs.vianto.model.Veiculo;
import br.edu.ifrs.vianto.service.RegraNegocioException;
import br.edu.ifrs.vianto.service.VeiculoService;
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

public final class VeiculoController {
    private final VeiculoService servico;
    private final ObservableList<Veiculo> veiculos = FXCollections.observableArrayList();

    @FXML
    private TextField pesquisa;
    @FXML
    private Label resumo;
    @FXML
    private TableView<Veiculo> tabela;
    @FXML
    private TableColumn<Veiculo, Long> colunaId;
    @FXML
    private TableColumn<Veiculo, String> colunaPlaca;
    @FXML
    private TableColumn<Veiculo, String> colunaModelo;
    @FXML
    private TableColumn<Veiculo, String> colunaStatus;
    @FXML
    private Label tituloFormulario;
    @FXML
    private TextField placa;
    @FXML
    private TextField modelo;
    @FXML
    private CheckBox ativo;
    @FXML
    private Button excluir;

    public VeiculoController(VeiculoService servico) {
        this.servico = servico;
    }

    @FXML
    private void initialize() {
        colunaId.setCellValueFactory(dados -> new ReadOnlyObjectWrapper<>(dados.getValue().getId()));
        colunaPlaca.setCellValueFactory(dados -> new ReadOnlyObjectWrapper<>(dados.getValue().getPlaca()));
        colunaModelo.setCellValueFactory(dados -> new ReadOnlyObjectWrapper<>(dados.getValue().getModelo()));
        colunaStatus.setCellValueFactory(dados ->
                new ReadOnlyObjectWrapper<>(dados.getValue().isAtivo() ? "Ativo" : "Inativo"));
        tabela.setItems(veiculos);

        var selecionado = tabela.getSelectionModel().selectedItemProperty();
        selecionado.addListener((obs, anterior, atual) -> preencher(atual));
        excluir.disableProperty().bind(selecionado.isNull());
        tituloFormulario.textProperty().bind(
                Bindings.when(selecionado.isNull()).then("Novo veículo").otherwise("Editar veículo"));
        resumo.textProperty().bind(Bindings.createStringBinding(() -> "%d veículo(s) · %d ativo(s)".formatted(
                veiculos.size(), veiculos.stream().filter(Veiculo::isAtivo).count()), veiculos));
        pesquisa.textProperty().addListener((obs, anterior, termo) -> executar(this::recarregar));

        executar(this::recarregar);
    }

    @FXML
    private void novo() {
        tabela.getSelectionModel().clearSelection();
        preencher(null);
        placa.requestFocus();
    }

    @FXML
    private void salvar() {
        Veiculo selecionado = tabela.getSelectionModel().getSelectedItem();
        executar(() -> {
            Veiculo salvo = selecionado == null
                    ? servico.cadastrar(placa.getText(), modelo.getText(), ativo.isSelected())
                    : servico.atualizar(selecionado.getId(), placa.getText(), modelo.getText(), ativo.isSelected());
            recarregar();
            veiculos.stream()
                    .filter(veiculo -> veiculo.getId().equals(salvo.getId()))
                    .findFirst()
                    .ifPresentOrElse(tabela.getSelectionModel()::select, this::novo);
            alertar(Alert.AlertType.INFORMATION, "Veículo " + salvo.getPlaca() + " salvo.");
        });
    }

    @FXML
    private void excluir() {
        Veiculo selecionado = tabela.getSelectionModel().getSelectedItem();
        if (selecionado == null) {
            return;
        }
        var confirmacao = new Alert(Alert.AlertType.CONFIRMATION,
                "Excluir o veículo " + selecionado + "? Esta ação não pode ser desfeita.",
                ButtonType.YES, ButtonType.NO);
        confirmacao.setHeaderText("Confirmar exclusão");
        if (tabela.getScene() != null) {
            confirmacao.initOwner(tabela.getScene().getWindow());
        }
        if (confirmacao.showAndWait().filter(ButtonType.YES::equals).isPresent()) {
            executar(() -> {
                servico.excluir(selecionado.getId());
                recarregar();
                novo();
            });
        }
    }

    private void recarregar() {
        veiculos.setAll(servico.pesquisar(pesquisa.getText()));
    }

    private void preencher(Veiculo veiculo) {
        placa.setText(veiculo == null ? "" : veiculo.getPlaca());
        modelo.setText(veiculo == null ? "" : veiculo.getModelo());
        ativo.setSelected(veiculo == null || veiculo.isAtivo());
    }

    private void executar(Runnable operacao) {
        try {
            operacao.run();
        } catch (RegraNegocioException falha) {
            alertar(Alert.AlertType.WARNING, falha.getMessage());
        } catch (RuntimeException falha) {
            System.getLogger(VeiculoController.class.getName())
                    .log(System.Logger.Level.ERROR, "Falha na tela de veículos.", falha);
            alertar(Alert.AlertType.ERROR, "Não foi possível concluir a operação. Tente novamente.");
        }
    }

    private void alertar(Alert.AlertType tipo, String mensagem) {
        var alerta = new Alert(tipo, mensagem);
        alerta.setHeaderText(null);
        alerta.setTitle("Veículos");
        if (tabela.getScene() != null) {
            alerta.initOwner(tabela.getScene().getWindow());
        }
        alerta.showAndWait();
    }
}
