package cosecha.cliente.gui;

import cosecha.cliente.gui.componentes.Boton;
import cosecha.cliente.gui.componentes.CampoTexto;
import cosecha.cliente.gui.componentes.PanelRedondeado;
import cosecha.comun.Operacion;
import cosecha.comun.Solicitud;
import cosecha.excepciones.CosechaException;
import cosecha.modelo.PropuestaIntercambio;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.time.LocalDate;
import java.time.LocalDateTime;
import javax.swing.JPanel;

public class PantallaAcordarEntrega extends PantallaBase {

    private PropuestaIntercambio propuesta;
    private final JPanel resumen = Ui.columna();
    private final CampoTexto lugar = new CampoTexto("Entrada del parque central de San Ramón");
    private final CampoTexto fecha = new CampoTexto("17/10/2026");
    private final CampoTexto hora = new CampoTexto("10:00");
    private final JPanel aviso = new Ui.Bloque(new BorderLayout());

    public PantallaAcordarEntrega(VentanaPrincipal ventana) {
        super(ventana);
        Ui.agregar(contenido, Ui.encabezado("Un paso más para compartir", "Pongámonos de acuerdo",
                "Elegí un punto de encuentro y una fecha para la entrega."));

        JPanel dos = new Ui.Bloque(new BorderLayout(24, 0));
        PanelRedondeado izq = Ui.tarjeta(new BorderLayout(), 24, Estilo.VERDE);
        izq.setPreferredSize(new Dimension(340, 330));
        izq.add(resumen, BorderLayout.NORTH);
        dos.add(izq, BorderLayout.WEST);

        PanelRedondeado der = Ui.tarjeta(new BorderLayout(), 24);
        JPanel col = Ui.columna();
        Ui.agregar(col, Ui.campo("Punto de encuentro", lugar));
        Ui.espacio(col, 14);
        Ui.agregar(col, Ui.dosColumnas(Ui.campo("Fecha (dd/mm/aaaa)", fecha), Ui.campo("Hora (24 h)", hora)));
        Ui.espacio(col, 16);
        Ui.agregar(col, aviso);
        Ui.espacio(col, 18);
        Boton volver = new Boton("Volver", Boton.Tipo.SECUNDARIO);
        volver.addActionListener(e -> ventana.mostrar(VentanaPrincipal.PROPUESTAS));
        Boton aceptar = new Boton("Aceptar y reservar lote  →", Boton.Tipo.PRIMARIO);
        aceptar.addActionListener(e -> aceptar());
        JPanel botones = new Ui.Bloque(new BorderLayout(12, 0));
        volver.setPreferredSize(new Dimension(120, 36));
        botones.add(volver, BorderLayout.WEST);
        botones.add(aceptar, BorderLayout.CENTER);
        Ui.agregar(col, botones);
        der.add(col, BorderLayout.NORTH);
        JPanel envolturaDer = new JPanel(new BorderLayout());
        envolturaDer.setOpaque(false);
        envolturaDer.add(der, BorderLayout.NORTH);
        dos.add(envolturaDer, BorderLayout.CENTER);
        Ui.agregar(contenido, dos);
    }

    public void setPropuesta(PropuestaIntercambio propuesta) {
        this.propuesta = propuesta;
        lugar.setText("");
        fecha.setText(Estilo.fechaCorta(LocalDate.now().plusDays(1)));
        hora.setText("10:00");
    }

    @Override
    public void refrescar() {
        resumen.removeAll();
        aviso.removeAll();
        if (propuesta == null) {
            return;
        }
        String yo = ventana.getUsuario().getPrimerNombre().toUpperCase();
        String otro = propuesta.getProponente().getPrimerNombre().toUpperCase();
        Ui.agregar(resumen, Estilo.etiqueta("Tu próximo intercambio", 18, true, Estilo.BLANCO));
        Ui.espacio(resumen, 16);
        Ui.agregar(resumen, Estilo.etiqueta(yo + " ENTREGA", 10, false, Estilo.VERDE_CLARO_TEXTO));
        Ui.espacio(resumen, 8);
        Ui.agregar(resumen, Estilo.etiqueta(propuesta.getPublicacion().getResumenLote(), 24, true, Estilo.BLANCO));
        Ui.espacio(resumen, 14);
        Ui.agregar(resumen, Estilo.etiqueta("A cambio de", 22, true, Estilo.VERDE_CLARO_TEXTO));
        Ui.espacio(resumen, 14);
        Ui.agregar(resumen, Estilo.etiqueta(otro + " ENTREGA", 10, false, Estilo.VERDE_CLARO_TEXTO));
        Ui.espacio(resumen, 8);
        Ui.agregar(resumen, Estilo.etiqueta(propuesta.getResumenOferta(), 24, true, Estilo.BLANCO));
        Ui.espacio(resumen, 18);
        Ui.agregar(resumen, Estilo.parrafo("Al aceptar, tu lote se reserva y las otras propuestas pendientes se "
                + "rechazan.", 12, Estilo.BLANCO, 270));

        Ui.agregar(aviso, Ui.cajaInfo("Los dos verán estos datos",
                "La fecha debe ser posterior a hoy y estar dentro de la disponibilidad del lote: hasta el "
                + Estilo.fechaLarga(propuesta.getPublicacion().getFechaLimite()) + "."));
        actualizarVista(contenido);
    }

    private void aceptar() {
        LocalDateTime cuando;
        try {
            cuando = LocalDateTime.of(Estilo.leerFecha(fecha.getText()), Estilo.leerHora(hora.getText()));
        } catch (CosechaException e) {
            mostrarError(e);
            return;
        }
        Solicitud s = new Solicitud(Operacion.ACEPTAR_PROPUESTA)
                .con("idPropuesta", propuesta.getId())
                .con("lugar", lugar.getText())
                .con("fechaEntrega", cuando);
        ejecutar(s, r -> {
            mostrarInfo(r.getMensaje());
            propuesta = null;
            ventana.verIntercambios(false);
        });
    }

    @Override
    public String getSeccionMenu() {
        return VentanaPrincipal.PROPUESTAS;
    }
}
