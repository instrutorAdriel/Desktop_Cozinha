package com.sigec.system.sigec.DAOS;

import com.sigec.system.sigec.DAOS.RelatorioInsumosDAO.Opcao;
import com.sigec.system.sigec.DTBConfig.ConfigDataBase;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class FichaDAO {

    public record ItemOpcao(int id, String nome, String unidade) {
        @Override public String toString() { return nome; }
    }

    /** Para utensílios, "quantidade" é ignorada (cada peça é única, identificada pelo patrimônio). */
    public record ItemFicha(String tipo, int idItem, String nome, int quantidade, String unidade) {}

    public static List<Opcao> listarCursos() throws SQLException {
        List<Opcao> lista = new ArrayList<>();
        String sql = "SELECT id_curso, nome_curso FROM curso WHERE situacao = 'A' ORDER BY nome_curso";
        try (Connection c = ConfigDataBase.getConnection();
             PreparedStatement st = c.prepareStatement(sql);
             ResultSet rs = st.executeQuery()) {
            while (rs.next()) lista.add(new Opcao(rs.getInt(1), rs.getString(2)));
        }
        return lista;
    }

    public static List<ItemOpcao> listarProdutos() throws SQLException {
        String sql = "SELECT p.id_produto, p.nome_produto, " +
                "(SELECT i.unidade_medida FROM insumo i WHERE i.id_produto = p.id_produto LIMIT 1) AS un " +
                "FROM produto p ORDER BY p.nome_produto";
        return listarItens(sql);
    }


    public static List<ItemOpcao> listarUtensilios() throws SQLException {
        String sql = "SELECT id_utensilio, " +
                "CASE WHEN numero_patrimonio IS NULL OR numero_patrimonio = 0 " +
                "     THEN CONCAT(nome_utensilio, ' (Sem patrimônio)') " +
                "     ELSE CONCAT(nome_utensilio, ' (Pat. ', numero_patrimonio, ')') END AS nome, " +
                "'un' AS un " +
                "FROM utensilio WHERE situacao = 'A' " +
                "ORDER BY nome_utensilio, numero_patrimonio";
        return listarItens(sql);
    }

    public static List<String> listarCategorias() throws SQLException {
        List<String> lista = new ArrayList<>();
        String sql = "SELECT DISTINCT categoria FROM ficha " +
                "WHERE categoria IS NOT NULL AND TRIM(categoria) <> '' ORDER BY categoria";
        try (Connection c = ConfigDataBase.getConnection();
             PreparedStatement st = c.prepareStatement(sql);
             ResultSet rs = st.executeQuery()) {
            while (rs.next()) lista.add(rs.getString(1));
        }
        return lista;
    }



    private static List<ItemOpcao> listarItens(String sql) throws SQLException {
        List<ItemOpcao> lista = new ArrayList<>();
        try (Connection c = ConfigDataBase.getConnection();
             PreparedStatement st = c.prepareStatement(sql);
             ResultSet rs = st.executeQuery()) {
            while (rs.next()) {
                String un = rs.getString(3);
                lista.add(new ItemOpcao(rs.getInt(1), rs.getString(2), un != null ? un : "un"));
            }
        }
        return lista;
    }

    /** Insere ficha + vínculo com curso + insumos + utensílios em uma única transação. */
    public static void cadastrarFicha(String nome, String preparo, String categoria, String situacao,
                                      int idCurso, List<ItemFicha> itens) throws SQLException {
        try (Connection c = ConfigDataBase.getConnection()) {
            c.setAutoCommit(false);
            try {
                int idFicha;
                try (PreparedStatement st = c.prepareStatement(
                        "INSERT INTO ficha (nome_ficha, preparo, categoria, situacao) VALUES (?, ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    st.setString(1, nome);
                    st.setString(2, preparo);
                    st.setString(3, categoria);
                    st.setString(4, situacao);
                    st.executeUpdate();
                    try (ResultSet rs = st.getGeneratedKeys()) {
                        if (!rs.next()) throw new SQLException("ID da ficha não gerado.");
                        idFicha = rs.getInt(1);
                    }
                }

                try (PreparedStatement st = c.prepareStatement(
                        "INSERT INTO curso_ficha (id_curso, id_ficha) VALUES (?, ?)")) {
                    st.setInt(1, idCurso);
                    st.setInt(2, idFicha);
                    st.executeUpdate();
                }

                boolean temInsumo = false, temUtensilio = false;
                try (PreparedStatement ins = c.prepareStatement(
                        "INSERT INTO insumo_ficha (id_ficha, id_produto, quantidade, unidade_medida) VALUES (?, ?, ?, ?)");
                     PreparedStatement ute = c.prepareStatement(
                             "INSERT INTO utensilio_ficha (id_ficha, id_utensilio) VALUES (?, ?)")) {
                    for (ItemFicha it : itens) {
                        if ("Insumo".equals(it.tipo())) {
                            ins.setInt(1, idFicha);
                            ins.setInt(2, it.idItem());
                            ins.setInt(3, it.quantidade());
                            ins.setString(4, it.unidade());
                            ins.addBatch();
                            temInsumo = true;
                        } else {
                            ute.setInt(1, idFicha);
                            ute.setInt(2, it.idItem());
                            ute.addBatch();
                            temUtensilio = true;
                        }
                    }
                    if (temInsumo) ins.executeBatch();
                    if (temUtensilio) ute.executeBatch();
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
        }
    }
}
