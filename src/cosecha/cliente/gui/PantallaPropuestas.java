package cosecha.cliente.gui;

import cosecha.cliente.gui.componentes.Boton;
import cosecha.cliente.gui.componentes.Chip;
import cosecha.cliente.gui.componentes.PanelRedondeado;
import cosecha.comun.Operacion;
import cosecha.comun.Solicitud;
import cosecha.modelo.EstadoPropuesta;
import cosecha.modelo.PropuestaIntercambio;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;

public class PantallaPropuestas extends PantallaBase {

    private final Boton pestanaRecibidas = new Boton("Recibidas", Boton.Tipo.PRIMARIO);
    private final Boton pestanaEnviadas = new Boton("Enviadas", Boton.Tipo.SECUNDARIO);
    private final JPanel lista = Ui.columna();
    private boolean mostrarEnviadas;
    private List<PropuestaIntercambio> recibidas = new ArrayList<>();
    private List<PropuestaIntercambio> enviadas = new ArrayList<>();

    public PantallaPropuestas(VentanaPrincipal ventana) {
        super(ventana);
        Ui.agregar(contenido, Ui.encabezado("Una cosecha, muchas posibilidades", "Mis propuestas",
                "Revisá las ofertas y elegí el intercambio que mejor te funcione."));
        pestanaRecibidas.setPreferredSize(new Dimension(142, 36));
        pestanaEnviadas.setPreferredSize(new Dimension(142, 36));
        pestanaRecibidas.addActionListener(e -> cambiarPestana(false));
        pestanaEnviadas.addActionListener(e -> cambiarPestana(true));
        Ui.agregar(contenido, Ui.filaPegada(12, pestanaRecibidas, pestanaEnviadas));
        Ui.espacio(contenido, 18);
        Ui.agregar(contenido, lista);
        Ui.espacio(contenido, 4);
        Ui.agregar(contenido, Ui.cajaInfo("Vos elegís con quién compartir",
                "Las propuestas pendientes pueden cancelarse. Aceptar reserva el lote para ese intercambio "
                + "y rechaza automáticamente las demás."));
    }

    public void setMostrarEnviadas(boolean enviadas) {
        this.mostrarEnviadas = enviadas;
    }

    private void cambiarPestana(boolean enviadas) {
        mostrarEnviadas = enviadas;
        pintar();
    }

    @Override
    public void refrescar() {
        ejecutar(new Solicitud(Operacion.LISTAR_PROPUESTAS_RECIBIDAS), r1 -> {
            @SuppressWarnings("unchecked")
            List<PropuestaIntercambio> datos = (List<PropuestaIntercambio>) r1.getDatos();
            recibidas = datos;
            ejecutar(new Solicitud(Operacion.LISTAR_PROPUESTAS_ENVIADAS), r2 -> {
                @SuppressWarnings("unchecked")
                List<PropuestaIntercambio> datos2 = (List<PropuestaIntercambio>) r2.getDatos();
                enviadas = datos2;
                pintar();
            });
        });
    }

    private void pintar() {
        pestanaRecibidas.setText("Recibidas · " + recibidas.size());
        pestanaEnviadas.setText("Enviadas · " + enviadas.size());
        pestanaRecibidas.setTipo(mostrarEnviadas ? Boton.Tipo.SECUNDARIO : Boton.Tipo.PRIMARIO);
        pestanaEnviadas.setTipo(mostrarEnviadas ? Boton.Tipo.PRIMARIO : Boton.Tipo.SECUNDARIO);
        lista.removeAll();
        List<PropuestaIntercambio> actual = mostrarEnviadas ? enviadas : recibidas;
        if (actual.isEmpty()) {
            PanelRedondeado vacio = Ui.tarjeta(new BorderLayout(0, 8), 26);
            vacio.add(Estilo.etiqueta(mostrarEnviadas ? "No enviaste propuestas todavía"
                    : "Todavía no recibiste propuestas", 17, true, Estilo.VERDE_OSCURO), BorderLayout.NORTH);
            vacio.add(Estilo.etiqueta(mostrarEnviadas ? "Explorá los lotes de tus vecinos y ofrecé algo a cambio."
                    : "Cuando alguien ofrezca algo por tus lotes, aparecerá aquí.", 13, false, Estilo.TEXTO_SUAVE),
                    BorderLayout.CENTER);
            Ui.agregar(lista, vacio);
            Ui.espacio(lista, 16);
        }
        for (PropuestaIntercambio p : actual) {
            Ui.agregar(lista, crearTarjeta(p));
            Ui.espacio(lista, 16);
        }
        actualizarVista(contenido);
    }

