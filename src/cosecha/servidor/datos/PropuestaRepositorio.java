package cosecha.servidor.datos;

import cosecha.modelo.EstadoPropuesta;
import cosecha.modelo.PropuestaIntercambio;
import cosecha.modelo.Publicacion;
import cosecha.modelo.UnidadMedida;
import cosecha.modelo.Usuario;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class PropuestaRepositorio implements Repositorio<PropuestaIntercambio> {

    private final PublicacionRepositorio publicacionRepo = new PublicacionRepositorio();
    private final UsuarioRepositorio usuarioRepo = new UsuarioRepositorio();

    @Override
    public long insertar(Connection con, PropuestaIntercambio p) throws SQLException {
        String sql = "INSERT INTO propuestas (id_publicacion, id_proponente, alimento_ofrecido, "
                + "cantidad_ofrecida, unidad, mensaje, estado, fecha_creacion) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, p.getPublicacion().getId());
            ps.setLong(2, p.getProponente().getId());
            ps.setString(3, p.getAlimentoOfrecido());
            ps.setBigDecimal(4, p.getCantidadOfrecida());
            ps.setString(5, p.getUnidad().name());
            ps.setString(6, p.getMensaje());
            ps.setString(7, p.getEstado().name());
            ps.setTimestamp(8, Timestamp.valueOf(p.getFechaCreacion()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    long id = keys.getLong(1);
                    p.setId(id);
                    return id;
                }
            }
        }
        throw new SQLException("No se pudo obtener el identificador de la propuesta insertada.");
    }

    @Override
    public PropuestaIntercambio buscarPorId(Connection con, long id) throws SQLException {
        String sql = "SELECT id, id_publicacion, id_proponente, alimento_ofrecido, cantidad_ofrecida, "
                + "unidad, mensaje, estado, fecha_creacion FROM propuestas WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(con, rs) : null;
            }
        }
    }

    @Override
    public List<PropuestaIntercambio> listar(Connection con) throws SQLException {
        String sql = "SELECT id, id_publicacion, id_proponente, alimento_ofrecido, cantidad_ofrecida, "
                + "unidad, mensaje, estado, fecha_creacion FROM propuestas ORDER BY fecha_creacion DESC, id DESC";
        List<PropuestaIntercambio> lista = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(mapear(con, rs));
            }
        }
        return lista;
    }

    public List<PropuestaIntercambio> listarRecibidas(Connection con, long idUsuario) throws SQLException {
        String sql = "SELECT pr.id, pr.id_publicacion, pr.id_proponente, pr.alimento_ofrecido, "
                + "pr.cantidad_ofrecida, pr.unidad, pr.mensaje, pr.estado, pr.fecha_creacion "
                + "FROM propuestas pr INNER JOIN publicaciones pu ON pr.id_publicacion = pu.id "
                + "WHERE pu.id_cultivador = ? ORDER BY pr.fecha_creacion DESC, pr.id DESC";
        List<PropuestaIntercambio> resultado = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, idUsuario);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultado.add(mapear(con, rs));
                }
            }
        }
        return resultado;
    }

    public List<PropuestaIntercambio> listarEnviadas(Connection con, long idUsuario) throws SQLException {
        String sql = "SELECT id, id_publicacion, id_proponente, alimento_ofrecido, cantidad_ofrecida, "
                + "unidad, mensaje, estado, fecha_creacion FROM propuestas "
                + "WHERE id_proponente = ? ORDER BY fecha_creacion DESC, id DESC";
        List<PropuestaIntercambio> resultado = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, idUsuario);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultado.add(mapear(con, rs));
                }
            }
        }
        return resultado;
    }

    public boolean existePendiente(Connection con, long idPublicacion, long idProponente) throws SQLException {
        String sql = "SELECT COUNT(*) FROM propuestas WHERE id_publicacion = ? AND id_proponente = ? AND estado = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, idPublicacion);
            ps.setLong(2, idProponente);
            ps.setString(3, EstadoPropuesta.PENDIENTE.name());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public int contarPendientes(Connection con, long idPublicacion) throws SQLException {
        String sql = "SELECT COUNT(*) FROM propuestas WHERE id_publicacion = ? AND estado = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, idPublicacion);
            ps.setString(2, EstadoPropuesta.PENDIENTE.name());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public boolean existeAlguna(Connection con, long idPublicacion) throws SQLException {
        String sql = "SELECT COUNT(*) FROM propuestas WHERE id_publicacion = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, idPublicacion);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public void actualizarEstado(Connection con, long id, EstadoPropuesta estado) throws SQLException {
        String sql = "UPDATE propuestas SET estado = ? WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, estado.name());
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    public int rechazarPendientes(Connection con, long idPublicacion, long idAceptada) throws SQLException {
        String sql = "UPDATE propuestas SET estado = ? WHERE id_publicacion = ? AND estado = ? AND id <> ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, EstadoPropuesta.RECHAZADA.name());
            ps.setLong(2, idPublicacion);
            ps.setString(3, EstadoPropuesta.PENDIENTE.name());
            ps.setLong(4, idAceptada);
            return ps.executeUpdate();
        }
    }

    @Override
    public void eliminar(Connection con, long id) throws SQLException {
        String sql = "DELETE FROM propuestas WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    private PropuestaIntercambio mapear(Connection con, ResultSet rs) throws SQLException {
        Publicacion pub = publicacionRepo.buscarPorId(con, rs.getLong("id_publicacion"));
        Usuario proponente = usuarioRepo.buscarPorId(con, rs.getLong("id_proponente")).copiaPublica();
        return new PropuestaIntercambio(
                rs.getLong("id"),
                pub,
                proponente,
                rs.getString("alimento_ofrecido"),
                rs.getBigDecimal("cantidad_ofrecida"),
                UnidadMedida.valueOf(rs.getString("unidad")),
                rs.getString("mensaje"),
                EstadoPropuesta.valueOf(rs.getString("estado")),
                rs.getTimestamp("fecha_creacion").toLocalDateTime());
    }
}
