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
import cosecha.servidor.datos.AlmacenDatos;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;

public class ServicioIntercambios extends ServicioBase {

    public ServicioIntercambios(AlmacenDatos almacen) {
        super(almacen);
    }

    public Publicacion crearPublicacion(long idUsuario, String alimento, CategoriaAlimento categoria,
            BigDecimal cantidad, UnidadMedida unidad, String zona, String preferencias, String descripcion,
            LocalDate fechaLimite) throws CosechaException {
        Publicacion.validarDatos(alimento, categoria, cantidad, unidad, zona, descripcion, fechaLimite, hoy());
        return enTransaccion(() -> {
            Usuario cultivador = usuario(idUsuario);
            Publicacion p = new Publicacion(cultivador, alimento, categoria, cantidad, unidad, zona,
                    preferencias, descripcion, fechaLimite);
            almacen.publicaciones().insertar(p);
            return completarInfo(p);
        });
    }

    public ArrayList<Publicacion> buscarPublicaciones(String alimento, String zona, CategoriaAlimento categoria)
            throws CosechaException {
        return enTransaccion(() -> {
            actualizarVencimientos();
            return new ArrayList<>(almacen.publicaciones().buscarDisponibles(alimento, zona, categoria, hoy()));
        });
    }

    public Publicacion consultarPublicacion(long idPublicacion) throws CosechaException {
        return enTransaccion(() -> {
            actualizarVencimientos();
            return completarInfo(publicacion(idPublicacion));
        });
    }

    public ArrayList<Publicacion> listarMisPublicaciones(long idUsuario) throws CosechaException {
        return enTransaccion(() -> {
            actualizarVencimientos();
            ArrayList<Publicacion> lista = new ArrayList<>(almacen.publicaciones().listarPorPropietario(idUsuario));
            for (Publicacion p : lista) {
                completarInfo(p);
            }
            return lista;
        });
    }

    public Publicacion editarPublicacion(long idUsuario, long idPublicacion, String alimento,
            CategoriaAlimento categoria, BigDecimal cantidad, UnidadMedida unidad, String zona,
            String preferencias, String descripcion, LocalDate fechaLimite) throws CosechaException {
        return enTransaccion(() -> {
            actualizarVencimientos();
            Publicacion p = publicacionPropia(idUsuario, idPublicacion);
            if (!almacen.propuestas().listarPendientes(idPublicacion).isEmpty()) {
                throw new ReglaNegocioException("Este lote tiene propuestas pendientes: no se puede editar.");
            }
            p.editar(alimento, categoria, cantidad, unidad, zona, preferencias, descripcion, fechaLimite, hoy());
            almacen.publicaciones().actualizar(p);
            return completarInfo(p);
        });
    }

    public Publicacion retirarPublicacion(long idUsuario, long idPublicacion) throws CosechaException {
        return enTransaccion(() -> {
            actualizarVencimientos();
            Publicacion p = publicacionPropia(idUsuario, idPublicacion);
            p.retirar();
            almacen.propuestas().rechazarPendientes(idPublicacion, 0);
            almacen.publicaciones().actualizar(p);
            return completarInfo(p);
        });
    }

    public void eliminarPublicacion(long idUsuario, long idPublicacion) throws CosechaException {
        enTransaccion(() -> {
            actualizarVencimientos();
            Publicacion p = publicacionPropia(idUsuario, idPublicacion);
            if (p.getEstado() != EstadoPublicacion.DISPONIBLE && p.getEstado() != EstadoPublicacion.RETIRADA) {
                throw new ReglaNegocioException("Solo se pueden eliminar lotes disponibles o retirados.");
            }
            if (almacen.propuestas().existeAlguna(idPublicacion)
                    || almacen.intercambios().existePorPublicacion(idPublicacion)) {
                throw new ReglaNegocioException(
                        "Este lote tiene propuestas o intercambios asociados. Podés retirarlo, pero no eliminarlo.");
            }
            almacen.publicaciones().eliminar(idPublicacion);
            return null;
        });
    }

    public PropuestaIntercambio enviarPropuesta(long idUsuario, long idPublicacion, String alimento,
            BigDecimal cantidad, UnidadMedida unidad, String mensaje) throws CosechaException {
        PropuestaIntercambio.validarDatos(alimento, cantidad, unidad);
        return enTransaccion(() -> {
            actualizarVencimientos();
            Usuario proponente = usuario(idUsuario);
            Publicacion p = publicacion(idPublicacion);
            if (p.esDe(idUsuario)) {
                throw new ReglaNegocioException("No podés proponer un intercambio sobre tu propia publicación.");
            }
            if (!p.estaDisponible(hoy())) {
                throw new ReglaNegocioException("Este lote ya no está disponible.");
            }
            if (almacen.propuestas().existePendiente(idPublicacion, idUsuario)) {
                throw new ReglaNegocioException("Ya tenés una propuesta pendiente para este lote.");
            }
            PropuestaIntercambio propuesta = new PropuestaIntercambio(p, proponente, alimento, cantidad, unidad, mensaje);
            almacen.propuestas().insertar(propuesta);
            return propuesta;
        });
    }

    public ArrayList<PropuestaIntercambio> listarPropuestasRecibidas(long idUsuario) throws CosechaException {
        return enTransaccion(() -> {
            actualizarVencimientos();
            return new ArrayList<>(almacen.propuestas().listarRecibidas(idUsuario));
        });
    }

    public ArrayList<PropuestaIntercambio> listarPropuestasEnviadas(long idUsuario) throws CosechaException {
        return enTransaccion(() -> {
            actualizarVencimientos();
            return new ArrayList<>(almacen.propuestas().listarEnviadas(idUsuario));
        });
    }

