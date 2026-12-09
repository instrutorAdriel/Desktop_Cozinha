package com.sigec.system.sigec.DAOS;

import com.sigec.system.sigec.Controllers.SolicitacoesController.SolicitacaoMock;
import com.sigec.system.sigec.DTBConfig.ConfigDataBase;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;

public class SolicitacaoDAO {

    public static List<SolicitacaoMock> listarTodasSolicitacoes() {
        List<SolicitacaoMock> lista = new ArrayList<>();
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm");

        String sql =
                "WITH solicitacoes_unificadas AS ( " +
                        "    SELECT " +
                        "        si.id_solicitacao_insumo AS id, " +
                        "        si.id_usuario, " +
                        "        si.id_turma, " +
                        "        si.data_solicitacao AS data_hora, " +
                        "        COALESCE(p.nome_produto, 'Insumo') AS item, " +
                        "        CONCAT(si.quantidade, ' ', COALESCE(si.unidade_medida, '')) AS qtd, " +
                        "        si.justificativa, " +
                        "        si.situacao, " +
                        "        'INSUMO' AS tipo " +
                        "    FROM solicitacao_insumo si " +
                        "    LEFT JOIN insumo i ON si.id_insumo = i.id_insumo " +
                        "    LEFT JOIN produto p ON i.id_produto = p.id_produto " +
                        "    UNION ALL " +
                        "    SELECT " +
                        "        su.id_solicitacao_utensilio AS id, " +
                        "        su.id_usuario, " +
                        "        su.id_turma, " +
                        "        su.data_solicitacao AS data_hora, " +
                        "        COALESCE(ut.nome_utensilio, 'Utensílio') AS item, " +
                        "        CAST(su.quantidade AS CHAR) AS qtd, " +
                        "        su.justificativa, " +
                        "        su.situacao, " +
                        "        'UTENSILIO' AS tipo " +
                        "    FROM solicitacao_utensilio su " +
                        "    LEFT JOIN utensilio ut ON su.id_utensilio = ut.id_utensilio " +
                        ") " +
                        "SELECT " +
                        "    s.id, " +
                        "    s.data_hora, " +
                        "    COALESCE(u.nome_usuario, 'Sem Nome') AS solicitante, " +
                        "    COALESCE(c.id_curso, 0) AS id_curso, " +
                        "    COALESCE(c.nome_curso, 'Sem Curso') AS nome_curso, " +
                        "    COALESCE(t.nome_turma, 'Sem Turma') AS nome_turma, " +
                        "    COALESCE(un.id_unidade, 0) AS id_unidade, " +
                        "    COALESCE(TRIM(un.nome_unidade), 'Todas') AS unidade, " +
                        "    s.item, " +
                        "    s.qtd, " +
                        "    s.justificativa, " +
                        "    s.situacao, " +
                        "    s.tipo " +
                        "FROM solicitacoes_unificadas s " +
                        "LEFT JOIN usuario u ON s.id_usuario = u.id_usuario " +
                        "LEFT JOIN turma t ON s.id_turma = t.id_turma " +
                        "LEFT JOIN curso c ON t.id_curso = c.id_curso " +
                        "LEFT JOIN laboratorio l ON t.id_laboratorio = l.id_laboratorio " +
                        "LEFT JOIN unidade un ON l.id_unidade = un.id_unidade " +
                        "ORDER BY s.data_hora DESC";

        try (Connection conn = ConfigDataBase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                int id = rs.getInt("id");
                String data = rs.getTimestamp("data_hora") != null ? sdf.format(rs.getTimestamp("data_hora")) : "";
                String solicitante = rs.getString("solicitante");
                int idCurso = rs.getInt("id_curso");
                String nomeCurso = rs.getString("nome_curso");
                String nomeTurma = rs.getString("nome_turma");
                int idUnidade = rs.getInt("id_unidade");
                String unidade = rs.getString("unidade");
                String item = rs.getString("item");
                String quantidade = rs.getString("qtd");
                String justificativa = rs.getString("justificativa");
                if (justificativa == null || justificativa.trim().isEmpty()) {
                    justificativa = "-";
                }
                String tipo = rs.getString("tipo");

                String situacaoBanco = rs.getString("situacao");
                String statusExtenso = "Pendente";
                if ("A".equalsIgnoreCase(situacaoBanco)) {
                    statusExtenso = "Aprovado";
                } else if ("R".equalsIgnoreCase(situacaoBanco)) {
                    statusExtenso = "Recusado";
                }

                lista.add(new SolicitacaoMock(
                        id,
                        data,
                        solicitante,
                        idCurso,
                        nomeCurso,
                        nomeTurma,
                        idUnidade,
                        unidade,
                        item,
                        quantidade,
                        justificativa,
                        statusExtenso,
                        tipo
                ));
            }

        } catch (Exception e) {
            System.err.println("Erro ao carregar solicitações do banco de dados: " + e.getMessage());
            e.printStackTrace();
        }

        return lista;
    }

    public static boolean atualizarStatus(int id, String novaSituacao, String tipo) {
        String tabela = "UTENSILIO".equalsIgnoreCase(tipo) ? "solicitacao_utensilio" : "solicitacao_insumo";
        String colunaId = "UTENSILIO".equalsIgnoreCase(tipo) ? "id_solicitacao_utensilio" : "id_solicitacao_insumo";

        String sql = "UPDATE " + tabela + " SET situacao = ? WHERE " + colunaId + " = ?";

        try (Connection conn = ConfigDataBase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, novaSituacao);
            stmt.setInt(2, id);

            return stmt.executeUpdate() > 0;
        } catch (Exception e) {
            System.err.println("Erro ao atualizar status da solicitação: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
}