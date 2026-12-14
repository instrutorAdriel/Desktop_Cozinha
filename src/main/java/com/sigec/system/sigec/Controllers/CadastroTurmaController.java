package com.sigec.system.sigec.Controllers;

import com.sigec.system.sigec.Constructors.Curso;
import com.sigec.system.sigec.Constructors.Laboratorio;
import com.sigec.system.sigec.Constructors.UnidadeDTO;
import com.sigec.system.sigec.Constructors.User;
import com.sigec.system.sigec.DAOS.HomeDAO;
import com.sigec.system.sigec.DAOS.TurmaDAO;
import com.sigec.system.sigec.MainApplication;
import com.sigec.system.sigec.Services.SessaoService;
import com.sigec.system.sigec.Utils.BackgroundAnimator;
import com.sigec.system.sigec.Utils.ButtonBorderLapAnimator;
import com.sigec.system.sigec.Utils.DropdownBorderLapAnimator;
import com.sigec.system.sigec.Utils.FormNavigationUtil;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.io.IOException;
import java.net.URL;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.ResourceBundle;

/**
 * Controlador da tela de Cadastro de Turma e Vinculação de Instrutores.
 * Gerencia a composição em duas seções lado a lado (Formulário da Turma e Lista
 * de Instrutores).
 */
public class CadastroTurmaController implements Initializable {

    // =========================================================================
    // ELEMENTOS DO CABEÇALHO E MENU LATERAL
    // =========================================================================
    @FXML
    private AnchorPane topBarPane;

    @FXML
    private Label dataLabel;

    @FXML
    private Label usuarioLabel;

    @FXML
    private Label horaLabel;

    @FXML
    private Button btnNavCadastro;

    @FXML
    private VBox submenuCadastro;

    @FXML
    private Label setaCadastro;

    @FXML
    private Button btnSubNavUsuario;

    @FXML
    private Button btnSubNavTurma;

    @FXML
    private Button botaoSair;

    @FXML
    private VBox submenuEstoque;

    @FXML
    private Label setaEstoque;

    @FXML
    private Button btnNavEstoque;

    // =========================================================================
    // SEÇÃO 1: FORMULÁRIO DE CADASTRO DA TURMA
    // =========================================================================
    @FXML
    private ChoiceBox<UnidadeDTO> cbUnidade;

    @FXML
    private TextField txtNomeTurma;

    @FXML
    private ChoiceBox<String> laboratorioSelect;

    @FXML
    private ChoiceBox<String> cursoSelect;

    @FXML
    private TextField txtProfessorResponsavel;

    @FXML
    private ChoiceBox<String> situacaoSelect;

    @FXML
    private Button btnCadastrarTurma;

    @FXML
    private Button btnLimpar;

    @FXML
    private VBox loadingOverlay;

    // =========================================================================
    // SEÇÃO 2: INSTRUTORES DISPONÍVEIS
    // =========================================================================
    @FXML
    private TextField txtPesquisarInstrutor;

    @FXML
    private ListView<User> listaInstrutores;

    @FXML
    private Label lblInstrutorSelecionado;

    @FXML
    private Button btnDesmarcarInstrutor;

    // Dados observáveis dos instrutores
    private final ObservableList<User> masterInstrutores = FXCollections.observableArrayList();
    private FilteredList<User> filteredInstrutores;
    private User instrutorSelecionado = null;

    @Override
    public void initialize(URL url, ResourceBundle resourceBundle) {
        if (topBarPane != null) {
            BackgroundAnimator.startTopBarAnimation(topBarPane);
        }

        configurarDataHora();
        configurarUsuario();
        configurarMenuInicial();
        configurarFormularioTurma();
        configurarUnidade(); // depois do formulário: dispara o carregamento dos laboratórios da unidade
        configurarListaInstrutores();
        configurarPesquisaInstrutor();

        // Encadeamento de tecla Enter para navegação no formulário
        FormNavigationUtil.encadearCampos(btnCadastrarTurma, txtNomeTurma);
    }

    private void configurarUsuario() {
        if (usuarioLabel != null) {
            usuarioLabel.setText(SessaoService.getNomeUsuarioLogado());
        }
    }

