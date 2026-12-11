package cosecha.servidor;

import cosecha.excepciones.AccesoDenegadoException;
import cosecha.excepciones.CosechaException;
import cosecha.excepciones.NoEncontradoException;
import cosecha.excepciones.ReglaNegocioException;
import cosecha.excepciones.ValidacionException;
import cosecha.modelo.CategoriaAlimento;
import cosecha.modelo.EstadoPublicacion;
import cosecha.modelo.Intercambio;
import cosecha.modelo.PropuestaIntercambio;
import cosecha.modelo.Publicacion;
import cosecha.modelo.UnidadMedida;
import cosecha.modelo.Usuario;
import cosecha.servidor.datos.ConexionBD;
import cosecha.servidor.datos.IntercambioRepositorio;
import cosecha.servidor.datos.PropuestaRepositorio;
import cosecha.servidor.datos.PublicacionRepositorio;
import cosecha.servidor.datos.UsuarioRepositorio;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;

public class ServicioIntercambios extends ServicioBase {

    private final UsuarioRepositorio usuarioRepo = new UsuarioRepositorio();
    private final PublicacionRepositorio publicacionRepo = new PublicacionRepositorio();
    private final PropuestaRepositorio propuestaRepo = new PropuestaRepositorio();
    private final IntercambioRepositorio intercambioRepo = new IntercambioRepositorio();

    public ServicioIntercambios(ConexionBD conexionBD) {
        super(conexionBD);
    }

    public Publicacion crearPublicacion(long idUsuario, String alimento, CategoriaAlimento categoria,
            BigDecimal cantidad, UnidadMedida unidad, String zona, String preferencias, String descripcion,
            LocalDate fechaLimite) throws CosechaException {
        Publicacion.validarDatos(alimento, categoria, cantidad, unidad, zona, descripcion, fechaLimite, hoy());
        return enTransaccion(con -> {
            Usuario cultivador = usuario(con, idUsuario).copiaPublica();
            Publicacion p = new Publicacion(cultivador, alimento, categoria, cantidad, unidad, zona,
                    preferencias, descripcion, fechaLimite);
            publicacionRepo.insertar(con, p);
            return completarInfo(con, p);
        });
    }

    public ArrayList<Publicacion> buscarPublicaciones(String alimento, String zona, CategoriaAlimento categoria)
            throws CosechaException {
        return enTransaccion(con -> {
            actualizarVencimientos(con);
            return new ArrayList<>(publicacionRepo.buscarDisponibles(con, alimento, zona, categoria, hoy()));
        });
    }

    public Publicacion consultarPublicacion(long idPublicacion) throws CosechaException {
        return enTransaccion(con -> {
            actualizarVencimientos(con);
            return completarInfo(con, publicacion(con, idPublicacion));
        });
    }

    public ArrayList<Publicacion> listarMisPublicaciones(long idUsuario) throws CosechaException {
        return enTransaccion(con -> {
            actualizarVencimientos(con);
            ArrayList<Publicacion> lista = new ArrayList<>(publicacionRepo.listarPorPropietario(con, idUsuario));
            for (Publicacion p : lista) {
                completarInfo(con, p);
            }
            return lista;
        });
    }

    public Publicacion editarPublicacion(long idUsuario, long idPublicacion, String alimento,
            CategoriaAlimento categoria, BigDecimal cantidad, UnidadMedida unidad, String zona,
            String preferencias, String descripcion, LocalDate fechaLimite) throws CosechaException {
        return enTransaccion(con -> {
            actualizarVencimientos(con);
            Publicacion p = publicacionPropia(con, idUsuario, idPublicacion);
            if (propuestaRepo.contarPendientes(con, idPublicacion) > 0) {
                throw new ReglaNegocioException("Este lote tiene propuestas pendientes: no se puede editar.");
            }
            p.editar(alimento, categoria, cantidad, unidad, zona, preferencias, descripcion, fechaLimite, hoy());
            publicacionRepo.actualizar(con, p);
            return completarInfo(con, p);
        });
    }

    public Publicacion retirarPublicacion(long idUsuario, long idPublicacion) throws CosechaException {
        return enTransaccion(con -> {
            actualizarVencimientos(con);
            Publicacion p = publicacionPropia(con, idUsuario, idPublicacion);
            p.retirar();
            propuestaRepo.rechazarPendientes(con, idPublicacion, 0);
            publicacionRepo.actualizarEstado(con, idPublicacion, p.getEstado());
            return completarInfo(con, p);
        });
    }

    public void eliminarPublicacion(long idUsuario, long idPublicacion) throws CosechaException {
        enTransaccion(con -> {
            actualizarVencimientos(con);
            Publicacion p = publicacionPropia(con, idUsuario, idPublicacion);
            if (p.getEstado() != EstadoPublicacion.DISPONIBLE && p.getEstado() != EstadoPublicacion.RETIRADA) {
                throw new ReglaNegocioException("Solo se pueden eliminar lotes disponibles o retirados.");
            }
            if (propuestaRepo.existeAlguna(con, idPublicacion)
                    || intercambioRepo.existePorPublicacion(con, idPublicacion)) {
                throw new ReglaNegocioException(
                        "Este lote tiene propuestas o intercambios asociados. Podés retirarlo, pero no eliminarlo.");
            }
            publicacionRepo.eliminar(con, idPublicacion);
            return null;
        });
    }

