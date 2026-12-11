package cosecha.servidor.datos;

import cosecha.modelo.CategoriaAlimento;
import cosecha.modelo.EstadoPublicacion;
import cosecha.modelo.Publicacion;
import cosecha.modelo.UnidadMedida;
import cosecha.modelo.Usuario;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class PublicacionRepositorio implements Repositorio<Publicacion> {

    private final UsuarioRepositorio usuarioRepo = new UsuarioRepositorio();

    @Override
    public long insertar(Connection con, Publicacion p) throws SQLException {
        String sql = "INSERT INTO publicaciones (id_cultivador, alimento, descripcion, categoria, cantidad, "
                + "unidad, zona, preferencias, fecha_limite, estado, fecha_creacion) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, p.getCultivador().getId());
            ps.setString(2, p.getAlimento());
            ps.setString(3, p.getDescripcion());
            ps.setString(4, p.getCategoria().name());
            ps.setBigDecimal(5, p.getCantidad());
            ps.setString(6, p.getUnidad().name());
            ps.setString(7, p.getZona());
            ps.setString(8, p.getPreferencias());
            ps.setDate(9, Date.valueOf(p.getFechaLimite()));
            ps.setString(10, p.getEstado().name());
            ps.setTimestamp(11, Timestamp.valueOf(p.getFechaCreacion()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    long id = keys.getLong(1);
                    p.setId(id);
                    return id;
                }
            }
        }
        throw new SQLException("No se pudo obtener el identificador de la publicación insertada.");
    }

    @Override
    public Publicacion buscarPorId(Connection con, long id) throws SQLException {
        String sql = "SELECT id, id_cultivador, alimento, descripcion, categoria, cantidad, unidad, zona, "
                + "preferencias, fecha_limite, estado, fecha_creacion FROM publicaciones WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(con, rs) : null;
            }
        }
    }

    // Bloquea la fila durante la transacción activa para evitar reservas simultáneas
    public Publicacion buscarParaActualizar(Connection con, long id) throws SQLException {
        String sql = "SELECT id, id_cultivador, alimento, descripcion, categoria, cantidad, unidad, zona, "
                + "preferencias, fecha_limite, estado, fecha_creacion FROM publicaciones WHERE id = ? FOR UPDATE";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(con, rs) : null;
            }
        }
    }

    @Override
    public List<Publicacion> listar(Connection con) throws SQLException {
        String sql = "SELECT id, id_cultivador, alimento, descripcion, categoria, cantidad, unidad, zona, "
                + "preferencias, fecha_limite, estado, fecha_creacion FROM publicaciones "
                + "ORDER BY fecha_creacion DESC, id DESC";
        List<Publicacion> lista = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(mapear(con, rs));
            }
        }
        return lista;
    }

    public List<Publicacion> buscarDisponibles(Connection con, String alimento, String zona,
            CategoriaAlimento categoria, LocalDate hoy) throws SQLException {
        String sql = "SELECT id, id_cultivador, alimento, descripcion, categoria, cantidad, unidad, zona, "
                + "preferencias, fecha_limite, estado, fecha_creacion FROM publicaciones "
                + "WHERE estado = ? AND fecha_limite >= ?"
                + (categoria != null ? " AND categoria = ?" : "")
                + " ORDER BY fecha_creacion DESC, id DESC";
        String a = normalizar(alimento);
        String z = normalizar(zona);
        List<Publicacion> resultado = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, EstadoPublicacion.DISPONIBLE.name());
            ps.setDate(2, Date.valueOf(hoy));
            if (categoria != null) {
                ps.setString(3, categoria.name());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Publicacion p = mapear(con, rs);
                    if (!a.isEmpty() && !normalizar(p.getAlimento()).contains(a)) {
                        continue;
                    }
                    if (!z.isEmpty() && !normalizar(p.getZona()).contains(z)) {
                        continue;
                    }
                    resultado.add(p);
                }
            }
        }
        return resultado;
    }

    public List<Publicacion> listarPorPropietario(Connection con, long idUsuario) throws SQLException {
        String sql = "SELECT id, id_cultivador, alimento, descripcion, categoria, cantidad, unidad, zona, "
                + "preferencias, fecha_limite, estado, fecha_creacion FROM publicaciones "
                + "WHERE id_cultivador = ? ORDER BY fecha_creacion DESC, id DESC";
        List<Publicacion> resultado = new ArrayList<>();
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

    public List<Long> listarIdsVencidos(Connection con, LocalDate hoy) throws SQLException {
        String sql = "SELECT id FROM publicaciones WHERE estado = ? AND fecha_limite < ?";
        List<Long> ids = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, EstadoPublicacion.DISPONIBLE.name());
            ps.setDate(2, Date.valueOf(hoy));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong("id"));
                }
            }
        }
        return ids;
    }

    public void actualizar(Connection con, Publicacion p) throws SQLException {
        String sql = "UPDATE publicaciones SET alimento = ?, descripcion = ?, categoria = ?, cantidad = ?, "
                + "unidad = ?, zona = ?, preferencias = ?, fecha_limite = ?, estado = ? WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, p.getAlimento());
            ps.setString(2, p.getDescripcion());
            ps.setString(3, p.getCategoria().name());
            ps.setBigDecimal(4, p.getCantidad());
            ps.setString(5, p.getUnidad().name());
            ps.setString(6, p.getZona());
            ps.setString(7, p.getPreferencias());
            ps.setDate(8, Date.valueOf(p.getFechaLimite()));
            ps.setString(9, p.getEstado().name());
            ps.setLong(10, p.getId());
            ps.executeUpdate();
        }
    }

    public void actualizarEstado(Connection con, long id, EstadoPublicacion estado) throws SQLException {
        String sql = "UPDATE publicaciones SET estado = ? WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, estado.name());
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    // Cambia a RESERVADA solo si sigue DISPONIBLE en la base de datos (bloqueo atómico de fila)
    public boolean reservarSiDisponible(Connection con, long id) throws SQLException {
        String sql = "UPDATE publicaciones SET estado = ? WHERE id = ? AND estado = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, EstadoPublicacion.RESERVADA.name());
            ps.setLong(2, id);
            ps.setString(3, EstadoPublicacion.DISPONIBLE.name());
            return ps.executeUpdate() == 1;
        }
    }

    @Override
    public void eliminar(Connection con, long id) throws SQLException {
        String sql = "DELETE FROM publicaciones WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    private Publicacion mapear(Connection con, ResultSet rs) throws SQLException {
        Usuario cultivador = usuarioRepo.buscarPorId(con, rs.getLong("id_cultivador")).copiaPublica();
        return new Publicacion(
                rs.getLong("id"),
                cultivador,
                rs.getString("alimento"),
                CategoriaAlimento.valueOf(rs.getString("categoria")),
                rs.getBigDecimal("cantidad"),
                UnidadMedida.valueOf(rs.getString("unidad")),
                rs.getString("zona"),
                rs.getString("preferencias"),
                rs.getString("descripcion"),
                rs.getDate("fecha_limite").toLocalDate(),
                EstadoPublicacion.valueOf(rs.getString("estado")),
                rs.getTimestamp("fecha_creacion").toLocalDateTime());
    }

    // Pasa a minúsculas y quita tildes para que la búsqueda sea más flexible
    private static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        return texto.trim().toLowerCase()
                .replace('á', 'a')
                .replace('é', 'e')
                .replace('í', 'i')
                .replace('ó', 'o')
                .replace('ú', 'u')
                .replace('ü', 'u');
    }
}
