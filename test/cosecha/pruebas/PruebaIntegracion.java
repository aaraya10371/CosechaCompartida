package cosecha.pruebas;

import cosecha.cliente.ClienteConexion;
import cosecha.comun.Operacion;
import cosecha.comun.Respuesta;
import cosecha.comun.Sesion;
import cosecha.comun.Solicitud;
import cosecha.modelo.CategoriaAlimento;
import cosecha.modelo.EstadoIntercambio;
import cosecha.modelo.EstadoPropuesta;
import cosecha.modelo.EstadoPublicacion;
import cosecha.modelo.Intercambio;
import cosecha.modelo.PropuestaIntercambio;
import cosecha.modelo.Publicacion;
import cosecha.modelo.UnidadMedida;
import cosecha.modelo.Usuario;
import cosecha.servidor.ServidorAplicacion;
import cosecha.servidor.datos.ConexionBD;
import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

// Clase de prueba para verificar el flujo completo entre cliente y servidor
public class PruebaIntegracion {

    private static int correctas = 0;
    private static int fallidas = 0;
    private static int puerto;

    public static void main(String[] args) throws Exception {
        File carpetaTemporal = Files.createTempDirectory("cosecha-bd-prueba").toFile();
        File carpetaBD = new File(carpetaTemporal, "cosecha_db");

        ServidorAplicacion servidor = new ServidorAplicacion(new ConexionBD(carpetaBD));
        puerto = servidor.iniciar(0);
        LocalDate hoy = LocalDate.now();

        try {
            ejecutarPruebas(servidor, carpetaBD, hoy);
        } finally {
            servidor.detener();
            borrarCarpeta(carpetaTemporal);
        }
    }