    private JPanel crearTarjeta(PropuestaIntercambio p) {
        PanelRedondeado t = Ui.tarjeta(new BorderLayout(20, 0), 20);
        JPanel col = Ui.columna();
        Ui.agregar(col, Ui.filaPegada(0, Chip.deEstado(p.getEstado().getEtiqueta())));
        Ui.espacio(col, 10);
        String titulo = mostrarEnviadas
                ? "Ofreciste " + p.getResumenOferta() + " a " + p.getPublicacion().getCultivador().getPrimerNombre()
                : p.getProponente().getPrimerNombre() + " te ofrece " + p.getResumenOferta();
        Ui.agregar(col, Estilo.etiqueta(titulo, 18, true, Estilo.VERDE_OSCURO));
        Ui.espacio(col, 8);
        Ui.agregar(col, Estilo.etiqueta("Por el lote completo de " + p.getPublicacion().getResumenLote()
                + " · " + Estilo.fecha(p.getFechaCreacion().toLocalDate()), 13, false, Estilo.TEXTO_SUAVE));
        if (!p.getMensaje().isEmpty()) {
            Ui.espacio(col, 8);
            Ui.agregar(col, Estilo.parrafo("\"" + p.getMensaje() + "\"", 13, Estilo.TEXTO, 520));
        }
        t.add(col, BorderLayout.CENTER);

        JPanel acciones = Ui.columna();
        if (p.getEstado() == EstadoPropuesta.PENDIENTE) {
            if (mostrarEnviadas) {
                agregarAccion(acciones, new Boton("Cancelar propuesta", Boton.Tipo.PELIGRO), () -> cancelar(p));
            } else {
                agregarAccion(acciones, new Boton("Revisar y aceptar", Boton.Tipo.PRIMARIO),
                        () -> ventana.acordarEntrega(p));
                Ui.espacio(acciones, 8);
                agregarAccion(acciones, new Boton("Rechazar", Boton.Tipo.PELIGRO), () -> rechazar(p));
            }
        } else if (p.getEstado() == EstadoPropuesta.ACEPTADA) {
            agregarAccion(acciones, new Boton("Ver acuerdo", Boton.Tipo.SUAVE), () -> ventana.verIntercambios(false));
        }
        JPanel envoltura = new JPanel(new BorderLayout());
        envoltura.setOpaque(false);
        envoltura.add(acciones, BorderLayout.NORTH);
        t.add(envoltura, BorderLayout.EAST);
        return t;
    }

    private static void agregarAccion(JPanel col, Boton b, Runnable accion) {
        b.addActionListener(e -> accion.run());
        b.setPreferredSize(new Dimension(206, 36));
        JPanel fila = new Ui.Bloque(new BorderLayout());
        fila.add(b);
        Ui.agregar(col, fila);
    }

    private void rechazar(PropuestaIntercambio p) {
        if (!confirmar("Rechazar propuesta", "¿Rechazar la oferta de " + p.getProponente().getPrimerNombre()
                + " (" + p.getResumenOferta() + ")?")) {
            return;
        }
        ejecutar(new Solicitud(Operacion.RECHAZAR_PROPUESTA).con("idPropuesta", p.getId()), r -> refrescar());
    }

    private void cancelar(PropuestaIntercambio p) {
        if (!confirmar("Cancelar propuesta", "¿Cancelar tu oferta de " + p.getResumenOferta() + "?")) {
            return;
        }
        ejecutar(new Solicitud(Operacion.CANCELAR_PROPUESTA).con("idPropuesta", p.getId()), r -> refrescar());
    }

    @Override
    public String getSeccionMenu() {
        return VentanaPrincipal.PROPUESTAS;
    }
}
