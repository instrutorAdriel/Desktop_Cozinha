package com.sigec.system.sigec.Controllers;

import com.sigec.system.sigec.DAOS.FichaDAO;
import com.sigec.system.sigec.DAOS.FichaDAO.ItemFicha;
import com.sigec.system.sigec.DAOS.FichaDAO.ItemOpcao;
import com.sigec.system.sigec.DAOS.RelatorioInsumosDAO.Opcao;
import com.sigec.system.sigec.MainApplication;
import com.sigec.system.sigec.Utils.ButtonBorderLapAnimator;
import com.sigec.system.sigec.Utils.DropdownBorderLapAnimator;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.sql.SQLException;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class CadastroFichaController {

    @FXML private Label dataLabel, horaLabel, usuarioLabel, setaCadastro, setaEstoque;
    @FXML private Label lblResumoItens, lblItemSelecionado;
    @FXML private VBox submenuCadastro, submenuEstoque, loadingOverlay;
    @FXML private Button btnNavCadastro, btnNavEstoque, btnCadastrarFicha;

    @FXML private ChoiceBox<Opcao> cursoSelect;
    @FXML private ChoiceBox<String> situacaoSelect;
    @FXML private TextField txtNomeFicha, txtQuantidade, txtPesquisaItem;
    @FXML private TextArea txtModoPreparo;

    @FXML private ToggleButton tglInsumo, tglUtensilio;
    @FXML private ListView<ItemOpcao> listaItens;

    @FXML private TableView<ItemFicha> tabelaItensFicha;
    @FXML private TableColumn<ItemFicha, String> colTipo, colItem, colQuantidade;

    private final ObservableList<ItemFicha> itens = FXCollections.observableArrayList();
    private final ObservableList<ItemOpcao> fonteAtual = FXCollections.observableArrayList();
    private final FilteredList<ItemOpcao> filtrados = new FilteredList<>(fonteAtual, p -> true);
    private List<ItemOpcao> produtos = new ArrayList<>();
    private List<ItemOpcao> utensilios = new ArrayList<>();

    @FXML
    public void initialize() {
        iniciarRelogio();

        situacaoSelect.setItems(FXCollections.observableArrayList("Ativo", "Inativo"));
        situacaoSelect.setValue("Ativo");

        // Tipo (segmentado)
        ToggleGroup grupo = new ToggleGroup();
        tglInsumo.setToggleGroup(grupo);
        tglUtensilio.setToggleGroup(grupo);
        grupo.selectedToggleProperty().addListener((o, antigo, novo) -> {
            if (novo == null) { antigo.setSelected(true); return; } // nunca fica sem seleção
            trocarTipo();
        });

        // Pesquisa
        listaItens.setItems(filtrados);
        listaItens.setPlaceholder(new Label("Nenhum item encontrado"));
        txtPesquisaItem.textProperty().addListener((o, a, n) -> {
            String termo = normalizar(n);
            filtrados.setPredicate(i -> termo.isEmpty() || normalizar(i.nome()).contains(termo));
        });
        txtPesquisaItem.setOnKeyPressed(ev -> {
            if (ev.getCode() == KeyCode.DOWN && !filtrados.isEmpty()) {
                listaItens.requestFocus();
                listaItens.getSelectionModel().selectFirst();
            }
        });

        listaItens.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> {
            lblItemSelecionado.setText(n != null ? n.nome() : "Nenhum item selecionado");
            lblItemSelecionado.getStyleClass().setAll("label", n != null ? "form-label" : "section-subtitle");
        });

        listaItens.setOnMouseClicked(ev -> { if (ev.getClickCount() == 2) txtQuantidade.requestFocus(); });
        listaItens.setOnKeyPressed(ev -> { if (ev.getCode() == KeyCode.ENTER) txtQuantidade.requestFocus(); });

        // Quantidade: só números, Enter adiciona
        txtQuantidade.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().matches("\\d{0,7}") ? c : null));
        txtQuantidade.setOnAction(ev -> onAdicionarItem(null));

        // Tabela
        colTipo.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().tipo()));
        colItem.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().nome()));
        colQuantidade.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().quantidade() + ("Insumo".equals(c.getValue().tipo()) ? " " + c.getValue().unidade() : " un")));
        tabelaItensFicha.setItems(itens);
        tabelaItensFicha.setOnKeyPressed(ev -> { if (ev.getCode() == KeyCode.DELETE) onRemoverItem(null); });
        itens.addListener((ListChangeListener<ItemFicha>) c -> atualizarResumo());

        try {
            produtos = FichaDAO.listarProdutos();
            utensilios = FichaDAO.listarUtensilios();
        } catch (SQLException e) {
            alerta(Alert.AlertType.ERROR, "Erro", "Não foi possível carregar insumos/utensílios.");
            e.printStackTrace();
        }

        trocarTipo();
        carregarCursos();
    }

    private String tipoAtual() { return tglInsumo.isSelected() ? "Insumo" : "Utensílio"; }

    private void trocarTipo() {
        boolean insumo = tglInsumo.isSelected();
        fonteAtual.setAll(insumo ? produtos : utensilios);
        txtPesquisaItem.clear();
        txtPesquisaItem.setPromptText(insumo ? "🔍  Pesquisar insumo..." : "🔍  Pesquisar utensílio...");
        listaItens.getSelectionModel().clearSelection();
        Platform.runLater(txtPesquisaItem::requestFocus);
    }

    private static String normalizar(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase().trim();
    }

    private void carregarCursos() {
        try {
            cursoSelect.setItems(FXCollections.observableArrayList(FichaDAO.listarCursos()));
        } catch (SQLException e) {
            alerta(Alert.AlertType.ERROR, "Erro", "Não foi possível carregar os cursos.");
            e.printStackTrace();
        }
    }

    private void atualizarResumo() {
        long ins = itens.stream().filter(i -> "Insumo".equals(i.tipo())).count();
        lblResumoItens.setText(ins + " insumos • " + (itens.size() - ins) + " utensílios");
    }

    @FXML
    void onAdicionarItem(ActionEvent e) {
        ItemOpcao item = listaItens.getSelectionModel().getSelectedItem();
        String tipo = tipoAtual();
        if (item == null) { alerta(Alert.AlertType.WARNING, "Atenção", "Selecione um item na lista."); return; }

        String txt = txtQuantidade.getText();
        int qtd = (txt == null || txt.isBlank()) ? 0 : Integer.parseInt(txt);
        if (qtd <= 0) {
            alerta(Alert.AlertType.WARNING, "Atenção", "Informe uma quantidade maior que zero.");
            txtQuantidade.requestFocus();
            return;
        }

        if (itens.stream().anyMatch(i -> i.tipo().equals(tipo) && i.idItem() == item.id())) {
            alerta(Alert.AlertType.WARNING, "Atenção", "Este item já foi adicionado.");
            return;
        }

        itens.add(new ItemFicha(tipo, item.id(), item.nome(), qtd, item.unidade()));
        txtQuantidade.clear();
        txtPesquisaItem.clear();
        listaItens.getSelectionModel().clearSelection();
        txtPesquisaItem.requestFocus();
    }

    @FXML
    void onRemoverItem(ActionEvent e) {
        ItemFicha sel = tabelaItensFicha.getSelectionModel().getSelectedItem();
        if (sel == null) { alerta(Alert.AlertType.WARNING, "Atenção", "Selecione um item na tabela."); return; }
        itens.remove(sel);
    }

    @FXML
    void onCadastrarFicha(ActionEvent e) {
        String nome = txtNomeFicha.getText() != null ? txtNomeFicha.getText().trim() : "";
        Opcao curso = cursoSelect.getValue();

        if (nome.isEmpty() || curso == null) {
            alerta(Alert.AlertType.WARNING, "Campos obrigatórios", "Informe o nome da ficha e o curso.");
            return;
        }
        if (itens.isEmpty()) {
            alerta(Alert.AlertType.WARNING, "Atenção", "Adicione ao menos um insumo ou utensílio.");
            return;
        }

        String preparo = txtModoPreparo.getText();
        String situacao = "Ativo".equals(situacaoSelect.getValue()) ? "A" : "I";
        List<ItemFicha> copia = new ArrayList<>(itens);

        Task<Void> task = new Task<>() {
            @Override protected Void call() throws Exception {
                FichaDAO.cadastrarFicha(nome, preparo, null, situacao, curso.id(), copia);
                return null;
            }
        };
        task.setOnSucceeded(ev -> {
            mostrarLoading(false);
            alerta(Alert.AlertType.INFORMATION, "Sucesso", "Ficha '" + nome + "' cadastrada com sucesso!");
            onLimparFormulario(null);
        });
        task.setOnFailed(ev -> {
            mostrarLoading(false);
            task.getException().printStackTrace();
            alerta(Alert.AlertType.ERROR, "Erro", "Falha ao cadastrar a ficha: " + task.getException().getMessage());
        });

        mostrarLoading(true);
        Thread th = new Thread(task);
        th.setDaemon(true);
        th.start();
    }

    @FXML
    void onLimparFormulario(ActionEvent e) {
        txtNomeFicha.clear();
        txtModoPreparo.clear();
        txtQuantidade.clear();
        cursoSelect.setValue(null);
        situacaoSelect.setValue("Ativo");
        tglInsumo.setSelected(true);
        trocarTipo();
        itens.clear();
    }

    private void mostrarLoading(boolean v) {
        loadingOverlay.setVisible(v);
        loadingOverlay.setManaged(v);
        btnCadastrarFicha.setDisable(v);
    }

    private void alerta(Alert.AlertType tipo, String titulo, String msg) {
        Alert a = new Alert(tipo);
        a.setTitle(titulo);
        a.setHeaderText(null);
        a.setContentText(msg);
        a.showAndWait();
    }

    private void iniciarRelogio() {
        DateTimeFormatter fd = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        DateTimeFormatter fh = DateTimeFormatter.ofPattern("HH:mm:ss");
        Timeline t = new Timeline(new KeyFrame(Duration.seconds(1), ev -> {
            dataLabel.setText(LocalDate.now().format(fd));
            horaLabel.setText(LocalTime.now().format(fh));
        }));
        t.setCycleCount(Animation.INDEFINITE);
        t.play();
    }

    // ================= Navegação =================
    private void trocarTela(String fxml) {
        try { MainApplication.trocadorDeTelas(fxml); } catch (Exception ex) { ex.printStackTrace(); }
    }

    @FXML public void onClickHome(ActionEvent e) { trocarTela("homeTest.fxml"); }
    @FXML public void onClickRelatorio(ActionEvent e) { trocarTela("historico.fxml"); }
    @FXML public void onClickSolicitacoes(ActionEvent e) { trocarTela("solicitacoes-extras.fxml"); }
    @FXML public void botaoCalendarioAction(ActionEvent e) { trocarTela("calendario.fxml"); }
    @FXML public void onClickCadastroUsuario(ActionEvent e) { trocarTela("cadastro.fxml"); }
    @FXML public void onClickCadastroTurma(ActionEvent e) { trocarTela("cadastro-turma.fxml"); }
    @FXML public void onClickCadastroFicha(ActionEvent e) { trocarTela("cadastroFicha.fxml"); }
    @FXML public void botaoSairAction(ActionEvent e) { trocarTela("login.fxml"); }
    @FXML public void onClickInsumos(ActionEvent e) { trocarTela("lista-estoque.fxml"); }
    @FXML public void onClickUtensilios(ActionEvent e) { trocarTela("gestao-utensilios.fxml"); }

    @FXML
    public void toggleDropdownCadastro(ActionEvent e) {
        if (submenuCadastro == null) return;
        boolean exp = !submenuCadastro.isVisible();
        submenuCadastro.setVisible(exp);
        submenuCadastro.setManaged(exp);
        if (setaCadastro != null) setaCadastro.setText(exp ? "▲" : "▼");
        if (btnNavCadastro == null) return;
        if (exp) {
            ButtonBorderLapAnimator.animarDropdown(btnNavCadastro, submenuCadastro);
        } else {
            ButtonBorderLapAnimator.cancelarAnimacaoAtiva();
            btnNavCadastro.getStyleClass().remove("btn-dropdown-ativo");
            btnNavCadastro.setStyle(null);
            submenuCadastro.getStyleClass().remove("submenu-lateral-ativo");
            submenuCadastro.setStyle(null);
        }
    }

    @FXML
    public void toggleDropdownEstoque(ActionEvent e) {
        if (submenuEstoque == null || btnNavEstoque == null) return;
        boolean exp = !submenuEstoque.isVisible();
        if (setaEstoque != null) setaEstoque.setText(exp ? "▲" : "▼");
        if (exp) {
            submenuEstoque.setVisible(true);
            submenuEstoque.setManaged(true);
            DropdownBorderLapAnimator.animarDropdown(btnNavEstoque, submenuEstoque);
        } else {
            ButtonBorderLapAnimator.cancelarAnimacaoAtiva();
            btnNavEstoque.getStyleClass().remove("btn-dropdown-ativo");
            btnNavEstoque.setStyle(null);
            submenuEstoque.getStyleClass().remove("submenu-lateral-ativo");
            submenuEstoque.setStyle(null);
            submenuEstoque.setVisible(false);
            submenuEstoque.setManaged(false);
        }
    }
}
