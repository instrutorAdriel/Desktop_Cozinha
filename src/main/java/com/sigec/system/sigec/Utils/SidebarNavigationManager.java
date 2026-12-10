package com.sigec.system.sigec.Utils;

import com.sigec.system.sigec.MainApplication;
import com.sigec.system.sigec.Services.SessaoService;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Coordenador de navegação e sincronização visual do menu lateral (sidebar).
 */
public final class SidebarNavigationManager {

    // Rotas dos submenus
    private static final String FXML_CAD_USUARIO = "cadastro.fxml";
    private static final String FXML_CAD_TURMA = "cadastro-turma.fxml";
    private static final String FXML_CAD_FICHA = "cadastroFicha.fxml";
    private static final String FXML_GER_CONTAS = "excluir-conta.fxml";
    private static final String FXML_INSUMOS = "lista-estoque.fxml";
    private static final String FXML_UTENSILIOS = "gestao-utensilios.fxml";

    private static final List<String> TELAS_CADASTRO = List.of(
            FXML_CAD_USUARIO, FXML_CAD_TURMA, FXML_CAD_FICHA, FXML_GER_CONTAS);

    private static final List<String> TELAS_ESTOQUE = List.of(
            FXML_INSUMOS, FXML_UTENSILIOS);

    private SidebarNavigationManager() {
    }

    // =========================================================================
    // SINCRONIZAÇÃO PRINCIPAL
    // =========================================================================

    public static void sincronizarBotaoAtivo(Parent view, String fxml) {
        if (view == null || fxml == null) {
            return;
        }

        Node painelLateral = view.lookup(".painel-lateral");
        if (!(painelLateral instanceof Parent lateralParent)) {
            return;
        }

        configurarMenuDropdown(lateralParent, fxml);

        for (Node node : lateralParent.lookupAll(".btn-padrao")) {
            if (node instanceof Button btn) {
                configurarAcaoNavegacao(btn);
                if (isBotaoCorrespondente(btn, fxml)) {
                    if (!btn.getStyleClass().contains("btn-ativo") && !ButtonBorderLapAnimator.isAnimating(btn)) {
                        ButtonBorderLapAnimator.animarSelecao(btn);
                    }
                } else {
                    btn.getStyleClass().remove("btn-ativo");
                    btn.setStyle(null);
                }
            }
        }

        Node btnSair = lateralParent.lookup(".btn-sair");
        if (btnSair instanceof Button btn) {
            btn.setOnAction(e -> executarLogout());
        }
    }

    // =========================================================================
    // DROPDOWNS (CADASTRO / ESTOQUE)
    // =========================================================================

    public static void configurarMenuDropdown(Parent lateralParent, String fxml) {
        String atual = ScreenTransitionManager.getCurrentFxml();

        // ---------- CADASTRO ----------
        configurarSubBotao(lateralParent, "#btnSubNavUsuario", FXML_CAD_USUARIO, fxml);
        configurarSubBotao(lateralParent, "#btnSubNavTurma", FXML_CAD_TURMA, fxml);
        configurarSubBotao(lateralParent, "#btnSubNavFicha", FXML_CAD_FICHA, fxml);
        configurarSubBotao(lateralParent, "#btnSubNavContas", FXML_GER_CONTAS, fxml);

        configurarGrupoDropdown(
                lateralParent,
                "#btnNavCadastro", "#submenuCadastro", "#setaCadastro",
                contemIgnoreCase(TELAS_CADASTRO, fxml),
                contemIgnoreCase(TELAS_CADASTRO, atual));

        // ---------- ESTOQUE ----------
        configurarSubBotao(lateralParent, "#btnSubNavInsumos", FXML_INSUMOS, fxml);
        configurarSubBotao(lateralParent, "#btnSubNavUtensilios", FXML_UTENSILIOS, fxml);

        configurarGrupoDropdown(
                lateralParent,
                "#btnNavEstoque", "#submenuEstoque", "#setaEstoque",
                contemIgnoreCase(TELAS_ESTOQUE, fxml),
                contemIgnoreCase(TELAS_ESTOQUE, atual));
    }