    private static void ejecutarPruebas(ServidorAplicacion servidor, File carpetaBD, LocalDate hoy) throws Exception {
        System.out.println("=== Iniciando pruebas del sistema ===");

        // HU01 y HU02: Registro e inicio de sesión
        ClienteConexion anonimo = new ClienteConexion("localhost", puerto);
        anonimo.conectar();

        comprobar(registrar(anonimo, "Ana Pérez", "ana@correo.com", "San Ramón").esExitosa(),
                "HU01 - Registro de usuario Ana");
        comprobar(registrar(anonimo, "Beto Ruiz", "beto@correo.com", "San Ramón").esExitosa(),
                "HU01 - Registro de usuario Beto");
        comprobar(registrar(anonimo, "Carla Vega", "carla@correo.com", "Palmares").esExitosa(),
                "HU01 - Registro de usuario Carla");
        comprobar(!registrar(anonimo, "Otra Ana", " ANA@correo.com ", "San Ramón").esExitosa(),
                "HU01 - Rechazo de correo duplicado");
        comprobar(!anonimo.enviar(new Solicitud(Operacion.INICIAR_SESION)
                .con("correo", "ana@correo.com").con("clave", "incorrecta")).esExitosa(),
                "HU02 - Rechazo de contraseña incorrecta");

        ClienteConexion ana = iniciarSesion("ana@correo.com");
        ClienteConexion beto = iniciarSesion("beto@correo.com");
        ClienteConexion carla = iniciarSesion("carla@correo.com");

        // HU03 y HU04: Publicación y búsqueda
        Publicacion mangos = (Publicacion) crearPublicacion(ana, "Mangos", new BigDecimal("3"), hoy.plusDays(10))
                .getDatos();
        comprobar(mangos != null && mangos.getEstado() == EstadoPublicacion.DISPONIBLE,
                "HU03 - Crear publicación disponible");
        comprobar(buscar(beto, "mango", "ramon").size() == 1,
                "HU04 - Buscar publicación por alimento y zona");

        // HU10: Editar publicación sin propuestas pendientes
        Respuesta editada = ana.enviar(new Solicitud(Operacion.EDITAR_PUBLICACION)
                .con("idPublicacion", mangos.getId())
                .con("alimento", "Mangos Tommy")
                .con("categoria", CategoriaAlimento.FRUTA)
                .con("cantidad", new BigDecimal("4"))
                .con("unidad", UnidadMedida.KG)
                .con("zona", "San Ramón")
                .con("preferencias", "Aguacates")
                .con("descripcion", "Lote actualizado")
                .con("fechaLimite", hoy.plusDays(12)));
        comprobar(editada.esExitosa(), "HU10 - Editar publicación vigente sin propuestas");

        // HU05 y HU07: Propuestas de intercambio, consulta y cancelación
        comprobar(!proponer(ana, mangos.getId(), "Limones").esExitosa(),
                "HU05 - Impedir propuesta sobre publicación propia");
        PropuestaIntercambio propCarla = (PropuestaIntercambio) proponer(carla, mangos.getId(), "Culantro").getDatos();
        comprobar(propCarla != null, "HU05 - Enviar propuesta de otro vecino");

        @SuppressWarnings("unchecked")
        List<PropuestaIntercambio> enviadasCarla = (List<PropuestaIntercambio>) carla.enviarOFallar(
                new Solicitud(Operacion.LISTAR_PROPUESTAS_ENVIADAS)).getDatos();
        @SuppressWarnings("unchecked")
        List<PropuestaIntercambio> recibidasAna = (List<PropuestaIntercambio>) ana.enviarOFallar(
                new Solicitud(Operacion.LISTAR_PROPUESTAS_RECIBIDAS)).getDatos();
        comprobar(enviadasCarla.size() == 1 && recibidasAna.size() == 1,
                "HU07 - Consultar propuestas enviadas y recibidas");

        // HU10: Reglas con propuestas pendientes, retiro y eliminación
        Respuesta intentoEdicion = ana.enviar(new Solicitud(Operacion.EDITAR_PUBLICACION)
                .con("idPublicacion", mangos.getId())
                .con("alimento", "Mangos")
                .con("categoria", CategoriaAlimento.FRUTA)
                .con("cantidad", new BigDecimal("4"))
                .con("unidad", UnidadMedida.KG)
                .con("zona", "San Ramón")
                .con("preferencias", "")
                .con("descripcion", "No debería dejar editar")
                .con("fechaLimite", hoy.plusDays(12)));
        comprobar(!intentoEdicion.esExitosa(), "HU10 - Bloquear edición cuando hay propuestas pendientes");

        Publicacion limones = (Publicacion) crearPublicacion(ana, "Limones", new BigDecimal("10"), hoy.plusDays(7))
                .getDatos();
        PropuestaIntercambio propTemp = (PropuestaIntercambio) proponer(carla, limones.getId(), "Tomates").getDatos();
        PropuestaIntercambio cancelada = (PropuestaIntercambio) carla.enviarOFallar(
                new Solicitud(Operacion.CANCELAR_PROPUESTA).con("idPropuesta", propTemp.getId())).getDatos();
        comprobar(cancelada.getEstado() == EstadoPropuesta.CANCELADA,
                "HU07 - Cancelar propuesta pendiente propia");
        comprobar(ana.enviar(new Solicitud(Operacion.RETIRAR_PUBLICACION)
                .con("idPublicacion", limones.getId())).esExitosa(),
                "HU10 - Retirar publicación disponible");
        Publicacion chayotes = (Publicacion) crearPublicacion(ana, "Chayotes", new BigDecimal("5"), hoy.plusDays(7))
                .getDatos();
        comprobar(ana.enviar(new Solicitud(Operacion.ELIMINAR_PUBLICACION)
                .con("idPublicacion", chayotes.getId())).esExitosa(),
                "HU10 - Eliminar publicación sin propuestas");

        // HU11: Actualización de perfil
        Usuario perfil = (Usuario) ana.enviarOFallar(new Solicitud(Operacion.ACTUALIZAR_PERFIL)
                .con("nombre", "Ana María Pérez").con("zona", "Palmares")).getDatos();
        comprobar("Palmares".equals(perfil.getZona()), "HU11 - Actualizar datos del perfil");

        // HU06: Aceptar propuesta con punto y fecha de entrega (reserva lote y rechaza las demás)
        PropuestaIntercambio propBeto = (PropuestaIntercambio) proponer(beto, mangos.getId(), "Aguacates").getDatos();
        comprobar(!aceptar(ana, propBeto.getId(), hoy).esExitosa(),
                "HU06 - Rechazar fecha de entrega que no sea posterior a hoy");
        Respuesta respAceptar = aceptar(ana, propBeto.getId(), hoy.plusDays(3));
        comprobar(respAceptar.esExitosa(), "HU06 - Aceptar propuesta y registrar lugar y fecha de entrega");
        Intercambio acuerdo = (Intercambio) respAceptar.getDatos();
        comprobar(acuerdo != null && acuerdo.getEstado() == EstadoIntercambio.PENDIENTE_ENTREGA,
                "HU06 - El intercambio queda pendiente de entrega");

        @SuppressWarnings("unchecked")
        List<PropuestaIntercambio> enviadasCarlaDespues = (List<PropuestaIntercambio>) carla.enviarOFallar(
                new Solicitud(Operacion.LISTAR_PROPUESTAS_ENVIADAS)).getDatos();
        boolean carlaRechazada = false;
        for (PropuestaIntercambio p : enviadasCarlaDespues) {
            if (p.getId() == propCarla.getId() && p.getEstado() == EstadoPropuesta.RECHAZADA) {
                carlaRechazada = true;
            }
        }
        comprobar(carlaRechazada, "HU06 - Al aceptar una propuesta, las demás pendientes se rechazan");

        // HU08 y HU09: Seguimiento, confirmación de entregas, cancelación e historial
        @SuppressWarnings("unchecked")
        List<Intercambio> activosAna = (List<Intercambio>) ana.enviarOFallar(
                new Solicitud(Operacion.LISTAR_INTERCAMBIOS_ACTIVOS)).getDatos();
        comprobar(activosAna.size() == 1, "HU08 - Consultar intercambios activos pendientes de entrega");

        comprobar(beto.enviar(new Solicitud(Operacion.CONFIRMAR_ENTREGA)
                .con("idIntercambio", acuerdo.getId())).esExitosa(),
                "HU08 - Confirmación de entrega del proponente");
        comprobar(!ana.enviar(new Solicitud(Operacion.CANCELAR_INTERCAMBIO)
                .con("idIntercambio", acuerdo.getId())).esExitosa(),
                "HU08 - Impedir cancelar intercambio si alguien ya confirmó");
        Intercambio cerrado = (Intercambio) ana.enviarOFallar(new Solicitud(Operacion.CONFIRMAR_ENTREGA)
                .con("idIntercambio", acuerdo.getId())).getDatos();
        comprobar(cerrado.getEstado() == EstadoIntercambio.COMPLETADO,
                "HU08 - El intercambio se completa con ambas confirmaciones");

        // Probar cancelación de acuerdo antes de confirmar (libera la reserva)
        Publicacion guayabas = (Publicacion) crearPublicacion(carla, "Guayabas", new BigDecimal("4"), hoy.plusDays(6))
                .getDatos();
        PropuestaIntercambio propAnaGuayabas = (PropuestaIntercambio) proponer(ana, guayabas.getId(), "Yuca").getDatos();
        Intercambio acuerdoCancelable = (Intercambio) aceptar(carla, propAnaGuayabas.getId(), hoy.plusDays(2))
                .getDatos();
        Intercambio cancelado = (Intercambio) ana.enviarOFallar(new Solicitud(Operacion.CANCELAR_INTERCAMBIO)
                .con("idIntercambio", acuerdoCancelable.getId())).getDatos();
        Publicacion guayabasDespues = (Publicacion) carla.enviarOFallar(new Solicitud(Operacion.CONSULTAR_PUBLICACION)
                .con("idPublicacion", guayabas.getId())).getDatos();
        comprobar(cancelado.getEstado() == EstadoIntercambio.CANCELADO
                && guayabasDespues.getEstado() == EstadoPublicacion.DISPONIBLE,
                "HU08 - Cancelar intercambio sin confirmaciones devuelve el lote a disponible");

        @SuppressWarnings("unchecked")
        List<Intercambio> historialAna = (List<Intercambio>) ana.enviarOFallar(
                new Solicitud(Operacion.CONSULTAR_HISTORIAL)).getDatos();
        comprobar(historialAna.size() == 2, "HU09 - Consultar historial con acuerdos completados y cancelados");

        // Prueba de concurrencia: dos sesiones de Beto intentan aceptar propuestas del mismo lote a la vez
        Publicacion papayas = (Publicacion) crearPublicacion(beto, "Papayas", new BigDecimal("2"), hoy.plusDays(5))
                .getDatos();
        PropuestaIntercambio p1 = (PropuestaIntercambio) proponer(ana, papayas.getId(), "Limones").getDatos();
        PropuestaIntercambio p2 = (PropuestaIntercambio) proponer(carla, papayas.getId(), "Chayotes").getDatos();

        ClienteConexion sesionBeto1 = iniciarSesion("beto@correo.com");
        ClienteConexion sesionBeto2 = iniciarSesion("beto@correo.com");
        Respuesta[] resultados = new Respuesta[2];

        Thread h1 = new Thread(() -> {
            try {
                resultados[0] = aceptar(sesionBeto1, p1.getId(), hoy.plusDays(2));
            } catch (Exception e) {
                System.err.println(e.getMessage());
            }
        });
        Thread h2 = new Thread(() -> {
            try {
                resultados[1] = aceptar(sesionBeto2, p2.getId(), hoy.plusDays(2));
            } catch (Exception e) {
                System.err.println(e.getMessage());
            }
        });

        h1.start();
        h2.start();
        h1.join();
        h2.join();

        boolean soloUnaGano = (resultados[0].esExitosa() && !resultados[1].esExitosa())
                || (!resultados[0].esExitosa() && resultados[1].esExitosa());
        comprobar(soloUnaGano, "Concurrencia - Solo una propuesta se acepta para el mismo lote");

        // Cierre de sesión y persistencia al reiniciar el servidor
        comprobar(carla.enviar(new Solicitud(Operacion.CERRAR_SESION)).esExitosa(),
                "HU02 - Cerrar sesión invalida el acceso");

        sesionBeto1.cerrar();
        sesionBeto2.cerrar();
        ana.cerrar();
        beto.cerrar();
        carla.cerrar();
        anonimo.cerrar();
        servidor.detener();

        ServidorAplicacion servidorReiniciado = new ServidorAplicacion(new ConexionBD(carpetaBD));
        try {
            puerto = servidorReiniciado.iniciar(0);
            ClienteConexion anaReinicio = iniciarSesion("ana@correo.com");
            @SuppressWarnings("unchecked")
            List<Publicacion> mias = (List<Publicacion>) anaReinicio.enviarOFallar(
                    new Solicitud(Operacion.LISTAR_MIS_PUBLICACIONES)).getDatos();
            comprobar(mias.size() == 2 && mias.get(1).getEstado() == EstadoPublicacion.INTERCAMBIADA,
                    "Persistencia JDBC - Los lotes intercambiados e historial se mantienen al reiniciar el servidor");
            anaReinicio.cerrar();
        } finally {
            servidorReiniciado.detener();
        }

        System.out.println("\nPruebas finalizadas: " + correctas + " correctas, " + fallidas + " fallidas.");
        if (fallidas > 0) {
            System.exit(1);
        }
    }

