# Cosecha Compartida

**Curso:** Programación Cliente Servidor Concurrente  
**Profesor:** Mario Alberto Vargas Montes  
**Estudiante:** Andrea Araya Fonseca  
**III Cuatrimestre 2026**

## Descripción del proyecto

Cosecha Compartida es una aplicación cliente-servidor en Java pensada para que vecinos de una comunidad puedan intercambiar excedentes de frutas, verduras y hierbas sin dinero de por medio. Una persona publica un lote disponible, otro vecino envía una propuesta ofreciendo otro alimento a cambio y, si llegan a un acuerdo, registran el punto de encuentro y confirman la entrega.

La aplicación sigue un **modelo de tres capas**: el cliente con interfaz gráfica en Java Swing (`P01` a `P09`) se comunica por **redes (sockets TCP)** con un servidor multihilo, y el servidor gestiona las reglas de negocio y la persistencia mediante **JDBC sobre una base de datos relacional Apache Derby**.

## Historias de usuario implementadas (11 de 11 — 100%)

- **HU01 - Registrar una cuenta:** creación de cuenta validando campos obligatorios, formato/unicidad de correo y coincidencia de contraseñas (`P01`).
- **HU02 - Ingresar y salir de la aplicación:** inicio de sesión con credenciales propias y cierre de sesión seguro en el servidor (`P01`, `P09`).
- **HU03 - Publicar alimentos:** registro de lotes con categoría, cantidad, unidad, zona, preferencias, descripción y fecha límite (`P03`).
- **HU04 - Buscar publicaciones:** exploración de lotes disponibles y vigentes con filtros combinables por alimento, zona y categoría (`P02`).
- **HU05 - Proponer un intercambio:** vista de detalle del lote y envío de propuesta validando que no sea publicación propia ni duplicada (`P04`).
- **HU06 - Consultar y resolver propuestas:** revisión de ofertas recibidas, rechazo o aceptación registrando punto de encuentro y fecha/hora de entrega, reservando el lote y rechazando las demás pendientes (`P05`, `P06`).
- **HU07 - Consultar y cancelar mis propuestas:** listado de propuestas recibidas y enviadas, y cancelación de propuestas pendientes enviadas (`P05`).
- **HU08 - Confirmar o cancelar el intercambio:** seguimiento de acuerdos activos, confirmación individual de entrega hasta completar el trueque y cancelación mientras nadie haya confirmado (`P07`).
- **HU09 - Consultar mi historial:** consulta de intercambios completados y cancelados ordenados del más reciente al más antiguo (`P08`).
- **HU10 - Administrar mis publicaciones:** consulta, edición, retiro y eliminación de lotes propios respetando si tienen propuestas o intercambios asociados (`P03`).
- **HU11 - Actualizar mi perfil:** edición de nombre y zona predeterminada conservando el correo de acceso (`P09`).

## Base de datos y JDBC

- La conexión y el manejo de transacciones (`iniciarTransaccion`, `confirmar`, `revertir`, `cerrar`) se centralizan en `cosecha.servidor.datos.ConexionBD` usando `java.sql.*` y el controlador JDBC de **Apache Derby embebido** (`lib/derby-10.16.1.1.jar`, `lib/derbyshared-10.16.1.1.jar` y `lib/derbytools-10.16.1.1.jar`).
- Al arrancar el servidor, la base de datos se crea automáticamente en `datos/cosecha_db` con las 4 tablas relacionales definidas también en `database/schema.sql` (`usuarios`, `publicaciones`, `propuestas` e `intercambios`), con llaves primarias autogeneradas y llaves foráneas.
- Cada repositorio (`UsuarioRepositorio`, `PublicacionRepositorio`, `PropuestaRepositorio`, `IntercambioRepositorio`) ejecuta consultas SQL parametrizadas con `PreparedStatement` y `SELECT ... FOR UPDATE` para bloquear filas y evitar reservas duplicadas cuando varios clientes actúan al mismo tiempo.

## Requisitos

- Java JDK 17 o superior.
- NetBeans o IntelliJ IDEA (sin frameworks externos; únicamente los JARs del driver JDBC de Apache Derby incluidos en `lib/`).

## Cómo ejecutar la aplicación

1. **Abrir el proyecto en el IDE:**
   - **En IntelliJ IDEA:** abrir la carpeta del proyecto; el archivo de módulo ya incluye `src`, `test` y las librerías de `lib/` (en *File -> Project Structure* seleccionar JDK 17 o superior).
   - **En NetBeans:** ir a *File -> New Project -> Java with Ant -> Java Project with Existing Sources*, agregar `src` (Sources) y `test` (Test Packages), en *Properties -> Libraries -> Classpath* agregar los 3 archivos `.jar` de la carpeta `lib/`, y revisar en *Properties -> Sources* que la codificación esté en **UTF-8**.
2. Ejecutar primero el servidor en la clase `cosecha.servidor.ServidorAplicacion` (escucha en el puerto `5050` y crea la base de datos en `datos/cosecha_db`).
3. Con el servidor corriendo, ejecutar `cosecha.cliente.AplicacionCliente`. Se puede correr esta clase varias veces al mismo tiempo para abrir distintas ventanas y probar la interacción concurrente entre varios vecinos.

### Usuarios de prueba precargados

La primera vez que se inicia el servidor (cuando la tabla `usuarios` está vacía), se cargan automáticamente tres cuentas de prueba para facilitar la revisión. Todas usan la contraseña **`cosecha123`**:

- `andrea@example.com` (Andrea Araya) - tiene publicaciones de mangos y papayas, con propuestas pendientes en el lote de mangos.
- `luis@example.com` (Luis Mora) - tiene limones y chayotes publicados.
- `maria@example.com` (María Solís) - tiene culantro publicado.

Si se desea reiniciar la base de datos desde cero, basta con detener el servidor y borrar la carpeta `datos/`.

## Organización del proyecto

- `database/schema.sql`: script SQL con las tablas y relaciones de la base de datos.
- `lib/`: controlador JDBC oficial de Apache Derby (`10.16.1.1`).
- `cosecha.modelo`: entidades principales (`EntidadBase`, `Usuario`, `Publicacion`, `PropuestaIntercambio`, `Intercambio`) y sus enumeraciones.
- `cosecha.excepciones`: excepción base `CosechaException` y subclases para validaciones, reglas del negocio, permisos, elementos no encontrados y errores de conexión.
- `cosecha.comun`: clases serializables que viajan entre cliente y servidor por socket (`Solicitud`, `Respuesta`, `Operacion`, `Sesion`).
- `cosecha.servidor`: `ServidorAplicacion`, `ManejadorCliente` (un hilo por cliente conectado), servicios con las reglas del negocio y carga de datos iniciales.
- `cosecha.servidor.datos`: `ConexionBD`, interfaz `Repositorio` y los repositorios JDBC con consultas SQL.
- `cosecha.cliente` y `cosecha.cliente.gui`: conexión por socket del cliente, `VentanaPrincipal` (`JFrame`) y las pantallas en Swing (`P01` a `P09`).
- `cosecha.pruebas`: clase `PruebaIntegracion` para comprobar todas las historias de usuario, la concurrencia y la persistencia en base de datos contra el servidor.
