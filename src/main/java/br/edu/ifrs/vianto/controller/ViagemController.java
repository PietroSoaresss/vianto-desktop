package br.edu.ifrs.vianto.controller;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;
import java.util.function.LongFunction;

import br.edu.ifrs.vianto.model.Motorista;
import br.edu.ifrs.vianto.model.StatusViagem;
import br.edu.ifrs.vianto.model.Veiculo;
import br.edu.ifrs.vianto.model.Viagem;
import br.edu.ifrs.vianto.service.MotoristaService;
import br.edu.ifrs.vianto.service.RegraNegocioException;
import br.edu.ifrs.vianto.service.VeiculoService;
import br.edu.ifrs.vianto.service.ViagemService;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

public final class ViagemController {
    private static final DateTimeFormatter DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ViagemService viagens;
    private final MotoristaService motoristas;
    private final VeiculoService veiculos;
    private final ObservableList<Viagem> resultados = FXCollections.observableArrayList();

    @FXML
    private TextField origem;
    @FXML
    private TextField destino;
    @FXML
    private DatePicker data;
    @FXML
    private ComboBox<Motorista> motorista;
    @FXML
    private ComboBox<Veiculo> veiculo;
    @FXML
    private Button criar;
    @FXML
    private TextField pesquisa;
    @FXML
    private ComboBox<FiltroStatus> filtroStatus;
    @FXML
    private Label resumo;
    @FXML
    private TableView<Viagem> historico;
    @FXML
    private TableColumn<Viagem, String> colunaData;
    @FXML
    private TableColumn<Viagem, String> colunaOrigem;
    @FXML
    private TableColumn<Viagem, String> colunaDestino;
    @FXML
    private TableColumn<Viagem, String> colunaMotorista;
    @FXML
    private TableColumn<Viagem, String> colunaVeiculo;
    @FXML
    private TableColumn<Viagem, String> colunaStatus;
    @FXML
    private Button iniciar;
    @FXML
    private Button finalizar;
    @FXML
    private Button cancelar;

    public ViagemController(ViagemService viagens, MotoristaService motoristas, VeiculoService veiculos) {
        this.viagens = viagens;
        this.motoristas = motoristas;
        this.veiculos = veiculos;
    }

    @FXML
    private void initialize() {
        coluna(colunaData, viagem -> DATA_BR.format(viagem.getData()));
        coluna(colunaOrigem, Viagem::getOrigem);
        coluna(colunaDestino, Viagem::getDestino);
        coluna(colunaMotorista, viagem -> viagem.getMotorista().getNome());
        coluna(colunaVeiculo, viagem -> viagem.getVeiculo().getPlaca());
        coluna(colunaStatus, viagem -> rotulo(viagem.getStatus()));
        historico.setItems(resultados);

        data.setValue(LocalDate.now());
        BooleanBinding faltamRecursos = motorista.valueProperty().isNull().or(veiculo.valueProperty().isNull());
        criar.disableProperty().bind(faltamRecursos);

        var semViagem = historico.getSelectionModel().selectedItemProperty().isNull();
        iniciar.disableProperty().bind(semViagem);
        finalizar.disableProperty().bind(semViagem);
        cancelar.disableProperty().bind(semViagem);

        filtroStatus.getItems().add(new FiltroStatus(null));
        for (StatusViagem status : StatusViagem.values()) {
            filtroStatus.getItems().add(new FiltroStatus(status));
        }
        filtroStatus.getSelectionModel().selectFirst();
        filtroStatus.valueProperty().addListener((obs, anterior, atual) -> executar(this::filtrar));
        pesquisa.textProperty().addListener((obs, anterior, atual) -> executar(this::filtrar));

        executar(() -> {
            motorista.getItems().setAll(motoristas.pesquisar("").stream().filter(Motorista::isAtivo).toList());
            veiculo.getItems().setAll(veiculos.pesquisar("").stream().filter(Veiculo::isAtivo).toList());
            recarregar(null);
        });
    }