    private void configurarDataHora() {
        DateTimeFormatter dataFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        DateTimeFormatter horaFormatter = DateTimeFormatter.ofPattern("HH:mm:ss");

        if (dataLabel != null) {
            dataLabel.setText(LocalDate.now().format(dataFormatter));
        }

        if (horaLabel != null) {
            horaLabel.setText(LocalTime.now().format(horaFormatter));
            Timeline timeline = new Timeline(new KeyFrame(Duration.seconds(1),
                    event -> horaLabel.setText(LocalTime.now().format(horaFormatter))));
            timeline.setCycleCount(Animation.INDEFINITE);
            timeline.play();
        }
    }

    private void configurarMenuInicial() {
        if (submenuCadastro != null) {
            submenuCadastro.setVisible(true);
            submenuCadastro.setManaged(true);
        }
        if (setaCadastro != null) {
            setaCadastro.setText("▶");
        }
    }

    private void configurarFormularioTurma() {
        if (laboratorioSelect != null) {
            // Os laboratórios são carregados por unidade em carregarLaboratorios(UnidadeDTO)
            laboratorioSelect.getItems().clear();
        }

        if (cursoSelect != null) {
            cursoSelect.getItems().clear();
            // Carrega os cursos ativos do banco de dados em segundo plano
            Thread bgCursoLoader = new Thread(() -> {
                try {
                    List<Curso> cursosDb = TurmaDAO.listarCursosAtivos();
                    Platform.runLater(() -> {
                        cursoSelect.getItems().clear();
                        if (cursosDb != null && !cursosDb.isEmpty()) {
                            for (Curso curso : cursosDb) {
                                cursoSelect.getItems().add(curso.getNomeCurso());
                            }
                        } else {
                            // Fallback caso não haja nenhum cadastrado
                            cursoSelect.getItems().addAll(
                                    "Técnico em Gastronomia",
                                    "Confeitaria e Panificação",
                                    "Cozinheiro Profissional",
                                    "Cozinha Brasileira",
                                    "Barista e Coquetelaria");
                        }
                        cursoSelect.getSelectionModel().selectFirst();
                    });
                } catch (Exception e) {
                    System.err.println("Aviso: Falha ao carregar cursos: " + e.getMessage());
                }
            });
            bgCursoLoader.setDaemon(true);
            bgCursoLoader.setName("SIGEC-CursoLoader");
            bgCursoLoader.start();
        }

        if (situacaoSelect != null) {
            situacaoSelect.getItems().clear();
            situacaoSelect.getItems().addAll("Ativo", "Inativo");
            // O padrão da situação deve vir como Ativo
            situacaoSelect.setValue("Ativo");
        }
    }

    // =========================================================================
    // UNIDADE E LABORATÓRIOS DA UNIDADE
    // =========================================================================

    /**
     * Preenche o campo Unidade com as unidades do usuário logado, pré-seleciona a
     * unidade escolhida na tela Home (guardada em SessaoService) e recarrega os
     * laboratórios sempre que a unidade mudar.
     */
    private void configurarUnidade() {
        if (cbUnidade == null) {
            return;
        }

        cbUnidade.setConverter(new StringConverter<UnidadeDTO>() {
            @Override
            public String toString(UnidadeDTO unidade) {
                return unidade != null ? unidade.getNome() : "";
            }

            @Override
            public UnidadeDTO fromString(String string) {
                return null;
            }
        });

        List<UnidadeDTO> unidades = new HomeDAO().listarUnidadesDoUsuario(SessaoService.getIdUsuarioLogado());
        cbUnidade.setItems(FXCollections.observableArrayList(unidades));

        // Listener registrado ANTES de selecionar, para já carregar os labs da unidade inicial
        cbUnidade.getSelectionModel().selectedItemProperty().addListener((obs, antiga, nova) -> {
            SessaoService.setUnidadeSelecionada(nova);
            carregarLaboratorios(nova);
        });

        if (unidades.isEmpty()) {
            cbUnidade.setDisable(true);
            carregarLaboratorios(null);
            return;
        }

        // Seleciona a unidade que veio da Home; se não houver, usa a primeira
        UnidadeDTO daHome = SessaoService.getUnidadeSelecionada();
        UnidadeDTO inicial = unidades.get(0);
        if (daHome != null) {
            for (UnidadeDTO u : unidades) {
                if (u.getId() == daHome.getId()) {
                    inicial = u;
                    break;
                }
            }
        }
        cbUnidade.getSelectionModel().select(inicial);
    }

