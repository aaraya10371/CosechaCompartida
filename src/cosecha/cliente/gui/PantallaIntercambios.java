package cosecha.cliente.gui;

import cosecha.cliente.gui.componentes.Boton;
import cosecha.cliente.gui.componentes.Chip;
import cosecha.cliente.gui.componentes.PanelRedondeado;
import cosecha.comun.Operacion;
import cosecha.comun.Solicitud;
import cosecha.modelo.EstadoIntercambio;
import cosecha.modelo.Intercambio;
import cosecha.modelo.Usuario;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.JLabel;
import javax.swing.JPanel;

public class PantallaIntercambios extends PantallaBase {

    private final Boton pestanaPendientes = new Boton("Pendientes", Boton.Tipo.PRIMARIO);
    private final Boton pestanaHistorial = new Boton("Historial", Boton.Tipo.SECUNDARIO);
    private final JPanel cuerpo = Ui.columna();
    private final JLabel antetitulo = Estilo.etiqueta("", 11, false, Estilo.VERDE);
    private final JLabel titulo = Estilo.etiqueta("", 30, true, Estilo.VERDE_OSCURO);
    private final JLabel subtitulo = Estilo.etiqueta("", 13, false, Estilo.TEXTO_SUAVE);
    private boolean mostrarHistorial;
    private List<Intercambio> activos = new ArrayList<>();
    private List<Intercambio> historial = new ArrayList<>();

    public PantallaIntercambios(VentanaPrincipal ventana) {
        super(ventana);
        Ui.agregar(contenido, antetitulo);
        Ui.espacio(contenido, 14);
        Ui.agregar(contenido, titulo);
        Ui.espacio(contenido, 12);
        Ui.agregar(contenido, subtitulo);
        Ui.espacio(contenido, 22);
        pestanaPendientes.setPreferredSize(new Dimension(150, 36));
        pestanaHistorial.setPreferredSize(new Dimension(150, 36));
        pestanaPendientes.addActionListener(e -> cambiar(false));
        pestanaHistorial.addActionListener(e -> cambiar(true));
        Ui.agregar(contenido, Ui.filaPegada(12, pestanaPendientes, pestanaHistorial));
        Ui.espacio(contenido, 18);
        Ui.agregar(contenido, cuerpo);
    }

    public void setMostrarHistorial(boolean historial) {
        this.mostrarHistorial = historial;
    }

    private void cambiar(boolean historial) {
        mostrarHistorial = historial;
        pintar();
    }

    @Override
    public void refrescar() {
        ejecutar(new Solicitud(Operacion.LISTAR_INTERCAMBIOS_ACTIVOS), r1 -> {
            @SuppressWarnings("unchecked")
            List<Intercambio> a = (List<Intercambio>) r1.getDatos();
            activos = a;
            ejecutar(new Solicitud(Operacion.CONSULTAR_HISTORIAL), r2 -> {
                @SuppressWarnings("unchecked")
                List<Intercambio> h = (List<Intercambio>) r2.getDatos();
                historial = h;
                pintar();
            });
        });
    }

    private void pintar() {
        pestanaPendientes.setText("Pendientes · " + activos.size());
        pestanaPendientes.setTipo(mostrarHistorial ? Boton.Tipo.SECUNDARIO : Boton.Tipo.PRIMARIO);
        pestanaHistorial.setTipo(mostrarHistorial ? Boton.Tipo.PRIMARIO : Boton.Tipo.SECUNDARIO);
        if (mostrarHistorial) {
            antetitulo.setText("LO QUE HEMOS COMPARTIDO");
            titulo.setText("Cada intercambio cuenta.");
            subtitulo.setText("Un registro de tus acuerdos, sus alimentos y las personas con las que compartiste.");
        } else {
            antetitulo.setText("DE LA PROPUESTA AL ENCUENTRO");
            titulo.setText("Ya casi comparten su cosecha.");
            subtitulo.setText("Revisá los detalles y confirmá tu entrega cuando se hayan encontrado.");
        }
        cuerpo.removeAll();
        if (mostrarHistorial) {
            pintarHistorial();
        } else {
            pintarActivos();
        }
        actualizarVista(contenido);
    }

    private void pintarActivos() {
        if (activos.isEmpty()) {
            PanelRedondeado vacio = Ui.tarjeta(new BorderLayout(0, 8), 26);
            vacio.add(Estilo.etiqueta("No tenés entregas pendientes", 17, true, Estilo.VERDE_OSCURO),
                    BorderLayout.NORTH);
            vacio.add(Estilo.etiqueta("Cuando aceptes una propuesta o acepten la tuya, el acuerdo aparecerá aquí.",
                    13, false, Estilo.TEXTO_SUAVE), BorderLayout.CENTER);
            Ui.agregar(cuerpo, vacio);
            return;
        }
        for (Intercambio i : activos) {
            Ui.agregar(cuerpo, crearSeguimiento(i));
            Ui.espacio(cuerpo, 22);
        }
    }

