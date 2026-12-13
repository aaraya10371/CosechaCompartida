package cosecha.servidor.datos;

import cosecha.modelo.EntidadBase;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public interface Repositorio<T extends EntidadBase> {

    long insertar(Connection con, T entidad) throws SQLException;

    T buscarPorId(Connection con, long id) throws SQLException;

    List<T> listar(Connection con) throws SQLException;

    void eliminar(Connection con, long id) throws SQLException;
}