    public PropuestaIntercambio enviarPropuesta(long idUsuario, long idPublicacion, String alimento,
            BigDecimal cantidad, UnidadMedida unidad, String mensaje) throws CosechaException {
        PropuestaIntercambio.validarDatos(alimento, cantidad, unidad);
        return enTransaccion(con -> {
            actualizarVencimientos(con);
            Publicacion p = publicacionRepo.buscarParaActualizar(con, idPublicacion);
            if (p == null) {
                throw new NoEncontradoException("La publicación ya no existe.");
            }
            Usuario proponente = usuario(con, idUsuario).copiaPublica();
            if (p.esDe(idUsuario)) {
                throw new ReglaNegocioException("No podés proponer un intercambio sobre tu propia publicación.");
            }
            if (!p.estaDisponible(hoy())) {
                throw new ReglaNegocioException("Este lote ya no está disponible.");
            }
            if (propuestaRepo.existePendiente(con, idPublicacion, idUsuario)) {
                throw new ReglaNegocioException("Ya tenés una propuesta pendiente para este lote.");
            }
            PropuestaIntercambio propuesta = new PropuestaIntercambio(p, proponente, alimento, cantidad, unidad, mensaje);
            propuestaRepo.insertar(con, propuesta);
            return propuesta;
        });
    }

    public ArrayList<PropuestaIntercambio> listarPropuestasRecibidas(long idUsuario) throws CosechaException {
        return enTransaccion(con -> {
            actualizarVencimientos(con);
            return new ArrayList<>(propuestaRepo.listarRecibidas(con, idUsuario));
        });
    }

    public ArrayList<PropuestaIntercambio> listarPropuestasEnviadas(long idUsuario) throws CosechaException {
        return enTransaccion(con -> {
            actualizarVencimientos(con);
            return new ArrayList<>(propuestaRepo.listarEnviadas(con, idUsuario));
        });
    }

    // Se hace todo dentro de una sola transacción bloqueando la fila con FOR UPDATE
    public Intercambio aceptarPropuesta(long idUsuario, long idPropuesta, String lugarEntrega,
            LocalDateTime fechaEntrega) throws CosechaException {
        if (lugarEntrega == null || lugarEntrega.trim().isEmpty()) {
            throw new ValidacionException("Indicá el punto de encuentro.");
        }
        if (fechaEntrega == null) {
            throw new ValidacionException("Indicá la fecha y la hora de entrega.");
        }
        return enTransaccion(con -> {
            actualizarVencimientos(con);
            PropuestaIntercambio propuesta = propuesta(con, idPropuesta);
            Publicacion p = publicacionRepo.buscarParaActualizar(con, propuesta.getPublicacion().getId());
            if (p == null) {
                throw new NoEncontradoException("La publicación ya no existe.");
            }
            // Volver a leer la propuesta tras adquirir el bloqueo de la publicación
            propuesta = propuesta(con, idPropuesta);
            if (!p.esDe(idUsuario)) {
                throw new AccesoDenegadoException("Solo quien publicó el lote puede aceptar propuestas.");
            }
            if (!p.estaDisponible(hoy())) {
                throw new ReglaNegocioException("Este lote ya no está disponible.");
            }
            if (!propuesta.estaPendiente()) {
                throw new ReglaNegocioException("Esta propuesta ya no está pendiente.");
            }
            LocalDate dia = fechaEntrega.toLocalDate();
            if (!dia.isAfter(hoy())) {
                throw new ValidacionException("La fecha de entrega debe ser posterior a hoy.");
            }
            if (dia.isAfter(p.getFechaLimite())) {
                throw new ValidacionException("La fecha de entrega no puede pasar de la fecha límite del lote ("
                        + p.getFechaLimite() + ").");
            }
            if (!publicacionRepo.reservarSiDisponible(con, p.getId())) {
                throw new ReglaNegocioException("Este lote ya no está disponible.");
            }
            p.reservar(hoy());
            propuesta.aceptar();
            propuestaRepo.actualizarEstado(con, propuesta.getId(), propuesta.getEstado());
            propuestaRepo.rechazarPendientes(con, p.getId(), propuesta.getId());
            Intercambio intercambio = new Intercambio(propuesta, lugarEntrega, fechaEntrega);
            intercambioRepo.insertar(con, intercambio);
            return intercambio;
        });
    }

    public PropuestaIntercambio rechazarPropuesta(long idUsuario, long idPropuesta) throws CosechaException {
        return enTransaccion(con -> {
            PropuestaIntercambio propuesta = propuesta(con, idPropuesta);
            if (!propuesta.getPublicacion().esDe(idUsuario)) {
                throw new AccesoDenegadoException("Solo quien publicó el lote puede rechazar propuestas.");
            }
            propuesta.rechazar();
            propuestaRepo.actualizarEstado(con, propuesta.getId(), propuesta.getEstado());
            return propuesta;
        });
    }