    /**
     * Carrega apenas os laboratórios ativos da unidade informada.
     */
    private void carregarLaboratorios(UnidadeDTO unidade) {
        if (laboratorioSelect == null) {
            return;
        }
        laboratorioSelect.getItems().clear();

        if (unidade == null) {
            return;
        }

        final int idUnidade = unidade.getId();
        Thread bgLabLoader = new Thread(() -> {
            try {
                List<Laboratorio> labsDb = TurmaDAO.listarLaboratoriosAtivosPorUnidade(idUnidade);
                Platform.runLater(() -> {
                    // Ignora resposta atrasada se o usuário já trocou de unidade
                    UnidadeDTO atual = cbUnidade != null ? cbUnidade.getValue() : null;
                    if (atual == null || atual.getId() != idUnidade) {
                        return;
                    }
                    laboratorioSelect.getItems().clear();
                    if (labsDb != null) {
                        for (Laboratorio lab : labsDb) {
                            laboratorioSelect.getItems().add(lab.getNomeLaboratorio());
                        }
                    }
                    laboratorioSelect.getSelectionModel().selectFirst();
                });
            } catch (Exception e) {
                System.err.println("Aviso: Falha ao carregar laboratórios da unidade: " + e.getMessage());
            }
        });
        bgLabLoader.setDaemon(true);
        bgLabLoader.setName("SIGEC-LabLoader");
        bgLabLoader.start();
    }

