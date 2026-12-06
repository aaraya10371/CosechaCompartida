package cosecha.modelo;

public enum EstadoIntercambio {
    PENDIENTE_ENTREGA("Reservado"),
    COMPLETADO("Completado"),
    CANCELADO("Cancelado");

    private final String etiqueta;

    EstadoIntercambio(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
