package br.edu.ifrs.vianto;

import java.io.IOException;
import java.nio.file.Path;

import br.edu.ifrs.vianto.controller.PrincipalController;
import br.edu.ifrs.vianto.repository.BancoDados;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.stage.Stage;

public final class ViantoApplication extends Application {
    private BancoDados banco;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage janela) throws IOException {
        try {
            String configurado = System.getenv("VIANTO_DB_PATH");
            Path caminho = configurado == null || configurado.isBlank()
                    ? Path.of("data", "vianto.sqlite")
                    : Path.of(configurado);
            banco = BancoDados.abrir(caminho);
        } catch (IOException | RuntimeException falha) {
            System.getLogger(ViantoApplication.class.getName())
                    .log(System.Logger.Level.ERROR, "Falha ao abrir o SQLite.", falha);
            var alerta = new Alert(Alert.AlertType.ERROR);
            alerta.setTitle("Vianto Desktop");
            alerta.setHeaderText("Não foi possível abrir o banco local.");
            alerta.setContentText("Verifique se o caminho do arquivo é válido e se a pasta permite gravação.");
            alerta.showAndWait();
            Platform.exit();
            return;
        }

        var carregador = new FXMLLoader(ViantoApplication.class.getResource("view/principal.fxml"));
        carregador.setControllerFactory(tipo -> new PrincipalController(banco));
        Parent raiz = carregador.load();
        janela.setTitle("Vianto Desktop");
        janela.getIcons().add(new Image(ViantoApplication.class.getResource("images/vianto-logo.png").toExternalForm()));
        janela.setMinWidth(900);
        janela.setMinHeight(520);
        janela.setScene(new Scene(raiz, 1000, 620));
        janela.show();
    }

    @Override
    public void stop() {
        if (banco != null) {
            banco.close();
        }
    }
}
