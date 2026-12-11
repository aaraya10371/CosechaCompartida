package cosecha.modelo;

import cosecha.excepciones.AccesoDenegadoException;
import cosecha.excepciones.ReglaNegocioException;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Acuerdo nacido de una propuesta aceptada. Guarda una copia (snapshot) de los
 * alimentos, cantidades y unidades para conservar el historial aunque la
 * publicación cambie después.
 */
public class Intercambio extends EntidadBase {

    private static final long serialVersionUID = 1L;

    private PropuestaIntercambio propuestaAceptada;
    private String alimentoPublicado;
    private BigDecimal cantidadPublicada;
    private UnidadMedida unidadPublicada;
    private String alimentoOfrecido;
    private BigDecimal cantidadOfrecida;
    private UnidadMedida unidadOfrecida;
    private String lugarEntrega;
    private LocalDateTime fechaEntrega;
    private LocalDateTime fechaCierre;
    private boolean confirmacionCultivador;
    private boolean confirmacionProponente;
    private EstadoIntercambio estado;

    public Intercambio(PropuestaIntercambio propuesta, String lugarEntrega, LocalDateTime fechaEntrega) {
        Publicacion p = propuesta.getPublicacion();
        this.propuestaAceptada = propuesta;
        this.alimentoPublicado = p.getAlimento();
        this.cantidadPublicada = p.getCantidad();
        this.unidadPublicada = p.getUnidad();
        this.alimentoOfrecido = propuesta.getAlimentoOfrecido();
        this.cantidadOfrecida = propuesta.getCantidadOfrecida();
        this.unidadOfrecida = propuesta.getUnidad();
        this.lugarEntrega = lugarEntrega.trim();
        this.fechaEntrega = fechaEntrega;
        this.estado = EstadoIntercambio.PENDIENTE_ENTREGA;
    }

    public Intercambio(long id, PropuestaIntercambio propuestaAceptada, String alimentoPublicado,
            BigDecimal cantidadPublicada, UnidadMedida unidadPublicada, String alimentoOfrecido,
            BigDecimal cantidadOfrecida, UnidadMedida unidadOfrecida, String lugarEntrega,
            LocalDateTime fechaEntrega, LocalDateTime fechaCreacion, LocalDateTime fechaCierre,
            boolean confirmacionCultivador, boolean confirmacionProponente, EstadoIntercambio estado) {
        setId(id);
        setFechaCreacion(fechaCreacion);
        this.propuestaAceptada = propuestaAceptada;
        this.alimentoPublicado = alimentoPublicado;
        this.cantidadPublicada = cantidadPublicada;
        this.unidadPublicada = unidadPublicada;
        this.alimentoOfrecido = alimentoOfrecido;
        this.cantidadOfrecida = cantidadOfrecida;
        this.unidadOfrecida = unidadOfrecida;
        this.lugarEntrega = lugarEntrega;
        this.fechaEntrega = fechaEntrega;
        this.fechaCierre = fechaCierre;
        this.confirmacionCultivador = confirmacionCultivador;
        this.confirmacionProponente = confirmacionProponente;
        this.estado = estado;
    }

    /** Cada participante confirma únicamente su propia entrega. */
    public void confirmarEntrega(long idUsuario) throws AccesoDenegadoException, ReglaNegocioException {
        exigirParticipante(idUsuario);
        if (estado != EstadoIntercambio.PENDIENTE_ENTREGA) {
            throw new ReglaNegocioException("Este intercambio ya está " + estado.getEtiqueta().toLowerCase() + ".");
        }
        if (esCultivador(idUsuario)) {
            if (confirmacionCultivador) {
                throw new ReglaNegocioException("Ya confirmaste tu entrega.");
            }
            confirmacionCultivador = true;
        } else {
            if (confirmacionProponente) {
                throw new ReglaNegocioException("Ya confirmaste tu entrega.");
            }
            confirmacionProponente = true;
        }
        if (estaCompletado()) {
            estado = EstadoIntercambio.COMPLETADO;
            fechaCierre = LocalDateTime.now();
        }
    }

