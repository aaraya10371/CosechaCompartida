package cosecha.servidor.datos;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

// Maneja la conexión JDBC con Apache Derby embebido y el control de transacciones
public class ConexionBD {

    private static final String DRIVER = "org.apache.derby.jdbc.EmbeddedDriver";

    private final String rutaBaseDatos;
    private final String url;

    public ConexionBD(File carpetaBaseDatos) throws SQLException {
        try {
            Class.forName(DRIVER);
        } catch (ClassNotFoundException e) {
            throw new SQLException("No se encontró el driver JDBC de Apache Derby en lib/.", e);
        }
        File destino = carpetaBaseDatos.getAbsoluteFile();
        File padre = destino.getParentFile();
        if (padre != null && !padre.exists()) {
            padre.mkdirs();
        }
        System.setProperty("derby.stream.error.file", new File(padre != null ? padre : new File("."), "derby.log").getPath());
        this.rutaBaseDatos = destino.getPath();
        this.url = "jdbc:derby:" + this.rutaBaseDatos + ";create=true";
        inicializarTablas();
    }

    public Connection obtenerConexion() throws SQLException {
        return DriverManager.getConnection(url);
    }

    public void iniciarTransaccion(Connection con) throws SQLException {
        con.setAutoCommit(false);
    }

    public void confirmar(Connection con) throws SQLException {
        con.commit();
        con.setAutoCommit(true);
    }

    public void revertir(Connection con) {
        if (con == null) {
            return;
        }
        try {
            con.rollback();
            con.setAutoCommit(true);
        } catch (SQLException e) {
            System.err.println("Error al revertir transacción: " + e.getMessage());
        }
    }

    public void cerrar(Connection con) {
        if (con == null) {
            return;
        }
        try {
            if (!con.isClosed()) {
                con.close();
            }
        } catch (SQLException e) {
            System.err.println("Error al cerrar conexión BD: " + e.getMessage());
        }
    }

    public boolean estaVacia() throws SQLException {
        try (Connection con = obtenerConexion();
                PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM usuarios");
                ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getInt(1) == 0;
        }
    }

    public void detener() {
        try {
            DriverManager.getConnection("jdbc:derby:" + rutaBaseDatos + ";shutdown=true");
        } catch (SQLException e) {
            // Derby lanza SQLState 08006/XJ015 al cerrar correctamente y XJ004 si ya estaba cerrada
            String estado = e.getSQLState();
            if (!"08006".equals(estado) && !"XJ015".equals(estado) && !"XJ004".equals(estado)) {
                System.err.println("Aviso al cerrar la base de datos: " + e.getMessage());
            }
        }
    }

    private void inicializarTablas() throws SQLException {
        String[] sentencias = {
            "CREATE TABLE usuarios ("
                + "id BIGINT NOT NULL GENERATED ALWAYS AS IDENTITY PRIMARY KEY, "
                + "nombre_completo VARCHAR(120) NOT NULL, "
                + "correo_electronico VARCHAR(160) NOT NULL UNIQUE, "
                + "hash_contrasena VARCHAR(120) NOT NULL, "
                + "sal_contrasena VARCHAR(120) NOT NULL, "
                + "zona VARCHAR(120) NOT NULL, "
                + "fecha_creacion TIMESTAMP NOT NULL"
                + ")",
            "CREATE TABLE publicaciones ("
                + "id BIGINT NOT NULL GENERATED ALWAYS AS IDENTITY PRIMARY KEY, "
                + "id_cultivador BIGINT NOT NULL, "
                + "alimento VARCHAR(120) NOT NULL, "
                + "descripcion VARCHAR(500) NOT NULL, "
                + "categoria VARCHAR(30) NOT NULL, "
                + "cantidad DECIMAL(10, 2) NOT NULL, "
                + "unidad VARCHAR(30) NOT NULL, "
                + "zona VARCHAR(120) NOT NULL, "
                + "preferencias VARCHAR(255) NOT NULL, "
                + "fecha_limite DATE NOT NULL, "
                + "estado VARCHAR(30) NOT NULL, "
                + "fecha_creacion TIMESTAMP NOT NULL, "
                + "CONSTRAINT fk_publicacion_usuario FOREIGN KEY (id_cultivador) REFERENCES usuarios(id)"
                + ")",
            "CREATE TABLE propuestas ("
                + "id BIGINT NOT NULL GENERATED ALWAYS AS IDENTITY PRIMARY KEY, "
                + "id_publicacion BIGINT NOT NULL, "
                + "id_proponente BIGINT NOT NULL, "
                + "alimento_ofrecido VARCHAR(120) NOT NULL, "
                + "cantidad_ofrecida DECIMAL(10, 2) NOT NULL, "
                + "unidad VARCHAR(30) NOT NULL, "
                + "mensaje VARCHAR(400) NOT NULL, "
                + "estado VARCHAR(30) NOT NULL, "
                + "fecha_creacion TIMESTAMP NOT NULL, "
                + "CONSTRAINT fk_propuesta_publicacion FOREIGN KEY (id_publicacion) REFERENCES publicaciones(id), "
                + "CONSTRAINT fk_propuesta_usuario FOREIGN KEY (id_proponente) REFERENCES usuarios(id)"
                + ")",
            "CREATE TABLE intercambios ("
                + "id BIGINT NOT NULL GENERATED ALWAYS AS IDENTITY PRIMARY KEY, "
                + "id_propuesta BIGINT NOT NULL UNIQUE, "
                + "alimento_publicado VARCHAR(120) NOT NULL, "
                + "cantidad_publicada DECIMAL(10, 2) NOT NULL, "
                + "unidad_publicada VARCHAR(30) NOT NULL, "
                + "alimento_ofrecido VARCHAR(120) NOT NULL, "
                + "cantidad_ofrecida DECIMAL(10, 2) NOT NULL, "
                + "unidad_ofrecida VARCHAR(30) NOT NULL, "
                + "lugar_entrega VARCHAR(255) NOT NULL, "
                + "fecha_entrega TIMESTAMP NOT NULL, "
                + "fecha_creacion TIMESTAMP NOT NULL, "
                + "fecha_cierre TIMESTAMP, "
                + "confirmacion_cultivador BOOLEAN NOT NULL, "
                + "confirmacion_proponente BOOLEAN NOT NULL, "
                + "estado VARCHAR(30) NOT NULL, "
                + "CONSTRAINT fk_intercambio_propuesta FOREIGN KEY (id_propuesta) REFERENCES propuestas(id)"
                + ")"
        };

        try (Connection con = obtenerConexion(); Statement st = con.createStatement()) {
            for (String sql : sentencias) {
                try {
                    st.executeUpdate(sql);
                } catch (SQLException e) {
                    // X0Y32 indica que la tabla ya existía en Derby
                    if (!"X0Y32".equals(e.getSQLState())) {
                        throw e;
                    }
                }
            }
        }
    }
}
