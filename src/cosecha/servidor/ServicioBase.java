package cosecha.servidor;

import cosecha.excepciones.CosechaException;
import cosecha.servidor.datos.ConexionBD;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;

public abstract class ServicioBase {

    protected interface TareaBD<R> {
        R ejecutar(Connection con) throws CosechaException, SQLException;
    }

    protected final ConexionBD conexionBD;

    protected ServicioBase(ConexionBD conexionBD) {
        this.conexionBD = conexionBD;
    }

    protected <R> R enTransaccion(TareaBD<R> tarea) throws CosechaException {
        Connection con = null;
        try {
            con = conexionBD.obtenerConexion();
            conexionBD.iniciarTransaccion(con);
            R resultado = tarea.ejecutar(con);
            conexionBD.confirmar(con);
            return resultado;
        } catch (CosechaException e) {
            conexionBD.revertir(con);
            throw e;
        } catch (SQLException e) {
            conexionBD.revertir(con);
            throw new CosechaException("Error en la base de datos: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            conexionBD.revertir(con);
            throw e;
        } finally {
            conexionBD.cerrar(con);
        }
    }

    protected <R> R enLectura(TareaBD<R> tarea) throws CosechaException {
        Connection con = null;
        try {
            con = conexionBD.obtenerConexion();
            return tarea.ejecutar(con);
        } catch (SQLException e) {
            throw new CosechaException("Error al consultar la base de datos: " + e.getMessage(), e);
        } finally {
            conexionBD.cerrar(con);
        }
    }

    protected LocalDate hoy() {
        return LocalDate.now();
    }
}