    @FXML
    private void criar() {
        executar(() -> {
            Viagem criada = viagens.cadastrar(origem.getText(), destino.getText(), data.getValue(),
                    motorista.getValue().getId(), veiculo.getValue().getId());
            origem.clear();
            destino.clear();
            data.setValue(LocalDate.now());
            motorista.setValue(null);
            veiculo.setValue(null);
            recarregar(criada.getId());
            alertar(Alert.AlertType.INFORMATION, "Viagem criada como planejada.");
        });
    }

    @FXML
    private void iniciar() {
        transicionar(viagens::iniciar, "Viagem iniciada.");
    }

    @FXML
    private void finalizar() {
        transicionar(viagens::finalizar, "Viagem finalizada.");
    }

    @FXML
    private void cancelar() {
        transicionar(viagens::cancelar, "Viagem cancelada.");
    }

    private void transicionar(LongFunction<Viagem> operacao, String mensagem) {
        Viagem selecionada = historico.getSelectionModel().getSelectedItem();
        executar(() -> {
            Viagem atualizada = operacao.apply(selecionada.getId());
            recarregar(atualizada.getId());
            alertar(Alert.AlertType.INFORMATION, mensagem);
        });
    }

    private void recarregar(Long selecionarId) {
        List<Viagem> todas = viagens.pesquisar(null, null);
        var totais = todas.stream().collect(groupingBy(Viagem::getStatus, counting()));
        resumo.setText("Planejadas: %d  ·  Em andamento: %d  ·  Finalizadas: %d  ·  Canceladas: %d".formatted(
                totais.getOrDefault(StatusViagem.PLANEJADA, 0L),
                totais.getOrDefault(StatusViagem.EM_ANDAMENTO, 0L),
                totais.getOrDefault(StatusViagem.FINALIZADA, 0L),
                totais.getOrDefault(StatusViagem.CANCELADA, 0L)));

        if (pesquisa.getText().isBlank() && statusSelecionado() == null) {
            resultados.setAll(todas);
        } else {
            filtrar();
        }
        if (selecionarId != null) {
            historico.getSelectionModel().clearSelection();
            resultados.stream()
                    .filter(viagem -> viagem.getId().equals(selecionarId))
                    .findFirst()
                    .ifPresent(historico.getSelectionModel()::select);
        }
    }

    private void filtrar() {
        historico.getSelectionModel().clearSelection();
        resultados.setAll(viagens.pesquisar(pesquisa.getText(), statusSelecionado()));
    }

    private StatusViagem statusSelecionado() {
        FiltroStatus filtro = filtroStatus.getValue();
        return filtro == null ? null : filtro.status();
    }

    private void executar(Runnable operacao) {
        try {
            operacao.run();
        } catch (RegraNegocioException falha) {
            alertar(Alert.AlertType.WARNING, falha.getMessage());
        } catch (RuntimeException falha) {
            System.getLogger(ViagemController.class.getName())
                    .log(System.Logger.Level.ERROR, "Falha na tela de viagens.", falha);
            alertar(Alert.AlertType.ERROR, "Ocorreu um erro. Reabra a tela de Viagens para atualizar o histórico.");
        }
    }

    private void alertar(Alert.AlertType tipo, String mensagem) {
        var alerta = new Alert(tipo, mensagem);
        alerta.setTitle("Viagens");
        alerta.setHeaderText(null);
        if (historico.getScene() != null) {
            alerta.initOwner(historico.getScene().getWindow());
        }
        alerta.showAndWait();
    }

    private static void coluna(TableColumn<Viagem, String> coluna, Function<Viagem, String> valor) {
        coluna.setCellValueFactory(celula -> new ReadOnlyObjectWrapper<>(valor.apply(celula.getValue())));
    }

    private static String rotulo(StatusViagem status) {
        return switch (status) {
            case PLANEJADA -> "Planejada";
            case EM_ANDAMENTO -> "Em andamento";
            case FINALIZADA -> "Finalizada";
            case CANCELADA -> "Cancelada";
        };
    }

    private record FiltroStatus(StatusViagem status) {
        @Override
        public String toString() {
            return status == null ? "Todos os status" : rotulo(status);
        }
    }
}
