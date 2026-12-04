package br.edu.ifrs.vianto.controller;

import java.io.IOException;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.layout.BorderPane;

public final class PrincipalController {
    @FXML
    private BorderPane janela;

    @FXML
    private void initialize() throws IOException {
        mostrarInicio();
    }

    @FXML
    private void mostrarInicio() throws IOException {
        janela.setCenter(FXMLLoader.load(getClass().getResource("/br/edu/ifrs/vianto/view/inicio.fxml")));
    }
}
