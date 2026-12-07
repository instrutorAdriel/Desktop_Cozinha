package com.sigec.system.sigec.Controllers;

import com.sigec.system.sigec.DAOS.RelatorioInsumosDAO;
import com.sigec.system.sigec.DAOS.RelatorioInsumosDAO.Opcao;
import com.sigec.system.sigec.DAOS.SolicitacaoDAO;
import com.sigec.system.sigec.MainApplication;
import com.sigec.system.sigec.Utils.ButtonBorderLapAnimator;
import com.sigec.system.sigec.Utils.DropdownBorderLapAnimator;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class SolicitacoesController {

    // Opções "coringa" dos filtros (id 0 = sem filtro)
    private static final Opcao TODAS_UNIDADES = new Opcao(0, "Todas");
    private static final Opcao TODOS_CURSOS = new Opcao(0, "Todos");

    private final RelatorioInsumosDAO relatorioDAO = new RelatorioInsumosDAO();

    @FXML private Label dataLabel;
    @FXML private Label horaLabel;
    @FXML private Label usuarioLabel;
    @FXML private VBox submenuCadastro;
    @FXML private Label setaCadastro;
    @FXML private Button btnNavCadastro;
    @FXML private TextField txtPesquisa;
    @FXML private ChoiceBox<String> cbStatusFiltro;
    @FXML private TableView<SolicitacaoMock> tabelaSolicitacoes;
    @FXML private TableColumn<SolicitacaoMock, String> colData;
    @FXML private TableColumn<SolicitacaoMock, String> colSolicitante;
    @FXML private TableColumn<SolicitacaoMock, String> colTurma;
    @FXML private TableColumn<SolicitacaoMock, String> colInsumo;
    @FXML private TableColumn<SolicitacaoMock, String> colQtd;
    @FXML private TableColumn<SolicitacaoMock, String> colJustificativa;
    @FXML private TableColumn<SolicitacaoMock, String> colStatus;
    @FXML private VBox submenuEstoque;
    @FXML private Label setaEstoque;
    @FXML private Button btnNavEstoque;

    @FXML private ChoiceBox<Opcao> cbUnidade;
    @FXML private ChoiceBox<Opcao> cbCurso;

    private final ObservableList<SolicitacaoMock> listaSolicitacoes = FXCollections.observableArrayList();
    private FilteredList<SolicitacaoMock> filteredData;

    @FXML
    public void initialize() {
        iniciarRelogio();
        usuarioLabel.setText("Administrador");

        configurarTabela();
        configurarFiltroEBusca();

        cbStatusFiltro.setItems(FXCollections.observableArrayList("Todos", "Pendente", "Aprovado", "Recusado"));
        cbStatusFiltro.setValue("Todos");

        cbUnidade.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> onUnidadeSelecionada(n));
        cbCurso.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> aplicarFiltros());
        cbStatusFiltro.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> aplicarFiltros());

        carregarDadosDoBanco();
        carregarUnidades();
    }

    // ==================================================================
    // Tabela e filtros
    // ==================================================================
    private void configurarTabela() {
        colData.setCellValueFactory(new PropertyValueFactory<>("data"));
        colSolicitante.setCellValueFactory(new PropertyValueFactory<>("solicitante"));
        colTurma.setCellValueFactory(new PropertyValueFactory<>("turma"));
        colInsumo.setCellValueFactory(new PropertyValueFactory<>("insumo"));
        colQtd.setCellValueFactory(new PropertyValueFactory<>("quantidade"));
        colJustificativa.setCellValueFactory(new PropertyValueFactory<>("justificativa"));
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
    }

    private void configurarFiltroEBusca() {
        filteredData = new FilteredList<>(listaSolicitacoes, p -> true);
        SortedList<SolicitacaoMock> sortedData = new SortedList<>(filteredData);
        sortedData.comparatorProperty().bind(tabelaSolicitacoes.comparatorProperty());
        tabelaSolicitacoes.setItems(sortedData);
    }

    // Filtros em cascata: Unidade -> Curso
    private void carregarUnidades() {
        try {
            List<Opcao> unidades = new ArrayList<>(relatorioDAO.listarUnidades());
            if (unidades.size() > 1) {
                unidades.add(0, TODAS_UNIDADES);
            }
            cbUnidade.setItems(FXCollections.observableArrayList(unidades));

            if (unidades.isEmpty()) {
                onUnidadeSelecionada(null);
            } else {
                cbUnidade.getSelectionModel().selectFirst(); // dispara onUnidadeSelecionada
            }
        } catch (SQLException e) {
            exibirAlerta(Alert.AlertType.ERROR, "Erro", "Não foi possível carregar as unidades.");
            e.printStackTrace();
        }
    }

    private void onUnidadeSelecionada(Opcao unidade) {
        List<Opcao> cursos = new ArrayList<>();
        cursos.add(TODOS_CURSOS);

        if (unidade != null && unidade.id() > 0) {
            try {
                cursos.addAll(relatorioDAO.listarCursosPorUnidade(unidade.id()));
            } catch (SQLException e) {
                exibirAlerta(Alert.AlertType.ERROR, "Erro", "Não foi possível carregar os cursos da unidade.");
                e.printStackTrace();
            }
        }

        cbCurso.setItems(FXCollections.observableArrayList(cursos));
        cbCurso.getSelectionModel().select(TODOS_CURSOS);
        cbCurso.setDisable(cursos.size() <= 1);
        aplicarFiltros();
    }

    private void aplicarFiltros() {
        if (filteredData == null) return;

        String textoBusca = txtPesquisa != null && txtPesquisa.getText() != null
                ? txtPesquisa.getText().toLowerCase().trim() : "";
        String status = cbStatusFiltro.getValue();
        int idUnidade = cbUnidade.getValue() != null ? cbUnidade.getValue().id() : 0;
        int idCurso = cbCurso.getValue() != null ? cbCurso.getValue().id() : 0;

        filteredData.setPredicate(s -> {
            if (idUnidade > 0 && s.getIdUnidade() != idUnidade) return false;
            if (idCurso > 0 && s.getIdCurso() != idCurso) return false;
            if (status != null && !status.equals("Todos") && !s.getStatus().equalsIgnoreCase(status)) return false;

            if (!textoBusca.isEmpty()) {
                return (s.getInsumo() != null && s.getInsumo().toLowerCase().contains(textoBusca))
                        || (s.getSolicitante() != null && s.getSolicitante().toLowerCase().contains(textoBusca));
            }
            return true;
        });
    }

    private void carregarDadosDoBanco() {
        listaSolicitacoes.setAll(SolicitacaoDAO.listarTodasSolicitacoes());
        aplicarFiltros();
    }

    private void iniciarRelogio() {
        DateTimeFormatter formatadorData = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        DateTimeFormatter formatadorHora = DateTimeFormatter.ofPattern("HH:mm:ss");

        Timeline timeline = new Timeline(new KeyFrame(Duration.seconds(1), event -> {
            dataLabel.setText(LocalDate.now().format(formatadorData));
            horaLabel.setText(LocalTime.now().format(formatadorHora));
        }));
        timeline.setCycleCount(Animation.INDEFINITE);
        timeline.play();
    }

    // ==================================================================
    // Ações
    // ==================================================================
    @FXML
    void onFiltrarClick(ActionEvent event) {
        aplicarFiltros();
    }

    @FXML
    void onAtualizarClick(ActionEvent event) {
        carregarDadosDoBanco();
    }

    @FXML
    void onAprovarClick(ActionEvent event) {
        alterarStatus("A", "Aprovado", Alert.AlertType.INFORMATION, "Sucesso", "APROVADA");
    }

    @FXML
    void onRecusarClick(ActionEvent event) {
        alterarStatus("R", "Recusado", Alert.AlertType.WARNING, "Recusado", "RECUSADA");
    }

    private void alterarStatus(String codigo, String statusNovo, Alert.AlertType tipoAlerta,
                               String titulo, String acao) {
        SolicitacaoMock selecionada = tabelaSolicitacoes.getSelectionModel().getSelectedItem();

        if (selecionada == null) {
            exibirAlerta(Alert.AlertType.WARNING, "Seleção Necessária",
                    "Selecione uma solicitação na tabela.");
            return;
        }
        if (!selecionada.getStatus().equalsIgnoreCase("Pendente")) {
            exibirAlerta(Alert.AlertType.INFORMATION, "Ação Não Permitida",
                    "Esta solicitação já foi finalizada (" + selecionada.getStatus() + ") e não pode ser alterada.");
            return;
        }

        if (SolicitacaoDAO.atualizarStatus(selecionada.getId(), codigo, selecionada.getTipo())) {
            selecionada.setStatus(statusNovo);
            tabelaSolicitacoes.refresh();
            aplicarFiltros();
            exibirAlerta(tipoAlerta, titulo,
                    "Solicitação do item '" + selecionada.getInsumo() + "' foi " + acao + "!");
        } else {
            exibirAlerta(Alert.AlertType.ERROR, "Erro", "Não foi possível atualizar a solicitação no banco de dados.");
        }
    }

    private void exibirAlerta(Alert.AlertType tipo, String titulo, String mensagem) {
        Alert alert = new Alert(tipo);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensagem);
        alert.showAndWait();
    }

    // ==================================================================
    // Navegação
    // ==================================================================
    private void trocarTela(String fxml) {
        try { MainApplication.trocadorDeTelas(fxml); } catch (Exception e) { e.printStackTrace(); }
    }

    @FXML public void onClickHome(ActionEvent event) { trocarTela("homeTest.fxml"); }
    @FXML public void onClickRelatorio(ActionEvent event) { trocarTela("historico.fxml"); }
    @FXML public void onClickSolicitacoes(ActionEvent event) { trocarTela("solicitacoes-extras.fxml"); }
    @FXML public void botaoCalendarioAction(ActionEvent event) { trocarTela("calendario.fxml"); }
    @FXML public void onClickCadastroUsuario(ActionEvent event) { trocarTela("cadastro.fxml"); }
    @FXML public void onClickCadastroTurma(ActionEvent event) { trocarTela("cadastro-turma.fxml"); }
    @FXML public void botaoSairAction(ActionEvent event) { trocarTela("login.fxml"); }
    @FXML public void onClickInsumos(ActionEvent event) { trocarTela("lista-estoque.fxml"); }
    @FXML public void onClickUtensilios(ActionEvent event) { trocarTela("gestao-utensilios.fxml"); }

    @FXML
    public void toggleDropdownCadastro(ActionEvent event) {
        if (submenuCadastro == null) return;

        boolean expandido = !submenuCadastro.isVisible();
        submenuCadastro.setVisible(expandido);
        submenuCadastro.setManaged(expandido);
        if (setaCadastro != null) setaCadastro.setText(expandido ? "▲" : "▼");

        if (btnNavCadastro == null) return;
        if (expandido) {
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
    public void toggleDropdownEstoque(ActionEvent event) {
        if (submenuEstoque == null || btnNavEstoque == null) return;

        boolean expandido = !submenuEstoque.isVisible();
        if (setaEstoque != null) setaEstoque.setText(expandido ? "▲" : "▼");

        if (expandido) {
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

    // ==================================================================
    // Modelo da tabela
    // ==================================================================
    public static class SolicitacaoMock {
        private final int id;
        private final int idCurso;
        private final int idUnidade;
        private final String data;
        private final String solicitante;
        private final String nomeCurso;
        private final String turma;
        private final String unidade;
        private final String insumo;
        private final String quantidade;
        private final String justificativa;
        private String status;
        private final String tipo;

        public SolicitacaoMock(int id, String data, String solicitante, int idCurso, String nomeCurso, String turma,
                               int idUnidade, String unidade, String insumo, String quantidade,
                               String justificativa, String status, String tipo) {
            this.id = id;
            this.data = data;
            this.solicitante = solicitante;
            this.idCurso = idCurso;
            this.nomeCurso = nomeCurso;
            this.turma = turma;
            this.idUnidade = idUnidade;
            this.unidade = unidade;
            this.insumo = insumo;
            this.quantidade = quantidade;
            this.justificativa = justificativa;
            this.status = status;
            this.tipo = tipo;
        }

        public int getId() { return id; }
        public int getIdCurso() { return idCurso; }
        public int getIdUnidade() { return idUnidade; }
        public String getData() { return data; }
        public String getSolicitante() { return solicitante; }
        public String getNomeCurso() { return nomeCurso; }
        public String getTurma() { return turma; }
        public String getUnidade() { return unidade; }
        public String getInsumo() { return insumo; }
        public String getQuantidade() { return quantidade; }
        public String getJustificativa() { return justificativa; }
        public String getStatus() { return status; }
        public String getTipo() { return tipo; }
        public void setStatus(String status) { this.status = status; }
    }
}