    private JPanel crearSeguimiento(Intercambio i) {
        long yo = ventana.getUsuario().getId();
        Usuario cultivador = i.getCultivador();
        Usuario proponente = i.getProponente();

        JPanel dos = new Ui.Bloque(new GridLayout(1, 2, 24, 0));

        PanelRedondeado izq = Ui.tarjeta(new BorderLayout(), 24);
        JPanel c1 = Ui.columna();
        Ui.agregar(c1, Ui.filaPegada(0, Chip.deEstado(i.getEstado().getEtiqueta())));
        Ui.espacio(c1, 16);
        Ui.agregar(c1, Estilo.etiqueta(cultivador.getPrimerNombre() + " y " + proponente.getPrimerNombre(), 26, true,
                Estilo.VERDE_OSCURO));
        Ui.espacio(c1, 12);
        Ui.agregar(c1, Estilo.parrafo(i.getResumenPublicado() + "  por  " + i.getResumenOfrecido(), 16,
                Estilo.VERDE_OSCURO, 360));
        Ui.espacio(c1, 16);
        PanelRedondeado cita = Ui.tarjeta(new BorderLayout(0, 6), 16, Estilo.VERDE_SUAVE);
        cita.add(Estilo.etiqueta(Estilo.fechaHora(i.getFechaEntrega()), 12, true, Estilo.VERDE_OSCURO),
                BorderLayout.NORTH);
        cita.add(Estilo.parrafo(i.getLugarEntrega(), 13, Estilo.TEXTO_SUAVE, 330), BorderLayout.CENTER);
        Ui.agregar(c1, cita);
        Ui.espacio(c1, 14);
        Ui.agregar(c1, Estilo.parrafo("Vos entregás " + i.loQueEntrega(yo) + " y recibís " + i.loQueRecibe(yo)
                + ".", 13, Estilo.TEXTO_SUAVE, 360));
        izq.add(c1, BorderLayout.NORTH);
        dos.add(izq);

        PanelRedondeado der = Ui.tarjeta(new BorderLayout(), 24);
        JPanel c2 = Ui.columna();
        Ui.agregar(c2, Estilo.etiqueta("Confirmaciones de entrega", 18, true, Estilo.VERDE_OSCURO));
        Ui.espacio(c2, 14);
        Ui.agregar(c2, cajaConfirmacion(1, cultivador, i.isConfirmacionCultivador(), yo,
                "Entrega " + i.getResumenPublicado() + "."));
        Ui.espacio(c2, 10);
        Ui.agregar(c2, cajaConfirmacion(2, proponente, i.isConfirmacionProponente(), yo,
                "Entrega " + i.getResumenOfrecido() + "."));
        Ui.espacio(c2, 16);

        boolean yaConfirme = i.haConfirmado(yo);
        boolean alguienConfirmo = i.isConfirmacionCultivador() || i.isConfirmacionProponente();
        Boton confirmar = new Boton(yaConfirme ? "Ya confirmaste tu entrega" : "Confirmar mi entrega",
                Boton.Tipo.PRIMARIO);
        confirmar.setEnabled(!yaConfirme);
        confirmar.addActionListener(e -> confirmarEntrega(i));
        JPanel fila = new Ui.Bloque(new BorderLayout());
        fila.add(confirmar);
        Ui.agregar(c2, fila);
        Ui.espacio(c2, 6);
        Boton cancelar = new Boton("Cancelar intercambio", Boton.Tipo.PELIGRO);
        cancelar.setEnabled(!alguienConfirmo);
        cancelar.addActionListener(e -> cancelarIntercambio(i));
        JPanel fila2 = new Ui.Bloque(new BorderLayout());
        fila2.add(cancelar);
        Ui.agregar(c2, fila2);
        Ui.espacio(c2, 6);
        Ui.agregar(c2, Estilo.etiqueta(alguienConfirmo
                ? "Ya hay una entrega confirmada: el acuerdo no se puede cancelar."
                : "Podés cancelar mientras ninguno haya confirmado su entrega.", 11, false, Estilo.TEXTO_SUAVE));
        der.add(c2, BorderLayout.NORTH);
        dos.add(der);
        return dos;
    }

    private static JPanel cajaConfirmacion(int numero, Usuario persona, boolean confirmado, long yo, String detalle) {
        boolean soyYo = persona.getId() == yo;
        PanelRedondeado caja = Ui.tarjeta(new BorderLayout(0, 6), 14, Estilo.VERDE_SUAVE);
        caja.add(Estilo.etiqueta(numero + "   " + persona.getPrimerNombre() + (soyYo ? " (vos)" : "") + " · "
                + (confirmado ? "Confirmó ✓" : "Sin confirmar"), 12, true, Estilo.VERDE_OSCURO), BorderLayout.NORTH);
        caja.add(Estilo.etiqueta(soyYo ? "Tu confirmación corresponde solo a lo que vos entregaste." : detalle, 13,
                false, Estilo.TEXTO_SUAVE), BorderLayout.CENTER);
        return caja;
    }