    /**
     * Configura estado visual e ação de um subitem de dropdown.
     */
    private static void configurarSubBotao(Parent lateralParent, String seletor, String destino, String fxmlAtual) {
        Node node = lateralParent.lookup(seletor);
        if (!(node instanceof Button btn)) {
            return;
        }

        if (destino.equalsIgnoreCase(fxmlAtual)) {
            if (!btn.getStyleClass().contains("btn-sub-ativo")) {
                btn.getStyleClass().add("btn-sub-ativo");
            }
        } else {
            btn.getStyleClass().remove("btn-sub-ativo");
        }

        btn.setOnAction(e -> navegarComVerificacao(destino));
    }

    /**
     * Configura botão pai, submenu e seta de um grupo dropdown.
     */
    private static void configurarGrupoDropdown(Parent lateralParent, String idBotao, String idSubmenu,
                                                String idSeta, boolean isTelaDoGrupo, boolean jaEstavaNoGrupo) {
        Node btnNode = lateralParent.lookup(idBotao);
        Node subNode = lateralParent.lookup(idSubmenu);
        Node setaNode = lateralParent.lookup(idSeta);

        if (subNode != null) {
            subNode.setVisible(isTelaDoGrupo);
            subNode.setManaged(isTelaDoGrupo);
        }

        if (setaNode instanceof Label seta) {
            seta.setText(isTelaDoGrupo ? "▶" : "▼");
        }

        if (btnNode instanceof Button btn && subNode instanceof Pane subPane) {
            if (isTelaDoGrupo) {
                if (!btn.getStyleClass().contains("btn-dropdown-ativo")) {
                    btn.getStyleClass().add("btn-dropdown-ativo");
                }
                if (!subPane.getStyleClass().contains("submenu-lateral-ativo")) {
                    subPane.getStyleClass().add("submenu-lateral-ativo");
                }
                if (!jaEstavaNoGrupo && !ButtonBorderLapAnimator.isAnimating(btn)) {
                    DropdownBorderLapAnimator.animarDropdown(btn, subPane);
                }
            } else {
                limparEstiloDropdown(btn, subPane);
            }

            btn.setOnAction(e -> alternarDropdown(btn, subPane, setaNode));
        }
    }

    private static void alternarDropdown(Button btnParent, Pane subPane, Node setaNode) {
        boolean novoEstado = !subPane.isVisible();
        subPane.setVisible(novoEstado);
        subPane.setManaged(novoEstado);

        if (setaNode instanceof Label seta) {
            seta.setText(novoEstado ? "▶" : "▼");
        }

        if (novoEstado) {
            DropdownBorderLapAnimator.animarDropdown(btnParent, subPane);
        } else {
            ButtonBorderLapAnimator.cancelarAnimacaoAtiva();
            limparEstiloDropdown(btnParent, subPane);
        }
    }

    private static void limparEstiloDropdown(Button btn, Pane subPane) {
        btn.getStyleClass().remove("btn-dropdown-ativo");
        btn.setStyle(null);
        subPane.getStyleClass().remove("submenu-lateral-ativo");
        subPane.setStyle(null);
    }

    private static boolean contemIgnoreCase(List<String> lista, String valor) {
        if (valor == null) {
            return false;
        }
        for (String item : lista) {
            if (item.equalsIgnoreCase(valor)) {
                return true;
            }
        }
        return false;
    }

    // =========================================================================
    // BOTÕES PADRÃO
    // =========================================================================

