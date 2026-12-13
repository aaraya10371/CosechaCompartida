package cosecha.servidor.datos;

import cosecha.modelo.Usuario;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class UsuarioRepositorio implements Repositorio<Usuario> {

    @Override
    public long insertar(Connection con, Usuario usuario) throws SQLException {
        String sql = "INSERT INTO usuarios (nombre_completo, correo_electronico, hash_contrasena, "
                + "sal_contrasena, zona, fecha_creacion) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, usuario.getNombreCompleto());
            ps.setString(2, usuario.getCorreoElectronico());
            ps.setString(3, usuario.getHashContrasena());
            ps.setString(4, usuario.getSalContrasena());
            ps.setString(5, usuario.getZona());
            ps.setTimestamp(6, Timestamp.valueOf(usuario.getFechaCreacion()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    long id = keys.getLong(1);
                    usuario.setId(id);
                    return id;
                }
            }
        }
        throw new SQLException("No se pudo obtener el identificador del usuario insertado.");
    }

    @Override
    public Usuario buscarPorId(Connection con, long id) throws SQLException {
        String sql = "SELECT id, nombre_completo, correo_electronico, hash_contrasena, sal_contrasena, "
                + "zona, fecha_creacion FROM usuarios WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    public Usuario buscarPorCorreo(Connection con, String correoNormalizado) throws SQLException {
        String sql = "SELECT id, nombre_completo, correo_electronico, hash_contrasena, sal_contrasena, "
                + "zona, fecha_creacion FROM usuarios WHERE correo_electronico = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, correoNormalizado);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    @Override
    public List<Usuario> listar(Connection con) throws SQLException {
        String sql = "SELECT id, nombre_completo, correo_electronico, hash_contrasena, sal_contrasena, "
                + "zona, fecha_creacion FROM usuarios ORDER BY id";
        List<Usuario> lista = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(mapear(rs));
            }
        }
        return lista;
    }

    public void actualizarPerfil(Connection con, Usuario usuario) throws SQLException {
        String sql = "UPDATE usuarios SET nombre_completo = ?, zona = ? WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, usuario.getNombreCompleto());
            ps.setString(2, usuario.getZona());
            ps.setLong(3, usuario.getId());
            ps.executeUpdate();
        }
    }

    @Override
    public void eliminar(Connection con, long id) throws SQLException {
        String sql = "DELETE FROM usuarios WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    private static Usuario mapear(ResultSet rs) throws SQLException {
        Usuario u = new Usuario(
                rs.getString("nombre_completo"),
                rs.getString("correo_electronico"),
                rs.getString("hash_contrasena"),
                rs.getString("sal_contrasena"),
                rs.getString("zona"));
        u.setId(rs.getLong("id"));
        u.setFechaCreacion(rs.getTimestamp("fecha_creacion").toLocalDateTime());
        return u;
    }
}
