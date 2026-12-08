package com.sigec.system.sigec.DAOS;

import com.sigec.system.sigec.DTBConfig.ConfigDataBase;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class ExcluirContaDAO {

    // Schema real (Dump20261203.sql): usuario.situacao CHAR(1) -> 'A' ativo / 'I' inativo
    private static final String TABELA = "usuario";
    private static final String COL_ID = "id_usuario";
    private static final String COL_NOME = "nome_usuario";
    private static final String COL_EMAIL = "email";
    private static final String COL_STATUS = "situacao";
    private static final String ATIVO = "A";
    private static final String INATIVO = "I";

    public record Conta(int id, String nome, String email) {
        @Override
        public String toString() {
            return email.isBlank() ? nome : nome + "  •  " + email;
        }
    }

    public List<Conta> listar(boolean ativas) throws SQLException {
        String sql = "SELECT " + COL_ID + ", " + COL_NOME + ", " + COL_EMAIL
                + " FROM " + TABELA + " WHERE " + COL_STATUS + " = ? ORDER BY " + COL_NOME;
        List<Conta> contas = new ArrayList<>();
        try (Connection c = ConfigDataBase.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, ativas ? ATIVO : INATIVO);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    contas.add(new Conta(rs.getInt(1),
                            Objects.toString(rs.getString(2), ""),
                            Objects.toString(rs.getString(3), "")));
                }
            }
        }
        return contas;
    }

    /** Inativa (ativar=false) ou reativa (ativar=true) as contas informadas em um único UPDATE atômico. */
    public int alterarStatus(Collection<Integer> ids, boolean ativar) throws SQLException {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        String marcadores = String.join(",", Collections.nCopies(ids.size(), "?"));
        String sql = "UPDATE " + TABELA + " SET " + COL_STATUS + " = ? WHERE " + COL_ID + " IN (" + marcadores + ")";
        try (Connection c = ConfigDataBase.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, ativar ? ATIVO : INATIVO);
            int i = 2;
            for (Integer id : ids) {
                ps.setInt(i++, id);
            }
            return ps.executeUpdate();
        }
    }
}