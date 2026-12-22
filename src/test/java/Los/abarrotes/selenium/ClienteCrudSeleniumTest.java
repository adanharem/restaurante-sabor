package Los.abarrotes.selenium;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Paso 19 de la actividad: una prueba independiente por escenario.
 *
 * <p>Cubre los diez casos enumerados en el PDF sobre el CRUD real del proyecto.
 * Cada prueba genera su propio correo único, de modo que puede ejecutarse
 * repetidamente sin depender del estado que dejaron las anteriores.
 */
@DisplayName("Actividad Selenium · Paso 19: casos de uso del CRUD")
class ClienteCrudSeleniumTest extends BaseSeleniumTest {

    // 1 ---------------------------------------------------------------
    @Test
    @DisplayName("1 · Registrar un cliente")
    void registrarUnCliente() {
        iniciarSesionComoAdmin();
        abrirGestionDeClientes();

        String correo = correoUnico("ana");
        llenarFormularioCliente("Ana", "García", "5511223344", correo);
        clicEnGuardar();

        assertTrue(driver.getPageSource().contains("Cliente registrado correctamente."),
            "Debería mostrarse el mensaje de éxito.");
        assertTrue(textoDeLaTabla().contains("Ana"), "El cliente debería aparecer en la tabla.");
    }

    // 2 ---------------------------------------------------------------
    @Test
    @DisplayName("2 · Registrar varios clientes")
    void registrarVariosClientes() {
        iniciarSesionComoAdmin();

        String[][] clientes = {
            { "Carlos", "Ramírez", "5511111111" },
            { "Lucía",  "Fernández", "5522222222" },
            { "Miguel", "Ortega", "5533333333" }
        };

        for (String[] datos : clientes) {
            abrirGestionDeClientes();
            llenarFormularioCliente(datos[0], datos[1], datos[2], correoUnico(datos[0].toLowerCase()));
            clicEnGuardar();

            assertTrue(driver.getPageSource().contains("Cliente registrado correctamente."),
                "Falló el alta de " + datos[0]);
        }

        // El listado pagina de 5 en 5; se busca cada uno para confirmarlo.
        for (String[] datos : clientes) {
            buscar(datos[1]);
            assertTrue(textoDeLaTabla().contains(datos[0]),
                datos[0] + " debería encontrarse tras la búsqueda.");
        }
    }

    // 3 ---------------------------------------------------------------
    @Test
    @DisplayName("3 · Buscar un cliente por nombre y por correo")
    void buscarCliente() {
        iniciarSesionComoAdmin();
        abrirGestionDeClientes();

        String correo = correoUnico("buscable");
        llenarFormularioCliente("Valentina", "Núñez", "5544556677", correo);
        clicEnGuardar();

        // Búsqueda por nombre
        buscar("Valentina");
        assertTrue(textoDeLaTabla().contains("Valentina"), "Debería encontrarse por nombre.");

        // Búsqueda por correo
        buscar(correo);
        assertTrue(textoDeLaTabla().contains(correo), "Debería encontrarse por correo.");

        // Búsqueda sin coincidencias
        buscar("zzz-no-existe-zzz");
        assertTrue(driver.getPageSource().contains("No hay clientes que coincidan"),
            "Debería mostrarse el estado vacío de la búsqueda.");
    }