    private void confirmarEntrega(Intercambio i) {
        if (!confirmar("Confirmar entrega", "¿Confirmás que ya entregaste " + i.loQueEntrega(
                ventana.getUsuario().getId()) + "?")) {
            return;
        }
        ejecutar(new Solicitud(Operacion.CONFIRMAR_ENTREGA).con("idIntercambio", i.getId()), r -> {
            Intercambio actualizado = (Intercambio) r.getDatos();
            if (actualizado.getEstado() == EstadoIntercambio.COMPLETADO) {
                mostrarInfo("¡Intercambio completado! Lo encontrás en tu historial.");
                mostrarHistorial = true;
            } else {
                mostrarInfo(r.getMensaje() + " Falta la confirmación de "
                        + actualizado.getContraparte(ventana.getUsuario().getId()).getPrimerNombre() + ".");
            }
            refrescar();
        });
    }

    private void cancelarIntercambio(Intercambio i) {
        if (!confirmar("Cancelar intercambio", "¿Cancelar el acuerdo? Si el lote sigue vigente volverá a estar "
                + "disponible.")) {
            return;
        }
        ejecutar(new Solicitud(Operacion.CANCELAR_INTERCAMBIO).con("idIntercambio", i.getId()), r -> {
            mostrarInfo(r.getMensaje());
            refrescar();
        });
    }

    private void pintarHistorial() {
        long yo = ventana.getUsuario().getId();
        int completados = 0;
        int cancelados = 0;
        Set<Long> personas = new HashSet<>();
        for (Intercambio i : historial) {
            if (i.getEstado() == EstadoIntercambio.COMPLETADO) {
                completados++;
            } else {
                cancelados++;
            }
            personas.add(i.getContraparte(yo).getId());
        }
        JPanel stats = new Ui.Bloque(new GridLayout(1, 3, 18, 0));
        stats.add(estadistica(completados, completados == 1 ? "Intercambio completado" : "Intercambios completados"));
        stats.add(estadistica(cancelados, cancelados == 1 ? "Acuerdo cancelado" : "Acuerdos cancelados"));
        stats.add(estadistica(personas.size(), personas.size() == 1 ? "Persona conectada" : "Personas conectadas"));
        Ui.agregar(cuerpo, stats);
        Ui.espacio(cuerpo, 18);

        if (historial.isEmpty()) {
            Ui.agregar(cuerpo, Ui.cajaInfo("Tu historial está vacío",
                    "Aquí verás los intercambios completados y cancelados, del más reciente al más antiguo."));
            Ui.espacio(cuerpo, 18);
        }
        for (Intercambio i : historial) {
            PanelRedondeado t = Ui.tarjeta(new BorderLayout(16, 0), 20);
            JPanel col = Ui.columna();
            Ui.agregar(col, Estilo.etiqueta("Intercambio con " + i.getContraparte(yo).getPrimerNombre(), 18, true,
                    Estilo.VERDE_OSCURO));
            Ui.espacio(col, 8);
            String texto = i.getEstado() == EstadoIntercambio.COMPLETADO
                    ? "Entregaste " + i.loQueEntrega(yo) + " y recibiste " + i.loQueRecibe(yo) + "."
                    : "Acuerdo de " + i.getResumenPublicado() + " por " + i.getResumenOfrecido() + ".";
            Ui.agregar(col, Estilo.etiqueta(texto, 13, false, Estilo.TEXTO_SUAVE));
            t.add(col, BorderLayout.CENTER);
            JPanel der = Ui.columna();
            Ui.agregar(der, Ui.filaPegada(0, Chip.deEstado(i.getEstado().getEtiqueta())));
            Ui.espacio(der, 8);
            Ui.agregar(der, Estilo.etiqueta(Estilo.fecha(i.getFechaReferencia().toLocalDate()), 12, false,
                    Estilo.TEXTO_SUAVE));
            JPanel envoltura = new JPanel(new BorderLayout());
            envoltura.setOpaque(false);
            envoltura.add(der, BorderLayout.NORTH);
            t.add(envoltura, BorderLayout.EAST);
            Ui.agregar(cuerpo, t);
            Ui.espacio(cuerpo, 14);
        }
        Ui.espacio(cuerpo, 4);
        Boton seguir = new Boton("Seguir explorando  →", Boton.Tipo.PRIMARIO);
        seguir.setPreferredSize(new Dimension(180, 36));
        seguir.addActionListener(e -> ventana.mostrar(VentanaPrincipal.EXPLORAR));
        Ui.agregar(cuerpo, Ui.filaPegada(0, seguir));
    }

    private static JPanel estadistica(int valor, String texto) {
        PanelRedondeado t = Ui.tarjeta(new BorderLayout(0, 8), 18, Estilo.VERDE_SUAVE);
        t.add(Estilo.etiqueta(String.valueOf(valor), 26, true, Estilo.VERDE), BorderLayout.NORTH);
        t.add(Estilo.etiqueta(texto, 13, false, Estilo.TEXTO_SUAVE), BorderLayout.CENTER);
        return t;
    }

    @Override
    public String getSeccionMenu() {
        return VentanaPrincipal.INTERCAMBIOS;
    }
}