    public PropuestaIntercambio cancelarPropuesta(long idUsuario, long idPropuesta) throws CosechaException {
        return enTransaccion(con -> {
            PropuestaIntercambio propuesta = propuesta(con, idPropuesta);
            if (propuesta.getProponente().getId() != idUsuario) {
                throw new AccesoDenegadoException("Solo quien envió la propuesta puede cancelarla.");
            }
            if (!propuesta.estaPendiente()) {
                throw new ReglaNegocioException("Solo se pueden cancelar propuestas pendientes.");
            }
            propuesta.cancelar();
            propuestaRepo.actualizarEstado(con, propuesta.getId(), propuesta.getEstado());
            return propuesta;
        });
    }

    public ArrayList<Intercambio> listarIntercambiosActivos(long idUsuario) throws CosechaException {
        return enLectura(con -> new ArrayList<>(intercambioRepo.listarActivos(con, idUsuario)));
    }

    public ArrayList<Intercambio> consultarHistorial(long idUsuario) throws CosechaException {
        return enLectura(con -> new ArrayList<>(intercambioRepo.listarHistorial(con, idUsuario)));
    }

    public Intercambio confirmarEntrega(long idUsuario, long idIntercambio) throws CosechaException {
        return enTransaccion(con -> {
            Intercambio i = intercambio(con, idIntercambio);
            Publicacion pub = publicacionRepo.buscarParaActualizar(con, i.getPropuestaAceptada().getPublicacion().getId());
            i = intercambio(con, idIntercambio);
            i.confirmarEntrega(idUsuario);
            if (i.estaCompletado() && pub != null) {
                pub.completar();
                publicacionRepo.actualizarEstado(con, pub.getId(), pub.getEstado());
            }
            intercambioRepo.actualizar(con, i);
            return i;
        });
    }

    public Intercambio cancelarIntercambio(long idUsuario, long idIntercambio) throws CosechaException {
        return enTransaccion(con -> {
            Intercambio i = intercambio(con, idIntercambio);
            Publicacion pub = publicacionRepo.buscarParaActualizar(con, i.getPropuestaAceptada().getPublicacion().getId());
            i = intercambio(con, idIntercambio);
            i.cancelar(idUsuario);
            PropuestaIntercambio prop = i.getPropuestaAceptada();
            prop.cancelar();
            if (pub != null) {
                pub.liberarReserva(hoy());
                publicacionRepo.actualizarEstado(con, pub.getId(), pub.getEstado());
            }
            propuestaRepo.actualizarEstado(con, prop.getId(), prop.getEstado());
            intercambioRepo.actualizar(con, i);
            return i;
        });
    }

    private void actualizarVencimientos(Connection con) throws SQLException {
        for (Long idVencida : publicacionRepo.listarIdsVencidos(con, hoy())) {
            publicacionRepo.actualizarEstado(con, idVencida, EstadoPublicacion.VENCIDA);
            propuestaRepo.rechazarPendientes(con, idVencida, 0);
        }
    }

    private Publicacion completarInfo(Connection con, Publicacion p) throws SQLException {
        p.setPropuestasPendientes(propuestaRepo.contarPendientes(con, p.getId()));
        p.setTieneAsociados(propuestaRepo.existeAlguna(con, p.getId())
                || intercambioRepo.existePorPublicacion(con, p.getId()));
        return p;
    }

    private Usuario usuario(Connection con, long id) throws NoEncontradoException, SQLException {
        Usuario u = usuarioRepo.buscarPorId(con, id);
        if (u == null) {
            throw new NoEncontradoException("La cuenta ya no existe.");
        }
        return u;
    }

    private Publicacion publicacion(Connection con, long id) throws NoEncontradoException, SQLException {
        Publicacion p = publicacionRepo.buscarPorId(con, id);
        if (p == null) {
            throw new NoEncontradoException("La publicación ya no existe.");
        }
        return p;
    }

    private Publicacion publicacionPropia(Connection con, long idUsuario, long idPublicacion)
            throws CosechaException, SQLException {
        Publicacion p = publicacionRepo.buscarParaActualizar(con, idPublicacion);
        if (p == null) {
            throw new NoEncontradoException("La publicación ya no existe.");
        }
        if (!p.esDe(idUsuario)) {
            throw new AccesoDenegadoException("Esta publicación no es tuya.");
        }
        return p;
    }

    private PropuestaIntercambio propuesta(Connection con, long id) throws NoEncontradoException, SQLException {
        PropuestaIntercambio p = propuestaRepo.buscarPorId(con, id);
        if (p == null) {
            throw new NoEncontradoException("La propuesta ya no existe.");
        }
        return p;
    }

    private Intercambio intercambio(Connection con, long id) throws NoEncontradoException, SQLException {
        Intercambio i = intercambioRepo.buscarPorId(con, id);
        if (i == null) {
            throw new NoEncontradoException("El intercambio no existe.");
        }
        return i;
    }
}