    // 4 ---------------------------------------------------------------
    @Test
    @DisplayName("4 · Editar un cliente")
    void editarCliente() {
        iniciarSesionComoAdmin();
        abrirGestionDeClientes();

        String correo = correoUnico("editable");
        llenarFormularioCliente("Original", "Apellido", "5500000000", correo);
        clicEnGuardar();

        buscar("Original");
        clicYNavegar(driver.findElement(By.cssSelector("#tabla-clientes a[id^='editar-']")));
        espera.until(ExpectedConditions.urlContains("/editar/"));

        // El formulario debe llegar precargado con los datos existentes.
        assertEquals("Original", driver.findElement(By.name("nombre")).getAttribute("value"));

        limpiarYEscribir(By.name("nombre"), "Modificado");
        limpiarYEscribir(By.name("telefono"), "5599887766");
        clicEnGuardar();

        assertTrue(driver.getPageSource().contains("Cliente actualizado correctamente."),
            "Debería confirmarse la actualización.");

        buscar(correo);
        String tabla = textoDeLaTabla();
        assertTrue(tabla.contains("Modificado"), "Debería verse el nombre nuevo.");
        assertFalse(tabla.contains("Original"), "No debería quedar rastro del nombre anterior.");
    }

    // 5 ---------------------------------------------------------------
    @Test
    @DisplayName("5 · Eliminar un cliente")
    void eliminarCliente() {
        iniciarSesionComoAdmin();
        abrirGestionDeClientes();

        String correo = correoUnico("borrable");
        llenarFormularioCliente("Borrable", "Temporal", "5512121212", correo);
        clicEnGuardar();

        buscar(correo);
        assertTrue(textoDeLaTabla().contains("Borrable"), "El cliente debería existir antes de borrarlo.");

        // El envío queda en suspenso hasta que se acepta el confirm(), así que
        // la espera de navegación va después de cerrar el diálogo.
        marcarDocumento();
        clic(driver.findElement(By.cssSelector("#tabla-clientes button[id^='eliminar-']")));
        driver.switchTo().alert().accept();   // confirm() del navegador
        esperarNuevaPagina();

        espera.until(ExpectedConditions.presenceOfElementLocated(By.id("mensaje-exito")));
        assertTrue(driver.getPageSource().contains("Cliente eliminado correctamente."),
            "Debería confirmarse el borrado.");

        buscar(correo);
        assertFalse(textoDeLaTabla().contains("Borrable"), "El cliente ya no debería aparecer.");
    }

    // 6 ---------------------------------------------------------------
    @Test
    @DisplayName("6 · Validar campos obligatorios")
    void validarCamposObligatorios() {
        iniciarSesionComoAdmin();
        abrirGestionDeClientes();

        // Envío con todos los campos vacíos.
        clicEnGuardar();

        assertTrue(driver.findElement(By.id("errores-formulario")).isDisplayed(),
            "Debería mostrarse el aviso de errores.");

        String pagina = driver.getPageSource();
        assertTrue(pagina.contains("El nombre es obligatorio"), "Falta el mensaje del nombre.");
        assertTrue(pagina.contains("El apellido es obligatorio"), "Falta el mensaje del apellido.");
        assertTrue(pagina.contains("El correo es obligatorio"), "Falta el mensaje del correo.");
        assertTrue(pagina.contains("El teléfono es obligatorio"), "Falta el mensaje del teléfono.");

        // Los campos inválidos quedan marcados visualmente.
        List<WebElement> invalidos = driver.findElements(By.cssSelector("#cliente-form .is-invalid"));
        assertFalse(invalidos.isEmpty(), "Los campos con error deberían resaltarse.");
    }

    // 7 ---------------------------------------------------------------
    @Test
    @DisplayName("7 · Verificar el formato del correo electrónico")
    void verificarFormatoDeCorreo() {
        iniciarSesionComoAdmin();
        abrirGestionDeClientes();

        llenarFormularioCliente("Formato", "Incorrecto", "5512345678", "esto-no-es-un-correo");
        clicEnGuardar();

        assertTrue(driver.getPageSource().contains("El correo debe tener un formato válido"),
            "Debería rechazarse un correo mal formado.");

        // Con un correo válido, el mismo formulario se guarda sin problema.
        limpiarYEscribir(By.name("correo"), correoUnico("formato"));
        clicEnGuardar();

        assertTrue(driver.getPageSource().contains("Cliente registrado correctamente."),
            "Con el correo corregido debería guardarse.");
    }