    private static void configurarAcaoNavegacao(Button btn) {
        String id = btn.getId() != null ? btn.getId().toLowerCase() : "";
        String text = btn.getText() != null ? btn.getText().toLowerCase().trim() : "";

        if (id.equals("btnnavcadastro") || id.equals("btnnavestoque") || id.contains("dropdown")) {
            return;
        }

        String destino = null;
        if (id.contains("home") || text.contains("inicial") || text.contains("home")) {
            destino = "homeTest.fxml";
        } else if (id.contains("calendario") || text.contains("calendário") || text.contains("calendario")) {
            destino = "calendario.fxml";
        } else if (id.contains("insumo") || text.contains("insumos") || id.contains("estoque") || text.contains("estoque")) {
            destino = FXML_INSUMOS;
        } else if (id.contains("utensilio") || text.contains("utensílio") || text.contains("utensilio")) {
            destino = FXML_UTENSILIOS;
        } else if (id.contains("solicitacao") || id.contains("solicitacoes") || text.contains("solicitaç") || text.contains("solicitacoes")) {
            destino = "solicitacoes-extras.fxml";
        } else if (id.contains("relatorio") || id.contains("historico") || text.contains("relat") || text.contains("hist")) {
            destino = "historico.fxml";
        }

        if (destino != null) {
            final String alvo = destino;
            btn.setOnAction(e -> navegarComVerificacao(alvo));
        }
    }

    private static boolean isBotaoCorrespondente(Button btn, String fxml) {
        String id = btn.getId() != null ? btn.getId().toLowerCase() : "";
        String text = btn.getText() != null ? btn.getText().toLowerCase().trim() : "";
        String target = fxml.toLowerCase();

        if (id.equals("btnnavcadastro") || id.equals("btnnavestoque")) {
            return false;
        }

        if (target.contains("home")) {
            return id.contains("home") || text.contains("inicial") || text.contains("home");
        }
        if (target.contains("calendario")) {
            return id.contains("calendario") || text.contains("calendário") || text.contains("calendario");
        }
        if (target.contains("lista-estoque")) {
            return id.contains("insumo") || text.contains("insumos") || id.contains("estoque") || text.contains("estoque");
        }
        if (target.contains("utensilio")) {
            return id.contains("utensilio") || text.contains("utensílio") || text.contains("utensilio");
        }
        if (target.contains("solicitac")) {
            return id.contains("solicitac") || text.contains("solicitaç") || text.contains("solicitacoes");
        }
        if (target.contains("historico") || target.contains("relatorio")) {
            return id.contains("relatorio") || id.contains("historico") || text.contains("relat") || text.contains("hist");
        }

        return false;
    }

    // =========================================================================
    // NAVEGAÇÃO / LOGOUT
    // =========================================================================

    private static void navegarComVerificacao(String targetFxml) {
        try {
            String atual = ScreenTransitionManager.getCurrentFxml();
            if (!targetFxml.equalsIgnoreCase(atual) && !ScreenTransitionManager.isTransitioning()) {
                MainApplication.trocadorDeTelas(targetFxml);
            }
        } catch (IOException ex) {
            exibirAlertaErro("Navegação", "Erro ao carregar a tela: " + targetFxml, ex);
        }
    }

    public static void executarLogout() {
        Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
        confirmAlert.setTitle("Confirmação de Saída");
        confirmAlert.setHeaderText(null);
        confirmAlert.setContentText("Deseja realmente sair do sistema e voltar para a tela de login?");

        ButtonType btnSim = new ButtonType("Sim", ButtonBar.ButtonData.YES);
        ButtonType btnNao = new ButtonType("Não", ButtonBar.ButtonData.NO);
        confirmAlert.getButtonTypes().setAll(btnSim, btnNao);

        Optional<ButtonType> resultado = confirmAlert.showAndWait();
        if (resultado.isPresent() && resultado.get() == btnSim) {
            try {
                ButtonBorderLapAnimator.cancelarAnimacaoAtiva();
                SessaoService.encerrarSessao();
                MainApplication.trocadorDeTelas("login.fxml");
            } catch (Exception ex) {
                exibirAlertaErro("Logout", "Erro ao retornar à tela de login", ex);
            }
        }
    }

    private static void exibirAlertaErro(String titulo, String mensagem, Exception ex) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensagem + "\nDetalhes: " + ex.getMessage());
        alert.showAndWait();
    }
}