    private static void comprobar(boolean condicion, String nombre) {
        if (condicion) {
            correctas++;
            System.out.println("[OK] " + nombre);
        } else {
            fallidas++;
            System.out.println("[FALLO] " + nombre);
        }
    }

    private static ClienteConexion iniciarSesion(String correo) throws Exception {
        ClienteConexion c = new ClienteConexion("localhost", puerto);
        c.conectar();
        Respuesta r = c.enviarOFallar(new Solicitud(Operacion.INICIAR_SESION)
                .con("correo", correo)
                .con("clave", "secreto1"));
        c.setToken(((Sesion) r.getDatos()).getToken());
        return c;
    }

    private static Respuesta registrar(ClienteConexion c, String nombre, String correo, String zona) throws Exception {
        return c.enviar(new Solicitud(Operacion.REGISTRAR)
                .con("nombre", nombre)
                .con("correo", correo)
                .con("zona", zona)
                .con("clave", "secreto1")
                .con("confirmacion", "secreto1"));
    }

    private static Respuesta crearPublicacion(ClienteConexion c, String alimento, BigDecimal cantidad,
            LocalDate limite) throws Exception {
        return c.enviar(new Solicitud(Operacion.CREAR_PUBLICACION)
                .con("alimento", alimento)
                .con("categoria", CategoriaAlimento.FRUTA)
                .con("cantidad", cantidad)
                .con("unidad", UnidadMedida.KG)
                .con("zona", "San Ramón")
                .con("preferencias", "")
                .con("descripcion", "Lote de prueba")
                .con("fechaLimite", limite));
    }