    // 8 ---------------------------------------------------------------
    @Test
    @DisplayName("8 · Probar mensajes de error (correo duplicado)")
    void mensajesDeError() {
        iniciarSesionComoAdmin();
        abrirGestionDeClientes();

        String correo = correoUnico("duplicado");
        llenarFormularioCliente("Primero", "Registro", "5510101010", correo);
        clicEnGuardar();
        assertTrue(driver.getPageSource().contains("Cliente registrado correctamente."));

        // Segundo alta con el mismo correo: debe rechazarse con un aviso claro.
        abrirGestionDeClientes();
        llenarFormularioCliente("Segundo", "Registro", "5520202020", correo);
        clicEnGuardar();

        assertTrue(driver.getPageSource().contains("Ya existe otro cliente registrado con ese correo."),
            "Debería avisarse del correo duplicado en lugar de fallar con un error 500.");
    }

    // 9 ---------------------------------------------------------------
    @Test
    @DisplayName("9 · Comprobar redirecciones")
    void comprobarRedirecciones() {
        // Sin sesión, la zona de administración redirige al login.
        driver.get(BASE_URL + "/dashboard/clientes");
        espera.until(ExpectedConditions.urlContains("/login"));
        assertTrue(driver.getCurrentUrl().contains("/login"),
            "Un usuario anónimo debería acabar en el login.");

        // Tras autenticarse, la portada.
        iniciarSesionComoAdmin();
        assertTrue(driver.getCurrentUrl().endsWith("/") || driver.getCurrentUrl().equals(BASE_URL),
            "El login correcto debería llevar a la portada. URL: " + driver.getCurrentUrl());

        // Guardar redirige de vuelta al listado (patrón POST-Redirect-GET).
        abrirGestionDeClientes();
        llenarFormularioCliente("Redirigido", "Prueba", "5566778899", correoUnico("redir"));
        clicEnGuardar();
        espera.until(ExpectedConditions.urlContains("/dashboard/clientes"));
        assertFalse(driver.getCurrentUrl().contains("/guardar"),
            "Tras guardar no debería quedarse en la URL del POST.");

        // Cerrar sesión vuelve al login con el aviso correspondiente.
        driver.get(BASE_URL);
        driver.findElement(By.cssSelector(".logout-form button")).click();
        espera.until(ExpectedConditions.urlContains("logout"));
        assertTrue(driver.getPageSource().contains("Has cerrado sesión exitosamente."),
            "Debería confirmarse el cierre de sesión.");
    }

    // 10 --------------------------------------------------------------
    @Test
    @DisplayName("10 · Medir tiempos de respuesta")
    void medirTiemposDeRespuesta() {
        iniciarSesionComoAdmin();

        record Medicion(String pagina, long milisegundos) { }
        List<Medicion> mediciones = new java.util.ArrayList<>();

        for (String ruta : List.of("/", "/menu", "/reservas", "/contacto", "/dashboard", "/dashboard/clientes")) {
            Instant inicio = Instant.now();
            driver.get(BASE_URL + ruta);
            espera.until(d -> "complete".equals(
                ((org.openqa.selenium.JavascriptExecutor) d).executeScript("return document.readyState")));
            long ms = Duration.between(inicio, Instant.now()).toMillis();

            mediciones.add(new Medicion(ruta, ms));
            System.out.printf("  %-22s %5d ms%n", ruta, ms);
        }

        // Umbral generoso: detecta una regresión grave sin volverse inestable
        // por la latencia normal de arranque de Chrome.
        mediciones.forEach(m -> assertTrue(m.milisegundos() < 10_000,
            "La página " + m.pagina() + " tardó " + m.milisegundos() + " ms en cargar."));

        double promedio = mediciones.stream().mapToLong(Medicion::milisegundos).average().orElse(0);
        System.out.printf("  Promedio: %.0f ms%n", promedio);
    }
}
