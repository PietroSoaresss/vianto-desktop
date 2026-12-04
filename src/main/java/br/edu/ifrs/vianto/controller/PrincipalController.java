package br.edu.ifrs.vianto.controller;

import java.io.IOException;

import br.edu.ifrs.vianto.repository.BancoDados;
import br.edu.ifrs.vianto.service.MotoristaService;
import br.edu.ifrs.vianto.service.VeiculoService;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.layout.BorderPane;

public final class PrincipalController {
    private final MotoristaService motoristas;
    private final VeiculoService veiculos;

    @FXML
    private BorderPane janela;

    public PrincipalController(BancoDados banco) {
        motoristas = new MotoristaService(banco);
        veiculos = new VeiculoService(banco);
    }

    @FXML
    private void initialize() throws IOException {
        mostrarInicio();
    }

    @FXML
    private void mostrarInicio() throws IOException {
        mostrar("inicio.fxml");
    }

    @FXML
    private void mostrarMotoristas() throws IOException {
        mostrar("motoristas.fxml");
    }

    @FXML
    private void mostrarVeiculos() throws IOException {
        mostrar("veiculos.fxml");
    }

    private void mostrar(String tela) throws IOException {
        var carregador = new FXMLLoader(getClass().getResource("/br/edu/ifrs/vianto/view/" + tela));
        carregador.setControllerFactory(this::criarController);
        janela.setCenter(carregador.load());
    }

    private Object criarController(Class<?> tipo) {
        if (tipo == MotoristaController.class) {
            return new MotoristaController(motoristas);
        }
        if (tipo == VeiculoController.class) {
            return new VeiculoController(veiculos);
        }
        throw new IllegalArgumentException("Controller sem fábrica: " + tipo.getName());
    }
}
