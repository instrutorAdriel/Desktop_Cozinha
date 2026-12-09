package com.sigec.system.sigec.Controllers;

import com.sigec.system.sigec.DAOS.ExcluirContaDAO;
import com.sigec.system.sigec.DAOS.ExcluirContaDAO.Conta;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextField;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

public class ExcluirContaController {

    @FXML private Label dataLabel, horaLabel, lblLoading, lblResumoAtivas, lblResumoInativas;
    @FXML private VBox loadingOverlay;
    @FXML private TextField txtPesquisarAtivas, txtPesquisarInativas;
    @FXML private ListView<Conta> listaAtivas, listaInativas;
    @FXML private Button btnInativar, btnAtivar;

    private static final DateTimeFormatter FMT_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FMT_HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    private boolean carregado;
    private final ExcluirContaDAO dao = new ExcluirContaDAO();
    private final ObservableList<Conta> ativas = FXCollections.observableArrayList();
    private final ObservableList<Conta> inativas = FXCollections.observableArrayList();

    @FXML
    private void initialize() {
        iniciarRelogio();
        configurarLista(listaAtivas, ativas, txtPesquisarAtivas, lblResumoAtivas, btnInativar);
        configurarLista(listaInativas, inativas, txtPesquisarInativas, lblResumoInativas, btnAtivar);

        // initialize() roda dentro de FXMLLoader.load(), antes da tela entrar na cena e com a tela
        // anterior ainda visível/animando. Os dados só são carregados quando a tela é anexada.
        loadingOverlay.sceneProperty().addListener((o, antiga, cena) -> {
            if (cena != null && !carregado) {
                carregado = true;
                Platform.runLater(this::carregar);
            }
        });
        if (loadingOverlay.getScene() != null && !carregado) {
            carregado = true;
            Platform.runLater(this::carregar);
        }
    }

    // ---------- UI ----------

    private void iniciarRelogio() {
        Timeline relogio = new Timeline(new KeyFrame(Duration.seconds(1), e -> atualizarRelogio()));
        relogio.setCycleCount(Timeline.INDEFINITE);
        atualizarRelogio();
        relogio.play();
        horaLabel.sceneProperty().addListener((o, antiga, nova) -> {
            if (nova == null) {
                relogio.stop();
            }
        });
    }

    private void atualizarRelogio() {
        LocalDateTime agora = LocalDateTime.now();
        dataLabel.setText(agora.format(FMT_DATA));
        horaLabel.setText(agora.format(FMT_HORA));
    }

    private void configurarLista(ListView<Conta> lv, ObservableList<Conta> origem, TextField busca,
                                 Label resumo, Button acao) {
        FilteredList<Conta> filtrada = new FilteredList<>(origem, c -> true);
        busca.textProperty().addListener((o, a, texto) -> {
            String q = texto == null ? "" : texto.trim().toLowerCase();
            filtrada.setPredicate(c -> q.isEmpty()
                    || c.nome().toLowerCase().contains(q)
                    || c.email().toLowerCase().contains(q));
        });
        lv.setItems(filtrada);
        lv.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        lv.setPlaceholder(new Label("Nenhuma conta encontrada"));
        lv.getSelectionModel().getSelectedItems().addListener((javafx.collections.ListChangeListener<Conta>) ch -> {
            int n = lv.getSelectionModel().getSelectedItems().size();
            resumo.setText(n == 0 ? "Nenhuma selecionada" : n + (n == 1 ? " conta selecionada" : " contas selecionadas"));
        });
        acao.disableProperty().bind(lv.getSelectionModel().selectedItemProperty().isNull());
    }

    private void aplicar(List<List<Conta>> r) {
        ativas.setAll(r.get(0));
        inativas.setAll(r.get(1));
    }

    private void setLoading(boolean on) {
        loadingOverlay.setManaged(on);
        loadingOverlay.setVisible(on);
    }

    private void erro(Throwable t) {
        Alert a = new Alert(Alert.AlertType.ERROR);
        a.setTitle("Erro");
        a.setHeaderText(null);
        a.setContentText("Falha na operação: " + (t == null ? "desconhecida" : t.getMessage()));
        a.showAndWait();
    }

    // ---------- Dados ----------

    private <T> void async(String msg, Callable<T> job, Consumer<T> onOk) {
        lblLoading.setText(msg);
        setLoading(true);
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return job.call();
            }
        };
        task.setOnSucceeded(e -> {
            setLoading(false);
            onOk.accept(task.getValue());
        });
        task.setOnFailed(e -> {
            setLoading(false);
            erro(task.getException());
        });
        Thread th = new Thread(task, "excluir-conta-db");
        th.setDaemon(true);
        th.start();
    }

    private List<List<Conta>> buscar() throws Exception {
        return List.of(dao.listar(true), dao.listar(false));
    }

    private void carregar() {
        async("Carregando contas...", this::buscar, this::aplicar);
    }

    private void executar(ListView<Conta> lv, boolean ativar) {
        List<Integer> ids = lv.getSelectionModel().getSelectedItems().stream().map(Conta::id).toList();
        if (ids.isEmpty()) {
            return;
        }
        Alert conf = new Alert(Alert.AlertType.CONFIRMATION,
                "Deseja " + (ativar ? "reativar " : "inativar ") + ids.size() + " conta(s)?",
                ButtonType.YES, ButtonType.NO);
        conf.setTitle("Confirmação");
        conf.setHeaderText(null);
        if (conf.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) {
            return;
        }
        async(ativar ? "Reativando contas..." : "Inativando contas...", () -> {
            dao.alterarStatus(ids, ativar);
            return buscar();
        }, this::aplicar);
    }

    // ---------- Handlers FXML ----------

    @FXML private void onInativar() { executar(listaAtivas, false); }

    @FXML private void onAtivar() { executar(listaInativas, true); }

    @FXML private void onDesmarcarAtivas() { listaAtivas.getSelectionModel().clearSelection(); }

    @FXML private void onDesmarcarInativas() { listaInativas.getSelectionModel().clearSelection(); }
}