    // Se hace todo dentro de una sola transacción para evitar reservas duplicadas al mismo tiempo
    public Intercambio aceptarPropuesta(long idUsuario, long idPropuesta, String lugarEntrega,
            LocalDateTime fechaEntrega) throws CosechaException {
        if (lugarEntrega == null || lugarEntrega.trim().isEmpty()) {
            throw new ValidacionException("Indicá el punto de encuentro.");
        }
        if (fechaEntrega == null) {
            throw new ValidacionException("Indicá la fecha y la hora de entrega.");
        }
        return enTransaccion(() -> {
            actualizarVencimientos();
            PropuestaIntercambio propuesta = propuesta(idPropuesta);
            Publicacion p = almacen.publicaciones().buscarParaActualizar(propuesta.getPublicacion().getId());
            if (p == null) {
                throw new NoEncontradoException("La publicación ya no existe.");
            }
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
            p.reservar(hoy());
            propuesta.aceptar();
            almacen.propuestas().rechazarPendientes(p.getId(), propuesta.getId());
            Intercambio intercambio = new Intercambio(propuesta, lugarEntrega, fechaEntrega);
            almacen.intercambios().insertar(intercambio);
            return intercambio;
        });
    }

    public PropuestaIntercambio rechazarPropuesta(long idUsuario, long idPropuesta) throws CosechaException {
        return enTransaccion(() -> {
            PropuestaIntercambio propuesta = propuesta(idPropuesta);
            if (!propuesta.getPublicacion().esDe(idUsuario)) {
                throw new AccesoDenegadoException("Solo quien publicó el lote puede rechazar propuestas.");
            }
            propuesta.rechazar();
            return propuesta;
        });
    }

    public PropuestaIntercambio cancelarPropuesta(long idUsuario, long idPropuesta) throws CosechaException {
        return enTransaccion(() -> {
            PropuestaIntercambio propuesta = propuesta(idPropuesta);
            if (propuesta.getProponente().getId() != idUsuario) {
                throw new AccesoDenegadoException("Solo quien envió la propuesta puede cancelarla.");
            }
            if (!propuesta.estaPendiente()) {
                throw new ReglaNegocioException("Solo se pueden cancelar propuestas pendientes.");
            }
            propuesta.cancelar();
            return propuesta;
        });
    }

    public ArrayList<Intercambio> listarIntercambiosActivos(long idUsuario) throws CosechaException {
        return enLectura(() -> new ArrayList<>(almacen.intercambios().listarActivos(idUsuario)));
    }

    public ArrayList<Intercambio> consultarHistorial(long idUsuario) throws CosechaException {
        return enLectura(() -> new ArrayList<>(almacen.intercambios().listarHistorial(idUsuario)));
    }

    public Intercambio confirmarEntrega(long idUsuario, long idIntercambio) throws CosechaException {
        return enTransaccion(() -> {
            Intercambio i = intercambio(idIntercambio);
            i.confirmarEntrega(idUsuario);
            if (i.estaCompletado()) {
                i.getPropuestaAceptada().getPublicacion().completar();
            }
            almacen.intercambios().actualizar(i);
            return i;
        });
    }

    public Intercambio cancelarIntercambio(long idUsuario, long idIntercambio) throws CosechaException {
        return enTransaccion(() -> {
            Intercambio i = intercambio(idIntercambio);
            i.cancelar(idUsuario);
            i.getPropuestaAceptada().cancelar();
            i.getPropuestaAceptada().getPublicacion().liberarReserva(hoy());
            almacen.intercambios().actualizar(i);
            return i;
        });
    }

    private void actualizarVencimientos() throws ReglaNegocioException {
        LocalDate hoy = hoy();
        for (Publicacion p : almacen.publicaciones().listarPorEstado(EstadoPublicacion.DISPONIBLE)) {
            if (p.getFechaLimite().isBefore(hoy)) {
                p.vencer();
                almacen.propuestas().rechazarPendientes(p.getId(), 0);
            }
        }
    }

    private Publicacion completarInfo(Publicacion p) {
        p.setPropuestasPendientes(almacen.propuestas().listarPendientes(p.getId()).size());
        p.setTieneAsociados(almacen.propuestas().existeAlguna(p.getId())
                || almacen.intercambios().existePorPublicacion(p.getId()));
        return p;
    }

    private Usuario usuario(long id) throws NoEncontradoException {
        Usuario u = almacen.usuarios().buscarPorId(id);
        if (u == null) {
            throw new NoEncontradoException("La cuenta ya no existe.");
        }
        return u;
    }

    private Publicacion publicacion(long id) throws NoEncontradoException {
        Publicacion p = almacen.publicaciones().buscarPorId(id);
        if (p == null) {
            throw new NoEncontradoException("La publicación ya no existe.");
        }
        return p;
    }

    private Publicacion publicacionPropia(long idUsuario, long idPublicacion) throws CosechaException {
        Publicacion p = almacen.publicaciones().buscarParaActualizar(idPublicacion);
        if (p == null) {
            throw new NoEncontradoException("La publicación ya no existe.");
        }
        if (!p.esDe(idUsuario)) {
            throw new AccesoDenegadoException("Esta publicación no es tuya.");
        }
        return p;
    }

    private PropuestaIntercambio propuesta(long id) throws NoEncontradoException {
        PropuestaIntercambio p = almacen.propuestas().buscarPorId(id);
        if (p == null) {
            throw new NoEncontradoException("La propuesta ya no existe.");
        }
        return p;
    }

    private Intercambio intercambio(long id) throws NoEncontradoException {
        Intercambio i = almacen.intercambios().buscarPorId(id);
        if (i == null) {
            throw new NoEncontradoException("El intercambio no existe.");
        }
        return i;
    }
}