    private void configurarListaInstrutores() {
        if (listaInstrutores == null) {
            return;
        }
        filteredInstrutores = new FilteredList<>(masterInstrutores, p -> true);
        listaInstrutores.setItems(filteredInstrutores);

        // Consulta os professores ativos (acesso = 'I') no banco de dados em segundo
        // plano
        Thread bgLoader = new Thread(() -> {
            try {
                List<User> instrutoresDb = TurmaDAO.listarProfessoresAtivos();
                Platform.runLater(() -> {
                    masterInstrutores.setAll(instrutoresDb);
                    if (instrutorSelecionado != null) {
                        for (User u : masterInstrutores) {
                            if (u.getIdUsuario() == instrutorSelecionado.getIdUsuario()) {
                                selecionarInstrutor(u);
                                break;
                            }
                        }
                    }
                    listaInstrutores.refresh();
                });
            } catch (Exception e) {
                System.err.println("Aviso: Falha ao carregar instrutores em segundo plano: " + e.getMessage());
            }
        });
        bgLoader.setDaemon(true);
        bgLoader.setName("SIGEC-InstrutoresLoader");
        bgLoader.start();

        // Custom Cell Factory para renderizar os instrutores com visual profissional e
        // badge de seleção
        listaInstrutores.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(User user, boolean empty) {
                super.updateItem(user, empty);

                if (empty || user == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    HBox card = new HBox(12);
                    card.setAlignment(Pos.CENTER_LEFT);

                    // Ícone/Avatar do Instrutor
                    Label avatar = new Label("👨‍🍳");
                    avatar.setStyle("-fx-font-size: 18px;");

                    VBox infoBox = new VBox(2);
                    Label nomeLbl = new Label(user.getNome() != null ? user.getNome() : "Instrutor");
                    nomeLbl.setStyle("-fx-font-family: 'Arial Bold'; -fx-font-size: 13px; -fx-text-fill: #1e293b;");

                    Label emailLbl = new Label(user.getEmail() != null ? user.getEmail() : "senac@df.senac.br");
                    emailLbl.setStyle("-fx-font-family: 'Arial'; -fx-font-size: 11px; -fx-text-fill: #64748b;");

                    infoBox.getChildren().addAll(nomeLbl, emailLbl);
                    HBox.setHgrow(infoBox, Priority.ALWAYS);

                    Region spacer = new Region();
                    HBox.setHgrow(spacer, Priority.ALWAYS);

                    // Indicador de seleção baseado na chave primária id_usuario
                    boolean isSelected = (instrutorSelecionado != null &&
                            instrutorSelecionado.getIdUsuario() == user.getIdUsuario());

                    Label statusBadge = new Label(isSelected ? "✔ Selecionado" : "Disponível");
                    statusBadge.getStyleClass()
                            .add(isSelected ? "badge-instrutor-selecionado" : "badge-instrutor-disponivel");

                    card.getChildren().addAll(avatar, infoBox, spacer, statusBadge);
                    card.setOnMouseClicked(e -> selecionarInstrutor(user));
                    setGraphic(card);
                    setText(null);
                }
            }
        });

        // Evento de seleção: ao clicar em um instrutor, ele fica marcado e vincula no
        // campo
        listaInstrutores.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                selecionarInstrutor(newVal);
            }
        });
    }

    private void selecionarInstrutor(User instrutor) {
        this.instrutorSelecionado = instrutor;

        if (txtProfessorResponsavel != null) {
            txtProfessorResponsavel.setText(instrutor.getNome());
        }

        if (lblInstrutorSelecionado != null) {
            lblInstrutorSelecionado.setText(instrutor.getNome());
        }

        // Força a atualização visual das células da lista para destacar o selecionado
        if (listaInstrutores != null) {
            listaInstrutores.refresh();
        }
    }

    private void configurarPesquisaInstrutor() {
        if (txtPesquisarInstrutor != null) {
            txtPesquisarInstrutor.textProperty().addListener((observable, oldValue, newValue) -> {
                if (filteredInstrutores != null) {
                    filteredInstrutores.setPredicate(user -> {
                        if (newValue == null || newValue.isBlank()) {
                            return true;
                        }
                        String termo = newValue.toLowerCase().trim();
                        boolean matchNome = user.getNome() != null && user.getNome().toLowerCase().contains(termo);
                        boolean matchEmail = user.getEmail() != null && user.getEmail().toLowerCase().contains(termo);
                        return matchNome || matchEmail;
                    });
                }
            });
        }
    }

    private void exibirLoading(boolean mostrar) {
        if (loadingOverlay != null) {
            loadingOverlay.setVisible(mostrar);
            loadingOverlay.setManaged(mostrar);
        }
        if (btnCadastrarTurma != null) {
            btnCadastrarTurma.setDisable(mostrar);
        }
        if (btnLimpar != null) {
            btnLimpar.setDisable(mostrar);
        }
    }

    // =========================================================================
    // AÇÕES DO FORMULÁRIO DE CADASTRO DE TURMA
    // =========================================================================

    @FXML
    public void onCadastrarTurma(ActionEvent event) {
        String nomeTurma = txtNomeTurma != null ? txtNomeTurma.getText() : null;
        UnidadeDTO unidade = cbUnidade != null ? cbUnidade.getValue() : null;
        String laboratorio = laboratorioSelect != null ? laboratorioSelect.getValue() : null;
        String curso = cursoSelect != null ? cursoSelect.getValue() : null;
        String professor = txtProfessorResponsavel != null ? txtProfessorResponsavel.getText() : null;
        String situacao = situacaoSelect != null ? situacaoSelect.getValue() : "Ativo";

        if (unidade == null) {
            exibirAlerta(Alert.AlertType.WARNING, "Campo Obrigatório", "Por favor, selecione uma Unidade.");
            return;
        }

        if (nomeTurma == null || nomeTurma.trim().isEmpty()) {
            exibirAlerta(Alert.AlertType.WARNING, "Campo Obrigatório", "Por favor, informe o Nome da Turma.");
            if (txtNomeTurma != null)
                txtNomeTurma.requestFocus();
            return;
        }

        if (laboratorio == null || laboratorio.trim().isEmpty()) {
            exibirAlerta(Alert.AlertType.WARNING, "Campo Obrigatório", "Por favor, selecione um Laboratório.");
            return;
        }

        if (curso == null || curso.trim().isEmpty()) {
            exibirAlerta(Alert.AlertType.WARNING, "Campo Obrigatório", "Por favor, selecione um Curso.");
            return;
        }

        if (professor == null || professor.trim().isEmpty() || instrutorSelecionado == null) {
            exibirAlerta(Alert.AlertType.WARNING, "Professor Não Selecionado",
                    "Por favor, selecione um Professor Responsável na lista de instrutores ao lado para vincular à turma.");
            return;
        }

        int idProfessor = instrutorSelecionado.getIdUsuario();

        // Exibe a tela de loading enquanto realiza o cadastro no banco de dados em
        // segundo plano
        exibirLoading(true);

        Thread bgCadastro = new Thread(() -> {
            try {
                int idLaboratorio = TurmaDAO.buscarIdLaboratorioPorNome(laboratorio, unidade.getId());
                if (idLaboratorio <= 0) {
                    Platform.runLater(() -> {
                        exibirLoading(false);
                        exibirAlerta(Alert.AlertType.ERROR, "Laboratório Inválido",
                                "Não foi possível identificar o laboratório selecionado no banco de dados.");
                    });
                    return;
                }

                int idCurso = TurmaDAO.buscarIdCursoPorNome(curso);
                if (idCurso <= 0) {
                    Platform.runLater(() -> {
                        exibirLoading(false);
                        exibirAlerta(Alert.AlertType.ERROR, "Curso Inválido",
                                "Não foi possível identificar o curso selecionado no banco de dados.");
                    });
                    return;
                }

                TurmaDAO.cadastrarTurma(nomeTurma, situacao, idLaboratorio, idProfessor, idCurso);

                Platform.runLater(() -> {
                    exibirLoading(false);
                    limparFormulario();
                    exibirAlerta(Alert.AlertType.INFORMATION, "Sucesso", "Turma cadastrada com sucesso!");

                });

            } catch (SQLException ex) {
                Platform.runLater(() -> {
                    exibirLoading(false);
                    exibirAlerta(Alert.AlertType.ERROR, "Erro no Banco de Dados",
                            "Falha ao cadastrar a turma no banco de dados: " + ex.getMessage());
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    exibirLoading(false);
                    exibirAlerta(Alert.AlertType.ERROR, "Erro Inesperado",
                            "Ocorreu um erro ao processar o cadastro: " + ex.getMessage());
                });
            }
        });
        bgCadastro.setDaemon(true);
        bgCadastro.setName("SIGEC-CadastroTurmaWorker");
        bgCadastro.start();
    }

    @FXML
    public void onLimparFormulario(ActionEvent event) {
        limparFormulario();
    }

    @FXML
    public void onDesmarcarInstrutor(ActionEvent event) {
        desmarcarInstrutor();
    }

    private void limparFormulario() {
        if (txtNomeTurma != null)
            txtNomeTurma.clear();
        if (laboratorioSelect != null && !laboratorioSelect.getItems().isEmpty()) {
            laboratorioSelect.getSelectionModel().selectFirst();
        }
        if (cursoSelect != null && !cursoSelect.getItems().isEmpty()) {
            cursoSelect.getSelectionModel().selectFirst();
        }
        if (situacaoSelect != null) {
            situacaoSelect.setValue("Ativo");
        }
        desmarcarInstrutor();

        if (txtNomeTurma != null) {
            txtNomeTurma.requestFocus();
        }
    }

    private void desmarcarInstrutor() {
        instrutorSelecionado = null;
        if (txtProfessorResponsavel != null) {
            txtProfessorResponsavel.clear();
        }
        if (lblInstrutorSelecionado != null) {
            lblInstrutorSelecionado.setText("Nenhum selecionado");
        }
        if (listaInstrutores != null) {
            listaInstrutores.getSelectionModel().clearSelection();
            listaInstrutores.refresh();
        }
    }

    // =========================================================================
    // NAVEGAÇÃO DA BARRA LATERAL
    // =========================================================================

    @FXML
    public void onClickHome(ActionEvent event) {
        try {
            MainApplication.trocadorDeTelas("homeTest.fxml");
        } catch (IOException e) {
            exibirAlerta(Alert.AlertType.ERROR, "Erro", "Erro ao navegar para a Página Inicial: " + e.getMessage());
        }
    }

    @FXML
    public void onClickRelatorio(ActionEvent event) {
        try {
            MainApplication.trocadorDeTelas("historico.fxml");
        } catch (IOException e) {
            exibirAlerta(Alert.AlertType.ERROR, "Erro", "Erro ao navegar para o Relatório: " + e.getMessage());
        }
    }

    @FXML
    protected void botaoCalendarioAction(javafx.event.ActionEvent event) {
        try {
            com.sigec.system.sigec.MainApplication.trocadorDeTelas("calendario.fxml");
        } catch (java.io.IOException e) {
            e.printStackTrace();
        }
    }

    @FXML
    public void onClickSolicitacoes(ActionEvent event) {
        try {
            MainApplication.trocadorDeTelas("solicitacoes-extras.fxml");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @FXML
    public void toggleDropdownCadastro(ActionEvent event) {
        if (submenuCadastro != null) {
            boolean expandido = !submenuCadastro.isVisible();
            submenuCadastro.setVisible(expandido);
            submenuCadastro.setManaged(expandido);
            if (setaCadastro != null) {
                setaCadastro.setText(expandido ? "▶" : "▼");
            }
            if (expandido && btnNavCadastro != null) {
                ButtonBorderLapAnimator.animarDropdown(btnNavCadastro, submenuCadastro);
            } else if (!expandido && btnNavCadastro != null) {
                ButtonBorderLapAnimator.cancelarAnimacaoAtiva();
                btnNavCadastro.getStyleClass().remove("btn-dropdown-ativo");
                btnNavCadastro.setStyle(null);
                submenuCadastro.getStyleClass().remove("submenu-lateral-ativo");
                submenuCadastro.setStyle(null);
            }
        }
    }

    @FXML
    public void toggleDropdownEstoque(ActionEvent event) {
        if (submenuEstoque != null && btnNavEstoque != null) {
            boolean expandido = !submenuEstoque.isVisible();

            if (setaEstoque != null) {
                setaEstoque.setText(expandido ? "▲" : "▼");
            }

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
    }

    @FXML
    public void onClickInsumos(javafx.event.ActionEvent event) {
        try {
            com.sigec.system.sigec.MainApplication.trocadorDeTelas("lista-estoque.fxml");
        } catch (java.io.IOException e) {
            e.printStackTrace();
            System.out.println("Erro ao carregar a tela de Insumos: " + e.getMessage());
        }
    }

    @FXML
    public void onClickUtensilios(javafx.event.ActionEvent event) {
        try {
            com.sigec.system.sigec.MainApplication.trocadorDeTelas("gestao-utensilios.fxml");
        } catch (java.io.IOException e) {
            e.printStackTrace();
            System.out.println("Erro ao carregar a tela de Utensílios: " + e.getMessage());
        }
    }

    @FXML
    public void onClickCadastroUsuario(ActionEvent event) {
        try {
            MainApplication.trocadorDeTelas("cadastro.fxml");
        } catch (IOException e) {
            exibirAlerta(Alert.AlertType.ERROR, "Erro", "Erro ao navegar para Cadastro de Usuário: " + e.getMessage());
        }
    }

    @FXML
    public void onClickCadastroTurma(ActionEvent event) {
        // Já está na tela de cadastro de turma; foca no primeiro campo do formulário
        if (txtNomeTurma != null) {
            txtNomeTurma.requestFocus();
        }
    }

    @FXML
    public void botaoSairAction(ActionEvent event) {
        com.sigec.system.sigec.Utils.SidebarNavigationManager.executarLogout();
    }

    private void exibirAlerta(Alert.AlertType tipo, String titulo, String mensagem) {
        Alert alert = new Alert(tipo);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensagem);
        alert.showAndWait();
    }

}