    public boolean estaCompletado() {
        return confirmacionCultivador && confirmacionProponente;
    }

    /** Se puede cancelar solo si es participante y nadie confirmó todavía. */
    public void cancelar(long idUsuario) throws AccesoDenegadoException, ReglaNegocioException {
        exigirParticipante(idUsuario);
        if (estado != EstadoIntercambio.PENDIENTE_ENTREGA) {
            throw new ReglaNegocioException("Este intercambio ya está " + estado.getEtiqueta().toLowerCase() + ".");
        }
        if (confirmacionCultivador || confirmacionProponente) {
            throw new ReglaNegocioException("No se puede cancelar: ya hay una entrega confirmada.");
        }
        estado = EstadoIntercambio.CANCELADO;
        fechaCierre = LocalDateTime.now();
    }

    private void exigirParticipante(long idUsuario) throws AccesoDenegadoException {
        if (!esParticipante(idUsuario)) {
            throw new AccesoDenegadoException("No participás en este intercambio.");
        }
    }

    public Usuario getCultivador() {
        return propuestaAceptada.getPublicacion().getCultivador();
    }

    public Usuario getProponente() {
        return propuestaAceptada.getProponente();
    }

    public boolean esCultivador(long idUsuario) {
        return getCultivador().getId() == idUsuario;
    }

    public boolean esParticipante(long idUsuario) {
        return esCultivador(idUsuario) || getProponente().getId() == idUsuario;
    }

    public Usuario getContraparte(long idUsuario) {
        return esCultivador(idUsuario) ? getProponente() : getCultivador();
    }

    public boolean haConfirmado(long idUsuario) {
        return esCultivador(idUsuario) ? confirmacionCultivador : confirmacionProponente;
    }

    public String getResumenPublicado() {
        return unidadPublicada.formatear(cantidadPublicada) + " de " + alimentoPublicado.toLowerCase();
    }

    public String getResumenOfrecido() {
        return unidadOfrecida.formatear(cantidadOfrecida) + " de " + alimentoOfrecido.toLowerCase();
    }

    /** Lo que entregó el usuario indicado. */
    public String loQueEntrega(long idUsuario) {
        return esCultivador(idUsuario) ? getResumenPublicado() : getResumenOfrecido();
    }

    /** Lo que recibió el usuario indicado. */
    public String loQueRecibe(long idUsuario) {
        return esCultivador(idUsuario) ? getResumenOfrecido() : getResumenPublicado();
    }

    /** Fecha usada para ordenar el historial: cierre si existe, si no la creación. */
    public LocalDateTime getFechaReferencia() {
        return fechaCierre != null ? fechaCierre : getFechaCreacion();
    }

    public PropuestaIntercambio getPropuestaAceptada() {
        return propuestaAceptada;
    }

    public String getAlimentoPublicado() {
        return alimentoPublicado;
    }

    public BigDecimal getCantidadPublicada() {
        return cantidadPublicada;
    }

    public UnidadMedida getUnidadPublicada() {
        return unidadPublicada;
    }

    public String getAlimentoOfrecido() {
        return alimentoOfrecido;
    }

    public BigDecimal getCantidadOfrecida() {
        return cantidadOfrecida;
    }

    public UnidadMedida getUnidadOfrecida() {
        return unidadOfrecida;
    }

    public String getLugarEntrega() {
        return lugarEntrega;
    }

    public LocalDateTime getFechaEntrega() {
        return fechaEntrega;
    }

    public LocalDateTime getFechaCierre() {
        return fechaCierre;
    }

    public boolean isConfirmacionCultivador() {
        return confirmacionCultivador;
    }

    public boolean isConfirmacionProponente() {
        return confirmacionProponente;
    }

    public EstadoIntercambio getEstado() {
        return estado;
    }

    @Override
    public String descripcionCorta() {
        return getResumenPublicado() + " por " + getResumenOfrecido() + " [" + estado + "]";
    }
}
