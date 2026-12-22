package Los.abarrotes.selenium;

import io.github.bonigarcia.wdm.WebDriverManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;

/**
 * Infraestructura común de las pruebas Selenium.
 *
 * <p>Implementa los Pasos 11, 12 y 17 de la actividad: carpeta de pruebas,
 * ciclo de vida del WebDriver con {@code @BeforeEach} / {@code @AfterEach} y
 * espera implícita.
 *
 * <p>Se arranca con {@code DEFINED_PORT} tal como indica el Paso 12, pero en el
 * puerto 8091 en lugar del 8090 de la aplicación: así las pruebas pueden
 * ejecutarse aunque el servidor de desarrollo esté levantado.
 *
 * <p>Chrome corre en modo headless por defecto. Para ver el navegador en
 * acción: {@code mvnw test -Dselenium.headless=false}
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
    properties = "server.port=" + BaseSeleniumTest.PUERTO
)
public abstract class BaseSeleniumTest {

    static final String PUERTO = "8091";
    protected static final String BASE_URL = "http://localhost:" + PUERTO;

    protected static final String ADMIN_USER = "admin";
    protected static final String ADMIN_PASS = "admin";

    protected WebDriver driver;
    protected WebDriverWait espera;

    @BeforeEach
    void iniciar() {
        // Paso 10: WebDriverManager descarga la versión correcta de ChromeDriver.
        WebDriverManager.chromedriver().setup();

        ChromeOptions opciones = new ChromeOptions();
        if (!"false".equalsIgnoreCase(System.getProperty("selenium.headless"))) {
            opciones.addArguments("--headless=new");
        }
        opciones.addArguments(
            "--window-size=1440,1000",
            "--no-sandbox",
            "--disable-dev-shm-usage",
            "--disable-gpu",
            "--lang=es-MX",
            // Silencia el gestor de contraseñas, que roba el foco al enviar formularios.
            "--disable-features=PasswordLeakDetection,AutofillServerCommunication"
        );

        driver = new ChromeDriver(opciones);

        // Paso 17: espera implícita para no interactuar con elementos aún no cargados.
        driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(10));
        espera = new WebDriverWait(driver, Duration.ofSeconds(15));
    }

    @AfterEach
    void cerrar() {
        if (driver != null) {
            driver.quit();
        }
    }

    // ------------------------------------------------------------------
    // Utilidades compartidas
    // ------------------------------------------------------------------

    /**
     * Inicia sesión como administrador.
     *
     * <p>El panel de clientes está protegido por rol, de modo que toda prueba
     * del CRUD necesita autenticarse primero ("Inicio de sesión con
     * autenticación" del apartado "Proyecto sugerido").
     */
    protected void iniciarSesionComoAdmin() {
        driver.get(BASE_URL + "/login");
        driver.findElement(By.id("username")).sendKeys(ADMIN_USER);
        driver.findElement(By.id("password")).sendKeys(ADMIN_PASS);
        driver.findElement(By.cssSelector("button.btn-login")).click();

        // Tras un login correcto Spring redirige a la portada.
        espera.until(ExpectedConditions.not(ExpectedConditions.urlContains("/login")));
    }

    protected void abrirGestionDeClientes() {
        driver.get(BASE_URL + "/dashboard/clientes");
        espera.until(ExpectedConditions.urlContains("/dashboard/clientes"));
    }

    /** Rellena el formulario con los nombres de campo del Paso 9. */
    protected void llenarFormularioCliente(String nombre, String apellido, String telefono, String correo) {
        limpiarYEscribir(By.name("nombre"), nombre);
        limpiarYEscribir(By.name("apellido"), apellido);
        limpiarYEscribir(By.name("telefono"), telefono);
        limpiarYEscribir(By.name("correo"), correo);
    }

    protected void limpiarYEscribir(By localizador, String texto) {
        var campo = driver.findElement(localizador);
        campo.clear();
        if (texto != null && !texto.isEmpty()) {
            campo.sendKeys(texto);
        }
    }

    /**
     * Pulsa Guardar.
     *
     * <p>El Paso 15 usa {@code By.tagName("button")} sobre la página completa.
     * Aquí se acota al formulario, que contiene un único botón: en una página
     * real con menú de navegación, el primer {@code <button>} del documento no
     * es el del formulario.
     */
    protected void clicEnGuardar() {
        clicYNavegar(driver.findElement(By.id("cliente-form")).findElement(By.tagName("button")));
    }

    /**
     * Pulsa un elemento después de centrarlo en la ventana.
     *
     * <p>La hoja de estilos declara {@code html { scroll-behavior: smooth }},
     * de modo que cualquier desplazamiento programado es una animación. Selenium
     * desplaza el elemento y calcula las coordenadas del clic de inmediato, con
     * la animación aún en curso: si el botón queda por debajo del pliegue el
     * clic se lanza sobre un punto fuera de la ventana y falla con
     * "element click intercepted".
     *
     * <p>Por eso se fuerza {@code behavior:'instant'} y se espera a que la
     * posición de desplazamiento deje de cambiar antes de pulsar.
     */
    protected void clic(WebElement elemento) {
        JavascriptExecutor js = (JavascriptExecutor) driver;
        js.executeScript(
            "arguments[0].scrollIntoView({block:'center', inline:'nearest', behavior:'instant'});",
            elemento);

        // Se confirma que el elemento quedó dentro de la ventana antes de pulsar.
        espera.until(d -> (Boolean) js.executeScript("""
            const r = arguments[0].getBoundingClientRect();
            return r.top >= 0 && r.bottom <= window.innerHeight;
            """, elemento));

        espera.until(ExpectedConditions.elementToBeClickable(elemento)).click();
    }

    /**
     * Pulsa un elemento que provoca una navegación y espera a que la página
     * nueva esté cargada.
     *
     * <p>Guardar, buscar y editar siguen el patrón POST-Redirect-GET: el clic
     * devuelve el control de inmediato mientras el navegador todavía está
     * completando la redirección. Sin esta espera las comprobaciones leen el
     * documento anterior y aparecen fallos intermitentes o referencias obsoletas
     * a elementos que ya no existen.
     */
    protected void clicYNavegar(WebElement elemento) {
        marcarDocumento();
        clic(elemento);
        esperarNuevaPagina();
    }

    /**
     * Marca el documento actual para poder detectar cuándo lo sustituye otro.
     *
     * <p>Se usa una marca en {@code window} en lugar de
     * {@code ExpectedConditions.stalenessOf}: ChromeDriver 150 responde a la
     * comprobación de obsolescencia con un {@code WebDriverException}
     * ("Node with given id does not belong to the document") en vez del
     * {@code StaleElementReferenceException} que esa condición espera, de modo
     * que la excepción se propaga y tumba la prueba.
     */
    protected void marcarDocumento() {
        ((JavascriptExecutor) driver).executeScript("window.__paginaAnterior = true;");
    }

    /** Espera a que el documento marcado se reemplace y termine de cargarse. */
    protected void esperarNuevaPagina() {
        espera.until(d -> {
            try {
                JavascriptExecutor js = (JavascriptExecutor) d;
                return Boolean.FALSE.equals(js.executeScript("return window.__paginaAnterior === true;"))
                    && "complete".equals(js.executeScript("return document.readyState;"));
            } catch (org.openqa.selenium.WebDriverException enTransito) {
                // El documento se está reemplazando justo ahora.
                return false;
            }
        });
    }

    protected String correoUnico(String prefijo) {
        return prefijo + "." + System.nanoTime() + "@ejemplo.com";
    }

    /** Busca un término en el listado y espera a que la tabla se recargue. */
    protected void buscar(String termino) {
        limpiarYEscribir(By.id("buscar"), termino);
        clicYNavegar(driver.findElement(By.id("btn-buscar")));
        espera.until(ExpectedConditions.urlContains("buscar="));
    }

    protected String textoDeLaTabla() {
        return driver.findElement(By.id("tabla-clientes")).getText();
    }
}
