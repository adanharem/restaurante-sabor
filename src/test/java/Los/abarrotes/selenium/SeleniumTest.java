package Los.abarrotes.selenium;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pasos 13 a 18 de la actividad, reproducidos uno a uno.
 *
 * <p>Es la traducción literal del guion del PDF al proyecto real: abrir la
 * aplicación, llenar el formulario, pulsar Guardar, verificar el resultado y
 * demostrar las distintas formas de localizar elementos.
 */
@DisplayName("Actividad Selenium · Pasos 13-18")
class SeleniumTest extends BaseSeleniumTest {

    // -----------------------------------------------------------------
    // Paso 13. Abrir la aplicación
    // -----------------------------------------------------------------
    @Test
    @DisplayName("Paso 13 · Abrir la aplicación")
    void abrirPagina() {
        driver.get(BASE_URL);

        assertTrue(driver.getTitle().contains("Restaurante Sabor"),
            "El título debería identificar al restaurante, pero fue: " + driver.getTitle());
        assertTrue(driver.getPageSource().contains("Vive la Experiencia Sabor"),
            "La portada debería mostrar el mensaje principal.");
    }

    // -----------------------------------------------------------------
    // Pasos 14, 15 y 16. Llenar, guardar y verificar
    // -----------------------------------------------------------------
    @Test
    @DisplayName("Pasos 14-16 · Registrar a Juan Pérez y verificar que aparece")
    void registrarCliente() {
        iniciarSesionComoAdmin();
        abrirGestionDeClientes();

        String correo = correoUnico("juan");

        // Paso 14. Llenar el formulario.
        driver.findElement(By.name("nombre")).sendKeys("Juan");
        driver.findElement(By.name("apellido")).sendKeys("Pérez");
        driver.findElement(By.name("telefono")).sendKeys("5512345678");
        driver.findElement(By.name("correo")).sendKeys(correo);

        // Paso 15. Dar clic en Guardar.
        clicEnGuardar();

        // Paso 16. Verificar el resultado.
        String pagina = driver.getPageSource();
        assertTrue(pagina.contains("Juan"), "La página debería contener el nombre registrado.");
        assertTrue(pagina.contains("Pérez"), "La página debería contener el apellido registrado.");
        assertTrue(pagina.contains(correo), "La página debería contener el correo registrado.");
    }

    // -----------------------------------------------------------------
    // Paso 17. Esperas implícitas
    // -----------------------------------------------------------------
    @Test
    @DisplayName("Paso 17 · La espera implícita permite operar sobre contenido cargado por JavaScript")
    void esperasImplicitas() {
        // El menú se rellena por fetch después de pintar el HTML. Sin la espera
        // configurada en @BeforeEach, este findElement fallaría por carrera.
        driver.get(BASE_URL + "/menu");

        WebElement tarjeta = driver.findElement(By.cssSelector(".product-card .product-name"));

        assertNotNull(tarjeta, "Debería encontrarse al menos un platillo.");
        assertFalse(tarjeta.getText().isBlank(), "El platillo debería mostrar su nombre.");
    }

    // -----------------------------------------------------------------
    // Paso 18. Localizar elementos
    // -----------------------------------------------------------------
    @Test
    @DisplayName("Paso 18 · Las seis estrategias de localización")
    void localizarElementos() {
        iniciarSesionComoAdmin();
        abrirGestionDeClientes();

        // By.id
        assertNotNull(driver.findElement(By.id("correo")));

        // By.name
        assertNotNull(driver.findElement(By.name("nombre")));

        // By.className
        assertNotNull(driver.findElement(By.className("btn-confirm")));

        // By.tagName
        assertFalse(driver.findElements(By.tagName("button")).isEmpty());

        // By.cssSelector
        assertNotNull(driver.findElement(By.cssSelector("#correo")));

        // By.xpath
        assertNotNull(driver.findElement(By.xpath("//input[@name='correo']")));

        // Los seis localizadores deben resolver al mismo campo de correo.
        List<By> localizadores = List.of(
            By.id("correo"),
            By.name("correo"),
            By.cssSelector("#correo"),
            By.xpath("//input[@name='correo']")
        );
        String referencia = driver.findElement(By.id("correo")).getAttribute("id");
        for (By localizador : localizadores) {
            assertEquals(referencia, driver.findElement(localizador).getAttribute("id"),
                "El localizador " + localizador + " debería apuntar al mismo campo.");
        }
    }
}