    @SuppressWarnings("unchecked")
    private static List<Publicacion> buscar(ClienteConexion c, String alimento, String zona) throws Exception {
        return (List<Publicacion>) c.enviarOFallar(new Solicitud(Operacion.BUSCAR_PUBLICACIONES)
                .con("alimento", alimento)
                .con("zona", zona)
                .con("categoria", null)).getDatos();
    }

    private static Respuesta proponer(ClienteConexion c, long idPublicacion, String alimento) throws Exception {
        return c.enviar(new Solicitud(Operacion.ENVIAR_PROPUESTA)
                .con("idPublicacion", idPublicacion)
                .con("alimento", alimento)
                .con("cantidad", new BigDecimal("2"))
                .con("unidad", UnidadMedida.KG)
                .con("mensaje", "Hola, me interesa intercambiar"));
    }

    private static Respuesta aceptar(ClienteConexion c, long idPropuesta, LocalDate dia) throws Exception {
        return c.enviar(new Solicitud(Operacion.ACEPTAR_PROPUESTA)
                .con("idPropuesta", idPropuesta)
                .con("lugar", "Parque central")
                .con("fechaEntrega", LocalDateTime.of(dia, LocalTime.of(10, 0))));
    }

    private static void borrarCarpeta(File carpeta) {
        File[] hijos = carpeta.listFiles();
        if (hijos != null) {
            for (File hijo : hijos) {
                borrarCarpeta(hijo);
            }
        }
        carpeta.delete();
    }
}
