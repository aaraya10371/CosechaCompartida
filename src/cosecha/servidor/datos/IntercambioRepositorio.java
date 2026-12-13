package cosecha.servidor.datos;

import cosecha.modelo.EstadoIntercambio;
import cosecha.modelo.Intercambio;
import cosecha.modelo.PropuestaIntercambio;
import cosecha.modelo.UnidadMedida;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class IntercambioRepositorio implements Repositorio<Intercambio> {

    private final PropuestaRepositorio propuestaRepo = new PropuestaRepositorio();

    @Override
    public long insertar(Connection con, Intercambio i) throws SQLException {
        String sql = "INSERT INTO intercambios (id_propuesta, alimento_publicado, cantidad_publicada, "
                + "unidad_publicada, alimento_ofrecido, cantidad_ofrecida, unidad_ofrecida, lugar_entrega, "
                + "fecha_entrega, fecha_creacion, fecha_cierre, confirmacion_cultivador, "
                + "confirmacion_proponente, estado) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, i.getPropuestaAceptada().getId());
            ps.setString(2, i.getAlimentoPublicado());
            ps.setBigDecimal(3, i.getCantidadPublicada());
            ps.setString(4, i.getUnidadPublicada().name());
            ps.setString(5, i.getAlimentoOfrecido());
            ps.setBigDecimal(6, i.getCantidadOfrecida());
            ps.setString(7, i.getUnidadOfrecida().name());
            ps.setString(8, i.getLugarEntrega());
            ps.setTimestamp(9, Timestamp.valueOf(i.getFechaEntrega()));
            ps.setTimestamp(10, Timestamp.valueOf(i.getFechaCreacion()));
            if (i.getFechaCierre() != null) {
                ps.setTimestamp(11, Timestamp.valueOf(i.getFechaCierre()));
            } else {
                ps.setNull(11, Types.TIMESTAMP);
            }
            ps.setBoolean(12, i.isConfirmacionCultivador());
            ps.setBoolean(13, i.isConfirmacionProponente());
            ps.setString(14, i.getEstado().name());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    long id = keys.getLong(1);
                    i.setId(id);
                    return id;
                }
            }
        }
        throw new SQLException("No se pudo obtener el identificador del intercambio insertado.");
    }

    @Override
    public Intercambio buscarPorId(Connection con, long id) throws SQLException {
        String sql = "SELECT id, id_propuesta, alimento_publicado, cantidad_publicada, unidad_publicada, "
                + "alimento_ofrecido, cantidad_ofrecida, unidad_ofrecida, lugar_entrega, fecha_entrega, "
                + "fecha_creacion, fecha_cierre, confirmacion_cultivador, confirmacion_proponente, estado "
                + "FROM intercambios WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(con, rs) : null;
            }
        }
    }

    @Override
    public List<Intercambio> listar(Connection con) throws SQLException {
        String sql = "SELECT id, id_propuesta, alimento_publicado, cantidad_publicada, unidad_publicada, "
                + "alimento_ofrecido, cantidad_ofrecida, unidad_ofrecida, lugar_entrega, fecha_entrega, "
                + "fecha_creacion, fecha_cierre, confirmacion_cultivador, confirmacion_proponente, estado "
                + "FROM intercambios ORDER BY fecha_creacion DESC, id DESC";
        List<Intercambio> lista = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(mapear(con, rs));
            }
        }
        return lista;
    }

    public List<Intercambio> listarActivos(Connection con, long idUsuario) throws SQLException {
        String sql = "SELECT i.id, i.id_propuesta, i.alimento_publicado, i.cantidad_publicada, "
                + "i.unidad_publicada, i.alimento_ofrecido, i.cantidad_ofrecida, i.unidad_ofrecida, "
                + "i.lugar_entrega, i.fecha_entrega, i.fecha_creacion, i.fecha_cierre, "
                + "i.confirmacion_cultivador, i.confirmacion_proponente, i.estado "
                + "FROM intercambios i "
                + "INNER JOIN propuestas pr ON i.id_propuesta = pr.id "
                + "INNER JOIN publicaciones pu ON pr.id_publicacion = pu.id "
                + "WHERE (pu.id_cultivador = ? OR pr.id_proponente = ?) AND i.estado = ? "
                + "ORDER BY i.fecha_creacion DESC, i.id DESC";
        List<Intercambio> resultado = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, idUsuario);
            ps.setLong(2, idUsuario);
            ps.setString(3, EstadoIntercambio.PENDIENTE_ENTREGA.name());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultado.add(mapear(con, rs));
                }
            }
        }
        return resultado;
    }

    public List<Intercambio> listarHistorial(Connection con, long idUsuario) throws SQLException {
        String sql = "SELECT i.id, i.id_propuesta, i.alimento_publicado, i.cantidad_publicada, "
                + "i.unidad_publicada, i.alimento_ofrecido, i.cantidad_ofrecida, i.unidad_ofrecida, "
                + "i.lugar_entrega, i.fecha_entrega, i.fecha_creacion, i.fecha_cierre, "
                + "i.confirmacion_cultivador, i.confirmacion_proponente, i.estado "
                + "FROM intercambios i "
                + "INNER JOIN propuestas pr ON i.id_propuesta = pr.id "
                + "INNER JOIN publicaciones pu ON pr.id_publicacion = pu.id "
                + "WHERE (pu.id_cultivador = ? OR pr.id_proponente = ?) AND i.estado <> ? "
                + "ORDER BY COALESCE(i.fecha_cierre, i.fecha_creacion) DESC, i.id DESC";
        List<Intercambio> lista = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, idUsuario);
            ps.setLong(2, idUsuario);
            ps.setString(3, EstadoIntercambio.PENDIENTE_ENTREGA.name());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapear(con, rs));
                }
            }
        }
        return lista;
    }

    public boolean existePorPublicacion(Connection con, long idPublicacion) throws SQLException {
        String sql = "SELECT COUNT(*) FROM intercambios i "
                + "INNER JOIN propuestas pr ON i.id_propuesta = pr.id "
                + "WHERE pr.id_publicacion = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, idPublicacion);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public void actualizar(Connection con, Intercambio i) throws SQLException {
        String sql = "UPDATE intercambios SET fecha_cierre = ?, confirmacion_cultivador = ?, "
                + "confirmacion_proponente = ?, estado = ? WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            if (i.getFechaCierre() != null) {
                ps.setTimestamp(1, Timestamp.valueOf(i.getFechaCierre()));
            } else {
                ps.setNull(1, Types.TIMESTAMP);
            }
            ps.setBoolean(2, i.isConfirmacionCultivador());
            ps.setBoolean(3, i.isConfirmacionProponente());
            ps.setString(4, i.getEstado().name());
            ps.setLong(5, i.getId());
            ps.executeUpdate();
        }
    }

    @Override
    public void eliminar(Connection con, long id) throws SQLException {
        String sql = "DELETE FROM intercambios WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    private Intercambio mapear(Connection con, ResultSet rs) throws SQLException {
        PropuestaIntercambio prop = propuestaRepo.buscarPorId(con, rs.getLong("id_propuesta"));
        Timestamp cierre = rs.getTimestamp("fecha_cierre");
        LocalDateTime fechaCierre = cierre != null ? cierre.toLocalDateTime() : null;
        return new Intercambio(
                rs.getLong("id"),
                prop,
                rs.getString("alimento_publicado"),
                rs.getBigDecimal("cantidad_publicada"),
                UnidadMedida.valueOf(rs.getString("unidad_publicada")),
                rs.getString("alimento_ofrecido"),
                rs.getBigDecimal("cantidad_ofrecida"),
                UnidadMedida.valueOf(rs.getString("unidad_ofrecida")),
                rs.getString("lugar_entrega"),
                rs.getTimestamp("fecha_entrega").toLocalDateTime(),
                rs.getTimestamp("fecha_creacion").toLocalDateTime(),
                fechaCierre,
                rs.getBoolean("confirmacion_cultivador"),
                rs.getBoolean("confirmacion_proponente"),
                EstadoIntercambio.valueOf(rs.getString("estado")));
    }
}
