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
import java.util.Optional;

/**
 * Coordenador de navegação e sincronização visual do menu lateral (sidebar).
 * Responsável por gerenciar os estados ativos dos botões, comportamento de
 * dropdown,
 * animações de seleção e roteamento entre telas do sistema SIGEC.
 */
public final class SidebarNavigationManager {

    private SidebarNavigationManager() {
        // Construtor privado para classe utilitária estática
    }

    /**
     * Sincroniza visualmente o botão da tela atual no menu lateral,
     * disparando a animação da linha laranja contornando o botão em direção à
     * direita,
     * completando na esquerda com espessura de 6px e ativando a classe 'btn-ativo'.
     *
     * @param view Raiz da cena ou componente contendo o painel lateral
     * @param fxml Nome do arquivo FXML correspondente à tela atual
     */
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
                boolean deveDestacar = isBotaoCorrespondente(btn, fxml);
                if (deveDestacar) {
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

    /**
     * Configura o comportamento do menu dropdown de Cadastros e Estoque e seus subitens.
     *
     * @param lateralParent Container do menu lateral
     * @param fxml          Nome do arquivo FXML atual
     */
    public static void configurarMenuDropdown(Parent lateralParent, String fxml) {
        // ==========================================
        // 1. LÓGICA DO MENU CADASTRO
        // ==========================================

        Node btnCadNode = lateralParent.lookup("#btnNavCadastro");
        Node subCadNode = lateralParent.lookup("#submenuCadastro");
        Node setaCadNode = lateralParent.lookup("#setaCadastro");
        Node btnSubUsuarioNode = lateralParent.lookup("#btnSubNavUsuario");
        Node btnSubTurmaNode = lateralParent.lookup("#btnSubNavTurma");
        Node btnSubContasNode = lateralParent.lookup("#btnSubNavContas");

        boolean isCadastroUsuario = "cadastro.fxml".equalsIgnoreCase(fxml);
        boolean isCadastroTurma = "cadastro-turma.fxml".equalsIgnoreCase(fxml);
        boolean isGerenciarContas = "excluir-conta.fxml".equalsIgnoreCase(fxml);
        boolean isCadastroTela = isCadastroUsuario || isCadastroTurma || isGerenciarContas; // substitui a linha atual

        if (subCadNode != null) {
            subCadNode.setVisible(isCadastroTela);
            subCadNode.setManaged(isCadastroTela);
        }

        if (setaCadNode instanceof Label setaLbl) {
            setaLbl.setText(isCadastroTela ? "▶" : "▼");
        }

        if (btnSubUsuarioNode instanceof Button btnSubUsuario) {
            if (isCadastroUsuario) {
                if (!btnSubUsuario.getStyleClass().contains("btn-sub-ativo")) {
                    btnSubUsuario.getStyleClass().add("btn-sub-ativo");
                }
            } else {
                btnSubUsuario.getStyleClass().remove("btn-sub-ativo");
            }

            btnSubUsuario.setOnAction(e -> navegarComVerificacao("cadastro.fxml"));
        }

        if (btnSubTurmaNode instanceof Button btnSubTurma) {
            if (isCadastroTurma) {
                if (!btnSubTurma.getStyleClass().contains("btn-sub-ativo")) {
                    btnSubTurma.getStyleClass().add("btn-sub-ativo");
                }
            } else {
                btnSubTurma.getStyleClass().remove("btn-sub-ativo");
            }

            btnSubTurma.setOnAction(e -> navegarComVerificacao("cadastro-turma.fxml"));
        }
        if (btnSubContasNode instanceof Button btnSubContas) {
            if (isGerenciarContas) {
                if (!btnSubContas.getStyleClass().contains("btn-sub-ativo")) btnSubContas.getStyleClass().add("btn-sub-ativo");
            } else {
                btnSubContas.getStyleClass().remove("btn-sub-ativo");
            }
            btnSubContas.setOnAction(e -> navegarComVerificacao("excluir-conta.fxml"));
        }

        String atual = ScreenTransitionManager.getCurrentFxml();
        boolean isAlreadyInCadastro = atual != null
                && java.util.List.of("cadastro.fxml", "cadastro-turma.fxml", "excluir-conta.fxml").contains(atual.toLowerCase());

        if (btnCadNode instanceof Button btnCad && subCadNode instanceof Pane subPane) {
            if (isCadastroTela) {
                if (!btnCad.getStyleClass().contains("btn-dropdown-ativo")) {
                    btnCad.getStyleClass().add("btn-dropdown-ativo");
                }
                if (!subPane.getStyleClass().contains("submenu-lateral-ativo")) {
                    subPane.getStyleClass().add("submenu-lateral-ativo");
                }
                if (!isAlreadyInCadastro && !ButtonBorderLapAnimator.isAnimating(btnCad)) {
                    DropdownBorderLapAnimator.animarDropdown(btnCad, subPane);
                }
            } else {
                btnCad.getStyleClass().remove("btn-dropdown-ativo");
                btnCad.setStyle(null);
                subPane.getStyleClass().remove("submenu-lateral-ativo");
                subPane.setStyle(null);
            }

            btnCad.setOnAction(e -> alternarDropdown(btnCad, subPane, setaCadNode));
        }

        // ==========================================
        // 2. LÓGICA DO MENU ESTOQUE
        // ==========================================
        Node btnEstoqueNode = lateralParent.lookup("#btnNavEstoque");
        Node subEstoqueNode = lateralParent.lookup("#submenuEstoque");
        Node setaEstoqueNode = lateralParent.lookup("#setaEstoque");
        Node btnSubInsumosNode = lateralParent.lookup("#btnSubNavInsumos");
        Node btnSubUtensiliosNode = lateralParent.lookup("#btnSubNavUtensilios");

        boolean isEstoqueInsumos = "lista-estoque.fxml".equalsIgnoreCase(fxml);
        boolean isEstoqueUtensilios = "gestao-utensilios.fxml".equalsIgnoreCase(fxml);
        boolean isEstoqueTela = isEstoqueInsumos || isEstoqueUtensilios;

        if (subEstoqueNode != null) {
            subEstoqueNode.setVisible(isEstoqueTela);
            subEstoqueNode.setManaged(isEstoqueTela);
        }

        if (setaEstoqueNode instanceof Label setaLbl) {
            setaLbl.setText(isEstoqueTela ? "▶" : "▼");
        }

        if (btnSubInsumosNode instanceof Button btnSubInsumos) {
            if (isEstoqueInsumos) {
                if (!btnSubInsumos.getStyleClass().contains("btn-sub-ativo")) {
                    btnSubInsumos.getStyleClass().add("btn-sub-ativo");
                }
            } else {
                btnSubInsumos.getStyleClass().remove("btn-sub-ativo");
            }
            btnSubInsumos.setOnAction(e -> navegarComVerificacao("lista-estoque.fxml"));
        }

        if (btnSubUtensiliosNode instanceof Button btnSubUtensilios) {
            if (isEstoqueUtensilios) {
                if (!btnSubUtensilios.getStyleClass().contains("btn-sub-ativo")) {
                    btnSubUtensilios.getStyleClass().add("btn-sub-ativo");
                }
            } else {
                btnSubUtensilios.getStyleClass().remove("btn-sub-ativo");
            }
            btnSubUtensilios.setOnAction(e -> navegarComVerificacao("gestao-utensilios.fxml"));
        }

        boolean isAlreadyInEstoque = ScreenTransitionManager.getCurrentFxml() != null &&
                (ScreenTransitionManager.getCurrentFxml().equalsIgnoreCase("lista-estoque.fxml") ||
                        ScreenTransitionManager.getCurrentFxml().equalsIgnoreCase("gestao-utensilios.fxml"));

        if (btnEstoqueNode instanceof Button btnEstoque && subEstoqueNode instanceof Pane subEstoquePane) {
            if (isEstoqueTela) {
                if (!btnEstoque.getStyleClass().contains("btn-dropdown-ativo")) {
                    btnEstoque.getStyleClass().add("btn-dropdown-ativo");
                }
                if (!subEstoquePane.getStyleClass().contains("submenu-lateral-ativo")) {
                    subEstoquePane.getStyleClass().add("submenu-lateral-ativo");
                }
                if (!isAlreadyInEstoque && !ButtonBorderLapAnimator.isAnimating(btnEstoque)) {
                    DropdownBorderLapAnimator.animarDropdown(btnEstoque, subEstoquePane);
                }
            } else {
                btnEstoque.getStyleClass().remove("btn-dropdown-ativo");
                btnEstoque.setStyle(null);
                subEstoquePane.getStyleClass().remove("submenu-lateral-ativo");
                subEstoquePane.setStyle(null);
            }

            btnEstoque.setOnAction(e -> alternarDropdown(btnEstoque, subEstoquePane, setaEstoqueNode));
        }
    }

    /**
     * Alterna a visibilidade e animação dos dropdowns ao serem clicados.
     */
    private static void alternarDropdown(Button btnParent, Pane subPane, Node setaNode) {
        boolean novoEstado = !subPane.isVisible();
        subPane.setVisible(novoEstado);
        subPane.setManaged(novoEstado);

        if (setaNode instanceof Label setaLbl) {
            setaLbl.setText(novoEstado ? "▶" : "▼");
        }

        if (novoEstado) {
            DropdownBorderLapAnimator.animarDropdown(btnParent, subPane);
        } else {
            ButtonBorderLapAnimator.cancelarAnimacaoAtiva();
            btnParent.getStyleClass().remove("btn-dropdown-ativo");
            btnParent.setStyle(null);
            subPane.getStyleClass().remove("submenu-lateral-ativo");
            subPane.setStyle(null);
        }
    }

    /**
     * Vincula a rota de navegação correspondente a cada botão padrão do menu lateral.
     */
    private static void configurarAcaoNavegacao(Button btn) {
        String id = btn.getId() != null ? btn.getId().toLowerCase() : "";
        String text = btn.getText() != null ? btn.getText().toLowerCase().trim() : "";

        // O botão pai de dropdown é gerenciado exclusivamente por configurarMenuDropdown
        if (id.equals("btnnavcadastro") || id.equals("btnnavestoque") || id.contains("dropdown")) {
            return;
        }

        String destino = null;
        if (id.contains("home") || text.contains("inicial") || text.contains("home")) {
            destino = "homeTest.fxml";
        } else if (id.contains("calendario") || text.contains("calendário") || text.contains("calendario")) {
            destino = "calendario.fxml";
        } else if (id.contains("insumo") || text.contains("insumos") || id.contains("estoque") || text.contains("estoque")) {
            destino = "lista-estoque.fxml";
        } else if (id.contains("utensilio") || text.contains("utensílio") || text.contains("utensilio")) {
            destino = "gestao-utensilios.fxml";
        } else if (id.contains("solicitacao") || text.contains("solicitação") || text.contains("solicitações") || text.contains("solicitacoes")) {
            destino = "solicitacoes-extras.fxml";
        } else if (id.contains("relatorio") || id.contains("historico") || text.contains("relat") || text.contains("hist")) {
            destino = "historico.fxml";
        }

        if (destino != null) {
            final String targetFxml = destino;
            btn.setOnAction(e -> navegarComVerificacao(targetFxml));
        }
    }

    /**
     * Verifica se o botão corresponde à tela indicada pelo FXML para ativar o visual.
     */
    private static boolean isBotaoCorrespondente(Button btn, String fxml) {
        String id = btn.getId() != null ? btn.getId().toLowerCase() : "";
        String text = btn.getText() != null ? btn.getText().toLowerCase().trim() : "";
        String target = fxml.toLowerCase();

        // Botão dropdown pai não deve receber contorno direto de aba única
        if (id.equals("btnnavcadastro") || id.equals("btnnavestoque")) {
            return false;
        }

        if (target.contains("home")) {
            return id.contains("home") || text.contains("inicial") || text.contains("home");
        }
        if (target.contains("calendario")) {
            return id.contains("calendario") || text.contains("calendário") || text.contains("calendario");
        }
        if (target.contains("estoque") || target.contains("lista-estoque")) {
            return id.contains("insumo") || text.contains("insumos") || id.contains("estoque") || text.contains("estoque");
        }
        if (target.contains("utensilios") || target.contains("utensilio")) {
            return id.contains("utensilio") || text.contains("utensílio") || text.contains("utensilio");
        }
        if (target.contains("solicitacoes") || target.contains("solicitacao")) {
            return id.contains("solicitacao") || text.contains("solicitação") || text.contains("solicitações") || text.contains("solicitacoes");
        }
        if (target.contains("historico") || target.contains("relatorio")) {
            return id.contains("relatorio") || id.contains("historico") || text.contains("relat") || text.contains("hist");
        }

        return false;
    }

    private static void navegarComVerificacao(String targetFxml) {
        try {
            if (!targetFxml.equals(ScreenTransitionManager.getCurrentFxml()) && !ScreenTransitionManager.isTransitioning()) {
                MainApplication.trocadorDeTelas(targetFxml);
            }
        } catch (IOException ex) {
            exibirAlertaErro("Navegação", "Erro ao carregar a tela: " + targetFxml, ex);
        }
    }

    /**
     * Exibe um pop-up de confirmação perguntando se o usuário realmente deseja sair
     * do sistema e, em caso afirmativo, encerra a sessão e retorna para a tela de login.
     */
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

    private static void exibirModuloEmDesenvolvimento(String modulo) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(modulo);
        alert.setHeaderText("Módulo em Desenvolvimento");
        alert.setContentText("A tela de " + modulo + " será implementada em breve.");
        alert.showAndWait();
    }

    private static void exibirAlertaErro(String titulo, String mensagem, Exception ex) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensagem + "\nDetalhes: " + ex.getMessage());
        alert.showAndWait();
    }
}
